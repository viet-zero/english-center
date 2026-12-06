import NumericInput from '../components/NumericInput.jsx';
import React, { useEffect, useState } from 'react';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';
import PaginatedTable from '../components/PaginatedTable.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import StatusToast from '../components/StatusToast.jsx';

const dateTime = value => new Date(value).toLocaleString('vi-VN');
const orderColumns = [
  { label: 'Mã đơn', render: item => item.orderCode },
  { label: 'Học viên', render: item => item.studentName },
  { label: 'Khóa học', render: item => item.courseName },
  { label: 'Học phí', render: item => money(item.amount) },
];

export default function CashShiftPage({ onError }) {
  const [data, setData] = useState(null);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [openId, setOpenId] = useState(() => crypto.randomUUID());
  const [actualCash, setActualCash] = useState('');
  const [selectedStaff, setSelectedStaff] = useState(null);
  const [cashOrder, setCashOrder] = useState(null);
  const [cashReference, setCashReference] = useState('');
  const [printShift, setPrintShift] = useState(null);
  const [formError, setFormError] = useState('');
  useEffect(() => {
    let active = true;
    api.cashShifts().then(value => { if (active) setData(value); }).catch(onError);
    return () => { active = false; };
  }, [onError]);

  async function run(action, message) {
    setBusy(true);
    setMessage('');
    setFormError('');
    onError(null);
    try { await action(); setData(await api.cashShifts()); setMessage(message); }
    catch (error) { if (cashOrder && error.status !== 401) setFormError(error.message); else onError(error); }
    finally { setBusy(false); }
  }

  const current = data?.current;
  const staffOrders = data?.staffOrders ?? [];
  const staffGroups = Map.groupBy(staffOrders, item => item.staffId);
  const staffCash = staffOrders.reduce((total, item) => total + Math.round(Number(item.cashCollected) * 100), 0) / 100;
  const difference = current?.id && actualCash !== '' ?
    (Math.round(Number(actualCash) * 100) - Math.round(Number(current.expected_cash) * 100)) / 100 : null;
  const shortage = difference < 0;
  return <section className="panel">
    <h1>Ca thu tiền</h1>
    <dl className="totals detail-section">
      <div><dt>Tiền mặt đầu ca</dt><dd>{current?.id ? money(current.opening_cash) : 'Chưa mở ca'}</dd></div>
      <div><dt>Tiền mặt theo đơn Đào tạo đăng ký hộ</dt><dd>{current?.id ? money(staffCash) : '—'}</dd></div>
      <div><dt>Tiền mặt theo hệ thống</dt><dd>{current?.id ? money(current.expected_cash) : '—'}</dd></div>
    </dl>
    <button className="outline" disabled={busy} onClick={() => run(async () => {}, 'Đã cập nhật ca thu tiền.')}>Cập nhật ca</button>
    {message && <StatusToast onClose={() => setMessage('')}>{message}</StatusToast>}
    {data && !current.id && <form onSubmit={event => {
      event.preventDefault();
      const form = event.currentTarget;
      const openingCash = new FormData(form).get('openingCash');
      run(async () => { await api.openCashShift({ id: openId, openingCash }); setOpenId(crypto.randomUUID()); }, 'Đã mở ca thu tiền.');
    }}><fieldset disabled={busy}>
      <label>Tiền mặt đầu ca (₫)<NumericInput name="openingCash" min="0" max="9999999999999.99" step="0.01" required /></label>
      <button>Mở ca thu tiền</button>
    </fieldset></form>}
    <section className="detail-section">
      <h2>Chờ thu tiền mặt tại quầy</h2>
      {data && <PaginatedTable label="Chờ thu tiền mặt" rows={data.pendingCash ?? []} rowKey={item => item.orderCode}
        empty="Không có đơn đang chờ thu tiền mặt." columns={[
          ...orderColumns,
          { label: 'Nhân viên đăng ký hộ', render: item => item.staffName ? item.staffName + ' · ' + item.staffCode : '—' },
          { label: 'Thao tác', render: item => <button className="outline" disabled={busy || !current?.id}
            onClick={() => { setCashOrder(item); setCashReference('TM-' + crypto.randomUUID()); setFormError(''); }}>Thu tiền mặt</button> },
        ]} />}
      {!current?.id && <p>Mở ca để ghi nhận tiền mặt.</p>}
    </section>
    <section className="detail-section">
      <h2>Bảng kê thu tiền mặt theo Nhân viên Đào tạo</h2>
      {data && <PaginatedTable rows={data.staff ?? []} rowKey={item => item.staffId} empty="Chưa có nhân viên hoặc đơn đăng ký hộ trong ngày."
        label="Bảng kê thu tiền mặt" columns={[
          { label: 'Mã NV', render: item => item.staffCode },
          { label: 'Tên nhân viên', render: item => item.staffName },
          { label: 'Số đơn đăng ký hộ', render: item => (staffGroups.get(item.staffId) ?? []).length },
          { label: 'Tiền mặt đã thu trong ca', render: item => money((staffGroups.get(item.staffId) ?? [])
            .reduce((total, order) => total + Math.round(Number(order.cashCollected) * 100), 0) / 100) },
          { label: 'Thao tác', render: item => <button className="outline" onClick={() => setSelectedStaff(item)}>Xem danh sách đơn</button> },
        ]} />}
    </section>
    {selectedStaff && <ActionDialog title={'Chi tiết đơn thu · ' + selectedStaff.staffName} onClose={() => setSelectedStaff(null)}>
      <PaginatedTable rows={staffGroups.get(selectedStaff.staffId) ?? []} rowKey={item => item.orderCode}
        empty="Nhân viên này chưa có đơn trong kỳ hiển thị." columns={[
          ...orderColumns, { label: 'Đã thu tiền mặt trong ca', render: item => money(item.cashCollected) },
        ]} />
    </ActionDialog>}
    {cashOrder && <ActionDialog title="Xác nhận thu tiền mặt" busy={busy} onClose={() => setCashOrder(null)}>
      <p>{cashOrder.studentName} · {cashOrder.courseName}</p>
      <p>Đơn <code>{cashOrder.orderCode}</code> · <strong>{money(cashOrder.amount)}</strong></p>
      {formError && <p role="alert" className="notice">{formError}</p>}
      <button disabled={busy} onClick={() => run(async () => {
        await api.pay(cashOrder.invoiceId, { amount: cashOrder.amount, method: 'CASH', referenceCode: cashReference });
        setCashOrder(null);
      }, 'Đã ghi nhận tiền mặt và cập nhật quỹ ca.')}>Xác nhận đã nhận đủ tiền</button>
    </ActionDialog>}
    {current?.id && <>
      <h2>Ca đang mở</h2>
      <p>{current.shift_code && <><code>{current.shift_code}</code> · </>}Mở lúc {dateTime(current.opened_at)}</p>
      <dl className="totals">
        <div><dt>Đầu ca</dt><dd>{money(current.opening_cash)}</dd></div>
        <div><dt>Thu tiền mặt</dt><dd>{money(current.cash_received)}</dd></div>
        <div><dt>Hoàn tiền mặt demo</dt><dd>{money(current.cash_refunded)}</dd></div>
        <div><dt>Tiền mặt theo hệ thống</dt><dd>{money(current.expected_cash)}</dd></div>
      </dl>
      <form onSubmit={event => {
        event.preventDefault();
        const fields = Object.fromEntries(new FormData(event.currentTarget));
        run(async () => {
          const closed = await api.closeCashShift(current.id, fields);
          setActualCash('');
          setPrintShift(closed);
        }, 'Đã chốt ca và lưu số liệu đối soát.');
      }}><fieldset disabled={busy}>
        <label>Số tiền mặt kiểm đếm thực tế trong két (₫)<NumericInput name="actualCash" min="0" max="9999999999999.99" step="0.01"
          value={actualCash} onChange={event => setActualCash(event.target.value)} required /></label>
        {difference !== null && <p role="status" className={shortage ? 'status-error' : difference > 0 ? 'status-warning' : 'status-success'}>
          {shortage ? 'Thiếu ' : difference > 0 ? 'Thừa ' : 'Khớp quỹ · '}{money(Math.abs(difference))}
        </p>}
        <label>Lý do giải trình chênh lệch<textarea name="note" maxLength={1000} required={difference !== null && difference !== 0} /></label>
        <button>Chốt ca thu tiền &amp; Xuất báo cáo</button>
      </fieldset></form>
    </>}
    <h2>Lịch sử ca của tôi</h2>
    {data && <PaginatedTable label="Ca thu tiền đã chốt" rows={data.history.filter(item => item.status === 'CLOSED')}
      rowKey={item => item.id} empty="Chưa có ca đã chốt."
      columns={[
        { label: 'Mã ca', render: item => item.shift_code || '—' },
        { label: 'Mở ca', render: item => dateTime(item.opened_at) },
        { label: 'Chốt ca', render: item => dateTime(item.closed_at) },
        { label: 'Đầu ca', className: 'money', render: item => money(item.opening_cash) },
        { label: 'Tiền thu', className: 'money', render: item => money(item.cash_received) },
        { label: 'Tiền hoàn', className: 'money', render: item => money(item.cash_refunded) },
        { label: 'Theo hệ thống', className: 'money', render: item => money(item.expected_cash) },
        { label: 'Thực nộp', className: 'money', render: item => money(item.actual_cash) },
        { label: 'Chênh lệch', className: 'money', render: item => money(item.difference) },
        { label: 'Ghi chú', render: item => item.close_note || '—' },
        { label: 'Thao tác', render: item => <button className="outline" onClick={() => setPrintShift(item)}>In phiếu chốt ca</button> },
      ]} />}
    {printShift && <ActionDialog title="Phiếu chốt ca thu tiền" className="cash-shift-print" onClose={() => setPrintShift(null)}>
      <p><strong>{printShift.shift_code || printShift.id}</strong> · {dateTime(printShift.opened_at)} – {dateTime(printShift.closed_at)}</p>
      <dl className="totals">
        {[['Đầu ca', 'opening_cash'], ['Đã thu tiền mặt', 'cash_received'], ['Đã hoàn tiền mặt', 'cash_refunded'],
          ['Tiền mặt theo hệ thống', 'expected_cash'], ['Đã kiểm đếm', 'actual_cash'], ['Chênh lệch', 'difference']]
          .map(([label, field]) => <div key={field}><dt>{label}</dt><dd>{money(printShift[field])}</dd></div>)}
      </dl>
      {printShift.close_note && <p>Lý do: {printShift.close_note}</p>}
      <button type="button" onClick={() => window.print()}>In phiếu</button>
    </ActionDialog>}
  </section>;
}
