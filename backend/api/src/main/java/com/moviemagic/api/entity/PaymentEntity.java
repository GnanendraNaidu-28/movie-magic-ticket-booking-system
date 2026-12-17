package com.moviemagic.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "payments")
public class PaymentEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "payment_reference", nullable = false, unique = true, length = 60)
  private String paymentReference;

  @Column(name = "booking_draft_id", nullable = false, length = 60)
  private String bookingDraftId;

  @Column(name = "razorpay_order_id", nullable = false, unique = true, length = 80)
  private String razorpayOrderId;

  @Column(name = "razorpay_payment_id", unique = true, length = 80)
  private String razorpayPaymentId;

  @Column(name = "razorpay_signature", length = 255)
  private String razorpaySignature;

  @Column(name = "amount_paise", nullable = false)
  private int amountPaise;

  @Column(nullable = false, length = 10)
  private String currency = "INR";

  @Column(nullable = false, length = 30)
  private String status = "CREATED"; // CREATED | CAPTURED | FAILED | EXPIRED

  @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
  private String idempotencyKey;

  @Column(name = "verified_via", length = 40)
  private String verifiedVia; // CHECKOUT_CALLBACK | WEBHOOK

  @Column(name = "failure_reason", length = 255)
  private String failureReason;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    if (createdAt == null) createdAt = now;
    updatedAt = now;
  }

  @PreUpdate
  void onUpdate() {
    updatedAt = Instant.now();
  }

  public Long getId() {
    return id;
  }

  public String getPaymentReference() {
    return paymentReference;
  }

  public void setPaymentReference(String paymentReference) {
    this.paymentReference = paymentReference;
  }

  public String getBookingDraftId() {
    return bookingDraftId;
  }

  public void setBookingDraftId(String bookingDraftId) {
    this.bookingDraftId = bookingDraftId;
  }

  public String getRazorpayOrderId() {
    return razorpayOrderId;
  }

  public void setRazorpayOrderId(String razorpayOrderId) {
    this.razorpayOrderId = razorpayOrderId;
  }

  public String getRazorpayPaymentId() {
    return razorpayPaymentId;
  }

  public void setRazorpayPaymentId(String razorpayPaymentId) {
    this.razorpayPaymentId = razorpayPaymentId;
  }

  public String getRazorpaySignature() {
    return razorpaySignature;
  }

  public void setRazorpaySignature(String razorpaySignature) {
    this.razorpaySignature = razorpaySignature;
  }

  public int getAmountPaise() {
    return amountPaise;
  }

  public void setAmountPaise(int amountPaise) {
    this.amountPaise = amountPaise;
  }

  public String getCurrency() {
    return currency;
  }

  public void setCurrency(String currency) {
    this.currency = currency;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public String getIdempotencyKey() {
    return idempotencyKey;
  }

  public void setIdempotencyKey(String idempotencyKey) {
    this.idempotencyKey = idempotencyKey;
  }

  public String getVerifiedVia() {
    return verifiedVia;
  }

  public void setVerifiedVia(String verifiedVia) {
    this.verifiedVia = verifiedVia;
  }

  public String getFailureReason() {
    return failureReason;
  }

  public void setFailureReason(String failureReason) {
    this.failureReason = failureReason;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
