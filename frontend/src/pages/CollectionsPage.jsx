import React, { useEffect, useState } from 'react';
import PaginatedTable from '../components/PaginatedTable.jsx';
import { api } from '../services/api.js';
import { invoiceCode } from '../services/invoiceCode.js';
import { money } from './TuitionPage.jsx';
import CashHandover from './CashHandover.jsx';

const methodName = method => method === 'CASH' ? 'Tiền mặt' : 'Chuyển khoản';
const time = value => new Date(value).toLocaleString('vi-VN');

export default function CollectionsPage({ onError }) {
  const [year, setYear] = useState(new Date().getFullYear());
  const [receiptPage, setReceiptPage] = useState(1);
  const [data, setData] = useState(null);
  useEffect(() => {
    let active = true;
    api.yearlyCollections(year, receiptPage).then(result => { if (active) setData(result); })
      .catch(error => { if (active) onError(error); });
    return () => { active = false; };
  }, [year, receiptPage, onError]);

  return <section className="panel">
    <h1>Quản lý thu học phí</h1>
    <CashHandover scope="accounting" onError={onError} />
    <label>Năm báo cáo<select value={year} onChange={event => { setData(null); setYear(Number(event.target.value)); setReceiptPage(1); }}>
      {Array.from({ length: 10 }, (_, i) => new Date().getFullYear() - i).map(value => <option key={value}>{value}</option>)}
    </select></label>
    {data?.year === year && <dl className="totals detail-section">
      {[['Tổng thu học phí năm ' + year, 'total'], ['Tiền mặt', 'cash'], ['Chuyển khoản', 'transfer']].map(([label, key]) =>
        <div key={key}><dt>{label}</dt><dd>{money(data.summary[key])}</dd></div>)}
    </dl>}
    <h2>Lịch sử giao dịch thu học phí</h2>
    {data && <PaginatedTable key={year} label="Giao dịch thu trong năm" rows={data.receipts} rowKey={row => row.id}
      empty="Chưa có giao dịch thu trong năm này." columns={[
        { label: 'Người thu / nguồn', render: row => row.staffName ?? 'Hệ thống thanh toán' },
        { label: 'Tài khoản', render: row => row.username ?? '—' },
        { label: 'Thời điểm', render: row => time(row.receivedAt) },
        { label: 'Hóa đơn', render: row => <code>{invoiceCode(row.invoiceNumber)}</code> },
        { label: 'Phương thức', render: row => methodName(row.method) },
        { label: 'Số tiền', render: row => money(row.amount) },
      ]} />}
    {data?.summary.receiptCount > 20 && <div className="action-row pager">
      <button type="button" className="secondary" disabled={receiptPage <= 1} onClick={() => setReceiptPage(page => page - 1)}>Trang trước</button>
      <span>Trang {receiptPage}/{Math.ceil(data.summary.receiptCount / 20)}</span>
      <button type="button" className="secondary" disabled={receiptPage * 20 >= data.summary.receiptCount}
        onClick={() => setReceiptPage(page => page + 1)}>Trang sau</button>
    </div>}
  </section>;
}
