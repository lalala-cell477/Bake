package com.project.app.service;

import com.project.app.dto.response.dashboard.HeaderBadgesResponse;
import com.project.app.dto.response.dashboard.ServerTimeResponse;

public interface DashboardService {

    /** API-14: Đếm đơn 未会計 và bánh 要発注 + 売切 của hôm nay, kèm giờ server. */
    HeaderBadgesResponse getHeaderBadges();

    /** API-15: Giờ server. */
    ServerTimeResponse getServerTime();
}
