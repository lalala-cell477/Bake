import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import Toast from '../../components/common/Toast';
import { useServerTime } from '../../context/ServerTimeContext';
import { usePolling } from '../../hooks/usePolling';
import { getDashboardProducts, getDashboardSummary } from '../../services/dashboardApi';
import { ERROR_MESSAGES } from '../../utils/constants';
import ChartExpandModal from './components/ChartExpandModal';
import { addDaysIso, toIsoDate } from './components/chartUtils';
import DiningTypeChart from './components/DiningTypeChart';
import FilterBar from './components/FilterBar';
import KpiCards from './components/KpiCards';
import ProductRankingChart from './components/ProductRankingChart';
import ProductSalesModal from './components/ProductSalesModal';
import ProductTrendChart from './components/ProductTrendChart';
import SalesTrendChart from './components/SalesTrendChart';
import './DashboardPage.css';

const POLLING_INTERVAL_MS = 60000;

export default function DashboardPage() {
  const { serverNow } = useServerTime();
  const serverTodayIso = useMemo(() => toIsoDate(serverNow), [serverNow]);

  const [period, setPeriod] = useState(() => ({
    from: addDaysIso(toIsoDate(serverNow), -6),
    to: toIsoDate(serverNow),
    presetKey: 'LAST_7_DAYS',
  }));
  const [displayMode, setDisplayMode] = useState('AMOUNT');
  const [productType, setProductType] = useState('ALL');

  const [summaryData, setSummaryData] = useState(null);
  const [productsData, setProductsData] = useState(null);
  const [selectedProductIds, setSelectedProductIds] = useState(null);

  const [summaryLoading, setSummaryLoading] = useState(true);
  const [productsLoading, setProductsLoading] = useState(true);
  const [isRefreshing, setIsRefreshing] = useState(false);

  const [isCalendarOpen, setIsCalendarOpen] = useState(false);
  const [isPop08Open, setIsPop08Open] = useState(false);
  const [expandedChart, setExpandedChart] = useState(null);
  const [isTabHidden, setIsTabHidden] = useState(() =>
    typeof document !== 'undefined' ? document.hidden : false
  );
  const [toast, setToast] = useState({ message: '', type: 'error' });

  const abortRef = useRef(null);
  const selectedIdsRef = useRef(selectedProductIds);
  selectedIdsRef.current = selectedProductIds;

  useEffect(() => {
    const onVisibilityChange = () => {
      setIsTabHidden(document.hidden);
    };
    document.addEventListener('visibilitychange', onVisibilityChange);
    return () => document.removeEventListener('visibilitychange', onVisibilityChange);
  }, []);

  const showErrorToast = useCallback((message) => {
    setToast({
      message: message || ERROR_MESSAGES.NETWORK_ERROR,
      type: 'error',
    });
  }, []);

  const handleCloseToast = useCallback(() => {
    setToast({ message: '', type: 'error' });
  }, []);

  const fetchDashboardData = useCallback(
    async ({
      from,
      to,
      type,
      sort,
      preserveChips = false,
      silent = false,
      summaryOnlySkip = false,
    }) => {
      if (abortRef.current) {
        abortRef.current.abort();
      }
      const controller = new AbortController();
      abortRef.current = controller;

      if (!silent) {
        if (!summaryOnlySkip) {
          setSummaryLoading(true);
        }
        setProductsLoading(true);
      }

      const currentChips = preserveChips ? selectedIdsRef.current : null;
      const shouldRequestSeries = currentChips === null || currentChips.length > 0;
      const explicitProductIds =
        preserveChips && Array.isArray(currentChips) && currentChips.length > 0
          ? currentChips
          : undefined;

      try {
        const tasks = [];
        if (!summaryOnlySkip) {
          tasks.push(
            getDashboardSummary({ from, to, productType: type }, controller.signal)
          );
        } else {
          tasks.push(Promise.resolve(null));
        }

        tasks.push(
          getDashboardProducts(
            {
              from,
              to,
              productType: type,
              sort,
              productIds: explicitProductIds,
              withSeries: shouldRequestSeries,
            },
            controller.signal
          )
        );

        const [summaryRes, productsRes] = await Promise.all(tasks);
        if (controller.signal.aborted) return;

        if (summaryRes) {
          setSummaryData(summaryRes);
        }
        if (productsRes) {
          const finalProductsRes =
            preserveChips && Array.isArray(currentChips) && currentChips.length === 0
              ? { ...productsRes, series: [] }
              : productsRes;
          setProductsData(finalProductsRes);
          if (!preserveChips) {
            setSelectedProductIds((finalProductsRes.series || []).map((s) => s.productId));
          }
        }
      } catch (err) {
        if (
          controller.signal.aborted ||
          err?.name === 'CanceledError' ||
          err?.code === 'ERR_CANCELED'
        ) {
          return;
        }
        showErrorToast(err?.message);
      } finally {
        if (!controller.signal.aborted) {
          if (!silent) {
            setSummaryLoading(false);
            setProductsLoading(false);
          }
          setIsRefreshing(false);
        }
      }
    },
    [showErrorToast]
  );

  // Initial load and filter changes (period or productType -> reset chips & reload both)
  const isFirstMountRef = useRef(true);
  useEffect(() => {
    isFirstMountRef.current = false;
    fetchDashboardData({
      from: period.from,
      to: period.to,
      type: productType,
      sort: displayMode,
      preserveChips: false,
      silent: false,
      summaryOnlySkip: false,
    });
    return () => {
      abortRef.current?.abort();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [period.from, period.to, productType]);

  // Changing displayMode (売上 <-> 個数): KPI stays unchanged; reload API-13 & reset Top 3
  const handleChangeDisplayMode = useCallback(
    (nextMode) => {
      if (nextMode === displayMode) return;
      setDisplayMode(nextMode);
      fetchDashboardData({
        from: period.from,
        to: period.to,
        type: productType,
        sort: nextMode,
        preserveChips: false,
        silent: false,
        summaryOnlySkip: true,
      });
    },
    [displayMode, period.from, period.to, productType, fetchDashboardData]
  );

  const handleSelectPeriod = useCallback((nextPeriod) => {
    setPeriod(nextPeriod);
  }, []);

  const handleChangeProductType = useCallback((nextType) => {
    setProductType(nextType);
  }, []);

  // Manual refresh: keep selected chips, do not flash skeleton
  const handleManualRefresh = useCallback(() => {
    setIsRefreshing(true);
    fetchDashboardData({
      from: period.from,
      to: period.to,
      type: productType,
      sort: displayMode,
      preserveChips: true,
      silent: true,
      summaryOnlySkip: false,
    });
  }, [period.from, period.to, productType, displayMode, fetchDashboardData]);

  // Remove chip client-side (no API call)
  const handleRemoveProductChip = useCallback((productId) => {
    setSelectedProductIds((prev) => {
      const next = (prev || []).filter((id) => id !== productId);
      return next;
    });
    setProductsData((prev) => {
      if (!prev) return prev;
      return {
        ...prev,
        series: (prev.series || []).filter((s) => s.productId !== productId),
      };
    });
  }, []);

  // Add product chip from search dropdown -> fetch API-13 with updated productIds
  const handleAddProductChip = useCallback(
    async (productId) => {
      const current = selectedIdsRef.current || [];
      if (current.includes(productId) || current.length >= 5) return;
      const nextIds = [...current, productId];
      setSelectedProductIds(nextIds);

      try {
        const res = await getDashboardProducts({
          from: period.from,
          to: period.to,
          productType,
          sort: displayMode,
          productIds: nextIds,
          withSeries: true,
        });
        if (res) {
          setProductsData(res);
        }
      } catch (err) {
        if (err?.name === 'CanceledError' || err?.code === 'ERR_CANCELED') return;
        setSelectedProductIds(current);
        showErrorToast(err?.message);
      }
    },
    [period.from, period.to, productType, displayMode, showErrorToast]
  );

  // Background polling (60s): only when range includes serverToday and no popup/calendar/hidden tab
  const includesServerToday = period.from <= serverTodayIso && period.to >= serverTodayIso;
  const pollingPaused =
    !includesServerToday ||
    isCalendarOpen ||
    isPop08Open ||
    Boolean(expandedChart) ||
    isTabHidden;

  const handleBackgroundPoll = useCallback(() => {
    fetchDashboardData({
      from: period.from,
      to: period.to,
      type: productType,
      sort: displayMode,
      preserveChips: true,
      silent: true,
      summaryOnlySkip: false,
    });
  }, [period.from, period.to, productType, displayMode, fetchDashboardData]);

  usePolling(handleBackgroundPoll, POLLING_INTERVAL_MS, pollingPaused);

  return (
    <div className="dashboard-page">
      <FilterBar
        from={period.from}
        to={period.to}
        presetKey={period.presetKey}
        displayMode={displayMode}
        productType={productType}
        serverTodayIso={serverTodayIso}
        isRefreshing={isRefreshing}
        onSelectPeriod={handleSelectPeriod}
        onChangeDisplayMode={handleChangeDisplayMode}
        onChangeProductType={handleChangeProductType}
        onRefresh={handleManualRefresh}
        onCalendarOpenChange={setIsCalendarOpen}
      />

      <KpiCards kpi={summaryData?.kpi} loading={summaryLoading} />

      <div className="dashboard-charts-grid">
        <SalesTrendChart
          granularity={summaryData?.granularity || 'DAY'}
          series={summaryData?.series || []}
          displayMode={displayMode}
          loading={summaryLoading}
          onExpand={setExpandedChart}
        />

        <DiningTypeChart
          granularity={summaryData?.granularity || 'DAY'}
          series={summaryData?.series || []}
          displayMode={displayMode}
          loading={summaryLoading}
          onExpand={setExpandedChart}
        />

        <ProductTrendChart
          granularity={productsData?.granularity || summaryData?.granularity || 'DAY'}
          labels={productsData?.labels || []}
          productSeries={productsData?.series || []}
          allProducts={productsData?.ranking || []}
          displayMode={displayMode}
          loading={productsLoading}
          onRemoveProduct={handleRemoveProductChip}
          onAddProduct={handleAddProductChip}
          onExpand={setExpandedChart}
        />

        <ProductRankingChart
          ranking={productsData?.ranking || []}
          displayMode={displayMode}
          loading={productsLoading}
          onOpenAllProducts={() => setIsPop08Open(true)}
        />
      </div>

      <ProductSalesModal
        open={isPop08Open}
        from={period.from}
        to={period.to}
        productType={productType}
        displayMode={displayMode}
        onClose={() => setIsPop08Open(false)}
        onError={showErrorToast}
      />

      <ChartExpandModal
        chartType={expandedChart}
        from={period.from}
        to={period.to}
        productType={productType}
        displayMode={displayMode}
        summaryData={summaryData}
        productsData={productsData}
        onClose={() => setExpandedChart(null)}
      />

      <Toast
        message={toast.message}
        type={toast.type}
        onClose={handleCloseToast}
      />
    </div>
  );
}
