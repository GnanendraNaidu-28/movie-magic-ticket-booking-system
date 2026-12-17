package com.moviemagic.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "theatres")
public class TheatreEntity {

  @Id
  @Column(length = 40)
  private String id;

  @Column(nullable = false, length = 160)
  private String name;

  @Column(nullable = false, length = 80)
  private String city;

  @Column(nullable = false, length = 160)
  private String area;

  @Column(name = "screen_name", nullable = false, length = 120)
  private String screenName;

  @Column(name = "showtimes_csv", nullable = false, length = 255)
  private String showtimesCsv = "10:30 AM,01:45 PM,05:15 PM,08:45 PM";

  public String getId() {
    return id;
  }

  public void setId(String id) {
    this.id = id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getCity() {
    return city;
  }

  public void setCity(String city) {
    this.city = city;
  }

  public String getArea() {
    return area;
  }

  public void setArea(String area) {
    this.area = area;
  }

  public String getScreenName() {
    return screenName;
  }

  public void setScreenName(String screenName) {
    this.screenName = screenName;
  }

  public String getShowtimesCsv() {
    return showtimesCsv;
  }

  public void setShowtimesCsv(String showtimesCsv) {
    this.showtimesCsv = showtimesCsv;
  }
}
