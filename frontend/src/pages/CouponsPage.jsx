import React, { useEffect, useState } from 'react';
import PaginatedTable from '../components/PaginatedTable.jsx';
import SearchableSelect from '../components/SearchableSelect.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';

function localTime(date) {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
}

export default function CouponsPage({ onError }) {
  const [coupons, setCoupons] = useState([]);
  const [courses, setCourses] = useState([]);
  const [selected, setSelected] = useState(null);
  const [courseId, setCourseId] = useState('');
  const [busy, setBusy] = useState(true);
  const [message, setMessage] = useState('');
  const [keyword, setKeyword] = useState('');
  const [status, setStatus] = useState('');
  const [picked, setPicked] = useState(new Set());
  const [pickedOnly, setPickedOnly] = useState(false);
  const fold = value => value.toLowerCase().normalize('NFD').replace(/\p{Diacritic}/gu, '').replaceAll('đ','d');
  const visible = coupons.filter(item => (!status || item.status === status)
    && (!pickedOnly || picked.has(item.id)) && fold(item.code + ' ' + item.courseName).includes(fold(keyword.trim())));
  useEffect(() => {
    let active = true;
    Promise.all([api.coupons(), api.trainingCourses()]).then(([codes, courses]) => {
      if (active) { setCoupons(codes); setCourses(courses); }
    }).catch(error => { if (active) onError(error); }).finally(() => { if (active) setBusy(false); });
    return () => { active = false; };
  }, [onError]);

  function submit(editing) {
    return async event => {
      event.preventDefault();
      const form = event.currentTarget;
      const data = Object.fromEntries(new FormData(form));
      data.maxUses = Number(data.maxUses);
      setBusy(true);
      setMessage('');
      onError(null);
      try {
        if (editing) await api.updateCoupon(selected.id, data);
        else await api.createCoupon({ ...data, code: data.code.trim().toUpperCase(), amount: Number(data.amount) });
        setCoupons(await api.coupons());
        setSelected(null);
        if (!editing) setCourseId('');
        form.reset();
        setMessage('Đã lưu mã giảm giá.');
      } catch (error) { onError(error); }
      finally { setBusy(false); }
    };
  }

  return <section className="panel">
    <h1>Mã giảm giá</h1>
    <p>Mã áp dụng cho một khóa học. Mỗi học viên dùng mỗi mã một lần. Lượt dùng chỉ được ghi nhận khi thanh toán đủ và ghi danh thành công.</p>
    {message && <p role="status">{message}</p>}
    {selected && <ActionDialog key={selected.id} title={'Điều chỉnh ' + selected.code} busy={busy} onClose={() => setSelected(null)}>
    <form onSubmit={submit(true)}>
      <p>{selected.courseName} · Giảm {money(selected.amount)} · Đã dùng {selected.usedCount} lượt</p>
      <fieldset disabled={busy}>
        <PeriodFields value={selected} />
        <div className="action-row">
          <button>Lưu điều kiện mã</button>
          <button className="outline" type="button" onClick={() => setSelected(null)}>Đóng chỉnh sửa</button>
        </div>
      </fieldset>
    </form></ActionDialog>}
    <details><summary>Tạo mã giảm giá</summary>
      <form onSubmit={submit(false)}><fieldset disabled={busy}>
        <label>Mã giảm giá<input name="code" pattern={String.raw`[A-Za-z0-9_\-]{3,30}`} minLength={3} maxLength={30} required /></label>
        <SearchableSelect label="Khóa học áp dụng" name="courseId" required disabled={busy}
          options={courses.map(item => ({ value: item.id, label: item.name }))}
          value={courseId} onChange={setCourseId} placeholder="Nhập tên để tìm khóa học" />
        <label>Số tiền giảm (₫)<input name="amount" type="number" min="1" max="2147483647" step="1" required /></label>
        <PeriodFields />
        <button>Tạo mã giảm giá</button>
      </fieldset></form>
    </details>
    <div className="fields">
      <label>Lọc mã hoặc khóa học<input value={keyword} onChange={event => setKeyword(event.target.value)} /></label>
      <label>Trạng thái<select value={status} onChange={event => setStatus(event.target.value)}>
        <option value="">Tất cả</option><option value="ACTIVE">Đang bật</option><option value="INACTIVE">Đã tắt</option>
      </select></label>
      <label className="check"><input type="checkbox" checked={pickedOnly} onChange={event => setPickedOnly(event.target.checked)} /> Chỉ mã đã tích</label>
    </div>
    {busy && !coupons.length && <p role="status">Đang tải mã giảm giá…</p>}
    {(!busy || coupons.length > 0) && <PaginatedTable label="Mã giảm giá" key={JSON.stringify([keyword, status, pickedOnly])}
      columns={['Chọn', 'Mã', 'Khóa học', 'Giảm', 'Đã dùng', 'Hiệu lực', 'Thao tác']}
      rows={visible} empty="Không có mã phù hợp." renderRow={item => <tr key={item.id}>
        <td><input type="checkbox" aria-label={'Chọn ' + item.code} checked={picked.has(item.id)}
          onChange={() => setPicked(previous => {
            const next = new Set(previous);
            if (next.has(item.id)) next.delete(item.id); else next.add(item.id);
            return next;
          })} /></td>
        <td><code title={item.code}>{item.code.length > 15 ? item.code.slice(0, 10) + '…' + item.code.slice(-3) : item.code}</code></td>
        <td>{item.courseName}</td><td className="money">{money(item.amount)}</td><td>{item.usedCount}/{item.maxUses}</td>
        <td>{item.status === 'ACTIVE' ? 'Đang bật' : 'Đã tắt'}<small>{new Date(item.startsAt).toLocaleDateString('vi-VN')} – {new Date(item.expiresAt).toLocaleDateString('vi-VN')}</small></td>
        <td><button className="outline" disabled={busy} onClick={() => setSelected({ ...item })}>Sửa</button></td>
      </tr>} />}
  </section>;
}

function PeriodFields({ value }) {
  return <>
    <label>Bắt đầu áp dụng<input name="startsAt" type="datetime-local" required defaultValue={value?.startsAt ? localTime(new Date(value.startsAt)) : localTime(new Date())} /></label>
    <label>Hết hạn<input name="expiresAt" type="datetime-local" required defaultValue={value?.expiresAt ? localTime(new Date(value.expiresAt)) : localTime(new Date(Date.now() + 7 * 86400000))} /></label>
    <label>Tổng lượt dùng tối đa<input name="maxUses" type="number" min={Math.max(1, value?.usedCount ?? 0)} required defaultValue={value?.maxUses ?? 1} /></label>
    <label>Trạng thái mã<select name="status" defaultValue={value?.status ?? 'ACTIVE'}>
      <option value="ACTIVE">Đang bật</option><option value="INACTIVE">Đã tắt</option>
    </select></label>
  </>;
}
