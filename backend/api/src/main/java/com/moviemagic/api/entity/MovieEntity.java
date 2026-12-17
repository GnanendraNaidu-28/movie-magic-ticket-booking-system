package com.moviemagic.api.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "movies")
public class MovieEntity {

  @Id
  @Column(length = 40)
  private String id;

  @Column(nullable = false, length = 180)
  private String title;

  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = "movie_genres", joinColumns = @JoinColumn(name = "movie_id"))
  @OrderColumn(name = "genre_order")
  @Column(name = "genre", nullable = false, length = 60)
  private List<String> genres = new ArrayList<>();

  @Column(nullable = false, length = 60)
  private String language;

  @Column(nullable = false, length = 40)
  private String duration = "TBA";

  @Column(name = "release_date", nullable = false, length = 20)
  private String releaseDate;

  @Column(nullable = false, length = 30)
  private String rating = "Not Rated";

  @Column(nullable = false, length = 60)
  private String format = "2D";

  @Column(nullable = false, length = 160)
  private String director = "";

  @Column(nullable = false, columnDefinition = "TEXT")
  private String poster;

  @Column(name = "fallback_poster", length = 255)
  private String fallbackPoster = "images/posters/crimson-horizon.svg";

  @Column(name = "trailer_url", length = 500)
  private String trailerUrl = "";

  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = "movie_cast", joinColumns = @JoinColumn(name = "movie_id"))
  @OrderColumn(name = "cast_order")
  @Column(name = "cast_member", nullable = false, length = 120)
  private List<String> cast = new ArrayList<>();

  @Column(nullable = false, columnDefinition = "TEXT")
  private String description;

  @Column(nullable = false, length = 30)
  private String status = "now_showing";

  @Column(name = "is_featured", nullable = false)
  private boolean featured = false;

  @Column(name = "is_popular", nullable = false)
  private boolean popular = false;

  @Column(name = "is_recently_released", nullable = false)
  private boolean recentlyReleased = false;

  @Column(name = "popularity_rank")
  private Integer popularityRank;

  @Column(name = "booking_trend", length = 80)
  private String bookingTrend = "Now Running";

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

  public String getId() {
    return id;
  }

  public void setId(String id) {
    this.id = id;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title;
  }

  public List<String> getGenres() {
    return genres;
  }

  public void setGenres(List<String> genres) {
    this.genres = genres != null ? new ArrayList<>(genres) : new ArrayList<>();
  }

  public String getLanguage() {
    return language;
  }

  public void setLanguage(String language) {
    this.language = language;
  }

  public String getDuration() {
    return duration;
  }

  public void setDuration(String duration) {
    this.duration = duration;
  }

  public String getReleaseDate() {
    return releaseDate;
  }

  public void setReleaseDate(String releaseDate) {
    this.releaseDate = releaseDate;
  }

  public String getRating() {
    return rating;
  }

  public void setRating(String rating) {
    this.rating = rating;
  }

  public String getFormat() {
    return format;
  }

  public void setFormat(String format) {
    this.format = format;
  }

  public String getDirector() {
    return director;
  }

  public void setDirector(String director) {
    this.director = director;
  }

  public String getPoster() {
    return poster;
  }

  public void setPoster(String poster) {
    this.poster = poster;
  }

  public String getFallbackPoster() {
    return fallbackPoster;
  }

  public void setFallbackPoster(String fallbackPoster) {
    this.fallbackPoster = fallbackPoster;
  }

  public String getTrailerUrl() {
    return trailerUrl;
  }

  public void setTrailerUrl(String trailerUrl) {
    this.trailerUrl = trailerUrl;
  }

  public List<String> getCast() {
    return cast;
  }

  public void setCast(List<String> cast) {
    this.cast = cast != null ? new ArrayList<>(cast) : new ArrayList<>();
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public boolean isFeatured() {
    return featured;
  }

  public void setFeatured(boolean featured) {
    this.featured = featured;
  }

  public boolean isPopular() {
    return popular;
  }

  public void setPopular(boolean popular) {
    this.popular = popular;
  }

  public boolean isRecentlyReleased() {
    return recentlyReleased;
  }

  public void setRecentlyReleased(boolean recentlyReleased) {
    this.recentlyReleased = recentlyReleased;
  }

  public Integer getPopularityRank() {
    return popularityRank;
  }

  public void setPopularityRank(Integer popularityRank) {
    this.popularityRank = popularityRank;
  }

  public String getBookingTrend() {
    return bookingTrend;
  }

  public void setBookingTrend(String bookingTrend) {
    this.bookingTrend = bookingTrend;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
