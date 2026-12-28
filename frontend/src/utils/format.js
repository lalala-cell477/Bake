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

/** Lấy độ lệch UTC (phút) từ chuỗi ISO-8601, VD "...+07:00" -> 420. Không có offset thì trả null. */
export function parseUtcOffsetMinutes(isoString) {
  const match = /(Z|([+-])(\d{2}):(\d{2}))$/.exec(isoString ?? '');
  if (!match) return null;
  if (match[1] === 'Z') return 0;
  const minutes = Number(match[3]) * 60 + Number(match[4]);
  return match[2] === '-' ? -minutes : minutes;
}

/** Truyền utcOffsetMinutes để hiện theo múi giờ server, bỏ trống thì theo múi giờ trình duyệt. */
export function formatServerDateTime(value, utcOffsetMinutes = null) {
  if (!(value instanceof Date) || Number.isNaN(value.getTime())) return '';
  const shiftMinutes = utcOffsetMinutes == null ? 0 : utcOffsetMinutes + value.getTimezoneOffset();
  const date = new Date(value.getTime() + shiftMinutes * 60000);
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
