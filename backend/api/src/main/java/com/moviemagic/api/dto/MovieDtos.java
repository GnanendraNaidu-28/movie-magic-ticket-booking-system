package com.moviemagic.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class MovieDtos {

  private MovieDtos() {}

  public record MovieRequest(
      String id,
      @NotBlank(message = "Movie title is required.")
          @Size(min = 2, max = 180, message = "Movie title must be between 2 and 180 characters.")
          String title,
      @NotEmpty(message = "At least one genre is required.") List<String> genres,
      @NotBlank(message = "Language is required.") @Size(max = 60) String language,
      @NotBlank(message = "Duration is required.") @Size(max = 40) String duration,
      @NotBlank(message = "Release date is required.")
          @Pattern(
              regexp = "^\\d{4}-\\d{2}-\\d{2}$",
              message = "Release date must follow YYYY-MM-DD format.")
          String releaseDate,
      @NotBlank(message = "Rating is required.") @Size(max = 30) String rating,
      String format,
      @Size(max = 160) String director,
      @NotBlank(message = "Poster URL or data URI is required.") String poster,
      String fallbackPoster,
      @Size(max = 500) String trailerUrl,
      @NotEmpty(message = "At least one cast member is required.") List<String> cast,
      @NotBlank(message = "Description is required.")
          @Size(min = 10, message = "Description must be at least 10 characters.")
          String description,
      @Pattern(
              regexp = "^(now_showing|upcoming)$",
              message = "Status must be 'now_showing' or 'upcoming'.")
          String status,
      Boolean isFeatured,
      Boolean isPopular,
      Boolean isRecentlyReleased,
      Integer popularityRank,
      String bookingTrend) {}

  public record MovieStatusUpdateRequest(
      @NotBlank(message = "Status is required.")
          @Pattern(
              regexp = "^(now_showing|upcoming)$",
              message = "Status must be 'now_showing' or 'upcoming'.")
          String status) {}

  public record MovieResponse(
      String id,
      String title,
      List<String> genres,
      String language,
      String duration,
      String releaseDate,
      String rating,
      String format,
      String director,
      String poster,
      String fallbackPoster,
      String trailerUrl,
      List<String> cast,
      String description,
      String status,
      boolean isFeatured,
      boolean isPopular,
      boolean isRecentlyReleased,
      Integer popularityRank,
      String bookingTrend) {}

  public record ImportMergeRequest(
      @NotEmpty(message = "Movies list cannot be empty.") List<MovieRequest> movies) {}
}
