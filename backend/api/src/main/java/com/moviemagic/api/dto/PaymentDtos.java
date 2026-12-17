package com.moviemagic.api.dto;

import com.moviemagic.api.dto.SnackDtos.SnackOrderItemDto;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;

public final class PaymentDtos {

  private PaymentDtos() {}

  public record PaymentConfigResponse(
      String providerMode,
      boolean razorpayConfigured,
      String razorpayKeyId,
      boolean livePaymentsEnabled,
      String currency,
      String message) {}

  public record CreatePaymentOrderRequest(
      @NotBlank(message = "bookingDraftId is required.") String bookingDraftId,
      String idempotencyKey) {}

  public record PaymentOrderResponse(
      String paymentReference,
      String bookingDraftId,
      String razorpayOrderId,
      String razorpayKeyId,
      int amountPaise,
      int amountInr,
      int ticketAmount,
      int snacksAmount,
      int convenienceFee,
      int taxAmount,
      String currency,
      String status,
      Instant holdExpiresAt,
      String movieTitle,
      String theatreName,
      String showDate,
      String showTime,
      List<String> seatIds,
      List<SnackOrderItemDto> snackItems) {}

  public record VerifyPaymentRequest(
      @NotBlank(message = "bookingDraftId is required.") String bookingDraftId,
      @NotBlank(message = "razorpayOrderId is required.") String razorpayOrderId,
      @NotBlank(message = "razorpayPaymentId is required.") String razorpayPaymentId,
      @NotBlank(message = "razorpaySignature is required.") String razorpaySignature) {}

  public record VerifyPaymentResponse(
      String paymentReference,
      String bookingDraftId,
      String bookingStatus,
      String paymentStatus,
      String razorpayOrderId,
      String razorpayPaymentId,
      boolean idempotent,
      Instant confirmedAt,
      List<String> seatIds,
      List<SnackOrderItemDto> snackItems,
      int ticketAmount,
      int snacksAmount,
      int convenienceFee,
      int taxAmount,
      int totalAmount,
      String message) {}

  public record FailPaymentRequest(
      @NotBlank(message = "bookingDraftId is required.") String bookingDraftId,
      String razorpayOrderId,
      String reason,
      Boolean releaseSeats) {}
}
