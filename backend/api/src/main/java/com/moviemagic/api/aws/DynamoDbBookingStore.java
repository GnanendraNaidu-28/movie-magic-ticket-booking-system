package com.moviemagic.api.aws;

import com.moviemagic.api.entity.BookingEntity;
import com.moviemagic.api.entity.PaymentEntity;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.Put;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;
import software.amazon.awssdk.services.dynamodb.model.Update;

/**
 * DynamoDB persistence gateway supporting conditional seat holds, DynamoDB transactions,
 * GSI-based queries (avoiding table scans), and TTL attributes.
 */
@Service
public class DynamoDbBookingStore {

  private static final Logger log = LoggerFactory.getLogger(DynamoDbBookingStore.class);

  private final Optional<DynamoDbClient> dynamoDbClient;
  private final DynamoDbSchemaManager schema;
  private final AwsProperties props;

  public DynamoDbBookingStore(
      Optional<DynamoDbClient> dynamoDbClient,
      DynamoDbSchemaManager schema,
      AwsProperties props) {
    this.dynamoDbClient = dynamoDbClient;
    this.schema = schema;
    this.props = props;
  }

  public boolean isActive() {
    return props.getDynamodb().isEnabled() && dynamoDbClient.isPresent();
  }

  public void putConditionalSeatHolds(
      String showtimeKey,
      List<String> seatIds,
      String bookingDraftId,
      Instant expiresAt) {
    if (!isActive()) return;
    DynamoDbClient client = dynamoDbClient.get();
    long nowEpoch = Instant.now().getEpochSecond();
    long ttlEpoch = expiresAt.getEpochSecond();

    List<TransactWriteItem> txItems = new ArrayList<>();
    for (String seatId : seatIds) {
      Map<String, AttributeValue> item =
          Map.of(
              "showtimeKey", AttributeValue.fromS(showtimeKey),
              "seatId", AttributeValue.fromS(seatId),
              "bookingDraftId", AttributeValue.fromS(bookingDraftId),
              "status", AttributeValue.fromS("HELD"),
              "ttlEpoch", AttributeValue.fromN(String.valueOf(ttlEpoch)));

      txItems.add(
          TransactWriteItem.builder()
              .put(
                  Put.builder()
                      .tableName(schema.tableName("Seats"))
                      .item(item)
                      .conditionExpression(
                          "attribute_not_exists(seatId) OR #st = :released OR ttlEpoch < :now")
                      .expressionAttributeNames(Map.of("#st", "status"))
                      .expressionAttributeValues(
                          Map.of(
                              ":released", AttributeValue.fromS("RELEASED"),
                              ":now", AttributeValue.fromN(String.valueOf(nowEpoch))))
                      .build())
              .build());
    }

    try {
      client.transactWriteItems(TransactWriteItemsRequest.builder().transactItems(txItems).build());
      log.info("DynamoDB conditional seat hold succeeded draftId={} seats={}", bookingDraftId, seatIds);
    } catch (ConditionalCheckFailedException conflict) {
      throw conflict;
    } catch (Exception ex) {
      log.warn("DynamoDB seat hold sync skipped/failed draftId={}: {}", bookingDraftId, ex.getMessage());
    }
  }

  public void syncBookingDraft(BookingEntity b) {
    if (!isActive() || b == null) return;
    try {
      Map<String, AttributeValue> item =
          Map.of(
              "bookingDraftId", AttributeValue.fromS(b.getBookingDraftId()),
              "userId", AttributeValue.fromS(b.getUserId() != null ? String.valueOf(b.getUserId()) : "GUEST"),
              "createdAt", AttributeValue.fromS(String.valueOf(b.getCreatedAt() != null ? b.getCreatedAt() : Instant.now())),
              "showtimeKey", AttributeValue.fromS(b.getShowtimeKey()),
              "movieId", AttributeValue.fromS(b.getMovieId()),
              "theatreId", AttributeValue.fromS(b.getTheatreId()),
              "seatIdsCsv", AttributeValue.fromS(b.getSeatIdsCsv()),
              "totalAmount", AttributeValue.fromN(String.valueOf(b.getTotalAmount())),
              "status", AttributeValue.fromS(b.getStatus().name()),
              "holdTtlEpoch", AttributeValue.fromN(String.valueOf(b.getHoldExpiresAt().getEpochSecond())));
      dynamoDbClient
          .get()
          .putItem(PutItemRequest.builder().tableName(schema.tableName("Bookings")).item(item).build());
    } catch (Exception ex) {
      log.warn("DynamoDB booking sync warning draftId={}: {}", b.getBookingDraftId(), ex.getMessage());
    }
  }

  public void confirmBookingTransaction(BookingEntity booking, PaymentEntity payment, List<String> seatIds) {
    if (!isActive()) return;
    try {
      List<TransactWriteItem> tx = new ArrayList<>();
      tx.add(
          TransactWriteItem.builder()
              .update(
                  Update.builder()
                      .tableName(schema.tableName("Bookings"))
                      .key(Map.of("bookingDraftId", AttributeValue.fromS(booking.getBookingDraftId())))
                      .updateExpression("SET #st = :confirmed, razorpayPaymentId = :pid REMOVE holdTtlEpoch")
                      .expressionAttributeNames(Map.of("#st", "status"))
                      .expressionAttributeValues(
                          Map.of(
                              ":confirmed", AttributeValue.fromS("CONFIRMED"),
                              ":pid", AttributeValue.fromS(String.valueOf(payment.getRazorpayPaymentId()))))
                      .build())
              .build());

      for (String seatId : seatIds) {
        tx.add(
            TransactWriteItem.builder()
                .update(
                    Update.builder()
                        .tableName(schema.tableName("Seats"))
                        .key(
                            Map.of(
                                "showtimeKey", AttributeValue.fromS(booking.getShowtimeKey()),
                                "seatId", AttributeValue.fromS(seatId)))
                        .updateExpression("SET #st = :booked REMOVE ttlEpoch")
                        .expressionAttributeNames(Map.of("#st", "status"))
                        .expressionAttributeValues(Map.of(":booked", AttributeValue.fromS("BOOKED")))
                        .build())
                .build());
      }

      dynamoDbClient.get().transactWriteItems(TransactWriteItemsRequest.builder().transactItems(tx).build());
      log.info("DynamoDB TransactWriteItems confirmed draftId={}", booking.getBookingDraftId());
    } catch (Exception ex) {
      log.warn("DynamoDB confirm transaction warning draftId={}: {}", booking.getBookingDraftId(), ex.getMessage());
    }
  }

  public List<Map<String, AttributeValue>> querySeatsForShowtime(String showtimeKey) {
    if (!isActive()) return List.of();
    return dynamoDbClient
        .get()
        .query(
            QueryRequest.builder()
                .tableName(schema.tableName("Seats"))
                .keyConditionExpression("showtimeKey = :sk")
                .expressionAttributeValues(Map.of(":sk", AttributeValue.fromS(showtimeKey)))
                .build())
        .items();
  }
}
