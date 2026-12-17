package com.moviemagic.api.controller;

import com.moviemagic.api.dto.SnackDtos.BookingSnacksResponse;
import com.moviemagic.api.dto.SnackDtos.SaveBookingSnacksRequest;
import com.moviemagic.api.dto.SnackDtos.SnackCategoryDto;
import com.moviemagic.api.dto.SnackDtos.SnackProductDto;
import com.moviemagic.api.service.SnackService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class SnackController {

  private final SnackService snackService;

  public SnackController(SnackService snackService) {
    this.snackService = snackService;
  }

  @GetMapping("/snacks/categories")
  public ResponseEntity<List<SnackCategoryDto>> getCategories() {
    return ResponseEntity.ok(snackService.getCategories());
  }

  @GetMapping("/snacks")
  public ResponseEntity<List<SnackProductDto>> getSnacks(
      @RequestParam(value = "categoryId", required = false) String categoryId) {
    return ResponseEntity.ok(snackService.getSnacks(categoryId));
  }

  @GetMapping("/bookings/{draftId}/snacks")
  public ResponseEntity<BookingSnacksResponse> getBookingSnacks(@PathVariable String draftId) {
    return ResponseEntity.ok(snackService.getBookingSnacks(draftId));
  }

  @PostMapping("/bookings/{draftId}/snacks")
  public ResponseEntity<BookingSnacksResponse> saveBookingSnacks(
      @PathVariable String draftId, @Valid @RequestBody SaveBookingSnacksRequest request) {
    return ResponseEntity.ok(snackService.saveBookingSnacks(draftId, request));
  }

  @DeleteMapping("/bookings/{draftId}/snacks")
  public ResponseEntity<BookingSnacksResponse> clearBookingSnacks(@PathVariable String draftId) {
    return ResponseEntity.ok(snackService.clearBookingSnacks(draftId));
  }
}
