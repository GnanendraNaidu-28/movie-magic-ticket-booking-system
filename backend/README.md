# MOVIE MAGIC — Backend API (`backend/api`)

Java 21 LTS + Spring Boot 3.4.5 REST API for MOVIE MAGIC.

## Package Structure

- `com.moviemagic.api.config` — `SecurityConfig`, `CorsConfig`, `CatalogSeeder`, `SnackSeeder`, `WebResourceConfig`
- `com.moviemagic.api.controller` — `AuthController`, `MovieController`, `TheatreController`, `SeatBookingController`, `SnackController`, `PaymentController`, `AdminController`, `MediaController`, `HealthController`
- `com.moviemagic.api.service` — `AuthService`, `MovieService`, `BookingService`, `SnackService`, `PaymentService`, `HttpRazorpayGatewayClient`, `AdminService`
- `com.moviemagic.api.security` — `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService`, `LoginRateLimiter`
- `com.moviemagic.api.aws` — `AwsProperties`, `AwsClientConfig`, `DynamoDbSchemaManager`, `DynamoDbBookingStore`, `S3MediaService`, `SecretsManagerService`
- `com.moviemagic.api.notification` — `SnsNotificationService`
- `com.moviemagic.api.monitoring` — `CloudWatchMonitoringService`, `RequestMonitoringFilter`

## Configuration Profiles

- **`local` (default)**: Embedded H2 database (`./data/moviemagic`), local media uploads (`./uploads`), in-process monitoring & notification logging. Zero AWS credentials required.
- **`aws`**: Activates Amazon DynamoDB (12 tables with GSIs, conditional seat locking, `TransactWriteItems`, and TTL), Amazon SNS topics, Amazon CloudWatch metrics/logs, Amazon S3 media uploads, and optional AWS Secrets Manager.

## Running Locally & Testing

```powershell
# Run automated test suite
mvn -f backend/api/pom.xml test

# Run API locally (default local profile)
mvn -f backend/api/pom.xml spring-boot:run

# Run with AWS profile
mvn -f backend/api/pom.xml spring-boot:run "-Dspring-boot.run.profiles=aws"
```
