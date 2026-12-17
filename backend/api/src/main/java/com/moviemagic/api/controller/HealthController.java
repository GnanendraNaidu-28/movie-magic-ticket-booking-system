package com.moviemagic.api.controller;

import com.moviemagic.api.aws.AwsProperties;
import com.moviemagic.api.monitoring.CloudWatchMonitoringService;
import com.moviemagic.api.repository.MovieRepository;
import com.moviemagic.api.repository.ShowtimeRepository;
import com.moviemagic.api.repository.SnackRepository;
import com.moviemagic.api.repository.TheatreRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

  private final MovieRepository movieRepository;
  private final TheatreRepository theatreRepository;
  private final ShowtimeRepository showtimeRepository;
  private final SnackRepository snackRepository;
  private final AwsProperties awsProperties;
  private final CloudWatchMonitoringService monitoringService;
  private final String paymentMode;
  private final String databaseMode;

  public HealthController(
      MovieRepository movieRepository,
      TheatreRepository theatreRepository,
      ShowtimeRepository showtimeRepository,
      SnackRepository snackRepository,
      AwsProperties awsProperties,
      CloudWatchMonitoringService monitoringService,
      @Value("${app.payment.provider-mode:TEST_UNCONFIGURED}") String paymentMode,
      @Value("${app.database.mode:local}") String databaseMode) {
    this.movieRepository = movieRepository;
    this.theatreRepository = theatreRepository;
    this.showtimeRepository = showtimeRepository;
    this.snackRepository = snackRepository;
    this.awsProperties = awsProperties;
    this.monitoringService = monitoringService;
    this.paymentMode = paymentMode;
    this.databaseMode = databaseMode;
  }

  @GetMapping
  public Map<String, Object> health() {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", "UP");
    body.put("service", "movie-magic-api");
    body.put("database", "movie_magic_db");
    body.put("databaseMode", databaseMode);
    body.put("movieCount", movieRepository.count());
    body.put("theatreCount", theatreRepository.count());
    body.put("showtimeCount", showtimeRepository.count());
    body.put("snackCount", snackRepository.count());
    body.put("paymentMode", paymentMode);
    body.put(
        "aws",
        Map.of(
            "region", awsProperties.getRegion(),
            "dynamodbEnabled", awsProperties.getDynamodb().isEnabled(),
            "snsEnabled", awsProperties.getSns().isEnabled(),
            "cloudwatchEnabled", awsProperties.getCloudwatch().isEnabled(),
            "s3Enabled", awsProperties.getS3().isEnabled()));
    body.put("monitoring", monitoringService.getMetricsSnapshot());
    body.put("timestamp", Instant.now().toString());
    return body;
  }
}
