const WEEKDAYS_JA = ['日', '月', '火', '水', '木', '金', '土'];

export function formatYen(amount) {
  if (amount == null || Number.isNaN(Number(amount))) return '¥0';
  const num = Number(amount);
  const prefix = num < 0 ? '-¥' : '¥';
  return `${prefix}${Math.abs(num).toLocaleString('ja-JP')}`;
}

export function formatOrderNo(orderNo) {
  if (orderNo == null) return '';
  return `No.${String(orderNo).padStart(4, '0')}`;
}

export function formatServerDateTime(date) {
  if (!(date instanceof Date) || Number.isNaN(date.getTime())) return '';
  const yyyy = date.getFullYear();
  const mm = String(date.getMonth() + 1).padStart(2, '0');
  const dd = String(date.getDate()).padStart(2, '0');
  const day = WEEKDAYS_JA[date.getDay()];
  const hh = String(date.getHours()).padStart(2, '0');
  const mi = String(date.getMinutes()).padStart(2, '0');
  return `${yyyy}/${mm}/${dd} (${day}) ${hh}:${mi}`;
}

export function formatTimeHHmm(date) {
  if (!(date instanceof Date) || Number.isNaN(date.getTime())) return '';
  const hh = String(date.getHours()).padStart(2, '0');
  const mi = String(date.getMinutes()).padStart(2, '0');
  return `${hh}:${mi}`;
}
