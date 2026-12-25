import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import api from '../services/api';

const ServerTimeContext = createContext(null);

export function ServerTimeProvider({ children }) {
  const [offsetMs, setOffsetMs] = useState(0);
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
    }
  }, []);

  const refreshBadges = useCallback(async () => {
    try {
      const data = await api.get('/header/badges');
      if (data) {
        setBadges({
          unpaidOrderCount: data.unpaidOrderCount ?? 0,
          lowStockCount: data.lowStockCount ?? 0,
        });
        syncServerTime(data.serverTime);
      }
    } catch {
      // Keep previous badge counts if backend is not yet running
    }
  }, [syncServerTime]);

  useEffect(() => {
    refreshBadges();
    const pollTimer = setInterval(refreshBadges, 15000);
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
