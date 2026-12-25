export const ORDER_STATUS = {
  UNPAID: { label: '未会計', className: 'badge-warning' },
  PAID: { label: '会計済', className: 'badge-success' },
  CANCELLED: { label: '取消', className: 'badge-disabled' },
  REFUNDED: { label: '返金済', className: 'badge-danger' },
};

export const STOCK_STATUS = {
  NORMAL: { label: '通常', className: 'badge-success' },
  LOW_STOCK: { label: '要発注', className: 'badge-warning' },
  SOLD_OUT: { label: '売切', className: 'badge-danger' },
  ON_SALE: { label: '販売中', className: 'badge-success' },
};

export const ERROR_MESSAGES = {
  NETWORK_ERROR: '通信エラーが発生しました。もう一度お試しください。',
  EAT_IN_CLOSED: '20:30以降はイートインをご利用いただけません。テイクアウトに変更してください。',
  ALCOHOL_NOT_AVAILABLE: 'アルコールは17:00から販売できます。カートから削除しました。',
  STOCK_SHORTAGE: '他の端末で販売されたため、在庫に合わせて数量を変更しました。内容をお客様にご確認ください。',
};
