import NumericInput from '../components/NumericInput.jsx';
import React, { useEffect, useState } from 'react';
import PaginatedTable from '../components/PaginatedTable.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';

function localTime(date) {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
}

function discountLabel(coupon) {
  if (coupon.discountType !== 'PERCENTAGE') return money(coupon.amount);
  return coupon.amount + '%' + (coupon.maxDiscount ? ' · tối đa ' + money(coupon.maxDiscount) : '');
}

export default function CouponsPage({ onError }) {
  const [coupons, setCoupons] = useState([]);
  const [courses, setCourses] = useState([]);
  const [creating, setCreating] = useState(false);
  const [type, setType] = useState('FIXED_AMOUNT');
  const [formError, setFormError] = useState('');
  const [selected, setSelected] = useState(null);
  const [allCourses, setAllCourses] = useState(true);
  const [courseIds, setCourseIds] = useState([]);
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
      setFormError('');
      delete data.courseScope;
      data.maxUses = data.maxUses ? Number(data.maxUses) : null;
      setBusy(true);
      setMessage('');
      onError(null);
      try {
        if (editing) await api.updateCoupon(selected.id, data);
        else await api.createCoupon({ ...data, allCourses, courseIds: allCourses ? [] : courseIds, code: data.code.trim().toUpperCase(), amount: Number(data.amount), discountType: type, maxDiscount: data.maxDiscount ? Number(data.maxDiscount) : null });
        setCoupons(await api.coupons());
        setSelected(null);
        if (!editing) setCreating(false);
        form.reset();
        setMessage('Đã lưu mã giảm giá.');
      } catch (error) { setFormError(error.message); if (error.status === 401) onError(error); }
      finally { setBusy(false); }
    };
  }

  return <section className="panel">
    <h1>Mã giảm giá</h1>
    <p>Mỗi học viên dùng mỗi mã một lần. Lượt dùng chỉ được ghi nhận khi thanh toán đủ và ghi danh thành công.</p>
    {message && <p role="status">{message}</p>}
    {selected && <ActionDialog key={selected.id} title={'Điều chỉnh ' + selected.code} busy={busy} onClose={() => setSelected(null)}>
    <form onSubmit={submit(true)}>
      <p>{selected.courseName} · Giảm {discountLabel(selected)} · Đã dùng {selected.usedCount} lượt</p>
      <fieldset disabled={busy}>
        {formError && <p role="alert" className="notice">{formError}</p>}
        <PeriodFields value={selected} />
        <div className="action-row">
          <button>Lưu điều kiện mã</button>
          <button className="outline" type="button" onClick={() => setSelected(null)}>Đóng chỉnh sửa</button>
        </div>
      </fieldset>
    </form></ActionDialog>}
    <button type="button" disabled={busy} onClick={() => {
      setCourseIds([]); setAllCourses(true); setType('FIXED_AMOUNT'); setFormError(''); setCreating(true);
    }}>+ Tạo mã giảm giá</button>
    {creating && <ActionDialog title="Tạo mã giảm giá" busy={busy} onClose={() => setCreating(false)}>
      <form onSubmit={submit(false)}><fieldset disabled={busy}>
        <div className="fields">
          <label>Mã giảm giá<input name="code" pattern={String.raw`[A-Z0-9_\-]{3,30}`} minLength={3}
            maxLength={30} required onChange={event => { event.target.value = event.target.value.toUpperCase(); }} /></label>
          <label>Loại giảm giá<select value={type} onChange={event => setType(event.target.value)}>
            <option value="FIXED_AMOUNT">Giảm theo số tiền cố định - VNĐ</option>
            <option value="PERCENTAGE">Giảm theo phần trăm - %</option>
          </select></label>
        </div>
        <fieldset><legend>Khóa học áp dụng</legend>
          <div className="action-row">
            <label className="check"><input type="radio" name="courseScope" checked={allCourses} onChange={() => setAllCourses(true)} /> Tất cả khóa học</label>
            <label className="check"><input type="radio" name="courseScope" checked={!allCourses} onChange={() => setAllCourses(false)} /> Chọn khóa học</label>
          </div>
          {!allCourses && <div className="coupon-course-options">
            {courses.map(course => <label className="check" key={course.id}>
              <input type="checkbox" checked={courseIds.includes(course.id)} onChange={event =>
                setCourseIds(event.target.checked ? [...courseIds, course.id] : courseIds.filter(id => id !== course.id))} />
              {course.name}
            </label>)}
          </div>}
        </fieldset>
        <div className="fields">
        <label>{type === 'PERCENTAGE' ? 'Phần trăm giảm (%)' : 'Số tiền giảm (₫)'}<NumericInput key={type} name="amount" min="1" max={type === 'PERCENTAGE' ? 100 : 2147483647} step="1" required /></label>
        {type === 'PERCENTAGE' && <label>Số tiền giảm tối đa (₫, tùy chọn)<NumericInput name="maxDiscount" min="1" max="2147483647" step="1" /></label>}
        </div>
        {formError && <p role="alert" className="notice">{formError}</p>}
        <PeriodFields />
        <button disabled={!allCourses && courseIds.length === 0}>Tạo mã giảm giá</button>
      </fieldset></form>
    </ActionDialog>}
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
        <td>{item.courseName}</td><td className="money">{discountLabel(item)}</td><td>{item.usedCount} / {item.maxUses ?? 'Không giới hạn'}</td>
        <td>{item.status === 'ACTIVE' ? 'Đang bật' : 'Đã tắt'}<small>{new Date(item.startsAt).toLocaleDateString('vi-VN')} – {new Date(item.expiresAt).toLocaleDateString('vi-VN')}</small></td>
        <td><button className="outline" disabled={busy} onClick={() => { setFormError(''); setSelected({ ...item }); }}>Sửa</button></td>
      </tr>} />}
  </section>;
}

function PeriodFields({ value }) {
  const [unlimited, setUnlimited] = useState(Boolean(value && value.maxUses == null));
  return <>
    <div className="fields">
    <label>Bắt đầu áp dụng<input name="startsAt" type="datetime-local" required defaultValue={value?.startsAt ? localTime(new Date(value.startsAt)) : localTime(new Date())} /></label>
    <label>Hết hạn<input name="expiresAt" type="datetime-local" required defaultValue={value?.expiresAt ? localTime(new Date(value.expiresAt)) : localTime(new Date(Date.now() + 7 * 86400000))} /></label>
    </div>
    <div className="fields">
      <label>Tổng lượt dùng tối đa
        {unlimited ? <input value="Không giới hạn" disabled /> :
          <NumericInput name="maxUses" min={Math.max(1, value?.usedCount ?? 0)} max="2147483647"
            required defaultValue={value?.maxUses ?? Math.max(1, value?.usedCount ?? 0)} />}
      </label>
      <label className="check"><input type="checkbox" checked={unlimited} onChange={event => setUnlimited(event.target.checked)} />
        Không giới hạn lượt dùng
      </label>
    </div>
    <label>Trạng thái mã<select name="status" defaultValue={value?.status ?? 'ACTIVE'}>
      <option value="ACTIVE">Đang bật</option><option value="INACTIVE">Đã tắt</option>
    </select></label>
  </>;
}
