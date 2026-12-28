import { useEffect, useMemo, useRef, useState } from 'react';
import { Line } from 'react-chartjs-2';
import {
  buildXAxisTickCallback,
  CHART_COLORS,
  formatAxisLabel,
  formatMetricValue,
  formatYAxisTick,
} from './chartUtils';

const MAX_SELECTED_PRODUCTS = 5;

export default function ProductTrendChart({
  granularity,
  labels,
  productSeries,
  allProducts,
  displayMode,
  loading,
  expanded = false,
  onRemoveProduct,
  onAddProduct,
  onExpand,
}) {
  const [pickerOpen, setPickerOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const pickerRef = useRef(null);
  const searchInputRef = useRef(null);

  const rawLabels = labels || [];
  const activeSeries = productSeries || [];
  const selectedIds = useMemo(
    () => new Set(activeSeries.map((s) => s.productId)),
    [activeSeries]
  );
  const isMaxReached = activeSeries.length >= MAX_SELECTED_PRODUCTS;

  useEffect(() => {
    if (!pickerOpen) return undefined;
    searchInputRef.current?.focus();
    const handleOutside = (e) => {
      if (pickerRef.current && !pickerRef.current.contains(e.target)) {
        setPickerOpen(false);
      }
    };
    const handleEsc = (e) => {
      if (e.key === 'Escape') {
        setPickerOpen(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    window.addEventListener('keydown', handleEsc);
    return () => {
      document.removeEventListener('mousedown', handleOutside);
      window.removeEventListener('keydown', handleEsc);
    };
  }, [pickerOpen]);

  const filteredCandidates = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return (allProducts || []).filter((item) => {
      if (selectedIds.has(item.productId)) return false;
      if (!q) return true;
      const name = (item.productName || '').toLowerCase();
      const kana = (item.productNameKana || '').toLowerCase();
      return name.includes(q) || kana.includes(q);
    });
  }, [allProducts, selectedIds, searchQuery]);

  const data = useMemo(
    () => ({
      labels: rawLabels,
      datasets: activeSeries.map((item, idx) => {
        const color = CHART_COLORS.series[idx % CHART_COLORS.series.length];
        const values =
          displayMode === 'QUANTITY' ? item.quantities || [] : item.salesAmounts || [];
        return {
          label: item.productName,
          data: values,
          borderColor: color,
          backgroundColor: color,
          fill: false,
          tension: 0.25,
          borderWidth: 2.2,
          pointRadius: rawLabels.length <= 14 ? 3.5 : 2,
          pointHoverRadius: 5.5,
        };
      }),
    }),
    [rawLabels, activeSeries, displayMode]
  );

  const options = useMemo(
    () => ({
      responsive: true,
      maintainAspectRatio: false,
      layout: {
        padding: { top: 10, right: 12, left: 4, bottom: 0 },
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
    [rawLabels, granularity, displayMode]
  );

  const handlePickProduct = (productId) => {
    setPickerOpen(false);
    setSearchQuery('');
    onAddProduct?.(productId);
  };

  const chipBar = (
    <div className="product-chip-bar">
      {activeSeries.map((item, idx) => {
        const color = CHART_COLORS.series[idx % CHART_COLORS.series.length];
        return (
          <span key={item.productId} className="product-series-chip">
            <span className="kpi-dot" style={{ backgroundColor: color }} />
            <span className="product-series-chip-name">{item.productName}</span>
            {!expanded && (
              <button
                type="button"
                className="product-series-chip-remove"
                onClick={() => onRemoveProduct?.(item.productId)}
                aria-label={`${item.productName}をグラフから削除`}
                title="削除"
              >
                ×
              </button>
            )}
          </span>
        );
      })}

      {!expanded && (
        <div className="product-picker-wrap" ref={pickerRef}>
          <button
            type="button"
            className="add-product-chip-btn"
            disabled={isMaxReached || loading}
            onClick={() => setPickerOpen((prev) => !prev)}
            aria-expanded={pickerOpen}
          >
            ＋ 商品を追加
          </button>

          {pickerOpen && (
            <div className="product-picker-popover" role="dialog" aria-label="商品を追加">
              <div className="product-picker-search-wrap">
                <label htmlFor="dashboard-product-search" className="sr-only">
                  商品名またはかなで検索
                </label>
                <input
                  id="dashboard-product-search"
                  ref={searchInputRef}
                  type="text"
                  className="product-picker-search"
                  placeholder="商品名・かなで検索…"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                />
              </div>
              <div className="product-picker-list">
                {filteredCandidates.length === 0 ? (
                  <div className="product-picker-empty">該当する商品がありません</div>
                ) : (
                  filteredCandidates.map((item) => (
                    <button
                      key={item.productId}
                      type="button"
                      className="product-picker-item"
                      onClick={() => handlePickProduct(item.productId)}
                    >
                      <span className="product-picker-item-main">
                        <span className="product-picker-item-name">{item.productName}</span>
                        <span className="product-picker-item-cat">{item.categoryName}</span>
                      </span>
                      <span className="product-picker-item-val tabular-nums">
                        {formatMetricValue(
                          displayMode === 'QUANTITY' ? item.quantity : item.salesAmount,
                          displayMode
                        )}
                      </span>
                    </button>
                  ))
                )}
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );

  const chartBody = loading ? (
    <div className="chart-skeleton skeleton" />
  ) : activeSeries.length === 0 ? (
    <div className="chart-empty">商品を追加してください</div>
  ) : (
    <div className={expanded ? 'chart-canvas-expanded' : 'chart-canvas-wrap'}>
      <Line
        key={`product-trend-${displayMode}-${granularity}-${rawLabels.length}-${activeSeries.map((s) => s.productId).join('-')}-${expanded ? 'xl' : 'md'}`}
        data={data}
        options={options}
      />
    </div>
  );

  if (expanded) {
    return (
      <div className="expanded-chart-container">
        <div className="expanded-chart-toolbar">{chipBar}</div>
        {chartBody}
      </div>
    );
  }

  return (
    <section className="chart-card">
      <div className="chart-card-header chart-card-header-wrap">
        <div className="chart-card-title-row">
          <h2 className="chart-card-title">商品別推移</h2>
          <button
            type="button"
            className="chart-expand-btn"
            onClick={() => onExpand?.('PRODUCT_TREND')}
            aria-label="商品別推移を拡大表示"
            title="拡大表示"
          >
            ⤢
          </button>
        </div>
        {chipBar}
      </div>
      <div className="chart-card-body">{chartBody}</div>
    </section>
  );
}
