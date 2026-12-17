package com.moviemagic.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "showtimes")
public class ShowtimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "showtime_key", nullable = false, unique = true, length = 160)
  private String showtimeKey;

  @Column(name = "movie_id", nullable = false, length = 40)
  private String movieId;

  @Column(name = "theatre_id", nullable = false, length = 40)
  private String theatreId;

  @Column(name = "show_date", nullable = false, length = 20)
  private String showDate;

  @Column(name = "show_time", nullable = false, length = 30)
  private String showTime;

  @Column(name = "regular_price", nullable = false)
  private int regularPrice = 180;

  @Column(name = "premium_price", nullable = false)
  private int premiumPrice = 260;

  @Column(name = "recliner_price", nullable = false)
  private int reclinerPrice = 420;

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

  public int getRegularPrice() {
    return regularPrice;
  }

  public void setRegularPrice(int regularPrice) {
    this.regularPrice = regularPrice;
  }

  public int getPremiumPrice() {
    return premiumPrice;
  }

  public void setPremiumPrice(int premiumPrice) {
    this.premiumPrice = premiumPrice;
  }

  public int getReclinerPrice() {
    return reclinerPrice;
  }

  public void setReclinerPrice(int reclinerPrice) {
    this.reclinerPrice = reclinerPrice;
  }
}
