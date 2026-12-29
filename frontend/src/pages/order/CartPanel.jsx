import { formatYen } from '../../utils/format';
import OrderIcon from './OrderIcon';
import { getQuantityInCart, getSellableQuantity } from './useCart';

const DINING_TYPES = [
  { value: 'EAT_IN', label: 'イートイン' },
  { value: 'TAKE_OUT', label: 'テイクアウト' },
];

function CartLine({ item, remaining, onChangeQuantity, onRemove }) {
  return (
    <li className="cart-line">
      <div className="cart-line-head">
        <span className="cart-line-name">{item.productName}</span>
        <span className="cart-line-unit tabular-nums">単価 {formatYen(item.price)}</span>
      </div>
      {item.note && (
        <p className="cart-line-note">
          <OrderIcon name="pencil" size={12} />
          {item.note}
        </p>
      )}
      <div className="cart-line-controls">
        <button
          type="button"
          className="stepper-btn"
          disabled={item.quantity <= 1}
          onClick={() => onChangeQuantity(item, -1)}
          aria-label={`${item.productName} の数量を減らす`}
          title="減らす"
        >
          −
        </button>
        <span className="cart-line-quantity tabular-nums">{item.quantity}</span>
        <button
          type="button"
          className="stepper-btn"
          disabled={!(remaining > 0)}
          onClick={() => onChangeQuantity(item, 1)}
          aria-label={`${item.productName} の数量を増やす`}
          title="増やす"
        >
          +
        </button>
        <span className="cart-line-subtotal tabular-nums">
          {formatYen(item.price * item.quantity)}
        </span>
        <button
          type="button"
          className="stepper-btn"
          onClick={() => onRemove(item)}
          aria-label={`${item.productName} を削除`}
          title="削除"
        >
          ×
        </button>
      </div>
      {remaining < 0 && (
        <p className="cart-line-warning" role="status">
          在庫が不足しています
        </p>
      )}
    </li>
  );
}

export default function CartPanel({
  items,
  diningType,
  eatInAvailable,
  productsById,
  onChangeDiningType,
  onChangeQuantity,
  onRemove,
  onClear,
  onConfirm,
}) {
  const isEmpty = items.length === 0;
  const totalQuantity = items.reduce((sum, item) => sum + item.quantity, 0);
  const totalAmount = items.reduce((sum, item) => sum + item.price * item.quantity, 0);

  // Số còn thêm được. Chưa tải xong menu thì là null: khóa nút + nhưng không cảnh báo
  const getRemaining = (productId) =>
    productsById
      ? getSellableQuantity(productsById.get(productId)) - getQuantityInCart(items, productId)
      : null;

  return (
    <aside className="cart-panel" aria-label="注文内容">
      <h2 className="cart-title">注文内容</h2>

      <div className="dining-switch" role="group" aria-label="ご利用区分">
        {DINING_TYPES.map(({ value, label }) => (
          <button
            key={value}
            type="button"
            className={diningType === value ? 'active' : ''}
            aria-pressed={diningType === value}
            disabled={value === 'EAT_IN' && !eatInAvailable}
            onClick={() => onChangeDiningType(value)}
          >
            {label}
          </button>
        ))}
      </div>
      {!eatInAvailable && (
        <p className="dining-notice">20:30以降はイートインをご利用いただけません。</p>
      )}

      {isEmpty ? (
        <p className="cart-empty">商品を選択してください</p>
      ) : (
        <ul className="cart-lines">
          {items.map((item) => (
            <CartLine
              key={`${item.productId}:${item.note}`}
              item={item}
              remaining={getRemaining(item.productId)}
              onChangeQuantity={onChangeQuantity}
              onRemove={onRemove}
            />
          ))}
        </ul>
      )}

      <dl className="cart-summary tabular-nums">
        <div>
          <dt>点数</dt>
          <dd>{totalQuantity}点</dd>
        </div>
        <div className="cart-total">
          <dt>合計</dt>
          <dd>
            <strong>{formatYen(totalAmount)}</strong> <small>(税込)</small>
          </dd>
        </div>
      </dl>

      <div className="cart-actions">
        <button type="button" className="btn btn-outline" disabled={isEmpty} onClick={onClear}>
          クリア
        </button>
        <button type="button" className="btn btn-primary" disabled={isEmpty} onClick={onConfirm}>
          注文確定へ
          <OrderIcon name="arrow" size={16} />
        </button>
      </div>
    </aside>
  );
}
