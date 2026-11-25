import React, { useEffect } from 'react';
import { createPortal } from 'react-dom';

export default function StatusToast({ children, onClose, centered = false }) {
  useEffect(() => {
    const timer = setTimeout(onClose, 9000);
    return () => clearTimeout(timer);
  }, [children, onClose]);

  return createPortal(<aside className={centered ? 'status-toast centered' : 'status-toast'}>
    <div role="status" aria-live="polite">{children}</div>
    <button type="button" className="outline" aria-label="Đóng thông báo" onClick={onClose}>✕</button>
  </aside>, document.body);
}
