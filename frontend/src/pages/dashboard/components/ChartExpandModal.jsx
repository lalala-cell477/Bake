import Modal from '../../../components/common/Modal';
import DiningTypeChart from './DiningTypeChart';
import ProductTrendChart from './ProductTrendChart';
import SalesTrendChart from './SalesTrendChart';
import { formatPeriodLabel } from './chartUtils';

const PRODUCT_TYPE_LABELS = {
  ALL: 'すべて',
  BREAD: 'パン',
  DRINK: 'ドリンク',
};

export default function ChartExpandModal({
  chartType,
  from,
  to,
  productType,
  displayMode,
  summaryData,
  productsData,
  onClose,
}) {
  const open = Boolean(chartType);

  let title = 'グラフ拡大表示';
  if (chartType === 'SALES_TREND') {
    title = displayMode === 'QUANTITY' ? '販売個数推移' : '売上推移';
  } else if (chartType === 'DINING_TYPE') {
    title = 'イートイン・テイクアウト別';
  } else if (chartType === 'PRODUCT_TREND') {
    title = '商品別推移';
  }

  return (
    <Modal open={open} size="xl" title={title} onClose={onClose}>
      <div className="pop09-wrapper">
        <div className="pop08-meta">
          <span className="pop08-meta-chip tabular-nums">
            期間：{formatPeriodLabel(from, to)}
          </span>
          <span className="pop08-meta-chip">
            表示：{displayMode === 'QUANTITY' ? '個数' : '売上'}
          </span>
          <span className="pop08-meta-chip">
            商品区分：{PRODUCT_TYPE_LABELS[productType] || 'すべて'}
          </span>
        </div>

        <div className="pop09-chart-area">
          {chartType === 'SALES_TREND' && (
            <SalesTrendChart
              granularity={summaryData?.granularity || 'DAY'}
              series={summaryData?.series || []}
              displayMode={displayMode}
              loading={false}
              expanded
            />
          )}
          {chartType === 'DINING_TYPE' && (
            <DiningTypeChart
              granularity={summaryData?.granularity || 'DAY'}
              series={summaryData?.series || []}
              displayMode={displayMode}
              loading={false}
              expanded
            />
          )}
          {chartType === 'PRODUCT_TREND' && (
            <ProductTrendChart
              granularity={productsData?.granularity || summaryData?.granularity || 'DAY'}
              labels={productsData?.labels || []}
              productSeries={productsData?.series || []}
              allProducts={productsData?.ranking || []}
              displayMode={displayMode}
              loading={false}
              expanded
            />
          )}
        </div>
      </div>
    </Modal>
  );
}
