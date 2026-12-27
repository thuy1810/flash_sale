package com.efss.purchase.internal.model;

import jakarta.persistence.*;

@Entity
@Table(name = "purchase_request_items")
public class PurchaseRequestItemEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "purchase_request_id", nullable = false)
    private Long purchaseRequestId;

    @Column(name = "campaign_item_id", nullable = false)
    private Long campaignItemId;

    @Column(name = "requested_qty", nullable = false)
    private int requestedQty;

    public Long getId() { return id; }
    public Long getPurchaseRequestId() { return purchaseRequestId; }
    public void setPurchaseRequestId(Long purchaseRequestId) { this.purchaseRequestId = purchaseRequestId; }
    public Long getCampaignItemId() { return campaignItemId; }
    public void setCampaignItemId(Long campaignItemId) { this.campaignItemId = campaignItemId; }
    public int getRequestedQty() { return requestedQty; }
    public void setRequestedQty(int requestedQty) { this.requestedQty = requestedQty; }
}
