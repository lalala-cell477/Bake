import { useEffect, useRef, useState } from 'react';
import CalendarPopover from './CalendarPopover';
import { addDaysIso, formatPeriodLabel } from './chartUtils';

const PERIOD_PRESETS = [
  { key: 'TODAY', label: '今日' },
  { key: 'LAST_7_DAYS', label: '過去7日間' },
  { key: 'LAST_30_DAYS', label: '過去30日間' },
  { key: 'CUSTOM', label: '期間を指定…' },
];

export default function FilterBar({
  from,
  to,
  presetKey,
  displayMode,
  productType,
  serverTodayIso,
  isRefreshing,
  onSelectPeriod,
  onChangeDisplayMode,
  onChangeProductType,
  onRefresh,
  onCalendarOpenChange,
}) {
  const [menuOpen, setMenuOpen] = useState(false);
  const [calendarOpen, setCalendarOpen] = useState(false);
  const dropdownRef = useRef(null);

  useEffect(() => {
    onCalendarOpenChange?.(calendarOpen);
  }, [calendarOpen, onCalendarOpenChange]);

  useEffect(() => {
    if (!menuOpen && !calendarOpen) return undefined;
    const handleOutsideClick = (e) => {
      if (dropdownRef.current && !dropdownRef.current.contains(e.target)) {
        setMenuOpen(false);
        setCalendarOpen(false);
      }
    };
    const handleEsc = (e) => {
      if (e.key === 'Escape') {
        setMenuOpen(false);
        setCalendarOpen(false);
      }
    };
    document.addEventListener('mousedown', handleOutsideClick);
    window.addEventListener('keydown', handleEsc);
    return () => {
      document.removeEventListener('mousedown', handleOutsideClick);
      window.removeEventListener('keydown', handleEsc);
    };
  }, [menuOpen, calendarOpen]);

  const handleTogglePeriod = () => {
    if (calendarOpen) {
      setCalendarOpen(false);
      setMenuOpen(false);
    } else {
      setMenuOpen((prev) => !prev);
    }
  };

  const handlePresetClick = (key) => {
    if (key === 'CUSTOM') {
      setMenuOpen(false);
      setCalendarOpen(true);
      return;
    }
    let nextFrom = serverTodayIso;
    const nextTo = serverTodayIso;
    if (key === 'LAST_7_DAYS') {
      nextFrom = addDaysIso(serverTodayIso, -6);
    } else if (key === 'LAST_30_DAYS') {
      nextFrom = addDaysIso(serverTodayIso, -29);
    }
    setMenuOpen(false);
    setCalendarOpen(false);
    onSelectPeriod({ from: nextFrom, to: nextTo, presetKey: key });
  };

  const handleCalendarApply = (nextFrom, nextTo) => {
    setCalendarOpen(false);
    setMenuOpen(false);
    onSelectPeriod({ from: nextFrom, to: nextTo, presetKey: 'CUSTOM' });
  };

  return (
    <div className="dashboard-toolbar">
      <h1 className="dashboard-title">売上ダッシュボード</h1>

      <div className="dashboard-filters">
        <div className="filter-group" ref={dropdownRef}>
          <span className="filter-label">期間</span>
          <div className="period-dropdown-wrap">
            <button
              type="button"
              className="period-trigger-btn tabular-nums"
              onClick={handleTogglePeriod}
              aria-haspopup="menu"
              aria-expanded={menuOpen || calendarOpen}
            >
              <span aria-hidden="true">📅</span>
              <span>{formatPeriodLabel(from, to)}</span>
              <span className="period-chevron" aria-hidden="true">⌄</span>
            </button>

            {menuOpen && (
              <div className="period-menu" role="menu">
                {PERIOD_PRESETS.map((item) => (
                  <button
                    key={item.key}
                    type="button"
                    role="menuitem"
                    className={`period-menu-item ${presetKey === item.key ? 'is-active' : ''}`}
                    onClick={() => handlePresetClick(item.key)}
                  >
                    {item.label}
                  </button>
                ))}
              </div>
            )}

            {calendarOpen && (
              <CalendarPopover
                initialFrom={from}
                initialTo={to}
                serverTodayIso={serverTodayIso}
                onApply={handleCalendarApply}
                onCancel={() => setCalendarOpen(false)}
              />
            )}
          </div>
        </div>

        <div className="filter-group">
          <span className="filter-label">表示</span>
          <div className="segmented-control" role="group" aria-label="表示切替">
            <button
              type="button"
              className={`segment-btn ${displayMode === 'AMOUNT' ? 'is-active' : ''}`}
              onClick={() => onChangeDisplayMode('AMOUNT')}
              aria-pressed={displayMode === 'AMOUNT'}
            >
              売上
            </button>
            <button
              type="button"
              className={`segment-btn ${displayMode === 'QUANTITY' ? 'is-active' : ''}`}
              onClick={() => onChangeDisplayMode('QUANTITY')}
              aria-pressed={displayMode === 'QUANTITY'}
            >
              個数
            </button>
          </div>
        </div>

        <div className="filter-group">
          <span className="filter-label">商品区分</span>
          <div className="segmented-control" role="group" aria-label="商品区分">
            <button
              type="button"
              className={`segment-btn ${productType === 'ALL' ? 'is-active' : ''}`}
              onClick={() => onChangeProductType('ALL')}
              aria-pressed={productType === 'ALL'}
            >
              すべて
            </button>
            <button
              type="button"
              className={`segment-btn ${productType === 'BREAD' ? 'is-active' : ''}`}
              onClick={() => onChangeProductType('BREAD')}
              aria-pressed={productType === 'BREAD'}
            >
              パン
            </button>
            <button
              type="button"
              className={`segment-btn ${productType === 'DRINK' ? 'is-active' : ''}`}
              onClick={() => onChangeProductType('DRINK')}
              aria-pressed={productType === 'DRINK'}
            >
              ドリンク
            </button>
          </div>
        </div>

        <button
          type="button"
          className={`dashboard-refresh-btn ${isRefreshing ? 'is-spinning' : ''}`}
          onClick={onRefresh}
          disabled={isRefreshing}
          aria-label="再読み込み"
          title="再読み込み"
        >
          ↻
        </button>
      </div>
    </div>
  );
}
