package com.project.app.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "入力内容に誤りがあります。"),
    INSUFFICIENT_AMOUNT(HttpStatus.BAD_REQUEST, "お預かり金額が不足しています。"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "対象のデータが見つかりません。"),
    STOCK_SHORTAGE(HttpStatus.CONFLICT, "在庫が不足しています。"),
    ORDER_STATUS_CONFLICT(HttpStatus.CONFLICT, "注文ステータスが更新されています。"),
    EAT_IN_CLOSED(HttpStatus.UNPROCESSABLE_ENTITY, "20:30以降はイートインをご利用いただけません。"),
    ALCOHOL_NOT_AVAILABLE(HttpStatus.UNPROCESSABLE_ENTITY, "アルコールは17:00から販売できます。"),
    PRODUCT_SOLD_OUT(HttpStatus.UNPROCESSABLE_ENTITY, "売切の商品が含まれています。"),
    REFUND_NOT_ALLOWED(HttpStatus.UNPROCESSABLE_ENTITY, "当日の会計済み注文のみ返金できます。"),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "通信エラーが発生しました。もう一度お試しください。");

    private final HttpStatus httpStatus;
    private final String defaultMessage;
}
