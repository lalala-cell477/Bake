package com.project.app.dto.response.dashboard;

import lombok.Builder;
import lombok.Getter;

import java.time.OffsetDateTime;

/** API-15: Giờ server. */
@Getter
@Builder
public class ServerTimeResponse {

    private final OffsetDateTime serverTime;
}
