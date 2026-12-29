import OrderIcon from './OrderIcon';

// Các ô có sẵn trong drink-sprite.css. Đồ uống khác hiện icon cốc
const DRINK_SPRITES = new Set([
  'drink-hot-coffee',
  'drink-ice-coffee',
  'drink-cafe-latte',
  'drink-earl-grey',
  'drink-orange-juice',
  'drink-draft-beer',
  'drink-red-wine',
  'drink-white-wine',
  'drink-highball',
  'drink-lemon-sour',
]);

/** Ảnh 4:3 của SP. imagePath là tên class sprite: bread-xxx hoặc drink-xxx. */
export default function ProductImage({ product }) {
  const soldOutClass = product.status === 'SOLD_OUT' ? 'out-of-stock' : '';

  if (product.imagePath?.startsWith('bread-')) {
    return <div className={`bread-img ${product.imagePath} ${soldOutClass}`} />;
  }

  return (
    <div className="drink-frame">
      {DRINK_SPRITES.has(product.imagePath) ? (
        <div className={`drink-img ${product.imagePath} ${soldOutClass}`} />
      ) : (
        <span className="product-image-placeholder">
          <OrderIcon name="cup" size={48} />
        </span>
      )}
    </div>
  );
}
