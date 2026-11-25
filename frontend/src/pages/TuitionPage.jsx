import React, { useEffect, useState } from 'react';
import StatusBadge from '../components/StatusBadge.jsx';
import { api } from '../services/api.js';
import PaginatedTable from '../components/PaginatedTable.jsx';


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
      <div><dt>Phải thu</dt><dd>{money(invoice.totalDue)}</dd></div>
      <div><dt>Đã thu</dt><dd>{money(invoice.totalPaid)}</dd></div>
      <div><dt>Đã hoàn tiền demo</dt><dd>{money(invoice.refundedAmount ?? 0)}</dd></div>
      <div><dt>Giá trị bảo lưu</dt><dd>{money(invoice.reservedAmount ?? 0)}</dd></div>
      <div><dt>Còn thiếu</dt><dd>{money(invoice.remainingAmount)}</dd></div>
      <div><dt>Trạng thái</dt><dd><StatusBadge status={invoice.status} /></dd></div>
    </dl></>}
  </section>;
}

export function PaymentForm({ onError }) {
  const [unmatched, setUnmatched] = useState([]);
  const [reviews, setReviews] = useState([]);
  const [reviewLoading, setReviewLoading] = useState(true);

  useEffect(() => {
    let active = true;
    function refresh() {
      Promise.all([api.paymentReviews(), api.unmatchedPayments()]).then(([items, events]) => {
        if (active) { setReviews(items); setUnmatched(events); }
      })
        .catch(error => { if (active) onError(error); })
        .finally(() => { if (active) setReviewLoading(false); });
    }
    refresh();
    const timer = setInterval(refresh, 10000);
    return () => { active = false; clearInterval(timer); };
  }, [onError]);

  return <section className="panel">
    <h1>Giao dịch và đối soát online</h1>
    <h3>Đối soát và lịch sử giao dịch thanh toán</h3>
    {reviewLoading && <p>Đang tải giao dịch…</p>}
    {!reviewLoading && reviews.length === 0 && <p>Chưa có giao dịch cần đối soát.</p>}
    <PaginatedTable label="Giao dịch cần đối soát" rows={reviews} rowKey={item => item.reference}
      columns={[
        { label: 'Đơn', render: item => item.orderCode },
        { label: 'Lớp', render: item => item.classCode || '—' },
        { label: 'Học viên', render: item => item.studentId },
        { label: 'Đã nhận / phải thu', className: 'money', render: item => money(item.receivedAmount) + ' / ' + money(item.expectedAmount) },
        { label: 'Mã giao dịch', render: item => item.reference },
        { label: 'Lý do', render: item => item.reason },
        { label: 'Xử lý', render: item => <ReviewActions item={item} onError={onError}
          onResolved={async () => setReviews(await api.paymentReviews())} /> },
      ]} />
    {unmatched.length > 0 && <>
      <h3>Giao dịch SePay chưa khớp đơn</h3>
      <PaginatedTable label="Giao dịch SePay chưa khớp đơn" rows={unmatched} rowKey={item => item.transactionId}
        columns={[
          { label: 'Mã giao dịch', render: item => item.transactionId },
          { label: 'Số tiền', className: 'money', render: item => money(item.amount) },
          { label: 'Nội dung', render: item => item.content },
          { label: 'Tham chiếu ngân hàng', render: item => item.bankReference || '—' },
        ]} />
    </>}
  </section>;
}

function ReviewActions({ item, onError, onResolved }) {
  const [classes, setClasses] = useState([]);
  const [busy, setBusy] = useState(false);
  const refundAction = item.demo ? 'REFUND_DEMO' : 'REFUND_CONFIRMED';
  const [action, setAction] = useState(item.orderStatus === 'REVIEW' ? 'TRANSFER' : refundAction);

  useEffect(() => {
    if (item.resolution) return;
    let active = true;
    api.reviewClasses(item.reference).then(items => { if (active) setClasses(items); })
      .catch(error => { if (active) onError(error); });
    return () => { active = false; };
  }, [item.reference, item.resolution, onError]);

  if (item.resolution) return <p role="status">
    {item.resolution === 'TRANSFER' ? 'Đã chuyển lớp'
      : item.resolution === 'REFUND_DEMO' ? 'Đã ghi nhận hoàn tiền demo' : 'Đã xác nhận hoàn tiền'}
    {' · '}{item.resolutionNote} · Người xử lý {item.resolvedBy}
    {item.resolvedAt && <> · {new Date(item.resolvedAt).toLocaleString('vi-VN')}</>}
  </p>;

  async function resolve(event) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    if (action === 'REFUND_CONFIRMED' && !window.confirm(
      'Xác nhận đã chuyển hoàn toàn bộ ' + money(item.receivedAmount) + ' qua ngân hàng?'
    )) return;
    setBusy(true);
    onError(null);
    try {
      await api.resolveReview(item.reference, {
        action, targetClassId: data.get('targetClassId'), note: data.get('note'),
      });
      await onResolved();
    } catch (error) {
      onError(error);
    } finally {
      setBusy(false);
    }
  }

  return <form onSubmit={resolve}>
    <fieldset disabled={busy}>
      <label>Xử lý giao dịch<select value={action} onChange={event => setAction(event.target.value)}>
        {item.orderStatus === 'REVIEW' && <option value="TRANSFER">Chuyển sang lớp còn chỗ</option>}
        <option value={refundAction}>{item.demo ? 'Ghi nhận hoàn tiền demo' : 'Xác nhận đã hoàn qua ngân hàng'}</option>
      </select></label>
      {action === 'TRANSFER' && <label>Lớp nhận cùng học phần<select name="targetClassId" required>
        <option value="">Chọn lớp nhận</option>
        {classes.map(item => <option key={item.id} value={item.id}>{item.classCode} · Còn {item.remainingSeats} chỗ</option>)}
      </select></label>}
      <label>{action === 'REFUND_CONFIRMED' ? 'Mã chứng từ và ghi chú hoàn tiền' : 'Ghi chú xử lý'}
        <input name="note" required maxLength={255} /></label>
      <button disabled={action === 'TRANSFER' && classes.length === 0}>Xác nhận xử lý</button>
    </fieldset>
  </form>;
}
