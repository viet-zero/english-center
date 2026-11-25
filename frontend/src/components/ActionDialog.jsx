import React, { useEffect, useId, useRef } from 'react';

export default function ActionDialog({ title, children, onClose, busy = false, className = '' }) {
  const ref = useRef(null);
  const id = useId();
  useEffect(() => {
    const dialog = ref.current;
    dialog.showModal();
    return () => dialog.close();
  }, []);
  return <dialog ref={ref} className={'panel action-dialog ' + className} aria-labelledby={id}
    onCancel={event => { event.preventDefault(); if (!busy) onClose(); }}>
    <div className="action-dialog-header">
      <h2 id={id}>{title}</h2>
      <button type="button" className="outline" aria-label="Đóng hộp thoại" disabled={busy} onClick={onClose}>×</button>
    </div>
    {children}
  </dialog>;
}
