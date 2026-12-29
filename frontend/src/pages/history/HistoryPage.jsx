import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useServerTime } from '../../context/ServerTimeContext';
import { usePolling } from '../../hooks/usePolling';
import { getOrderHistory } from '../../services/orderHistoryApi';
import { ERROR_MESSAGES } from '../../utils/constants';
import { formatYen, parseUtcOffsetMinutes } from '../../utils/format';
import Toast from '../../components/common/Toast';
import PaymentModal from '../../components/payment/PaymentModal';
import OrderCancelDialog from '../../components/payment/OrderCancelDialog';
import ReceiptModal from '../../components/payment/ReceiptModal';
import OrderDetailModal from './OrderDetailModal';
import RefundModal from './RefundModal';
import './HistoryPage.css';

const PAGE_SIZE = 10;
const POLLING_MS = 15000;
const WEEKDAYS_JA = ['日', '月', '火', '水', '木', '金', '土'];

const STATUS_OPTIONS = [
  { value: '', label: 'すべて' },
  { value: 'UNPAID', label: '未会計' },
  { value: 'PAID', label: '会計済' },
  { value: 'CANCELLED', label: '取消' },
  { value: 'REFUNDED', label: '返金済' },
];

const DINING_OPTIONS = [
  { value: '', label: 'すべて' },
  { value: 'EAT_IN', label: 'イートイン' },
  { value: 'TAKE_OUT', label: 'テイクアウト' },
];

const PAYMENT_OPTIONS = [
  { value: '', label: 'すべて' },
  { value: 'CASH', label: '現金' },
  { value: 'CARD', label: 'カード' },
];

const STATUS_BADGE_MAP = {
  UNPAID: { label: '未会計', className: 'history-status-unpaid' },
  PAID: { label: '会計済', className: 'history-status-paid' },
  CANCELLED: { label: '取消', className: 'history-status-cancelled' },
  REFUNDED: { label: '返金済', className: 'history-status-refunded' },
};

const DINING_LABEL_MAP = {
  EAT_IN: 'イートイン',
  TAKE_OUT: 'テイクアウト',
};

const PAYMENT_LABEL_MAP = {
  CASH: '現金',
  CARD: 'カード',
};

function toServerDateString(date, utcOffsetMinutes) {
  if (!(date instanceof Date) || Number.isNaN(date.getTime())) return '';
  const shiftMinutes = utcOffsetMinutes == null ? 0 : utcOffsetMinutes + date.getTimezoneOffset();
  const shifted = new Date(date.getTime() + shiftMinutes * 60000);
  const yyyy = shifted.getFullYear();
  const mm = String(shifted.getMonth() + 1).padStart(2, '0');
  const dd = String(shifted.getDate()).padStart(2, '0');
  return `${yyyy}-${mm}-${dd}`;
}

function formatDateWithWeekday(dateStr) {
  if (!dateStr) return '';
  const parts = dateStr.split('-').map(Number);
  if (parts.length !== 3 || parts.some(Number.isNaN)) return dateStr;
  const [yyyy, mm, dd] = parts;
  const d = new Date(yyyy, mm - 1, dd);
  const weekday = WEEKDAYS_JA[d.getDay()];
  return `${yyyy}/${String(mm).padStart(2, '0')}/${String(dd).padStart(2, '0')} (${weekday})`;
}

function formatOrderedTime(isoString, fallbackOffsetMinutes) {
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

function buildPageNumbers(currentPage, totalPages) {
  if (totalPages <= 1) return [1];
  const pages = [];
  const start = Math.max(1, currentPage - 2);
  const end = Math.min(totalPages, currentPage + 2);
  for (let i = start; i <= end; i += 1) {
    pages.push(i);
  }
  return pages;
}

export default function HistoryPage() {
  const { serverNow, utcOffsetMinutes, refreshBadges } = useServerTime();
  const location = useLocation();
  const navigate = useNavigate();

  const todayStr = useMemo(
    () => toServerDateString(serverNow, utcOffsetMinutes),
    [serverNow, utcOffsetMinutes]
  );

  const [selectedDate, setSelectedDate] = useState(() => todayStr);
  const [statusFilter, setStatusFilter] = useState('');
  const [diningFilter, setDiningFilter] = useState('');
  const [paymentFilter, setPaymentFilter] = useState('');
  const [orderNoInput, setOrderNoInput] = useState('');
  const [debouncedOrderNo, setDebouncedOrderNo] = useState('');
  const [page, setPage] = useState(1);

  const [items, setItems] = useState([]);
  const [pageMeta, setPageMeta] = useState({
    page: 1,
    size: PAGE_SIZE,
    totalItems: 0,
    totalPages: 1,
  });
  const [initialLoading, setInitialLoading] = useState(true);
  const [toast, setToast] = useState({ message: '', type: 'error' });
  // Giữ nguyên tham chiếu: màn render lại mỗi giây theo đồng hồ, đổi hàm sẽ làm toast không tự ẩn
  const closeToast = useCallback(() => setToast({ message: '', type: 'error' }), []);
  const [conflictBanner, setConflictBanner] = useState('');
  const [selectedOrderId, setSelectedOrderId] = useState(null);
  const [detailConflictMessage, setDetailConflictMessage] = useState('');
  const [detailConflictStatus, setDetailConflictStatus] = useState('');
  const [paymentOrder, setPaymentOrder] = useState(null);
  const [cancelTarget, setCancelTarget] = useState(null);
  const [refundOrderTarget, setRefundOrderTarget] = useState(null);
  const [receiptTarget, setReceiptTarget] = useState(null);

  const latestRequestId = useRef(0);
  const dateInputRef = useRef(null);

  // Sync default date once server time offset is known if user hasn't picked another date
  const hasUserChangedDate = useRef(false);
  useEffect(() => {
    if (!hasUserChangedDate.current && todayStr) {
      setSelectedDate(todayStr);
    }
  }, [todayStr]);

  // Debounce orderNo search input
  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedOrderNo(orderNoInput.trim());
    }, 300);
    return () => clearTimeout(timer);
  }, [orderNoInput]);

  // R-17: Handle conflict state passed from useOrderConflict
  useEffect(() => {
    const state = location.state;
    if (state?.conflictOrderId) {
      const msg =
        state.conflictMessage || 'この注文は他の端末で更新されました。最新状態をご確認ください。';
      setConflictBanner(msg);
      setDetailConflictMessage(msg);
      setDetailConflictStatus(state.conflictStatus || '');
      setSelectedOrderId(state.conflictOrderId);
      setPaymentOrder(null);
      setCancelTarget(null);
      setRefundOrderTarget(null);
      setReceiptTarget(null);
      navigate(location.pathname, { replace: true, state: null });
    } else if (state?.toastMessage) {
      // DLG-02: kết quả hủy đơn mở từ POP-03
      setToast({ message: state.toastMessage, type: state.toastType });
      navigate(location.pathname, { replace: true, state: null });
    }
  }, [location.state, location.pathname, navigate]);

  const fetchOrders = useCallback(
    async ({ silent = false } = {}) => {
      latestRequestId.current += 1;
      const reqId = latestRequestId.current;
      try {
        const data = await getOrderHistory({
          date: selectedDate || todayStr,
          status: statusFilter || undefined,
          diningType: diningFilter || undefined,
          paymentMethod: paymentFilter || undefined,
          orderNo: debouncedOrderNo || undefined,
          page,
          size: PAGE_SIZE,
        });
        if (reqId !== latestRequestId.current) return;
        setItems(data?.items ?? []);
        setPageMeta(
          data?.page ?? {
            page,
            size: PAGE_SIZE,
            totalItems: 0,
            totalPages: 1,
          }
        );
      } catch (err) {
        if (reqId !== latestRequestId.current) return;
        if (!silent) {
          setToast({
            message: err?.message || ERROR_MESSAGES.NETWORK_ERROR,
            type: 'error',
          });
        }
      } finally {
        if (reqId === latestRequestId.current) {
          setInitialLoading(false);
        }
      }
    },
    [selectedDate, todayStr, statusFilter, diningFilter, paymentFilter, debouncedOrderNo, page]
  );

  useEffect(() => {
    fetchOrders();
  }, [fetchOrders]);

  // 15s polling (paused while a detail/action modal is open)
  usePolling(
    () => {
      fetchOrders({ silent: true });
      refreshBadges();
    },
    POLLING_MS,
    Boolean(selectedOrderId || paymentOrder || cancelTarget || refundOrderTarget || receiptTarget)
  );

  const handleDateChange = (e) => {
    const value = e.target.value;
    if (!value) return;
    if (todayStr && value > todayStr) {
      setToast({ message: '未来の日付は選択できません。', type: 'error' });
      return;
    }
    hasUserChangedDate.current = true;
    setSelectedDate(value);
    setPage(1);
  };

  const handleStatusChange = (e) => {
    setStatusFilter(e.target.value);
    setPage(1);
  };

  const handleDiningChange = (e) => {
    setDiningFilter(e.target.value);
    setPage(1);
  };

  const handlePaymentChange = (e) => {
    setPaymentFilter(e.target.value);
    setPage(1);
  };

  const handleOrderNoChange = (e) => {
    const digitsOnly = e.target.value.replace(/\D/g, '');
    setOrderNoInput(digitsOnly);
    setPage(1);
  };

  const handleRowClick = (orderId) => {
    setDetailConflictMessage('');
    setDetailConflictStatus('');
    setSelectedOrderId(orderId);
  };

  const handleCloseDetail = useCallback(() => {
    setSelectedOrderId(null);
    setDetailConflictMessage('');
    setDetailConflictStatus('');
  }, []);

  const handleDetailNotFound = useCallback(() => {
    setSelectedOrderId(null);
    setDetailConflictMessage('');
    setDetailConflictStatus('');
    setToast({ message: '注文が見つかりません。', type: 'error' });
    fetchOrders({ silent: true });
    refreshBadges();
  }, [fetchOrders, refreshBadges]);

  const handleOpenPay = useCallback((order) => {
    setSelectedOrderId(null);
    setDetailConflictMessage('');
    setDetailConflictStatus('');
    setPaymentOrder(order);
  }, []);

  const handleOpenCancel = useCallback((order, isPreviousDay) => {
    setCancelTarget({ orderId: order.orderId, isPreviousDay });
  }, []);

  const handleCancelledFromDetail = useCallback(() => {
    setCancelTarget(null);
    setSelectedOrderId(null);
    setDetailConflictMessage('');
    setToast({ message: '注文を取消しました。', type: 'success' });
    fetchOrders({ silent: true });
    refreshBadges();
  }, [fetchOrders, refreshBadges]);

  const handleCancelRejected = useCallback(
    (error) => {
      const targetId = cancelTarget?.orderId;
      setCancelTarget(null);
      if (error?.errorCode === 'ORDER_STATUS_CONFLICT' && targetId) {
        const msg =
          error?.message || 'この注文は他の端末で更新されました。最新状態をご確認ください。';
        setDetailConflictMessage(msg);
        setDetailConflictStatus(error?.data?.currentStatus || '');
        setSelectedOrderId(null);
        fetchOrders({ silent: true });
        refreshBadges();
        setTimeout(() => setSelectedOrderId(targetId), 0);
      } else {
        handleDetailNotFound();
      }
    },
    [cancelTarget, fetchOrders, refreshBadges, handleDetailNotFound]
  );

  const totalPages = Math.max(1, pageMeta.totalPages || 1);
  const pageNumbers = useMemo(() => buildPageNumbers(page, totalPages), [page, totalPages]);

  return (
    <section className="history-page" aria-label="注文履歴">
      <div className="history-card">
        {/* Filter Bar (1 horizontal row) */}
        <div className="history-filter-bar">
          {/* Date Picker */}
          <label
            className="history-filter-control history-date-picker"
            onClick={() => dateInputRef.current?.showPicker?.()}
          >
            <span className="history-date-display">
              <svg
                width="16"
                height="16"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2"
                strokeLinecap="round"
                strokeLinejoin="round"
                aria-hidden="true"
              >
                <rect x="3" y="4" width="18" height="18" rx="2" ry="2" />
                <line x1="16" y1="2" x2="16" y2="6" />
                <line x1="8" y1="2" x2="8" y2="6" />
                <line x1="3" y1="10" x2="21" y2="10" />
              </svg>
              <span>{formatDateWithWeekday(selectedDate || todayStr)}</span>
            </span>
            <input
              ref={dateInputRef}
              type="date"
              className="history-date-input"
              aria-label="注文日を選択"
              value={selectedDate || todayStr}
              max={todayStr}
              onChange={handleDateChange}
            />
          </label>

          {/* Dropdown: 注文状態 */}
          <label className="history-filter-control history-select-wrap">
            <span className="history-select-prefix">注文状態</span>
            <select
              className="history-select"
              aria-label="注文状態"
              value={statusFilter}
              onChange={handleStatusChange}
            >
              {STATUS_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
            <span className="history-select-chevron" aria-hidden="true">
              ⌄
            </span>
          </label>

          {/* Dropdown: ご利用区分 */}
          <label className="history-filter-control history-select-wrap">
            <span className="history-select-prefix">ご利用区分</span>
            <select
              className="history-select"
              aria-label="ご利用区分"
              value={diningFilter}
              onChange={handleDiningChange}
            >
              {DINING_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
            <span className="history-select-chevron" aria-hidden="true">
              ⌄
            </span>
          </label>

          {/* Dropdown: お支払い方法 */}
          <label className="history-filter-control history-select-wrap">
            <span className="history-select-prefix">お支払い方法</span>
            <select
              className="history-select"
              aria-label="お支払い方法"
              value={paymentFilter}
              onChange={handlePaymentChange}
            >
              {PAYMENT_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
            <span className="history-select-chevron" aria-hidden="true">
              ⌄
            </span>
          </label>

          {/* Search: 注文No.で検索 */}
          <label className="history-filter-control history-search-wrap">
            <svg
              className="history-search-icon"
              width="16"
              height="16"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <circle cx="11" cy="11" r="8" />
              <line x1="21" y1="21" x2="16.65" y2="16.65" />
            </svg>
            <input
              type="text"
              inputMode="numeric"
              className="history-search-input"
              aria-label="注文No.で検索"
              placeholder="注文No.で検索"
              value={orderNoInput}
              onChange={handleOrderNoChange}
            />
          </label>
        </div>

        {/* R-17 Conflict Banner */}
        {conflictBanner && (
          <div className="history-conflict-banner" role="alert">
            <span>{conflictBanner}</span>
            <button
              type="button"
              className="history-conflict-close"
              aria-label="警告を閉じる"
              onClick={() => setConflictBanner('')}
            >
              ×
            </button>
          </div>
        )}

        {/* Table (6 columns) */}
        <div className="history-table-wrap">
          <table className="history-table">
            <thead>
              <tr>
                <th className="col-time">注文時刻</th>
                <th className="col-dining">ご利用区分</th>
                <th className="col-quantity">点数</th>
                <th className="col-amount">合計 (税込)</th>
                <th className="col-payment">お支払い方法</th>
                <th className="col-status">状態</th>
              </tr>
            </thead>
            <tbody>
              {initialLoading ? (
                <tr>
                  <td colSpan={6} className="history-empty-cell">
                    読み込み中...
                  </td>
                </tr>
              ) : items.length === 0 ? (
                <tr>
                  <td colSpan={6} className="history-empty-cell">
                    該当する注文がありません
                  </td>
                </tr>
              ) : (
                items.map((item) => {
                  const statusInfo = STATUS_BADGE_MAP[item.status] || {
                    label: item.status,
                    className: 'history-status-cancelled',
                  };
                  const isUnpaid = item.status === 'UNPAID';
                  const displayAmount =
                    item.status === 'REFUNDED' && item.refundAmount != null
                      ? item.refundAmount
                      : item.totalAmount;

                  return (
                    <tr
                      key={item.orderId}
                      className={`history-row ${isUnpaid ? 'history-row-unpaid' : ''}`}
                      onClick={() => handleRowClick(item.orderId)}
                    >
                      <td className="col-time">
                        {formatOrderedTime(item.orderedAt, utcOffsetMinutes)}
                      </td>
                      <td className="col-dining">
                        {DINING_LABEL_MAP[item.diningType] || item.diningType}
                      </td>
                      <td className="col-quantity">{item.totalQuantity}点</td>
                      <td className="col-amount">{formatYen(displayAmount)}</td>
                      <td className="col-payment">
                        {item.paymentMethod
                          ? PAYMENT_LABEL_MAP[item.paymentMethod] || item.paymentMethod
                          : '—'}
                      </td>
                      <td className="col-status">
                        <span className={`history-status-badge ${statusInfo.className}`}>
                          {statusInfo.label}
                        </span>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>

        {/* Pagination (bottom-right inside Main Card) */}
        <nav className="history-pagination" aria-label="ページネーション">
          <button
            type="button"
            className="history-page-btn"
            aria-label="前のページ"
            disabled={page <= 1}
            onClick={() => setPage((p) => Math.max(1, p - 1))}
          >
            &lt;
          </button>
          {pageNumbers.map((num) => (
            <button
              key={num}
              type="button"
              className={`history-page-btn ${num === page ? 'active' : ''}`}
              aria-current={num === page ? 'page' : undefined}
              onClick={() => setPage(num)}
            >
              {num}
            </button>
          ))}
          <button
            type="button"
            className="history-page-btn"
            aria-label="次のページ"
            disabled={page >= totalPages}
            onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
          >
            &gt;
          </button>
        </nav>
      </div>

      {selectedOrderId && (
        <OrderDetailModal
          orderId={selectedOrderId}
          utcOffsetMinutes={utcOffsetMinutes}
          conflictMessage={detailConflictMessage}
          conflictStatus={detailConflictStatus}
          onClose={handleCloseDetail}
          onNotFound={handleDetailNotFound}
          onOpenPay={handleOpenPay}
          onOpenCancel={handleOpenCancel}
          onOpenRefund={(order) => {
            setSelectedOrderId(null);
            setRefundOrderTarget(order);
          }}
          onOpenReceipt={(orderId, type) => {
            setSelectedOrderId(null);
            setReceiptTarget({ orderId, type, completed: false });
          }}
        />
      )}

      {refundOrderTarget && (
        <RefundModal
          order={refundOrderTarget}
          utcOffsetMinutes={utcOffsetMinutes}
          onClose={() => setRefundOrderTarget(null)}
          onNotFound={() => {
            setRefundOrderTarget(null);
            setToast({ message: '注文が見つかりません。', type: 'error' });
            fetchOrders({ silent: true });
            refreshBadges();
          }}
          onRefunded={(data) => {
            const refundedId = data?.orderId ?? refundOrderTarget.orderId;
            setRefundOrderTarget(null);
            setReceiptTarget({ orderId: refundedId, type: 'REFUND', completed: true });
          }}
        />
      )}

      {receiptTarget && (
        <ReceiptModal
          orderId={receiptTarget.orderId}
          type={receiptTarget.type}
          completed={receiptTarget.completed}
          onClose={() => {
            setReceiptTarget(null);
            fetchOrders({ silent: true });
            refreshBadges();
          }}
        />
      )}

      {paymentOrder && (
        <PaymentModal
          order={paymentOrder}
          onPaid={() => {
            setPaymentOrder(null);
            setToast({ message: '会計が完了しました。', type: 'success' });
            fetchOrders({ silent: true });
            refreshBadges();
          }}
          onClose={() => {
            setPaymentOrder(null);
            fetchOrders({ silent: true });
            refreshBadges();
          }}
        />
      )}

      {cancelTarget && (
        <OrderCancelDialog
          orderId={cancelTarget.orderId}
          isPreviousDay={cancelTarget.isPreviousDay}
          onBack={() => setCancelTarget(null)}
          onCancelled={handleCancelledFromDetail}
          onRejected={handleCancelRejected}
        />
      )}

      <Toast
        message={toast.message}
        type={toast.type}
        onClose={closeToast}
      />
    </section>
  );
}
