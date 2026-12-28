import api from './api';

/** API-01: Menu bán hàng và tồn kho hôm nay. */
export function getMenu() {
  return api.get('/products/menu');
}
