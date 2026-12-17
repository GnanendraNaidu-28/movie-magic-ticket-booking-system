package com.moviemagic.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;

public final class SnackDtos {

  private SnackDtos() {}

  public record SnackCategoryDto(String id, String name, String tagline, int displayOrder) {}

  public record SnackProductDto(
      String id,
      String categoryId,
      String name,
      String description,
      int price,
      String imageUrl,
      String fallbackImageUrl,
      boolean veg,
      boolean available,
      boolean popular,
      String badge,
      String servingInfo,
      int displayOrder) {}

  public record SnackCartItemInput(
      @NotBlank(message = "snackId is required.") String snackId,
      @NotNull(message = "quantity is required.")
          @Min(value = 0, message = "Quantity cannot be negative.")
          @Max(value = 20, message = "Maximum 20 units per snack item.")
          Integer quantity) {}

  public record SaveBookingSnacksRequest(
      @NotNull(message = "items list is required.")
          List<@Valid SnackCartItemInput> items) {}

  public record SnackOrderItemDto(
      String snackId,
      String name,
      String categoryId,
      int unitPrice,
      int quantity,
      int lineTotal) {}

  public record BookingSnacksResponse(
      String bookingDraftId,
      String bookingStatus,
      List<SnackOrderItemDto> items,
      int totalSnackItems,
      int ticketAmount,
      int snacksAmount,
      int convenienceFee,
      int taxAmount,
      int totalAmount,
      Instant holdExpiresAt,
      String message) {}
}
