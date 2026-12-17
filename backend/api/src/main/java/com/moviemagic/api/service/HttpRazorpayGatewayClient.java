package com.moviemagic.api.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.moviemagic.api.exception.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class HttpRazorpayGatewayClient implements RazorpayGatewayClient {

  private static final Logger log = LoggerFactory.getLogger(HttpRazorpayGatewayClient.class);

  private final String keyId;
  private final String keySecret;
  private final String webhookSecret;
  private final RestClient restClient;

  public HttpRazorpayGatewayClient(
      @Value("${app.payment.razorpay.key-id:}") String keyId,
      @Value("${app.payment.razorpay.key-secret:}") String keySecret,
      @Value("${app.payment.razorpay.webhook-secret:}") String webhookSecret,
      @Value("${app.payment.razorpay.api-base-url:https://api.razorpay.com/v1}") String apiBaseUrl) {
    this.keyId = keyId == null ? "" : keyId.trim();
    this.keySecret = keySecret == null ? "" : keySecret.trim();
    this.webhookSecret = webhookSecret == null ? "" : webhookSecret.trim();

    if (this.keyId.startsWith("rzp_live_")) {
      throw new IllegalStateException(
          "Live Razorpay keys (rzp_live_*) are strictly blocked. Use rzp_test_* credentials only.");
    }

    this.restClient = RestClient.builder().baseUrl(apiBaseUrl).build();
  }

  @Override
  public boolean isConfigured() {
    return keyId.startsWith("rzp_test_")
        && !keyId.contains("replace_with")
        && !keySecret.isBlank()
        && !keySecret.contains("replace_with");
  }

  @Override
  public String getPublicKeyId() {
    return isConfigured() ? keyId : null;
  }

  @Override
  public String getKeySecret() {
    return keySecret;
  }

  @Override
  public String getWebhookSecret() {
    return webhookSecret;
  }

  @Override
  public RazorpayOrderResult createOrder(int amountPaise, String currency, String receiptId) {
    if (!isConfigured()) {
      throw new ApiException(
          HttpStatus.SERVICE_UNAVAILABLE,
          "Razorpay Test Mode credentials are not configured in .env. Set RAZORPAY_KEY_ID (rzp_test_...) and RAZORPAY_KEY_SECRET.");
    }

    String basicToken =
        Base64.getEncoder()
            .encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));

    try {
      JsonNode response =
          restClient
              .post()
              .uri("/orders")
              .header(HttpHeaders.AUTHORIZATION, "Basic " + basicToken)
              .contentType(MediaType.APPLICATION_JSON)
              .body(
                  Map.of(
                      "amount", amountPaise,
                      "currency", currency,
                      "receipt", receiptId,
                      "payment_capture", 1))
              .retrieve()
              .body(JsonNode.class);

      if (response == null || !response.hasNonNull("id")) {
        throw new ApiException(
            HttpStatus.BAD_GATEWAY, "Invalid response received from Razorpay Orders API.");
      }

      return new RazorpayOrderResult(
          response.get("id").asText(),
          response.path("amount").asInt(amountPaise),
          response.path("currency").asText(currency),
          response.path("status").asText("created"));
    } catch (RestClientResponseException ex) {
      log.error(
          "Razorpay order creation failed status={} body={}",
          ex.getStatusCode(),
          ex.getResponseBodyAsString());
      throw new ApiException(
          HttpStatus.BAD_GATEWAY,
          "Razorpay Test Order creation failed (HTTP " + ex.getStatusCode().value() + ").");
    } catch (ApiException ex) {
      throw ex;
    } catch (Exception ex) {
      log.error("Failed to reach Razorpay API: {}", ex.getMessage());
      throw new ApiException(
          HttpStatus.BAD_GATEWAY, "Unable to reach Razorpay Test API. Check network or test keys.");
    }
  }
}
