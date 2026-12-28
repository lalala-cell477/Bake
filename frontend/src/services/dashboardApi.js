import api from './api';

export function getDashboardSummary({ from, to, productType = 'ALL' }, signal) {
  return api.get('/dashboard/summary', {
    params: { from, to, productType },
    signal,
  });
}

export function getDashboardProducts(
  {
    from,
    to,
    productType = 'ALL',
    sort = 'AMOUNT',
    limit,
    productIds,
    withSeries = false,
  },
  signal
) {
  const params = {
    from,
    to,
    productType,
    sort,
    withSeries,
  };
  if (limit != null) {
    params.limit = limit;
  }
  if (Array.isArray(productIds) && productIds.length > 0) {
    params.productIds = productIds.join(',');
  } else if (typeof productIds === 'string' && productIds.trim() !== '') {
    params.productIds = productIds.trim();
  }

  return api.get('/dashboard/products', {
    params,
    signal,
  });
}
