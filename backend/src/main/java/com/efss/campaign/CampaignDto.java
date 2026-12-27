package com.efss.campaign;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record CampaignDto(
        Long id,
        String campaignName,
        String slug,
        Instant startAt,
        Instant endAt,
        String status,
        boolean isCombinable,
        String bannerDesktopUrl,
        String bannerMobileUrl,
        Long createdBy,
        Instant createdAt,
        int itemCount
) {}
