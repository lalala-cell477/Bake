/** Đưa về cùng một dạng để tìm không phân biệt hiragana/katakana, hoa/thường, full/half-width. */
function normalizeText(text) {
  return (text ?? '')
    .normalize('NFKC')
    .toLowerCase()
    .replace(/[\u30A1-\u30F6]/g, (ch) => String.fromCharCode(ch.charCodeAt(0) - 0x60))
    .replace(/\s+/g, '');
}

/** Lọc theo danh mục (null = すべて) và từ khóa, giữ thứ tự server, đưa 売切 xuống cuối. */
export function filterProducts(products, categoryId, keyword) {
  const normalizedKeyword = normalizeText(keyword);
  const matched = products.filter(
    (product) =>
      (categoryId == null || product.categoryId === categoryId) &&
      (normalizeText(product.productName).includes(normalizedKeyword) ||
        normalizeText(product.productNameKana).includes(normalizedKeyword))
  );
  return [
    ...matched.filter((product) => product.status !== 'SOLD_OUT'),
    ...matched.filter((product) => product.status === 'SOLD_OUT'),
  ];
}
