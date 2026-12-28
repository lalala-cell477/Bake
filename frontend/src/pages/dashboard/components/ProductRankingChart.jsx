import { useMemo } from 'react';
import { Bar } from 'react-chartjs-2';
import {
  CHART_COLORS,
  createHorizontalBarValuePlugin,
  formatMetricValue,
  formatYAxisTick,
} from './chartUtils';

export default function ProductRankingChart({
  ranking,
  displayMode,
  loading,
  onOpenAllProducts,
}) {
  const top10 = useMemo(
    () => (ranking || []).filter((item) => item.quantity > 0 || item.salesAmount > 0).slice(0, 10),
    [ranking]
  );

  const labels = useMemo(() => top10.map((item) => item.productName), [top10]);
  const values = useMemo(
    () => top10.map((item) => (displayMode === 'QUANTITY' ? item.quantity : item.salesAmount)),
    [top10, displayMode]
  );

  const data = useMemo(
    () => ({
      labels,
      datasets: [
        {
          label: displayMode === 'QUANTITY' ? '販売個数' : '売上（税込）',
          data: values,
          backgroundColor: CHART_COLORS.main,
          borderRadius: 4,
          maxBarThickness: 20,
        },
      ],
    }),
    [labels, values, displayMode]
  );

  const options = useMemo(
    () => ({
      indexAxis: 'y',
      responsive: true,
      maintainAspectRatio: false,
      layout: {
        padding: { top: 4, right: 82, left: 4, bottom: 4 },
      },
      plugins: {
        legend: { display: false },
        tooltip: {
          callbacks: {
            label: (ctx) =>
              `${ctx.dataset.label}: ${formatMetricValue(ctx.parsed.x, displayMode)}`,
          },
        },
      },
      scales: {
        x: {
          beginAtZero: true,
          grid: { color: CHART_COLORS.grid },
          border: { display: false },
          ticks: {
            color: CHART_COLORS.textSub,
            font: { size: 11 },
            callback: (val) => formatYAxisTick(val, displayMode),
          },
        },
        y: {
          grid: { display: false },
          border: { color: CHART_COLORS.grid },
          ticks: {
            color: CHART_COLORS.espresso,
            font: { size: 12 },
          },
        },
      },
    }),
    [displayMode]
  );

  const plugins = useMemo(
    () => [createHorizontalBarValuePlugin(displayMode)],
    [displayMode]
  );

  return (
    <section className="chart-card">
      <div className="chart-card-header">
        <h2 className="chart-card-title">商品別ランキング</h2>
        <button
          type="button"
          className="ranking-all-link-btn"
          onClick={onOpenAllProducts}
        >
          すべての商品を見る ›
        </button>
      </div>
      <div className="chart-card-body">
        {loading ? (
          <div className="chart-skeleton skeleton" />
        ) : top10.length === 0 ? (
          <div className="chart-empty">該当するデータがありません</div>
        ) : (
          <div className="chart-canvas-wrap">
            <Bar
              key={`product-ranking-${displayMode}-${top10.length}`}
              data={data}
              options={options}
              plugins={plugins}
            />
          </div>
        )}
      </div>
    </section>
  );
}
