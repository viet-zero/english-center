import NumericInput from '../components/NumericInput.jsx';
import React, { useEffect, useState } from 'react';
import ActionDialog from '../components/ActionDialog.jsx';
import PaginatedTable from '../components/PaginatedTable.jsx';
import StatusToast from '../components/StatusToast.jsx';
import ReceiptDialog from '../components/ReceiptDialog.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';

const methodName = method => method === 'CASH' ? 'Tiền mặt' : 'Chuyển khoản';
const time = value => new Date(value).toLocaleString('vi-VN');

export default function CollectionsPage({ onError, course }) {
  const [selectedCourse, setSelectedCourse] = useState(course);
  const [year, setYear] = useState(new Date().getFullYear());
  const [receiptPage, setReceiptPage] = useState(1);
  const [method, setMethod] = useState("CASH");
  const [qr, setQr] = useState(null);
  const [toast, setToast] = useState('');
  const [data, setData] = useState(null);
  const [selection, setSelection] = useState(null);
  const [busy, setBusy] = useState(false);
  const [version, setVersion] = useState(0);
  const [receipt, setReceipt] = useState(null);
  const [formError, setFormError] = useState('');
  useEffect(() => {
    let active = true;
    api.yearlyCollections(year, receiptPage).then(result => { if (active) setData(result); })
      .catch(error => { if (active) onError(error); });
    return () => { active = false; };
  }, [year, receiptPage, version, onError]);

  const groups = [...Map.groupBy((data?.pending ?? []).filter(order => !selectedCourse || order.courseId === selectedCourse.courseId), order => order.staffCode ?? '').entries()];
  useEffect(() => {
    const order = selection?.order;
    if (!order || method !== 'BANK_TRANSFER' || !qr) return;
    const controller = new AbortController();
    let timer;
    async function check() {
      try {
        const status = await api.counterPaymentStatus(order.orderCode, controller.signal);
        if (controller.signal.aborted) return;
        if (['PAID_PENDING_ASSIGNMENT', 'ENROLLED'].includes(status.status)) {
          const heading = 'Thanh toán chuyển khoản thành công!';
          setSelection(null);
          setToast(heading);
          setReceipt({ invoiceId: order.invoiceId, invoiceNumber: order.invoiceNumber, heading });
          setVersion(value => value + 1);
          return;
        }
        if (status.status !== 'PENDING') {
          setFormError('Đơn không còn chờ thanh toán.');
          return;
        }
        setFormError('');
      } catch (failure) {
        if (controller.signal.aborted) return;
        setFormError(failure.message);
      }
      timer = setTimeout(check, 3000);
    }
    check();
    return () => { controller.abort(); clearTimeout(timer); };
  }, [selection, method, qr]);

  async function chooseMethod(value) {
    setMethod(value);
    setFormError('');
    setQr(null);
    if (value !== 'BANK_TRANSFER') return;
    setBusy(true);
    try { setQr(await api.counterPaymentQr(selection.order.orderCode)); }
    catch (failure) { setFormError(failure.message); }
    finally { setBusy(false); }
  }

  async function confirm(event) {
    event.preventDefault();
    if (busy || method !== 'CASH') return;
    const fields = new FormData(event.currentTarget);
    setBusy(true);
    setFormError('');
    try {
      const { order, reference } = selection;
      const invoiceId = order?.invoiceId ?? fields.get('invoiceId').trim();
      const payment = await api.pay(invoiceId, {
        method: 'CASH',
        amount: order?.amount ?? fields.get('amount'),
        referenceCode: reference,
      });
      setSelection(null);
      setReceipt({ invoiceId, invoiceNumber: order?.invoiceNumber, heading: 'Đã ghi nhận ' + money(payment.amount) + '.' });
      setVersion(value => value + 1);
    } catch (error) { setFormError(error.message); }
    finally { setBusy(false); }
  }

  const open = order => {
    setMethod('CASH');
    setQr(null);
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
        {selection.order ? <>
          <p>{selection.order.studentName}</p>
          <div className="fields">
            <label>Mã hóa đơn<input readOnly value={'HD' + selection.order.invoiceNumber} /></label>
            <label>Số tiền còn phải đóng<input readOnly value={money(selection.order.amount)} /></label>
          </div>
        </> :
          <div className="fields">
            <label>Mã hóa đơn nội bộ<input name="invoiceId" required maxLength={36} /></label>
            <label>Toàn bộ số tiền còn phải đóng<NumericInput name="amount" min="0.01" step="0.01" required /></label>
          </div>}
        <label>Phương thức<select value={method} onChange={event => chooseMethod(event.target.value)}>
          <option value="CASH">Tiền mặt</option>
          {selection.order && <option value="BANK_TRANSFER">Chuyển khoản VietQR</option>}
        </select></label>
        {method === 'BANK_TRANSFER' && qr?.status === 'PENDING' && <>
          {qr.qrUrl ? <img width="240" style={{ display: 'block', maxWidth: '100%', marginInline: 'auto' }} src={qr.qrUrl}
            alt="VietQR chuyển khoản học phí" referrerPolicy="no-referrer" />
            : <p>Đang chạy thanh toán giả lập.</p>}
          <label>Nội dung chuyển khoản<input value={qr.paymentCode} readOnly /></label>
          <p>Tài khoản nhận {qr.receivingAccount} · Hệ thống đang chờ SePay xác nhận.</p>
        </>}
        {formError && <p className="notice" role="alert">{formError}</p>}
        {method === 'CASH' && <button>Xác nhận thu tiền mặt</button>}
      </fieldset></form>
    </ActionDialog>}
    {toast && <StatusToast onClose={() => setToast('')}>{toast}</StatusToast>}
    {receipt && <ReceiptDialog {...receipt} onClose={() => setReceipt(null)} />}
  </section>;
}
