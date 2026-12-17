package com.moviemagic.api.service;

import com.moviemagic.api.aws.DynamoDbBookingStore;
import com.moviemagic.api.dto.BookingDtos.CreateSeatHoldRequest;
import com.moviemagic.api.dto.BookingDtos.SeatAvailabilityResponse;
import com.moviemagic.api.dto.BookingDtos.SeatHoldResponse;
import com.moviemagic.api.dto.SnackDtos.SnackOrderItemDto;
import com.moviemagic.api.entity.BookingEntity;
import com.moviemagic.api.entity.BookingStatus;
import com.moviemagic.api.entity.PlatformSettingsEntity;
import com.moviemagic.api.entity.SeatReservationEntity;
import com.moviemagic.api.entity.SnackOrderEntity;
import com.moviemagic.api.exception.ApiException;
import com.moviemagic.api.monitoring.CloudWatchMonitoringService;
import com.moviemagic.api.notification.SnsNotificationService;
import com.moviemagic.api.repository.BookingRepository;
import com.moviemagic.api.repository.MovieRepository;
import com.moviemagic.api.repository.PlatformSettingsRepository;
import com.moviemagic.api.repository.SeatReservationRepository;
import com.moviemagic.api.repository.SnackOrderRepository;
import com.moviemagic.api.repository.TheatreRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

  private static final Logger log = LoggerFactory.getLogger(BookingService.class);
  private static final Map<String, SeatSpec> SEAT_CATALOG = buildSeatCatalog();

  private final BookingRepository bookingRepository;
  private final SeatReservationRepository seatReservationRepository;
  private final SnackOrderRepository snackOrderRepository;
  private final MovieRepository movieRepository;
  private final TheatreRepository theatreRepository;
  private final PlatformSettingsRepository settingsRepository;
  private final DynamoDbBookingStore dynamoDbBookingStore;
  private final SnsNotificationService snsNotificationService;
  private final CloudWatchMonitoringService monitoringService;
  private final String paymentProviderMode;
  private final int defaultConvenienceFeePerTicket;
  private final int defaultTaxPercent;
  private final int defaultHoldTtlSeconds;

  public BookingService(
      BookingRepository bookingRepository,
      SeatReservationRepository seatReservationRepository,
      SnackOrderRepository snackOrderRepository,
      MovieRepository movieRepository,
      TheatreRepository theatreRepository,
      PlatformSettingsRepository settingsRepository,
      DynamoDbBookingStore dynamoDbBookingStore,
      SnsNotificationService snsNotificationService,
      CloudWatchMonitoringService monitoringService,
      @Value("${app.payment.provider-mode:TEST_UNCONFIGURED}") String paymentProviderMode,
      @Value("${app.booking.convenience-fee-per-ticket:0}") int defaultConvenienceFeePerTicket,
      @Value("${app.booking.tax-percent:0}") int defaultTaxPercent,
      @Value("${app.booking.hold-ttl-seconds:300}") int defaultHoldTtlSeconds) {
    this.bookingRepository = bookingRepository;
    this.seatReservationRepository = seatReservationRepository;
    this.snackOrderRepository = snackOrderRepository;
    this.movieRepository = movieRepository;
    this.theatreRepository = theatreRepository;
    this.settingsRepository = settingsRepository;
    this.dynamoDbBookingStore = dynamoDbBookingStore;
    this.snsNotificationService = snsNotificationService;
    this.monitoringService = monitoringService;
    this.paymentProviderMode = paymentProviderMode;
    this.defaultConvenienceFeePerTicket = defaultConvenienceFeePerTicket;
    this.defaultTaxPercent = defaultTaxPercent;
    this.defaultHoldTtlSeconds = defaultHoldTtlSeconds;
  }

  private record SeatSpec(String seatId, String category, int price) {}

  private static Map<String, SeatSpec> buildSeatCatalog() {
    Map<String, SeatSpec> map = new LinkedHashMap<>();
    for (char row : new char[] {'A', 'B', 'C', 'D'}) {
      for (int num = 1; num <= 12; num++) {
        String id = row + String.valueOf(num);
        map.put(id, new SeatSpec(id, "Regular", 180));
      }
    }
    for (char row : new char[] {'E', 'F', 'G', 'H'}) {
      for (int num = 1; num <= 14; num++) {
        String id = row + String.valueOf(num);
        map.put(id, new SeatSpec(id, "Premium", 260));
      }
    }
    for (char row : new char[] {'I', 'J'}) {
      for (int num = 1; num <= 10; num++) {
        String id = row + String.valueOf(num);
        map.put(id, new SeatSpec(id, "Recliner", 420));
      }
    }
    return Map.copyOf(map);
  }

  @Transactional
  public SeatAvailabilityResponse getSeatAvailability(String showtimeKey) {
    seatReservationRepository.releaseExpiredHolds(Instant.now());

    List<SeatReservationEntity> active =
        seatReservationRepository.findByShowtimeKeyAndActiveSeatLockIsNotNull(showtimeKey);

    List<String> bookedSeatIds = new ArrayList<>();
    List<String> lockedSeatIds = new ArrayList<>();
    for (SeatReservationEntity r : active) {
      if ("BOOKED".equalsIgnoreCase(r.getStatus())) {
        bookedSeatIds.add(r.getSeatId());
      } else if ("HELD".equalsIgnoreCase(r.getStatus())) {
        lockedSeatIds.add(r.getSeatId());
      }
    }

    String[] parts = showtimeKey.split("__");
    String movieId = parts.length > 0 ? parts[0] : "";
    String theatreId = parts.length > 1 ? parts[1] : "";
    String date = parts.length > 2 ? parts[2] : "";
    String showtime = parts.length > 3 ? parts[3] : "";

    Map<String, Integer> pricing = new LinkedHashMap<>();
    pricing.put("Regular", 180);
    pricing.put("Premium", 260);
    pricing.put("Recliner", 420);

    return new SeatAvailabilityResponse(
        showtimeKey, movieId, theatreId, date, showtime, bookedSeatIds, lockedSeatIds, pricing);
  }

  @Transactional
  public SeatHoldResponse createPendingHold(
      CreateSeatHoldRequest req, String headerIdempotencyKey, Long userId) {

    String idempotencyKey =
        headerIdempotencyKey != null && !headerIdempotencyKey.isBlank()
            ? headerIdempotencyKey.trim()
            : (req.idempotencyKey() != null && !req.idempotencyKey().isBlank()
                ? req.idempotencyKey().trim()
                : UUID.randomUUID().toString());

    Optional<BookingEntity> existingOpt = bookingRepository.findByIdempotencyKey(idempotencyKey);
    if (existingOpt.isPresent()) {
      return toHoldResponse(existingOpt.get(), "Existing pending seat hold returned.");
    }

    if (!movieRepository.existsById(req.movieId().trim())) {
      monitoringService.incrementMetric("booking.failure");
      throw new ApiException(
          HttpStatus.NOT_FOUND, "Movie '" + req.movieId() + "' does not exist.");
    }
    if (!theatreRepository.existsById(req.theatreId().trim())) {
      monitoringService.incrementMetric("booking.failure");
      throw new ApiException(
          HttpStatus.NOT_FOUND, "Theatre '" + req.theatreId() + "' does not exist.");
    }

    Set<String> uniqueSeats = new LinkedHashSet<>();
    for (String rawSeat : req.seatIds()) {
      String seatId = rawSeat == null ? "" : rawSeat.trim().toUpperCase();
      if (!SEAT_CATALOG.containsKey(seatId)) {
        monitoringService.incrementMetric("booking.failure");
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid seat identifier: " + rawSeat);
      }
      if (!uniqueSeats.add(seatId)) {
        monitoringService.incrementMetric("booking.failure");
        throw new ApiException(HttpStatus.BAD_REQUEST, "Duplicate seat in request: " + seatId);
      }
    }

    List<String> requestedSeats = new ArrayList<>(uniqueSeats);
    int serverTotal =
        requestedSeats.stream().mapToInt(id -> SEAT_CATALOG.get(id).price()).sum();
    if (req.expectedTotalAmount() != null && req.expectedTotalAmount() != serverTotal) {
      monitoringService.incrementMetric("booking.failure");
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "Price mismatch detected. Server-verified total is " + serverTotal + ".");
    }

    Instant now = Instant.now();
    seatReservationRepository.releaseExpiredHolds(now);

    List<SeatReservationEntity> conflicts =
        seatReservationRepository.findByShowtimeKeyAndSeatIdInAndActiveSeatLockIsNotNull(
            req.showtimeKey().trim(), requestedSeats);

    if (!conflicts.isEmpty()) {
      monitoringService.incrementMetric("booking.seat_conflict");
      List<String> conflictedIds =
          conflicts.stream().map(SeatReservationEntity::getSeatId).toList();
      throw new ApiException(
          HttpStatus.CONFLICT,
          "Seat(s) "
              + String.join(", ", conflictedIds)
              + " are already held or booked. Please select different seats.",
          conflictedIds);
    }

    PlatformSettingsEntity settings =
        settingsRepository.findById(1L).orElse(new PlatformSettingsEntity());
    int convPerTicket = Math.max(defaultConvenienceFeePerTicket, settings.getConvenienceFeePerTicket());
    int taxPct = Math.max(defaultTaxPercent, settings.getTaxPercent());
    int holdTtl = settings.getHoldTtlSeconds() > 0 ? settings.getHoldTtlSeconds() : defaultHoldTtlSeconds;

    String draftId = "DRAFT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    Instant expiresAt = now.plus(holdTtl, ChronoUnit.SECONDS);

    int convenienceFee = Math.max(0, convPerTicket) * requestedSeats.size();
    int taxAmount =
        taxPct > 0
            ? (int) Math.round((serverTotal + convenienceFee) * (taxPct / 100.0))
            : 0;
    int finalTotal = serverTotal + convenienceFee + taxAmount;

    BookingEntity booking = new BookingEntity();
    booking.setBookingDraftId(draftId);
    booking.setIdempotencyKey(idempotencyKey);
    booking.setUserId(userId);
    booking.setShowtimeKey(req.showtimeKey().trim());
    booking.setMovieId(req.movieId().trim());
    booking.setTheatreId(req.theatreId().trim());
    booking.setShowDate(req.date().trim());
    booking.setShowTime(req.showtime().trim());
    booking.setSeatIdsCsv(String.join(",", requestedSeats));
    booking.setTicketAmount(serverTotal);
    booking.setSnacksAmount(0);
    booking.setConvenienceFee(convenienceFee);
    booking.setTaxAmount(taxAmount);
    booking.setTotalAmount(finalTotal);
    booking.setStatus(BookingStatus.PENDING_PAYMENT);
    booking.setHoldExpiresAt(expiresAt);
    bookingRepository.save(booking);

    for (String seatId : requestedSeats) {
      SeatSpec spec = SEAT_CATALOG.get(seatId);
      SeatReservationEntity lock = new SeatReservationEntity();
      lock.setShowtimeKey(req.showtimeKey().trim());
      lock.setSeatId(seatId);
      lock.setActiveSeatLock(seatId);
      lock.setCategory(spec.category());
      lock.setPrice(spec.price());
      lock.setBookingDraftId(draftId);
      lock.setStatus("HELD");
      lock.setExpiresAt(expiresAt);
      seatReservationRepository.save(lock);
    }

    dynamoDbBookingStore.putConditionalSeatHolds(
        booking.getShowtimeKey(), requestedSeats, draftId, expiresAt);
    dynamoDbBookingStore.syncBookingDraft(booking);
    monitoringService.incrementMetric("booking.hold_created");

    log.info(
        "Created PENDING_PAYMENT hold draftId={} showtime={} seats={} total={}",
        draftId,
        booking.getShowtimeKey(),
        requestedSeats,
        finalTotal);

    return toHoldResponse(
        booking,
        "Seats temporarily held. Complete Razorpay Test Mode verification to confirm booking.");
  }

  @Transactional
  public SeatHoldResponse getBookingByDraftId(String draftId) {
    BookingEntity booking =
        bookingRepository
            .findByBookingDraftId(draftId)
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.NOT_FOUND, "Booking draft '" + draftId + "' not found."));
    if (booking.getStatus() == BookingStatus.PENDING_PAYMENT
        && booking.getHoldExpiresAt().isBefore(Instant.now())) {
      booking.setStatus(BookingStatus.EXPIRED);
      booking.setFailureReason("Seat hold expired before payment verification.");
      bookingRepository.save(booking);
      seatReservationRepository.releaseExpiredHolds(Instant.now());
    }
    return toHoldResponse(booking, "Booking draft retrieved.");
  }

  @Transactional
  public SeatHoldResponse releaseHold(String draftId) {
    BookingEntity booking =
        bookingRepository
            .findByBookingDraftId(draftId)
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.NOT_FOUND, "Booking draft '" + draftId + "' not found."));

    if (booking.getStatus() == BookingStatus.CONFIRMED) {
      throw new ApiException(
          HttpStatus.CONFLICT, "Confirmed bookings cannot be released via hold cancellation.");
    }

    booking.setStatus(BookingStatus.CANCELLED);
    bookingRepository.save(booking);
    seatReservationRepository.releaseHoldByDraftId(draftId);
    dynamoDbBookingStore.syncBookingDraft(booking);
    log.info("Released seat hold draftId={}", draftId);
    return toHoldResponse(booking, "Temporary seat hold released.");
  }

  @Transactional
  public SeatHoldResponse cancelBooking(String draftId, Long requesterUserId, boolean isAdmin, String reason) {
    BookingEntity booking =
        bookingRepository
            .findByBookingDraftId(draftId)
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.NOT_FOUND, "Booking '" + draftId + "' not found."));

    if (!isAdmin && booking.getUserId() != null && !booking.getUserId().equals(requesterUserId)) {
      throw new ApiException(HttpStatus.FORBIDDEN, "You can only cancel your own booking.");
    }
    if (booking.getStatus() == BookingStatus.CANCELLED) {
      return toHoldResponse(booking, "Booking is already cancelled.");
    }

    booking.setStatus(BookingStatus.CANCELLED);
    booking.setFailureReason(reason != null && !reason.isBlank() ? reason.trim() : "Cancelled");
    bookingRepository.save(booking);

    List<SeatReservationEntity> seats = seatReservationRepository.findByBookingDraftId(draftId);
    for (SeatReservationEntity seat : seats) {
      seat.setStatus("RELEASED");
      seat.setActiveSeatLock(null);
      seatReservationRepository.save(seat);
    }
    dynamoDbBookingStore.syncBookingDraft(booking);

    snsNotificationService.publish(
        "booking-cancellations",
        "BOOKING_CANCELLED",
        "MOVIE MAGIC Booking Cancelled: " + draftId,
        "Booking " + draftId + " was cancelled and seats " + booking.getSeatIdsCsv() + " were released.");
    monitoringService.incrementMetric("booking.cancelled");

    return toHoldResponse(booking, "Booking cancelled and seats released.");
  }

  @Transactional(readOnly = true)
  public List<SeatHoldResponse> getBookingsForUser(Long userId) {
    return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
        .map(b -> toHoldResponse(b, null))
        .toList();
  }

  @Scheduled(fixedDelay = 60000)
  @Transactional
  public void expireStaleBookingHolds() {
    Instant now = Instant.now();
    int releasedSeats = seatReservationRepository.releaseExpiredHolds(now);
    List<BookingEntity> staleBookings =
        bookingRepository.findByStatusAndHoldExpiresAtBefore(BookingStatus.PENDING_PAYMENT, now);
    for (BookingEntity b : staleBookings) {
      b.setStatus(BookingStatus.EXPIRED);
      b.setFailureReason("Seat hold expired before payment verification.");
      bookingRepository.save(b);
    }
    if (releasedSeats > 0 || !staleBookings.isEmpty()) {
      log.info(
          "Expired {} stale booking draft(s) and released {} seat lock(s).",
          staleBookings.size(),
          releasedSeats);
    }
  }

  public SeatHoldResponse toHoldResponse(BookingEntity b, String message) {
    List<String> seats =
        b.getSeatIdsCsv() == null || b.getSeatIdsCsv().isBlank()
            ? List.of()
            : List.of(b.getSeatIdsCsv().split(","));
    List<SnackOrderItemDto> snackItems =
        snackOrderRepository
            .findByBookingDraftId(b.getBookingDraftId())
            .map(SnackOrderEntity::getItems)
            .orElse(List.of())
            .stream()
            .map(
                item ->
                    new SnackOrderItemDto(
                        item.getSnackId(),
                        item.getSnackName(),
                        item.getCategoryId(),
                        item.getUnitPrice(),
                        item.getQuantity(),
                        item.getLineTotal()))
            .toList();
    int ticketAmount = b.getTicketAmount() > 0 ? b.getTicketAmount() : b.getTotalAmount();
    return new SeatHoldResponse(
        b.getBookingDraftId(),
        b.getIdempotencyKey(),
        b.getStatus().name(),
        b.getShowtimeKey(),
        b.getMovieId(),
        b.getTheatreId(),
        b.getShowDate(),
        b.getShowTime(),
        seats,
        ticketAmount,
        b.getSnacksAmount(),
        b.getConvenienceFee(),
        b.getTaxAmount(),
        b.getTotalAmount(),
        snackItems,
        b.getHoldExpiresAt(),
        paymentProviderMode,
        message);
  }
}
