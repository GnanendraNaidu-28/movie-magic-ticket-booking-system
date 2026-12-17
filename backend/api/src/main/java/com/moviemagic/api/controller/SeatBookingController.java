package com.moviemagic.api.controller;

import com.moviemagic.api.dto.BookingDtos.CreateSeatHoldRequest;
import com.moviemagic.api.dto.BookingDtos.SeatAvailabilityResponse;
import com.moviemagic.api.dto.BookingDtos.SeatHoldResponse;
import com.moviemagic.api.entity.Role;
import com.moviemagic.api.entity.UserEntity;
import com.moviemagic.api.entity.WatchlistEntity;
import com.moviemagic.api.repository.UserRepository;
import com.moviemagic.api.repository.WatchlistRepository;
import com.moviemagic.api.service.BookingService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class SeatBookingController {

  private final BookingService bookingService;
  private final UserRepository userRepository;
  private final WatchlistRepository watchlistRepository;

  public SeatBookingController(
      BookingService bookingService,
      UserRepository userRepository,
      WatchlistRepository watchlistRepository) {
    this.bookingService = bookingService;
    this.userRepository = userRepository;
    this.watchlistRepository = watchlistRepository;
  }

  @GetMapping("/shows/{showtimeKey}/seats")
  public ResponseEntity<SeatAvailabilityResponse> getShowSeats(@PathVariable String showtimeKey) {
    return ResponseEntity.ok(bookingService.getSeatAvailability(showtimeKey));
  }

  @PostMapping({"/bookings/holds", "/bookings"})
  public ResponseEntity<SeatHoldResponse> createHold(
      @Valid @RequestBody CreateSeatHoldRequest request,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      Authentication authentication) {
    Long userId = resolveUserId(authentication);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(bookingService.createPendingHold(request, idempotencyKey, userId));
  }

  @GetMapping("/bookings/{draftId}")
  public ResponseEntity<SeatHoldResponse> getBooking(@PathVariable String draftId) {
    return ResponseEntity.ok(bookingService.getBookingByDraftId(draftId));
  }

  @DeleteMapping("/bookings/{draftId}")
  public ResponseEntity<SeatHoldResponse> releaseBookingHold(@PathVariable String draftId) {
    return ResponseEntity.ok(bookingService.releaseHold(draftId));
  }

  @PostMapping("/bookings/{draftId}/cancel")
  public ResponseEntity<SeatHoldResponse> cancelBooking(
      @PathVariable String draftId,
      @RequestBody(required = false) Map<String, String> body,
      Authentication authentication) {
    UserEntity user = resolveUser(authentication);
    Long userId = user != null ? user.getId() : null;
    boolean isAdmin = user != null && user.getRole() == Role.ROLE_ADMIN;
    String reason = body != null ? body.get("reason") : "Customer requested cancellation";
    return ResponseEntity.ok(bookingService.cancelBooking(draftId, userId, isAdmin, reason));
  }

  @GetMapping({"/users/me/bookings", "/bookings/my"})
  public ResponseEntity<List<SeatHoldResponse>> myBookings(Authentication authentication) {
    Long userId = resolveUserId(authentication);
    if (userId == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    return ResponseEntity.ok(bookingService.getBookingsForUser(userId));
  }

  @GetMapping("/users/me/watchlist")
  public ResponseEntity<List<String>> myWatchlist(Authentication authentication) {
    Long userId = resolveUserId(authentication);
    if (userId == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    return ResponseEntity.ok(
        watchlistRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
            .map(WatchlistEntity::getMovieId)
            .toList());
  }

  @PostMapping("/users/me/watchlist/{movieId}")
  public ResponseEntity<Map<String, Object>> toggleWatchlist(
      @PathVariable String movieId, Authentication authentication) {
    Long userId = resolveUserId(authentication);
    if (userId == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    Optional<WatchlistEntity> existing = watchlistRepository.findByUserIdAndMovieId(userId, movieId);
    boolean saved;
    if (existing.isPresent()) {
      watchlistRepository.delete(existing.get());
      saved = false;
    } else {
      WatchlistEntity item = new WatchlistEntity();
      item.setUserId(userId);
      item.setMovieId(movieId);
      watchlistRepository.save(item);
      saved = true;
    }
    return ResponseEntity.ok(Map.of("movieId", movieId, "saved", saved));
  }

  private UserEntity resolveUser(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()) return null;
    return userRepository.findByEmailIgnoreCase(authentication.getName()).orElse(null);
  }

  private Long resolveUserId(Authentication authentication) {
    UserEntity u = resolveUser(authentication);
    return u != null ? u.getId() : null;
  }
}
