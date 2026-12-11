import React, { useEffect, useState } from 'react';
import CourseCover from '../components/CourseCover.jsx';
import { api } from '../services/api.js';
import StatusBadge from '../components/StatusBadge.jsx';
import { money } from './TuitionPage.jsx';
import ActionDialog from '../components/ActionDialog.jsx';

const empty = { q: '', status: '', from: '', to: '' };
const filterLabels = { q: 'Từ khóa', status: 'Trạng thái', from: 'Từ ngày', to: 'Đến ngày' };
const weekdayLabels = { 2: 'Thứ 2', 3: 'Thứ 3', 4: 'Thứ 4', 5: 'Thứ 5', 6: 'Thứ 6', 7: 'Thứ 7', 8: 'Chủ nhật' };
const states = { PAID_OR_REPORTED: 'Đã thanh toán', PENDING: 'Chưa ghi nhận thanh toán', PAID_PENDING_ASSIGNMENT: 'Đã thanh toán',
  ENROLLED: 'Đã xếp lớp', REVIEW: 'Cần đối soát',
  CANCELLED: 'Đã hủy', REFUNDED: 'Đã hoàn tiền' };
function orderStatus(order) {
  if (['PAID_PENDING_ASSIGNMENT', 'ENROLLED', 'PAID'].includes(order.status)) return 'PAID';
  if (order.status !== 'PENDING') return order.status;
  if (Number(order.cashReported)) return 'CASH_REPORTED';
  if (order.transferReported) return 'TRANSFER_REPORTED';
  return order.provider === 'COUNTER' ? 'COUNTER_COLLECTION' : 'UNVERIFIED_TRANSFER';
}
const date = value => new Date(value).toLocaleDateString('vi-VN');

function openDatePicker(event) {
  const input = event.currentTarget;
  try {
    input.showPicker?.();
  } catch {
    input.focus();
  }
}
export default function StudentOrdersPage({ active, mode, selected, onSelect, onNavigate, onError }) {
  const purchased = mode === 'orders';
  const fixedStatus = purchased ? 'MY_COURSES' : mode === 'paid' ? 'PAID_OR_REPORTED' : '';
  const heading = purchased ? 'Khóa học của tôi' : mode === 'paid' ? 'Đã thanh toán' : 'Lịch sử thanh toán';
  const [filters, setFilters] = useState(empty);
  const [page, setPage] = useState(1);
  const [sort, setSort] = useState('newest');
  const [data, setData] = useState({ items: [], total: 0, page: 1 });
  const [busy, setBusy] = useState(true);
  const [tab, setTab] = useState('payment');
  const [checkout, setCheckout] = useState(null);
  const invalidDate = filters.from && filters.to && filters.from > filters.to;
  const orderCode = selected?.orderCode;

  useEffect(() => { setTab('payment'); }, [orderCode]);
  useEffect(() => {
    if (!active || purchased || !orderCode) return;
    const controller = new AbortController();
    api.checkoutStatus(orderCode, controller.signal)
      .then(setCheckout).catch(error => { if (!controller.signal.aborted) onError(error); });
    return () => controller.abort();
  }, [active, purchased, orderCode, onError]);
  useEffect(() => {
    if (!active || orderCode || invalidDate) return;
    const controller = new AbortController();
    setBusy(true);
    const timer = setTimeout(() => {
      api.browseOrders({ ...filters, status: fixedStatus || filters.status, page, sort }, controller.signal)
        .then(setData).catch(error => { if (!controller.signal.aborted) onError(error); })
        .finally(() => { if (!controller.signal.aborted) setBusy(false); });
    }, 300);
    return () => { clearTimeout(timer); controller.abort(); };
  }, [active, orderCode, filters, fixedStatus, page, sort, invalidDate, onError]);

  function filter(key, value) {
    setPage(1);
    setFilters(previous => ({ ...previous, [key]: value }));
  }

  const details = !purchased && checkout?.orderCode != null && String(checkout.orderCode) === String(orderCode) ? checkout : selected;
  const detailDialog = selected && <ActionDialog title={selected.courseName} onClose={() => onSelect(null)}>
    <p><code>{selected.displayOrderCode ?? selected.orderCode ?? 'Chưa có mã đơn'}</code> · {date(selected.createdAt)} <StatusBadge status={orderStatus(details)} /></p>
    <div className="action-row" aria-label="Thông tin đơn">
      {[['payment', 'Thanh toán'], ['class', 'Lớp học'], ['request', 'Yêu cầu']].map(([key, label]) =>
        <button type="button" className="secondary" aria-pressed={tab === key}
          key={key} onClick={() => setTab(key)}>{label}</button>)}
    </div>
    {tab === 'payment' && <div className="detail-section">
      <p>Học phí <strong className="money">{money(selected.amount)}</strong></p>
      {(selected.preferredShift || selected.preferredDays) && <p>Nguyện vọng: {selected.preferredShift || '—'} · {selected.preferredDays ? selected.preferredDays.split(',').map(day => weekdayLabels[Number(day)] || day).join(' · ') : 'Chưa có lịch'}</p>}
      {details.invoiceId && ['PAID', 'PAID_PENDING_ASSIGNMENT', 'ENROLLED'].includes(details.status) &&
        <button onClick={() => onNavigate('tuition', details.invoiceId)}>Xem hóa đơn</button>}
      {details.status === 'PENDING' && !details.invoiceId && <button onClick={() => onNavigate('courses', selected.orderCode)}>
        {details.transferReported ? 'Xem chi tiết thanh toán' : 'Mở đơn thanh toán'}
      </button>}
    </div>}
    {tab === 'class' && <div className="detail-section">
      {selected.classId ? <button onClick={() => onNavigate('study', selected.classId)}>Mở lớp {selected.classCode}</button>
        : <p>Chưa có lớp được ghi nhận cho đơn này.</p>}
    </div>}
    {tab === 'request' && <div className="detail-section">
      <button onClick={() => onNavigate('requests')}>Xem yêu cầu hủy / bảo lưu của tôi</button>
    </div>}
    <button type="button" className="secondary" onClick={() => onSelect(null)}>Quay lại danh sách</button>
    </ActionDialog>;

  const chips = Object.entries(filters).filter(([, value]) => value);
  return <section className="panel student-filter-panel">
    <h1>{heading}</h1>
    {detailDialog}
    <div className="fields order-filters">
      <label>Tìm đơn<input value={filters.q} maxLength={100}
        placeholder="Mã đăng ký, lớp hoặc hóa đơn" onChange={event => filter('q', event.target.value)} /></label>
      {!fixedStatus && <label>Trạng thái<select value={filters.status} onChange={event => filter('status', event.target.value)}>
        <option value="">Tất cả trạng thái</option>
        {Object.entries(states).map(([value, title]) => <option key={value} value={value}>{title}</option>)}
      </select></label>}
      <label>Từ ngày<input type="date" value={filters.from} onDoubleClick={openDatePicker} onChange={event => filter('from', event.target.value)} /></label>
      <label>Đến ngày<input type="date" value={filters.to} onDoubleClick={openDatePicker} aria-invalid={!!invalidDate}
        aria-describedby={invalidDate ? 'order-date-error' : undefined}
        onChange={event => filter('to', event.target.value)} /></label>
        <label>Sắp xếp<select value={sort} onChange={event => { setSort(event.target.value); setPage(1); }}>
          <option value="newest">Mới nhất</option><option value="oldest">Cũ nhất</option><option value="amount">Học phí cao nhất</option>
        </select></label>
    </div>
    {invalidDate && <p id="order-date-error" role="alert">Ngày kết thúc phải bằng hoặc sau ngày bắt đầu.</p>}
    {chips.length > 0 && <div className="action-row filter-chips">
      {chips.map(([key, value]) => <button key={key} className="secondary"
        aria-label={'Bỏ bộ lọc ' + filterLabels[key]} onClick={() => filter(key, '')}>
        {filterLabels[key]} · {key === 'status' ? states[value] : value} ×
      </button>)}
      <button className="outline" onClick={() => { setFilters(empty); setPage(1); }}>Xóa tất cả</button>
    </div>}
    {!invalidDate && <>
      <div className="results-bar">
        <p role="status">{busy ? 'Đang tìm đăng ký…' : 'Tìm thấy ' + data.total + ' đăng ký'}</p>

      </div>
      {!busy && !data.items.length && <p>Chưa tìm thấy đăng ký. Thử đổi từ khóa hoặc bỏ bớt bộ lọc.</p>}
      {!busy && data.items.length > 0 && <>
        {purchased ? <div className="course-gallery">
          {data.items.map(item => <article className="course-tile" key={item.enrollmentId ?? item.orderCode}>
            <CourseCover src={item.courseImageUrl} />
            <div className="course-tile-body">
              <h2>{item.courseName}</h2>
              {item.courseDescription && <p>{item.courseDescription}</p>}
              <div><StatusBadge status={orderStatus(item)} /></div>
              <div className="action-row">
                {item.classId && <button onClick={() => onNavigate('study', item.classId)}>Vào bài giảng</button>}
                <button className="outline" onClick={() => onSelect(item)}>Xem chi tiết</button>
              </div>
            </div>
          </article>)}
        </div> : <div className="table-scroll"><table className="orders-table">
          <thead><tr><th scope="col">Mã đơn</th><th scope="col">Khóa học</th><th scope="col">Trạng thái</th>
            <th scope="col">Ngày tạo</th><th scope="col" className="money">Học phí</th></tr></thead>
          <tbody>{data.items.map(item => <tr key={item.orderCode}>
            <td><button className="text-button" onClick={() => onSelect(item)}><code>{item.displayOrderCode ?? item.orderCode ?? 'Chưa có mã đơn'}</code></button></td>
            <td>{item.courseName}{item.classCode && <small>{item.classCode}</small>}</td>
            <td><StatusBadge status={orderStatus(item)} /></td><td>{date(item.createdAt)}</td>
            <td className="money">{money(item.amount)}</td>
          </tr>)}</tbody>
        </table></div>}
        <div className="action-row pager">
          <button className="secondary" disabled={data.page <= 1} onClick={() => setPage(data.page - 1)}>Trang trước</button>
          <span>Trang {data.page} / {Math.ceil(data.total / 20)}</span>
          <button className="secondary" disabled={data.page * 20 >= data.total} onClick={() => setPage(data.page + 1)}>Trang sau</button>
        </div>
      </>}
    </>}
  </section>;
}
