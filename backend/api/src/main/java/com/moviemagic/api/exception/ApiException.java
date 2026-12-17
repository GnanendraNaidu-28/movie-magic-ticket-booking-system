package com.moviemagic.api.exception;

import java.util.Collections;
import java.util.List;
import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {
  private final HttpStatus status;
  private final String code;
  private final List<String> conflictedSeats;

  public ApiException(HttpStatus status, String message) {
    super(message);
    this.status = status;
    this.code = null;
    this.conflictedSeats = Collections.emptyList();
  }

  public ApiException(HttpStatus status, String code, String message) {
    super(message);
    this.status = status;
    this.code = code;
    this.conflictedSeats = Collections.emptyList();
  }

  public ApiException(HttpStatus status, String message, List<String> conflictedSeats) {
    super(message);
    this.status = status;
    this.code = "SEAT_CONFLICT";
    this.conflictedSeats = conflictedSeats == null ? Collections.emptyList() : conflictedSeats;
  }

  public HttpStatus getStatus() { return status; }
  public String getCode() { return code; }
  public List<String> getConflictedSeats() { return conflictedSeats; }
}
