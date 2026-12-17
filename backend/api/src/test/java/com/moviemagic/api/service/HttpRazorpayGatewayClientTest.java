package com.moviemagic.api.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.moviemagic.api.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class HttpRazorpayGatewayClientTest {

  @Test
  void rejectsLiveKeysStrictlyAtStartup() {
    IllegalStateException ex =
        assertThrows(
            IllegalStateException.class,
            () ->
                new HttpRazorpayGatewayClient(
                    "rzp_live_blocked_example_key",
                    "some_secret",
                    "some_webhook_secret",
                    "https://api.razorpay.com/v1"));
    assertTrue(ex.getMessage().contains("rzp_live_*"));
  }

  @Test
  void treatsMissingPlaceholderAndNonTestKeysAsUnconfiguredAndRejectsOrderCreation() {
    HttpRazorpayGatewayClient blankClient =
        new HttpRazorpayGatewayClient("", "", "", "https://api.razorpay.com/v1");
    assertFalse(blankClient.isConfigured());
    assertNull(blankClient.getPublicKeyId());

    ApiException unconfiguredEx =
        assertThrows(ApiException.class, () -> blankClient.createOrder(26000, "INR", "DRAFT-1"));
    assertEquals(HttpStatus.SERVICE_UNAVAILABLE, unconfiguredEx.getStatus());

    HttpRazorpayGatewayClient placeholderClient =
        new HttpRazorpayGatewayClient(
            "rzp_test_replace_with_your_test_key_id",
            "replace_with_your_test_key_secret",
            "replace_with_your_test_webhook_secret",
            "https://api.razorpay.com/v1");
    assertFalse(placeholderClient.isConfigured());
    assertNull(placeholderClient.getPublicKeyId());

    HttpRazorpayGatewayClient nonTestPrefixClient =
        new HttpRazorpayGatewayClient(
            "invalid_prefix_12345",
            "some_test_secret_value",
            "some_webhook_secret",
            "https://api.razorpay.com/v1");
    assertFalse(nonTestPrefixClient.isConfigured());
    assertNull(nonTestPrefixClient.getPublicKeyId());
  }

  @Test
  void acceptsValidTestKeyPrefixAndNeverExposesSecretsFromPublicKeyAccessor() {
    HttpRazorpayGatewayClient testClient =
        new HttpRazorpayGatewayClient(
            "rzp_test_local_verify_only",
            "local_verify_secret_only",
            "local_verify_webhook_only",
            "https://api.razorpay.com/v1");
    assertTrue(testClient.isConfigured());
    assertEquals("rzp_test_local_verify_only", testClient.getPublicKeyId());
  }
}
