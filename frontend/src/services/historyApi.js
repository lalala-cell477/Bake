import api from './api';

/** API-03: Thanh toán đơn 未会計. CARD không cần receivedAmount. */
export function payOrder(orderId, { paymentMethod, receivedAmount }) {
  return api.post(`/orders/${orderId}/payment`, { paymentMethod, receivedAmount });
}

/** API-04: Hủy đơn 未会計, hoàn kho nếu là đơn hôm nay. */
export function cancelOrder(orderId) {
  return api.post(`/orders/${orderId}/cancel`);
}

/** API-08: Dữ liệu in hóa đơn. type: SALE | REFUND. */
export function getReceipt(orderId, type) {
  return api.get(`/orders/${orderId}/receipt`, { params: { type } });
}
