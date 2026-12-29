package com.project.app.dto.response;

import com.project.app.common.response.PageMeta;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderHistoryListResponse {

    private List<OrderHistoryItemResponse> items;
    private long unpaidCount;
    private PageMeta page;
}
