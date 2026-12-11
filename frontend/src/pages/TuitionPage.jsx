import React, { useEffect, useState } from 'react';
import StatusBadge from '../components/StatusBadge.jsx';
import { api } from '../services/api.js';


const currency = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });
export const money = amount => currency.format(amount);


export default function TuitionPage({ invoiceId, onInvoice, onError }) {
  const [input, setInput] = useState(invoiceId);
  const [invoice, setInvoice] = useState(null);
  const [busy, setBusy] = useState(false);
  const [reload, setReload] = useState(0);

  useEffect(() => {
    setInput(invoiceId);
    setInvoice(null);
    if (!invoiceId) return;
    let active = true;
    setBusy(true);
    api.invoice(invoiceId).then(data => { if (active) { setInvoice(data); setInput(data.invoiceCode ?? invoiceId); } })
      .catch(error => { if (active) onError(error); })
      .finally(() => { if (active) setBusy(false); });
    return () => { active = false; };
  }, [invoiceId, onError, reload]);

  function lookup(event) {
    event.preventDefault();
    onError(null);
    const value = input.trim();
    if (!value) return;
    if (value === invoiceId) setReload(value => value + 1);
    else onInvoice(value);
  }

  return <section className="panel">
    <h2>Tra cứu học phí</h2>
    <form className="inline" onSubmit={lookup}>
      <label>Mã hóa đơn<input required maxLength={36} value={input} onChange={event => setInput(event.target.value)} /></label>
      <button disabled={busy}>{busy ? 'Đang tải…' : 'Tra cứu'}</button>
    </form>
    {invoice && <><p>Mã hóa đơn: <strong>{invoice.invoiceCode}</strong></p><dl className="totals">
      <div><dt>Học phí gốc</dt><dd>{money(invoice.tuitionAmount ?? invoice.totalDue)}</dd></div>
      <div><dt>Giảm giá</dt><dd>{money(invoice.discount ?? 0)} {invoice.couponCode && <>· {invoice.couponCode}</>}</dd></div>
      <div><dt>Đã đối trừ bảo lưu</dt><dd>{money(invoice.retentionCreditApplied ?? 0)}</dd></div>
      <div><dt>Phải thu</dt><dd>{money(invoice.totalDue)}</dd></div>
      <div><dt>Đã thu</dt><dd>{money(invoice.totalPaid)}</dd></div>
      <div><dt>Đã hoàn tiền demo</dt><dd>{money(invoice.refundedAmount ?? 0)}</dd></div>
      <div><dt>Giá trị bảo lưu</dt><dd>{money(invoice.reservedAmount ?? 0)}</dd></div>
      <div><dt>Còn thiếu</dt><dd>{money(invoice.remainingAmount)}</dd></div>
      <div><dt>Trạng thái</dt><dd><StatusBadge status={invoice.status} /></dd></div>
    </dl></>}
  </section>;
}
