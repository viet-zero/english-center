import React, { useEffect, useRef, useState } from 'react';
import { Bar, CartesianGrid, ComposedChart, Legend, Line, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import ActionDialog from '../components/ActionDialog.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';

const methods = { CASH: 'Tiền mặt', BANK_TRANSFER: 'Chuyển khoản' };
const statuses = { RECORDED: 'Đã ghi nhận', REFUNDED: 'Đã hoàn tiền', REVIEW: 'Chờ đối soát' };
const presets = [['today', 'Hôm nay'], ['week', '7 ngày qua'], ['month', 'Tháng này'], ['quarter', 'Quý này']];
const dateKey = date => [date.getFullYear(), date.getMonth() + 1, date.getDate()]
  .map(value => String(value).padStart(2, '0')).join('-');
const dateText = value => value.split('-').reverse().join('/');
const weekday = value => new Intl.DateTimeFormat('vi-VN', { weekday: 'long' }).format(new Date(value + 'T12:00:00'));
const dateTime = value => new Date(value).toLocaleString('vi-VN');

function dateRange(preset) {
  const today = new Date();
  const start = new Date(today);
  if (preset === 'week') start.setDate(start.getDate() - 6);
  else if (preset === 'month') start.setDate(1);
  else if (preset === 'quarter') start.setFullYear(today.getFullYear(), Math.floor(today.getMonth() / 3) * 3, 1);
  return { from: dateKey(start), to: dateKey(today) };
}

function ReportDate({ label, value, onChange }) {
  const [text, setText] = useState(null);
  const calendar = useRef(null);

  function edit(event) {
    const input = event.currentTarget;
    setText(input.value);
    const match = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(input.value);
    const iso = match ? [match[3], match[2], match[1]].join('-') : '';
    const date = new Date(iso + 'T12:00:00');
    if (iso && !Number.isNaN(date.getTime()) && dateKey(date) === iso) {
      onChange(iso);
      input.setCustomValidity('');
    } else input.setCustomValidity('Nhập ngày theo dạng DD/MM/YYYY.');
  }

  return <div className="report-date">
    <label>{label}
      <input inputMode="numeric" value={text ?? weekday(value) + ', ' + dateText(value)}
        onFocus={event => { setText(dateText(value)); event.currentTarget.select(); }}
        onBlur={event => { if (event.currentTarget.validity.valid) setText(null); }} onChange={edit} />
    </label>
    <input ref={calendar} className="report-native-date" type="date" tabIndex={-1}
      aria-label={'Lịch ' + label.toLowerCase()} value={value} onChange={event => {
        if (event.target.value) { onChange(event.target.value); setText(null); event.target.parentElement.querySelector('label input').setCustomValidity(''); }
      }} />
    <button type="button" className="outline" aria-label={'Mở lịch ' + label.toLowerCase()} onClick={() => {
      if (typeof calendar.current.showPicker === 'function') calendar.current.showPicker();
      else { calendar.current.focus(); calendar.current.click(); }
    }}>▦</button>
  </div>;
}

const transactionHeaders = ['Ngày/Giờ', 'Mã đơn', 'Mã giao dịch', 'Học viên', 'Hình thức', 'Tiền nhận', 'Tiền hoàn', 'Thu ròng', 'Trạng thái', 'Hóa đơn', 'Nhân viên đăng ký hộ', 'Nhân viên thu'];
const exportRow = item => [
  dateTime(item.eventAt), String(item.orderCode ?? ''), item.reference, item.studentName ?? '',
  methods[item.method] ?? item.method, Number(item.received), Number(item.refunded), Number(item.net),
  statuses[item.status] ?? item.status, item.invoiceCode ?? '', item.registeredBy ?? '', item.collectedBy ?? '',
];

function RevenueStats({ summary }) {
  const gross = Number(summary.received);
  const cash = Number(summary.cashReceived);
  const bank = gross - cash;
  return <div className="revenue-kpis">
    {[
      ['↙', 'Tổng tiền nhận', summary.received, 'Tổng thu thực tế trong kỳ'],
      ['↗', 'Tổng hoàn tiền', summary.refunded, 'Tiền mặt và chuyển khoản'],
      ['₫', 'Thu ròng', summary.netReceived, 'Tổng tiền nhận trừ tiền hoàn'],
    ].map(([icon, label, value, caption], i) => <article key={label} className={'revenue-kpi ' + (i === 2 ? 'net' : '')}>
      <span className={'revenue-kpi-icon tone-' + i} aria-hidden="true">{icon}</span>
      <h2>{label}</h2><strong>{money(value)}</strong><small>{caption}</small>
    </article>)}
    <article className="revenue-kpi">
      <span className="revenue-kpi-icon tone-0" aria-hidden="true">▤</span><h2>Phương thức thu</h2>
      {[['Tiền mặt', cash], ['Chuyển khoản / online', bank]].map(([name, amount]) => <div className="revenue-method" key={name}>
        <span>{name} <strong>{money(amount)}</strong></span>
        <progress aria-label={name} max={gross || 1} value={Math.max(0, amount)} />
      </div>)}
    </article>
  </div>;
}

export default function RevenuePage({ onError }) {
  const [range, setRange] = useState(() => dateRange('month'));
  const [appliedRange, setAppliedRange] = useState(range);
  const [preset, setPreset] = useState('month');
  const [report, setReport] = useState(null);
  const [query, setQuery] = useState('');
  const [table, setTable] = useState({ items: [], page: 1, total: 0 });
  const [page, setPage] = useState(1);
  const [busy, setBusy] = useState(true);
  const [exporting, setExporting] = useState(false);
  const [tableBusy, setTableBusy] = useState(false);
  const [detail, setDetail] = useState(null);
  const [invoice, setInvoice] = useState(null);
  const [invoiceError, setInvoiceError] = useState(false);

  function load(next) {
    if (next.from > next.to) {
      onError(new Error('Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.'));
      return;
    }
    setAppliedRange({ ...next });
  }

  useEffect(() => {
    let active = true;
    setBusy(true);
    onError(null);
    api.revenue(appliedRange.from, appliedRange.to)
      .then(value => { if (active) { setReport(value); setPage(1); } })
      .catch(error => { if (active) onError(error); })
      .finally(() => { if (active) setBusy(false); });
    return () => { active = false; };
  }, [appliedRange, onError]);

  useEffect(() => {
    if (!report) return;
    let active = true;
    setTableBusy(true);
    const timer = setTimeout(() => {
      api.revenueTransactions(report.from, report.to, query.trim(), page).then(value => {
        if (active) setTable(value);
      }).catch(error => { if (active) onError(error); }).finally(() => { if (active) setTableBusy(false); });
    }, 200);
    return () => { active = false; clearTimeout(timer); };
  }, [report, query, page, onError]);

  useEffect(() => {
    if (!detail?.invoiceId) return;
    let active = true;
    api.revenueInvoice(detail.invoiceId).then(value => { if (active) setInvoice(value); })
      .catch(() => { if (active) setInvoiceError(true); });
    return () => { active = false; };
  }, [detail]);

  async function exportExcel() {
    setExporting(true);
    try {
      const { saveRevenueWorkbook } = await import('../services/revenueWorkbook.js');
      const summary = [['Ngày', 'Tiền nhận', 'Tiền hoàn', 'Thu ròng'],
        ...report.days.map(item => [item.day, Number(item.received), Number(item.refunded), Number(item.netReceived)]),
        ['Tổng', Number(report.summary.received), Number(report.summary.refunded), Number(report.summary.netReceived)]];
      const details = [transactionHeaders];
      let next = 1;
      let result;
      do {
        result = await api.revenueTransactions(report.from, report.to, query.trim(), next);
        result.items.forEach(item => details.push(exportRow(item)));
        next += 1;
      } while (next <= Math.ceil(result.total / 20) && next > result.page);
      saveRevenueWorkbook('doanh-thu-' + report.from + '-' + report.to + '.xlsx', summary, details);
    } catch (error) { onError(error); }
    finally { setExporting(false); }
  }

  const suggestions = [...new Set(table.items.flatMap(item => [item.reference, item.studentName, item.invoiceCode]).filter(Boolean))];
  return <section className="panel revenue-report">
    <h1>Báo cáo doanh thu và hoàn tiền</h1>
    <form className="revenue-toolbar" onSubmit={event => { event.preventDefault(); load(range); }}>
      <div className="revenue-filters">
        <ReportDate key={'from-' + preset} label="Từ ngày" value={range.from}
          onChange={from => setRange(previous => ({ ...previous, from }))} />
        <ReportDate key={'to-' + preset} label="Đến ngày" value={range.to}
          onChange={to => setRange(previous => ({ ...previous, to }))} />
        <label>Tìm giao dịch<input type="search" list="revenue-suggestions" value={query} maxLength={100}
          placeholder="Mã giao dịch, học viên, hóa đơn" onChange={event => { setQuery(event.target.value); setPage(1); }} /></label>
        <datalist id="revenue-suggestions">{suggestions.map(value => <option key={value} value={value} />)}</datalist>
      </div>
      <div className="revenue-toolbar-actions">
        <div className="action-row filter-chips" aria-label="Chọn nhanh kỳ báo cáo">
          {presets.map(([id, title]) => <button key={id} type="button" className="secondary" aria-pressed={id === preset}
            disabled={busy} onClick={() => { const next = dateRange(id); setPreset(id); setRange(next); load(next); }}>{title}</button>)}
        </div>
        <div className="action-row">
          <button disabled={busy}>Xem báo cáo</button>
          <button className="outline revenue-excel" type="button" disabled={!report || busy || exporting}
            onClick={exportExcel}>{exporting ? 'Đang xuất…' : 'Xuất Excel'}</button>
          <button className="secondary" type="button" disabled={!report || busy} onClick={() => {
            document.body.classList.add('print-revenue');
            try { window.print(); } finally { document.body.classList.remove('print-revenue'); }
          }}>Xuất PDF / In</button>
        </div>
      </div>
    </form>
    {busy && <p role="status">Đang tải báo cáo…</p>}
    {report && <>
      <p className="revenue-period">Kỳ báo cáo <strong>{dateText(report.from)} – {dateText(report.to)}</strong></p>
      <RevenueStats summary={report.summary} />
      {Number(report.summary.pendingReview) > 0 && <p>Đang đối soát trong kỳ: <strong>{money(report.summary.pendingReview)}</strong>.</p>}
      <div className="revenue-workspace">
      <section className="revenue-chart">
        <h2>Biến động dòng tiền theo ngày</h2>
        {report.days.length ? <div className="revenue-chart-plot"><ResponsiveContainer width="100%" height="100%">
          <ComposedChart data={report.days} accessibilityLayer>
            <CartesianGrid stroke="var(--line)" vertical={false} />
            <XAxis dataKey="day" tickFormatter={value => dateText(String(value)).slice(0, 5)} />
            <YAxis width={95} tickFormatter={value => Number(value).toLocaleString('vi-VN')} />
            <Tooltip formatter={value => money(value)} labelFormatter={dateText} />
            <Legend />
            <Bar dataKey="received" name="Tiền nhận" fill="#2563eb" />
            <Bar dataKey="refunded" name="Tiền hoàn" fill="#f97316" />
            <Line type="monotone" dataKey="netReceived" name="Thu ròng" stroke="#dc2626" strokeWidth={2.5} />
          </ComposedChart>
        </ResponsiveContainer></div> : <p>Không có giao dịch trong kỳ đã chọn.</p>}
      </section>
      <section className="revenue-transactions">
      <h2>Giao dịch chi tiết</h2>
      {tableBusy ? <p role="status">Đang tải giao dịch…</p> : <>
        <p>{table.total} giao dịch{query.trim() ? ' phù hợp' : ''}</p>
        {table.items.length > 0 && <div className="table-scroll"><table className="orders-table">
          <thead><tr>{['Ngày/Giờ', 'Mã đơn / Giao dịch', 'Học viên', 'Hình thức', 'Tiền nhận', 'Tiền hoàn', 'Thu ròng', 'Trạng thái', 'Nhân viên đăng ký hộ', 'Nhân viên thu', 'Thao tác']
            .map(label => <th scope="col" key={label}>{label}</th>)}</tr></thead>
          <tbody>{table.items.map(item => <tr key={item.id}>
            <td>{dateTime(item.eventAt)}</td><td>{item.orderCode ?? '—'}<small>{item.reference}</small></td>
            <td>{item.studentName ?? '—'}</td><td>{methods[item.method] ?? item.method}</td>
            <td className="money">{money(item.received)}</td><td className="money">{money(item.refunded)}</td>
            <td className="money">{money(item.net)}</td><td>{statuses[item.status] ?? item.status}</td>
            <td>{item.registeredBy || '—'}</td><td>{item.collectedBy || '—'}</td>
            <td><button className="outline" onClick={() => { setInvoice(null); setInvoiceError(false); setDetail(item); }}>Chi tiết</button></td>
          </tr>)}</tbody>
        </table></div>}
        {table.total > 20 && <div className="action-row pager">
          <button className="secondary" disabled={table.page <= 1} onClick={() => setPage(table.page - 1)}>Trang trước</button>
          <span>Trang {table.page}/{Math.ceil(table.total / 20)}</span>
          <button className="secondary" disabled={table.page * 20 >= table.total} onClick={() => setPage(table.page + 1)}>Trang sau</button>
        </div>}
      </>}
      </section></div>
    </>}
    {detail && <ActionDialog title="Chi tiết giao dịch" onClose={() => setDetail(null)}>
      <dl className="totals">{transactionHeaders.map((label, i) => <div key={label}><dt>{label}</dt>
        <dd>{i >= 5 && i <= 7 ? money(exportRow(detail)[i]) : exportRow(detail)[i] || '—'}</dd></div>)}</dl>
      {detail.invoiceId && <>
        <h3>Hóa đơn</h3>
        {invoiceError ? <p>Chưa tải được hóa đơn.</p> : invoice ? <>
          <p>{invoice.invoice.invoiceCode} · Đã thu <strong>{money(invoice.invoice.totalPaid)}</strong> · Còn thiếu {money(invoice.invoice.remainingAmount)}</p>
          {invoice.history.length > 0 && <ul>{invoice.history.map(item =>
            <li key={item.reference + item.status}>{dateTime(item.eventAt)} · {methods[item.method] ?? item.method} · {money(item.amount)}{item.status === 'REFUNDED' ? ' · Hoàn tiền' : ''}</li>)}</ul>}
        </> : <p role="status">Đang tải hóa đơn…</p>}
      </>}
    </ActionDialog>}
  </section>;
}
