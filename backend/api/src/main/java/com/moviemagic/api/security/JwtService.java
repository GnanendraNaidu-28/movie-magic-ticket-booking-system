package com.moviemagic.api.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

  private final SecretKey signingKey;
  private final long expirationMs;

  public JwtService(
      @Value("${app.jwt.secret}") String secret,
      @Value("${app.jwt.expiration-ms:86400000}") long expirationMs) {
    if (secret == null || secret.isBlank()) {
      throw new IllegalStateException("JWT_SECRET environment variable must be configured.");
    }
    byte[] raw = secret.getBytes(StandardCharsets.UTF_8);
    if (raw.length < 32) {
      try {
        raw = MessageDigest.getInstance("SHA-256").digest(raw);
      } catch (Exception e) {
        throw new IllegalStateException("Failed to initialize JWT signing key.", e);
      }
    }
    this.signingKey = Keys.hmacShaKeyFor(raw);
    this.expirationMs = expirationMs;
  }

  public String generateToken(
      Long userId, String email, String fullName, String role, boolean mustChangePassword) {
    Date now = new Date();
    Date expiry = new Date(now.getTime() + expirationMs);

    return Jwts.builder()
        .subject(email)
        .claim("uid", userId)
        .claim("name", fullName)
        .claim("role", role)
        .claim("mcp", mustChangePassword)
        .issuedAt(now)
        .expiration(expiry)
        .signWith(signingKey)
        .compact();
  }

  public Claims parseClaims(String token) {
    return Jwts.parser()
        .verifyWith(signingKey)
        .build()
        .parseSignedClaims(token)
        .getPayload();
  }

  public boolean isTokenValid(String token) {
    try {
      Claims claims = parseClaims(token);
      return claims.getExpiration() != null && claims.getExpiration().after(new Date());
    } catch (Exception ex) {
      return false;
    }
  }
}
