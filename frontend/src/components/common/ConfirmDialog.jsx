import { useEffect, useRef } from 'react';
import './ConfirmDialog.css';

/**
 * DLG-01 ~ DLG-04:
 * - Không có nút ×
 * - Esc = nút trái (onCancel)
 * - Click overlay không đóng
 * - Mở lên tự động focus nút trái
 * - Lỗi mạng hiện alert ngay trong DLG
 */
export default function ConfirmDialog({
  open,
  title,
  message,
  icon = null,
  cancelLabel = 'キャンセル',
  confirmLabel = '確定する',
  confirmVariant = 'danger',
  loading = false,
  errorMessage = '',
  onCancel,
  onConfirm,
}) {
  const cancelBtnRef = useRef(null);

  useEffect(() => {
    if (!open) return undefined;
    cancelBtnRef.current?.focus();

    const handleKeyDown = (e) => {
      if (e.key === 'Escape' && !loading) {
        e.preventDefault();
        onCancel?.();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [open, loading, onCancel]);

  if (!open) return null;

  return (
    <div className="dlg-overlay" role="dialog" aria-modal="true" aria-labelledby="dlg-title">
      <div className="dlg-box">
        {icon && <div className={`dlg-icon dlg-icon-${confirmVariant}`}>{icon}</div>}
        <h2 id="dlg-title" className="dlg-title">{title}</h2>
        {message && <p className="dlg-message">{message}</p>}
        {errorMessage && (
          <div className="dlg-error" role="alert">
            {errorMessage}
          </div>
        )}
        <div className="dlg-actions">
          <button
            ref={cancelBtnRef}
            type="button"
            className="btn btn-secondary"
            disabled={loading}
            onClick={onCancel}
          >
            {cancelLabel}
          </button>
          <button
            type="button"
            className={`btn ${confirmVariant === 'primary' ? 'btn-primary' : 'btn-danger'}`}
            disabled={loading}
            onClick={onConfirm}
          >
            {loading ? '処理中...' : confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
}
