package com.moviemagic.api.service;

import com.moviemagic.api.aws.AwsProperties;
import com.moviemagic.api.dto.SnackDtos.SnackOrderItemDto;
import com.moviemagic.api.entity.AuditLogEntity;
import com.moviemagic.api.entity.BookingEntity;
import com.moviemagic.api.entity.BookingStatus;
import com.moviemagic.api.entity.MovieEntity;
import com.moviemagic.api.entity.NotificationEntity;
import com.moviemagic.api.entity.PaymentEntity;
import com.moviemagic.api.entity.PlatformSettingsEntity;
import com.moviemagic.api.entity.SeatReservationEntity;
import com.moviemagic.api.entity.ShowtimeEntity;
import com.moviemagic.api.entity.SnackEntity;
import com.moviemagic.api.entity.SnackOrderEntity;
import com.moviemagic.api.entity.TheatreEntity;
import com.moviemagic.api.entity.UserEntity;
import com.moviemagic.api.exception.ApiException;
import com.moviemagic.api.notification.SnsNotificationService;
import com.moviemagic.api.repository.AuditLogRepository;
import com.moviemagic.api.repository.BookingRepository;
import com.moviemagic.api.repository.MovieRepository;
import com.moviemagic.api.repository.NotificationRepository;
import com.moviemagic.api.repository.PaymentRepository;
import com.moviemagic.api.repository.PlatformSettingsRepository;
import com.moviemagic.api.repository.SeatReservationRepository;
import com.moviemagic.api.repository.ShowtimeRepository;
import com.moviemagic.api.repository.SnackOrderRepository;
import com.moviemagic.api.repository.SnackRepository;
import com.moviemagic.api.repository.TheatreRepository;
import com.moviemagic.api.repository.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

  private final MovieRepository movieRepository;
  private final TheatreRepository theatreRepository;
  private final ShowtimeRepository showtimeRepository;
  private final BookingRepository bookingRepository;
  private final SeatReservationRepository seatReservationRepository;
  private final SnackRepository snackRepository;
  private final SnackOrderRepository snackOrderRepository;
  private final PaymentRepository paymentRepository;
  private final UserRepository userRepository;
  private final NotificationRepository notificationRepository;
  private final AuditLogRepository auditLogRepository;
  private final PlatformSettingsRepository settingsRepository;
  private final BookingService bookingService;
  private final SnsNotificationService snsNotificationService;
  private final AwsProperties awsProperties;
  private final String databaseMode;
  private final String paymentProviderMode;

  public AdminService(
      MovieRepository movieRepository,
      TheatreRepository theatreRepository,
      ShowtimeRepository showtimeRepository,
      BookingRepository bookingRepository,
      SeatReservationRepository seatReservationRepository,
      SnackRepository snackRepository,
      SnackOrderRepository snackOrderRepository,
      PaymentRepository paymentRepository,
      UserRepository userRepository,
      NotificationRepository notificationRepository,
      AuditLogRepository auditLogRepository,
      PlatformSettingsRepository settingsRepository,
      BookingService bookingService,
      SnsNotificationService snsNotificationService,
      AwsProperties awsProperties,
      @Value("${app.database.mode:local}") String databaseMode,
      @Value("${app.payment.provider-mode:TEST_UNCONFIGURED}") String paymentProviderMode) {
    this.movieRepository = movieRepository;
    this.theatreRepository = theatreRepository;
    this.showtimeRepository = showtimeRepository;
    this.bookingRepository = bookingRepository;
    this.seatReservationRepository = seatReservationRepository;
    this.snackRepository = snackRepository;
    this.snackOrderRepository = snackOrderRepository;
    this.paymentRepository = paymentRepository;
    this.userRepository = userRepository;
    this.notificationRepository = notificationRepository;
    this.auditLogRepository = auditLogRepository;
    this.settingsRepository = settingsRepository;
    this.bookingService = bookingService;
    this.snsNotificationService = snsNotificationService;
    this.awsProperties = awsProperties;
    this.databaseMode = databaseMode;
    this.paymentProviderMode = paymentProviderMode;
  }

  public Map<String, Object> getDashboardOverview() {
    List<MovieEntity> movies = movieRepository.findAll();
    List<BookingEntity> bookings = bookingRepository.findAll();
    String todayPrefix = LocalDate.now(ZoneOffset.UTC).toString();

    long nowShowing = movies.stream().filter(m -> "now_showing".equalsIgnoreCase(m.getStatus())).count();
    long upcoming = movies.stream().filter(m -> "upcoming".equalsIgnoreCase(m.getStatus())).count();
    long confirmed = bookings.stream().filter(b -> b.getStatus() == BookingStatus.CONFIRMED).count();
    long activeHolds = bookings.stream().filter(b -> b.getStatus() == BookingStatus.PENDING_PAYMENT).count();
    long todays =
        bookings.stream()
            .filter(b -> b.getCreatedAt() != null && b.getCreatedAt().toString().startsWith(todayPrefix))
            .count();
    long totalRevenue =
        bookings.stream()
            .filter(b -> b.getStatus() == BookingStatus.CONFIRMED)
            .mapToLong(BookingEntity::getTotalAmount)
            .sum();

    Map<String, Object> out = new LinkedHashMap<>();
    out.put("totalMovies", movies.size());
    out.put("nowShowingMovies", nowShowing);
    out.put("upcomingMovies", upcoming);
    out.put("totalTheatres", theatreRepository.count());
    out.put("totalShowtimes", showtimeRepository.count());
    out.put("totalCustomers", userRepository.count());
    out.put("totalBookings", bookings.size());
    out.put("confirmedBookings", confirmed);
    out.put("todaysBookings", todays);
    out.put("activeHolds", activeHolds);
    out.put("totalRevenue", totalRevenue);
    return out;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listBookings(String statusFilter) {
    Map<String, String> movieTitles =
        movieRepository.findAll().stream()
            .collect(Collectors.toMap(MovieEntity::getId, MovieEntity::getTitle, (a, b) -> a));
    Map<String, String> theatreNames =
        theatreRepository.findAll().stream()
            .collect(Collectors.toMap(TheatreEntity::getId, TheatreEntity::getName, (a, b) -> a));
    Map<Long, UserEntity> usersById =
        userRepository.findAll().stream()
            .collect(Collectors.toMap(UserEntity::getId, u -> u, (a, b) -> a));

    List<BookingEntity> bookings =
        (statusFilter != null && !statusFilter.isBlank() && !"all".equalsIgnoreCase(statusFilter))
            ? bookingRepository.findByStatusOrderByCreatedAtDesc(
                BookingStatus.valueOf(statusFilter.trim().toUpperCase()))
            : bookingRepository.findAllByOrderByCreatedAtDesc();

    List<Map<String, Object>> result = new ArrayList<>();
    for (BookingEntity b : bookings) {
      UserEntity customer = b.getUserId() != null ? usersById.get(b.getUserId()) : null;
      List<SnackOrderItemDto> snacks =
          snackOrderRepository
              .findByBookingDraftId(b.getBookingDraftId())
              .map(SnackOrderEntity::getItems)
              .orElse(List.of())
              .stream()
              .map(
                  i ->
                      new SnackOrderItemDto(
                          i.getSnackId(),
                          i.getSnackName(),
                          i.getCategoryId(),
                          i.getUnitPrice(),
                          i.getQuantity(),
                          i.getLineTotal()))
              .toList();

      Map<String, Object> row = new LinkedHashMap<>();
      row.put("bookingDraftId", b.getBookingDraftId());
      row.put("customerName", customer != null ? customer.getFullName() : "Guest Checkout");
      row.put("customerEmail", customer != null ? customer.getEmail() : "—");
      row.put("movieId", b.getMovieId());
      row.put("movieTitle", movieTitles.getOrDefault(b.getMovieId(), b.getMovieId()));
      row.put("theatreId", b.getTheatreId());
      row.put("theatreName", theatreNames.getOrDefault(b.getTheatreId(), b.getTheatreId()));
      row.put("date", b.getShowDate());
      row.put("showtime", b.getShowTime());
      row.put(
          "seatIds",
          b.getSeatIdsCsv() == null || b.getSeatIdsCsv().isBlank()
              ? List.of()
              : List.of(b.getSeatIdsCsv().split(",")));
      row.put("snackItems", snacks);
      row.put("ticketAmount", b.getTicketAmount());
      row.put("snacksAmount", b.getSnacksAmount());
      row.put("totalAmount", b.getTotalAmount());
      row.put("status", b.getStatus().name());
      row.put("razorpayOrderId", b.getRazorpayOrderId());
      row.put("razorpayPaymentId", b.getRazorpayPaymentId());
      row.put("createdAt", b.getCreatedAt());
      result.add(row);
    }
    return result;
  }

  @Transactional
  public Map<String, Object> updateBookingStatus(String draftId, String status, String reason, String actor) {
    if ("CANCELLED".equalsIgnoreCase(status)) {
      bookingService.cancelBooking(draftId, null, true, reason);
    } else {
      BookingEntity b =
          bookingRepository
              .findByBookingDraftId(draftId)
              .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found."));
      b.setStatus(BookingStatus.valueOf(status.trim().toUpperCase()));
      b.setFailureReason(reason);
      bookingRepository.save(b);
    }
    recordAudit(actor, "BOOKING_STATUS_UPDATED", draftId, "status=" + status);
    return Map.of("bookingDraftId", draftId, "status", status.toUpperCase());
  }

  public List<Map<String, Object>> listCustomers() {
    List<BookingEntity> allBookings = bookingRepository.findAll();
    Map<Long, List<BookingEntity>> bookingsByUser = new HashMap<>();
    for (BookingEntity b : allBookings) {
      if (b.getUserId() != null) {
        bookingsByUser.computeIfAbsent(b.getUserId(), k -> new ArrayList<>()).add(b);
      }
    }

    return userRepository.findAll().stream()
        .map(
            u -> {
              List<BookingEntity> ub = bookingsByUser.getOrDefault(u.getId(), List.of());
              long spend =
                  ub.stream()
                      .filter(b -> b.getStatus() == BookingStatus.CONFIRMED)
                      .mapToLong(BookingEntity::getTotalAmount)
                      .sum();
              Map<String, Object> row = new LinkedHashMap<>();
              row.put("id", u.getId());
              row.put("username", u.getUsername());
              row.put("fullName", u.getFullName());
              row.put("email", u.getEmail());
              row.put("role", u.getRole().name());
              row.put("bookingCount", ub.size());
              row.put("totalSpend", spend);
              row.put("createdAt", u.getCreatedAt());
              return row;
            })
        .toList();
  }

  public Map<String, Object> getAnalytics() {
    List<BookingEntity> bookings = bookingRepository.findAll();
    Map<String, String> movieTitles =
        movieRepository.findAll().stream()
            .collect(Collectors.toMap(MovieEntity::getId, MovieEntity::getTitle, (a, b) -> a));
    Map<String, String> theatreNames =
        theatreRepository.findAll().stream()
            .collect(Collectors.toMap(TheatreEntity::getId, TheatreEntity::getName, (a, b) -> a));

    Map<String, Long> revByMovie = new HashMap<>();
    Map<String, Long> revByTheatre = new HashMap<>();
    Map<String, Long> revByMonth = new LinkedHashMap<>();
    Map<String, Long> countByStatus = new LinkedHashMap<>();

    for (BookingEntity b : bookings) {
      countByStatus.merge(b.getStatus().name(), 1L, Long::sum);
      if (b.getStatus() == BookingStatus.CONFIRMED) {
        String mTitle = movieTitles.getOrDefault(b.getMovieId(), b.getMovieId());
        String tName = theatreNames.getOrDefault(b.getTheatreId(), b.getTheatreId());
        String month =
            b.getShowDate() != null && b.getShowDate().length() >= 7
                ? b.getShowDate().substring(0, 7)
                : "Current";
        revByMovie.merge(mTitle, (long) b.getTotalAmount(), Long::sum);
        revByTheatre.merge(tName, (long) b.getTotalAmount(), Long::sum);
        revByMonth.merge(month, (long) b.getTotalAmount(), Long::sum);
      }
    }

    List<Map<String, Object>> popularMovies =
        revByMovie.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .limit(8)
            .map(e -> Map.<String, Object>of("label", e.getKey(), "value", e.getValue()))
            .toList();

    List<Map<String, Object>> theatrePerformance =
        revByTheatre.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .limit(8)
            .map(e -> Map.<String, Object>of("label", e.getKey(), "value", e.getValue()))
            .toList();

    List<Map<String, Object>> monthlyRevenue =
        revByMonth.entrySet().stream()
            .map(e -> Map.<String, Object>of("label", e.getKey(), "value", e.getValue()))
            .toList();

    List<Map<String, Object>> bookingTrends =
        countByStatus.entrySet().stream()
            .map(e -> Map.<String, Object>of("label", e.getKey(), "value", e.getValue()))
            .toList();

    Map<String, Object> out = new LinkedHashMap<>();
    out.put("popularMovies", popularMovies);
    out.put("theatrePerformance", theatrePerformance);
    out.put("monthlyRevenue", monthlyRevenue);
    out.put("bookingTrends", bookingTrends);
    return out;
  }

  public List<PaymentEntity> listPayments() {
    return paymentRepository.findAllByOrderByCreatedAtDesc();
  }

  public List<NotificationEntity> listNotifications() {
    return notificationRepository.findTop100ByOrderByCreatedAtDesc();
  }

  public NotificationEntity sendAdminNotification(
      String topic, String subject, String message, String actor) {
    NotificationEntity n = snsNotificationService.publish(topic, "ADMIN_DISPATCH", subject, message);
    recordAudit(actor, "NOTIFICATION_DISPATCHED", n.getId(), "topic=" + topic);
    return n;
  }

  public List<AuditLogEntity> listAuditLogs() {
    return auditLogRepository.findTop100ByOrderByCreatedAtDesc();
  }

  public Map<String, Object> getSettings() {
    PlatformSettingsEntity s = settingsRepository.findById(1L).orElse(new PlatformSettingsEntity());
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("convenienceFeePerTicket", s.getConvenienceFeePerTicket());
    out.put("taxPercent", s.getTaxPercent());
    out.put("holdTtlSeconds", s.getHoldTtlSeconds());
    out.put("cancellationCutoffHours", s.getCancellationCutoffHours());
    out.put("databaseMode", databaseMode);
    out.put("paymentProviderMode", paymentProviderMode);
    out.put("dynamoDbEnabled", awsProperties.getDynamodb().isEnabled());
    out.put("snsEnabled", awsProperties.getSns().isEnabled());
    out.put("cloudWatchEnabled", awsProperties.getCloudwatch().isEnabled());
    out.put("s3Enabled", awsProperties.getS3().isEnabled());
    return out;
  }

  @Transactional
  public Map<String, Object> updateSettings(Map<String, Object> body, String actor) {
    PlatformSettingsEntity s = settingsRepository.findById(1L).orElse(new PlatformSettingsEntity());
    if (body.containsKey("convenienceFeePerTicket")) {
      s.setConvenienceFeePerTicket(Math.max(0, ((Number) body.get("convenienceFeePerTicket")).intValue()));
    }
    if (body.containsKey("taxPercent")) {
      s.setTaxPercent(Math.max(0, Math.min(30, ((Number) body.get("taxPercent")).intValue())));
    }
    if (body.containsKey("holdTtlSeconds")) {
      s.setHoldTtlSeconds(Math.max(60, Math.min(1800, ((Number) body.get("holdTtlSeconds")).intValue())));
    }
    if (body.containsKey("cancellationCutoffHours")) {
      s.setCancellationCutoffHours(Math.max(0, Math.min(48, ((Number) body.get("cancellationCutoffHours")).intValue())));
    }
    settingsRepository.save(s);
    recordAudit(actor, "SETTINGS_UPDATED", "platform", "Updated booking & policy settings");
    return getSettings();
  }

  @Transactional
  public TheatreEntity saveTheatre(String id, Map<String, String> body, String actor) {
    String resolvedId =
        id != null && !id.isBlank()
            ? id.trim()
            : (body.get("id") != null && !body.get("id").isBlank()
                ? body.get("id").trim()
                : "tht-" + UUID.randomUUID().toString().substring(0, 6));
    TheatreEntity t = theatreRepository.findById(resolvedId).orElse(new TheatreEntity());
    t.setId(resolvedId);
    t.setName(requireText(body.get("name"), "Theatre name"));
    t.setCity(requireText(body.get("city"), "City"));
    t.setArea(requireText(body.get("area"), "Area"));
    t.setScreenName(requireText(body.get("screenName"), "Screen name"));
    t.setShowtimesCsv(requireText(body.get("showtimesCsv"), "Showtimes CSV"));
    TheatreEntity saved = theatreRepository.save(t);
    recordAudit(actor, "THEATRE_SAVED", saved.getId(), saved.getName());
    return saved;
  }

  @Transactional
  public void deleteTheatre(String id, String actor) {
    if (!theatreRepository.existsById(id)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Theatre not found.");
    }
    theatreRepository.deleteById(id);
    recordAudit(actor, "THEATRE_DELETED", id, "Removed theatre");
  }

  @Transactional
  public ShowtimeEntity createShowtime(Map<String, Object> body, String actor) {
    String movieId = requireText((String) body.get("movieId"), "movieId");
    String theatreId = requireText((String) body.get("theatreId"), "theatreId");
    String showDate = requireText((String) body.get("showDate"), "showDate");
    String showTime = requireText((String) body.get("showTime"), "showTime");
    String key = movieId + "__" + theatreId + "__" + showDate + "__" + showTime.replace(" ", "");

    ShowtimeEntity st = showtimeRepository.findByShowtimeKey(key).orElse(new ShowtimeEntity());
    st.setShowtimeKey(key);
    st.setMovieId(movieId);
    st.setTheatreId(theatreId);
    st.setShowDate(showDate);
    st.setShowTime(showTime);
    st.setRegularPrice(((Number) body.getOrDefault("regularPrice", 180)).intValue());
    st.setPremiumPrice(((Number) body.getOrDefault("premiumPrice", 260)).intValue());
    st.setReclinerPrice(((Number) body.getOrDefault("reclinerPrice", 420)).intValue());
    ShowtimeEntity saved = showtimeRepository.save(st);
    recordAudit(actor, "SHOWTIME_CREATED", key, showDate + " " + showTime);
    return saved;
  }

  @Transactional
  public void deleteShowtime(Long id, String actor) {
    if (!showtimeRepository.existsById(id)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Showtime not found.");
    }
    showtimeRepository.deleteById(id);
    recordAudit(actor, "SHOWTIME_DELETED", String.valueOf(id), "Deleted showtime");
  }

  @Transactional
  public SnackEntity saveSnack(String id, Map<String, Object> body, String actor) {
    String resolvedId =
        id != null && !id.isBlank()
            ? id.trim()
            : (body.get("id") != null && !String.valueOf(body.get("id")).isBlank()
                ? String.valueOf(body.get("id")).trim()
                : "snk-" + UUID.randomUUID().toString().substring(0, 6));
    SnackEntity s = snackRepository.findById(resolvedId).orElse(new SnackEntity());
    s.setId(resolvedId);
    s.setName(requireText((String) body.get("name"), "Snack name"));
    s.setCategoryId(requireText((String) body.get("categoryId"), "Category"));
    s.setDescription(requireText((String) body.get("description"), "Description"));
    s.setPrice(((Number) body.getOrDefault("price", 100)).intValue());
    s.setImageUrl((String) body.getOrDefault("imageUrl", "images/snacks/classic-popcorn.jpg"));
    if (s.getFallbackImageUrl() == null || s.getFallbackImageUrl().isBlank()) {
      s.setFallbackImageUrl("images/snacks/fallback-snack.svg");
    }
    s.setServingInfo((String) body.getOrDefault("servingInfo", "Standard Serve"));
    s.setVeg(Boolean.TRUE.equals(body.getOrDefault("veg", Boolean.TRUE)));
    s.setAvailable(Boolean.TRUE.equals(body.getOrDefault("available", Boolean.TRUE)));
    if (s.getDisplayOrder() == 0) {
      s.setDisplayOrder((int) snackRepository.count() + 1);
    }
    SnackEntity saved = snackRepository.save(s);
    recordAudit(actor, "SNACK_SAVED", saved.getId(), saved.getName());
    return saved;
  }

  @Transactional
  public void deleteSnack(String id, String actor) {
    if (!snackRepository.existsById(id)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Snack not found.");
    }
    snackRepository.deleteById(id);
    recordAudit(actor, "SNACK_DELETED", id, "Deleted snack product");
  }

  @Transactional
  public Map<String, Object> releaseHeldSeats(String showtimeKey, List<String> seatIds, String actor) {
    List<SeatReservationEntity> active =
        seatReservationRepository.findByShowtimeKeyAndActiveSeatLockIsNotNull(showtimeKey);
    int released = 0;
    for (SeatReservationEntity r : active) {
      if ("HELD".equalsIgnoreCase(r.getStatus())
          && (seatIds == null || seatIds.isEmpty() || seatIds.contains(r.getSeatId()))) {
        r.setStatus("RELEASED");
        r.setActiveSeatLock(null);
        seatReservationRepository.save(r);
        released++;
      }
    }
    recordAudit(actor, "SEATS_RELEASED", showtimeKey, "releasedCount=" + released);
    return Map.of("showtimeKey", showtimeKey, "releasedCount", released);
  }

  public void recordAudit(String actor, String action, String targetId, String details) {
    AuditLogEntity log = new AuditLogEntity();
    log.setActor(actor != null ? actor : "admin");
    log.setAction(action);
    log.setTargetId(targetId);
    log.setDetails(details);
    auditLogRepository.save(log);
  }

  private String requireText(String val, String field) {
    if (val == null || val.isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, field + " is required.");
    }
    return val.trim();
  }
}
