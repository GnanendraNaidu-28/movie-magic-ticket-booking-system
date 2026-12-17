package com.moviemagic.api.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "snack_orders")
public class SnackOrderEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "booking_draft_id", nullable = false, unique = true, length = 60)
  private String bookingDraftId;

  @Column(nullable = false, length = 30)
  private String status = "ACTIVE";

  @Column(name = "total_items", nullable = false)
  private int totalItems = 0;

  @Column(name = "snacks_subtotal", nullable = false)
  private int snacksSubtotal = 0;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @OneToMany(mappedBy = "snackOrder", cascade = CascadeType.ALL, orphanRemoval = true)
  @OrderBy("id ASC")
  private List<SnackOrderItemEntity> items = new ArrayList<>();

  @PrePersist
  @PreUpdate
  void touch() {
    updatedAt = Instant.now();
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

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public int getTotalItems() {
    return totalItems;
  }

  public void setTotalItems(int totalItems) {
    this.totalItems = totalItems;
  }

  public int getSnacksSubtotal() {
    return snacksSubtotal;
  }

  public void setSnacksSubtotal(int snacksSubtotal) {
    this.snacksSubtotal = snacksSubtotal;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }

  public List<SnackOrderItemEntity> getItems() {
    return items;
  }

  public void setItems(List<SnackOrderItemEntity> items) {
    this.items = items;
  }
}
