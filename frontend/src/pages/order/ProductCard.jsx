import StatusBadge from '../../components/common/StatusBadge';
import { formatYen } from '../../utils/format';
import ProductImage from './ProductImage';

export default function ProductCard({ product, cartQuantity, onSelect }) {
  const isSoldOut = product.status === 'SOLD_OUT';
  const isLowStock = product.status === 'LOW_STOCK';

  return (
    <button
      type="button"
      className={`product-card ${isLowStock ? 'low-stock' : ''} ${isSoldOut ? 'sold-out' : ''}`}
      disabled={isSoldOut}
      onClick={() => onSelect(product)}
    >
      <span className="product-card-image">
        <ProductImage product={product} />
        <span className="product-card-badges">
          {isSoldOut && <StatusBadge label="売切" variant="danger" />}
          {isLowStock && <StatusBadge label="残りわずか" variant="warning" />}
          {product.isAlcohol && <StatusBadge label="アルコール" variant="alcohol" />}
        </span>
        {cartQuantity > 0 && (
          <span className="product-card-cart tabular-nums">カート {cartQuantity}</span>
        )}
      </span>
      <span className="product-card-body">
        <span className="product-card-name">{product.productName}</span>
        <span className="product-card-price tabular-nums">
          {formatYen(product.price)} <small>(税込)</small>
        </span>
        <span className="product-card-stock tabular-nums">
          {product.isDrink ? 'ドリンク' : `在庫 ${product.stockQuantity}`}
        </span>
      </span>
    </button>
  );
}
