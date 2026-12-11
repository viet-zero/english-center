import React, { useEffect, useState } from 'react';
import ActionDialog from '../components/ActionDialog.jsx';
import PaginatedTable from '../components/PaginatedTable.jsx';
import ReceiptDialog from '../components/ReceiptDialog.jsx';
import { normalizeSearch } from '../components/SearchableSelect.jsx';
import { api } from '../services/api.js';
import { saveWorkbook } from '../services/revenueWorkbook.js';
import { money } from './TuitionPage.jsx';

const methods = { CASH: 'Tiền mặt', BANK_TRANSFER: 'Chuyển khoản' };
const statuses = { PAID: 'Đã thanh toán', UNPAID: 'Chưa thanh toán', PARTIAL: 'Đóng một phần', CANCELLED: 'Đã hủy', REFUNDED: 'Đã hoàn tiền' };
const headers = ['Mã HV', 'Tên học viên', 'Mã hóa đơn', 'Số tiền đã đóng', 'Hình thức', 'Ngày thu', 'Trạng thái'];
import { invoiceCode } from '../services/invoiceCode.js';
const dateTime = date => date ? new Date(date).toLocaleString('vi-VN') : '—';
function classCells(row) {
  return [row.studentCode, row.studentName, invoiceCode(row.invoiceNumber), row.invoiceId ? Number(row.totalPaid) : '—',
    methods[row.method] ?? row.method ?? '—', dateTime(row.paidAt),
    row.invoiceId ? statuses[row.status] ?? row.status : 'Chưa có hóa đơn'];
}

function ClassInvoices({ data, onBack, onReceipt, onError }) {
  const { classroom, items } = data;
  const title = 'Bảng kê hóa đơn lớp ' + classroom.classCode;
  const cells = item => classCells(item).map((value, index) =>
    <td key={headers[index]}>{index === 3 && typeof value === 'number' ? money(value) : value}</td>);
  const rowKey = item => item.studentId + ':' + item.invoiceId;
  function excel() {
    try {
      const filename = classroom.classCode.replace(/[^a-z0-9_-]/gi, '_');
      saveWorkbook('bang-ke-' + filename + '.xlsx', [{
        name: 'Hóa đơn lớp', rows: [[title], [classroom.courseName], headers, ...items.map(classCells)],
      }]);
    } catch (error) { onError(error); }
  }
  function print() {
    document.body.classList.add('print-class-invoices');
    try { window.print(); } finally { document.body.classList.remove('print-class-invoices'); }
  }
  return <>
    <div className="action-row">
      <button type="button" className="outline" onClick={onBack}>← Kết quả tìm kiếm</button>
      <button type="button" className="secondary" onClick={excel} disabled={!items.length}>Xuất bảng kê Excel</button>
      <button type="button" className="secondary" onClick={print} disabled={!items.length}>In / Lưu PDF</button>
    </div>
    <h2>{title}</h2>
    <p>{classroom.courseName} · {new Set(items.map(row => row.studentId)).size} học viên</p>
    <PaginatedTable label={title} rows={items} columns={[...headers, 'Biên lai']} empty="Lớp chưa có học viên ghi danh."
      renderRow={item => <tr key={rowKey(item)}>{cells(item)}
        <td><button type="button" className="outline" disabled={!item.paidAt}
          onClick={() => onReceipt({ id: item.invoiceId, invoiceNumber: item.invoiceNumber })}>In biên lai</button></td>
      </tr>} />
    <div className="class-invoice-print">
      <h1>{title}</h1><p>{classroom.courseName}</p>
      <table><thead><tr>{headers.map(label => <th key={label}>{label}</th>)}</tr></thead>
        <tbody>{items.map(item => <tr key={rowKey(item)}>{cells(item)}</tr>)}</tbody></table>
    </div>
  </>;
}

export default function AccountingInvoicesPage({ onError, initialCode }) {
  const [query, setQuery] = useState(initialCode ?? '');
  const [filters, setFilters] = useState({ from: '', to: '', status: '' });
  const invalidRange = Boolean(filters.from && filters.to && filters.from > filters.to);
  const [page, setPage] = useState(1);
  const [results, setResults] = useState(null);
  const [submitClass, setSubmitClass] = useState(false);
  const [classId, setClassId] = useState('');
  const [classResult, setClassResult] = useState(null);
  const [preview, setPreview] = useState(null);
  const [detail, setDetail] = useState(null);
  const [lookupError, setLookupError] = useState('');

  useEffect(() => {
    if (!initialCode) return;
    const controller = new AbortController();
    api.accountingInvoice(initialCode, controller.signal)
      .then(invoice => { if (!controller.signal.aborted) setDetail(invoice); })
      .catch(error => { if (!controller.signal.aborted) onError(error); });
    return () => controller.abort();
  }, [initialCode, onError]);

  function showError(error, signal) {
    if (signal.aborted) return;
    if (error.status === 401) onError(error);
    else setLookupError(error.message);
  }

  useEffect(() => {
    const term = query.trim();
    if (invalidRange) return;
    const controller = new AbortController();
    const timer = setTimeout(() => {
      Promise.all([api.searchAccountingInvoices(term, page, controller.signal, Object.fromEntries(Object.entries(filters).filter(([, value]) => value))),
        term ? api.searchInvoiceClasses(term, controller.signal).catch(error => {
          if (error.status === 404) return [];
          throw error;
        }) : []])
        .then(([invoices, classes]) => {
          if (!controller.signal.aborted) setResults({ invoices, classes });
        }).catch(error => showError(error, controller.signal));
    }, 300);
    return () => { clearTimeout(timer); controller.abort(); };
  }, [query, page, filters, invalidRange, onError]);

  useEffect(() => {
    if (!submitClass || !results) return;
    const { classes } = results;
    const exact = classes.find(item => normalizeSearch(item.classCode) === normalizeSearch(query.trim()));
    const target = exact ?? (classes.length === 1 ? classes[0] : null);
    if (target) {
      setLookupError('');
      setClassResult(null);
      setClassId(target.id);
    }
    setSubmitClass(false);
  }, [submitClass, results, query]);

  useEffect(() => {
    if (!classId) return;
    const controller = new AbortController();
    api.classInvoices(classId, controller.signal)
      .then(data => { if (!controller.signal.aborted) setClassResult(data); })
      .catch(error => showError(error, controller.signal));
    return () => controller.abort();
  }, [classId, onError]);

  function resetClass() { setClassId(''); setClassResult(null); setLookupError(''); }
  function search(event) {
    resetClass();
    setSubmitClass(false);
    setResults(null);
    setPage(1);
    setQuery(event.target.value);
  }

  function openMatchingClass(event) {
    event.preventDefault();
    if (query.trim() && !classId) setSubmitClass(true);
  }

  function changeFilter(key, value) { resetClass(); setResults(null); setPage(1); setFilters(previous => ({ ...previous, [key]: value })); }
  function turnPage(next) { setResults(null); setLookupError(''); setPage(next); }
  const { invoices, classes = [] } = results ?? {};
  return <section className="panel accounting-workspace">
    <h1>Tra cứu hóa đơn &amp; biên lai</h1>
    <form className="accounting-search" onSubmit={openMatchingClass}>
      <input aria-label="Tra cứu hóa đơn & biên lai" type="search" value={query} onChange={search}
        onKeyDown={event => {
          if (event.key === 'Enter' && !event.nativeEvent.isComposing) openMatchingClass(event);
        }} maxLength={100} placeholder="Nhập tên học viên, số điện thoại, mã hóa đơn, hoặc tên lớp..." />
      <button type="submit" disabled={!query.trim() || Boolean(classId)}>Tra cứu</button>
    </form>
    <div className="fields">
      <label>Từ ngày<input type="date" value={filters.from} onChange={event => changeFilter('from', event.target.value)} /></label>
      <label>Đến ngày<input type="date" value={filters.to} onChange={event => changeFilter('to', event.target.value)} /></label>
      <label>Trạng thái<select value={filters.status} onChange={event => changeFilter('status', event.target.value)}>
        <option value="">Tất cả</option><option value="PAID">Đã thanh toán</option><option value="REFUNDED">Đã hoàn tiền</option>
      </select></label>
    </div>
    {invalidRange && <p role="alert">Đến ngày phải bằng hoặc sau Từ ngày.</p>}
    <div className="accounting-results" tabIndex={0} aria-label="Kết quả tra cứu">
      {lookupError && <p role="alert">{lookupError}</p>}
      {classId ? (classResult ? <ClassInvoices data={classResult} onBack={resetClass} onReceipt={setPreview} onError={onError} />
        : lookupError ? <button type="button" onClick={resetClass}>← Kết quả tìm kiếm</button>
          : <p role="status">Đang tải bảng kê lớp…</p>) : <>
        {!invalidRange && !results && !lookupError && <p role="status">Đang tra cứu…</p>}
        {results && !invoices.total && !classes.length && <p>Không tìm thấy hóa đơn hoặc lớp phù hợp.</p>}
        {classes.length > 0 && <section>
          <h2>Lớp học</h2>
          <div className="invoice-class-cards">{classes.map(item => <button type="button" key={item.id} className="outline"
            onClick={() => { resetClass(); setClassId(item.id); }}>
            <strong>{item.classCode}</strong><small>{item.courseName} · {item.moduleName}</small>
          </button>)}</div>
        </section>}
        {invoices?.total > 0 && <p>{!query.trim() && <strong>Hóa đơn gần đây · </strong>}{invoices.total} hóa đơn</p>}
        {invoices?.items.length > 0 && <PaginatedTable label={query.trim() ? 'Kết quả hóa đơn' : 'Hóa đơn gần đây'}
          rows={invoices.items} rowKey={invoice => invoice.id} columns={[
            { label: 'Mã hóa đơn', render: invoice => invoiceCode(invoice.invoiceNumber) },
            { label: 'Học viên', render: invoice => invoice.studentName },
            { label: 'Khóa học / Lớp', render: invoice => invoice.courseName || '—' },
            { label: 'Tổng tiền', render: invoice => money(invoice.totalDue) },
            { label: 'Ngày thanh toán', render: invoice => dateTime(invoice.paidAt) },
            { label: 'Trạng thái', render: invoice => statuses[invoice.status] ?? invoice.status },
            { label: 'Thao tác', render: invoice => <div className="action-row">
              <button type="button" className="secondary" disabled={!invoice.paidAt} onClick={() => setPreview(invoice)}>In biên lai</button>
              <button type="button" className="outline" onClick={() => {
                setLookupError('');
                api.accountingInvoice(invoiceCode(invoice.invoiceNumber)).then(setDetail).catch(onError);
              }}>Xem chi tiết</button>
            </div> },
          ]} />}
        {invoices?.total > 20 && <div className="action-row pager">
          <button type="button" disabled={invoices.page <= 1} onClick={() => turnPage(invoices.page - 1)}>Trang trước</button>
          <span>Trang {invoices.page}/{Math.ceil(invoices.total / 20)}</span>
          <button type="button" disabled={invoices.page * 20 >= invoices.total} onClick={() => turnPage(invoices.page + 1)}>Trang sau</button>
        </div>}
      </>}
    </div>
    {detail && <ActionDialog title={'Hóa đơn ' + invoiceCode(detail.invoiceNumber)} onClose={() => setDetail(null)}>
      <p>{detail.studentName} · {detail.studentCode}</p>
      {detail.courseName && <p>{detail.courseName}</p>}
      <p>Học phí {money(detail.tuition)} · Giảm {money(detail.discount)} · Đã thu {money(detail.totalPaid)}</p>
      <button type="button" disabled={!detail.paidAt} onClick={() => { setPreview(detail); setDetail(null); }}>In biên lai</button>
    </ActionDialog>}
    {preview && <ReceiptDialog invoiceId={preview.id} invoiceNumber={preview.invoiceNumber} onClose={() => setPreview(null)} />}
  </section>;
}
