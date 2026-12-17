package com.moviemagic.api.controller;

import com.moviemagic.api.dto.AuthDtos.AuthResponse;
import com.moviemagic.api.dto.AuthDtos.ChangePasswordRequest;
import com.moviemagic.api.dto.AuthDtos.ForgotPasswordRequest;
import com.moviemagic.api.dto.AuthDtos.LoginRequest;
import com.moviemagic.api.dto.AuthDtos.RegisterRequest;
import com.moviemagic.api.dto.AuthDtos.ResetPasswordRequest;
import com.moviemagic.api.dto.AuthDtos.UpdateProfileRequest;
import com.moviemagic.api.dto.AuthDtos.UserProfileResponse;
import com.moviemagic.api.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AuthController {

  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @PostMapping("/auth/register")
  public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
  }

  @PostMapping("/auth/login")
  public ResponseEntity<AuthResponse> login(
      @Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
    String ip = httpRequest.getRemoteAddr();
    return ResponseEntity.ok(authService.login(request, ip));
  }

  @PostMapping("/auth/change-password")
  public ResponseEntity<AuthResponse> changePassword(
      Authentication authentication, @Valid @RequestBody ChangePasswordRequest request) {
    return ResponseEntity.ok(authService.changePassword(authentication.getName(), request));
  }

  @PostMapping("/auth/forgot-password")
  public ResponseEntity<Map<String, Object>> forgotPassword(
      @Valid @RequestBody ForgotPasswordRequest request) {
    return ResponseEntity.ok(authService.forgotPassword(request));
  }

  @PostMapping("/auth/reset-password")
  public ResponseEntity<Map<String, String>> resetPassword(
      @Valid @RequestBody ResetPasswordRequest request) {
    return ResponseEntity.ok(authService.resetPassword(request));
  }

  @GetMapping("/users/me")
  public ResponseEntity<UserProfileResponse> me(Authentication authentication) {
    return ResponseEntity.ok(authService.getProfileByEmail(authentication.getName()));
  }

  @PutMapping("/users/me")
  public ResponseEntity<UserProfileResponse> updateMe(
      Authentication authentication, @Valid @RequestBody UpdateProfileRequest request) {
    return ResponseEntity.ok(authService.updateProfile(authentication.getName(), request));
  }
}
