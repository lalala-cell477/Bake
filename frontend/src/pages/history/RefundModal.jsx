import { useEffect, useState } from 'react';
import { refundOrder } from '../../services/orderHistoryApi';
import { useOrderConflict } from '../../hooks/useOrderConflict';
import { ERROR_MESSAGES } from '../../utils/constants';
import { formatOrderNo, formatYen, parseUtcOffsetMinutes } from '../../utils/format';
import StatusBadge from '../../components/common/StatusBadge';
import './RefundModal.css';

const REASON_OPTIONS = [
  { value: 'WRONG_ORDER', label: '注文間違い' },
  { value: 'CUSTOMER', label: 'お客様都合' },
  { value: 'OTHER', label: 'その他' },
];

const DINING_LABELS = {
  EAT_IN: 'イートイン',
  TAKE_OUT: 'テイクアウト',
};

const PAYMENT_LABELS = {
  CASH: '現金',
  CARD: 'カード',
};

const MAX_NOTE_LENGTH = 100;

function formatTimeOnly(isoString, fallbackOffsetMinutes) {
  if (!isoString) return '—';
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) return '—';
  const offset = parseUtcOffsetMinutes(isoString) ?? fallbackOffsetMinutes;
  const shiftMinutes = offset == null ? 0 : offset + date.getTimezoneOffset();
  const shifted = new Date(date.getTime() + shiftMinutes * 60000);
  const hh = String(shifted.getHours()).padStart(2, '0');
  const mi = String(shifted.getMinutes()).padStart(2, '0');
  return `${hh}:${mi}`;
}

/**
 * POP-06: 返金モーダル (Modal M)
 */
export default function RefundModal({
  order,
  utcOffsetMinutes,
  onClose,
  onRefunded,
  onNotFound,
}) {
  const handleOrderConflict = useOrderConflict();

  const [reason, setReason] = useState('');
  const [reasonNote, setReasonNote] = useState('');
  const [confirmedAtCounter, setConfirmedAtCounter] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [serverError, setServerError] = useState('');

  useEffect(() => {
    if (!order) return undefined;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape' && !submitting) {
        e.preventDefault();
        onClose?.();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [order, submitting, onClose]);

  if (!order) return null;

  const isCard = order.paymentMethod === 'CARD';
  const isOther = reason === 'OTHER';
  const trimmedNote = reasonNote.trim();
  const isFormValid =
    Boolean(reason) && (!isOther || trimmedNote.length > 0) && confirmedAtCounter;

  const validateClient = () => {
    const errors = {};
    if (!reason) {
      errors.reason = '返金理由を選択してください';
    }
    if (isOther && trimmedNote.length === 0) {
      errors.reasonNote = '備考を入力してください';
    }
    if (!confirmedAtCounter) {
      errors.confirmedAtCounter = '商品がカウンターにあることを確認してチェックを入れてください';
    }
    return errors;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (submitting) return;

    const clientErrors = validateClient();
    if (Object.keys(clientErrors).length > 0) {
      setFieldErrors(clientErrors);
      return;
    }

    setSubmitting(true);
    setFieldErrors({});
    setServerError('');

    try {
      const data = await refundOrder(order.orderId, {
        reason,
        reasonNote: trimmedNote || null,
        confirmedAtCounter: true,
      });
      onRefunded?.(data);
    } catch (err) {
      const code = err?.errorCode;
      if (code === 'ORDER_STATUS_CONFLICT' || code === 'REFUND_NOT_ALLOWED') {
        const conflictStatus = err?.data?.currentStatus || '';
        const conflictMsg =
          code === 'REFUND_NOT_ALLOWED'
            ? '当日の注文のみ返金できます。'
            : err?.message || '';
        onClose?.();
        handleOrderConflict(order.orderId, conflictStatus, conflictMsg);
        return;
      }
      if (code === 'RESOURCE_NOT_FOUND') {
        onNotFound?.();
        return;
      }
      if (code === 'VALIDATION_ERROR' && Array.isArray(err?.data?.fieldErrors)) {
        const mapped = {};
        err.data.fieldErrors.forEach((fe) => {
          if (fe.field) mapped[fe.field] = fe.message;
        });
        setFieldErrors(mapped);
        return;
      }
      setServerError(ERROR_MESSAGES.NETWORK_ERROR);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="refund-overlay" role="dialog" aria-modal="true" aria-label="返金">
      <form className="refund-box" onSubmit={handleSubmit} noValidate>
        {/* Header */}
        <div className="refund-header">
          <div className="refund-header-left">
            <h2 className="refund-title">返金</h2>
            <span className="refund-order-no">{formatOrderNo(order.orderNo)}</span>
            <StatusBadge label="会計済" variant="success" />
          </div>
          <button
            type="button"
            className="refund-close-btn"
            onClick={onClose}
            disabled={submitting}
            aria-label="閉じる"
            title="閉じる"
          >
            ×
          </button>
        </div>

        {/* Body */}
        <div className="refund-body">
          {/* Top Message: chỉ hiển thị khi thanh toán bằng thẻ (CARD) */}
          {isCard && (
            <div className="refund-card-notice" role="note">
              <span className="refund-card-notice-icon" aria-hidden="true">
                💳
              </span>
              <span>カード端末で取消（返品）操作を行ってから「返金する」を押してください。</span>
            </div>
          )}

          {serverError && (
            <div className="refund-error-alert" role="alert">
              <span aria-hidden="true">!</span>
              <span>{serverError}</span>
            </div>
          )}

          {/* Metadata Box (2 columns) */}
          <div className="refund-meta">
            <div className="refund-meta-col">
              <div className="refund-meta-row">
                <span className="refund-meta-label">注文時刻</span>
                <span className="refund-meta-value">
                  {formatTimeOnly(order.orderedAt, utcOffsetMinutes)}
                </span>
              </div>
              <div className="refund-meta-row">
                <span className="refund-meta-label">ご利用区分</span>
                <span className="refund-meta-value">
                  {DINING_LABELS[order.diningType] || order.diningType}
                </span>
              </div>
            </div>
            <div className="refund-meta-col">
              <div className="refund-meta-row">
                <span className="refund-meta-label">会計時刻</span>
                <span className="refund-meta-value">
                  {formatTimeOnly(order.paidAt, utcOffsetMinutes)}
                </span>
              </div>
              <div className="refund-meta-row">
                <span className="refund-meta-label">お支払い方法</span>
                <span className="refund-meta-value">
                  {PAYMENT_LABELS[order.paymentMethod] || order.paymentMethod || '—'}
                </span>
              </div>
            </div>
          </div>

          {/* Items Table (3 columns, read-only) */}
          <div className="refund-table-wrap">
            <table className="refund-table">
              <thead>
                <tr>
                  <th className="col-name">商品名</th>
                  <th className="col-qty">数量</th>
                  <th className="col-amount">金額 (税込)</th>
                </tr>
              </thead>
              <tbody>
                {(order.items || []).map((item, idx) => (
                  <tr key={`${item.productName}-${idx}`}>
                    <td className="col-name">{item.productName}</td>
                    <td className="col-qty">{item.quantity}</td>
                    <td className="col-amount">{formatYen(item.amount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {/* Refund Amount & Taxes */}
          <div className="refund-amount-block">
            <div className="refund-amount-row">
              <span className="refund-amount-label">返金額</span>
              <span className="refund-amount-value">{formatYen(order.totalAmount)}</span>
            </div>
            {(order.taxes || []).length > 0 && (
              <div className="refund-tax-lines">
                {order.taxes.map((tax) => (
                  <div key={tax.rate} className="refund-tax-line">
                    ({tax.rate}%対象 {formatYen(tax.target)}　うち消費税 {formatYen(tax.tax)})
                  </div>
                ))}
              </div>
            )}
          </div>

          {/* Refund Method Bar */}
          <div className="refund-method-bar">
            <span aria-hidden="true">{isCard ? '💳' : '💴'}</span>
            <span>
              返金方法：{isCard ? 'カード' : '現金'}（お支払い方法と同じ）
            </span>
          </div>

          {/* Refund Reason (3 horizontal radio cards) */}
          <fieldset className="refund-field">
            <legend className="refund-label">
              返金理由
              <span className="required-mark" aria-hidden="true">
                *
              </span>
              <span className="sr-only">（必須）</span>
            </legend>
            <div className="refund-reason-grid">
              {REASON_OPTIONS.map((opt) => {
                const selected = reason === opt.value;
                return (
                  <label
                    key={opt.value}
                    className={`refund-reason-card ${selected ? 'is-selected' : ''}`}
                  >
                    <input
                      type="radio"
                      name="refundReason"
                      value={opt.value}
                      checked={selected}
                      disabled={submitting}
                      onChange={() => {
                        setReason(opt.value);
                        setFieldErrors((prev) => ({
                          ...prev,
                          reason: undefined,
                          reasonNote: opt.value === 'OTHER' ? prev.reasonNote : undefined,
                        }));
                      }}
                    />
                    <span>{opt.label}</span>
                  </label>
                );
              })}
            </div>
            {fieldErrors.reason && (
              <p className="refund-field-error" role="alert">
                {fieldErrors.reason}
              </p>
            )}
          </fieldset>

          {/* Reason Note */}
          <div className="refund-field">
            <div className="refund-note-header">
              <label htmlFor="refund-reason-note" className="refund-label">
                備考（その他の場合は必須）
                {isOther && (
                  <>
                    <span className="required-mark" aria-hidden="true">
                      *
                    </span>
                    <span className="sr-only">（必須）</span>
                  </>
                )}
              </label>
              <span className="refund-note-counter">
                {reasonNote.length}/{MAX_NOTE_LENGTH}
              </span>
            </div>
            <textarea
              id="refund-reason-note"
              className={`refund-textarea ${fieldErrors.reasonNote ? 'has-error' : ''}`}
              rows={2}
              maxLength={MAX_NOTE_LENGTH}
              placeholder="詳細があれば入力してください"
              value={reasonNote}
              disabled={submitting}
              aria-required={isOther}
              onChange={(e) => {
                setReasonNote(e.target.value);
                if (fieldErrors.reasonNote) {
                  setFieldErrors((prev) => ({ ...prev, reasonNote: undefined }));
                }
              }}
            />
            {fieldErrors.reasonNote && (
              <p className="refund-field-error" role="alert">
                {fieldErrors.reasonNote}
              </p>
            )}
          </div>

          {/* Counter Confirmation Checkbox */}
          <div className="refund-confirm-box">
            <label className="refund-checkbox-label">
              <input
                type="checkbox"
                checked={confirmedAtCounter}
                disabled={submitting}
                aria-required="true"
                onChange={(e) => {
                  setConfirmedAtCounter(e.target.checked);
                  if (fieldErrors.confirmedAtCounter) {
                    setFieldErrors((prev) => ({ ...prev, confirmedAtCounter: undefined }));
                  }
                }}
              />
              <span>
                商品はまだお客様にお渡ししていません（カウンターにあります）
                <span className="required-mark" aria-hidden="true">
                  *
                </span>
                <span className="sr-only">（必須）</span>
              </span>
            </label>
            <p className="refund-stock-hint">ⓘ 返金すると在庫が元に戻ります。</p>
            {fieldErrors.confirmedAtCounter && (
              <p className="refund-field-error" role="alert">
                {fieldErrors.confirmedAtCounter}
              </p>
            )}
          </div>
        </div>

        {/* Footer */}
        <div className="refund-footer">
          <button
            type="button"
            className="refund-btn refund-btn-cancel"
            onClick={onClose}
            disabled={submitting}
          >
            キャンセル
          </button>
          <button
            type="submit"
            className="refund-btn refund-btn-submit"
            disabled={!isFormValid || submitting}
          >
            {submitting ? '処理中...' : '返金する'}
          </button>
        </div>
      </form>
    </div>
  );
}
