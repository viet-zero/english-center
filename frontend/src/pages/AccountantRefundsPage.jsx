import React, { useCallback, useEffect, useMemo, useState } from 'react';
import ActionDialog from '../components/ActionDialog.jsx';
import StatusToast from '../components/StatusToast.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';

const cash = value => Number(value || 0);
const date = value => value ? new Date(value).toLocaleDateString('vi-VN') : '—';
const dateTime = value => value ? new Date(value).toLocaleString('vi-VN') : '—';
const code = id => `YC-${String(id || '').slice(0, 8).toUpperCase()}`;
const creditCode = id => `BL-${String(id || '').slice(0, 8).toUpperCase()}`;
const fold = value => String(value ?? '').toLocaleLowerCase('vi').normalize('NFD').replace(/\p{Diacritic}/gu, '').replaceAll('đ', 'd');

function EmptyState({ title, description }) {
  return <div className="accounting-empty"><span aria-hidden="true">▤</span><strong>{title}</strong><p>{description}</p></div>;
}

function Metric({ icon, label, value, detail }) {
  return <article className="accounting-metric"><span aria-hidden="true">{icon}</span><div><small>{label}</small><strong>{value}</strong>{detail && <small>{detail}</small>}</div></article>;
}

function Table({ className = '', columns, rows, emptyTitle, emptyDescription, renderRow }) {
  if (!rows.length) return <EmptyState title={emptyTitle} description={emptyDescription} />;
  return <div className="accounting-table-wrap"><table className={`accounting-data-table ${className}`}>
    <thead><tr>{columns.map(column => <th scope="col" key={column}>{column}</th>)}</tr></thead>
    <tbody>{rows.map(renderRow)}</tbody>
  </table></div>;
}

export default function AccountantRefundsPage({ onError }) {
  const [data, setData] = useState({ demo: false, items: [] });
  const [retention, setRetention] = useState({ credits: [], uses: [] });
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [tab, setTab] = useState('refunds');
  const [refundStatus, setRefundStatus] = useState('pending');
  const [query, setQuery] = useState('');
  const [selectedRefund, setSelectedRefund] = useState(null);
  const [details, setDetails] = useState(null);

  const refresh = useCallback(async () => {
    const [refundData, balanceData] = await Promise.all([api.studentRefunds(), api.retentionAccounting()]);
    setData(refundData);
    setRetention(balanceData);
  }, []);

  useEffect(() => {
    let active = true;
    Promise.all([api.studentRefunds(), api.retentionAccounting()])
      .then(([refundData, balanceData]) => {
        if (!active) return;
        setData(refundData); setRetention(balanceData);
      })
      .catch(error => { if (active) onError(error); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [onError]);

  const pendingRefunds = data.items.filter(item => item.status === 'APPROVED');
  const completedRefunds = data.items.filter(item => item.status === 'REFUNDED');
  const pendingTotal = pendingRefunds.reduce((sum, item) => sum + cash(item.remainingValue), 0);
  const refundedTotal = completedRefunds.reduce((sum, item) => sum + cash(item.refundedAmount ?? item.remainingValue), 0);
  const retainedTotal = retention.credits.reduce((sum, item) => sum + cash(item.remainingValue), 0);
  const offsetTotal = retention.uses.reduce((sum, item) => sum + cash(item.amount), 0);
  const refundRows = useMemo(() => (refundStatus === 'pending' ? pendingRefunds : completedRefunds).filter(item =>
    fold([code(item.id), item.id, item.fullName, item.studentPhone, item.invoiceCode, item.classCode, item.courseName].join(' ')).includes(fold(query.trim()))),
  [data.items, refundStatus, query]);

  async function reload() {
    setBusy(true); setMessage(''); onError(null);
    try { await refresh(); setMessage('Đã cập nhật số liệu mới nhất.'); }
    catch (error) { onError(error); }
    finally { setBusy(false); }
  }

  async function submitRefund(event) {
    event.preventDefault();
    const form = event.currentTarget;
    if (!form.reportValidity() || !selectedRefund) return;
    const fields = new FormData(form);
    if (!window.confirm(`Xác nhận đã thực hiện hoàn ${money(selectedRefund.remainingValue)} cho ${selectedRefund.fullName}?`)) return;
    setBusy(true); setMessage(''); onError(null);
    try {
      await api.refundStudentRequest(selectedRefund.id, { note: fields.get('note'), method: fields.get('method') });
      setSelectedRefund(null);
      setMessage('Đã ghi nhận hoàn tiền. Hàng chờ và số liệu đã được cập nhật.');
      window.dispatchEvent(new Event('work-queue-refresh'));
      try { await refresh(); }
      catch (error) { setMessage('Đã ghi nhận hoàn tiền nhưng chưa tải lại được danh sách. Hãy thử tải lại.'); onError(error); }
    } catch (error) { onError(error); }
    finally { setBusy(false); }
  }

  function studentCell(item) {
    return <span className="accounting-student-cell"><strong>{item.fullName}</strong><small>{item.studentPhone || '—'}</small></span>;
  }

  const header = <header className="accounting-refunds-header">
    <div><h1>Hoàn tiền &amp; bảo lưu</h1><p>Theo dõi hoàn tiền, số dư bảo lưu và các khoản đối trừ.</p></div>
    <button type="button" className="outline accounting-reload-icon" aria-label="Tải lại số liệu" title="Tải lại" disabled={busy || loading} onClick={reload}>↻</button>
  </header>;

  return <div className="accounting-refunds-page">
    {header}
    {message && <StatusToast onClose={() => setMessage('')}>{message}</StatusToast>}
    <section className="accounting-metrics" aria-label="Tổng quan hoàn tiền và bảo lưu">
      <Metric icon="↗" label="Chờ hoàn tiền" value={loading ? '—' : money(pendingTotal)} detail={loading ? 'Đang tải' : `${pendingRefunds.length} yêu cầu`} />
      <Metric icon="✓" label="Đã hoàn tiền" value={loading ? '—' : money(refundedTotal)} detail={loading ? 'Đang tải' : `${completedRefunds.length} yêu cầu`} />
      <Metric icon="₫" label="Số dư bảo lưu" value={loading ? '—' : money(retainedTotal)} detail={loading ? 'Đang tải' : `${retention.credits.length} khoản`} />
      <Metric icon="⇄" label="Đã đối trừ" value={loading ? '—' : money(offsetTotal)} detail={loading ? 'Đang tải' : `${retention.uses.length} lần`} />
    </section>

    <section className="accounting-refunds-workspace">
      <div className="accounting-refunds-tabs" role="tablist" aria-label="Nghiệp vụ kế toán">
        {[[ 'refunds', 'Hoàn tiền', pendingRefunds.length ], [ 'retention', 'Bảo lưu', retention.credits.length ], [ 'offsets', 'Đối trừ', retention.uses.length ]].map(([value, label, count]) =>
          <button type="button" role="tab" key={value} aria-selected={tab === value} className={tab === value ? 'is-active' : ''} onClick={() => setTab(value)}>{label}<span>{loading ? '—' : count}</span></button>)}
      </div>

      {tab === 'refunds' && <section className="accounting-tab-panel" aria-labelledby="accounting-refunds-title">
        <div className="accounting-panel-heading"><div><h2 id="accounting-refunds-title">Danh sách hoàn tiền</h2><p>Yêu cầu Đào tạo đã duyệt cần kế toán hoàn tất.</p></div></div>
        {!data.demo && <p className="accounting-mode-note">Chế độ ghi nhận hoàn tiền demo đang tắt. Các khoản chưa hoàn có thể xem tại đây nhưng không thể ghi nhận hoàn trong hệ thống.</p>}
        <div className="accounting-refund-filters">
          <div className="accounting-status-tabs" role="group" aria-label="Trạng thái hoàn tiền">
            {[[ 'pending', 'Chờ hoàn tiền', pendingRefunds.length ], [ 'done', 'Đã hoàn tiền', completedRefunds.length ]].map(([value, label, count]) =>
              <button type="button" key={value} className={refundStatus === value ? 'is-active' : ''} aria-pressed={refundStatus === value} onClick={() => setRefundStatus(value)}>{label}<span>{count}</span></button>)}
          </div>
          <label>Tìm học viên, điện thoại, hóa đơn hoặc lớp<input value={query} onChange={event => setQuery(event.target.value)} placeholder="Nhập tên, số điện thoại, mã hóa đơn hoặc lớp" /></label>
        </div>
        {loading ? <EmptyState title="Đang tải yêu cầu hoàn tiền" description="Đang lấy danh sách từ hệ thống." /> : <Table className="refund-table" columns={['Mã yêu cầu', 'Học viên', 'Khóa học / lớp', 'Mã hóa đơn', 'Thực đóng', 'Cần hoàn', 'Ngày duyệt', 'Trạng thái', 'Thao tác']}
          rows={refundRows} emptyTitle={refundStatus === 'pending' ? 'Không có khoản chờ hoàn' : 'Chưa có khoản hoàn tất'} emptyDescription={refundStatus === 'pending' ? 'Yêu cầu đã được Đào tạo duyệt sẽ xuất hiện ở đây.' : 'Các khoản kế toán đã xác nhận hoàn sẽ xuất hiện ở đây.'}
          renderRow={item => <tr key={item.id}>
            <td data-label="Mã yêu cầu"><code>{code(item.id)}</code></td>
            <td data-label="Học viên">{studentCell(item)}</td>
            <td data-label="Khóa học / lớp"><strong>{item.courseName || '—'}</strong><small>{item.classCode || 'Chưa xếp lớp'}</small></td>
            <td data-label="Mã hóa đơn"><code>{item.invoiceCode || '—'}</code></td>
            <td data-label="Thực đóng" className="accounting-money">{money(item.paidAmount)}</td>
            <td data-label="Cần hoàn" className="accounting-money">{money(item.refundedAmount ?? item.remainingValue)}</td>
            <td data-label="Ngày duyệt">{date(item.reviewedAt)}</td>
            <td data-label="Trạng thái"><span className={`accounting-state ${item.status === 'REFUNDED' ? 'is-done' : 'is-pending'}`}>{item.status === 'REFUNDED' ? 'Kế toán đã hoàn tiền' : 'Đào tạo đã duyệt · Chờ hoàn tiền'}</span></td>
            <td data-label="Thao tác">{item.status === 'APPROVED'
              ? <button type="button" title={!data.demo ? 'Chỉ ghi nhận hoàn tiền trong chế độ demo.' : undefined} disabled={!data.demo || busy} onClick={() => setSelectedRefund(item)}>Tạo phiếu chi</button>
              : <button type="button" className="outline" onClick={() => setDetails({ type: 'refund', item })}>Xem chi tiết</button>}</td>
          </tr>} />}
      </section>}

      {tab === 'retention' && <section className="accounting-tab-panel" aria-labelledby="accounting-retention-title">
        <div className="accounting-panel-heading"><div><h2 id="accounting-retention-title">Sổ giá trị bảo lưu</h2><p>Chỉ theo dõi số dư và lịch sử; giá trị không thể chỉnh sửa tại đây.</p></div></div>
        {loading ? <EmptyState title="Đang tải số dư bảo lưu" description="Đang lấy dữ liệu từ hệ thống." /> : <Table className="retention-table" columns={['Học viên', 'Khóa học gốc', 'Mã bảo lưu', 'Giá trị ban đầu', 'Đã sử dụng', 'Còn lại', 'Ngày bảo lưu', 'Hết hạn', 'Trạng thái', 'Chi tiết']}
          rows={retention.credits} emptyTitle="Chưa có khoản bảo lưu" emptyDescription="Khoản bảo lưu được tạo sau khi yêu cầu của học viên được duyệt."
          renderRow={item => <tr key={item.id}>
            <td data-label="Học viên">{studentCell(item)}</td><td data-label="Khóa học gốc">{item.sourceCourse || '—'}</td>
            <td data-label="Mã bảo lưu"><code>{creditCode(item.id)}</code></td><td data-label="Giá trị ban đầu" className="accounting-money">{money(item.originalValue)}</td>
            <td data-label="Đã sử dụng" className="accounting-money">{money(item.usedValue)}</td><td data-label="Còn lại" className="accounting-money">{money(item.remainingValue)}</td>
            <td data-label="Ngày bảo lưu">{date(item.createdAt)}</td><td data-label="Hết hạn">{date(item.expiresAt)}</td>
            <td data-label="Trạng thái"><span className={`accounting-state ${item.status === 'AVAILABLE' || item.status === 'PARTIAL' ? 'is-pending' : 'is-done'}`}>{item.status === 'AVAILABLE' ? 'Còn hiệu lực' : item.status === 'PARTIAL' ? 'Đã dùng một phần' : item.status === 'EXPIRED' ? 'Hết hạn' : 'Đã sử dụng hết'}</span></td>
            <td data-label="Chi tiết"><button type="button" className="outline" onClick={() => setDetails({ type: 'credit', item })}>Xem</button></td>
          </tr>} />}
      </section>}

      {tab === 'offsets' && <section className="accounting-tab-panel" aria-labelledby="accounting-offsets-title">
        <div className="accounting-panel-heading"><div><h2 id="accounting-offsets-title">Lịch sử đối trừ</h2><p>Giá trị đối trừ đã ghi nhận, không tạo giao dịch thu tiền giả.</p></div></div>
        {loading ? <EmptyState title="Đang tải lịch sử đối trừ" description="Đang lấy dữ liệu từ hệ thống." /> : <Table className="offset-table" columns={['Học viên', 'Khoản bảo lưu nguồn', 'Khóa học mới', 'Học phí khóa mới', 'Đã đối trừ', 'Cần đóng thêm', 'Ngày thực hiện', 'Trạng thái', 'Chi tiết']}
          rows={retention.uses} emptyTitle="Chưa có khoản đối trừ" emptyDescription="Các lần dùng bảo lưu để học khóa mới sẽ xuất hiện tại đây."
          renderRow={item => <tr key={item.id}>
            <td data-label="Học viên">{studentCell(item)}</td><td data-label="Khoản bảo lưu nguồn"><code>{creditCode(item.retentionId)}</code><small>{item.sourceCourse}</small></td>
            <td data-label="Khóa học mới">{item.targetCourse || '—'}</td><td data-label="Học phí khóa mới" className="accounting-money">{money(item.targetTuition)}</td>
            <td data-label="Đã đối trừ" className="accounting-money">{money(item.amount)}</td><td data-label="Cần đóng thêm" className="accounting-money">{money(item.remainingReceivable)}</td>
            <td data-label="Ngày thực hiện">{dateTime(item.usedAt)}</td><td data-label="Trạng thái"><span className={`accounting-state ${cash(item.remainingReceivable) > 0 ? 'is-pending' : 'is-done'}`}>{cash(item.remainingReceivable) > 0 ? 'Chờ đóng thêm' : 'Đã đủ học phí'}</span></td>
            <td data-label="Chi tiết"><button type="button" className="outline" onClick={() => setDetails({ type: 'offset', item })}>Xem</button></td>
          </tr>} />}
      </section>}
    </section>

    {selectedRefund && <ActionDialog title={`Tạo phiếu chi · ${code(selectedRefund.id)}`} busy={busy} onClose={() => setSelectedRefund(null)}>
      <div className="accounting-refund-confirm-details">
        <div><small>Học viên</small><strong>{selectedRefund.fullName}</strong><span>{selectedRefund.studentPhone || '—'}</span></div>
        <div><small>Khóa / lớp · hóa đơn</small><strong>{selectedRefund.courseName || '—'} · {selectedRefund.classCode || 'Chưa xếp lớp'}</strong><span>{selectedRefund.invoiceCode || '—'}</span></div>
        <div><small>Thực đóng</small><strong>{money(selectedRefund.paidAmount)}</strong></div>
        <div><small>Đào tạo đã duyệt hoàn</small><strong>{money(selectedRefund.remainingValue)}</strong></div>
      </div>
      <p className="accounting-mode-note">Mở phiếu này chưa ghi nhận đã hoàn. Chỉ xác nhận ở bước cuối sau khi tiền đã được chi trả cho học viên.</p>
      <form className="accounting-refund-form" onSubmit={submitRefund}>
        <label>Phương thức hoàn<select name="method" required><option value="BANK_TRANSFER">Chuyển khoản</option><option value="CASH">Tiền mặt</option></select></label>
        <label>Chứng từ / ghi chú<input name="note" required maxLength={1000} placeholder="Mã giao dịch, phiếu chi hoặc nội dung đối soát" /></label>
        <label className="check accounting-refund-ack"><input type="checkbox" required />Tôi xác nhận khoản tiền trên đã được hoàn cho học viên.</label>
        <div className="action-row"><button type="submit" className="danger" disabled={busy}>{busy ? 'Đang ghi nhận…' : 'Xác nhận đã hoàn tiền'}</button><button type="button" className="outline" disabled={busy} onClick={() => setSelectedRefund(null)}>Để sau</button></div>
      </form>
    </ActionDialog>}

    {details && <ActionDialog title={details.type === 'refund' ? `Chi tiết hoàn tiền · ${code(details.item.id)}` : details.type === 'credit' ? `Chi tiết bảo lưu · ${creditCode(details.item.id)}` : `Chi tiết đối trừ · ${creditCode(details.item.retentionId)}`} onClose={() => setDetails(null)}>
      {details.type === 'refund' && <dl className="accounting-detail-grid">
        <div><dt>Học viên</dt><dd>{details.item.fullName} · {details.item.studentPhone}</dd></div><div><dt>Trạng thái Đào tạo</dt><dd>Đã duyệt · {dateTime(details.item.reviewedAt)}</dd></div>
        <div><dt>Khóa / lớp</dt><dd>{details.item.courseName} · {details.item.classCode || 'Chưa xếp lớp'}</dd></div><div><dt>Hóa đơn</dt><dd>{details.item.invoiceCode}</dd></div>
        <div><dt>Thực đóng</dt><dd>{money(details.item.paidAmount)}</dd></div><div><dt>Số tiền hoàn</dt><dd>{money(details.item.refundedAmount ?? details.item.remainingValue)}</dd></div>
        {details.item.refundMethod && <div><dt>Phương thức</dt><dd>{details.item.refundMethod === 'CASH' ? 'Tiền mặt' : 'Chuyển khoản'}</dd></div>}
        {details.item.refundNote && <div className="accounting-detail-grid__wide"><dt>Chứng từ / ghi chú</dt><dd>{details.item.refundNote}</dd></div>}
      </dl>}
      {details.type === 'credit' && <dl className="accounting-detail-grid">
        <div><dt>Học viên</dt><dd>{details.item.fullName}</dd></div><div><dt>Khóa học gốc</dt><dd>{details.item.sourceCourse}</dd></div>
        <div><dt>Mã bảo lưu</dt><dd>{creditCode(details.item.id)}</dd></div><div><dt>Ngày bảo lưu / duyệt</dt><dd>{dateTime(details.item.approvedAt || details.item.createdAt)}</dd></div>
        <div><dt>Giá trị ban đầu</dt><dd>{money(details.item.originalValue)}</dd></div><div><dt>Đã sử dụng</dt><dd>{money(details.item.usedValue)}</dd></div>
        <div><dt>Số dư còn lại</dt><dd>{money(details.item.remainingValue)}</dd></div><div><dt>Ngày hết hạn</dt><dd>{date(details.item.expiresAt)}</dd></div>
        <div><dt>Trạng thái</dt><dd>{details.item.status}</dd></div>
      </dl>}
      {details.type === 'offset' && <dl className="accounting-detail-grid">
        <div><dt>Học viên</dt><dd>{details.item.fullName}</dd></div><div><dt>Khoản bảo lưu nguồn</dt><dd>{creditCode(details.item.retentionId)} · {details.item.sourceCourse}</dd></div>
        <div><dt>Khóa học mới</dt><dd>{details.item.targetCourse}</dd></div><div><dt>Hóa đơn</dt><dd>{details.item.invoiceCode}</dd></div>
        <div><dt>Học phí khóa mới</dt><dd>{money(details.item.targetTuition)}</dd></div><div><dt>Đã đối trừ</dt><dd>{money(details.item.amount)}</dd></div>
        <div><dt>Còn phải đóng</dt><dd>{money(details.item.remainingReceivable)}</dd></div><div><dt>Ngày thực hiện</dt><dd>{dateTime(details.item.usedAt)}</dd></div>
        <div><dt>Trạng thái hóa đơn</dt><dd>{details.item.invoiceStatus}</dd></div>
      </dl>}
    </ActionDialog>}
  </div>;
}
