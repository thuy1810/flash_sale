package com.efss.inventory.internal.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "campaign_inventories")
public class CampaignInventoryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_item_id", nullable = false, unique = true)
    private Long campaignItemId;

    @Column(name = "allocated_qty", nullable = false)
    private int allocatedQty;

    @Column(name = "remaining_qty", nullable = false)
    private int remainingQty;

    @Column(name = "held_qty", nullable = false)
    private int heldQty = 0;

    @Column(name = "sold_qty", nullable = false)
    private int soldQty = 0;

    @Version
    @Column(name = "version", nullable = false)
    private long version = 0L;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public Long getCampaignItemId() { return campaignItemId; }
    public void setCampaignItemId(Long campaignItemId) { this.campaignItemId = campaignItemId; }
    public int getAllocatedQty() { return allocatedQty; }
    public void setAllocatedQty(int allocatedQty) { this.allocatedQty = allocatedQty; }
    public int getRemainingQty() { return remainingQty; }
    public void setRemainingQty(int remainingQty) { this.remainingQty = remainingQty; }
    public int getHeldQty() { return heldQty; }
    public void setHeldQty(int heldQty) { this.heldQty = heldQty; }
    public int getSoldQty() { return soldQty; }
    public void setSoldQty(int soldQty) { this.soldQty = soldQty; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
