import { useEffect, useState } from 'react';
import { getOrderDetail } from '../../services/orderHistoryApi';
import { ERROR_MESSAGES } from '../../utils/constants';
import { formatOrderNo, formatYen, parseUtcOffsetMinutes } from '../../utils/format';
import StatusBadge from '../../components/common/StatusBadge';
import './OrderDetailModal.css';

const WEEKDAYS_JA = ['日', '月', '火', '水', '木', '金', '土'];

const STATUS_BADGE_CONFIG = {
  UNPAID: { label: '未会計', variant: 'warning' },
  PAID: { label: '会計済', variant: 'success' },
  CANCELLED: { label: '取消', variant: 'disabled' },
  REFUNDED: { label: '返金済', variant: 'danger' },
};

const CONFLICT_MESSAGES_BY_STATUS = {
  CANCELLED: 'この注文は他の端末で取消されています。',
  UNPAID: '前日の注文のため会計できません。取消してください。',
  PAID: 'この注文は他の端末で会計済みです。',
  REFUNDED:
    'この注文は他の端末で返金済みです。カード端末での取消が完了している場合は、返金レシートを表示してお客様にお渡しください。',
};

function resolveAlertMessage({ conflictMessage, conflictStatus, conflictErrorCode, order }) {
  if (conflictErrorCode === 'REFUND_NOT_ALLOWED') {
    return '当日の注文のみ返金できます。';
  }
  if (conflictStatus && CONFLICT_MESSAGES_BY_STATUS[conflictStatus]) {
    return CONFLICT_MESSAGES_BY_STATUS[conflictStatus];
  }
  if (conflictMessage) {
    return conflictMessage;
  }
  if (order && order.status === 'UNPAID' && !order.canPay) {
    return CONFLICT_MESSAGES_BY_STATUS.UNPAID;
  }
  return '';
}

const DINING_LABELS = {
  EAT_IN: 'イートイン',
  TAKE_OUT: 'テイクアウト',
};

const PAYMENT_LABELS = {
  CASH: '現金',
  CARD: 'カード',
};

const REFUND_REASON_LABELS = {
  WRONG_ORDER: '注文誤り',
  CUSTOMER: 'お客様都合',
  OTHER: 'その他',
};

function toShiftedDate(isoString, fallbackOffsetMinutes) {
  if (!isoString) return null;
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) return null;
  const offset = parseUtcOffsetMinutes(isoString) ?? fallbackOffsetMinutes;
  const shiftMinutes = offset == null ? 0 : offset + date.getTimezoneOffset();
  return new Date(date.getTime() + shiftMinutes * 60000);
}

function formatDateTimeFull(isoString, fallbackOffsetMinutes) {
  const d = toShiftedDate(isoString, fallbackOffsetMinutes);
  if (!d) return '—';
  const yyyy = d.getFullYear();
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  const weekday = WEEKDAYS_JA[d.getDay()];
  const hh = String(d.getHours()).padStart(2, '0');
  const mi = String(d.getMinutes()).padStart(2, '0');
  return `${yyyy}/${mm}/${dd} (${weekday}) ${hh}:${mi}`;
}

function formatTimeOnly(isoString, fallbackOffsetMinutes) {
  const d = toShiftedDate(isoString, fallbackOffsetMinutes);
  if (!d) return '—';
  const hh = String(d.getHours()).padStart(2, '0');
  const mi = String(d.getMinutes()).padStart(2, '0');
  return `${hh}:${mi}`;
}

/**
 * POP-05: 注文詳細モーダル (Modal L)
 */
export default function OrderDetailModal({
  orderId,
  utcOffsetMinutes,
  conflictMessage = '',
  conflictStatus = '',
  conflictErrorCode = '',
  onClose,
  onNotFound,
  onOpenPay,
  onOpenCancel,
  onOpenRefund,
  onOpenReceipt,
}) {
  const [order, setOrder] = useState(null);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState('');

  useEffect(() => {
    if (!orderId) return undefined;
    let cancelled = false;
    setLoading(true);
    setErrorMessage('');

    getOrderDetail(orderId)
      .then((data) => {
        if (!cancelled) {
          setOrder(data);
        }
      })
      .catch((err) => {
        if (cancelled) return;
        if (err?.errorCode === 'RESOURCE_NOT_FOUND' || err?.errorCode === 'ORDER_NOT_FOUND') {
          onNotFound?.();
          return;
        }
        setErrorMessage(ERROR_MESSAGES.NETWORK_ERROR);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [orderId, onNotFound]);

  useEffect(() => {
    if (!orderId) return undefined;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        onClose?.();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [orderId, onClose]);

  if (!orderId) return null;

  const isCash = order?.paymentMethod === 'CASH';
  const isPaidOrRefunded = order?.status === 'PAID' || order?.status === 'REFUNDED';
  const isCancelled = order?.status === 'CANCELLED';
  const isRefunded = order?.status === 'REFUNDED';
  const isPreviousDayUnpaid = Boolean(order && order.status === 'UNPAID' && !order.canPay);
  const statusBadge = order
    ? STATUS_BADGE_CONFIG[order.status] || { label: order.status, variant: 'disabled' }
    : null;
  const alertMessage = resolveAlertMessage({
    conflictMessage,
    conflictStatus,
    conflictErrorCode,
    order,
  });

  return (
    <div className="order-detail-overlay" role="dialog" aria-modal="true" aria-label="注文詳細">
      <div className="order-detail-box">
        {/* Header */}
        <div className="order-detail-header">
          <div className="order-detail-header-left">
            <h2 className="order-detail-title">注文詳細</h2>
            {order && (
              <>
                <span className="order-detail-no">{formatOrderNo(order.orderNo)}</span>
                {statusBadge && (
                  <StatusBadge label={statusBadge.label} variant={statusBadge.variant} />
                )}
              </>
            )}
          </div>
          <button
            type="button"
            className="order-detail-close"
            onClick={onClose}
            aria-label="閉じる"
            title="閉じる"
          >
            ×
          </button>
        </div>

        {/* Body */}
        <div className="order-detail-body">
          {alertMessage && (
            <div className="order-detail-alert order-detail-alert-warning" role="alert">
              <span aria-hidden="true">⚠</span>
              <span>{alertMessage}</span>
            </div>
          )}

          {errorMessage && (
            <div className="order-detail-alert order-detail-alert-error" role="alert">
              <span aria-hidden="true">!</span>
              <span>{errorMessage}</span>
            </div>
          )}

          {loading ? (
            <div className="order-detail-loading">読み込み中...</div>
          ) : order ? (
            <>
              {/* Metadata Box (2 columns) */}
              <div className="order-detail-meta">
                <div className="order-detail-meta-col">
                  <div className="order-detail-meta-row">
                    <span className="order-detail-meta-label">注文時刻</span>
                    <span className="order-detail-meta-value">
                      {formatDateTimeFull(order.orderedAt, utcOffsetMinutes)}
                    </span>
                  </div>
                  {isPaidOrRefunded && (
                    <div className="order-detail-meta-row">
                      <span className="order-detail-meta-label">会計時刻</span>
                      <span className="order-detail-meta-value">
                        {formatTimeOnly(order.paidAt, utcOffsetMinutes)}
                      </span>
                    </div>
                  )}
                  {isCancelled && (
                    <div className="order-detail-meta-row">
                      <span className="order-detail-meta-label">取消時刻</span>
                      <span className="order-detail-meta-value">
                        {formatTimeOnly(order.cancelledAt, utcOffsetMinutes)}
                      </span>
                    </div>
                  )}
                  {isPaidOrRefunded && isCash && order.receivedAmount != null && (
                    <div className="order-detail-meta-row">
                      <span className="order-detail-meta-label">お預り</span>
                      <span className="order-detail-meta-value">
                        {formatYen(order.receivedAmount)}
                      </span>
                    </div>
                  )}
                </div>

                <div className="order-detail-meta-col">
                  <div className="order-detail-meta-row">
                    <span className="order-detail-meta-label">ご利用区分</span>
                    <span className="order-detail-meta-value">
                      {DINING_LABELS[order.diningType] || order.diningType}
                    </span>
                  </div>
                  {isPaidOrRefunded && (
                    <div className="order-detail-meta-row">
                      <span className="order-detail-meta-label">お支払い方法</span>
                      <span className="order-detail-meta-value">
                        {PAYMENT_LABELS[order.paymentMethod] || order.paymentMethod || '—'}
                      </span>
                    </div>
                  )}
                  {isPaidOrRefunded && isCash && order.changeAmount != null && (
                    <div className="order-detail-meta-row">
                      <span className="order-detail-meta-label">お釣り</span>
                      <span className="order-detail-meta-value">
                        {formatYen(order.changeAmount)}
                      </span>
                    </div>
                  )}
                </div>
              </div>

              {/* Refund Info Box */}
              {isRefunded && order.refund && (
                <div className="order-detail-refund-box">
                  <div className="order-detail-refund-title">返金情報</div>
                  <div className="order-detail-refund-row">
                    <span className="order-detail-refund-label">返金日時</span>
                    <span className="order-detail-refund-value">
                      {formatDateTimeFull(order.refund.refundedAt, utcOffsetMinutes)}
                    </span>
                  </div>
                  <div className="order-detail-refund-row">
                    <span className="order-detail-refund-label">返金理由</span>
                    <span className="order-detail-refund-value">
                      {REFUND_REASON_LABELS[order.refund.reason] || order.refund.reason}
                    </span>
                  </div>
                  {order.refund.reasonNote && (
                    <div className="order-detail-refund-row">
                      <span className="order-detail-refund-label">備考</span>
                      <span className="order-detail-refund-value">{order.refund.reasonNote}</span>
                    </div>
                  )}
                </div>
              )}

              {/* Items Table (5 columns) */}
              <div className="order-detail-table-wrap">
                <table className="order-detail-table">
                  <thead>
                    <tr>
                      <th className="col-name">商品名</th>
                      <th className="col-price">単価</th>
                      <th className="col-qty">数量</th>
                      <th className="col-tax">税率</th>
                      <th className="col-amount">金額 (税込)</th>
                    </tr>
                  </thead>
                  <tbody>
                    {(order.items || []).map((item, idx) => (
                      <tr key={`${item.productName}-${idx}`}>
                        <td className="col-name">
                          <div className="order-detail-item-name">{item.productName}</div>
                          {item.note && (
                            <div className="order-detail-item-note">✎ {item.note}</div>
                          )}
                        </td>
                        <td className="col-price order-detail-unit-price">
                          {formatYen(item.unitPrice)}
                        </td>
                        <td className="col-qty">{item.quantity}</td>
                        <td className="col-tax">
                          <span className="order-detail-tax-pill">{item.taxRate}%</span>
                        </td>
                        <td className="col-amount order-detail-item-amount">
                          {formatYen(item.amount)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              {/* Tax & Total Summary */}
              <div className="order-detail-summary">
                {(order.taxes || []).map((tax) => (
                  <div key={tax.rate} className="order-detail-tax-line">
                    <span>
                      {tax.rate}%対象 {formatYen(tax.target)}
                    </span>
                    <span>うち消費税 {formatYen(tax.tax)}</span>
                  </div>
                ))}
                <hr className="order-detail-divider" />
                <div className="order-detail-total-row">
                  <span className="order-detail-total-label">合計 (税込)</span>
                  <span className="order-detail-total-value">{formatYen(order.totalAmount)}</span>
                </div>
              </div>
            </>
          ) : null}
        </div>

        {/* Footer */}
        <div className="order-detail-footer">
          <div className="order-detail-footer-left">
            {order?.canCancel && (
              <button
                type="button"
                className="order-detail-btn order-detail-btn-danger-outline"
                onClick={() => onOpenCancel?.(order, isPreviousDayUnpaid)}
              >
                注文取消
              </button>
            )}
            {order?.canRefund && (
              <button
                type="button"
                className="order-detail-btn order-detail-btn-danger-outline"
                onClick={() => onOpenRefund?.(order)}
              >
                ↩ 返金
              </button>
            )}
          </div>

          <div className="order-detail-footer-right">
            {isPaidOrRefunded && (
              <button
                type="button"
                className="order-detail-btn order-detail-btn-outline"
                onClick={() => onOpenReceipt?.(order.orderId, 'SALE')}
              >
                🧾 レシート表示
              </button>
            )}
            {isRefunded && (
              <button
                type="button"
                className="order-detail-btn order-detail-btn-outline"
                onClick={() => onOpenReceipt?.(order.orderId, 'REFUND')}
              >
                返金レシート表示
              </button>
            )}
            {order?.canPay ? (
              <button
                type="button"
                className="order-detail-btn order-detail-btn-primary"
                onClick={() => onOpenPay?.(order)}
              >
                会計へ →
              </button>
            ) : (
              <button
                type="button"
                className="order-detail-btn order-detail-btn-primary"
                onClick={onClose}
              >
                閉じる
              </button>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
