package com.moviemagic.api.service;

import com.moviemagic.api.dto.MovieDtos.MovieRequest;
import com.moviemagic.api.dto.MovieDtos.MovieResponse;
import com.moviemagic.api.entity.MovieEntity;
import com.moviemagic.api.exception.ApiException;
import com.moviemagic.api.repository.MovieRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MovieService {

  private static final Logger log = LoggerFactory.getLogger(MovieService.class);
  private static final Pattern MOV_ID_PATTERN = Pattern.compile("^mov-(\\d+)$", Pattern.CASE_INSENSITIVE);

  private final MovieRepository movieRepository;

  public MovieService(MovieRepository movieRepository) {
    this.movieRepository = movieRepository;
  }

  public List<MovieResponse> listMovies(
      String search, String status, String language, String genre) {
    String q = search != null ? search.trim().toLowerCase(Locale.ROOT) : "";
    String statusFilter = status != null ? status.trim().toLowerCase(Locale.ROOT) : "";
    String langFilter = language != null ? language.trim().toLowerCase(Locale.ROOT) : "";
    String genreFilter = genre != null ? genre.trim().toLowerCase(Locale.ROOT) : "";

    return movieRepository.findAll().stream()
        .filter(
            m ->
                statusFilter.isEmpty()
                    || "all".equals(statusFilter)
                    || m.getStatus().equalsIgnoreCase(statusFilter))
        .filter(
            m ->
                langFilter.isEmpty()
                    || "all".equals(langFilter)
                    || m.getLanguage().equalsIgnoreCase(langFilter))
        .filter(
            m ->
                genreFilter.isEmpty()
                    || "all".equals(genreFilter)
                    || m.getGenres().stream().anyMatch(g -> g.equalsIgnoreCase(genreFilter)))
        .filter(
            m ->
                q.isEmpty()
                    || m.getId().toLowerCase(Locale.ROOT).contains(q)
                    || m.getTitle().toLowerCase(Locale.ROOT).contains(q)
                    || m.getLanguage().toLowerCase(Locale.ROOT).contains(q)
                    || m.getDirector().toLowerCase(Locale.ROOT).contains(q)
                    || m.getGenres().stream()
                        .anyMatch(g -> g.toLowerCase(Locale.ROOT).contains(q))
                    || m.getCast().stream()
                        .anyMatch(c -> c.toLowerCase(Locale.ROOT).contains(q)))
        .sorted(Comparator.comparing(MovieEntity::getId))
        .map(this::toResponse)
        .toList();
  }

  public MovieResponse getMovieById(String id) {
    MovieEntity entity =
        movieRepository
            .findById(id)
            .orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "Movie '" + id + "' not found."));
    return toResponse(entity);
  }

  @Transactional
  public MovieResponse createMovie(MovieRequest req) {
    String title = req.title().trim();
    String language = req.language().trim();

    if (movieRepository.existsByTitleIgnoreCaseAndLanguageIgnoreCase(title, language)) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "\"" + title + "\" (" + language + ") already exists in the catalog.");
    }

    String id =
        (req.id() != null && !req.id().isBlank() && !movieRepository.existsById(req.id().trim()))
            ? req.id().trim()
            : generateNextId();

    MovieEntity entity = new MovieEntity();
    entity.setId(id);
    applyRequest(entity, req);

    MovieEntity saved = movieRepository.save(entity);
    log.info("Created movie id={} title={}", saved.getId(), saved.getTitle());
    return toResponse(saved);
  }

  @Transactional
  public MovieResponse updateMovie(String id, MovieRequest req) {
    MovieEntity entity =
        movieRepository
            .findById(id)
            .orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "Movie '" + id + "' not found."));

    applyRequest(entity, req);
    MovieEntity saved = movieRepository.save(entity);
    log.info("Updated movie id={} title={}", saved.getId(), saved.getTitle());
    return toResponse(saved);
  }

  @Transactional
  public MovieResponse updateStatus(String id, String nextStatus) {
    MovieEntity entity =
        movieRepository
            .findById(id)
            .orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "Movie '" + id + "' not found."));

    String normalized = "upcoming".equalsIgnoreCase(nextStatus) ? "upcoming" : "now_showing";
    entity.setStatus(normalized);
    entity.setBookingTrend("upcoming".equals(normalized) ? "Coming Soon" : "Now Running");

    MovieEntity saved = movieRepository.save(entity);
    log.info("Updated status for movie id={} to {}", saved.getId(), normalized);
    return toResponse(saved);
  }

  @Transactional
  public void deleteMovie(String id) {
    if (!movieRepository.existsById(id)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Movie '" + id + "' not found.");
    }
    if (movieRepository.count() <= 1) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "At least one movie must remain in the catalog.");
    }
    movieRepository.deleteById(id);
    log.info("Deleted movie id={}", id);
  }

  @Transactional
  public Map<String, Object> importMerge(List<MovieRequest> incoming) {
    List<MovieEntity> existing = movieRepository.findAll();
    Set<String> existingIds = new HashSet<>();
    Set<String> existingTitleLang = new HashSet<>();

    for (MovieEntity m : existing) {
      existingIds.add(m.getId());
      existingTitleLang.add(titleLangKey(m.getTitle(), m.getLanguage()));
    }

    int addedCount = 0;
    for (MovieRequest req : incoming) {
      String key = titleLangKey(req.title(), req.language());
      if (existingTitleLang.contains(key)) {
        continue;
      }
      String id =
          (req.id() != null && !req.id().isBlank() && !existingIds.contains(req.id().trim()))
              ? req.id().trim()
              : generateNextId(existingIds);

      MovieEntity entity = new MovieEntity();
      entity.setId(id);
      applyRequest(entity, req);
      movieRepository.save(entity);
      existingIds.add(id);
      existingTitleLang.add(key);
      addedCount++;
    }

    Map<String, Object> result = new HashMap<>();
    result.put("addedCount", addedCount);
    result.put("totalCount", movieRepository.count());
    return result;
  }

  private void applyRequest(MovieEntity entity, MovieRequest req) {
    String status =
        "upcoming".equalsIgnoreCase(req.status()) ? "upcoming" : "now_showing";
    String releaseDate = req.releaseDate().trim();

    entity.setTitle(req.title().trim());
    entity.setGenres(req.genres().stream().map(String::trim).filter(s -> !s.isEmpty()).toList());
    entity.setLanguage(req.language().trim());
    entity.setDuration(req.duration().trim());
    entity.setReleaseDate(releaseDate);
    entity.setRating(req.rating().trim());
    entity.setFormat(
        req.format() != null && !req.format().isBlank() ? req.format().trim() : "2D");
    entity.setDirector(req.director() != null ? req.director().trim() : "");
    entity.setPoster(req.poster().trim());
    entity.setFallbackPoster(
        req.fallbackPoster() != null && !req.fallbackPoster().isBlank()
            ? req.fallbackPoster().trim()
            : "images/posters/crimson-horizon.svg");
    entity.setTrailerUrl(req.trailerUrl() != null ? req.trailerUrl().trim() : "");
    entity.setCast(req.cast().stream().map(String::trim).filter(s -> !s.isEmpty()).toList());
    entity.setDescription(req.description().trim());
    entity.setStatus(status);
    entity.setFeatured(Boolean.TRUE.equals(req.isFeatured()));
    entity.setPopular(Boolean.TRUE.equals(req.isPopular()));
    entity.setRecentlyReleased(
        req.isRecentlyReleased() != null
            ? req.isRecentlyReleased()
            : ("now_showing".equals(status) && releaseDate.compareTo("2026-11-01") >= 0));
    entity.setPopularityRank(req.popularityRank());
    entity.setBookingTrend(
        req.bookingTrend() != null && !req.bookingTrend().isBlank()
            ? req.bookingTrend().trim()
            : ("upcoming".equals(status) ? "Coming Soon" : "Now Running"));
  }

  private String generateNextId() {
    Set<String> ids = new HashSet<>();
    movieRepository.findAll().forEach(m -> ids.add(m.getId()));
    return generateNextId(ids);
  }

  private String generateNextId(Set<String> existingIds) {
    int max = 100;
    for (String id : existingIds) {
      Matcher matcher = MOV_ID_PATTERN.matcher(id);
      if (matcher.matches()) {
        int val = Integer.parseInt(matcher.group(1));
        if (val > max) max = val;
      }
    }
    return String.format("mov-%03d", max + 1);
  }

  private String titleLangKey(String title, String language) {
    String t = title == null ? "" : title.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ");
    String l = language == null ? "" : language.trim().toLowerCase(Locale.ROOT);
    return t + "::" + l;
  }

  public MovieResponse toResponse(MovieEntity m) {
    return new MovieResponse(
        m.getId(),
        m.getTitle(),
        new ArrayList<>(m.getGenres()),
        m.getLanguage(),
        m.getDuration(),
        m.getReleaseDate(),
        m.getRating(),
        m.getFormat(),
        m.getDirector(),
        m.getPoster(),
        m.getFallbackPoster(),
        m.getTrailerUrl(),
        new ArrayList<>(m.getCast()),
        m.getDescription(),
        m.getStatus(),
        m.isFeatured(),
        m.isPopular(),
        m.isRecentlyReleased(),
        m.getPopularityRank(),
        m.getBookingTrend());
  }
}
