package com.moviemagic.api.controller;

import com.moviemagic.api.entity.AuditLogEntity;
import com.moviemagic.api.entity.NotificationEntity;
import com.moviemagic.api.entity.PaymentEntity;
import com.moviemagic.api.entity.ShowtimeEntity;
import com.moviemagic.api.entity.SnackEntity;
import com.moviemagic.api.entity.TheatreEntity;
import com.moviemagic.api.service.AdminService;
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
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

  private final AdminService adminService;

  public AdminController(AdminService adminService) {
    this.adminService = adminService;
  }

  @GetMapping("/dashboard")
  public ResponseEntity<Map<String, Object>> dashboard() {
    return ResponseEntity.ok(adminService.getDashboardOverview());
  }

  @GetMapping("/bookings")
  public ResponseEntity<List<Map<String, Object>>> bookings(
      @RequestParam(required = false) String status) {
    return ResponseEntity.ok(adminService.listBookings(status));
  }

  @PatchMapping("/bookings/{draftId}/status")
  public ResponseEntity<Map<String, Object>> updateBookingStatus(
      @PathVariable String draftId,
      @RequestBody Map<String, String> body,
      Authentication auth) {
    return ResponseEntity.ok(
        adminService.updateBookingStatus(
            draftId,
            body.getOrDefault("status", "CANCELLED"),
            body.getOrDefault("reason", ""),
            auth.getName()));
  }

  @GetMapping("/customers")
  public ResponseEntity<List<Map<String, Object>>> customers() {
    return ResponseEntity.ok(adminService.listCustomers());
  }

  @GetMapping("/analytics")
  public ResponseEntity<Map<String, Object>> analytics() {
    return ResponseEntity.ok(adminService.getAnalytics());
  }

  @GetMapping("/payments")
  public ResponseEntity<List<PaymentEntity>> payments() {
    return ResponseEntity.ok(adminService.listPayments());
  }

  @GetMapping("/notifications")
  public ResponseEntity<List<NotificationEntity>> notifications() {
    return ResponseEntity.ok(adminService.listNotifications());
  }

  @PostMapping("/notifications/test")
  public ResponseEntity<NotificationEntity> sendNotification(
      @RequestBody Map<String, String> body, Authentication auth) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(
            adminService.sendAdminNotification(
                body.getOrDefault("topic", "admin-alerts"),
                body.getOrDefault("subject", "Admin Alert"),
                body.getOrDefault("message", "Test alert from MOVIE MAGIC Admin Console"),
                auth.getName()));
  }

  @GetMapping("/audit-logs")
  public ResponseEntity<List<AuditLogEntity>> auditLogs() {
    return ResponseEntity.ok(adminService.listAuditLogs());
  }

  @GetMapping("/settings")
  public ResponseEntity<Map<String, Object>> getSettings() {
    return ResponseEntity.ok(adminService.getSettings());
  }

  @PutMapping("/settings")
  public ResponseEntity<Map<String, Object>> updateSettings(
      @RequestBody Map<String, Object> body, Authentication auth) {
    return ResponseEntity.ok(adminService.updateSettings(body, auth.getName()));
  }

  @PostMapping("/theatres")
  public ResponseEntity<TheatreEntity> createTheatre(
      @RequestBody Map<String, String> body, Authentication auth) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(adminService.saveTheatre(null, body, auth.getName()));
  }

  @PutMapping("/theatres/{id}")
  public ResponseEntity<TheatreEntity> updateTheatre(
      @PathVariable String id, @RequestBody Map<String, String> body, Authentication auth) {
    return ResponseEntity.ok(adminService.saveTheatre(id, body, auth.getName()));
  }

  @DeleteMapping("/theatres/{id}")
  public ResponseEntity<Map<String, String>> deleteTheatre(
      @PathVariable String id, Authentication auth) {
    adminService.deleteTheatre(id, auth.getName());
    return ResponseEntity.ok(Map.of("deletedId", id));
  }

  @PostMapping("/showtimes")
  public ResponseEntity<ShowtimeEntity> createShowtime(
      @RequestBody Map<String, Object> body, Authentication auth) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(adminService.createShowtime(body, auth.getName()));
  }

  @DeleteMapping("/showtimes/{id}")
  public ResponseEntity<Map<String, Object>> deleteShowtime(
      @PathVariable Long id, Authentication auth) {
    adminService.deleteShowtime(id, auth.getName());
    return ResponseEntity.ok(Map.of("deletedId", id));
  }

  @PostMapping("/snacks")
  public ResponseEntity<SnackEntity> createSnack(
      @RequestBody Map<String, Object> body, Authentication auth) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(adminService.saveSnack(null, body, auth.getName()));
  }

  @PutMapping("/snacks/{id}")
  public ResponseEntity<SnackEntity> updateSnack(
      @PathVariable String id, @RequestBody Map<String, Object> body, Authentication auth) {
    return ResponseEntity.ok(adminService.saveSnack(id, body, auth.getName()));
  }

  @DeleteMapping("/snacks/{id}")
  public ResponseEntity<Map<String, String>> deleteSnack(
      @PathVariable String id, Authentication auth) {
    adminService.deleteSnack(id, auth.getName());
    return ResponseEntity.ok(Map.of("deletedId", id));
  }

  @PostMapping("/seats/release")
  @SuppressWarnings("unchecked")
  public ResponseEntity<Map<String, Object>> releaseSeats(
      @RequestBody Map<String, Object> body, Authentication auth) {
    String showtimeKey = String.valueOf(body.getOrDefault("showtimeKey", ""));
    List<String> seatIds = (List<String>) body.getOrDefault("seatIds", List.of());
    return ResponseEntity.ok(adminService.releaseHeldSeats(showtimeKey, seatIds, auth.getName()));
  }
}
