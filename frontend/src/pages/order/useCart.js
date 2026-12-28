import { useCallback, useEffect, useState } from 'react';

const STORAGE_KEY = 'bakery.cart';
const DRINK_MAX_QUANTITY = 99;
const EMPTY_CART = { diningType: 'TAKE_OUT', items: [] };

function isValidItem(item) {
  return (
    Number.isInteger(item?.productId) &&
    Number.isInteger(item.price) &&
    Number.isInteger(item.quantity) &&
    item.quantity >= 1 &&
    typeof item.productName === 'string' &&
    typeof item.note === 'string'
  );
}

function loadCart() {
  try {
    const saved = JSON.parse(sessionStorage.getItem(STORAGE_KEY));
    if (!Array.isArray(saved?.items)) return EMPTY_CART;
    return {
      diningType: saved.diningType === 'EAT_IN' ? 'EAT_IN' : 'TAKE_OUT',
      items: saved.items.filter(isValidItem),
    };
  } catch {
    return EMPTY_CART;
  }
}

/** Số lượng tối đa bán được của 1 SP. SP không còn trong menu hoặc 売切 thì là 0. */
export function getSellableQuantity(product) {
  if (!product || product.status === 'SOLD_OUT') return 0;
  return product.isDrink ? DRINK_MAX_QUANTITY : product.stockQuantity;
}

/** Tổng số lượng của 1 SP trong giỏ, tính trên mọi dòng ghi chú. */
export function getQuantityInCart(items, productId) {
  return items
    .filter((item) => item.productId === productId)
    .reduce((sum, item) => sum + item.quantity, 0);
}

/** Cùng SP và cùng ghi chú thì là cùng 1 dòng giỏ. */
export function isSameLine(a, b) {
  return a.productId === b.productId && a.note === b.note;
}

export function useCart() {
  const [cart, setCart] = useState(loadCart);

  useEffect(() => {
    try {
      sessionStorage.setItem(STORAGE_KEY, JSON.stringify(cart));
    } catch {
      // Trình duyệt chặn lưu trữ thì giỏ vẫn dùng được, chỉ mất khi F5
    }
  }, [cart]);

  const setDiningType = useCallback((diningType) => {
    setCart((prev) => ({ ...prev, diningType }));
  }, []);

  const addItem = useCallback((product, quantity, note) => {
    const newItem = {
      productId: product.productId,
      productName: product.productName,
      price: product.price,
      isAlcohol: product.isAlcohol,
      note,
      quantity,
    };
    setCart((prev) => {
      const exists = prev.items.some((item) => isSameLine(item, newItem));
      const items = exists
        ? prev.items.map((item) =>
            isSameLine(item, newItem) ? { ...newItem, quantity: item.quantity + quantity } : item
          )
        : [...prev.items, newItem];
      return { ...prev, items };
    });
  }, []);

  const changeQuantity = useCallback((line, delta) => {
    setCart((prev) => ({
      ...prev,
      items: prev.items.map((item) =>
        isSameLine(item, line) ? { ...item, quantity: Math.max(1, item.quantity + delta) } : item
      ),
    }));
  }, []);

  const removeItem = useCallback((line) => {
    setCart((prev) => ({ ...prev, items: prev.items.filter((item) => !isSameLine(item, line)) }));
  }, []);

  const replaceItems = useCallback((items) => {
    setCart((prev) => ({ ...prev, items }));
  }, []);

  const clearCart = useCallback(() => setCart(EMPTY_CART), []);

  return {
    ...cart,
    setDiningType,
    addItem,
    changeQuantity,
    removeItem,
    replaceItems,
    clearCart,
  };
}
