package com.moviemagic.api.repository;

import com.moviemagic.api.entity.BookingEntity;
import com.moviemagic.api.entity.BookingStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingRepository extends JpaRepository<BookingEntity, Long> {
  Optional<BookingEntity> findByBookingDraftId(String bookingDraftId);
  Optional<BookingEntity> findByIdempotencyKey(String idempotencyKey);
  Optional<BookingEntity> findByRazorpayOrderId(String razorpayOrderId);
  List<BookingEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
  List<BookingEntity> findAllByOrderByCreatedAtDesc();
  List<BookingEntity> findByStatusOrderByCreatedAtDesc(BookingStatus status);
  List<BookingEntity> findByStatusAndHoldExpiresAtBefore(BookingStatus status, Instant cutoff);
}
