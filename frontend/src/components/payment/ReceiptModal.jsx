import { useCallback, useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { getReceipt } from '../../services/historyApi';
import { ERROR_MESSAGES } from '../../utils/constants';
import Modal from '../common/Modal';
import PaymentIcon from './PaymentIcon';
import ReceiptPaper from './ReceiptPaper';
import './ReceiptModal.css';

const TEXTS = {
  SALE: {
    title: '領収書',
    completedTitle: '会計が完了しました',
    completedError: '会計は完了しています。領収書を表示できませんでした。',
  },
  REFUND: {
    title: '返金レシート',
    completedTitle: '返金が完了しました',
    completedError: '返金は完了しています。返金レシートを表示できませんでした。',
  },
};

/**
 * POP-04 レシート, dùng chung cho SCR-01 và SCR-02.
 * type: SALE | REFUND. completed: vừa 会計 / 返金 xong (mở từ POP-03 / POP-06), bỏ trống khi xem lại từ POP-05.
 * nextOrder: nút phải là 次の注文へ (luồng SCR-01) thay cho 閉じる.
 */
export default function ReceiptModal({
  orderId,
  type = 'SALE',
  completed = false,
  nextOrder = false,
  onClose,
}) {
  const viewRef = useRef(null);
  const latestRequestId = useRef(0);
  const [receipt, setReceipt] = useState(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const texts = TEXTS[type];

  const loadReceipt = useCallback(async () => {
    latestRequestId.current += 1;
    const requestId = latestRequestId.current;
    setReceipt(null);
    setLoadFailed(false);
    try {
      const data = await getReceipt(orderId, type);
      if (requestId === latestRequestId.current) setReceipt(data);
    } catch {
      if (requestId === latestRequestId.current) setLoadFailed(true);
    }
  }, [orderId, type]);

  useEffect(() => {
    loadReceipt();
    return () => {
      latestRequestId.current += 1;
    };
  }, [loadReceipt]);

  // Không focus nút phải: nhấn giữ Enter ở POP-03 sẽ làm hóa đơn đóng ngay
  useEffect(() => {
    viewRef.current?.focus();
  }, []);

  const renderContent = () => {
    if (receipt) return <ReceiptPaper receipt={receipt} />;
    if (!loadFailed) {
      return (
        <p className="receipt-message" role="status">
          読み込み中...
        </p>
      );
    }
    return (
      <div className="receipt-message" role="alert">
        <p>{completed ? texts.completedError : ERROR_MESSAGES.NETWORK_ERROR}</p>
        <button type="button" className="btn btn-outline" onClick={loadReceipt}>
          再読み込み
        </button>
      </div>
    );
  };

  return (
    <>
      <Modal
        open
        size="m"
        className={`receipt ${completed ? `completed-${type.toLowerCase()}` : ''}`}
        title={completed ? texts.completedTitle : texts.title}
        onClose={onClose}
        footer={
          <>
            <button
              type="button"
              className="btn btn-outline"
              disabled={!receipt}
              onClick={() => window.print()}
            >
              <PaymentIcon name="print" size={18} />
              印刷
            </button>
            <button type="button" className="btn btn-primary" onClick={onClose}>
              {nextOrder ? '次の注文へ' : '閉じる'}
              {nextOrder && <PaymentIcon name="arrow" size={18} />}
            </button>
          </>
        }
      >
        <div ref={viewRef} className="receipt-view" tabIndex={-1}>
          {renderContent()}
        </div>
      </Modal>

      {/* Bản in nằm ngoài khung popup để đơn dài không bị cắt, chỉ hiện khi in */}
      {receipt &&
        createPortal(
          <div className="receipt-print">
            <ReceiptPaper receipt={receipt} />
          </div>,
          document.body
        )}
    </>
  );
}
