import { useEffect, useMemo, useState } from 'react';
import Modal from '../../../components/common/Modal';
import { getDashboardProducts } from '../../../services/dashboardApi';
import { formatYen } from '../../../utils/format';
import { formatPeriodLabel } from './chartUtils';

const PRODUCT_TYPE_LABELS = {
  ALL: 'すべて',
  BREAD: 'パン',
  DRINK: 'ドリンク',
};

export default function ProductSalesModal({
  open,
  from,
  to,
  productType,
  displayMode,
  onClose,
  onError,
}) {
  const [sortBy, setSortBy] = useState(displayMode === 'QUANTITY' ? 'QUANTITY' : 'AMOUNT');
  const [sortDir, setSortDir] = useState('DESC');
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (open) {
      setSortBy(displayMode === 'QUANTITY' ? 'QUANTITY' : 'AMOUNT');
      setSortDir('DESC');
    }
  }, [open, displayMode]);

  useEffect(() => {
    if (!open || !from || !to) return undefined;
    const controller = new AbortController();
    setLoading(true);
    getDashboardProducts(
      {
        from,
        to,
        productType,
        sort: sortBy,
        withSeries: false,
      },
      controller.signal
    )
      .then((res) => {
        setItems(res?.ranking || []);
      })
      .catch((err) => {
        if (
          controller.signal.aborted ||
          err?.name === 'CanceledError' ||
          err?.code === 'ERR_CANCELED'
        ) {
          return;
        }
        onError?.(err?.message || '通信エラーが発生しました。もう一度お試しください。');
      })
      .finally(() => {
        setLoading(false);
      });

    return () => controller.abort();
  }, [open, from, to, productType, sortBy, onError]);

  const handleToggleSort = (column) => {
    if (sortBy === column) {
      setSortDir((prev) => (prev === 'DESC' ? 'ASC' : 'DESC'));
    } else {
      setSortBy(column);
      setSortDir('DESC');
    }
  };

  const displayedItems = useMemo(() => {
    const copy = [...items];
    copy.sort((a, b) => {
      const primaryA = sortBy === 'QUANTITY' ? a.quantity : a.salesAmount;
      const primaryB = sortBy === 'QUANTITY' ? b.quantity : b.salesAmount;
      const secondaryA = sortBy === 'QUANTITY' ? a.salesAmount : a.quantity;
      const secondaryB = sortBy === 'QUANTITY' ? b.salesAmount : b.quantity;

      const cmpPrimary = sortDir === 'DESC' ? primaryB - primaryA : primaryA - primaryB;
      if (cmpPrimary !== 0) return cmpPrimary;
      const cmpSecondary = sortDir === 'DESC' ? secondaryB - secondaryA : secondaryA - secondaryB;
      if (cmpSecondary !== 0) return cmpSecondary;
      return (a.productId || 0) - (b.productId || 0);
    });
    return copy;
  }, [items, sortBy, sortDir]);

  const renderSortChevron = (column) => {
    const active = sortBy === column;
    return (
      <span className={`sort-chevrons ${active ? 'is-active' : ''}`} aria-hidden="true">
        <span className={active && sortDir === 'ASC' ? 'is-selected' : ''}>▲</span>
        <span className={active && sortDir === 'DESC' ? 'is-selected' : ''}>▼</span>
      </span>
    );
  };

  return (
    <Modal
      open={open}
      size="l"
      title="商品別売上一覧"
      onClose={onClose}
      footer={
        <button type="button" className="btn btn-secondary" onClick={onClose}>
          閉じる
        </button>
      }
    >
      <div className="pop08-meta">
        <span className="pop08-meta-chip tabular-nums">
          期間：{formatPeriodLabel(from, to)}
        </span>
        <span className="pop08-meta-chip">
          商品区分：{PRODUCT_TYPE_LABELS[productType] || 'すべて'}
        </span>
        <span className="pop08-meta-count tabular-nums">
          全 {displayedItems.length} 商品
        </span>
      </div>

      {loading ? (
        <div className="pop08-skeleton-wrap">
          <div className="skeleton skeleton-row" />
          <div className="skeleton skeleton-row" />
          <div className="skeleton skeleton-row" />
          <div className="skeleton skeleton-row" />
        </div>
      ) : displayedItems.length === 0 ? (
        <div className="chart-empty">該当するデータがありません</div>
      ) : (
        <div className="pop08-table-wrap">
          <table className="pop08-table">
            <thead>
              <tr>
                <th className="col-rank">順位</th>
                <th className="col-name">商品名</th>
                <th className="col-cat">カテゴリ</th>
                <th className="col-num">
                  <button
                    type="button"
                    className="sort-header-btn"
                    onClick={() => handleToggleSort('QUANTITY')}
                  >
                    <span>販売個数</span>
                    {renderSortChevron('QUANTITY')}
                  </button>
                </th>
                <th className="col-num">
                  <button
                    type="button"
                    className="sort-header-btn"
                    onClick={() => handleToggleSort('AMOUNT')}
                  >
                    <span>売上（税込）</span>
                    {renderSortChevron('AMOUNT')}
                  </button>
                </th>
              </tr>
            </thead>
            <tbody>
              {displayedItems.map((row, idx) => (
                <tr key={row.productId} className={row.quantity === 0 ? 'is-zero-row' : ''}>
                  <td className="col-rank tabular-nums">{idx + 1}</td>
                  <td className="col-name">{row.productName}</td>
                  <td className="col-cat">{row.categoryName}</td>
                  <td className="col-num tabular-nums">
                    {Number(row.quantity || 0).toLocaleString('ja-JP')}個
                  </td>
                  <td className="col-num tabular-nums">{formatYen(row.salesAmount)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </Modal>
  );
}
