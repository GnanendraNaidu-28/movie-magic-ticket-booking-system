package com.moviemagic.api.dto;

import com.moviemagic.api.dto.SnackDtos.SnackOrderItemDto;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class BookingDtos {

  private BookingDtos() {}

  public record SeatAvailabilityResponse(
      String showtimeKey,
      String movieId,
      String theatreId,
      String date,
      String showtime,
      List<String> bookedSeatIds,
      List<String> lockedSeatIds,
      Map<String, Integer> pricingByCategory) {}

  public record CreateSeatHoldRequest(
      @NotBlank(message = "showtimeKey is required.") String showtimeKey,
      @NotBlank(message = "movieId is required.") String movieId,
      @NotBlank(message = "theatreId is required.") String theatreId,
      @NotBlank(message = "date is required.") String date,
      @NotBlank(message = "showtime is required.") String showtime,
      @NotEmpty(message = "Select at least one seat.")
          @Size(max = 8, message = "Maximum 8 seats allowed per booking.")
          List<String> seatIds,
      @Min(value = 1, message = "Total amount must be positive.")
          @Max(value = 50000, message = "Total amount exceeds limit.")
          Integer expectedTotalAmount,
      String idempotencyKey) {}

  public record SeatHoldResponse(
      String bookingDraftId,
      String idempotencyKey,
      String status,
      String showtimeKey,
      String movieId,
      String theatreId,
      String date,
      String showtime,
      List<String> seatIds,
      int ticketAmount,
      int snacksAmount,
      int convenienceFee,
      int taxAmount,
      int totalAmount,
      List<SnackOrderItemDto> snackItems,
      Instant holdExpiresAt,
      String paymentMode,
      String message) {}

  public record PaymentIntentRequest(
      @NotBlank(message = "bookingDraftId is required.") String bookingDraftId,
      String paymentMethod) {}
}
