import { useMemo } from 'react';
import { Bar } from 'react-chartjs-2';
import {
  buildXAxisTickCallback,
  CHART_COLORS,
  createStackedTotalPlugin,
  formatAxisLabel,
  formatMetricValue,
  formatYAxisTick,
  shouldShowPointLabels,
} from './chartUtils';

export default function DiningTypeChart({
  granularity,
  series,
  displayMode,
  loading,
  expanded = false,
  onExpand,
}) {
  const points = series || [];
  const rawLabels = useMemo(() => points.map((p) => p.label), [points]);
  const eatInValues = useMemo(
    () => points.map((p) => (displayMode === 'QUANTITY' ? p.eatInQuantity : p.eatInAmount)),
    [points, displayMode]
  );
  const takeOutValues = useMemo(
    () => points.map((p) => (displayMode === 'QUANTITY' ? p.takeOutQuantity : p.takeOutAmount)),
    [points, displayMode]
  );
  const hasData = useMemo(
    () => eatInValues.some((v) => v > 0) || takeOutValues.some((v) => v > 0),
    [eatInValues, takeOutValues]
  );
  const showLabels = shouldShowPointLabels(points.length);

  const data = useMemo(
    () => ({
      labels: rawLabels,
      datasets: [
        {
          label: 'イートイン',
          data: eatInValues,
          backgroundColor: CHART_COLORS.eatIn,
          borderRadius: { topLeft: 0, topRight: 0, bottomLeft: 4, bottomRight: 4 },
          maxBarThickness: expanded ? 48 : 34,
          stack: 'dining',
        },
        {
          label: 'テイクアウト',
          data: takeOutValues,
          backgroundColor: CHART_COLORS.takeOut,
          borderRadius: { topLeft: 4, topRight: 4, bottomLeft: 0, bottomRight: 0 },
          maxBarThickness: expanded ? 48 : 34,
          stack: 'dining',
        },
      ],
    }),
    [rawLabels, eatInValues, takeOutValues, expanded]
  );

  const options = useMemo(
    () => ({
      responsive: true,
      maintainAspectRatio: false,
      layout: {
        padding: { top: showLabels ? 22 : 10, right: 8, left: 4, bottom: 0 },
      },
      interaction: {
        mode: 'nearest',
        intersect: true,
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
          stacked: true,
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
          stacked: true,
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
    () => [createStackedTotalPlugin(showLabels, displayMode)],
    [showLabels, displayMode]
  );

  const legendEl = (
    <div className="inline-legend">
      <span className="inline-legend-item">
        <span className="kpi-dot" style={{ backgroundColor: CHART_COLORS.eatIn }} />
        イートイン
      </span>
      <span className="inline-legend-item">
        <span className="kpi-dot" style={{ backgroundColor: CHART_COLORS.takeOut }} />
        テイクアウト
      </span>
    </div>
  );

  const chartBody = loading ? (
    <div className="chart-skeleton skeleton" />
  ) : !hasData ? (
    <div className="chart-empty">該当するデータがありません</div>
  ) : (
    <div className={expanded ? 'chart-canvas-expanded' : 'chart-canvas-wrap'}>
      <Bar
        key={`dining-type-${displayMode}-${granularity}-${rawLabels.length}-${expanded ? 'xl' : 'md'}`}
        data={data}
        options={options}
        plugins={plugins}
      />
    </div>
  );

  if (expanded) {
    return (
      <div className="expanded-chart-container">
        <div className="expanded-chart-toolbar">{legendEl}</div>
        {chartBody}
      </div>
    );
  }

  return (
    <section className="chart-card">
      <div className="chart-card-header">
        <h2 className="chart-card-title">イートイン・テイクアウト別</h2>
        <div className="chart-card-header-right">
          {legendEl}
          <button
            type="button"
            className="chart-expand-btn"
            onClick={() => onExpand?.('DINING_TYPE')}
            aria-label="イートイン・テイクアウト別を拡大表示"
            title="拡大表示"
          >
            ⤢
          </button>
        </div>
      </div>
      <div className="chart-card-body">{chartBody}</div>
    </section>
  );
}
