package com.moviemagic.api.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moviemagic.api.aws.DynamoDbBookingStore;
import com.moviemagic.api.dto.PaymentDtos.CreatePaymentOrderRequest;
import com.moviemagic.api.dto.PaymentDtos.FailPaymentRequest;
import com.moviemagic.api.dto.PaymentDtos.PaymentConfigResponse;
import com.moviemagic.api.dto.PaymentDtos.PaymentOrderResponse;
import com.moviemagic.api.dto.PaymentDtos.VerifyPaymentRequest;
import com.moviemagic.api.dto.PaymentDtos.VerifyPaymentResponse;
import com.moviemagic.api.dto.SnackDtos.SnackOrderItemDto;
import com.moviemagic.api.entity.BookingEntity;
import com.moviemagic.api.entity.BookingStatus;
import com.moviemagic.api.entity.MovieEntity;
import com.moviemagic.api.entity.PaymentEntity;
import com.moviemagic.api.entity.SnackOrderEntity;
import com.moviemagic.api.entity.TheatreEntity;
import com.moviemagic.api.exception.ApiException;
import com.moviemagic.api.monitoring.CloudWatchMonitoringService;
import com.moviemagic.api.notification.SnsNotificationService;
import com.moviemagic.api.repository.BookingRepository;
import com.moviemagic.api.repository.MovieRepository;
import com.moviemagic.api.repository.PaymentRepository;
import com.moviemagic.api.repository.SeatReservationRepository;
import com.moviemagic.api.repository.SnackOrderRepository;
import com.moviemagic.api.repository.TheatreRepository;
import com.moviemagic.api.service.RazorpayGatewayClient.RazorpayOrderResult;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

  private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

  private final BookingRepository bookingRepository;
  private final PaymentRepository paymentRepository;
  private final SeatReservationRepository seatReservationRepository;
  private final SnackOrderRepository snackOrderRepository;
  private final MovieRepository movieRepository;
  private final TheatreRepository theatreRepository;
  private final RazorpayGatewayClient razorpayClient;
  private final BookingService bookingService;
  private final DynamoDbBookingStore dynamoDbBookingStore;
  private final SnsNotificationService snsNotificationService;
  private final CloudWatchMonitoringService monitoringService;
  private final ObjectMapper objectMapper;
  private final String providerMode;

  public PaymentService(
      BookingRepository bookingRepository,
      PaymentRepository paymentRepository,
      SeatReservationRepository seatReservationRepository,
      SnackOrderRepository snackOrderRepository,
      MovieRepository movieRepository,
      TheatreRepository theatreRepository,
      RazorpayGatewayClient razorpayClient,
      BookingService bookingService,
      DynamoDbBookingStore dynamoDbBookingStore,
      SnsNotificationService snsNotificationService,
      CloudWatchMonitoringService monitoringService,
      ObjectMapper objectMapper,
      @Value("${app.payment.provider-mode:TEST_UNCONFIGURED}") String providerMode) {
    this.bookingRepository = bookingRepository;
    this.paymentRepository = paymentRepository;
    this.seatReservationRepository = seatReservationRepository;
    this.snackOrderRepository = snackOrderRepository;
    this.movieRepository = movieRepository;
    this.theatreRepository = theatreRepository;
    this.razorpayClient = razorpayClient;
    this.bookingService = bookingService;
    this.dynamoDbBookingStore = dynamoDbBookingStore;
    this.snsNotificationService = snsNotificationService;
    this.monitoringService = monitoringService;
    this.objectMapper = objectMapper;
    this.providerMode = providerMode;
  }

  public PaymentConfigResponse getConfig() {
    boolean configured = razorpayClient.isConfigured();
    String mode = configured ? "RAZORPAY_TEST" : providerMode;
    String msg =
        configured
            ? "Razorpay Test Mode is active. Only test transactions (rzp_test_*) are permitted."
            : "Razorpay Test Mode credentials are not configured in .env yet. Live payments remain disabled.";

    return new PaymentConfigResponse(
        mode, configured, razorpayClient.getPublicKeyId(), false, "INR", msg);
  }

  @Transactional
  public PaymentOrderResponse createOrder(
      CreatePaymentOrderRequest req, String headerIdempotencyKey) {
    bookingService.expireStaleBookingHolds();

    String draftId = req.bookingDraftId().trim();
    BookingEntity booking =
        bookingRepository
            .findByBookingDraftId(draftId)
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.NOT_FOUND, "Booking draft '" + draftId + "' not found."));

    if (booking.getStatus() == BookingStatus.CONFIRMED) {
      throw new ApiException(
          HttpStatus.CONFLICT, "This booking is already confirmed. Duplicate payment blocked.");
    }
    if (booking.getStatus() == BookingStatus.CANCELLED
        || booking.getStatus() == BookingStatus.FAILED) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "Booking hold is " + booking.getStatus().name() + " and seats were released.");
    }
    if (booking.getStatus() == BookingStatus.EXPIRED
        || booking.getHoldExpiresAt().isBefore(Instant.now())) {
      booking.setStatus(BookingStatus.EXPIRED);
      bookingRepository.save(booking);
      seatReservationRepository.releaseExpiredHolds(Instant.now());
      throw new ApiException(
          HttpStatus.GONE,
          "Your seat hold has expired. Please select your seats again.");
    }

    int amountPaise = booking.getTotalAmount() * 100;

    String idempotencyKey =
        headerIdempotencyKey != null && !headerIdempotencyKey.isBlank()
            ? headerIdempotencyKey.trim()
            : (req.idempotencyKey() != null && !req.idempotencyKey().isBlank()
                ? req.idempotencyKey().trim()
                : "ORD-" + draftId + "-" + booking.getTotalAmount());

    Optional<PaymentEntity> existingByIdem = paymentRepository.findByIdempotencyKey(idempotencyKey);
    if (existingByIdem.isPresent()
        && "CREATED".equals(existingByIdem.get().getStatus())
        && existingByIdem.get().getAmountPaise() == amountPaise) {
      return toOrderResponse(existingByIdem.get(), booking);
    }

    Optional<PaymentEntity> activeCreatedOrder =
        paymentRepository.findFirstByBookingDraftIdAndStatusOrderByCreatedAtDesc(
            draftId, "CREATED");
    if (activeCreatedOrder.isPresent()) {
      PaymentEntity prevOrder = activeCreatedOrder.get();
      if (prevOrder.getAmountPaise() == amountPaise) {
        return toOrderResponse(prevOrder, booking);
      }
      prevOrder.setStatus("SUPERSEDED");
      prevOrder.setFailureReason("Superseded due to updated snacks or booking total.");
      paymentRepository.save(prevOrder);
      if (idempotencyKey.equals(prevOrder.getIdempotencyKey())) {
        idempotencyKey = idempotencyKey + "-" + booking.getTotalAmount() + "-" + System.currentTimeMillis();
      }
    }

    RazorpayOrderResult order = razorpayClient.createOrder(amountPaise, "INR", draftId);

    PaymentEntity payment = new PaymentEntity();
    payment.setPaymentReference("PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
    payment.setBookingDraftId(draftId);
    payment.setRazorpayOrderId(order.orderId());
    payment.setAmountPaise(order.amountPaise());
    payment.setCurrency(order.currency());
    payment.setStatus("CREATED");
    payment.setIdempotencyKey(idempotencyKey);
    paymentRepository.save(payment);

    booking.setRazorpayOrderId(order.orderId());
    bookingRepository.save(booking);

    log.info(
        "Created Razorpay Test Order orderId={} bookingDraftId={} amountPaise={}",
        order.orderId(),
        draftId,
        amountPaise);
    return toOrderResponse(payment, booking);
  }

  @Transactional
  public VerifyPaymentResponse verifyCheckoutPayment(VerifyPaymentRequest req) {
    String draftId = req.bookingDraftId().trim();
    String orderId = req.razorpayOrderId().trim();
    String paymentId = req.razorpayPaymentId().trim();
    String signature = req.razorpaySignature().trim();

    BookingEntity booking =
        bookingRepository
            .findByBookingDraftId(draftId)
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.NOT_FOUND, "Booking draft '" + draftId + "' not found."));

    PaymentEntity payment =
        paymentRepository
            .findByRazorpayOrderId(orderId)
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.NOT_FOUND, "Payment order '" + orderId + "' not found."));

    if (!draftId.equals(payment.getBookingDraftId())) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "Payment order does not belong to booking '" + draftId + "'.");
    }

    if (booking.getStatus() == BookingStatus.CONFIRMED) {
      if (paymentId.equals(booking.getRazorpayPaymentId())) {
        return toVerifyResponse(
            payment, booking, true, "Payment already verified (idempotent response).");
      }
      throw new ApiException(
          HttpStatus.CONFLICT,
          "Booking is already confirmed under another payment ID. Duplicate payment blocked.");
    }

    if (booking.getStatus() == BookingStatus.CANCELLED
        || booking.getStatus() == BookingStatus.EXPIRED
        || booking.getStatus() == BookingStatus.FAILED) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "Booking hold is " + booking.getStatus().name() + " and cannot be confirmed.");
    }

    Optional<PaymentEntity> duplicatePaymentId = paymentRepository.findByRazorpayPaymentId(paymentId);
    if (duplicatePaymentId.isPresent()
        && !duplicatePaymentId.get().getId().equals(payment.getId())) {
      throw new ApiException(
          HttpStatus.CONFLICT, "This Razorpay payment ID has already been applied to another order.");
    }

    if (!razorpayClient.isConfigured()) {
      throw new ApiException(
          HttpStatus.SERVICE_UNAVAILABLE, "Razorpay Test Mode credentials are not configured.");
    }

    String expectedSignature = hmacSha256Hex(orderId + "|" + paymentId, razorpayClient.getKeySecret());
    if (!constantTimeEquals(expectedSignature, signature)) {
      payment.setStatus("FAILED");
      payment.setFailureReason("Invalid Razorpay checkout signature.");
      paymentRepository.save(payment);
      monitoringService.incrementMetric("payment.failure");
      snsNotificationService.publish(
          "payment-status",
          "PAYMENT_SIGNATURE_INVALID",
          "Payment verification failed for " + draftId,
          "Razorpay signature mismatch for order " + orderId);
      log.warn("Invalid Razorpay signature for draftId={} orderId={}", draftId, orderId);
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "Payment signature verification failed. Booking remains unconfirmed.");
    }

    return confirmBookingAndSeats(
        payment, booking, paymentId, signature, "CHECKOUT_CALLBACK");
  }

  @Transactional
  public Map<String, Object> recordPaymentFailure(FailPaymentRequest req) {
    String draftId = req.bookingDraftId().trim();
    BookingEntity booking =
        bookingRepository
            .findByBookingDraftId(draftId)
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.NOT_FOUND, "Booking draft '" + draftId + "' not found."));

    if (booking.getStatus() == BookingStatus.CONFIRMED) {
      throw new ApiException(
          HttpStatus.CONFLICT, "Confirmed bookings cannot be marked as failed.");
    }

    String reason =
        req.reason() != null && !req.reason().isBlank()
            ? req.reason().trim()
            : "Payment was cancelled or failed at Razorpay checkout.";

    if (req.razorpayOrderId() != null && !req.razorpayOrderId().isBlank()) {
      paymentRepository
          .findByRazorpayOrderId(req.razorpayOrderId().trim())
          .ifPresent(
              p -> {
                if (!"CAPTURED".equals(p.getStatus())) {
                  p.setStatus("FAILED");
                  p.setFailureReason(reason);
                  paymentRepository.save(p);
                }
              });
    }

    boolean released = Boolean.TRUE.equals(req.releaseSeats());
    if (released) {
      booking.setStatus(BookingStatus.FAILED);
      booking.setFailureReason(reason);
      bookingRepository.save(booking);
      seatReservationRepository.releaseHoldByDraftId(draftId);
      dynamoDbBookingStore.syncBookingDraft(booking);
    }

    monitoringService.incrementMetric("payment.failure");
    snsNotificationService.publish(
        "payment-status",
        "PAYMENT_FAILED",
        "Payment Failed: " + draftId,
        "Booking " + draftId + " payment failed: " + reason);

    Map<String, Object> body = new LinkedHashMap<>();
    body.put("bookingDraftId", draftId);
    body.put("bookingStatus", booking.getStatus().name());
    body.put("seatsReleased", released);
    body.put("message", reason);
    return body;
  }

  @Transactional
  public Map<String, Object> handleWebhook(String rawPayload, String signatureHeader) {
    String webhookSecret = razorpayClient.getWebhookSecret();
    if (webhookSecret == null || webhookSecret.isBlank() || webhookSecret.contains("replace_with")) {
      throw new ApiException(
          HttpStatus.SERVICE_UNAVAILABLE, "Razorpay webhook secret is not configured.");
    }
    if (signatureHeader == null || signatureHeader.isBlank()) {
      throw new ApiException(HttpStatus.UNAUTHORIZED, "Missing X-Razorpay-Signature header.");
    }

    String expected = hmacSha256Hex(rawPayload, webhookSecret);
    if (!constantTimeEquals(expected, signatureHeader.trim())) {
      monitoringService.incrementMetric("payment.webhook_invalid");
      log.warn("Rejected webhook with invalid X-Razorpay-Signature.");
      throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid webhook signature.");
    }

    JsonNode root;
    try {
      root = objectMapper.readTree(rawPayload);
    } catch (Exception ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Malformed webhook JSON payload.");
    }

    String event = root.path("event").asText("");
    JsonNode paymentEntityNode = root.path("payload").path("payment").path("entity");
    String orderId = paymentEntityNode.path("order_id").asText("");
    String paymentId = paymentEntityNode.path("id").asText("");

    if (orderId.isBlank()) {
      orderId = root.path("payload").path("order").path("entity").path("id").asText("");
    }
    final String resolvedOrderId = orderId;

    Map<String, Object> ack = new LinkedHashMap<>();
    ack.put("received", true);
    ack.put("event", event);

    if (resolvedOrderId.isBlank()) {
      ack.put("processed", false);
      return ack;
    }

    Optional<PaymentEntity> paymentOpt = paymentRepository.findByRazorpayOrderId(resolvedOrderId);
    if (paymentOpt.isEmpty()) {
      ack.put("processed", false);
      ack.put("reason", "Unknown orderId");
      return ack;
    }

    PaymentEntity payment = paymentOpt.get();
    BookingEntity booking =
        bookingRepository
            .findByBookingDraftId(payment.getBookingDraftId())
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.NOT_FOUND, "Booking not found for order " + resolvedOrderId));

    if ("payment.captured".equals(event) || "order.paid".equals(event)) {
      if (booking.getStatus() == BookingStatus.CONFIRMED) {
        ack.put("processed", true);
        ack.put("idempotent", true);
        ack.put("bookingStatus", booking.getStatus().name());
        return ack;
      }
      if (booking.getStatus() == BookingStatus.PENDING_PAYMENT) {
        VerifyPaymentResponse verified =
            confirmBookingAndSeats(payment, booking, paymentId, signatureHeader.trim(), "WEBHOOK");
        ack.put("processed", true);
        ack.put("bookingStatus", verified.bookingStatus());
        return ack;
      }
    } else if ("payment.failed".equals(event)) {
      if (booking.getStatus() == BookingStatus.PENDING_PAYMENT) {
        String errDesc =
            paymentEntityNode.path("error_description").asText("Payment failed via webhook.");
        payment.setStatus("FAILED");
        payment.setFailureReason(errDesc);
        paymentRepository.save(payment);

        booking.setStatus(BookingStatus.FAILED);
        booking.setFailureReason(errDesc);
        bookingRepository.save(booking);
        seatReservationRepository.releaseHoldByDraftId(booking.getBookingDraftId());
        dynamoDbBookingStore.syncBookingDraft(booking);
        monitoringService.incrementMetric("payment.failure");
      }
      ack.put("processed", true);
      ack.put("bookingStatus", booking.getStatus().name());
      return ack;
    }

    ack.put("processed", true);
    return ack;
  }

  private VerifyPaymentResponse confirmBookingAndSeats(
      PaymentEntity payment,
      BookingEntity booking,
      String paymentId,
      String signature,
      String source) {
    Instant now = Instant.now();

    payment.setRazorpayPaymentId(paymentId);
    payment.setRazorpaySignature(signature);
    payment.setStatus("CAPTURED");
    payment.setVerifiedVia(source);
    payment.setFailureReason(null);
    paymentRepository.save(payment);

    booking.setStatus(BookingStatus.CONFIRMED);
    booking.setRazorpayPaymentId(paymentId);
    booking.setConfirmedAt(now);
    booking.setFailureReason(null);
    bookingRepository.save(booking);

    seatReservationRepository.markSeatsBookedByDraftId(booking.getBookingDraftId());

    List<String> seats =
        booking.getSeatIdsCsv() == null || booking.getSeatIdsCsv().isBlank()
            ? List.of()
            : List.of(booking.getSeatIdsCsv().split(","));
    dynamoDbBookingStore.confirmBookingTransaction(booking, payment, seats);

    monitoringService.incrementMetric("payment.success");
    monitoringService.incrementMetric("booking.confirmed");
    snsNotificationService.publish(
        "booking-confirmations",
        "BOOKING_CONFIRMED",
        "MOVIE MAGIC Booking Confirmed: " + booking.getBookingDraftId(),
        "Confirmed booking " + booking.getBookingDraftId() + " seats=" + booking.getSeatIdsCsv() + " total=INR " + booking.getTotalAmount());

    log.info(
        "Confirmed booking draftId={} paymentId={} via {}",
        booking.getBookingDraftId(),
        paymentId,
        source);
    return toVerifyResponse(
        payment, booking, false, "Payment verified and booking confirmed.");
  }

  private PaymentOrderResponse toOrderResponse(PaymentEntity p, BookingEntity b) {
    String movieTitle =
        movieRepository.findById(b.getMovieId()).map(MovieEntity::getTitle).orElse(b.getMovieId());
    String theatreName =
        theatreRepository
            .findById(b.getTheatreId())
            .map(TheatreEntity::getName)
            .orElse(b.getTheatreId());
    List<String> seats =
        b.getSeatIdsCsv() == null || b.getSeatIdsCsv().isBlank()
            ? List.of()
            : List.of(b.getSeatIdsCsv().split(","));

    List<SnackOrderItemDto> snackItems = loadSnackItems(b.getBookingDraftId());
    int ticketAmount = b.getTicketAmount() > 0 ? b.getTicketAmount() : b.getTotalAmount();

    return new PaymentOrderResponse(
        p.getPaymentReference(),
        b.getBookingDraftId(),
        p.getRazorpayOrderId(),
        razorpayClient.getPublicKeyId(),
        p.getAmountPaise(),
        b.getTotalAmount(),
        ticketAmount,
        b.getSnacksAmount(),
        b.getConvenienceFee(),
        b.getTaxAmount(),
        p.getCurrency(),
        p.getStatus(),
        b.getHoldExpiresAt(),
        movieTitle,
        theatreName,
        b.getShowDate(),
        b.getShowTime(),
        seats,
        snackItems);
  }

  private VerifyPaymentResponse toVerifyResponse(
      PaymentEntity p, BookingEntity b, boolean idempotent, String message) {
    List<String> seats =
        b.getSeatIdsCsv() == null || b.getSeatIdsCsv().isBlank()
            ? List.of()
            : List.of(b.getSeatIdsCsv().split(","));
    List<SnackOrderItemDto> snackItems = loadSnackItems(b.getBookingDraftId());
    int ticketAmount = b.getTicketAmount() > 0 ? b.getTicketAmount() : b.getTotalAmount();
    return new VerifyPaymentResponse(
        p.getPaymentReference(),
        b.getBookingDraftId(),
        b.getStatus().name(),
        p.getStatus(),
        p.getRazorpayOrderId(),
        p.getRazorpayPaymentId(),
        idempotent,
        b.getConfirmedAt(),
        seats,
        snackItems,
        ticketAmount,
        b.getSnacksAmount(),
        b.getConvenienceFee(),
        b.getTaxAmount(),
        b.getTotalAmount(),
        message);
  }

  private List<SnackOrderItemDto> loadSnackItems(String bookingDraftId) {
    return snackOrderRepository
        .findByBookingDraftId(bookingDraftId)
        .map(SnackOrderEntity::getItems)
        .orElse(List.of())
        .stream()
        .map(
            item ->
                new SnackOrderItemDto(
                    item.getSnackId(),
                    item.getSnackName(),
                    item.getCategoryId(),
                    item.getUnitPrice(),
                    item.getQuantity(),
                    item.getLineTotal()))
        .toList();
  }

  public static String hmacSha256Hex(String payload, String secret) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (Exception ex) {
      throw new IllegalStateException("HMAC-SHA256 computation failed.", ex);
    }
  }

  private boolean constantTimeEquals(String a, String b) {
    if (a == null || b == null) return false;
    return MessageDigest.isEqual(
        a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
  }
}
