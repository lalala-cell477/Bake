package com.project.app.dto.response.history;

import lombok.Builder;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.List;

/** API-08: Dữ liệu in 領収書 / 返金レシート. Số tiền luôn dương, FE tự thêm dấu trừ cho REFUND. */
@Getter
@Builder
public class ReceiptResponse {

    private final Type type;
    private final Long orderId;
    private final String orderNo;
    /** SALE: paid_at. REFUND: refunded_at. */
    private final OffsetDateTime issuedAt;
    private final String diningType;
    private final List<Item> items;
    private final Integer totalAmount;
    /** Chỉ gồm mức thuế có trong đơn. */
    private final List<TaxItem> taxes;
    private final String paymentMethod;
    private final Integer receivedAmount;
    private final Integer changeAmount;
    /** null khi SALE. */
    private final RefundInfo refund;
    private final Store store;

    public enum Type {
        SALE, REFUND
    }

    public record Item(String productName, int unitPrice, int quantity, int amount, int taxRate) {
    }

    public record TaxItem(int rate, int target, int tax) {
    }

    public record RefundInfo(String refundMethod, String reason, String reasonNote, OffsetDateTime originalPaidAt) {
    }

    public record Store(String name, String address, String tel, String registrationNo) {
    }
}
