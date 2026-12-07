import React, { useEffect, useRef } from 'react';
import { createPortal } from 'react-dom';

export default function StatusToast({ children, onClose, centered = false }) {
  const close = useRef(onClose);
  useEffect(() => { close.current = onClose; }, [onClose]);
  useEffect(() => {
    const timer = setTimeout(() => close.current(), 4700);
    return () => clearTimeout(timer);
  }, []);

  return createPortal(<aside className={centered ? 'status-toast centered' : 'status-toast'}>
    <div role="status" aria-live="polite">{children}</div>
    <button type="button" className="outline" aria-label="Đóng thông báo" onClick={onClose}>✕</button>
  </aside>, document.body);
}
