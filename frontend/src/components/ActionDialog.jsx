import React, { useEffect, useId, useRef } from 'react';

export default function ActionDialog({ title, children, onClose, busy = false, className = '', showCloseButton = true }) {
  const ref = useRef(null);
  const id = useId();
  useEffect(() => {
    if (!ref.current.open) ref.current.showModal();
  }, []);
  function dismiss() {
    if (!busy) ref.current.close();
  }

  return <dialog ref={ref} className={'panel action-dialog ' + className} aria-labelledby={id} onClose={onClose}
    onClick={event => {
      if (busy || event.target !== event.currentTarget) return;
      const { top, bottom, left, right } = event.currentTarget.getBoundingClientRect();
      if (event.clientX < left || event.clientX > right || event.clientY < top || event.clientY > bottom) dismiss();
    }}
    onCancel={event => { event.preventDefault(); dismiss(); }}>
    <div className="action-dialog-header">
      <h2 id={id}>{title}</h2>
      {showCloseButton && <form method="dialog" onSubmit={event => { if (busy) event.preventDefault(); }}>
        <button type="submit" className="outline" aria-label="Đóng hộp thoại" disabled={busy}>×</button>
      </form>}
    </div>
    {children}
  </dialog>;
}
