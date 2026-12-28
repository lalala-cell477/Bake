import { Link, NavLink } from 'react-router-dom';
import { useServerTime } from '../../context/ServerTimeContext';
import { formatServerDateTime } from '../../utils/format';
import './Header.css';

const CLOCK_PLACEHOLDER = '----/--/-- --:--';

const ICON_PATHS = {
  bread: 'M4 18h16v-4a8 8 0 0 0-16 0zM9 7.5v4M15 7.5v4M12 6v5',
  register: 'M4 14h16v6H4zM6 14l1-5h10l1 5M9 9V4h6v5M10 17h4',
  receipt: 'M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6',
  box: 'M3 4h18v5H3zM5 9v11h14V9M10 13h4',
  chart: 'M5 20v-8M12 20V4M19 20v-5',
};

function Icon({ name }) {
  return (
    <svg
      className="app-header-icon"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d={ICON_PATHS[name]} />
    </svg>
  );
}

function formatBadge(count) {
  if (!count || count <= 0) return null;
  return count > 99 ? '99+' : String(count);
}

function NavTab({ to, end = false, icon, label, badgeCount, badgeLabel }) {
  const badge = formatBadge(badgeCount);

  return (
    <NavLink to={to} end={end} className={({ isActive }) => `nav-tab ${isActive ? 'active' : ''}`}>
      <Icon name={icon} />
      {label}
      {badge && (
        <span className="nav-badge tabular-nums">
          <span className="sr-only">{badgeLabel}</span>
          {badge}
        </span>
      )}
    </NavLink>
  );
}

export default function Header() {
  const { serverNow, utcOffsetMinutes, badges } = useServerTime();
  const clockText =
    utcOffsetMinutes == null ? CLOCK_PLACEHOLDER : formatServerDateTime(serverNow, utcOffsetMinutes);

  return (
    <header className="app-header">
      <Link to="/" className="app-header-brand">
        <span className="app-header-logo">
          <Icon name="bread" />
        </span>
        <span>ベーカリー販売管理</span>
      </Link>

      <nav className="app-header-nav" aria-label="メインメニュー">
        <NavTab to="/" end icon="register" label="注文登録" />
        <NavTab
          to="/history"
          icon="receipt"
          label="注文履歴"
          badgeCount={badges.unpaidOrderCount}
          badgeLabel="未会計"
        />
        <NavTab
          to="/inventory"
          icon="box"
          label="在庫一覧"
          badgeCount={badges.lowStockCount}
          badgeLabel="要発注・売切"
        />
        <NavTab to="/dashboard" icon="chart" label="売上ダッシュボード" />
      </nav>

      <div className="app-header-clock tabular-nums">{clockText}</div>
    </header>
  );
}
