import React, { useCallback, useEffect, useRef, useState } from 'react';
import PaginatedTable from '../components/PaginatedTable.jsx';
import ResolveExceptionModal from './ResolveExceptionModal.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';

const resolutions = {
  TRANSFER: 'Đã chuyển lớp',
  ADJUST: 'Đã đối soát chênh lệch',
  REFUND_DEMO: 'Đã ghi nhận hoàn tiền demo',
  REFUND_CONFIRMED: 'Đã xác nhận hoàn tiền',
};
const time = value => value ? new Date(value).toLocaleString('vi-VN') : '—';
const identityColumns = [
  { label: 'Mã đơn', render: item => item.orderCode },
  { label: 'Mã GD', render: item => <code>{item.reference}</code> },
  { label: 'Học viên', render: item => item.studentName ?? item.studentId },
  { label: 'Lý do sự cố', render: item => item.reason },
];

export default function OnlineReconciliationPage({ onError }) {
  const [tab, setTab] = useState('pending');
  const [reviews, setReviews] = useState(null);
  const [unmatched, setUnmatched] = useState([]);
  const [selected, setSelected] = useState(null);
  const [notice, setNotice] = useState('');
  const revision = useRef(0);

  const refresh = useCallback(async () => {
    const request = ++revision.current;
    try {
      const [items, events] = await Promise.all([api.paymentReviews(), api.unmatchedPayments()]);
      if (request === revision.current) { setReviews(items); setUnmatched(events); }
    } catch (error) {
      if (request === revision.current) { setReviews(current => current ?? []); onError(error); }
    }
  }, [onError]);

  useEffect(() => {
    refresh();
    const timer = setInterval(refresh, 10000);
    return () => { clearInterval(timer); revision.current++; };
  }, [refresh]);

  function resolved(item, action, note) {
    setReviews(current => current.map(row =>
      !row.resolution && (row.reference === item.reference || (action === 'ADJUST' && row.orderCode === item.orderCode))
        ? { ...row, resolution: action, resolutionNote: note, resolvedAt: new Date().toISOString() } : row));
    setSelected(null);
    setNotice('Đã xử lý giao dịch ' + item.reference + '.');
    refresh();
  }

  const pending = (reviews ?? []).filter(item => !item.resolution);
  const history = (reviews ?? []).filter(item => item.resolution)
    .sort((first, second) => (second.resolvedAt ?? '').localeCompare(first.resolvedAt ?? ''));
  return <section className="panel accounting-workspace">
    <h1>Giao dịch và đối soát online</h1>
    <div className="action-row" aria-label="Nhóm đối soát">
      <button type="button" className="secondary" aria-pressed={tab === 'pending'} onClick={() => setTab('pending')}>
        Cần xử lý ngoại lệ ({pending.length})
      </button>
      <button type="button" className="secondary" aria-pressed={tab === 'history'} onClick={() => setTab('history')}>
        Lịch sử đối soát
      </button>
    </div>
    {notice && <p role="status">{notice}</p>}
    <div className="accounting-results" tabIndex={0} aria-label={tab === 'pending' ? 'Giao dịch chờ xử lý' : 'Lịch sử đối soát'}>
      {!reviews && <p role="status">Đang tải giao dịch…</p>}
      {reviews && (tab === 'pending' ? <>
        <PaginatedTable label="Giao dịch cần xử lý" rows={pending} rowKey={item => item.reference} empty="Chưa có giao dịch cần xử lý."
          columns={[...identityColumns,
            { label: 'Đã nhận / phải thu', render: item => money(item.receivedAmount) + ' / ' + money(item.expectedAmount) },
            { label: 'Thao tác', render: item => <button type="button" className="outline" onClick={() => setSelected(item)}>Giải quyết ngoại lệ</button> },
          ]} />
        {unmatched.length > 0 && <>
          <h2>Giao dịch SePay chưa khớp đơn ({unmatched.length})</h2>
          <PaginatedTable label="Giao dịch SePay chưa khớp đơn" rows={unmatched} rowKey={item => item.transactionId}
            columns={[
              { label: 'Mã giao dịch', render: item => item.transactionId },
              { label: 'Số tiền', className: 'money', render: item => money(item.amount) },
              { label: 'Nội dung', render: item => item.content },
              { label: 'Tham chiếu ngân hàng', render: item => item.bankReference || '—' },
            ]} />
        </>}
      </> : <PaginatedTable label="Lịch sử đối soát" rows={history} rowKey={item => item.reference} empty="Chưa có giao dịch đã xử lý."
        columns={[...identityColumns,
          { label: 'Kết quả xử lý và người thực hiện', render: item => <>
            <strong>{resolutions[item.resolution] ?? item.resolution}</strong>
            {Number(item.refundAmount) > 0 && <small>Hoàn phần thừa {money(item.refundAmount)} {item.refundReference}</small>}
            <small>{item.resolutionNote}</small>
            <small>{item.resolvedByName ?? item.resolvedBy ?? '—'}</small>
          </> },
          { label: 'Thời điểm', render: item => time(item.resolvedAt) },
        ]} />)}
    </div>
    {selected && <ResolveExceptionModal key={selected.reference} item={selected} onClose={() => setSelected(null)}
      onResolved={resolved} onError={onError} />}
  </section>;
}
