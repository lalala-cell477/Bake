import { useMemo, useState } from 'react';
import {
  diffDaysInclusive,
  formatShortDateJa,
  parseIsoDate,
  toIsoDate,
} from './chartUtils';

const WEEKDAY_HEADERS = ['日', '月', '火', '水', '木', '金', '土'];

export default function CalendarPopover({
  initialFrom,
  initialTo,
  serverTodayIso,
  onApply,
  onCancel,
}) {
  const todayDate = useMemo(() => parseIsoDate(serverTodayIso), [serverTodayIso]);
  const initialFocus = useMemo(() => parseIsoDate(initialTo || serverTodayIso), [initialTo, serverTodayIso]);

  const [viewYear, setViewYear] = useState(initialFocus.getFullYear());
  const [viewMonth, setViewMonth] = useState(initialFocus.getMonth());
  const [startIso, setStartIso] = useState(initialFrom || serverTodayIso);
  const [endIso, setEndIso] = useState(initialTo || serverTodayIso);
  const [selectingEnd, setSelectingEnd] = useState(false);

  const daysGrid = useMemo(() => {
    const firstDay = new Date(viewYear, viewMonth, 1);
    const startWeekday = firstDay.getDay();
    const daysInMonth = new Date(viewYear, viewMonth + 1, 0).getDate();

    const cells = [];
    for (let i = 0; i < startWeekday; i++) {
      cells.push(null);
    }
    for (let d = 1; d <= daysInMonth; d++) {
      const iso = toIsoDate(new Date(viewYear, viewMonth, d));
      cells.push({
        day: d,
        iso,
        isFuture: iso > serverTodayIso,
      });
    }
    return cells;
  }, [viewYear, viewMonth, serverTodayIso]);

  const canGoNextMonth =
    viewYear < todayDate.getFullYear() ||
    (viewYear === todayDate.getFullYear() && viewMonth < todayDate.getMonth());

  const handlePrevMonth = () => {
    if (viewMonth === 0) {
      setViewYear((y) => y - 1);
      setViewMonth(11);
    } else {
      setViewMonth((m) => m - 1);
    }
  };

  const handleNextMonth = () => {
    if (!canGoNextMonth) return;
    if (viewMonth === 11) {
      setViewYear((y) => y + 1);
      setViewMonth(0);
    } else {
      setViewMonth((m) => m + 1);
    }
  };

  const handleSelectDay = (iso) => {
    if (iso > serverTodayIso) return;
    if (!selectingEnd) {
      setStartIso(iso);
      setEndIso(iso);
      setSelectingEnd(true);
    } else {
      if (iso < startIso) {
        setEndIso(startIso);
        setStartIso(iso);
      } else {
        setEndIso(iso);
      }
      setSelectingEnd(false);
    }
  };

  const rangeDays = startIso && endIso ? diffDaysInclusive(startIso, endIso) : 0;
  const validationError =
    rangeDays > 31
      ? '集計期間は最大31日間まで指定できます。'
      : rangeDays < 1
        ? '開始日と終了日を選択してください。'
        : '';

  return (
    <div className="calendar-popover" role="dialog" aria-label="期間を指定">
      <div className="calendar-header">
        <button
          type="button"
          className="calendar-nav-btn"
          onClick={handlePrevMonth}
          aria-label="前の月"
          title="前の月"
        >
          ‹
        </button>
        <div className="calendar-month-label tabular-nums">
          {viewYear}年 {viewMonth + 1}月
        </div>
        <button
          type="button"
          className="calendar-nav-btn"
          onClick={handleNextMonth}
          disabled={!canGoNextMonth}
          aria-label="次の月"
          title="次の月"
        >
          ›
        </button>
      </div>

      <div className="calendar-weekdays">
        {WEEKDAY_HEADERS.map((w) => (
          <span key={w} className="calendar-weekday">
            {w}
          </span>
        ))}
      </div>

      <div className="calendar-grid">
        {daysGrid.map((cell, idx) => {
          if (!cell) {
            return <span key={`empty-${idx}`} className="calendar-cell-empty" />;
          }
          const isStart = cell.iso === startIso;
          const isEnd = cell.iso === endIso;
          const isInRange = startIso && endIso && cell.iso > startIso && cell.iso < endIso;
          const isToday = cell.iso === serverTodayIso;

          const classNames = [
            'calendar-day-btn',
            'tabular-nums',
            isStart || isEnd ? 'is-edge' : '',
            isInRange ? 'is-in-range' : '',
            isToday ? 'is-today' : '',
          ]
            .filter(Boolean)
            .join(' ');

          return (
            <button
              key={cell.iso}
              type="button"
              className={classNames}
              disabled={cell.isFuture}
              onClick={() => handleSelectDay(cell.iso)}
              aria-pressed={isStart || isEnd}
            >
              {cell.day}
            </button>
          );
        })}
      </div>

      <div className="calendar-selection-summary tabular-nums">
        <span>
          選択期間：
          {startIso === endIso
            ? formatShortDateJa(startIso)
            : `${formatShortDateJa(startIso)} 〜 ${formatShortDateJa(endIso)}`}
          （{rangeDays}日間）
        </span>
      </div>

      {validationError && (
        <div className="calendar-error" role="alert">
          {validationError}
        </div>
      )}

      <div className="calendar-footer">
        <button type="button" className="btn btn-secondary btn-sm" onClick={onCancel}>
          キャンセル
        </button>
        <button
          type="button"
          className="btn btn-primary btn-sm"
          disabled={Boolean(validationError)}
          onClick={() => onApply(startIso, endIso)}
        >
          適用
        </button>
      </div>
    </div>
  );
}
