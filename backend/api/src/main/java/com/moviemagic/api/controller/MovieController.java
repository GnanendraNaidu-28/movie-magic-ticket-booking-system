package com.moviemagic.api.controller;

import com.moviemagic.api.dto.MovieDtos.ImportMergeRequest;
import com.moviemagic.api.dto.MovieDtos.MovieRequest;
import com.moviemagic.api.dto.MovieDtos.MovieResponse;
import com.moviemagic.api.dto.MovieDtos.MovieStatusUpdateRequest;
import com.moviemagic.api.entity.AuditLogEntity;
import com.moviemagic.api.repository.AuditLogRepository;
import com.moviemagic.api.service.MovieService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class MovieController {

  private final MovieService movieService;
  private final AuditLogRepository auditLogRepository;

  public MovieController(MovieService movieService, AuditLogRepository auditLogRepository) {
    this.movieService = movieService;
    this.auditLogRepository = auditLogRepository;
  }

  @GetMapping("/movies")
  public ResponseEntity<List<MovieResponse>> listMovies(
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String language,
      @RequestParam(required = false) String genre) {
    return ResponseEntity.ok(movieService.listMovies(search, status, language, genre));
  }

  @GetMapping("/movies/{id}")
  public ResponseEntity<MovieResponse> getMovie(@PathVariable String id) {
    return ResponseEntity.ok(movieService.getMovieById(id));
  }

  @PostMapping({"/admin/movies", "/movies"})
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<MovieResponse> createMovie(
      @Valid @RequestBody MovieRequest request, Authentication auth) {
    MovieResponse created = movieService.createMovie(request);
    recordAudit(auth, "MOVIE_CREATED", created.id(), created.title());
    return ResponseEntity.status(HttpStatus.CREATED).body(created);
  }

  @PutMapping({"/admin/movies/{id}", "/movies/{id}"})
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<MovieResponse> updateMovie(
      @PathVariable String id, @Valid @RequestBody MovieRequest request, Authentication auth) {
    MovieResponse updated = movieService.updateMovie(id, request);
    recordAudit(auth, "MOVIE_UPDATED", updated.id(), updated.title());
    return ResponseEntity.ok(updated);
  }

  @PatchMapping({"/admin/movies/{id}/status", "/movies/{id}/status"})
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<MovieResponse> updateStatus(
      @PathVariable String id,
      @Valid @RequestBody MovieStatusUpdateRequest request,
      Authentication auth) {
    MovieResponse updated = movieService.updateStatus(id, request.status());
    recordAudit(auth, "MOVIE_STATUS_UPDATED", updated.id(), updated.status());
    return ResponseEntity.ok(updated);
  }

  @DeleteMapping({"/admin/movies/{id}", "/movies/{id}"})
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<Map<String, String>> deleteMovie(
      @PathVariable String id, Authentication auth) {
    movieService.deleteMovie(id);
    recordAudit(auth, "MOVIE_DELETED", id, "Deleted movie");
    return ResponseEntity.ok(Map.of("deletedId", id, "message", "Movie deleted successfully."));
  }

  @PostMapping({"/admin/movies/import-merge", "/movies/import-merge"})
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<Map<String, Object>> importMerge(
      @Valid @RequestBody ImportMergeRequest request, Authentication auth) {
    Map<String, Object> res = movieService.importMerge(request.movies());
    recordAudit(auth, "MOVIES_IMPORT_MERGED", "catalog", "added=" + res.get("addedCount"));
    return ResponseEntity.ok(res);
  }

  private void recordAudit(Authentication auth, String action, String targetId, String details) {
    AuditLogEntity log = new AuditLogEntity();
    log.setActor(auth != null ? auth.getName() : "admin");
    log.setAction(action);
    log.setTargetId(targetId);
    log.setDetails(details);
    auditLogRepository.save(log);
  }
}
