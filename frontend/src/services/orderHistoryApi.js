import api from './api';

/**
 * API-05: 注文履歴一覧取得 (GET /api/v1/orders)
 */
export function getOrderHistory(params = {}) {
  const query = {};
  if (params.date) query.date = params.date;
  if (params.status) query.status = params.status;
  if (params.diningType) query.diningType = params.diningType;
  if (params.paymentMethod) query.paymentMethod = params.paymentMethod;
  if (params.orderNo) query.orderNo = params.orderNo;
  query.page = params.page ?? 1;
  query.size = params.size ?? 10;

  return api.get('/orders', { params: query });
}

/**
 * API-06: 注文詳細取得 (GET /api/v1/orders/{orderId})
 */
export function getOrderDetail(orderId) {
  return api.get(`/orders/${orderId}`);
}

/**
 * API-07: 注文全額返金 (POST /api/v1/orders/{orderId}/refund)
 */
export function refundOrder(orderId, payload) {
  return api.post(`/orders/${orderId}/refund`, payload);
}
