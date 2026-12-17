package com.moviemagic.api.security;

import com.moviemagic.api.exception.ApiException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * In-memory sliding-window login rate limiter to protect customer and admin login endpoints
 * against brute-force attempts.
 */
@Component
public class LoginRateLimiter {

  private static final int MAX_ATTEMPTS = 5;
  private static final long WINDOW_SECONDS = 300;

  private record AttemptState(int count, Instant windowStart) {}

  private final Map<String, AttemptState> attempts = new ConcurrentHashMap<>();

  public void assertAllowed(String key) {
    AttemptState state = attempts.get(key);
    if (state == null) return;
    Instant now = Instant.now();
    if (state.windowStart().plusSeconds(WINDOW_SECONDS).isBefore(now)) {
      attempts.remove(key);
      return;
    }
    if (state.count() >= MAX_ATTEMPTS) {
      throw new ApiException(
          HttpStatus.TOO_MANY_REQUESTS,
          "RATE_LIMITED",
          "Too many failed login attempts. Please wait 5 minutes before retrying.");
    }
  }

  public void recordFailure(String key) {
    Instant now = Instant.now();
    attempts.compute(
        key,
        (k, prev) -> {
          if (prev == null || prev.windowStart().plusSeconds(WINDOW_SECONDS).isBefore(now)) {
            return new AttemptState(1, now);
          }
          return new AttemptState(prev.count() + 1, prev.windowStart());
        });
  }

  public void recordSuccess(String key) {
    attempts.remove(key);
  }
}
