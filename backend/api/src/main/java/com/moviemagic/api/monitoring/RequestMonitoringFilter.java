package com.moviemagic.api.monitoring;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RequestMonitoringFilter extends OncePerRequestFilter {

  private final CloudWatchMonitoringService monitoringService;

  public RequestMonitoringFilter(CloudWatchMonitoringService monitoringService) {
    this.monitoringService = monitoringService;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    long start = System.currentTimeMillis();
    try {
      filterChain.doFilter(request, response);
    } finally {
      long elapsed = Math.max(0, System.currentTimeMillis() - start);
      if (request.getRequestURI().startsWith("/api/")) {
        monitoringService.recordApiRequest(
            request.getMethod(), request.getRequestURI(), response.getStatus(), elapsed);
      }
    }
  }
}
