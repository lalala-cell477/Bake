import api from './api';

/** API-01: Menu bán hàng và tồn kho hôm nay. */
export function getMenu() {
  return api.get('/products/menu');
}

/** API-02: Trừ kho và tạo đơn 未会計. */
export function createOrder({ diningType, items }) {
  return api.post('/orders', { diningType, items });
}
