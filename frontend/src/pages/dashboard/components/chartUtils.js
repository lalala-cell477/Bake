import {
  Chart as ChartJS,
  CategoryScale,
  LinearScale,
  PointElement,
  LineElement,
  BarElement,
  Filler,
  Tooltip,
  Legend,
} from 'chart.js';
import { formatYen } from '../../../utils/format';

ChartJS.register(
  CategoryScale,
  LinearScale,
  PointElement,
  LineElement,
  BarElement,
  Filler,
  Tooltip,
  Legend
);

const WEEKDAYS_JA = ['日', '月', '火', '水', '木', '金', '土'];

export const CHART_COLORS = {
  main: '#8B5E34',
  mainFill: 'rgba(139, 94, 52, 0.14)',
  eatIn: '#8B5E34',
  takeOut: '#F4A867',
  cash: '#475569',
  card: '#94A3B8',
  grid: '#E7DFD3',
  textSub: '#6B6259',
  espresso: '#3B2A1E',
  series: ['#8B5E34', '#D4A373', '#2F6F73', '#C2410C', '#6B7280'],
};

export function toIsoDate(date) {
  const yyyy = date.getFullYear();
  const mm = String(date.getMonth() + 1).padStart(2, '0');
  const dd = String(date.getDate()).padStart(2, '0');
  return `${yyyy}-${mm}-${dd}`;
}

export function parseIsoDate(iso) {
  if (!iso) return new Date();
  const [y, m, d] = iso.split('-').map(Number);
  return new Date(y, m - 1, d);
}

export function addDaysIso(iso, deltaDays) {
  const date = parseIsoDate(iso);
  date.setDate(date.getDate() + deltaDays);
  return toIsoDate(date);
}

export function diffDaysInclusive(fromIso, toIso) {
  const start = parseIsoDate(fromIso);
  const end = parseIsoDate(toIso);
  const msPerDay = 24 * 60 * 60 * 1000;
  return Math.round((end.getTime() - start.getTime()) / msPerDay) + 1;
}

export function formatShortDateJa(iso) {
  const date = parseIsoDate(iso);
  const mm = String(date.getMonth() + 1).padStart(2, '0');
  const dd = String(date.getDate()).padStart(2, '0');
  const weekday = WEEKDAYS_JA[date.getDay()];
  return `${mm}/${dd} (${weekday})`;
}

export function formatPeriodLabel(fromIso, toIso) {
  if (!fromIso || !toIso) return '';
  if (fromIso === toIso) {
    return formatShortDateJa(fromIso);
  }
  return `${formatShortDateJa(fromIso)} 〜 ${formatShortDateJa(toIso)}`;
}

export function formatAxisLabel(rawLabel, granularity) {
  if (granularity === 'HOUR') {
    return `${rawLabel}時`;
  }
  if (typeof rawLabel === 'string' && rawLabel.length >= 10) {
    return `${rawLabel.slice(5, 7)}/${rawLabel.slice(8, 10)}`;
  }
  return String(rawLabel ?? '');
}

export function formatMetricValue(value, displayMode) {
  const num = Number(value || 0);
  if (displayMode === 'QUANTITY') {
    return `${num.toLocaleString('ja-JP')}個`;
  }
  return formatYen(num);
}

export function formatYAxisTick(value, displayMode) {
  const num = Number(value || 0);
  if (displayMode === 'QUANTITY') {
    return `${num.toLocaleString('ja-JP')}個`;
  }
  return formatYen(num);
}

export function shouldShowPointLabels(pointCount) {
  return pointCount > 0 && pointCount <= 14;
}

export function buildXAxisTickCallback(labels, granularity) {
  const dense = labels.length > 14;
  return function tickCallback(val, index) {
    const raw = labels[index];
    if (raw == null) return '';
    if (dense && index % 5 !== 0 && index !== labels.length - 1) {
      return '';
    }
    return formatAxisLabel(raw, granularity);
  };
}

export function createLineValuePlugin(showLabels, displayMode) {
  return {
    id: 'linePointValueLabels',
    afterDatasetsDraw(chart) {
      if (!showLabels) return;
      const { ctx } = chart;
      const dataset = chart.data.datasets[0];
      const meta = chart.getDatasetMeta(0);
      if (!dataset || !meta || meta.hidden) return;

      ctx.save();
      ctx.font = '600 10px "Noto Sans JP", Arial, sans-serif';
      ctx.fillStyle = CHART_COLORS.espresso;
      ctx.textAlign = 'center';
      ctx.textBaseline = 'bottom';

      meta.data.forEach((point, index) => {
        const raw = Number(dataset.data[index] ?? 0);
        const text = formatMetricValue(raw, displayMode);
        ctx.fillText(text, point.x, point.y - 6);
      });
      ctx.restore();
    },
  };
}

export function createStackedTotalPlugin(showLabels, displayMode) {
  return {
    id: 'stackedBarTotalLabels',
    afterDatasetsDraw(chart) {
      if (!showLabels) return;
      const { ctx } = chart;
      const datasets = chart.data.datasets;
      if (!datasets || datasets.length === 0) return;

      const metas = datasets.map((_, idx) => chart.getDatasetMeta(idx));
      const count = chart.data.labels?.length || 0;

      ctx.save();
      ctx.font = '600 10px "Noto Sans JP", Arial, sans-serif';
      ctx.fillStyle = CHART_COLORS.espresso;
      ctx.textAlign = 'center';
      ctx.textBaseline = 'bottom';

      for (let i = 0; i < count; i++) {
        let total = 0;
        let topY = null;
        let xPos = null;

        metas.forEach((meta, dsIdx) => {
          if (meta.hidden) return;
          const val = Number(datasets[dsIdx].data[i] ?? 0);
          total += val;
          const bar = meta.data[i];
          if (bar) {
            xPos = bar.x;
            if (topY === null || bar.y < topY) {
              topY = bar.y;
            }
          }
        });

        if (xPos != null && topY != null) {
          ctx.fillText(formatMetricValue(total, displayMode), xPos, topY - 4);
        }
      }
      ctx.restore();
    },
  };
}

export function createHorizontalBarValuePlugin(displayMode) {
  return {
    id: 'horizontalBarValueLabels',
    afterDatasetsDraw(chart) {
      const { ctx, chartArea } = chart;
      const dataset = chart.data.datasets[0];
      const meta = chart.getDatasetMeta(0);
      if (!dataset || !meta || meta.hidden) return;

      ctx.save();
      ctx.font = '600 11px "Noto Sans JP", Arial, sans-serif';
      ctx.fillStyle = CHART_COLORS.espresso;
      ctx.textAlign = 'left';
      ctx.textBaseline = 'middle';

      meta.data.forEach((bar, index) => {
        const raw = Number(dataset.data[index] ?? 0);
        const text = formatMetricValue(raw, displayMode);
        const maxRight = chartArea.right + 78;
        const x = Math.min(bar.x + 6, maxRight);
        ctx.fillText(text, x, bar.y);
      });
      ctx.restore();
    },
  };
}
