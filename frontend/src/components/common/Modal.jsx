import { useEffect, useRef } from 'react';
import './Modal.css';

export default function Modal({
  open,
  size = 'm',
  title,
  onClose,
  footer,
  children,
  className = '',
  closeOnOverlay = false,
}) {
  const pressedOnOverlay = useRef(false);

  useEffect(() => {
    if (!open || !onClose) return undefined;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [open, onClose]);

  if (!open) return null;

  // Chỉ đóng khi nhấn và thả chuột đều ở nền, tránh đóng nhầm lúc kéo chọn chữ trong popup
  const handleOverlayMouseDown = (e) => {
    pressedOnOverlay.current = e.target === e.currentTarget;
  };
  const handleOverlayClick = (e) => {
    if (closeOnOverlay && pressedOnOverlay.current && e.target === e.currentTarget) onClose?.();
  };

  return (
    <div
      className="modal-overlay"
      role="dialog"
      aria-modal="true"
      aria-label={title}
      onMouseDown={handleOverlayMouseDown}
      onClick={handleOverlayClick}
    >
      <div className={`modal-box modal-${size} ${className}`}>
        <div className="modal-header">
          <h2 className="modal-title">{title}</h2>
          {onClose && (
            <button
              type="button"
              className="modal-close-btn"
              onClick={onClose}
              aria-label="閉じる"
              title="閉じる"
            >
              ×
            </button>
          )}
        </div>
        <div className="modal-body">{children}</div>
        {footer && <div className="modal-footer">{footer}</div>}
      </div>
    </div>
  );
}
