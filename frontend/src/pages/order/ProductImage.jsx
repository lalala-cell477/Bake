import OrderIcon from './OrderIcon';

// Các ô có sẵn trong drink-sprite.css. ホットミルク (hot-milk) chưa có ảnh nên hiện icon cốc
const DRINK_SPRITES = new Set([
  'hot-coffee',
  'ice-coffee',
  'cafe-latte',
  'earl-grey',
  'orange-juice',
  'draft-beer',
  'red-wine',
  'white-wine',
  'highball',
]);

/** Ảnh 4:3 của SP. Bánh: imagePath là class sprite. Đồ uống: đổi "/images/drinks/xxx.jpg" thành "drink-xxx". */
export default function ProductImage({ product }) {
  const soldOutClass = product.status === 'SOLD_OUT' ? 'out-of-stock' : '';

  if (product.imagePath?.startsWith('bread-')) {
    return <div className={`bread-img ${product.imagePath} ${soldOutClass}`} />;
  }

  const drinkName = /\/drinks\/([\w-]+)\.\w+$/.exec(product.imagePath ?? '')?.[1];
  return (
    <div className="drink-frame">
      {DRINK_SPRITES.has(drinkName) ? (
        <div className={`drink-img drink-${drinkName} ${soldOutClass}`} />
      ) : (
        <span className="product-image-placeholder">
          <OrderIcon name="cup" size={48} />
        </span>
      )}
    </div>
  );
}
