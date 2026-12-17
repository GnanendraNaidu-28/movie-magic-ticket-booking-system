package com.moviemagic.api.service;

import com.moviemagic.api.aws.AwsProperties;
import com.moviemagic.api.dto.AuthDtos.AuthResponse;
import com.moviemagic.api.dto.AuthDtos.ChangePasswordRequest;
import com.moviemagic.api.dto.AuthDtos.ForgotPasswordRequest;
import com.moviemagic.api.dto.AuthDtos.LoginRequest;
import com.moviemagic.api.dto.AuthDtos.RegisterRequest;
import com.moviemagic.api.dto.AuthDtos.ResetPasswordRequest;
import com.moviemagic.api.dto.AuthDtos.UpdateProfileRequest;
import com.moviemagic.api.dto.AuthDtos.UserProfileResponse;
import com.moviemagic.api.entity.AuditLogEntity;
import com.moviemagic.api.entity.Role;
import com.moviemagic.api.entity.UserEntity;
import com.moviemagic.api.exception.ApiException;
import com.moviemagic.api.notification.SnsNotificationService;
import com.moviemagic.api.repository.AuditLogRepository;
import com.moviemagic.api.repository.UserRepository;
import com.moviemagic.api.security.JwtService;
import com.moviemagic.api.security.LoginRateLimiter;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

  private static final Logger log = LoggerFactory.getLogger(AuthService.class);

  private final UserRepository userRepository;
  private final AuditLogRepository auditLogRepository;
  private final PasswordEncoder passwordEncoder;
  private final AuthenticationManager authenticationManager;
  private final JwtService jwtService;
  private final LoginRateLimiter rateLimiter;
  private final SnsNotificationService snsNotificationService;
  private final AwsProperties awsProperties;

  public AuthService(
      UserRepository userRepository,
      AuditLogRepository auditLogRepository,
      PasswordEncoder passwordEncoder,
      AuthenticationManager authenticationManager,
      JwtService jwtService,
      LoginRateLimiter rateLimiter,
      SnsNotificationService snsNotificationService,
      AwsProperties awsProperties) {
    this.userRepository = userRepository;
    this.auditLogRepository = auditLogRepository;
    this.passwordEncoder = passwordEncoder;
    this.authenticationManager = authenticationManager;
    this.jwtService = jwtService;
    this.rateLimiter = rateLimiter;
    this.snsNotificationService = snsNotificationService;
    this.awsProperties = awsProperties;
  }

  @Transactional
  public AuthResponse register(RegisterRequest req) {
    String email = req.email().trim().toLowerCase();
    if (userRepository.existsByEmailIgnoreCase(email)) {
      throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
    }

    UserEntity user = new UserEntity();
    user.setFullName(req.fullName().trim());
    user.setEmail(email);
    user.setPhone(req.phone() != null ? req.phone().trim() : null);
    user.setPasswordHash(passwordEncoder.encode(req.password()));
    user.setRole(Role.ROLE_USER);
    user.setMustChangePassword(false);

    UserEntity saved = userRepository.save(user);
    log.info("Registered new user account id={} role={}", saved.getId(), saved.getRole());

    String token =
        jwtService.generateToken(
            saved.getId(),
            saved.getEmail(),
            saved.getFullName(),
            saved.getRole().name(),
            false);
    return new AuthResponse(token, "Bearer", toProfile(saved));
  }

  public AuthResponse login(LoginRequest req, String clientIp) {
    String identifier = req.resolvedIdentifier().toLowerCase();
    if (identifier.isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Username or email is required.");
    }
    String rateKey = (clientIp == null ? "unknown" : clientIp) + ":" + identifier;
    rateLimiter.assertAllowed(rateKey);

    try {
      authenticationManager.authenticate(
          new UsernamePasswordAuthenticationToken(identifier, req.password()));
    } catch (BadCredentialsException ex) {
      rateLimiter.recordFailure(rateKey);
      throw ex;
    }

    UserEntity user =
        userRepository
            .findByEmailIgnoreCaseOrUsernameIgnoreCase(identifier, identifier)
            .orElseThrow(
                () -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid credentials."));

    rateLimiter.recordSuccess(rateKey);
    String token =
        jwtService.generateToken(
            user.getId(),
            user.getEmail(),
            user.getFullName(),
            user.getRole().name(),
            user.isMustChangePassword());
    log.info("Authenticated user id={} role={}", user.getId(), user.getRole());
    return new AuthResponse(token, "Bearer", toProfile(user));
  }

  @Transactional
  public AuthResponse changePassword(String principalEmail, ChangePasswordRequest req) {
    UserEntity user =
        userRepository
            .findByEmailIgnoreCase(principalEmail)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));

    if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
    }
    if (passwordEncoder.matches(req.newPassword(), user.getPasswordHash())) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "New password must differ from the current password.");
    }

    user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
    user.setMustChangePassword(false);
    UserEntity saved = userRepository.save(user);

    if (saved.getRole() == Role.ROLE_ADMIN) {
      AuditLogEntity audit = new AuditLogEntity();
      audit.setActor(saved.getEmail());
      audit.setAction("ADMIN_PASSWORD_CHANGED");
      audit.setTargetId(String.valueOf(saved.getId()));
      audit.setDetails("Administrator updated password via /auth/change-password");
      auditLogRepository.save(audit);
    }

    String freshToken =
        jwtService.generateToken(
            saved.getId(),
            saved.getEmail(),
            saved.getFullName(),
            saved.getRole().name(),
            false);
    log.info("Updated password for user id={} role={}", saved.getId(), saved.getRole());
    return new AuthResponse(freshToken, "Bearer", toProfile(saved));
  }

  @Transactional
  public Map<String, Object> forgotPassword(ForgotPasswordRequest req) {
    String email = req.email().trim().toLowerCase();
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("message", "If an account exists for this email, a password reset code has been generated.");

    userRepository
        .findByEmailIgnoreCase(email)
        .ifPresent(
            user -> {
              String code = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
              user.setResetToken(passwordEncoder.encode(code));
              user.setResetTokenExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));
              userRepository.save(user);

              snsNotificationService.publish(
                  "system-events",
                  "PASSWORD_RESET_REQUESTED",
                  "MOVIE MAGIC Password Reset Request",
                  "A password reset code was generated for user id=" + user.getId());

              if (!awsProperties.getSns().isEnabled()) {
                body.put("resetTokenPreview", code);
              }
            });
    return body;
  }

  @Transactional
  public Map<String, String> resetPassword(ResetPasswordRequest req) {
    String email = req.email().trim().toLowerCase();
    UserEntity user =
        userRepository
            .findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid reset request."));

    if (user.getResetToken() == null
        || user.getResetTokenExpiresAt() == null
        || user.getResetTokenExpiresAt().isBefore(Instant.now())
        || !passwordEncoder.matches(req.resetToken().trim().toUpperCase(), user.getResetToken())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired password reset code.");
    }

    user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
    user.setResetToken(null);
    user.setResetTokenExpiresAt(null);
    user.setMustChangePassword(false);
    userRepository.save(user);
    return Map.of("message", "Password reset successful. You can now sign in.");
  }

  public UserProfileResponse getProfileByEmail(String email) {
    UserEntity user =
        userRepository
            .findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
    return toProfile(user);
  }

  @Transactional
  public UserProfileResponse updateProfile(String email, UpdateProfileRequest req) {
    UserEntity user =
        userRepository
            .findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
    user.setFullName(req.fullName().trim());
    if (req.phone() != null) {
      user.setPhone(req.phone().trim());
    }
    return toProfile(userRepository.save(user));
  }

  public static UserProfileResponse toProfile(UserEntity u) {
    return new UserProfileResponse(
        u.getId(),
        u.getUsername(),
        u.getFullName(),
        u.getEmail(),
        u.getPhone(),
        u.getRole().name(),
        u.isMustChangePassword());
  }
}
