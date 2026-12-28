import { formatYen } from '../../../utils/format';

export default function KpiCards({ kpi, loading }) {
  const salesAmount = kpi?.salesAmount ?? 0;
  const eatInAmount = kpi?.eatInAmount ?? 0;
  const takeOutAmount = kpi?.takeOutAmount ?? 0;
  const cashAmount = kpi?.cashAmount ?? 0;
  const cardAmount = kpi?.cardAmount ?? 0;
  const quantity = kpi?.quantity ?? 0;
  const orderCount = kpi?.orderCount ?? 0;

  if (loading) {
    return (
      <div className="kpi-grid">
        <div className="kpi-card kpi-card-sales">
          <div className="skeleton skeleton-title" />
          <div className="skeleton skeleton-value" />
        </div>
        <div className="kpi-card">
          <div className="skeleton skeleton-title" />
          <div className="skeleton skeleton-value" />
        </div>
        <div className="kpi-card">
          <div className="skeleton skeleton-title" />
          <div className="skeleton skeleton-value" />
        </div>
      </div>
    );
  }

  return (
    <div className="kpi-grid">
      <div className="kpi-card kpi-card-sales">
        <div className="kpi-sales-main">
          <div className="kpi-label">売上合計（税込）</div>
          <div className="kpi-value tabular-nums">{formatYen(salesAmount)}</div>
        </div>
        <div className="kpi-breakdown">
          <div className="kpi-breakdown-row">
            <span className="kpi-breakdown-item">
              <span className="kpi-dot" style={{ backgroundColor: 'var(--chart-eat-in)' }} />
              <span className="kpi-breakdown-name">イートイン</span>
              <strong className="tabular-nums">{formatYen(eatInAmount)}</strong>
            </span>
            <span className="kpi-breakdown-item">
              <span className="kpi-dot" style={{ backgroundColor: 'var(--chart-take-out)' }} />
              <span className="kpi-breakdown-name">テイクアウト</span>
              <strong className="tabular-nums">{formatYen(takeOutAmount)}</strong>
            </span>
          </div>
          <div className="kpi-breakdown-row">
            <span className="kpi-breakdown-item">
              <span className="kpi-dot" style={{ backgroundColor: 'var(--chart-cash)' }} />
              <span className="kpi-breakdown-name">現金</span>
              <strong className="tabular-nums">{formatYen(cashAmount)}</strong>
            </span>
            <span className="kpi-breakdown-item">
              <span className="kpi-dot" style={{ backgroundColor: 'var(--chart-card)' }} />
              <span className="kpi-breakdown-name">カード</span>
              <strong className="tabular-nums">{formatYen(cardAmount)}</strong>
            </span>
          </div>
        </div>
      </div>

      <div className="kpi-card">
        <div className="kpi-label">販売個数</div>
        <div className="kpi-value tabular-nums">
          {Number(quantity).toLocaleString('ja-JP')}
          <span className="kpi-unit">個</span>
        </div>
      </div>

      <div className="kpi-card">
        <div className="kpi-label">注文件数</div>
        <div className="kpi-value tabular-nums">
          {Number(orderCount).toLocaleString('ja-JP')}
          <span className="kpi-unit">件</span>
        </div>
      </div>
    </div>
  );
}
