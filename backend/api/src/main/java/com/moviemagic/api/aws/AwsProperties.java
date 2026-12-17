package com.moviemagic.api.aws;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.aws")
public class AwsProperties {

  private String region = "ap-south-1";
  private DynamoDb dynamodb = new DynamoDb();
  private Sns sns = new Sns();
  private CloudWatch cloudwatch = new CloudWatch();
  private S3 s3 = new S3();
  private SecretsManager secretsManager = new SecretsManager();

  public String getRegion() { return region; }
  public void setRegion(String region) { this.region = region; }
  public DynamoDb getDynamodb() { return dynamodb; }
  public void setDynamodb(DynamoDb dynamodb) { this.dynamodb = dynamodb; }
  public Sns getSns() { return sns; }
  public void setSns(Sns sns) { this.sns = sns; }
  public CloudWatch getCloudwatch() { return cloudwatch; }
  public void setCloudwatch(CloudWatch cloudwatch) { this.cloudwatch = cloudwatch; }
  public S3 getS3() { return s3; }
  public void setS3(S3 s3) { this.s3 = s3; }
  public SecretsManager getSecretsManager() { return secretsManager; }
  public void setSecretsManager(SecretsManager secretsManager) { this.secretsManager = secretsManager; }

  public static class DynamoDb {
    private boolean enabled = false;
    private String endpoint = "";
    private String tablePrefix = "MovieMagic_";
    private boolean autoCreateTables = false;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getEndpoint() { return endpoint; }
    public void setEndpoint(String endpoint) { this.endpoint = endpoint; }
    public String getTablePrefix() { return tablePrefix; }
    public void setTablePrefix(String tablePrefix) { this.tablePrefix = tablePrefix; }
    public boolean isAutoCreateTables() { return autoCreateTables; }
    public void setAutoCreateTables(boolean autoCreateTables) { this.autoCreateTables = autoCreateTables; }
  }

  public static class Sns {
    private boolean enabled = false;
    private String bookingConfirmationsTopicArn = "";
    private String paymentStatusTopicArn = "";
    private String bookingCancellationsTopicArn = "";
    private String adminAlertsTopicArn = "";
    private String systemEventsTopicArn = "";

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getBookingConfirmationsTopicArn() { return bookingConfirmationsTopicArn; }
    public void setBookingConfirmationsTopicArn(String v) { this.bookingConfirmationsTopicArn = v; }
    public String getPaymentStatusTopicArn() { return paymentStatusTopicArn; }
    public void setPaymentStatusTopicArn(String v) { this.paymentStatusTopicArn = v; }
    public String getBookingCancellationsTopicArn() { return bookingCancellationsTopicArn; }
    public void setBookingCancellationsTopicArn(String v) { this.bookingCancellationsTopicArn = v; }
    public String getAdminAlertsTopicArn() { return adminAlertsTopicArn; }
    public void setAdminAlertsTopicArn(String v) { this.adminAlertsTopicArn = v; }
    public String getSystemEventsTopicArn() { return systemEventsTopicArn; }
    public void setSystemEventsTopicArn(String v) { this.systemEventsTopicArn = v; }
  }

  public static class CloudWatch {
    private boolean enabled = false;
    private String namespace = "MovieMagic/Backend";
    private String logGroupName = "/moviemagic/backend";
    private String logStreamName = "api-server";

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getNamespace() { return namespace; }
    public void setNamespace(String namespace) { this.namespace = namespace; }
    public String getLogGroupName() { return logGroupName; }
    public void setLogGroupName(String logGroupName) { this.logGroupName = logGroupName; }
    public String getLogStreamName() { return logStreamName; }
    public void setLogStreamName(String logStreamName) { this.logStreamName = logStreamName; }
  }

  public static class S3 {
    private boolean enabled = false;
    private String bucketName = "";
    private String publicBaseUrl = "";

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getBucketName() { return bucketName; }
    public void setBucketName(String bucketName) { this.bucketName = bucketName; }
    public String getPublicBaseUrl() { return publicBaseUrl; }
    public void setPublicBaseUrl(String publicBaseUrl) { this.publicBaseUrl = publicBaseUrl; }
  }

  public static class SecretsManager {
    private boolean enabled = false;
    private String secretName = "moviemagic/prod/secrets";

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getSecretName() { return secretName; }
    public void setSecretName(String secretName) { this.secretName = secretName; }
  }
}
