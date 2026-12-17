package com.moviemagic.api;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moviemagic.api.repository.BookingRepository;
import com.moviemagic.api.repository.PaymentRepository;
import com.moviemagic.api.repository.SeatReservationRepository;
import com.moviemagic.api.repository.SnackOrderRepository;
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
class SnackIntegrationTest {

  private static final String TEST_KEY_ID = "rzp_test_snack_mock_key";
  private static final String TEST_KEY_SECRET = "snack_mock_secret_key_987654";

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private BookingRepository bookingRepository;
  @Autowired private SeatReservationRepository seatReservationRepository;
  @Autowired private SnackOrderRepository snackOrderRepository;
  @Autowired private PaymentRepository paymentRepository;

  @MockitoBean private RazorpayGatewayClient razorpayClient;

  @BeforeEach
  void setupMocks() {
    when(razorpayClient.isConfigured()).thenReturn(true);
    when(razorpayClient.getPublicKeyId()).thenReturn(TEST_KEY_ID);
    when(razorpayClient.getKeySecret()).thenReturn(TEST_KEY_SECRET);
  }

  @Test
  void snacksCatalogCategoriesSaveCartRecalculateTotalsAndPaymentFlow() throws Exception {
    // 1. Categories & Catalog
    mockMvc
        .perform(get("/api/v1/snacks/categories"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(5)))
        .andExpect(jsonPath("$[0].id", is("popcorn")))
        .andExpect(jsonPath("$[4].id", is("combos")));

    mockMvc
        .perform(get("/api/v1/snacks"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(23))));

    mockMvc
        .perform(get("/api/v1/snacks").param("categoryId", "pizza"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(3)));

    // 2. Create seat hold (Ticket = 260)
    String showtimeKey = "mov-101__tht-hyd-01__2026-12-15__05:15PM";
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
                                "showtime", "05:15 PM",
                                "seatIds", List.of("F9"),
                                "expectedTotalAmount", 260))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.ticketAmount", is(260)))
            .andExpect(jsonPath("$.snacksAmount", is(0)))
            .andExpect(jsonPath("$.totalAmount", is(260)))
            .andReturn();

    String draftId =
        objectMapper.readTree(holdRes.getResponse().getContentAsString()).get("bookingDraftId").asText();

    try {
      // 3. Reject negative quantity
      mockMvc
          .perform(
              post("/api/v1/bookings/" + draftId + "/snacks")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      objectMapper.writeValueAsString(
                          Map.of("items", List.of(Map.of("snackId", "snk-pop-01", "quantity", -1))))))
          .andExpect(status().isBadRequest());

      // 4. Add 2x Classic Salted Popcorn (180*2=360) + 2x Coca-Cola (100*2=200) + 1x Nachos (150) => Snacks=710, Total=970
      mockMvc
          .perform(
              post("/api/v1/bookings/" + draftId + "/snacks")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      objectMapper.writeValueAsString(
                          Map.of(
                              "items",
                              List.of(
                                  Map.of("snackId", "snk-pop-01", "quantity", 2),
                                  Map.of("snackId", "snk-bev-01", "quantity", 2),
                                  Map.of("snackId", "snk-snk-02", "quantity", 1))))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.totalSnackItems", is(5)))
          .andExpect(jsonPath("$.ticketAmount", is(260)))
          .andExpect(jsonPath("$.snacksAmount", is(710)))
          .andExpect(jsonPath("$.totalAmount", is(970)))
          .andExpect(jsonPath("$.items", hasSize(3)));

      // 5. Verify booking details retain both seats and snacks
      mockMvc
          .perform(get("/api/v1/bookings/" + draftId))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.ticketAmount", is(260)))
          .andExpect(jsonPath("$.snacksAmount", is(710)))
          .andExpect(jsonPath("$.totalAmount", is(970)))
          .andExpect(jsonPath("$.snackItems", hasSize(3)));

      // 6. Clear snacks (Skip Snacks) resets snacksAmount=0 and keeps seat total=260
      mockMvc
          .perform(delete("/api/v1/bookings/" + draftId + "/snacks"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.snacksAmount", is(0)))
          .andExpect(jsonPath("$.totalAmount", is(260)));

      // 7. Re-add Popcorn + Coca-Cola combo (250) => Total=510, then create Razorpay order and verify signature
      mockMvc
          .perform(
              post("/api/v1/bookings/" + draftId + "/snacks")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      objectMapper.writeValueAsString(
                          Map.of("items", List.of(Map.of("snackId", "snk-cmb-01", "quantity", 1))))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.snacksAmount", is(250)))
          .andExpect(jsonPath("$.totalAmount", is(510)));

      String orderId = "order_snk_" + UUID.randomUUID().toString().substring(0, 8);
      String paymentId = "pay_snk_" + UUID.randomUUID().toString().substring(0, 8);
      when(razorpayClient.createOrder(anyInt(), anyString(), anyString()))
          .thenReturn(new RazorpayOrderResult(orderId, 51000, "INR", "created"));

      mockMvc
          .perform(
              post("/api/v1/payments/orders")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(objectMapper.writeValueAsString(Map.of("bookingDraftId", draftId))))
          .andExpect(status().isCreated())
          .andExpect(jsonPath("$.amountPaise", is(51000)))
          .andExpect(jsonPath("$.ticketAmount", is(260)))
          .andExpect(jsonPath("$.snacksAmount", is(250)))
          .andExpect(jsonPath("$.snackItems", hasSize(1)));

      String sig = PaymentService.hmacSha256Hex(orderId + "|" + paymentId, TEST_KEY_SECRET);
      mockMvc
          .perform(
              post("/api/v1/payments/verify")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      objectMapper.writeValueAsString(
                          Map.of(
                              "bookingDraftId", draftId,
                              "razorpayOrderId", orderId,
                              "razorpayPaymentId", paymentId,
                              "razorpaySignature", sig))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.bookingStatus", is("CONFIRMED")))
          .andExpect(jsonPath("$.totalAmount", is(510)))
          .andExpect(jsonPath("$.snacksAmount", is(250)));
    } finally {
      seatReservationRepository
          .findByBookingDraftId(draftId)
          .forEach(seatReservationRepository::delete);
      snackOrderRepository.findByBookingDraftId(draftId).ifPresent(snackOrderRepository::delete);
      paymentRepository.findByBookingDraftIdOrderByCreatedAtDesc(draftId).forEach(paymentRepository::delete);
      bookingRepository.findByBookingDraftId(draftId).ifPresent(bookingRepository::delete);
    }
  }
}
