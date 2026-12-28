import { useState } from 'react';
import Modal from '../../components/common/Modal';
import StatusBadge from '../../components/common/StatusBadge';
import { formatYen } from '../../utils/format';
import ProductImage from './ProductImage';
import './ProductDetailModal.css';

const NOTE_MAX_LENGTH = 50;

/** POP-01 商品詳細. maxQuantity = số còn bán được sau khi trừ số đã có trong giỏ. */
export default function ProductDetailModal({ product, categoryName, maxQuantity, onAdd, onClose }) {
  const isFull = maxQuantity <= 0;
  // Giữ dạng chuỗi để nhân viên xóa trống rồi gõ lại được
  const [quantityText, setQuantityText] = useState(isFull ? '0' : '1');
  const [note, setNote] = useState('');

  const quantity = Number(quantityText);
  const isOverMax = quantity > maxQuantity;
  const isValid = quantity >= 1 && !isOverMax;
  const isLimitReached = !product.isDrink && quantity >= maxQuantity;

  let helperClass = '';
  if (isOverMax) helperClass = 'error';
  else if (isLimitReached) helperClass = 'warning';

  const handleQuantityInput = (e) => {
    const digits = e.target.value.normalize('NFKC').replace(/\D/g, '').slice(0, 3);
    setQuantityText(digits);
  };

  const handleAdd = () => {
    if (isValid) onAdd(product, quantity, note.trim());
  };

  return (
    <Modal open title="商品詳細" className="product-detail" onClose={onClose} closeOnOverlay>
      <div className="product-detail-image">
        <ProductImage product={product} />
      </div>

      <div className="product-detail-badges">
        <span className="category-badge">{categoryName}</span>
        {product.status === 'LOW_STOCK' && <StatusBadge label="残りわずか" variant="warning" />}
        {product.isAlcohol && <StatusBadge label="アルコール" variant="alcohol" />}
      </div>
      <h3 className="product-detail-name">{product.productName}</h3>
      {product.description && <p className="product-detail-description">{product.description}</p>}

      <div className="product-detail-price tabular-nums">
        <span>
          <strong>{formatYen(product.price)}</strong> <small>(税込)</small>
        </span>
        {!product.isDrink && (
          <span className={product.status === 'LOW_STOCK' ? 'low-stock' : ''}>
            在庫 {product.stockQuantity}個
          </span>
        )}
      </div>

      <div className={`quantity-stepper ${isOverMax ? 'error' : ''}`}>
        <button
          type="button"
          className="stepper-btn"
          disabled={quantity <= 1}
          onClick={() => setQuantityText(String(quantity - 1))}
          aria-label="数量を減らす"
          title="減らす"
        >
          −
        </button>
        <label className="sr-only" htmlFor="product-quantity">
          数量（必須）
        </label>
        <input
          id="product-quantity"
          className="tabular-nums"
          type="text"
          inputMode="numeric"
          autoComplete="off"
          autoFocus
          disabled={isFull}
          value={quantityText}
          onChange={handleQuantityInput}
          onFocus={(e) => e.target.select()}
          onBlur={() => quantity < 1 && !isFull && setQuantityText('1')}
          aria-required="true"
          aria-invalid={isOverMax}
          aria-describedby="product-quantity-helper"
        />
        <button
          type="button"
          className="stepper-btn"
          disabled={quantity >= maxQuantity}
          onClick={() => setQuantityText(String(quantity + 1))}
          aria-label="数量を増やす"
          title="増やす"
        >
          +
        </button>
      </div>
      <p id="product-quantity-helper" className={`quantity-helper ${helperClass}`} role="status">
        {isLimitReached || isFull
          ? `在庫の上限です（最大 ${Math.max(0, maxQuantity)}個）`
          : `最大 ${maxQuantity}個まで`}
      </p>

      <label className="note-label" htmlFor="product-note">
        備考（任意）
      </label>
      <input
        id="product-note"
        className="note-input"
        type="text"
        autoComplete="off"
        maxLength={NOTE_MAX_LENGTH}
        placeholder="例：温めてください"
        value={note}
        onChange={(e) => setNote(e.target.value)}
      />
      <p className="note-count tabular-nums">
        {note.length}/{NOTE_MAX_LENGTH}
      </p>

      <button
        type="button"
        className="btn btn-primary product-detail-add"
        disabled={!isValid}
        onClick={handleAdd}
      >
        カートに追加（{formatYen(product.price * quantity)}）
      </button>
    </Modal>
  );
}
