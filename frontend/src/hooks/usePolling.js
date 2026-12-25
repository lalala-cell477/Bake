import { useEffect, useRef } from 'react';

/**
 * Polling hook tự dọn timer khi unmount và tạm dừng khi đang mở modal ghi dữ liệu (paused = true).
 */
export function usePolling(callback, intervalMs, paused = false) {
  const savedCallback = useRef(callback);

  useEffect(() => {
    savedCallback.current = callback;
  }, [callback]);

  useEffect(() => {
    if (paused || !intervalMs) return undefined;
    const timer = setInterval(() => {
      savedCallback.current();
    }, intervalMs);
    return () => clearInterval(timer);
  }, [intervalMs, paused]);
}
