package com.moviemagic.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

  private AuthDtos() {}

  public record RegisterRequest(
      @NotBlank(message = "Full name is required.")
          @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters.")
          String fullName,
      @NotBlank(message = "Email is required.")
          @Email(message = "Enter a valid email address.")
          @Size(max = 160)
          String email,
      @NotBlank(message = "Password is required.")
          @Size(min = 8, max = 100, message = "Password must be at least 8 characters.")
          String password,
      @Size(max = 30) String phone) {}

  public record LoginRequest(
      String username,
      String email,
      @NotBlank(message = "Password is required.") String password) {
    public String resolvedIdentifier() {
      if (username != null && !username.isBlank()) return username.trim();
      if (email != null && !email.isBlank()) return email.trim();
      return "";
    }
  }

  public record ChangePasswordRequest(
      @NotBlank(message = "Current password is required.") String currentPassword,
      @NotBlank(message = "New password is required.")
          @Size(min = 8, max = 100, message = "New password must be at least 8 characters.")
          String newPassword) {}

  public record ForgotPasswordRequest(
      @NotBlank(message = "Email is required.") @Email(message = "Enter a valid email address.")
          String email) {}

  public record ResetPasswordRequest(
      @NotBlank(message = "Email is required.") @Email(message = "Enter a valid email address.")
          String email,
      @NotBlank(message = "Reset code is required.") String resetToken,
      @NotBlank(message = "New password is required.")
          @Size(min = 8, max = 100, message = "New password must be at least 8 characters.")
          String newPassword) {}

  public record UpdateProfileRequest(
      @NotBlank(message = "Full name is required.")
          @Size(min = 2, max = 120)
          String fullName,
      @Size(max = 30) String phone) {}

  public record UserProfileResponse(
      Long id,
      String username,
      String fullName,
      String email,
      String phone,
      String role,
      boolean mustChangePassword) {}

  public record AuthResponse(String token, String tokenType, UserProfileResponse user) {}
}
