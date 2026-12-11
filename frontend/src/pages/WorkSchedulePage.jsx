import studyShifts from '../../../src/main/resources/study-shifts.json';
import ActionDialog from '../components/ActionDialog.jsx';
import React, { useEffect, useState } from 'react';
import SearchableSelect from '../components/SearchableSelect.jsx';
import { api } from '../services/api.js';

const localDay = () => new Date().toLocaleDateString('sv-SE');
const pageSize = 20;
const weekdays = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
const weekdayLabels = ['Thứ 2', 'Thứ 3', 'Thứ 4', 'Thứ 5', 'Thứ 6', 'Thứ 7', 'Chủ nhật'];

function datesOfWeek(day) {
  if (!day) return [];
  const monday = new Date(day + 'T12:00:00');
  monday.setDate(monday.getDate() - (monday.getDay() + 6) % 7);
  return weekdayLabels.map((_, index) => {
    const date = new Date(monday);
    date.setDate(date.getDate() + index);
    return date.toLocaleDateString('sv-SE');
  });
}

function AdminWorkSchedule({ admin, onError }) {
  const [day, setDay] = useState(localDay);
  const [schedule, setSchedule] = useState(null);
  const [people, setPeople] = useState(null);
  const [employeesError, setEmployeesError] = useState('');
  const [employeeId, setEmployeeId] = useState('');
  const [notice, setNotice] = useState('');
  const [saveError, setSaveError] = useState('');
  const [busy, setBusy] = useState(false);
  const [revision, setRevision] = useState(0);
  const [page, setPage] = useState(1);
  const [assigning, setAssigning] = useState(false);
  const [days, setDays] = useState([]);
  const [presets, setPresets] = useState(['MORNING']);
  const [custom, setCustom] = useState(false);
  const [hours, setHours] = useState(studyShifts.MORNING);
  const week = datesOfWeek(day);
  function openAssignment(date) {
    changeDay(date);
    setEmployeeId('');
    setDays([weekdays[datesOfWeek(date).indexOf(date)]]);
    setPresets(['MORNING']);
    setCustom(false);
    setHours(studyShifts.MORNING);
    setAssigning(true);
  }
  const scope = admin ? 'admin' : 'training';
  const current = schedule?.day === day && schedule.scope === scope ? schedule : null;

  useEffect(() => {
    if (!day) return;
    let active = true;
    api.workSchedule(scope, day)
      .then(rows => { if (active) setSchedule({ scope, day, rows }); })
      .catch(error => {
        if (!active) return;
        if (error.status === 401) onError(error);
        else setSchedule({ scope, day, error: 'Không tải được lịch làm việc. ' + error.message });
      });
    return () => { active = false; };
  }, [scope, day, revision, onError]);

  useEffect(() => {
    if (!admin || people !== null) return;
    let active = true;
    api.workEmployees()
      .then(items => { if (active) setPeople(items); })
      .catch(error => {
        if (!active) return;
        if (error.status === 401) onError(error);
        else setEmployeesError('Không tải được danh sách nhân viên. ' + error.message);
      });
    return () => { active = false; };
  }, [admin, people, revision, onError]);

  function changeDay(value) {
    setDay(value);
    setPage(1);
    setNotice('');
    setSaveError('');
  }

  function reload() {
    setSchedule(null);
    setEmployeesError('');
    setRevision(value => value + 1);
  }

  async function save(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const fields = Object.fromEntries(new FormData(form));
    setNotice('');
    if (custom && hours.end <= hours.start) {
      setSaveError('Giờ kết thúc phải sau giờ bắt đầu.');
      return;
    }
    setBusy(true);
    setSaveError('');
    try {
      await api.createWorkShift({
        ...fields, day, weekdays: days, assignedShifts: presets,
        ...(custom && { starts: hours.start, ends: hours.end }),
      });
      setAssigning(false);
      setEmployeeId('');
      reload();
      setNotice('Đã lưu lịch lặp hằng tuần cho ' + days.length + ' thứ.');
    } catch (error) {
      if (error.status === 401) onError(error);
      else setSaveError('Không lưu được ca làm việc. ' + error.message);
    } finally {
      setBusy(false);
    }
  }

  const rows = current?.rows ?? [];
  const totalPages = Math.ceil(rows.length / pageSize);
  const currentPage = Math.min(page, Math.max(1, totalPages));
  return <section className="panel">
    <h1>{admin ? 'Lịch làm việc nhân viên' : 'Lịch làm việc của tôi'}</h1>
    <div className="action-row">
      <label>Ngày<input type="date" value={day} disabled={busy} onChange={event => changeDay(event.target.value)} /></label>
      <button type="button" className="secondary" disabled={busy} onClick={() => {
        if (day === localDay()) reload();
        else changeDay(localDay());
      }}>Hôm nay</button>
    </div>
    {notice && <p role="status">{notice}</p>}
    {day && <div className="action-row" aria-label="Lịch trong tuần">{week.map((date, i) =>
      <button type="button" key={date} className={day === date ? '' : 'secondary'} aria-pressed={day === date}
        onClick={() => changeDay(date)} onDoubleClick={admin ? () => openAssignment(date) : undefined}>
        {weekdayLabels[i]} · {date.slice(8)}/{date.slice(5, 7)}</button>)}</div>}
    {admin && <button type="button" disabled={!day} onClick={() => openAssignment(day)}>Phân ca làm việc</button>}
    {admin && assigning && <ActionDialog title="Phân ca làm việc" busy={busy} onClose={() => setAssigning(false)}>
      <form onSubmit={save}>
        {employeesError && <div role="alert" className="notice">
          <p>{employeesError}</p>
          <button type="button" className="secondary" onClick={reload}>Tải lại nhân viên</button>
        </div>}
        <SearchableSelect label="Nhân viên" name="employeeId" required value={employeeId} onChange={setEmployeeId}
          placeholder={people ? 'Gõ tên hoặc mã nhân viên' : 'Đang tải danh sách nhân viên…'} disabled={busy || !people}
          options={(people ?? []).map(item => ({
            value: item.id, label: [item.fullName, item.employeeCode].filter(Boolean).join(' · '),
          }))} />
        <p>Áp dụng từ {day.split('-').reverse().join('/')}.</p>
        <fieldset disabled={busy}><legend>Thứ làm việc hằng tuần</legend>
          <div className="action-row">{weekdays.map((weekday, index) => <label className="check choice-pill" key={weekday}>
            <input type="checkbox" checked={days.includes(weekday)} onChange={event => setDays(event.target.checked
              ? [...days, weekday] : days.filter(value => value !== weekday))} />{weekdayLabels[index]}
          </label>)}</div>
        </fieldset>
        <fieldset disabled={busy}><legend>Giờ làm việc</legend>
          <div className="action-row">{Object.entries(studyShifts).map(([key, shift]) =>
            <label className="check choice-pill" key={key}>
              <input type="checkbox" checked={presets.includes(key)} onChange={event => setPresets(event.target.checked
                ? [...presets, key] : presets.filter(value => value !== key))} />
              {shift.label} ({shift.start} – {shift.end})
            </label>)}
            <label className="check choice-pill">
              <input type="checkbox" checked={custom} onChange={event => setCustom(event.target.checked)} />
              Tùy chỉnh giờ
            </label>
          </div>
          {custom && <div className="fields">{[['start', 'Bắt đầu'], ['end', 'Kết thúc']].map(([key, label]) =>
            <label key={key}>{label} (HH:mm)<input required placeholder="HH:mm" pattern="([01][0-9]|2[0-3]):[0-5][0-9]"
              value={hours[key]} onChange={e => setHours({ ...hours, [key]: e.target.value })} /></label>)}</div>}
        </fieldset>
        <label>Ghi chú<input name="note" maxLength={150} disabled={busy} /></label>
        {saveError && <p role="alert" className="notice">{saveError}</p>}
        <button disabled={busy || !day || !people || !employeeId || !days.length || (!presets.length && !custom)}>Lưu ca làm việc</button>
      </form>
    </ActionDialog>}
    {!day && <p>Chọn ngày để xem lịch làm việc.</p>}
    {day && !current && <p role="status">Đang tải lịch làm việc…</p>}
    {current?.error && <div className="notice" role="alert">
      <p>{current.error}</p>
      <button type="button" className="secondary" onClick={reload}>Tải lại lịch</button>
    </div>}
    {current?.rows?.length === 0 && <p>Ngày này chưa có ca làm việc.</p>}
    {rows.length > 0 && <>
      <div className="table-scroll" tabIndex={0} aria-label="Lịch làm việc">
        <table className="orders-table">
          <thead><tr>
            <th scope="col">Mã nhân viên</th><th scope="col">Họ và tên</th>
            <th scope="col">Bắt đầu</th><th scope="col">Kết thúc</th><th scope="col">Ghi chú</th>
          </tr></thead>
          <tbody>{rows.slice((currentPage - 1) * pageSize, currentPage * pageSize).map(item => <tr key={item.id}>
            <td><code>{item.employeeCode}</code></td><td>{item.fullName}</td>
            <td>{item.starts}</td><td>{item.ends}</td><td>{item.note || '—'}</td>
          </tr>)}</tbody>
        </table>
      </div>
      {totalPages > 1 && <div className="action-row pager">
        <button className="secondary" disabled={currentPage === 1} onClick={() => setPage(currentPage - 1)}>Trang trước</button>
        <span>Trang {currentPage}/{totalPages}</span>
        <button className="secondary" disabled={currentPage === totalPages} onClick={() => setPage(currentPage + 1)}>Trang sau</button>
      </div>}
    </>}
  </section>;
}

function PersonalWorkSchedule({ onError }) {
  const [day, setDay] = useState(localDay);
  const [result, setResult] = useState(null);
  const [details, setDetails] = useState(null);
  const dates = datesOfWeek(day);
  const weekStart = datesOfWeek(day)[0];
  useEffect(() => {
    const controller = new AbortController();
    Promise.all(datesOfWeek(weekStart).map(date => api.workSchedule('training',date,controller.signal)))
      .then(rows => { if (!controller.signal.aborted) setResult({ weekStart, rows }); })
      .catch(error => {
        if (!controller.signal.aborted) {
          setResult({ weekStart, error: error.message });
          if (error.status === 401) onError(error);
        }
      });
    return () => controller.abort();
  }, [weekStart, onError]);

  function move(amount) {
    const next = new Date(weekStart + 'T12:00:00');
    next.setDate(next.getDate() + amount);
    setDay(next.toLocaleDateString('sv-SE'));
  }

  const active = result?.weekStart === weekStart ? result : null;
  return <section className="panel">
    <h1>Lịch làm việc của tôi</h1>
    <div className="action-row week-controls">
      <button type="button" className="outline" onClick={() => move(-7)}>Tuần trước</button>
      <label>Chọn tuần<input type="date" value={day} onChange={event => { if (event.target.value) setDay(event.target.value); }} /></label>
      <button type="button" className="outline" onClick={() => move(7)}>Tuần sau</button>
      <button type="button" className="outline" onClick={() => setDay(localDay())}>Tuần này</button>
    </div>
    {!active && <p role="status">Đang tải lịch làm việc…</p>}
    {active?.error && <p className="notice" role="alert">{active.error}</p>}
    {active?.rows && <div className="table-scroll detail-section" tabIndex={0} aria-label="Lịch làm việc theo tuần">
      <table className="room-grid work-week-grid"><thead><tr><th scope="col">Ca làm việc</th>
        {dates.map((date, index) => <th key={date} scope="col">{weekdayLabels[index]}
          <small>{date.split('-').reverse().join('/')}</small></th>)}
      </tr></thead><tbody>
        {Object.entries(studyShifts).map(([key, shift], index, all) => <tr key={key}>
          <th scope="row">{shift.label}<small>{shift.start}–{shift.end}</small></th>
          {dates.map((date, dayIndex) => {
            const entries = active.rows[dayIndex].filter(item =>
              item.starts >= shift.from && (index === all.length - 1 || item.starts < all[index + 1][1].from));
            return <td key={date}>{entries.length ? entries.map(item => <button type="button" className="room-slot"
              data-state="booked" key={item.id} onClick={() => setDetails({ ...item, date, label: shift.label })}>
              {item.starts}–{item.ends}
            </button>) : '—'}</td>;
          })}
        </tr>)}
      </tbody></table>
    </div>}
    {details && <ActionDialog title="Chi tiết ca làm việc" onClose={() => setDetails(null)}>
      <p>{details.label} · {details.date.split('-').reverse().join('/')}</p>
      <p>{details.starts}–{details.ends}</p>
      {details.note && <p>{details.note}</p>}
    </ActionDialog>}
  </section>;
}

export default function WorkSchedulePage({ admin, onError }) {
  return admin ? <AdminWorkSchedule admin onError={onError} /> : <PersonalWorkSchedule onError={onError} />;
}
