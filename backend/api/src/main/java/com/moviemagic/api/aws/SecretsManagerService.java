package com.moviemagic.api.aws;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.secretsmanager.model.GetSecretValueRequest;

/**
 * Fetches runtime application secrets (JWT signing key, Razorpay test keys) from
 * AWS Secrets Manager when enabled in AWS environments. Never logs secret values.
 */
@Service
public class SecretsManagerService {

  private static final Logger log = LoggerFactory.getLogger(SecretsManagerService.class);

  private final Optional<SecretsManagerClient> client;
  private final AwsProperties props;
  private final ObjectMapper objectMapper;

  public SecretsManagerService(
      Optional<SecretsManagerClient> client, AwsProperties props, ObjectMapper objectMapper) {
    this.client = client;
    this.props = props;
    this.objectMapper = objectMapper;
  }

  public Map<String, String> loadSecretMapIfEnabled() {
    if (!props.getSecretsManager().isEnabled() || client.isEmpty()) {
      return Collections.emptyMap();
    }
    try {
      String secretStr =
          client
              .get()
              .getSecretValue(
                  GetSecretValueRequest.builder()
                      .secretId(props.getSecretsManager().getSecretName())
                      .build())
              .secretString();
      if (secretStr == null || secretStr.isBlank()) {
        return Collections.emptyMap();
      }
      log.info("Loaded application secret bundle from AWS Secrets Manager (values redacted).");
      return objectMapper.readValue(secretStr, new TypeReference<>() {});
    } catch (Exception ex) {
      log.warn("Could not read AWS Secrets Manager secret: {}", ex.getMessage());
      return Collections.emptyMap();
    }
  }
}
