package com.efss.campaign.internal.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "flash_sale_campaigns")
public class FlashSaleCampaignEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_name", nullable = false)
    private String campaignName;

    @Column(name = "slug", nullable = false, unique = true, length = 160)
    private String slug;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(name = "status", nullable = false, length = 32)
    private String status = "UPCOMING";

    @Column(name = "is_combinable", nullable = false)
    private boolean isCombinable = false;

    @Column(name = "banner_desktop_url", length = 512)
    private String bannerDesktopUrl;

    @Column(name = "banner_mobile_url", length = 512)
    private String bannerMobileUrl;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public String getCampaignName() { return campaignName; }
    public void setCampaignName(String campaignName) { this.campaignName = campaignName; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public Instant getStartAt() { return startAt; }
    public void setStartAt(Instant startAt) { this.startAt = startAt; }
    public Instant getEndAt() { return endAt; }
    public void setEndAt(Instant endAt) { this.endAt = endAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isCombinable() { return isCombinable; }
    public void setCombinable(boolean combinable) { isCombinable = combinable; }
    public String getBannerDesktopUrl() { return bannerDesktopUrl; }
    public void setBannerDesktopUrl(String bannerDesktopUrl) { this.bannerDesktopUrl = bannerDesktopUrl; }
    public String getBannerMobileUrl() { return bannerMobileUrl; }
    public void setBannerMobileUrl(String bannerMobileUrl) { this.bannerMobileUrl = bannerMobileUrl; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
