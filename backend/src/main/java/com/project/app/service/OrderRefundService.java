package com.project.app.service;

import com.project.app.dto.request.history.RefundRequest;
import com.project.app.dto.response.history.RefundResponse;

public interface OrderRefundService {

    /** API-07: 全額返金 & パン在庫復元 (R-10) */
    RefundResponse refund(Long orderId, RefundRequest request);
}
