import React, { useEffect, useState } from 'react';
import ActionDialog from '../components/ActionDialog.jsx';
import PaginatedTable from '../components/PaginatedTable.jsx';
import StatusToast from '../components/StatusToast.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';

const methodName = method => method === 'CASH' ? 'Tiền mặt' : 'Chuyển khoản';
const time = value => new Date(value).toLocaleString('vi-VN');

export default function CollectionsPage({ onError, course }) {
  const [selectedCourse, setSelectedCourse] = useState(course);
  const [year, setYear] = useState(new Date().getFullYear());
  const [receiptPage, setReceiptPage] = useState(1);
  const [method, setMethod] = useState("CASH");
  const [data, setData] = useState(null);
  const [selection, setSelection] = useState(null);
  const [busy, setBusy] = useState(false);
  const [version, setVersion] = useState(0);
  const [message, setMessage] = useState('');
  const [formError, setFormError] = useState('');
  useEffect(() => {
    let active = true;
    api.yearlyCollections(year, receiptPage).then(result => { if (active) setData(result); })
      .catch(error => { if (active) onError(error); });
    return () => { active = false; };
  }, [year, receiptPage, version, onError]);

  const groups = [...Map.groupBy((data?.pending ?? []).filter(order => !selectedCourse || order.courseId === selectedCourse.courseId), order => order.staffCode ?? '').entries()];
  async function confirm(event) {
    event.preventDefault();
    if (busy) return;
    const fields = new FormData(event.currentTarget);
    setBusy(true);
    setFormError('');
    try {
      const { order, reference } = selection;
      const payment = await api.pay(order?.invoiceId ?? fields.get('invoiceId').trim(), {
        method: fields.get('method'),
        amount: order?.amount ?? fields.get('amount'),
        referenceCode: fields.get('bankReference')?.trim() || reference,
      });
      setSelection(null);
      setMessage('Đã ghi nhận ' + money(payment.amount) + '.');
      setVersion(value => value + 1);
    } catch (error) { setFormError(error.message); }
    finally { setBusy(false); }
  }

  const open = order => {
    setMethod('CASH');
    setFormError('');
    setSelection({ order, reference: 'TH-' + (globalThis.crypto.randomUUID?.() ??
      Array.from(globalThis.crypto.getRandomValues(new Uint8Array(16)), byte => byte.toString(16).padStart(2, '0')).join('')) });
  };
  return <section className="panel">
    <div className="action-row"><h1>Ghi nhận học phí</h1>
      <button type="button" onClick={() => open(null)}>Ghi nhận khoản thu</button></div>
    <label>Năm báo cáo<select value={year} onChange={event => { setData(null); setYear(Number(event.target.value)); setReceiptPage(1); }}>
      {Array.from({ length: 10 }, (_, i) => new Date().getFullYear() - i).map(value => <option key={value}>{value}</option>)}
    </select></label>
    {data?.year === year && <dl className="totals detail-section">
      {[['Tổng thu học phí năm ' + year, 'total'], ['Tiền mặt', 'cash'], ['Chuyển khoản', 'transfer']].map(([label, key]) =>
        <div key={key}><dt>{label}</dt><dd>{money(data.summary[key])}</dd></div>)}
    </dl>}
    <h2>Chờ xác nhận thu</h2>
    {selectedCourse && <button type="button" className="secondary" onClick={() => setSelectedCourse(null)}>
      {selectedCourse.courseName} ×
    </button>}
    {!data ? <p role="status">Đang tải…</p> : groups.length === 0 && <p>Chưa có đơn chờ thu tại quầy.</p>}
    {groups.map(([staff, rows]) => <section className="detail-section" key={staff}>
      <h3>{rows[0].staffName ?? 'Học viên tự đăng ký'} {staff && <code>{staff}</code>}</h3>
      <PaginatedTable label="Đơn chờ thu" rows={rows} rowKey={row => row.orderCode} columns={[
        { label: 'Hóa đơn', render: row => <code>HD{row.invoiceNumber}</code> },
        { label: 'Học viên', render: row => row.studentName },
        { label: 'Khóa học', render: row => row.courseName },
        { label: 'Giờ đăng ký', render: row => time(row.createdAt) },
        { label: 'Số tiền', render: row => money(row.amount) },
        { label: 'Thao tác', render: row => <button type="button" className="outline" onClick={() => open(row)}>Xác nhận thu</button> },
      ]} />
    </section>)}
    <h2>Giao dịch thu theo nhân viên</h2>
    {data && <PaginatedTable key={year} label="Giao dịch thu trong năm" rows={data.receipts} rowKey={row => row.id}
      empty="Chưa có giao dịch thu trong năm này." columns={[
        { label: 'Nhân viên thu', render: row => row.staffName ?? 'Hệ thống thanh toán' },
        { label: 'Tài khoản', render: row => row.username ?? '—' },
        { label: 'Thời điểm', render: row => time(row.receivedAt) },
        { label: 'Hóa đơn', render: row => <code>HD{row.invoiceNumber}</code> },
        { label: 'Phương thức', render: row => methodName(row.method) },
        { label: 'Số tiền', render: row => money(row.amount) },
      ]} />}
    {data?.summary.receiptCount > 20 && <div className="action-row pager">
      <button type="button" className="secondary" disabled={receiptPage <= 1} onClick={() => setReceiptPage(page => page - 1)}>Trang trước</button>
      <span>Trang {receiptPage}/{Math.ceil(data.summary.receiptCount / 20)}</span>
      <button type="button" className="secondary" disabled={receiptPage * 20 >= data.summary.receiptCount}
        onClick={() => setReceiptPage(page => page + 1)}>Trang sau</button>
    </div>}
    {selection && <ActionDialog title="Xác nhận thu học phí" busy={busy} onClose={() => setSelection(null)}>
      <form onSubmit={confirm}><fieldset disabled={busy}>
        {selection.order ? <p>{selection.order.studentName} · HD{selection.order.invoiceNumber} · <strong>{money(selection.order.amount)}</strong></p> :
          <div className="fields">
            <label>Mã hóa đơn nội bộ<input name="invoiceId" required maxLength={36} /></label>
            <label>Toàn bộ số tiền còn phải đóng<input name="amount" type="number" min="0.01" step="0.01" required /></label>
          </div>}
        <label>Phương thức<select name="method" value={method} onChange={event => setMethod(event.target.value)}><option value="CASH">Tiền mặt</option><option value="BANK_TRANSFER">Chuyển khoản</option></select></label>
        <label>Mã tham chiếu ngân hàng<input name="bankReference" maxLength={100} required={method === "BANK_TRANSFER"} /></label>
        {formError && <p role="alert">{formError}</p>}
        <button>Xác nhận thu</button>
      </fieldset></form>
    </ActionDialog>}
    {message && <StatusToast onClose={() => setMessage('')}>{message}</StatusToast>}
  </section>;
}
