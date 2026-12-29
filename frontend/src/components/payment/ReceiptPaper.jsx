import {
  formatOrderNo,
  formatServerDateTime,
  formatYen,
  parseUtcOffsetMinutes,
} from '../../utils/format';

const DINING_TYPE_LABELS = { EAT_IN: 'イートイン', TAKE_OUT: 'テイクアウト' };
const PAYMENT_METHOD_LABELS = { CASH: '現金', CARD: 'カード' };
const REFUND_REASON_LABELS = { WRONG_ORDER: '注文間違い', CUSTOMER: 'お客様都合', OTHER: 'その他' };
const REDUCED_TAX_RATE = 8;

function formatDateTime(isoString) {
  return formatServerDateTime(new Date(isoString), parseUtcOffsetMinutes(isoString));
}

function Row({ label, children, className = '' }) {
  return (
    <div className={`receipt-row ${className}`}>
      <dt>{label}</dt>
      <dd>{children}</dd>
    </div>
  );
}

/** Tờ 領収書 / 返金レシート theo dữ liệu API-08, dùng cho cả màn hình và bản in. */
export default function ReceiptPaper({ receipt }) {
  const { store, refund } = receipt;
  const isRefund = receipt.type === 'REFUND';
  const formatAmount = (amount) => formatYen(isRefund ? -amount : amount);
  const orderNo = formatOrderNo(receipt.orderNo);
  const diningType = `ご利用区分：${DINING_TYPE_LABELS[receipt.diningType]}`;

  return (
    <article className={`receipt-paper tabular-nums ${isRefund ? 'refund' : ''}`}>
      <header className="receipt-store">
        <strong>{store.name}</strong>
        <p>{store.address}</p>
        <p>TEL {store.tel}</p>
        <p>登録番号 {store.registrationNo}</p>
      </header>

      <h3 className="receipt-title">{isRefund ? '【返金】 領収書' : '領収書'}</h3>

      <section className="receipt-order">
        {isRefund ? (
          <dl>
            <Row label="返金日時" className="receipt-refunded-at">
              {formatDateTime(receipt.issuedAt)}
            </Row>
            <Row label="元の注文">
              {orderNo}（{formatDateTime(refund.originalPaidAt).slice(-5)}）
            </Row>
          </dl>
        ) : (
          <div className="receipt-row">
            <span>{formatDateTime(receipt.issuedAt)}</span>
            <span>{orderNo}</span>
          </div>
        )}
        <p>{diningType}</p>
      </section>

      <ul className="receipt-items">
        {receipt.items.map((item, index) => (
          <li key={index}>
            <span className="receipt-item-name">
              {item.productName}
              {item.taxRate === REDUCED_TAX_RATE && <span className="receipt-mark"> ※</span>}
            </span>
            <span>
              {item.quantity} × {formatYen(item.unitPrice)}
            </span>
            <span className="receipt-item-amount">{formatAmount(item.amount)}</span>
          </li>
        ))}
      </ul>

      <section className="receipt-total">
        <div className="receipt-row">
          <strong>{isRefund ? '返金合計' : '合計'}</strong>
          <strong className="receipt-total-amount">{formatAmount(receipt.totalAmount)}</strong>
        </div>
        {receipt.taxes.map((tax) => (
          <p key={tax.rate}>
            （{tax.rate}%対象 {formatAmount(tax.target)} 消費税 {formatAmount(tax.tax)}）
          </p>
        ))}
      </section>

      <dl className="receipt-payment">
        {isRefund ? (
          <>
            <Row label="返金方法">{PAYMENT_METHOD_LABELS[refund.refundMethod]}</Row>
            <Row label="返金理由">
              {REFUND_REASON_LABELS[refund.reason]}
              {refund.reason === 'OTHER' && refund.reasonNote && `（${refund.reasonNote}）`}
            </Row>
          </>
        ) : (
          <>
            <Row label="お支払い方法">{PAYMENT_METHOD_LABELS[receipt.paymentMethod]}</Row>
            {receipt.paymentMethod === 'CASH' && (
              <>
                <Row label="お預り">{formatYen(receipt.receivedAmount)}</Row>
                <Row label="お釣り">{formatYen(receipt.changeAmount)}</Row>
              </>
            )}
          </>
        )}
      </dl>

      {receipt.taxes.some((tax) => tax.rate === REDUCED_TAX_RATE) && (
        <p className="receipt-note">
          <span className="receipt-mark">※</span>印は軽減税率（8%）対象商品です
        </p>
      )}
      {!isRefund && <p className="receipt-thanks">ありがとうございました</p>}
    </article>
  );
}
