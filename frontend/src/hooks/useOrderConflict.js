import { useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import { useServerTime } from '../context/ServerTimeContext';

/**
 * R-17: Xử lý tập trung xung đột trạng thái đơn hàng (409 ORDER_STATUS_CONFLICT / 422 REFUND_NOT_ALLOWED)
 * Đóng mọi popup -> chuyển về SCR-02 (/history) -> refresh badge -> mở lại POP-05 kèm cảnh báo cam.
 */
export function useOrderConflict() {
  const navigate = useNavigate();
  const { refreshBadges } = useServerTime();

  return useCallback(
    (orderId, currentStatus, message) => {
      refreshBadges();
      navigate('/history', {
        replace: true,
        state: {
          conflictOrderId: orderId,
          conflictStatus: currentStatus,
          conflictMessage: message,
          conflictTimestamp: Date.now(),
        },
      });
    },
    [navigate, refreshBadges]
  );
}
