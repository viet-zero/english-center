import React, { useEffect, useState } from 'react';
import ActionDialog from '../components/ActionDialog.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';

export default function ResolveExceptionModal({ item, onClose, onResolved, onError }) {
  const refund = item.demo ? 'REFUND_DEMO' : 'REFUND_CONFIRMED';
  const openReceived = Number(item.openReceived ?? item.receivedAmount);
  const expected = Number(item.expectedAmount);
  const canCredit = item.orderStatus === 'REVIEW' && expected > 0;
  const canTransfer = canCredit && Number(item.receivedAmount) === expected;
  const canAdjust = canCredit && item.openReceived != null;
  const [action, setAction] = useState(canTransfer ? 'TRANSFER' : canAdjust ? 'ADJUST' : refund);
  const [classes, setClasses] = useState([]);
  const [classError, setClassError] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const needsClassOptions = action === 'TRANSFER' || action === 'ADJUST';
  const difference = openReceived - expected;

  useEffect(() => {
    if (!needsClassOptions) return;
    let active = true;
    api.reviewClasses(item.reference).then(rows => { if (active) setClasses(rows); })
      .catch(failure => {
        if (!active) return;
        if (failure.status === 401) onError(failure);
        else setClassError(failure.message);
      });
    return () => { active = false; };
  }, [needsClassOptions, item.reference, onError]);

  async function submit(event) {
    event.preventDefault();
    if (busy) return;
    const fields = new FormData(event.currentTarget);
    setBusy(true);
    setError('');
    try {
      await api.resolveReview(item.reference, {
        action, targetClassId: fields.get('targetClassId') || null, note: fields.get('note').trim(),
        ...(action === 'ADJUST' && { confirmedReceived: openReceived, refundReference: fields.get('refundReference')?.trim() }),
      });
      onResolved(item, action, fields.get('note').trim());
    } catch (failure) {
      if (failure.status === 401) onError(failure);
      else setError(failure.message);
    } finally { setBusy(false); }
  }

  return <ActionDialog title="Giải quyết ngoại lệ" busy={busy} onClose={onClose}>
    <p>Đơn <strong>{item.orderCode}</strong> · {item.studentName ?? item.studentId}</p>
    <p>{item.reason} Đã nhận {money(item.receivedAmount)} · Phải thu {money(expected)}.</p>
    <form onSubmit={submit}><fieldset disabled={busy}>
      <label>Phương án xử lý<select value={action} onChange={event => { setAction(event.target.value); setError(''); }}>
        {canTransfer && <option value="TRANSFER">Chuyển sang lớp còn chỗ</option>}
        {canAdjust && <option value="ADJUST">Khấu trừ / Thu bổ sung</option>}
        <option value={refund}>{item.demo ? 'Ghi nhận hoàn tiền demo' : 'Hoàn tiền — xác nhận đã chuyển hoàn'}</option>
      </select></label>
      {needsClassOptions && <label>Lớp nhận cùng khóa<select key={action} name="targetClassId" required={action === 'TRANSFER'}>
        <option value="">{action === 'TRANSFER' ? 'Chọn lớp nhận' : 'Giữ lớp nguyện vọng hiện tại'}</option>
        {classes.map(row => <option key={row.id} value={row.id}>{row.classCode} · Còn {row.remainingSeats} chỗ</option>)}
      </select></label>}
      {needsClassOptions && classError && <p role="alert">{classError}</p>}
      {action === 'TRANSFER' && !classes.length && !classError && <p>Chưa có lớp nhận còn chỗ.</p>}
      {action === 'ADJUST' && <>
        <p><strong>{money(openReceived)}</strong> đã được ghi nhận cho đơn từ {item.openReceiptCount ?? 1} giao dịch.</p>
        {difference < 0 && <p role="status">Còn thiếu {money(-difference)}. Sau khi SePay ghi nhận khoản bổ sung cùng mã đơn, mở lại giao dịch để xác nhận.</p>}
        {difference > 0 && <p>Phần tiền thừa cần hoàn {money(difference)}{item.demo ? ' (demo).' : '.'}</p>}
        {difference > 0 && !item.demo && <label>Mã chứng từ hoàn phần thừa<input name="refundReference" maxLength={100} required /></label>}
      </>}
      {(action === 'REFUND_CONFIRMED' || (action === 'ADJUST' && difference > 0 && !item.demo)) &&
        <label className="check"><input type="checkbox" required /> Tôi xác nhận ngân hàng đã hoàn {money(action === 'ADJUST' ? difference : item.receivedAmount)}.</label>}
      <label>{action === 'REFUND_CONFIRMED' ? 'Mã chứng từ và ghi chú hoàn tiền' : 'Ghi chú xử lý'}
        <input name="note" required maxLength={255} /></label>
      {error && <p className="notice" role="alert">{error}</p>}
      <button disabled={(action === 'TRANSFER' && !classes.length) || (action === 'ADJUST' && difference < 0)}>
        {busy ? 'Đang xử lý…' : 'Xác nhận xử lý'}
      </button>
    </fieldset></form>
  </ActionDialog>;
}
