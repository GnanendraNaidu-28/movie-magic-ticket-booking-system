package com.moviemagic.api;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class MovieMagicApiIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;

  @Value("${app.admin-bootstrap.username:admin}")
  private String adminUsername;

  @Value("${app.admin-bootstrap.password}")
  private String adminPassword;

  @Test
  void healthAndPreservedSeededCatalogLoadCleanly() throws Exception {
    mockMvc
        .perform(get("/api/v1/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status", is("UP")))
        .andExpect(jsonPath("$.service", is("movie-magic-api")))
        .andExpect(jsonPath("$.movieCount", greaterThanOrEqualTo(26)))
        .andExpect(jsonPath("$.theatreCount", greaterThanOrEqualTo(11)))
        .andExpect(jsonPath("$.showtimeCount", greaterThanOrEqualTo(176)))
        .andExpect(jsonPath("$.snackCount", greaterThanOrEqualTo(23)));

    mockMvc
        .perform(get("/api/v1/movies"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(26)));

    mockMvc
        .perform(get("/api/v1/theatres").param("city", "Hyderabad"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(3)));
  }

  @Test
  void adminFirstLoginEnforcesPasswordChangeThenUnlocksAllAdminModules() throws Exception {
    String userEmail = "qa.user." + UUID.randomUUID().toString().substring(0, 6) + "@test.local";

    // Register normal customer
    MvcResult regRes =
        mockMvc
            .perform(
                post("/api/v1/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "fullName", "QA Test User",
                                "email", userEmail,
                                "password", "StrongPass!2026"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.role", is("ROLE_USER")))
            .andReturn();

    String userToken =
        objectMapper.readTree(regRes.getResponse().getContentAsString()).get("token").asText();

    // Watchlist toggle + user bookings
    mockMvc
        .perform(
            post("/api/v1/users/me/watchlist/mov-101")
                .header("Authorization", "Bearer " + userToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.saved", is(true)));

    mockMvc
        .perform(get("/api/v1/users/me/watchlist").header("Authorization", "Bearer " + userToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasItem("mov-101")));

    // Unauthenticated & ROLE_USER attempting admin endpoints -> 401 / 403
    mockMvc.perform(get("/api/v1/admin/dashboard")).andExpect(status().isUnauthorized());
    mockMvc
        .perform(get("/api/v1/admin/dashboard").header("Authorization", "Bearer " + userToken))
        .andExpect(status().isForbidden());

    // Initial admin login with username "admin" & initial password -> mustChangePassword=true
    MvcResult adminLogin =
        mockMvc
            .perform(
                post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("username", adminUsername, "password", adminPassword))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.role", is("ROLE_ADMIN")))
            .andExpect(jsonPath("$.user.mustChangePassword", is(true)))
            .andReturn();

    String initialAdminToken =
        objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

    // Accessing /api/v1/admin/** before changing initial password -> 403 PASSWORD_CHANGE_REQUIRED
    mockMvc
        .perform(
            get("/api/v1/admin/dashboard")
                .header("Authorization", "Bearer " + initialAdminToken))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code", is("PASSWORD_CHANGE_REQUIRED")));

    // Change initial password -> unlocks admin modules
    String updatedAdminPwd = "MovieMagicStrongAdmin!2026";
    MvcResult changedRes =
        mockMvc
            .perform(
                post("/api/v1/auth/change-password")
                    .header("Authorization", "Bearer " + initialAdminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("currentPassword", adminPassword, "newPassword", updatedAdminPwd))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.mustChangePassword", is(false)))
            .andReturn();

    String adminToken =
        objectMapper.readTree(changedRes.getResponse().getContentAsString()).get("token").asText();

    // Admin Dashboard, Analytics, Customers, Bookings, Payments, Notifications, Audit Logs, Settings -> 200 OK
    mockMvc
        .perform(get("/api/v1/admin/dashboard").header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalMovies", greaterThanOrEqualTo(26)));

    mockMvc
        .perform(get("/api/v1/admin/analytics").header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isOk());

    mockMvc
        .perform(get("/api/v1/admin/customers").header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isOk());

    mockMvc
        .perform(get("/api/v1/admin/bookings").header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isOk());

    mockMvc
        .perform(get("/api/v1/admin/payments").header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            post("/api/v1/admin/notifications/test")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "topic", "admin-alerts",
                            "subject", "QA Alert",
                            "message", "Integration test notification"))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.deliveryStatus", is("LOCAL_LOGGED")));

    mockMvc
        .perform(get("/api/v1/admin/audit-logs").header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isOk());

    // Admin Movie CRUD + Media Upload
    MockMultipartFile posterFile =
        new MockMultipartFile(
            "file", "poster.svg", "image/svg+xml", "<svg></svg>".getBytes(StandardCharsets.UTF_8));
    mockMvc
        .perform(
            multipart("/api/v1/admin/media/upload")
                .file(posterFile)
                .param("folder", "posters")
                .header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.storage", is("LOCAL_MEDIA")));

    Map<String, Object> moviePayload =
        Map.ofEntries(
            Map.entry("title", "Backend Test Movie " + UUID.randomUUID().toString().substring(0, 5)),
            Map.entry("genres", List.of("Drama")),
            Map.entry("language", "English"),
            Map.entry("duration", "2h 05m"),
            Map.entry("releaseDate", "2026-12-12"),
            Map.entry("rating", "Not Rated"),
            Map.entry("format", "2D"),
            Map.entry("director", "Test Director"),
            Map.entry("poster", "images/posters/crimson-horizon.svg"),
            Map.entry("cast", List.of("Actor A", "Actor B")),
            Map.entry("description", "Integration test movie entry for MOVIE MAGIC CRUD verification."),
            Map.entry("status", "now_showing"));

    MvcResult createdRes =
        mockMvc
            .perform(
                post("/api/v1/admin/movies")
                    .header("Authorization", "Bearer " + adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(moviePayload)))
            .andExpect(status().isCreated())
            .andReturn();

    String createdId =
        objectMapper.readTree(createdRes.getResponse().getContentAsString()).get("id").asText();

    Map<String, Object> updatedPayload = new java.util.HashMap<>(moviePayload);
    updatedPayload.put("duration", "2h 15m");
    mockMvc
        .perform(
            put("/api/v1/admin/movies/" + createdId)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updatedPayload)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.duration", is("2h 15m")));

    mockMvc
        .perform(
            patch("/api/v1/admin/movies/" + createdId + "/status")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"upcoming\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status", is("upcoming")));

    mockMvc
        .perform(
            delete("/api/v1/admin/movies/" + createdId)
                .header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isOk());

    // Regression check: user booking with snacks attached must serialize cleanly in both /users/me/bookings and /admin/bookings
    String userShowtimeKey = "mov-101__tht-hyd-01__2026-12-15__05:15PM";
    MvcResult userHoldRes =
        mockMvc
            .perform(
                post("/api/v1/bookings/holds")
                    .header("Authorization", "Bearer " + userToken)
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "showtimeKey", userShowtimeKey,
                                "movieId", "mov-101",
                                "theatreId", "tht-hyd-01",
                                "date", "2026-12-15",
                                "showtime", "05:15 PM",
                                "seatIds", List.of("E1"),
                                "expectedTotalAmount", 260))))
            .andExpect(status().isCreated())
            .andReturn();

    String userDraftId =
        objectMapper.readTree(userHoldRes.getResponse().getContentAsString()).get("bookingDraftId").asText();

    mockMvc
        .perform(
            post("/api/v1/bookings/" + userDraftId + "/snacks")
                .header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("items", List.of(Map.of("snackId", "snk-pop-01", "quantity", 1))))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.snacksAmount", greaterThanOrEqualTo(1)));

    mockMvc
        .perform(get("/api/v1/users/me/bookings").header("Authorization", "Bearer " + userToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].bookingDraftId", is(userDraftId)))
        .andExpect(jsonPath("$[0].snackItems[0].snackId", is("snk-pop-01")));

    mockMvc
        .perform(get("/api/v1/admin/bookings").header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.bookingDraftId == '" + userDraftId + "')].snackItems[0].snackId", hasItem("snk-pop-01")));

    mockMvc
        .perform(
            post("/api/v1/bookings/" + userDraftId + "/cancel")
                .header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"QA cleanup\"}"))
        .andExpect(status().isOk());

    // Restore initial admin password so test order stays idempotent if rerun
    mockMvc
        .perform(
            post("/api/v1/auth/change-password")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("currentPassword", updatedAdminPwd, "newPassword", adminPassword))))
        .andExpect(status().isOk());
  }

  @Test
  void loginRateLimitingAndForgotPasswordFlow() throws Exception {
    String email = "ratelimit." + UUID.randomUUID().toString().substring(0, 6) + "@test.local";
    mockMvc
        .perform(
            post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "fullName", "Rate Limit User",
                            "email", email,
                            "password", "InitialPass!2026"))))
        .andExpect(status().isCreated());

    // Forgot + Reset password
    MvcResult forgotRes =
        mockMvc
            .perform(
                post("/api/v1/auth/forgot-password")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("email", email))))
            .andExpect(status().isOk())
            .andReturn();
    String resetCode =
        objectMapper.readTree(forgotRes.getResponse().getContentAsString()).get("resetTokenPreview").asText();

    mockMvc
        .perform(
            post("/api/v1/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "email", email,
                            "resetToken", resetCode,
                            "newPassword", "ResetPass!2026"))))
        .andExpect(status().isOk());

    // 5 failed attempts -> 6th blocked with 429 Too Many Requests
    for (int i = 0; i < 5; i++) {
      mockMvc
          .perform(
              post("/api/v1/auth/login")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      objectMapper.writeValueAsString(
                          Map.of("email", email, "password", "WrongPassword!"))))
          .andExpect(status().isUnauthorized());
    }
    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("email", email, "password", "WrongPassword!"))))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code", is("RATE_LIMITED")));
  }

  @Test
  void seatHoldPreventsDuplicateBookingsAndPaymentRemainsTestUnconfigured() throws Exception {
    String showtimeKey = "mov-102__tht-hyd-02__2026-12-15__09:30PM";
    Map<String, Object> holdReq =
        Map.of(
            "showtimeKey", showtimeKey,
            "movieId", "mov-102",
            "theatreId", "tht-hyd-02",
            "date", "2026-12-15",
            "showtime", "09:30 PM",
            "seatIds", List.of("E2", "I2"),
            "expectedTotalAmount", 680);

    MvcResult holdRes =
        mockMvc
            .perform(
                post("/api/v1/bookings/holds")
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(holdReq)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status", is("PENDING_PAYMENT")))
            .andExpect(jsonPath("$.totalAmount", is(680)))
            .andReturn();

    JsonNode holdJson = objectMapper.readTree(holdRes.getResponse().getContentAsString());
    String draftId = holdJson.get("bookingDraftId").asText();

    mockMvc
        .perform(get("/api/v1/shows/" + showtimeKey + "/seats"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lockedSeatIds", hasItem("E2")))
        .andExpect(jsonPath("$.lockedSeatIds", hasItem("I2")));

    mockMvc
        .perform(
            post("/api/v1/bookings/holds")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(holdReq)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.conflictedSeats", hasItem("E2")));

    mockMvc
        .perform(get("/api/v1/payments/config"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.livePaymentsEnabled", is(false)))
        .andExpect(jsonPath("$.razorpayConfigured", is(false)));

    mockMvc
        .perform(
            post("/api/v1/payments/create-order")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("bookingDraftId", draftId))))
        .andExpect(status().isServiceUnavailable());

    mockMvc
        .perform(delete("/api/v1/bookings/" + draftId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status", is("CANCELLED")));
  }
}
