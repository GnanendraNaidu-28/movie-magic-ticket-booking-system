package com.moviemagic.api.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moviemagic.api.repository.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

  private final JwtService jwtService;
  private final UserRepository userRepository;
  private final ObjectMapper objectMapper;

  public JwtAuthenticationFilter(
      JwtService jwtService, UserRepository userRepository, ObjectMapper objectMapper) {
    this.jwtService = jwtService;
    this.userRepository = userRepository;
    this.objectMapper = objectMapper;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    String authHeader = request.getHeader("Authorization");
    if (authHeader != null && authHeader.startsWith("Bearer ")) {
      String token = authHeader.substring(7).trim();
      if (jwtService.isTokenValid(token)
          && SecurityContextHolder.getContext().getAuthentication() == null) {
        Claims claims = jwtService.parseClaims(token);
        String email = claims.getSubject();
        String role = claims.get("role", String.class);
        if (email != null && role != null) {
          boolean mustChangePassword =
              userRepository
                  .findByEmailIgnoreCase(email)
                  .map(u -> u.isMustChangePassword())
                  .orElse(Boolean.TRUE.equals(claims.get("mcp", Boolean.class)));

          if (mustChangePassword && isAdminWriteOrProtectedDataRoute(request.getRequestURI())) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("timestamp", Instant.now().toString());
            body.put("status", 403);
            body.put("error", "Forbidden");
            body.put("code", "PASSWORD_CHANGE_REQUIRED");
            body.put(
                "message",
                "Initial administrator password must be changed on first login before accessing admin resources.");
            body.put("path", request.getRequestURI());
            objectMapper.writeValue(response.getOutputStream(), body);
            return;
          }

          UsernamePasswordAuthenticationToken auth =
              new UsernamePasswordAuthenticationToken(
                  email, null, List.of(new SimpleGrantedAuthority(role)));
          auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
          SecurityContextHolder.getContext().setAuthentication(auth);
        }
      }
    }

    filterChain.doFilter(request, response);
  }

  private boolean isAdminWriteOrProtectedDataRoute(String uri) {
    return uri != null && uri.startsWith("/api/v1/admin");
  }
}
