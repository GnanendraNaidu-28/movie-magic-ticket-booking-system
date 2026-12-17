package com.moviemagic.api.aws;

import jakarta.annotation.PostConstruct;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.CreateTableRequest;
import software.amazon.awssdk.services.dynamodb.model.GlobalSecondaryIndex;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.Projection;
import software.amazon.awssdk.services.dynamodb.model.ProjectionType;
import software.amazon.awssdk.services.dynamodb.model.ResourceInUseException;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;
import software.amazon.awssdk.services.dynamodb.model.TimeToLiveSpecification;
import software.amazon.awssdk.services.dynamodb.model.UpdateTimeToLiveRequest;

/**
 * Provisions and manages all 12 MOVIE MAGIC Amazon DynamoDB tables with GSIs and TTL.
 */
@Component
public class DynamoDbSchemaManager {

  private static final Logger log = LoggerFactory.getLogger(DynamoDbSchemaManager.class);

  private final Optional<DynamoDbClient> dynamoDbClient;
  private final AwsProperties props;

  public DynamoDbSchemaManager(Optional<DynamoDbClient> dynamoDbClient, AwsProperties props) {
    this.dynamoDbClient = dynamoDbClient;
    this.props = props;
  }

  public String tableName(String logicalName) {
    return props.getDynamodb().getTablePrefix() + logicalName;
  }

  @PostConstruct
  public void ensureTablesIfConfigured() {
    if (!props.getDynamodb().isEnabled()
        || !props.getDynamodb().isAutoCreateTables()
        || dynamoDbClient.isEmpty()) {
      return;
    }

    DynamoDbClient client = dynamoDbClient.get();
    List<CreateTableRequest> definitions = buildAllTableDefinitions();
    for (CreateTableRequest req : definitions) {
      try {
        client.createTable(req);
        log.info("Created DynamoDB table {}", req.tableName());
      } catch (ResourceInUseException alreadyExists) {
        log.debug("DynamoDB table {} already exists", req.tableName());
      } catch (Exception ex) {
        log.warn("Could not auto-create DynamoDB table {}: {}", req.tableName(), ex.getMessage());
      }
    }

    enableTtl(client, tableName("Seats"), "ttlEpoch");
    enableTtl(client, tableName("Bookings"), "holdTtlEpoch");
  }

  public List<CreateTableRequest> buildAllTableDefinitions() {
    return List.of(
        simpleTableWithGsi(
            tableName("Users"), "userId", "EmailIndex", "email", null),
        simpleTableWithGsi(
            tableName("Movies"), "movieId", "StatusReleaseDateIndex", "status", "releaseDate"),
        simpleTableWithGsi(
            tableName("Theatres"), "theatreId", "CityIndex", "city", "theatreId"),
        simpleTableWithGsi(
            tableName("Showtimes"), "showtimeKey", "MovieDateIndex", "movieId", "showDate"),
        compositeTable(tableName("Seats"), "showtimeKey", "seatId"),
        simpleTableWithGsi(
            tableName("Bookings"), "bookingDraftId", "UserBookingsIndex", "userId", "createdAt"),
        compositeTable(tableName("BookingItems"), "bookingDraftId", "itemId"),
        simpleTableWithGsi(
            tableName("SnackProducts"), "snackId", "CategoryOrderIndex", "categoryId", "displayOrder"),
        compositeTable(tableName("SnackOrders"), "bookingDraftId", null),
        simpleTableWithGsi(
            tableName("Payments"), "paymentReference", "RazorpayOrderIndex", "razorpayOrderId", null),
        simpleTableWithGsi(
            tableName("Notifications"), "notificationId", "TopicCreatedAtIndex", "topic", "createdAt"),
        simpleTableWithGsi(
            tableName("AdminUsers"), "adminId", "UsernameIndex", "username", null));
  }

  private void enableTtl(DynamoDbClient client, String table, String ttlAttribute) {
    try {
      client.updateTimeToLive(
          UpdateTimeToLiveRequest.builder()
              .tableName(table)
              .timeToLiveSpecification(
                  TimeToLiveSpecification.builder()
                      .enabled(true)
                      .attributeName(ttlAttribute)
                      .build())
              .build());
    } catch (Exception ex) {
      log.debug("Skipping TTL update on {}: {}", table, ex.getMessage());
    }
  }

  private CreateTableRequest compositeTable(String name, String pk, String sk) {
    CreateTableRequest.Builder b =
        CreateTableRequest.builder()
            .tableName(name)
            .billingMode(BillingMode.PAY_PER_REQUEST);

    if (sk == null) {
      b.keySchema(KeySchemaElement.builder().attributeName(pk).keyType(KeyType.HASH).build())
          .attributeDefinitions(
              AttributeDefinition.builder()
                  .attributeName(pk)
                  .attributeType(ScalarAttributeType.S)
                  .build());
    } else {
      b.keySchema(
              KeySchemaElement.builder().attributeName(pk).keyType(KeyType.HASH).build(),
              KeySchemaElement.builder().attributeName(sk).keyType(KeyType.RANGE).build())
          .attributeDefinitions(
              AttributeDefinition.builder()
                  .attributeName(pk)
                  .attributeType(ScalarAttributeType.S)
                  .build(),
              AttributeDefinition.builder()
                  .attributeName(sk)
                  .attributeType(ScalarAttributeType.S)
                  .build());
    }
    return b.build();
  }

  private CreateTableRequest simpleTableWithGsi(
      String name, String pk, String gsiName, String gsiPk, String gsiSk) {
    java.util.List<AttributeDefinition> attrs = new java.util.ArrayList<>();
    attrs.add(
        AttributeDefinition.builder().attributeName(pk).attributeType(ScalarAttributeType.S).build());
    if (!gsiPk.equals(pk)) {
      attrs.add(
          AttributeDefinition.builder()
              .attributeName(gsiPk)
              .attributeType(ScalarAttributeType.S)
              .build());
    }
    if (gsiSk != null && !gsiSk.equals(pk) && !gsiSk.equals(gsiPk)) {
      attrs.add(
          AttributeDefinition.builder()
              .attributeName(gsiSk)
              .attributeType(ScalarAttributeType.S)
              .build());
    }

    GlobalSecondaryIndex.Builder gsiBuilder =
        GlobalSecondaryIndex.builder()
            .indexName(gsiName)
            .projection(Projection.builder().projectionType(ProjectionType.ALL).build());
    if (gsiSk == null) {
      gsiBuilder.keySchema(
          KeySchemaElement.builder().attributeName(gsiPk).keyType(KeyType.HASH).build());
    } else {
      gsiBuilder.keySchema(
          KeySchemaElement.builder().attributeName(gsiPk).keyType(KeyType.HASH).build(),
          KeySchemaElement.builder().attributeName(gsiSk).keyType(KeyType.RANGE).build());
    }

    return CreateTableRequest.builder()
        .tableName(name)
        .billingMode(BillingMode.PAY_PER_REQUEST)
        .keySchema(KeySchemaElement.builder().attributeName(pk).keyType(KeyType.HASH).build())
        .attributeDefinitions(attrs)
        .globalSecondaryIndexes(gsiBuilder.build())
        .build();
  }
}
