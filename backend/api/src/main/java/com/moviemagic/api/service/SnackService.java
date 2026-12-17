package com.moviemagic.api.service;

import com.moviemagic.api.dto.SnackDtos.BookingSnacksResponse;
import com.moviemagic.api.dto.SnackDtos.SaveBookingSnacksRequest;
import com.moviemagic.api.dto.SnackDtos.SnackCartItemInput;
import com.moviemagic.api.dto.SnackDtos.SnackCategoryDto;
import com.moviemagic.api.dto.SnackDtos.SnackOrderItemDto;
import com.moviemagic.api.dto.SnackDtos.SnackProductDto;
import com.moviemagic.api.entity.BookingEntity;
import com.moviemagic.api.entity.BookingStatus;
import com.moviemagic.api.entity.SnackCategoryEntity;
import com.moviemagic.api.entity.SnackEntity;
import com.moviemagic.api.entity.SnackOrderEntity;
import com.moviemagic.api.entity.SnackOrderItemEntity;
import com.moviemagic.api.exception.ApiException;
import com.moviemagic.api.repository.BookingRepository;
import com.moviemagic.api.repository.SeatReservationRepository;
import com.moviemagic.api.repository.SnackCategoryRepository;
import com.moviemagic.api.repository.SnackOrderRepository;
import com.moviemagic.api.repository.SnackRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SnackService {

  private static final Logger log = LoggerFactory.getLogger(SnackService.class);

  private final SnackCategoryRepository categoryRepository;
  private final SnackRepository snackRepository;
  private final SnackOrderRepository snackOrderRepository;
  private final BookingRepository bookingRepository;
  private final SeatReservationRepository seatReservationRepository;
  private final BookingService bookingService;
  private final int convenienceFeePerTicket;
  private final int taxPercent;

  public SnackService(
      SnackCategoryRepository categoryRepository,
      SnackRepository snackRepository,
      SnackOrderRepository snackOrderRepository,
      BookingRepository bookingRepository,
      SeatReservationRepository seatReservationRepository,
      BookingService bookingService,
      @Value("${app.booking.convenience-fee-per-ticket:0}") int convenienceFeePerTicket,
      @Value("${app.booking.tax-percent:0}") int taxPercent) {
    this.categoryRepository = categoryRepository;
    this.snackRepository = snackRepository;
    this.snackOrderRepository = snackOrderRepository;
    this.bookingRepository = bookingRepository;
    this.seatReservationRepository = seatReservationRepository;
    this.bookingService = bookingService;
    this.convenienceFeePerTicket = convenienceFeePerTicket;
    this.taxPercent = taxPercent;
  }

  public List<SnackCategoryDto> getCategories() {
    return categoryRepository.findAllByOrderByDisplayOrderAsc().stream()
        .map(this::toCategoryDto)
        .toList();
  }

  public List<SnackProductDto> getSnacks(String categoryId) {
    List<SnackEntity> entities =
        (categoryId != null && !categoryId.isBlank() && !"all".equalsIgnoreCase(categoryId.trim()))
            ? snackRepository.findByCategoryIdOrderByDisplayOrderAsc(categoryId.trim().toLowerCase())
            : snackRepository.findAllByOrderByDisplayOrderAsc();
    return entities.stream().map(this::toProductDto).toList();
  }

  @Transactional
  public BookingSnacksResponse getBookingSnacks(String draftId) {
    BookingEntity booking = findActiveOrReadableBooking(draftId, false);
    SnackOrderEntity order = snackOrderRepository.findByBookingDraftId(booking.getBookingDraftId()).orElse(null);
    return toResponse(booking, order, "Booking snacks retrieved.");
  }

  @Transactional
  public BookingSnacksResponse saveBookingSnacks(String draftId, SaveBookingSnacksRequest req) {
    bookingService.expireStaleBookingHolds();
    BookingEntity booking = findActiveOrReadableBooking(draftId, true);

    Map<String, Integer> mergedQtyById = new LinkedHashMap<>();
    if (req != null && req.items() != null) {
      for (SnackCartItemInput input : req.items()) {
        if (input == null || input.snackId() == null) continue;
        String id = input.snackId().trim();
        int qty = input.quantity() == null ? 0 : input.quantity();
        if (qty < 0) {
          throw new ApiException(HttpStatus.BAD_REQUEST, "Quantity cannot be negative for " + id);
        }
        if (qty == 0) continue;
        mergedQtyById.merge(id, qty, Integer::sum);
      }
    }

    Map<String, SnackEntity> catalogById =
        snackRepository.findAllById(mergedQtyById.keySet()).stream()
            .collect(Collectors.toMap(SnackEntity::getId, Function.identity()));

    SnackOrderEntity order =
        snackOrderRepository
            .findByBookingDraftId(booking.getBookingDraftId())
            .orElseGet(
                () -> {
                  SnackOrderEntity created = new SnackOrderEntity();
                  created.setBookingDraftId(booking.getBookingDraftId());
                  return created;
                });

    order.getItems().clear();
    int totalItems = 0;
    int snacksSubtotal = 0;

    for (Map.Entry<String, Integer> entry : mergedQtyById.entrySet()) {
      String snackId = entry.getKey();
      int qty = entry.getValue();
      if (qty > 20) {
        throw new ApiException(
            HttpStatus.BAD_REQUEST, "Maximum 20 units allowed per snack item (" + snackId + ").");
      }
      SnackEntity product = catalogById.get(snackId);
      if (product == null) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown snack item: " + snackId);
      }
      if (!product.isAvailable() || product.getPrice() <= 0) {
        throw new ApiException(
            HttpStatus.CONFLICT, product.getName() + " is currently unavailable.");
      }

      int lineTotal = product.getPrice() * qty;
      SnackOrderItemEntity line = new SnackOrderItemEntity();
      line.setSnackOrder(order);
      line.setSnackId(product.getId());
      line.setSnackName(product.getName());
      line.setCategoryId(product.getCategoryId());
      line.setUnitPrice(product.getPrice());
      line.setQuantity(qty);
      line.setLineTotal(lineTotal);
      order.getItems().add(line);

      totalItems += qty;
      snacksSubtotal += lineTotal;
    }

    order.setStatus(totalItems == 0 ? "SKIPPED" : "ACTIVE");
    order.setTotalItems(totalItems);
    order.setSnacksSubtotal(snacksSubtotal);
    snackOrderRepository.save(order);

    int ticketAmount =
        booking.getTicketAmount() > 0 ? booking.getTicketAmount() : booking.getTotalAmount();
    int seatCount =
        booking.getSeatIdsCsv() == null || booking.getSeatIdsCsv().isBlank()
            ? 0
            : booking.getSeatIdsCsv().split(",").length;
    int convenienceFee = Math.max(0, convenienceFeePerTicket) * seatCount;
    int taxAmount =
        taxPercent > 0
            ? (int) Math.round((ticketAmount + snacksSubtotal + convenienceFee) * (taxPercent / 100.0))
            : 0;
    int finalTotal = ticketAmount + snacksSubtotal + convenienceFee + taxAmount;

    booking.setTicketAmount(ticketAmount);
    booking.setSnacksAmount(snacksSubtotal);
    booking.setConvenienceFee(convenienceFee);
    booking.setTaxAmount(taxAmount);
    booking.setTotalAmount(finalTotal);
    bookingRepository.save(booking);

    log.info(
        "Updated snacks for draftId={} items={} snacksSubtotal={} finalTotal={}",
        booking.getBookingDraftId(),
        totalItems,
        snacksSubtotal,
        finalTotal);

    return toResponse(
        booking,
        order,
        totalItems == 0
            ? "Snacks cleared. Only ticket amount remains."
            : "Snacks selection saved to booking.");
  }

  @Transactional
  public BookingSnacksResponse clearBookingSnacks(String draftId) {
    return saveBookingSnacks(draftId, new SaveBookingSnacksRequest(List.of()));
  }

  private BookingEntity findActiveOrReadableBooking(String rawDraftId, boolean requireEditable) {
    String draftId = rawDraftId == null ? "" : rawDraftId.trim();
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

    if (requireEditable) {
      if (booking.getStatus() == BookingStatus.EXPIRED) {
        throw new ApiException(
            HttpStatus.GONE, "Your 5-minute seat hold has expired. Please select seats again.");
      }
      if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
        throw new ApiException(
            HttpStatus.CONFLICT,
            "Snacks cannot be modified because booking status is " + booking.getStatus().name() + ".");
      }
    }
    return booking;
  }

  private SnackCategoryDto toCategoryDto(SnackCategoryEntity c) {
    return new SnackCategoryDto(c.getId(), c.getName(), c.getTagline(), c.getDisplayOrder());
  }

  private SnackProductDto toProductDto(SnackEntity s) {
    return new SnackProductDto(
        s.getId(),
        s.getCategoryId(),
        s.getName(),
        s.getDescription(),
        s.getPrice(),
        s.getImageUrl(),
        s.getFallbackImageUrl(),
        s.isVeg(),
        s.isAvailable(),
        s.isPopular(),
        s.getBadge(),
        s.getServingInfo(),
        s.getDisplayOrder());
  }

  private BookingSnacksResponse toResponse(
      BookingEntity booking, SnackOrderEntity order, String message) {
    List<SnackOrderItemDto> itemDtos = new ArrayList<>();
    int totalItems = 0;
    if (order != null && order.getItems() != null) {
      for (SnackOrderItemEntity item : order.getItems()) {
        itemDtos.add(
            new SnackOrderItemDto(
                item.getSnackId(),
                item.getSnackName(),
                item.getCategoryId(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getLineTotal()));
        totalItems += item.getQuantity();
      }
    }
    int ticketAmount =
        booking.getTicketAmount() > 0 ? booking.getTicketAmount() : booking.getTotalAmount();
    return new BookingSnacksResponse(
        booking.getBookingDraftId(),
        booking.getStatus().name(),
        itemDtos,
        totalItems,
        ticketAmount,
        booking.getSnacksAmount(),
        booking.getConvenienceFee(),
        booking.getTaxAmount(),
        booking.getTotalAmount(),
        booking.getHoldExpiresAt(),
        message);
  }
}
