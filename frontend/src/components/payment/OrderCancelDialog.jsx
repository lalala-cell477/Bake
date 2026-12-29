import { useState } from 'react';
import { cancelOrder } from '../../services/historyApi';
import { ERROR_MESSAGES } from '../../utils/constants';
import ConfirmDialog from '../common/ConfirmDialog';
import PaymentIcon from './PaymentIcon';

/**
 * DLG-02 注文取消確認, dùng chung cho POP-03 và POP-05. Nơi gọi chỉ render khi cần mở.
 * onRejected(error): đơn đã bị xử lý (ORDER_STATUS_CONFLICT) hoặc không tồn tại (RESOURCE_NOT_FOUND).
 */
export default function OrderCancelDialog({
  orderId,
  isPreviousDay = false,
  onBack,
  onCancelled,
  onRejected,
}) {
  const [loading, setLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');

  const handleConfirm = async () => {
    setLoading(true);
    setErrorMessage('');
    try {
      await cancelOrder(orderId);
    } catch (error) {
      if (['ORDER_STATUS_CONFLICT', 'RESOURCE_NOT_FOUND'].includes(error.errorCode)) {
        onRejected(error);
      } else {
        setErrorMessage(ERROR_MESSAGES.NETWORK_ERROR);
        setLoading(false);
      }
      return;
    }
    onCancelled();
  };

  return (
    <ConfirmDialog
      open
      icon={<PaymentIcon name="warning" size={24} />}
      title="この注文を取消しますか？"
      message={`${
        isPreviousDay ? '前日の注文のため在庫は戻りません。' : '在庫が元に戻ります。'
      }この操作は元に戻せません。`}
      cancelLabel="戻る"
      confirmLabel="取消する"
      loading={loading}
      errorMessage={errorMessage}
      onCancel={onBack}
      onConfirm={handleConfirm}
    />
  );
}
