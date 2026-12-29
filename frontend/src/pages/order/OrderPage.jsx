import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import ConfirmDialog from '../../components/common/ConfirmDialog';
import Toast from '../../components/common/Toast';
import PaymentModal from '../../components/payment/PaymentModal';
import { useServerTime } from '../../context/ServerTimeContext';
import { usePolling } from '../../hooks/usePolling';
import { getMenu } from '../../services/orderApi';
import { ERROR_MESSAGES } from '../../utils/constants';
import { formatOrderNo, formatYen } from '../../utils/format';
import CartPanel from './CartPanel';
import { filterProducts } from './menuFilter';
import { getTaxRate } from './orderConfirm';
import OrderConfirmModal from './OrderConfirmModal';
import OrderIcon from './OrderIcon';
import ProductCard from './ProductCard';
import ProductDetailModal from './ProductDetailModal';
import { getQuantityInCart, getSellableQuantity, useCart } from './useCart';
import './OrderPage.css';

const MENU_POLLING_MS = 15000;
const PAID_TOAST_MS = 5000;

/** SCR-01 注文登録 */
export default function OrderPage() {
  const cart = useCart();
  const { diningType, setDiningType, clearCart } = cart;
  const { refreshBadges } = useServerTime();
  const latestRequestId = useRef(0);
  const [menu, setMenu] = useState(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const [categoryId, setCategoryId] = useState(null);
  const [keyword, setKeyword] = useState('');
  const [selectedProduct, setSelectedProduct] = useState(null);
  const [clearDialogOpen, setClearDialogOpen] = useState(false);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [payingOrder, setPayingOrder] = useState(null);
  const [toast, setToast] = useState(null);

  const loadMenu = useCallback(async () => {
    latestRequestId.current += 1;
    const requestId = latestRequestId.current;
    try {
      const data = await getMenu();
      // Bỏ qua response cũ về trễ để không ghi đè tồn kho mới hơn
      if (requestId !== latestRequestId.current) return;
      setMenu(data);
      setLoadFailed(false);
    } catch {
      // Đã có menu thì giữ dữ liệu cũ, thông báo lỗi chỉ hiện khi chưa tải được lần nào
      if (requestId === latestRequestId.current) setLoadFailed(true);
    }
  }, []);

  useEffect(() => {
    loadMenu();
  }, [loadMenu]);

  usePolling(loadMenu, MENU_POLLING_MS, clearDialogOpen || confirmOpen || payingOrder !== null);

  // R-06: từ 20:30 tự chuyển sang テイクアウト
  const eatInAvailable = menu?.eatInAvailable ?? true;
  useEffect(() => {
    if (!eatInAvailable && diningType === 'EAT_IN') setDiningType('TAKE_OUT');
  }, [eatInAvailable, diningType, setDiningType]);

  const productsById = useMemo(
    () => (menu ? new Map(menu.products.map((product) => [product.productId, product])) : null),
    [menu]
  );
  // Giá theo menu mới nhất để khớp với số tiền server tính. SP không còn trong menu thì giữ thông tin cũ
  const cartItems = useMemo(
    () =>
      cart.items.map((item) => {
        const product = productsById?.get(item.productId);
        return product ? { ...item, price: product.price, isAlcohol: product.isAlcohol } : item;
      }),
    [cart.items, productsById]
  );
  const visibleProducts = useMemo(
    () => (menu ? filterProducts(menu.products, categoryId, keyword) : []),
    [menu, categoryId, keyword]
  );

  const showToast = (message, duration) => setToast({ id: Date.now(), message, duration });
  const closeToast = useCallback(() => setToast(null), []);
  const closeDetail = useCallback(() => setSelectedProduct(null), []);
  const closeClearDialog = useCallback(() => setClearDialogOpen(false), []);

  const handleAdd = (product, quantity, note) => {
    cart.addItem(product, quantity, note);
    setSelectedProduct(null);
    showToast(`${product.productName} を${quantity}個追加しました`);
  };

  const handleClear = () => {
    clearCart();
    setClearDialogOpen(false);
    showToast('カートを空にしました');
  };

  const handleRetry = () => {
    setLoadFailed(false);
    loadMenu();
  };

  const closeConfirm = () => {
    setConfirmOpen(false);
    loadMenu();
  };

  const handleOrderCreated = (order) => {
    setPayingOrder({
      ...order,
      diningType,
      items: cartItems.map((item) => ({
        productName: item.productName,
        quantity: item.quantity,
        subtotal: item.price * item.quantity,
        taxRate: getTaxRate(item, diningType),
      })),
    });
    clearCart();
    closeConfirm();
    refreshBadges();
  };

  // TODO(POP-04): mở popup 領収書 với orderId thay cho toast
  const handlePaid = ({ orderNo, paymentMethod, changeAmount }) => {
    const change = paymentMethod === 'CASH' ? `　お釣り ${formatYen(changeAmount)}` : '';
    setPayingOrder(null);
    loadMenu();
    refreshBadges();
    showToast(`会計が完了しました（${formatOrderNo(orderNo)}${change}）`, PAID_TOAST_MS);
  };

  const renderProducts = () => {
    if (!menu) {
      return loadFailed ? (
        <div className="product-message" role="alert">
          <p>{ERROR_MESSAGES.NETWORK_ERROR}</p>
          <button type="button" className="btn btn-primary" onClick={handleRetry}>
            再読み込み
          </button>
        </div>
      ) : (
        <p className="product-message" role="status">
          読み込み中...
        </p>
      );
    }
    if (visibleProducts.length === 0) {
      return <p className="product-message">該当する商品がありません</p>;
    }
    return (
      <div className="product-grid">
        {visibleProducts.map((product) => (
          <ProductCard
            key={product.productId}
            product={product}
            cartQuantity={getQuantityInCart(cart.items, product.productId)}
            onSelect={setSelectedProduct}
          />
        ))}
      </div>
    );
  };

  return (
    <div className="order-page">
      <h1 className="sr-only">注文登録</h1>

      <section className="product-area" aria-label="商品一覧">
        <div className="product-toolbar">
          <div className="product-search">
            <OrderIcon name="search" />
            <label className="sr-only" htmlFor="product-search">
              商品名で検索
            </label>
            <input
              id="product-search"
              type="search"
              autoComplete="off"
              placeholder="商品名で検索"
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
            />
          </div>
          <div className="category-chips" role="group" aria-label="カテゴリ">
            {[{ categoryId: null, categoryName: 'すべて' }, ...(menu?.categories ?? [])].map(
              (category) => (
                <button
                  key={category.categoryId ?? 'all'}
                  type="button"
                  className={`category-chip ${categoryId === category.categoryId ? 'active' : ''}`}
                  aria-pressed={categoryId === category.categoryId}
                  onClick={() => setCategoryId(category.categoryId)}
                >
                  {category.categoryName}
                </button>
              )
            )}
          </div>
        </div>
        <div className="product-scroll">{renderProducts()}</div>
      </section>

      <CartPanel
        items={cartItems}
        diningType={diningType}
        eatInAvailable={eatInAvailable}
        productsById={productsById}
        onChangeDiningType={setDiningType}
        onChangeQuantity={cart.changeQuantity}
        onRemove={cart.removeItem}
        onClear={() => setClearDialogOpen(true)}
        onConfirm={() => setConfirmOpen(true)}
      />

      {selectedProduct && (
        <ProductDetailModal
          product={selectedProduct}
          categoryName={
            menu.categories.find((c) => c.categoryId === selectedProduct.categoryId)?.categoryName
          }
          maxQuantity={
            getSellableQuantity(selectedProduct) -
            getQuantityInCart(cart.items, selectedProduct.productId)
          }
          onAdd={handleAdd}
          onClose={closeDetail}
        />
      )}

      {confirmOpen && (
        <OrderConfirmModal
          items={cartItems}
          diningType={diningType}
          onChangeItems={cart.replaceItems}
          onSuccess={handleOrderCreated}
          onClose={closeConfirm}
        />
      )}

      {payingOrder && (
        <PaymentModal
          order={payingOrder}
          onPaid={handlePaid}
          onClose={() => setPayingOrder(null)}
        />
      )}

      <ConfirmDialog
        open={clearDialogOpen}
        icon={<OrderIcon name="trash" size={22} />}
        title="カートを空にしますか？"
        message={`カート内の商品（${cart.items.reduce((sum, item) => sum + item.quantity, 0)}点）がすべて削除されます。`}
        confirmLabel="クリアする"
        onCancel={closeClearDialog}
        onConfirm={handleClear}
      />

      <Toast
        key={toast?.id}
        message={toast?.message}
        duration={toast?.duration}
        onClose={closeToast}
      />
    </div>
  );
}
