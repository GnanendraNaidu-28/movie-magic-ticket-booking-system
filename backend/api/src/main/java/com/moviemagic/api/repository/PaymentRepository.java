package com.moviemagic.api.repository;

import com.moviemagic.api.entity.PaymentEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<PaymentEntity, Long> {
  Optional<PaymentEntity> findByRazorpayOrderId(String razorpayOrderId);
  Optional<PaymentEntity> findByRazorpayPaymentId(String razorpayPaymentId);
  Optional<PaymentEntity> findByIdempotencyKey(String idempotencyKey);
  Optional<PaymentEntity> findFirstByBookingDraftIdAndStatusOrderByCreatedAtDesc(
      String bookingDraftId, String status);
  List<PaymentEntity> findByBookingDraftIdOrderByCreatedAtDesc(String bookingDraftId);
  List<PaymentEntity> findAllByOrderByCreatedAtDesc();
}
