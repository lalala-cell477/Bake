import { useEffect } from 'react';
import './Toast.css';

export default function Toast({ message, type = 'success', onClose, duration = 2000 }) {
  useEffect(() => {
    if (!message) return undefined;
    const timer = setTimeout(() => {
      onClose?.();
    }, duration);
    return () => clearTimeout(timer);
  }, [message, duration, onClose]);

  if (!message) return null;

  return (
    <div className="toast-container" role="status" aria-live="polite">
      <span className={`toast-icon toast-icon-${type}`} aria-hidden="true">
        {type === 'error' ? '!' : '✓'}
      </span>
      <span>{message}</span>
    </div>
  );
}
