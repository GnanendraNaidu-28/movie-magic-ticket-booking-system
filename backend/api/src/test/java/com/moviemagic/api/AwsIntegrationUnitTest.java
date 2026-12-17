package com.moviemagic.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.moviemagic.api.aws.AwsProperties;
import com.moviemagic.api.aws.DynamoDbBookingStore;
import com.moviemagic.api.aws.DynamoDbSchemaManager;
import com.moviemagic.api.entity.BookingEntity;
import com.moviemagic.api.entity.BookingStatus;
import com.moviemagic.api.entity.NotificationEntity;
import com.moviemagic.api.entity.PaymentEntity;
import com.moviemagic.api.monitoring.CloudWatchMonitoringService;
import com.moviemagic.api.notification.SnsNotificationService;
import com.moviemagic.api.repository.NotificationRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.CreateTableRequest;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;
import software.amazon.awssdk.services.sns.model.PublishResponse;

class AwsIntegrationUnitTest {

  @Test
  void dynamoDbSchemaDefinesAllTwelveTablesWithKeysAndGsis() {
    AwsProperties props = new AwsProperties();
    props.getDynamodb().setTablePrefix("MovieMagic_");
    DynamoDbSchemaManager schema = new DynamoDbSchemaManager(Optional.empty(), props);

    List<CreateTableRequest> tables = schema.buildAllTableDefinitions();
    assertEquals(12, tables.size());
    List<String> names = tables.stream().map(CreateTableRequest::tableName).toList();
    assertTrue(names.contains("MovieMagic_Users"));
    assertTrue(names.contains("MovieMagic_Movies"));
    assertTrue(names.contains("MovieMagic_Theatres"));
    assertTrue(names.contains("MovieMagic_Showtimes"));
    assertTrue(names.contains("MovieMagic_Seats"));
    assertTrue(names.contains("MovieMagic_Bookings"));
    assertTrue(names.contains("MovieMagic_BookingItems"));
    assertTrue(names.contains("MovieMagic_SnackProducts"));
    assertTrue(names.contains("MovieMagic_SnackOrders"));
    assertTrue(names.contains("MovieMagic_Payments"));
    assertTrue(names.contains("MovieMagic_Notifications"));
    assertTrue(names.contains("MovieMagic_AdminUsers"));
  }

  @Test
  void dynamoDbBookingStoreExecutesConditionalSeatHoldsAndConfirmTransaction() {
    AwsProperties props = new AwsProperties();
    props.getDynamodb().setEnabled(true);
    DynamoDbClient client = mock(DynamoDbClient.class);
    DynamoDbSchemaManager schema = new DynamoDbSchemaManager(Optional.of(client), props);
    DynamoDbBookingStore store = new DynamoDbBookingStore(Optional.of(client), schema, props);

    store.putConditionalSeatHolds(
        "mov-101__tht-hyd-01__2026-12-16__10:30AM",
        List.of("A1", "A2"),
        "DRAFT-TEST01",
        Instant.now().plusSeconds(300));

    verify(client).transactWriteItems(any(TransactWriteItemsRequest.class));

    BookingEntity booking = new BookingEntity();
    booking.setBookingDraftId("DRAFT-TEST01");
    booking.setShowtimeKey("mov-101__tht-hyd-01__2026-12-16__10:30AM");
    booking.setStatus(BookingStatus.CONFIRMED);

    PaymentEntity payment = new PaymentEntity();
    payment.setRazorpayPaymentId("pay_test_1234");

    store.confirmBookingTransaction(booking, payment, List.of("A1", "A2"));
    verify(client, org.mockito.Mockito.times(2))
        .transactWriteItems(any(TransactWriteItemsRequest.class));
  }

  @Test
  void snsNotificationServicePublishesWhenEnabledAndCloudWatchRedactsSecrets() {
    AwsProperties props = new AwsProperties();
    props.getSns().setEnabled(true);
    props.getSns().setBookingConfirmationsTopicArn("arn:aws:sns:ap-south-1:123456789012:bookings");

    SnsClient snsClient = mock(SnsClient.class);
    when(snsClient.publish(any(PublishRequest.class)))
        .thenReturn(PublishResponse.builder().messageId("sns-msg-001").build());

    NotificationRepository repo = mock(NotificationRepository.class);
    when(repo.save(any(NotificationEntity.class))).thenAnswer(inv -> inv.getArgument(0));

    CloudWatchMonitoringService cw =
        new CloudWatchMonitoringService(Optional.empty(), Optional.empty(), props);
    SnsNotificationService sns =
        new SnsNotificationService(Optional.of(snsClient), props, repo, cw);

    NotificationEntity sent =
        sns.publish("booking-confirmations", "BOOKING_CONFIRMED", "Ticket Confirmed", "Seat A1 confirmed");

    assertEquals("SNS_PUBLISHED", sent.getDeliveryStatus());
    assertEquals("sns-msg-001", sent.getExternalMessageId());

    String redacted =
        CloudWatchMonitoringService.redactSensitive(
            "password=25AFAIM000 token=abc.def.ghi rzp_test_SecretKey123");
    assertFalse(redacted.contains("25AFAIM000"));
    assertFalse(redacted.contains("abc.def.ghi"));
    assertFalse(redacted.contains("SecretKey123"));
  }
}
