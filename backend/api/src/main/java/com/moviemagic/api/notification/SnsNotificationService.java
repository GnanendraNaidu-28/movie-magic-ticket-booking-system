package com.moviemagic.api.notification;

import com.moviemagic.api.aws.AwsProperties;
import com.moviemagic.api.entity.NotificationEntity;
import com.moviemagic.api.monitoring.CloudWatchMonitoringService;
import com.moviemagic.api.repository.NotificationRepository;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.MessageAttributeValue;
import software.amazon.awssdk.services.sns.model.PublishRequest;
import software.amazon.awssdk.services.sns.model.PublishResponse;

/**
 * Topic-based Amazon SNS notification service for booking confirmations,
 * payment status, cancellations, admin alerts, and system events.
 */
@Service
public class SnsNotificationService {

  private static final Logger log = LoggerFactory.getLogger(SnsNotificationService.class);

  private final Optional<SnsClient> snsClient;
  private final AwsProperties props;
  private final NotificationRepository notificationRepository;
  private final CloudWatchMonitoringService monitoringService;

  public SnsNotificationService(
      Optional<SnsClient> snsClient,
      AwsProperties props,
      NotificationRepository notificationRepository,
      CloudWatchMonitoringService monitoringService) {
    this.snsClient = snsClient;
    this.props = props;
    this.notificationRepository = notificationRepository;
    this.monitoringService = monitoringService;
  }

  public NotificationEntity publish(String topicKey, String eventType, String subject, String message) {
    NotificationEntity record = new NotificationEntity();
    record.setId("NTF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
    record.setTopic(topicKey);
    record.setEventType(eventType);
    record.setSubject(subject);
    record.setMessage(message);

    String topicArn = resolveTopicArn(topicKey);
    if (props.getSns().isEnabled() && snsClient.isPresent() && !topicArn.isBlank()) {
      try {
        PublishResponse response =
            snsClient
                .get()
                .publish(
                    PublishRequest.builder()
                        .topicArn(topicArn)
                        .subject(subject.length() > 95 ? subject.substring(0, 95) : subject)
                        .message(message)
                        .messageAttributes(
                            Map.of(
                                "eventType",
                                MessageAttributeValue.builder()
                                    .dataType("String")
                                    .stringValue(eventType)
                                    .build()))
                        .build());
        record.setDeliveryStatus("SNS_PUBLISHED");
        record.setExternalMessageId(response.messageId());
        log.info("Published SNS notification id={} topic={} msgId={}", record.getId(), topicKey, response.messageId());
      } catch (Exception ex) {
        record.setDeliveryStatus("FAILED");
        monitoringService.incrementMetric("notification.failure");
        log.error("SNS publish failed for topic={} event={}: {}", topicKey, eventType, ex.getMessage());
      }
    } else {
      record.setDeliveryStatus("LOCAL_LOGGED");
      log.info("Notification [{}] topic={} event={} subject={}", record.getDeliveryStatus(), topicKey, eventType, subject);
    }

    return notificationRepository.save(record);
  }

  private String resolveTopicArn(String topicKey) {
    return switch (topicKey) {
      case "booking-confirmations" -> safe(props.getSns().getBookingConfirmationsTopicArn());
      case "payment-status" -> safe(props.getSns().getPaymentStatusTopicArn());
      case "booking-cancellations" -> safe(props.getSns().getBookingCancellationsTopicArn());
      case "admin-alerts" -> safe(props.getSns().getAdminAlertsTopicArn());
      default -> safe(props.getSns().getSystemEventsTopicArn());
    };
  }

  private String safe(String val) {
    return val == null ? "" : val.trim();
  }
}
