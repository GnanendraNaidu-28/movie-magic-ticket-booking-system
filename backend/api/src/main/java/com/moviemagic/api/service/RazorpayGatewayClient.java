package com.moviemagic.api.service;

public interface RazorpayGatewayClient {

  record RazorpayOrderResult(String orderId, int amountPaise, String currency, String status) {}

  boolean isConfigured();

  String getPublicKeyId();

  String getKeySecret();

  String getWebhookSecret();

  RazorpayOrderResult createOrder(int amountPaise, String currency, String receiptId);
}
