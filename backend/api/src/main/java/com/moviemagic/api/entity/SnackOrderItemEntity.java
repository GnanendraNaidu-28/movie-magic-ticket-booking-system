package com.moviemagic.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "snack_order_items")
public class SnackOrderItemEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "snack_order_id", nullable = false)
  private SnackOrderEntity snackOrder;

  @Column(name = "snack_id", nullable = false, length = 40)
  private String snackId;

  @Column(name = "snack_name", nullable = false, length = 120)
  private String snackName;

  @Column(name = "category_id", nullable = false, length = 40)
  private String categoryId;

  @Column(name = "unit_price", nullable = false)
  private int unitPrice;

  @Column(nullable = false)
  private int quantity;

  @Column(name = "line_total", nullable = false)
  private int lineTotal;

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public SnackOrderEntity getSnackOrder() {
    return snackOrder;
  }

  public void setSnackOrder(SnackOrderEntity snackOrder) {
    this.snackOrder = snackOrder;
  }

  public String getSnackId() {
    return snackId;
  }

  public void setSnackId(String snackId) {
    this.snackId = snackId;
  }

  public String getSnackName() {
    return snackName;
  }

  public void setSnackName(String snackName) {
    this.snackName = snackName;
  }

  public String getCategoryId() {
    return categoryId;
  }

  public void setCategoryId(String categoryId) {
    this.categoryId = categoryId;
  }

  public int getUnitPrice() {
    return unitPrice;
  }

  public void setUnitPrice(int unitPrice) {
    this.unitPrice = unitPrice;
  }

  public int getQuantity() {
    return quantity;
  }

  public void setQuantity(int quantity) {
    this.quantity = quantity;
  }

  public int getLineTotal() {
    return lineTotal;
  }

  public void setLineTotal(int lineTotal) {
    this.lineTotal = lineTotal;
  }
}
