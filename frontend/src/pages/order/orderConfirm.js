/** Công thức R-01, R-02, chỉ để hiển thị. Số chính thức do server tính ở API-02. */
export function getTaxRate(item, diningType) {
  return diningType === 'EAT_IN' || item.isAlcohol ? 10 : 8;
}

export function calculateTaxes(items, diningType) {
  const targets = { 8: 0, 10: 0 };
  items.forEach((item) => {
    targets[getTaxRate(item, diningType)] += item.price * item.quantity;
  });
  return [8, 10]
    .filter((rate) => targets[rate] > 0)
    .map((rate) => ({
      rate,
      target: targets[rate],
      tax: Math.floor((targets[rate] * rate) / (100 + rate)),
    }));
}

/**
 * Giảm số lượng theo shortages của STOCK_SHORTAGE. Cùng SP nhiều dòng thì giữ dòng trên, giảm từ dưới lên.
 * Trả về mọi dòng, dòng bị đổi có thêm previousQuantity; quantity = 0 là dòng phải xóa khỏi giỏ.
 */
export function adjustByShortages(items, shortages) {
  const remaining = new Map(shortages.map(({ productId, available }) => [productId, available]));
  return items.map((item) => {
    if (!remaining.has(item.productId)) return item;
    const quantity = Math.min(item.quantity, remaining.get(item.productId));
    remaining.set(item.productId, remaining.get(item.productId) - quantity);
    return quantity === item.quantity
      ? item
      : { ...item, quantity, previousQuantity: item.quantity };
  });
}
