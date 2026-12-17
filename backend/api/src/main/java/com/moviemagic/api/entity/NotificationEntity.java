package com.moviemagic.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "notifications")
public class NotificationEntity {

  @Id
  @Column(length = 60)
  private String id;

  @Column(nullable = false, length = 80)
  private String topic;

  @Column(name = "event_type", nullable = false, length = 80)
  private String eventType;

  @Column(nullable = false, length = 200)
  private String subject;

  @Column(nullable = false, length = 1500)
  private String message;

  @Column(name = "delivery_status", nullable = false, length = 40)
  private String deliveryStatus;

  @Column(name = "external_message_id", length = 160)
  private String externalMessageId;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @PrePersist
  void onCreate() {
    if (createdAt == null) createdAt = Instant.now();
  }

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getTopic() { return topic; }
  public void setTopic(String topic) { this.topic = topic; }
  public String getEventType() { return eventType; }
  public void setEventType(String eventType) { this.eventType = eventType; }
  public String getSubject() { return subject; }
  public void setSubject(String subject) { this.subject = subject; }
  public String getMessage() { return message; }
  public void setMessage(String message) { this.message = message; }
  public String getDeliveryStatus() { return deliveryStatus; }
  public void setDeliveryStatus(String deliveryStatus) { this.deliveryStatus = deliveryStatus; }
  public String getExternalMessageId() { return externalMessageId; }
  public void setExternalMessageId(String externalMessageId) { this.externalMessageId = externalMessageId; }
  public Instant getCreatedAt() { return createdAt; }
  public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
