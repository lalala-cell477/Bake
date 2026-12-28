import { useEffect, useRef, useState } from 'react';
import Modal from '../../components/common/Modal';
import { createOrder } from '../../services/orderApi';
import { ERROR_MESSAGES } from '../../utils/constants';
import { formatYen } from '../../utils/format';
import { adjustByShortages, calculateTaxes } from './orderConfirm';
import OrderIcon from './OrderIcon';
import './OrderConfirmModal.css';

const DINING_TYPE_LABELS = { EAT_IN: 'イートイン', TAKE_OUT: 'テイクアウト' };

// Các lỗi mà server chỉ ra SP phải bỏ khỏi giỏ (data.productIds)
const REMOVED_PRODUCT_MESSAGES = {
  ALCOHOL_NOT_AVAILABLE: ERROR_MESSAGES.ALCOHOL_NOT_AVAILABLE,
  PRODUCT_SOLD_OUT: '売切の商品が含まれていたため、カートから削除しました。',
  RESOURCE_NOT_FOUND: '販売を終了した商品が含まれていたため、カートから削除しました。',
};

function OrderRow({ row }) {
  const isChanged = row.previousQuantity != null;
  const isRemoved = row.quantity === 0;
  return (
    <tr className={isChanged ? 'changed' : ''}>
      <td>
        <span className="order-confirm-name">{row.productName}</span>
        {row.note && (
          <span className="order-confirm-note">
            <OrderIcon name="pencil" size={12} />
            {row.note}
          </span>
        )}
        {isRemoved && <span className="order-confirm-change">売切のため削除しました</span>}
      </td>
      <td className="number">{formatYen(row.price)}</td>
      <td className="number">
        {isChanged && !isRemoved ? (
          <span className="order-confirm-change">
            {row.previousQuantity}→{row.quantity}
          </span>
        ) : (
          row.quantity
        )}
      </td>
      <td className="number subtotal">{formatYen(row.price * row.quantity)}</td>
    </tr>
  );
}

/** POP-02 注文確定. Chỉ onChangeItems mới sửa giỏ, nên popup và giỏ luôn khớp nhau. */
export default function OrderConfirmModal({ items, diningType, onChangeItems, onSuccess, onClose }) {
  const backButtonRef = useRef(null);
  const submittingRef = useRef(false);
  const [submitting, setSubmitting] = useState(false);
  const [alert, setAlert] = useState(null);
  // Các dòng sau khi giảm theo tồn kho, gồm cả dòng đã xóa để nhân viên đọc lại cho khách
  const [adjustedRows, setAdjustedRows] = useState(null);
  const [eatInClosed, setEatInClosed] = useState(false);

  const totalQuantity = items.reduce((sum, item) => sum + item.quantity, 0);
  const totalAmount = items.reduce((sum, item) => sum + item.price * item.quantity, 0);

  useEffect(() => {
    if (!submitting) backButtonRef.current?.focus();
  }, [submitting]);

  const handleError = ({ errorCode, data }) => {
    if (errorCode === 'STOCK_SHORTAGE' && data?.shortages?.length) {
      const rows = adjustByShortages(items, data.shortages);
      setAdjustedRows(rows);
      onChangeItems(
        rows
          .filter((row) => row.quantity > 0)
          .map(({ previousQuantity, ...item }) => item)
      );
      setAlert({ type: 'warning', message: ERROR_MESSAGES.STOCK_SHORTAGE });
    } else if (REMOVED_PRODUCT_MESSAGES[errorCode] && data?.productIds?.length) {
      onChangeItems(items.filter((item) => !data.productIds.includes(item.productId)));
      setAlert({ type: 'danger', message: REMOVED_PRODUCT_MESSAGES[errorCode] });
    } else if (errorCode === 'EAT_IN_CLOSED') {
      setEatInClosed(true);
      setAlert({ type: 'danger', message: ERROR_MESSAGES.EAT_IN_CLOSED });
    } else {
      setAlert({ type: 'danger', message: ERROR_MESSAGES.NETWORK_ERROR });
    }
  };

  const handleSubmit = async () => {
    // Dùng ref vì 2 lần bấm liền nhau có thể xảy ra trước khi nút kịp chuyển sang disabled
    if (submittingRef.current) return;
    submittingRef.current = true;
    setSubmitting(true);
    setAlert(null);
    setAdjustedRows(null);
    let order;
    try {
      order = await createOrder({
        diningType,
        items: items.map(({ productId, quantity, note }) => ({
          productId,
          quantity,
          note: note || null,
        })),
      });
    } catch (error) {
      handleError(error);
      submittingRef.current = false;
      setSubmitting(false);
      return;
    }
    onSuccess(order);
  };

  const handleClose = () => {
    if (!submittingRef.current) onClose();
  };

  return (
    <Modal
      open
      size="l"
      title="注文確定"
      className={`order-confirm ${submitting ? 'submitting' : ''}`}
      onClose={handleClose}
      footer={
        <>
          <button
            ref={backButtonRef}
            type="button"
            className="btn btn-outline"
            disabled={submitting}
            onClick={handleClose}
          >
            戻る
          </button>
          <button
            type="button"
            className="btn btn-primary"
            disabled={submitting || eatInClosed || items.length === 0}
            aria-busy={submitting}
            onClick={handleSubmit}
          >
            <OrderIcon name="check" />
            {submitting ? '処理中...' : '注文確定'}
          </button>
        </>
      }
    >
      {alert && (
        <p className={`order-confirm-alert ${alert.type}`} role="alert">
          {alert.message}
        </p>
      )}

      <div className="order-confirm-dining">
        <span>ご利用区分</span>
        <strong>{DINING_TYPE_LABELS[diningType]}</strong>
      </div>

      <div className="order-confirm-table">
        <table>
          <thead>
            <tr>
              <th scope="col">商品名</th>
              <th scope="col" className="number">
                単価
              </th>
              <th scope="col" className="number">
                数量
              </th>
              <th scope="col" className="number">
                小計
              </th>
            </tr>
          </thead>
          <tbody>
            {(adjustedRows ?? items).map((row) => (
              <OrderRow key={`${row.productId}:${row.note}`} row={row} />
            ))}
          </tbody>
        </table>
      </div>

      <div className="order-confirm-summary tabular-nums">
        <p className="order-confirm-count">点数 {totalQuantity}点</p>
        <p className="order-confirm-total">
          合計 <strong>{formatYen(totalAmount)}</strong> <small>(税込)</small>
        </p>
        {calculateTaxes(items, diningType).map(({ rate, target, tax }) => (
          <p key={rate} className="order-confirm-tax">
            {rate}%対象 {formatYen(target)}
            <span>消費税 {formatYen(tax)}</span>
          </p>
        ))}
      </div>

      <p className="order-confirm-hint">
        <OrderIcon name="info" size={14} />
        確定すると在庫から引き当てられます。お会計前であれば取消できます。
      </p>
    </Modal>
  );
}
