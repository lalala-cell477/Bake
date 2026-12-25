import { NavLink } from 'react-router-dom';
import { useServerTime } from '../../context/ServerTimeContext';
import { formatServerDateTime } from '../../utils/format';
import './Header.css';

function formatBadge(count) {
  if (!count || count <= 0) return null;
  return count > 99 ? '99+' : String(count);
}

export default function Header() {
  const { serverNow, badges } = useServerTime();
  const unpaidBadge = formatBadge(badges.unpaidOrderCount);
  const lowStockBadge = formatBadge(badges.lowStockCount);

  return (
    <header className="app-header">
      <div className="app-header-brand">
        <span className="app-header-logo" aria-hidden="true">🥖</span>
        <span className="app-header-title">ベーカリー販売管理</span>
      </div>

      <nav className="app-header-nav" aria-label="メインメニュー">
        <NavLink to="/" end className={({ isActive }) => `nav-tab ${isActive ? 'active' : ''}`}>
          注文登録
        </NavLink>
        <NavLink to="/history" className={({ isActive }) => `nav-tab ${isActive ? 'active' : ''}`}>
          注文履歴
          {unpaidBadge && <span className="nav-badge tabular-nums">{unpaidBadge}</span>}
        </NavLink>
        <NavLink to="/inventory" className={({ isActive }) => `nav-tab ${isActive ? 'active' : ''}`}>
          在庫一覧
          {lowStockBadge && <span className="nav-badge tabular-nums">{lowStockBadge}</span>}
        </NavLink>
        <NavLink to="/dashboard" className={({ isActive }) => `nav-tab ${isActive ? 'active' : ''}`}>
          売上ダッシュボード
        </NavLink>
      </nav>

      <div className="app-header-clock tabular-nums">
        {formatServerDateTime(serverNow)}
      </div>
    </header>
  );
}
