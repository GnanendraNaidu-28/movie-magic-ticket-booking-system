package com.moviemagic.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "snacks")
public class SnackEntity {

  @Id
  @Column(length = 40)
  private String id;

  @Column(name = "category_id", nullable = false, length = 40)
  private String categoryId;

  @Column(nullable = false, length = 120)
  private String name;

  @Column(nullable = false, length = 300)
  private String description;

  @Column(nullable = false)
  private int price;

  @Column(name = "image_url", nullable = false, length = 255)
  private String imageUrl;

  @Column(name = "fallback_image_url", nullable = false, length = 255)
  private String fallbackImageUrl = "images/snacks/fallback-snack.svg";

  @Column(name = "is_veg", nullable = false)
  private boolean veg = true;

  @Column(name = "is_available", nullable = false)
  private boolean available = true;

  @Column(name = "is_popular", nullable = false)
  private boolean popular = false;

  @Column(length = 60)
  private String badge;

  @Column(name = "serving_info", length = 80)
  private String servingInfo;

  @Column(name = "display_order", nullable = false)
  private int displayOrder;

  public String getId() {
    return id;
  }

  public void setId(String id) {
    this.id = id;
  }

  public String getCategoryId() {
    return categoryId;
  }

  public void setCategoryId(String categoryId) {
    this.categoryId = categoryId;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public int getPrice() {
    return price;
  }

  public void setPrice(int price) {
    this.price = price;
  }

  public String getImageUrl() {
    return imageUrl;
  }

  public void setImageUrl(String imageUrl) {
    this.imageUrl = imageUrl;
  }

  public String getFallbackImageUrl() {
    return fallbackImageUrl;
  }

  public void setFallbackImageUrl(String fallbackImageUrl) {
    this.fallbackImageUrl = fallbackImageUrl;
  }

  public boolean isVeg() {
    return veg;
  }

  public void setVeg(boolean veg) {
    this.veg = veg;
  }

  public boolean isAvailable() {
    return available;
  }

  public void setAvailable(boolean available) {
    this.available = available;
  }

  public boolean isPopular() {
    return popular;
  }

  public void setPopular(boolean popular) {
    this.popular = popular;
  }

  public String getBadge() {
    return badge;
  }

  public void setBadge(String badge) {
    this.badge = badge;
  }

  public String getServingInfo() {
    return servingInfo;
  }

  public void setServingInfo(String servingInfo) {
    this.servingInfo = servingInfo;
  }

  public int getDisplayOrder() {
    return displayOrder;
  }

  public void setDisplayOrder(int displayOrder) {
    this.displayOrder = displayOrder;
  }
}
