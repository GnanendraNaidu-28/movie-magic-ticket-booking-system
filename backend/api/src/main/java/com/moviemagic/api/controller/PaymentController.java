package com.moviemagic.api.controller;

import com.moviemagic.api.dto.PaymentDtos.CreatePaymentOrderRequest;
import com.moviemagic.api.dto.PaymentDtos.FailPaymentRequest;
import com.moviemagic.api.dto.PaymentDtos.PaymentConfigResponse;
import com.moviemagic.api.dto.PaymentDtos.PaymentOrderResponse;
import com.moviemagic.api.dto.PaymentDtos.VerifyPaymentRequest;
import com.moviemagic.api.dto.PaymentDtos.VerifyPaymentResponse;
import com.moviemagic.api.service.PaymentService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

  private final PaymentService paymentService;

  public PaymentController(PaymentService paymentService) {
    this.paymentService = paymentService;
  }

  @GetMapping("/config")
  public ResponseEntity<PaymentConfigResponse> config() {
    return ResponseEntity.ok(paymentService.getConfig());
  }

  @PostMapping({"/create-order", "/orders"})
  public ResponseEntity<PaymentOrderResponse> createOrder(
      @Valid @RequestBody CreatePaymentOrderRequest request,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(paymentService.createOrder(request, idempotencyKey));
  }

  @PostMapping("/verify")
  public ResponseEntity<VerifyPaymentResponse> verifyPayment(
      @Valid @RequestBody VerifyPaymentRequest request) {
    return ResponseEntity.ok(paymentService.verifyCheckoutPayment(request));
  }

  @PostMapping("/fail")
  public ResponseEntity<Map<String, Object>> failPayment(
      @Valid @RequestBody FailPaymentRequest request) {
    return ResponseEntity.ok(paymentService.recordPaymentFailure(request));
  }

  @PostMapping("/webhook")
  public ResponseEntity<Map<String, Object>> webhook(
      @RequestBody String rawPayload,
      @RequestHeader(value = "X-Razorpay-Signature", required = false) String signatureHeader) {
    return ResponseEntity.ok(paymentService.handleWebhook(rawPayload, signatureHeader));
  }
}
