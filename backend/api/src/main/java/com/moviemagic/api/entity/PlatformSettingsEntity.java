package com.moviemagic.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "platform_settings")
public class PlatformSettingsEntity {

  @Id
  private Long id = 1L;

  @Column(name = "convenience_fee_per_ticket", nullable = false)
  private int convenienceFeePerTicket = 0;

  @Column(name = "tax_percent", nullable = false)
  private int taxPercent = 0;

  @Column(name = "hold_ttl_seconds", nullable = false)
  private int holdTtlSeconds = 300;

  @Column(name = "cancellation_cutoff_hours", nullable = false)
  private int cancellationCutoffHours = 2;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public int getConvenienceFeePerTicket() { return convenienceFeePerTicket; }
  public void setConvenienceFeePerTicket(int convenienceFeePerTicket) { this.convenienceFeePerTicket = convenienceFeePerTicket; }
  public int getTaxPercent() { return taxPercent; }
  public void setTaxPercent(int taxPercent) { this.taxPercent = taxPercent; }
  public int getHoldTtlSeconds() { return holdTtlSeconds; }
  public void setHoldTtlSeconds(int holdTtlSeconds) { this.holdTtlSeconds = holdTtlSeconds; }
  public int getCancellationCutoffHours() { return cancellationCutoffHours; }
  public void setCancellationCutoffHours(int cancellationCutoffHours) { this.cancellationCutoffHours = cancellationCutoffHours; }
}
