import React, { useEffect, useState } from 'react';
import SearchableSelect from '../components/SearchableSelect.jsx';
import { api } from '../services/api.js';

const localDay = () => new Date().toLocaleDateString('sv-SE');
const pageSize = 20;

export default function WorkSchedulePage({ admin, onError }) {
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
    if (fields.ends <= fields.starts) {
      setSaveError('Giờ kết thúc phải sau giờ bắt đầu.');
      return;
    }
    setBusy(true);
    setSaveError('');
    try {
      await api.createWorkShift({ ...fields, day });
      form.reset();
      setEmployeeId('');
      reload();
      setNotice('Đã thêm ca làm việc.');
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
    {admin && <details className="detail-section">
      <summary>Thêm ca làm việc</summary>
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
        <div className="fields">
          <label>Bắt đầu<input name="starts" type="time" required disabled={busy} /></label>
          <label>Kết thúc<input name="ends" type="time" required disabled={busy} /></label>
        </div>
        <label>Ghi chú<input name="note" maxLength={150} disabled={busy} /></label>
        {saveError && <p role="alert" className="notice">{saveError}</p>}
        <button disabled={busy || !day || !people || !employeeId}>Lưu ca làm việc</button>
      </form>
    </details>}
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
