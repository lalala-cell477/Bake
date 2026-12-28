import api from './api';

/** API-03: Thanh toán đơn 未会計. CARD không cần receivedAmount. */
export function payOrder(orderId, { paymentMethod, receivedAmount }) {
  return api.post(`/orders/${orderId}/payment`, { paymentMethod, receivedAmount });
}

/** API-04: Hủy đơn 未会計, hoàn kho nếu là đơn hôm nay. */
export function cancelOrder(orderId) {
  return api.post(`/orders/${orderId}/cancel`);
}
