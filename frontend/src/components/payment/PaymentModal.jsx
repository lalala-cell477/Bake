import { useCallback, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useServerTime } from '../../context/ServerTimeContext';
import { useOrderConflict } from '../../hooks/useOrderConflict';
import { payOrder } from '../../services/historyApi';
import { ERROR_MESSAGES } from '../../utils/constants';
import { formatOrderNo, formatYen } from '../../utils/format';
import Modal from '../common/Modal';
import OrderCancelDialog from './OrderCancelDialog';
import PaymentIcon from './PaymentIcon';
import './PaymentModal.css';

const RECEIVED_MAX_DIGITS = 7;
const DINING_TYPE_LABELS = { EAT_IN: 'イートイン', TAKE_OUT: 'テイクアウト' };
const PAYMENT_METHODS = [
  { value: 'CASH', label: '現金', icon: 'cash' },
  { value: 'CARD', label: 'カード', icon: 'card' },
];

/**
 * POP-03 会計, dùng chung cho SCR-01 và SCR-02. Chỉ mở cho đơn 未会計 của hôm nay.
 * order: { orderId, orderNo, diningType, totalAmount, taxes[], items[] } cùng dạng với API-06.
 * onPaid(result): đã thanh toán. onClose(): popup đóng vì đơn bị hủy hoặc không xử lý tiếp được.
 */
export default function PaymentModal({ order, onPaid, onClose }) {
  const navigate = useNavigate();
  const { refreshBadges } = useServerTime();
  const goToConflict = useOrderConflict();
  const submittingRef = useRef(false);
  const [paymentMethod, setPaymentMethod] = useState('CASH');
  const [receivedText, setReceivedText] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');
  const [cancelOpen, setCancelOpen] = useState(false);

  const isCash = paymentMethod === 'CASH';
  const hasReceived = receivedText !== '';
  const change = Number(receivedText) - order.totalAmount;
  const isInsufficient = hasReceived && change < 0;
  const canPay = !isCash || (hasReceived && !isInsufficient);
  const totalTax = order.taxes.reduce((sum, { tax }) => sum + tax, 0);

  // Giữ nguyên tham chiếu: màn cha render lại mỗi giây theo đồng hồ, đổi hàm sẽ làm DLG-02 giật focus
  const openCancelDialog = useCallback(() => {
    if (!submittingRef.current) setCancelOpen(true);
  }, []);
  const closeCancelDialog = useCallback(() => setCancelOpen(false), []);

  const goToHistory = (toastMessage, toastType) => {
    onClose();
    refreshBadges();
    navigate('/history', { state: { toastMessage, toastType } });
  };

  const handleRejected = ({ errorCode, message, data }) => {
    if (errorCode === 'ORDER_STATUS_CONFLICT') {
      onClose();
      goToConflict(order.orderId, data?.currentStatus, message);
    } else {
      goToHistory('注文が見つかりません。', 'error');
    }
  };

  const handleReceivedChange = (e) => {
    const digits = e.target.value.normalize('NFKC').replace(/\D/g, '').replace(/^0+(?=\d)/, '');
    setReceivedText(digits.slice(0, RECEIVED_MAX_DIGITS));
  };

  const handlePay = async () => {
    // Dùng ref vì 2 lần bấm liền nhau có thể xảy ra trước khi nút kịp chuyển sang disabled
    if (submittingRef.current) return;
    submittingRef.current = true;
    setSubmitting(true);
    setErrorMessage('');
    let result;
    try {
      result = await payOrder(order.orderId, {
        paymentMethod,
        receivedAmount: isCash ? Number(receivedText) : undefined,
      });
    } catch (error) {
      if (['ORDER_STATUS_CONFLICT', 'RESOURCE_NOT_FOUND'].includes(error.errorCode)) {
        handleRejected(error);
        return;
      }
      setErrorMessage(
        error.errorCode === 'INSUFFICIENT_AMOUNT' ? error.message : ERROR_MESSAGES.NETWORK_ERROR
      );
      submittingRef.current = false;
      setSubmitting(false);
      return;
    }
    onPaid(result);
  };

  return (
    <>
      <Modal
        open
        size="l"
        className={`payment ${submitting ? 'submitting' : ''}`}
        title={`会計 ${formatOrderNo(order.orderNo)}`}
        onClose={openCancelDialog}
        footer={
          <>
            <button
              type="button"
              className="btn btn-danger-outline payment-cancel"
              disabled={submitting}
              onClick={openCancelDialog}
            >
              注文取消
            </button>
            <button
              type="button"
              className="btn btn-primary"
              disabled={submitting || !canPay}
              aria-busy={submitting}
              onClick={handlePay}
            >
              <PaymentIcon name="check" size={18} />
              {submitting ? '処理中...' : '会計完了'}
            </button>
          </>
        }
      >
        {errorMessage && (
          <p className="payment-alert" role="alert">
            {errorMessage}
          </p>
        )}

        <div className="payment-columns">
          <section className="payment-order" aria-label="ご注文内容">
            <div className="payment-order-head">
              <span>ご注文内容</span>
              <strong>{DINING_TYPE_LABELS[order.diningType]}</strong>
            </div>
            <ul className="payment-items tabular-nums">
              {order.items.map((item, index) => (
                <li key={index}>
                  <span className="payment-item-name">{item.productName}</span>
                  <span className="payment-item-quantity">×{item.quantity}</span>
                  <span className="payment-item-rate">{item.taxRate}%</span>
                  <span className="payment-item-subtotal">{formatYen(item.subtotal)}</span>
                </li>
              ))}
            </ul>
            <div className="payment-total tabular-nums">
              <span>合計</span>
              <div>
                <strong>{formatYen(order.totalAmount)}</strong> <small>(税込)</small>
                <p>（うち消費税 {formatYen(totalTax)}）</p>
              </div>
            </div>
          </section>

          <section className="payment-input" aria-label="お支払い">
            <p id="payment-method-label" className="payment-label">
              お支払い方法
            </p>
            <div className="payment-methods" role="group" aria-labelledby="payment-method-label">
              {PAYMENT_METHODS.map(({ value, label, icon }) => (
                <button
                  key={value}
                  type="button"
                  className={paymentMethod === value ? 'active' : ''}
                  aria-pressed={paymentMethod === value}
                  disabled={submitting}
                  onClick={() => setPaymentMethod(value)}
                >
                  <PaymentIcon name={icon} />
                  {label}
                </button>
              ))}
            </div>

            {isCash ? (
              <>
                <label className="payment-label" htmlFor="payment-received">
                  お預かり金額<span className="sr-only">（必須）</span>
                </label>
                <input
                  id="payment-received"
                  className={`payment-received tabular-nums ${isInsufficient ? 'error' : ''}`}
                  type="text"
                  inputMode="numeric"
                  autoComplete="off"
                  autoFocus
                  placeholder="¥0"
                  disabled={submitting}
                  value={hasReceived ? formatYen(receivedText) : ''}
                  onChange={handleReceivedChange}
                  aria-required="true"
                  aria-invalid={isInsufficient}
                  aria-describedby="payment-change"
                />
                <div
                  id="payment-change"
                  className={`payment-change tabular-nums ${isInsufficient ? 'error' : ''}`}
                  role="status"
                >
                  {isInsufficient ? (
                    `お預かり金額が不足しています（あと ${formatYen(-change)}）`
                  ) : (
                    <>
                      <span>お釣り</span>
                      <strong>{hasReceived ? formatYen(change) : '—'}</strong>
                    </>
                  )}
                </div>
              </>
            ) : (
              <div className="payment-card-guide tabular-nums" role="status">
                <PaymentIcon name="card" />
                <div>
                  <strong>カード端末で {formatYen(order.totalAmount)} を決済してください</strong>
                  <p>決済完了後、「会計完了」を押してください</p>
                </div>
              </div>
            )}
          </section>
        </div>
      </Modal>

      {cancelOpen && (
        <OrderCancelDialog
          orderId={order.orderId}
          onBack={closeCancelDialog}
          onCancelled={() => goToHistory('注文を取消しました', 'success')}
          onRejected={handleRejected}
        />
      )}
    </>
  );
}
