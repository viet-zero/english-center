import React from 'react';
import ActionDialog from './ActionDialog.jsx';
import PaymentCountdown from './PaymentCountdown.jsx';
import { money } from '../pages/TuitionPage.jsx';

export default function CounterCheckoutDialog({ draft, busy, error, onConfirm, onClose }) {
  return <ActionDialog className="counter-summary" title={draft.request?.method === 'BANK_TRANSFER' ? 'Chuyển khoản học phí' : 'Thu học phí tại quầy'} busy={busy} onClose={onClose}>
    <form onSubmit={event => {
      event.preventDefault();
      if (busy) return;
      if (draft.deadline != null && Date.now() >= draft.deadline) onClose();
      else onConfirm();
    }}>
      <h3>{draft.courseName}</h3>
      {draft.studentName && <p>Học viên {draft.studentName}</p>}
      {(draft.tuition != null || draft.amount != null) && <dl className="checkout-amounts">
        {draft.tuition != null && <div><dt>Học phí</dt><dd>{money(draft.tuition)}</dd></div>}
        {Number(draft.discount) > 0 && <div><dt>Giảm giá · {draft.couponCode}</dt><dd>−{money(draft.discount)}</dd></div>}
        <div className="checkout-total"><dt>Cần thanh toán</dt><dd>{money(draft.amount ?? draft.tuition)}</dd></div>
      </dl>}
      {draft.deadline != null && <PaymentCountdown deadline={draft.deadline} busy={busy} onExpire={onClose} />}
      {error && <p className="notice" role="alert">{error}</p>}
      <div className="action-row">
        <button type="submit" disabled={busy}>{draft.request?.method === 'BANK_TRANSFER' ? 'Tạo mã VietQR' : draft.studentName ? 'Chuyển kế toán thu' : 'Tôi đã thanh toán'}</button>
        <button type="button" className="outline" onClick={onClose} disabled={busy}>Hủy</button>
      </div>
    </form>
  </ActionDialog>;
}
