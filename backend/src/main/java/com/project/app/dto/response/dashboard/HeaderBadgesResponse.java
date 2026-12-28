package com.project.app.dto.response.dashboard;

import lombok.Builder;
import lombok.Getter;

import java.time.OffsetDateTime;

/** API-14: Số đếm badge trên Header và giờ server. */
@Getter
@Builder
public class HeaderBadgesResponse {

    private final long unpaidOrderCount;
    private final long lowStockCount;
    private final OffsetDateTime serverTime;
}
