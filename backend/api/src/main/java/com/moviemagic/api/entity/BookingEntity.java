package com.moviemagic.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "bookings")
public class BookingEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "booking_draft_id", nullable = false, unique = true, length = 60)
  private String bookingDraftId;

  @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
  private String idempotencyKey;

  @Column(name = "user_id")
  private Long userId;

  @Column(name = "showtime_key", nullable = false, length = 160)
  private String showtimeKey;

  @Column(name = "movie_id", nullable = false, length = 40)
  private String movieId;

  @Column(name = "theatre_id", nullable = false, length = 40)
  private String theatreId;

  @Column(name = "show_date", nullable = false, length = 20)
  private String showDate;

  @Column(name = "show_time", nullable = false, length = 30)
  private String showTime;

  @Column(name = "seat_ids_csv", nullable = false, length = 255)
  private String seatIdsCsv;

  @Column(name = "ticket_amount", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
  private int ticketAmount;

  @Column(name = "snacks_amount", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
  private int snacksAmount;

  @Column(name = "convenience_fee", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
  private int convenienceFee;

  @Column(name = "tax_amount", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
  private int taxAmount;

  @Column(name = "total_amount", nullable = false)
  private int totalAmount;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private BookingStatus status = BookingStatus.PENDING_PAYMENT;

  @Column(name = "hold_expires_at", nullable = false)
  private Instant holdExpiresAt;

  @Column(name = "razorpay_order_id", length = 80)
  private String razorpayOrderId;

  @Column(name = "razorpay_payment_id", length = 80)
  private String razorpayPaymentId;

  @Column(name = "confirmed_at")
  private Instant confirmedAt;

  @Column(name = "failure_reason", length = 255)
  private String failureReason;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @PrePersist
  void onCreate() {
    if (createdAt == null) createdAt = Instant.now();
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public String getBookingDraftId() {
    return bookingDraftId;
  }

  public void setBookingDraftId(String bookingDraftId) {
    this.bookingDraftId = bookingDraftId;
  }

  public String getIdempotencyKey() {
    return idempotencyKey;
  }

  public void setIdempotencyKey(String idempotencyKey) {
    this.idempotencyKey = idempotencyKey;
  }

  public Long getUserId() {
    return userId;
  }

  public void setUserId(Long userId) {
    this.userId = userId;
  }

  public String getShowtimeKey() {
    return showtimeKey;
  }

  public void setShowtimeKey(String showtimeKey) {
    this.showtimeKey = showtimeKey;
  }

  public String getMovieId() {
    return movieId;
  }

  public void setMovieId(String movieId) {
    this.movieId = movieId;
  }

  public String getTheatreId() {
    return theatreId;
  }

  public void setTheatreId(String theatreId) {
    this.theatreId = theatreId;
  }

  public String getShowDate() {
    return showDate;
  }

  public void setShowDate(String showDate) {
    this.showDate = showDate;
  }

  public String getShowTime() {
    return showTime;
  }

  public void setShowTime(String showTime) {
    this.showTime = showTime;
  }

  public String getSeatIdsCsv() {
    return seatIdsCsv;
  }

  public void setSeatIdsCsv(String seatIdsCsv) {
    this.seatIdsCsv = seatIdsCsv;
  }

  public int getTicketAmount() {
    return ticketAmount;
  }

  public void setTicketAmount(int ticketAmount) {
    this.ticketAmount = ticketAmount;
  }

  public int getSnacksAmount() {
    return snacksAmount;
  }

  public void setSnacksAmount(int snacksAmount) {
    this.snacksAmount = snacksAmount;
  }

  public int getConvenienceFee() {
    return convenienceFee;
  }

  public void setConvenienceFee(int convenienceFee) {
    this.convenienceFee = convenienceFee;
  }

  public int getTaxAmount() {
    return taxAmount;
  }

  public void setTaxAmount(int taxAmount) {
    this.taxAmount = taxAmount;
  }

  public int getTotalAmount() {
    return totalAmount;
  }

  public void setTotalAmount(int totalAmount) {
    this.totalAmount = totalAmount;
  }

  public BookingStatus getStatus() {
    return status;
  }

  public void setStatus(BookingStatus status) {
    this.status = status;
  }

  public Instant getHoldExpiresAt() {
    return holdExpiresAt;
  }

  public void setHoldExpiresAt(Instant holdExpiresAt) {
    this.holdExpiresAt = holdExpiresAt;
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

  public Instant getConfirmedAt() {
    return confirmedAt;
  }

  public void setConfirmedAt(Instant confirmedAt) {
    this.confirmedAt = confirmedAt;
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
}
