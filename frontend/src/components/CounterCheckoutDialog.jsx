import React from 'react';
import ActionDialog from './ActionDialog.jsx';
import PaymentCountdown from './PaymentCountdown.jsx';
import { money } from '../pages/TuitionPage.jsx';

export default function CounterCheckoutDialog({ draft, busy, error, onConfirm, onClose }) {
  return <ActionDialog title="Thu học phí tại quầy" busy={busy} onClose={onClose}>
    <form onSubmit={event => {
      event.preventDefault();
      if (busy) return;
      if (Date.now() >= draft.deadline) onClose();
      else onConfirm();
    }}>
      <h3>{draft.courseName}</h3>
      {draft.studentName && <p>Học viên {draft.studentName}</p>}
      {draft.amount != null && <p>Học phí <strong>{money(draft.amount)}</strong></p>}
      <PaymentCountdown deadline={draft.deadline} busy={busy} onExpire={onClose} />
      {error && <p className="notice" role="alert">{error}</p>}
      <div className="action-row">
        <button type="submit" disabled={busy}>Chuyển kế toán thu</button>
        <button type="button" className="outline" onClick={onClose} disabled={busy}>Hủy</button>
      </div>
    </form>
  </ActionDialog>;
}
