import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { useLocation } from 'react-router-dom';
import { getHeaderBadges } from '../services/dashboardApi';
import { parseUtcOffsetMinutes } from '../utils/format';

const BADGE_POLLING_MS = 15000;

const ServerTimeContext = createContext(null);

export function ServerTimeProvider({ children }) {
  const { pathname } = useLocation();
  const latestRequestId = useRef(0);
  const [offsetMs, setOffsetMs] = useState(0);
  // null = chưa nhận được giờ server lần nào
  const [utcOffsetMinutes, setUtcOffsetMinutes] = useState(null);
  const [now, setNow] = useState(() => new Date());
  const [badges, setBadges] = useState({
    unpaidOrderCount: 0,
    lowStockCount: 0,
  });

  const syncServerTime = useCallback((serverTimeIso) => {
    if (!serverTimeIso) return;
    const serverMs = new Date(serverTimeIso).getTime();
    if (!Number.isNaN(serverMs)) {
      setOffsetMs(serverMs - Date.now());
      setUtcOffsetMinutes(parseUtcOffsetMinutes(serverTimeIso));
      setNow(new Date(serverMs));
    }
  }, []);

  const refreshBadges = useCallback(async () => {
    latestRequestId.current += 1;
    const requestId = latestRequestId.current;
    try {
      const data = await getHeaderBadges();
      // Bỏ qua response cũ về trễ để không ghi đè số mới hơn
      if (data && requestId === latestRequestId.current) {
        setBadges({
          unpaidOrderCount: data.unpaidOrderCount ?? 0,
          lowStockCount: data.lowStockCount ?? 0,
        });
        syncServerTime(data.serverTime);
      }
    } catch {
      // COM-01: lỗi API thì giữ badge cũ, không hiện lỗi
    }
  }, [syncServerTime]);

  // Gọi khi mở app và mỗi lần đổi màn
  useEffect(() => {
    refreshBadges();
  }, [pathname, refreshBadges]);

  useEffect(() => {
    const pollTimer = setInterval(refreshBadges, BADGE_POLLING_MS);
    return () => clearInterval(pollTimer);
  }, [refreshBadges]);

  useEffect(() => {
    const tick = setInterval(() => {
      setNow(new Date(Date.now() + offsetMs));
    }, 1000);
    return () => clearInterval(tick);
  }, [offsetMs]);

  return (
    <ServerTimeContext.Provider
      value={{
        serverNow: now,
        utcOffsetMinutes,
        badges,
        refreshBadges,
        syncServerTime,
      }}
    >
      {children}
    </ServerTimeContext.Provider>
  );
}

export function useServerTime() {
  const ctx = useContext(ServerTimeContext);
  if (!ctx) {
    throw new Error('useServerTime must be used within ServerTimeProvider');
  }
  return ctx;
}
