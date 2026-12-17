package com.moviemagic.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
    name = "seat_reservations",
    uniqueConstraints = {
      @UniqueConstraint(
          name = "uk_showtime_active_seat",
          columnNames = {"showtime_key", "active_seat_lock"})
    })
public class SeatReservationEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "showtime_key", nullable = false, length = 160)
  private String showtimeKey;

  @Column(name = "seat_id", nullable = false, length = 10)
  private String seatId;

  /*
   * Set to seatId while HELD or BOOKED so MySQL enforces uniqueness at DB level;
   * set to NULL when EXPIRED or RELEASED so seats can be re-reserved cleanly.
   */
  @Column(name = "active_seat_lock", length = 10)
  private String activeSeatLock;

  @Column(nullable = false, length = 30)
  private String category;

  @Column(nullable = false)
  private int price;

  @Column(name = "booking_draft_id", nullable = false, length = 60)
  private String bookingDraftId;

  @Column(nullable = false, length = 20)
  private String status = "HELD"; // HELD | BOOKED | RELEASED | EXPIRED

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public String getShowtimeKey() {
    return showtimeKey;
  }

  public void setShowtimeKey(String showtimeKey) {
    this.showtimeKey = showtimeKey;
  }

  public String getSeatId() {
    return seatId;
  }

  public void setSeatId(String seatId) {
    this.seatId = seatId;
  }

  public String getActiveSeatLock() {
    return activeSeatLock;
  }

  public void setActiveSeatLock(String activeSeatLock) {
    this.activeSeatLock = activeSeatLock;
  }

  public String getCategory() {
    return category;
  }

  public void setCategory(String category) {
    this.category = category;
  }

  public int getPrice() {
    return price;
  }

  public void setPrice(int price) {
    this.price = price;
  }

  public String getBookingDraftId() {
    return bookingDraftId;
  }

  public void setBookingDraftId(String bookingDraftId) {
    this.bookingDraftId = bookingDraftId;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public void setExpiresAt(Instant expiresAt) {
    this.expiresAt = expiresAt;
  }
}
