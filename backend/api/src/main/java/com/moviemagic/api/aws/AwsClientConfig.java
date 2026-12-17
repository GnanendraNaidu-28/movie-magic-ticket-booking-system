package com.moviemagic.api.aws;

import java.net.URI;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient;
import software.amazon.awssdk.services.cloudwatchlogs.CloudWatchLogsClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClientBuilder;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.sns.SnsClient;

@Configuration
public class AwsClientConfig {

  @Bean
  @ConditionalOnProperty(name = "app.aws.dynamodb.enabled", havingValue = "true")
  public DynamoDbClient dynamoDbClient(AwsProperties props) {
    DynamoDbClientBuilder builder =
        DynamoDbClient.builder()
            .region(Region.of(props.getRegion()))
            .credentialsProvider(DefaultCredentialsProvider.create());
    String endpoint = props.getDynamodb().getEndpoint();
    if (endpoint != null && !endpoint.isBlank()) {
      builder.endpointOverride(URI.create(endpoint.trim()));
    }
    return builder.build();
  }

  @Bean
  @ConditionalOnProperty(name = "app.aws.sns.enabled", havingValue = "true")
  public SnsClient snsClient(AwsProperties props) {
    return SnsClient.builder()
        .region(Region.of(props.getRegion()))
        .credentialsProvider(DefaultCredentialsProvider.create())
        .build();
  }

  @Bean
  @ConditionalOnProperty(name = "app.aws.s3.enabled", havingValue = "true")
  public S3Client s3Client(AwsProperties props) {
    return S3Client.builder()
        .region(Region.of(props.getRegion()))
        .credentialsProvider(DefaultCredentialsProvider.create())
        .build();
  }

  @Bean
  @ConditionalOnProperty(name = "app.aws.cloudwatch.enabled", havingValue = "true")
  public CloudWatchClient cloudWatchClient(AwsProperties props) {
    return CloudWatchClient.builder()
        .region(Region.of(props.getRegion()))
        .credentialsProvider(DefaultCredentialsProvider.create())
        .build();
  }

  @Bean
  @ConditionalOnProperty(name = "app.aws.cloudwatch.enabled", havingValue = "true")
  public CloudWatchLogsClient cloudWatchLogsClient(AwsProperties props) {
    return CloudWatchLogsClient.builder()
        .region(Region.of(props.getRegion()))
        .credentialsProvider(DefaultCredentialsProvider.create())
        .build();
  }

  @Bean
  @ConditionalOnProperty(name = "app.aws.secrets-manager.enabled", havingValue = "true")
  public SecretsManagerClient secretsManagerClient(AwsProperties props) {
    return SecretsManagerClient.builder()
        .region(Region.of(props.getRegion()))
        .credentialsProvider(DefaultCredentialsProvider.create())
        .build();
  }
}
