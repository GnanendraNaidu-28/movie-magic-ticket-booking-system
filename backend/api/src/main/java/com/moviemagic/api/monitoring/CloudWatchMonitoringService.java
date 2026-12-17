package com.moviemagic.api.monitoring;

import com.moviemagic.api.aws.AwsProperties;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient;
import software.amazon.awssdk.services.cloudwatch.model.MetricDatum;
import software.amazon.awssdk.services.cloudwatch.model.PutMetricDataRequest;
import software.amazon.awssdk.services.cloudwatch.model.StandardUnit;
import software.amazon.awssdk.services.cloudwatchlogs.CloudWatchLogsClient;
import software.amazon.awssdk.services.cloudwatchlogs.model.InputLogEvent;
import software.amazon.awssdk.services.cloudwatchlogs.model.PutLogEventsRequest;

/**
 * Operational monitoring service publishing custom metrics & redacted structured logs
 * to Amazon CloudWatch when enabled, while maintaining live local metrics for health & analytics.
 */
@Service
public class CloudWatchMonitoringService {

  private static final Logger log = LoggerFactory.getLogger(CloudWatchMonitoringService.class);

  private final Optional<CloudWatchClient> cloudWatchClient;
  private final Optional<CloudWatchLogsClient> logsClient;
  private final AwsProperties props;
  private final Map<String, AtomicLong> counters = new ConcurrentHashMap<>();
  private final AtomicLong totalLatencyMs = new AtomicLong(0);
  private final AtomicLong requestCount = new AtomicLong(0);

  public CloudWatchMonitoringService(
      Optional<CloudWatchClient> cloudWatchClient,
      Optional<CloudWatchLogsClient> logsClient,
      AwsProperties props) {
    this.cloudWatchClient = cloudWatchClient;
    this.logsClient = logsClient;
    this.props = props;
  }

  public void recordApiRequest(String method, String path, int status, long durationMs) {
    requestCount.incrementAndGet();
    totalLatencyMs.addAndGet(durationMs);
    incrementMetric("api.requests");
    if (status >= 500) {
      incrementMetric("api.errors.5xx");
    } else if (status >= 400) {
      incrementMetric("api.errors.4xx");
    }
    log.info("API {} {} status={} durationMs={}", method, path, status, durationMs);
    emitMetricToCloudWatch("ApiLatencyMs", durationMs, StandardUnit.MILLISECONDS);
  }

  public void incrementMetric(String metricName) {
    counters.computeIfAbsent(metricName, k -> new AtomicLong(0)).incrementAndGet();
    emitMetricToCloudWatch(metricName, 1.0, StandardUnit.COUNT);
  }

  public void recordOperationalLog(String level, String event, String safeMessage) {
    String sanitized = redactSensitive(safeMessage);
    log.info("[{}] event={} msg={}", level, event, sanitized);
    if (props.getCloudwatch().isEnabled() && logsClient.isPresent()) {
      try {
        logsClient
            .get()
            .putLogEvents(
                PutLogEventsRequest.builder()
                    .logGroupName(props.getCloudwatch().getLogGroupName())
                    .logStreamName(props.getCloudwatch().getLogStreamName())
                    .logEvents(
                        List.of(
                            InputLogEvent.builder()
                                .timestamp(Instant.now().toEpochMilli())
                                .message(String.format("{\"level\":\"%s\",\"event\":\"%s\",\"message\":\"%s\"}", level, event, sanitized.replace("\"", "'")))
                                .build()))
                    .build());
      } catch (Exception ex) {
        log.debug("CloudWatch log event skipped: {}", ex.getMessage());
      }
    }
  }

  public Map<String, Object> getMetricsSnapshot() {
    Map<String, Object> out = new LinkedHashMap<>();
    long count = requestCount.get();
    out.put("cloudWatchEnabled", props.getCloudwatch().isEnabled());
    out.put("totalRequests", count);
    out.put("avgLatencyMs", count > 0 ? totalLatencyMs.get() / count : 0);
    Map<String, Long> counterValues = new LinkedHashMap<>();
    counters.forEach((k, v) -> counterValues.put(k, v.get()));
    out.put("counters", counterValues);
    return out;
  }

  private void emitMetricToCloudWatch(String name, double value, StandardUnit unit) {
    if (!props.getCloudwatch().isEnabled() || cloudWatchClient.isEmpty()) {
      return;
    }
    try {
      cloudWatchClient
          .get()
          .putMetricData(
              PutMetricDataRequest.builder()
                  .namespace(props.getCloudwatch().getNamespace())
                  .metricData(
                      MetricDatum.builder()
                          .metricName(name)
                          .value(value)
                          .unit(unit)
                          .timestamp(Instant.now())
                          .build())
                  .build());
    } catch (Exception ex) {
      log.debug("CloudWatch PutMetricData skipped for {}: {}", name, ex.getMessage());
    }
  }

  public static String redactSensitive(String input) {
    if (input == null) return "";
    return input
        .replaceAll("(?i)(password|secret|token|signature|authorization)=([^&\\s,]+)", "$1=[REDACTED]")
        .replaceAll("rzp_test_[A-Za-z0-9]+", "rzp_test_[REDACTED]");
  }
}
