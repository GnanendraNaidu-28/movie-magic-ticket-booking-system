package com.moviemagic.api.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moviemagic.api.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

  private final JwtAuthenticationFilter jwtAuthenticationFilter;
  private final ObjectMapper objectMapper;

  public SecurityConfig(
      JwtAuthenticationFilter jwtAuthenticationFilter, ObjectMapper objectMapper) {
    this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    this.objectMapper = objectMapper;
  }

  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http.csrf(AbstractHttpConfigurer::disable)
        .cors(Customizer.withDefaults())
        .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(
            ex ->
                ex.authenticationEntryPoint(
                        (req, res, authEx) -> {
                          res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                          res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                          Map<String, Object> body = new LinkedHashMap<>();
                          body.put("timestamp", Instant.now().toString());
                          body.put("status", 401);
                          body.put("error", "Unauthorized");
                          body.put("message", "Authentication required.");
                          body.put("path", req.getRequestURI());
                          objectMapper.writeValue(res.getOutputStream(), body);
                        })
                    .accessDeniedHandler(
                        (req, res, deniedEx) -> {
                          res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                          res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                          Map<String, Object> body = new LinkedHashMap<>();
                          body.put("timestamp", Instant.now().toString());
                          body.put("status", 403);
                          body.put("error", "Forbidden");
                          body.put("message", "Admin role required for this operation.");
                          body.put("path", req.getRequestURI());
                          objectMapper.writeValue(res.getOutputStream(), body);
                        }))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(HttpMethod.OPTIONS, "/**")
                    .permitAll()
                    .requestMatchers("/uploads/**")
                    .permitAll()
                    .requestMatchers(
                        "/api/v1/health",
                        "/api/v1/auth/register",
                        "/api/v1/auth/login",
                        "/api/v1/auth/forgot-password",
                        "/api/v1/auth/reset-password")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/movies/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/theatres/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/showtimes/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/shows/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/snacks/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/payments/config")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.POST,
                        "/api/v1/payments/create-order",
                        "/api/v1/payments/orders",
                        "/api/v1/payments/verify",
                        "/api/v1/payments/fail",
                        "/api/v1/payments/webhook")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/bookings/holds", "/api/v1/bookings")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/v1/bookings/{draftId}",
                        "/api/v1/bookings/{draftId}/snacks")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/bookings/{draftId}/snacks")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.DELETE,
                        "/api/v1/bookings/{draftId}",
                        "/api/v1/bookings/{draftId}/snacks")
                    .permitAll()
                    .requestMatchers("/api/v1/admin/**")
                    .hasRole("ADMIN")
                    .anyRequest()
                    .authenticated())
        .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

    return http.build();
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder(12);
  }

  @Bean
  public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
      throws Exception {
    return config.getAuthenticationManager();
  }
}
