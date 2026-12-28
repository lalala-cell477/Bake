import { useMemo } from 'react';
import { Line } from 'react-chartjs-2';
import {
  buildXAxisTickCallback,
  CHART_COLORS,
  createLineValuePlugin,
  formatAxisLabel,
  formatMetricValue,
  formatYAxisTick,
  shouldShowPointLabels,
} from './chartUtils';

export default function SalesTrendChart({
  granularity,
  series,
  displayMode,
  loading,
  expanded = false,
  onExpand,
}) {
  const title = displayMode === 'QUANTITY' ? '販売個数推移' : '売上推移';
  const points = series || [];
  const rawLabels = useMemo(() => points.map((p) => p.label), [points]);
  const values = useMemo(
    () => points.map((p) => (displayMode === 'QUANTITY' ? p.quantity : p.salesAmount)),
    [points, displayMode]
  );
  const hasData = useMemo(() => values.some((v) => v > 0), [values]);
  const showLabels = shouldShowPointLabels(points.length);

  const data = useMemo(
    () => ({
      labels: rawLabels,
      datasets: [
        {
          label: displayMode === 'QUANTITY' ? '販売個数' : '売上（税込）',
          data: values,
          borderColor: CHART_COLORS.main,
          backgroundColor: CHART_COLORS.mainFill,
          fill: true,
          tension: 0.25,
          borderWidth: 2.5,
          pointRadius: showLabels ? 4 : 2.5,
          pointHoverRadius: 6,
          pointBackgroundColor: '#FFFFFF',
          pointBorderColor: CHART_COLORS.main,
          pointBorderWidth: 2,
        },
      ],
    }),
    [rawLabels, values, displayMode, showLabels]
  );

  const options = useMemo(
    () => ({
      responsive: true,
      maintainAspectRatio: false,
      layout: {
        padding: { top: showLabels ? 22 : 10, right: 12, left: 4, bottom: 0 },
      },
      interaction: {
        mode: 'index',
        intersect: false,
      },
      plugins: {
        legend: { display: false },
        tooltip: {
          callbacks: {
            title: (items) => {
              const idx = items[0]?.dataIndex;
              return idx != null ? formatAxisLabel(rawLabels[idx], granularity) : '';
            },
            label: (ctx) =>
              `${ctx.dataset.label}: ${formatMetricValue(ctx.parsed.y, displayMode)}`,
          },
        },
      },
      scales: {
        x: {
          grid: { display: false },
          border: { color: CHART_COLORS.grid },
          ticks: {
            color: CHART_COLORS.textSub,
            font: { size: 11 },
            autoSkip: false,
            maxRotation: 0,
            callback: buildXAxisTickCallback(rawLabels, granularity),
          },
        },
        y: {
          beginAtZero: true,
          grid: { color: CHART_COLORS.grid },
          border: { display: false },
          ticks: {
            color: CHART_COLORS.textSub,
            font: { size: 11 },
            callback: (val) => formatYAxisTick(val, displayMode),
          },
        },
      },
    }),
    [rawLabels, granularity, displayMode, showLabels]
  );

  const plugins = useMemo(
    () => [createLineValuePlugin(showLabels, displayMode)],
    [showLabels, displayMode]
  );

  const chartBody = loading ? (
    <div className="chart-skeleton skeleton" />
  ) : !hasData ? (
    <div className="chart-empty">該当するデータがありません</div>
  ) : (
    <div className={expanded ? 'chart-canvas-expanded' : 'chart-canvas-wrap'}>
      <Line
        key={`sales-trend-${displayMode}-${granularity}-${rawLabels.length}-${expanded ? 'xl' : 'md'}`}
        data={data}
        options={options}
        plugins={plugins}
      />
    </div>
  );

  if (expanded) {
    return chartBody;
  }

  return (
    <section className="chart-card">
      <div className="chart-card-header">
        <h2 className="chart-card-title">{title}</h2>
        <button
          type="button"
          className="chart-expand-btn"
          onClick={() => onExpand?.('SALES_TREND')}
          aria-label={`${title}を拡大表示`}
          title="拡大表示"
        >
          ⤢
        </button>
      </div>
      <div className="chart-card-body">{chartBody}</div>
    </section>
  );
}
