package com.moviemagic.api;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moviemagic.api.repository.BookingRepository;
import com.moviemagic.api.repository.PaymentRepository;
import com.moviemagic.api.repository.SeatReservationRepository;
import com.moviemagic.api.service.PaymentService;
import com.moviemagic.api.service.RazorpayGatewayClient;
import com.moviemagic.api.service.RazorpayGatewayClient.RazorpayOrderResult;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentIntegrationTest {

  private static final String TEST_KEY_ID = "rzp_test_unit_mock_key";
  private static final String TEST_KEY_SECRET = "unit_test_razorpay_secret_key_123456";
  private static final String TEST_WEBHOOK_SECRET = "unit_test_razorpay_webhook_secret_123";

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private BookingRepository bookingRepository;
  @Autowired private PaymentRepository paymentRepository;
  @Autowired private SeatReservationRepository seatReservationRepository;

  @MockitoBean private RazorpayGatewayClient razorpayClient;

  @BeforeEach
  void setupRazorpayTestMocks() {
    when(razorpayClient.isConfigured()).thenReturn(true);
    when(razorpayClient.getPublicKeyId()).thenReturn(TEST_KEY_ID);
    when(razorpayClient.getKeySecret()).thenReturn(TEST_KEY_SECRET);
    when(razorpayClient.getWebhookSecret()).thenReturn(TEST_WEBHOOK_SECRET);
  }

  @Test
  void razorpayOrderSignatureVerifyIdempotencyAndDuplicatePrevention() throws Exception {
    String showtimeKey = "mov-101__tht-hyd-01__2026-12-15__10:30AM";
    String seatId = "G7";
    String testOrderId = "order_test_" + UUID.randomUUID().toString().substring(0, 8);
    String testPaymentId = "pay_test_" + UUID.randomUUID().toString().substring(0, 8);

    when(razorpayClient.createOrder(anyInt(), anyString(), anyString()))
        .thenReturn(new RazorpayOrderResult(testOrderId, 26000, "INR", "created"));

    // 1. Create temporary hold (PENDING_PAYMENT)
    MvcResult holdRes =
        mockMvc
            .perform(
                post("/api/v1/bookings/holds")
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "showtimeKey", showtimeKey,
                                "movieId", "mov-101",
                                "theatreId", "tht-hyd-01",
                                "date", "2026-12-15",
                                "showtime", "10:30 AM",
                                "seatIds", List.of(seatId),
                                "expectedTotalAmount", 260))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status", is("PENDING_PAYMENT")))
            .andReturn();

    String draftId =
        objectMapper.readTree(holdRes.getResponse().getContentAsString()).get("bookingDraftId").asText();

    try {
      // 2. Config exposes public key ONLY and livePaymentsEnabled=false
      mockMvc
          .perform(get("/api/v1/payments/config"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.razorpayConfigured", is(true)))
          .andExpect(jsonPath("$.razorpayKeyId", is(TEST_KEY_ID)))
          .andExpect(jsonPath("$.livePaymentsEnabled", is(false)));

      // 3. Create payment order on backend -> 201 CREATED
      mockMvc
          .perform(
              post("/api/v1/payments/orders")
                  .header("Idempotency-Key", "ORD-" + draftId)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(objectMapper.writeValueAsString(Map.of("bookingDraftId", draftId))))
          .andExpect(status().isCreated())
          .andExpect(jsonPath("$.razorpayOrderId", is(testOrderId)))
          .andExpect(jsonPath("$.amountPaise", is(26000)))
          .andExpect(jsonPath("$.razorpayKeyId", is(TEST_KEY_ID)));

      // 4. Reject forged signature -> 400 Bad Request, booking stays unconfirmed
      mockMvc
          .perform(
              post("/api/v1/payments/verify")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      objectMapper.writeValueAsString(
                          Map.of(
                              "bookingDraftId", draftId,
                              "razorpayOrderId", testOrderId,
                              "razorpayPaymentId", testPaymentId,
                              "razorpaySignature", "tampered_invalid_signature"))))
          .andExpect(status().isBadRequest());

      mockMvc
          .perform(get("/api/v1/bookings/" + draftId))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.status", is("PENDING_PAYMENT")));

      // 5. Valid HMAC-SHA256 signature confirms booking and marks seat BOOKED
      String validSignature =
          PaymentService.hmacSha256Hex(testOrderId + "|" + testPaymentId, TEST_KEY_SECRET);

      mockMvc
          .perform(
              post("/api/v1/payments/verify")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      objectMapper.writeValueAsString(
                          Map.of(
                              "bookingDraftId", draftId,
                              "razorpayOrderId", testOrderId,
                              "razorpayPaymentId", testPaymentId,
                              "razorpaySignature", validSignature))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.bookingStatus", is("CONFIRMED")))
          .andExpect(jsonPath("$.paymentStatus", is("CAPTURED")))
          .andExpect(jsonPath("$.idempotent", is(false)));

      // 6. Idempotent retry with same paymentId returns 200 idempotent=true
      mockMvc
          .perform(
              post("/api/v1/payments/verify")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      objectMapper.writeValueAsString(
                          Map.of(
                              "bookingDraftId", draftId,
                              "razorpayOrderId", testOrderId,
                              "razorpayPaymentId", testPaymentId,
                              "razorpaySignature", validSignature))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.bookingStatus", is("CONFIRMED")))
          .andExpect(jsonPath("$.idempotent", is(true)));

      // 7. Duplicate payment order on already-CONFIRMED booking -> 409 Conflict
      mockMvc
          .perform(
              post("/api/v1/payments/orders")
                  .header("Idempotency-Key", "ORD-DUP-" + draftId)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(objectMapper.writeValueAsString(Map.of("bookingDraftId", draftId))))
          .andExpect(status().isConflict());

      // 8. Seat availability shows G7 permanently in bookedSeatIds
      mockMvc
          .perform(get("/api/v1/shows/" + showtimeKey + "/seats"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.bookedSeatIds", hasItem(seatId)));
    } finally {
      // Clean up test booking/payment rows from MySQL
      seatReservationRepository
          .findByBookingDraftId(draftId)
          .forEach(seatReservationRepository::delete);
      paymentRepository.findByBookingDraftIdOrderByCreatedAtDesc(draftId).forEach(paymentRepository::delete);
      bookingRepository.findByBookingDraftId(draftId).ifPresent(bookingRepository::delete);
    }
  }

  @Test
  void webhookVerificationAndFailedPaymentSeatRelease() throws Exception {
    String showtimeKey = "mov-101__tht-hyd-01__2026-12-15__01:45PM";
    String seatId = "H8";
    String testOrderId = "order_wh_" + UUID.randomUUID().toString().substring(0, 8);
    String testPaymentId = "pay_wh_" + UUID.randomUUID().toString().substring(0, 8);

    when(razorpayClient.createOrder(anyInt(), anyString(), anyString()))
        .thenReturn(new RazorpayOrderResult(testOrderId, 26000, "INR", "created"));

    MvcResult holdRes =
        mockMvc
            .perform(
                post("/api/v1/bookings/holds")
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "showtimeKey", showtimeKey,
                                "movieId", "mov-101",
                                "theatreId", "tht-hyd-01",
                                "date", "2026-12-15",
                                "showtime", "01:45 PM",
                                "seatIds", List.of(seatId),
                                "expectedTotalAmount", 260))))
            .andExpect(status().isCreated())
            .andReturn();

    String draftId =
        objectMapper.readTree(holdRes.getResponse().getContentAsString()).get("bookingDraftId").asText();

    try {
      mockMvc
          .perform(
              post("/api/v1/payments/orders")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(objectMapper.writeValueAsString(Map.of("bookingDraftId", draftId))))
          .andExpect(status().isCreated());

      String webhookBody =
          objectMapper.writeValueAsString(
              Map.of(
                  "event",
                  "payment.captured",
                  "payload",
                  Map.of(
                      "payment",
                      Map.of(
                          "entity",
                          Map.of("id", testPaymentId, "order_id", testOrderId)))));

      // Invalid webhook signature -> 401 Unauthorized
      mockMvc
          .perform(
              post("/api/v1/payments/webhook")
                  .header("X-Razorpay-Signature", "bad_webhook_sig")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(webhookBody))
          .andExpect(status().isUnauthorized());

      // Valid webhook signature -> 200 OK & booking CONFIRMED
      String validWebhookSig = PaymentService.hmacSha256Hex(webhookBody, TEST_WEBHOOK_SECRET);
      mockMvc
          .perform(
              post("/api/v1/payments/webhook")
                  .header("X-Razorpay-Signature", validWebhookSig)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(webhookBody))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.bookingStatus", is("CONFIRMED")));

      // Replayed valid webhook -> idempotent 200 OK without duplicate confirmation
      mockMvc
          .perform(
              post("/api/v1/payments/webhook")
                  .header("X-Razorpay-Signature", validWebhookSig)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(webhookBody))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.processed", is(true)))
          .andExpect(jsonPath("$.idempotent", is(true)))
          .andExpect(jsonPath("$.bookingStatus", is("CONFIRMED")));

      // Separate hold testing failed payment -> releases seat H9 cleanly
      MvcResult failHoldRes =
          mockMvc
              .perform(
                  post("/api/v1/bookings/holds")
                      .header("Idempotency-Key", UUID.randomUUID().toString())
                      .contentType(MediaType.APPLICATION_JSON)
                      .content(
                          objectMapper.writeValueAsString(
                              Map.of(
                                  "showtimeKey", showtimeKey,
                                  "movieId", "mov-101",
                                  "theatreId", "tht-hyd-01",
                                  "date", "2026-12-15",
                                  "showtime", "01:45 PM",
                                  "seatIds", List.of("H9"),
                                  "expectedTotalAmount", 260))))
              .andExpect(status().isCreated())
              .andReturn();

      JsonNode failJson = objectMapper.readTree(failHoldRes.getResponse().getContentAsString());
      String failDraftId = failJson.get("bookingDraftId").asText();

      try {
        mockMvc
            .perform(
                post("/api/v1/payments/fail")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "bookingDraftId", failDraftId,
                                "reason", "User aborted test checkout",
                                "releaseSeats", true))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.bookingStatus", is("FAILED")))
            .andExpect(jsonPath("$.seatsReleased", is(true)));

        mockMvc
            .perform(get("/api/v1/shows/" + showtimeKey + "/seats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lockedSeatIds", not(hasItem("H9"))))
            .andExpect(jsonPath("$.bookedSeatIds", not(hasItem("H9"))));

        // Released FAILED draft cannot initiate a new order
        mockMvc
            .perform(
                post("/api/v1/payments/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("bookingDraftId", failDraftId))))
            .andExpect(status().isConflict());
      } finally {
        seatReservationRepository
            .findByBookingDraftId(failDraftId)
            .forEach(seatReservationRepository::delete);
        bookingRepository.findByBookingDraftId(failDraftId).ifPresent(bookingRepository::delete);
      }
    } finally {
      seatReservationRepository
          .findByBookingDraftId(draftId)
          .forEach(seatReservationRepository::delete);
      paymentRepository.findByBookingDraftIdOrderByCreatedAtDesc(draftId).forEach(paymentRepository::delete);
      bookingRepository.findByBookingDraftId(draftId).ifPresent(bookingRepository::delete);
    }
  }
}
