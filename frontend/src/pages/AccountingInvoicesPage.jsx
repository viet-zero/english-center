import React, { useEffect, useState } from 'react';
import ActionDialog from '../components/ActionDialog.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';

export default function AccountingInvoicesPage({ onError, initialCode }) {
  const [invoice, setInvoice] = useState(null);
  const [preview, setPreview] = useState(false);
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    if (!initialCode) return;
    let active = true;
    setBusy(true);
    api.accountingInvoice(initialCode).then(data => { if (active) setInvoice(data); })
      .catch(error => { if (active) onError(error); })
      .finally(() => { if (active) setBusy(false); });
    return () => { active = false; };
  }, [initialCode, onError]);
  async function lookup(event) {
    event.preventDefault();
    const code = new FormData(event.currentTarget).get('code').trim();
    if (!code) return;
    setBusy(true);
    setInvoice(null);
    onError(null);
    try { setInvoice(await api.accountingInvoice(code)); }
    catch (error) { onError(error); }
    finally { setBusy(false); }
  }

  const pdf = invoice && '/api/accounting/invoices/' + encodeURIComponent(invoice.id) + '/receipt';
  return <section className="panel">
    <h1>Tra cứu hóa đơn</h1>
    <form onSubmit={lookup}>
      <label>Mã hóa đơn <input name="code" defaultValue={initialCode ?? ""} maxLength={36} required placeholder="Ví dụ HD123" /></label>
      <button disabled={busy}>{busy ? 'Đang tra cứu…' : 'Tra cứu'}</button>
    </form>
    {invoice && <>
      <div className="table-scroll"><table className="orders-table">
        <thead><tr>{['Mã hóa đơn', 'Học viên', 'Khóa học', 'Thực thu', 'Thao tác'].map(label => <th key={label} scope="col">{label}</th>)}</tr></thead>
        <tbody><tr><td>HD{invoice.invoiceNumber}</td><td>{invoice.studentName} · {invoice.studentCode}</td>
          <td>{invoice.courseName ?? '—'}</td><td>{money(invoice.totalPaid)}</td>
          <td><button type="button" className="secondary" disabled={!invoice.paidAt} onClick={() => setPreview(true)}>In biên lai</button></td>
        </tr></tbody>
      </table></div>
      {!invoice.paidAt && <p>Hóa đơn chưa có giao dịch thu tiền.</p>}
    </>}
    {preview && <ActionDialog title="Xem trước biên lai" onClose={() => setPreview(false)}>
      <a href={pdf} download={'HD' + invoice.invoiceNumber + '.pdf'}>Xuất PDF</a>
      <img alt="Trang xem trước của PDF biên lai học phí" src={pdf + '-preview'}
        style={{ display: 'block', width: '100%', maxHeight: '68dvh', objectFit: 'contain' }} />
    </ActionDialog>}
  </section>;
}
