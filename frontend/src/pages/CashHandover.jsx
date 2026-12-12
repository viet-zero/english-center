import NumericInput from '../components/NumericInput.jsx';
import React, { useCallback, useEffect, useState } from 'react';
import { json, request } from '../services/api.js';
import ActionDialog from '../components/ActionDialog.jsx';
import { money } from './TuitionPage.jsx';
import { invoiceCode } from '../services/invoiceCode.js';

const dateTime = value => value ? new Date(value).toLocaleString('vi-VN') : '—';

export default function CashHandover({ scope, onError, onChanged }) {
  const [data, setData] = useState(null);
  const [busy, setBusy] = useState('');
  const [message, setMessage] = useState('');
  const [actual, setActual] = useState({});
  const [reason, setReason] = useState({});
  const [detailsOpen, setDetailsOpen] = useState(false);
  const load = useCallback(() => request(scope === 'training' ? '/training/cash-handover' : '/accounting/cash-handover')
    .then(result => { setData(result); return result; })
    .catch(error => { onError?.(error); return null; }), [scope, onError]);
  useEffect(() => { load(); }, [load]);

  const receive = async row => {
    setBusy(String(row.orderCode)); setMessage('');
    try {
      await json('/training/cash-handover/' + encodeURIComponent(row.orderCode) + '/receive', {});
      setMessage(`Đã xác nhận thu ${money(row.amount)} từ ${row.studentName}; phiếu đã chuyển sang Kế toán.`);
      await load(); onChanged?.();
    } catch (error) { onError?.(error); }
    finally { setBusy(''); }
  };

  const confirm = async batch => {
    setBusy(String(batch.orderCode)); setMessage('');
    try {
      await json(`/accounting/cash-handover/${encodeURIComponent(batch.orderCode)}/confirm`, {
        actualAmount: actual[batch.orderCode] ?? batch.declaredTotal,
        reason: reason[batch.orderCode] ?? '',
      });
      setMessage('Đã xác nhận số tiền thực nhận. Doanh thu không được ghi nhận lại.');
      const updated = await load();
      if (Array.isArray(updated) && !updated.some(item => item.status === 'PENDING')) setDetailsOpen(false);
    } catch (error) { onError?.(error); }
    finally { setBusy(''); }
  };

  if (scope === 'training') {
    const pending = data?.pending ?? [];
    return <section className="cash-handover-inline" aria-label="Xác nhận thu tiền mặt">
      <div className="cash-handover-inline-title"><strong>Tiền mặt chờ xác nhận</strong><span>{pending.length}</span></div>
      {message && <p className="cash-handover-message" role="status">{message}</p>}
      {data && pending.length === 0 && <span className="cash-handover-empty">Không có yêu cầu thu tiền mặt.</span>}
      {pending.map(row => <div className="cash-handover-row" key={row.orderCode}>
        <span><code>{invoiceCode(row.invoiceNumber)}</code></span>
        <span>{row.studentName}</span><span>{row.courseName}</span>
        <strong>{money(row.amount)}</strong>
        <button type="button" disabled={Boolean(busy)} onClick={() => receive(row)}>
          {busy === String(row.orderCode) ? 'Đang chuyển…' : 'Xác nhận đã thu · gửi Kế toán'}
        </button>
      </div>)}
    </section>;
  }

  const pendingBatches = (data ?? []).filter(batch => batch.status === 'PENDING');
  const pendingTotal = pendingBatches.reduce((total, batch) => total + Number(batch.declaredTotal ?? 0), 0);
  return <>
    {pendingBatches.length > 0 && <button type="button" className="cash-handover-alert" aria-haspopup="dialog"
      aria-expanded={detailsOpen} onClick={() => setDetailsOpen(true)}>
      <span className="cash-handover-alert-icon" aria-hidden="true">!</span>
      <span className="cash-handover-alert-text">Có phiếu bàn giao tiền mặt đang chờ xác nhận</span>
      <strong>{pendingBatches.length} phiếu</strong>
      <span>{money(pendingTotal)}</span>
      <span className="cash-handover-alert-link">Xem chi tiết <span aria-hidden="true">›</span></span>
    </button>}
    {message && <p className="cash-handover-message" role="status">{message}</p>}
    {detailsOpen && pendingBatches.length > 0 && <ActionDialog title="Phiếu bàn giao tiền mặt đang chờ xác nhận"
      className="cash-handover-dialog" onClose={() => setDetailsOpen(false)}>
      <p className="muted">Đào tạo đã xác nhận thu; Kế toán kiểm tra hóa đơn và xác nhận tiền thực nhận.</p>
      <p className="cash-handover-summary">{pendingBatches.length} phiếu · Tổng tiền {money(pendingTotal)}</p>
      {pendingBatches.map(batch => <article className="cash-handover-slip" key={batch.orderCode}>
      <div className="cash-handover-slip-heading"><strong>Khoản thu #{batch.orderCode}</strong><span>Người bàn giao: {batch.trainingName} · {dateTime(batch.createdAt)}</span>
        <b>{batch.status === 'CONFIRMED' ? 'Đã nhận' : 'Chờ Kế toán nhận'}</b></div>
      <div className="table-scroll"><table><thead><tr><th>Hóa đơn</th><th>Học viên</th><th>Khóa học</th><th>Người thu</th><th>Số tiền</th></tr></thead>
        <tbody>{batch.items.map(item => <tr key={item.orderCode}><td><code>{invoiceCode(item.invoiceNumber)}</code></td><td>{item.studentName}</td><td>{item.courseName}</td><td>{item.collectorName}</td><td>{money(item.amount)}</td></tr>)}</tbody>
      </table></div>
      <p>Tổng theo phiếu: <strong>{money(batch.declaredTotal)}</strong>
        {batch.actualReceivedTotal != null && <> · Thực nhận: <strong>{money(batch.actualReceivedTotal)}</strong></>}</p>
      <div className="cash-handover-confirm">
        <label>Tiền thực nhận<NumericInput  min="0" step="1" value={actual[batch.orderCode] ?? batch.declaredTotal}
          onChange={event => setActual(value => ({ ...value, [batch.orderCode]: event.target.value }))} /></label>
        <label>Lý do chênh lệch (nếu có)<input value={reason[batch.orderCode] ?? ''}
          onChange={event => setReason(value => ({ ...value, [batch.orderCode]: event.target.value }))} /></label>
        <button type="button" disabled={Boolean(busy)} onClick={() => confirm(batch)}>{busy === String(batch.orderCode) ? 'Đang xác nhận…' : 'Xác nhận đã nhận'}</button>
      </div>
      {batch.discrepancyReason && <p>Lý do chênh lệch: {batch.discrepancyReason}</p>}
      </article>)}
    </ActionDialog>}
  </>;
}
