import StatusToast from '../components/StatusToast.jsx';
import React, { useEffect, useState } from 'react';
import ActionDialog from '../components/ActionDialog.jsx';
import SearchableSelect, { normalizeSearch } from '../components/SearchableSelect.jsx';
import { api } from '../services/api.js';

const shifts = { MORNING: 'Ca sáng', AFTERNOON: 'Ca chiều', EVENING: 'Ca tối', '': 'Chưa chọn ca' };
const pageSize = 20;

function SearchStudent({ person, onPick, onError, onCreate }) {
  const [term, setTerm] = useState('');
  const [result, setResult] = useState(null);
  const query = term.trim();
  useEffect(() => {
    if (query.length < 2) return;
    const controller = new AbortController();
    const timer = setTimeout(() => api.staffStudents(query, controller.signal)
      .then(items => { if (!controller.signal.aborted) setResult({ query, items }); })
      .catch(error => {
        if (controller.signal.aborted) return;
        setResult({ query, items: [], error: true });
        onError(error);
      }), 300);
    return () => { clearTimeout(timer); controller.abort(); };
  }, [query, onError]);
  const current = query.length >= 2 && result?.query === query ? result : null;
  const items = current?.items ?? [];
  const options = [...items, ...(person && !items.some(item => item.id === person.id) ? [person] : [])]
    .map(item => ({
      value: item.id,
      label: [item.fullName, item.phone || item.studentCode].filter(Boolean).join(' · '),
      item,
      hidden: person?.id === item.id && !items.includes(item) && query.length >= 2,
    }));
  const missingPhone = /^\d{9,15}$/.test(query) && current && !current.error && !items.some(item => item.phone === query);
  return <><SearchableSelect label="Học viên" placeholder="Gõ họ tên hoặc số điện thoại"
    value={person?.id ?? ''} options={options} onQueryChange={setTerm} pending={query.length >= 2 && !current}
    emptyText={current?.error ? 'Chưa tải được kết quả.' : query.length < 2 ?
      'Nhập ít nhất 2 ký tự để tìm học viên.' : 'Không tìm thấy học viên.'}
    onChange={(_value, option) => onPick(option.item ?? null)} />
    {onCreate && missingPhone && <button type="button" className="outline"
      onClick={() => onCreate(query)}>Tạo tài khoản cho {query}</button>}
  </>;
}

export default function TrainingRegistrationsPage({ student, initialCourse, onClear, onError }) {
  const [counts, setCounts] = useState({});
  const [newPhone, setNewPhone] = useState('');
  const [quickError, setQuickError] = useState('');
  const [courses, setCourses] = useState([]);
  const [course, setCourse] = useState(initialCourse ?? '');
  const [query, setQuery] = useState('');
  const [coursePage, setCoursePage] = useState(1);
  const [rows, setRows] = useState([]);
  const [page, setPage] = useState(1);
  const [revision, setRevision] = useState(0);
  const [options, setOptions] = useState(null);
  const [chosen, setChosen] = useState('');
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);
  const [person, setPerson] = useState(student);
  const [register, setRegister] = useState(false);
  const [preferences, setPreferences] = useState([]);
  const [shift, setShift] = useState('');
  const [preference, setPreference] = useState('');
  const assigning = options?.row;
  const matchingCourses = courses.filter(item => normalizeSearch(item.name + ' ' + item.id).includes(normalizeSearch(query)));
  useEffect(() => {
    let active = true;
    api.trainingCourses().then(items => { if (active) setCourses(items); }).catch(onError);
    return () => { active = false; };
  }, [onError]);
  useEffect(() => {
    let active = true;
    api.placementCounts().then(items => {
      if (active) setCounts(Object.fromEntries(items.map(item => [item.courseId, item.pending])));
    }).catch(error => { if (active) onError(error); });
    return () => { active = false; };
  }, [revision, onError]);

  async function createAccount(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const phone = newPhone;
    const fullName = form.get('name').trim();
    setBusy(true);
    setQuickError('');
    try {
      const created = await api.createStudent({ emailActivation: true,
        account: { phone, username: phone, fullName, email: form.get('email').trim() } });
      setPerson({ id: created.profileId, fullName, phone });
      setNewPhone('');
      if (created.delivery === 'FAILED') setMessage('Đã tạo tài khoản. Chưa gửi được email kích hoạt.');
    } catch (error) { setQuickError(error.message); }
    finally { setBusy(false); }
  }

  useEffect(() => {
    if (!course) return;
    const controller = new AbortController();
    api.staffRegistrations(person?.id, page, controller.signal, course).then(setRows)
      .catch(error => { if (!controller.signal.aborted) onError(error); });
    return () => controller.abort();
  }, [person?.id, course, page, revision, onError]);
  useEffect(() => {
    if (!register || !course) return;
    let active = true;
    api.managedCourseClasses(course)
      .then(items => { if (active) setPreferences(items.filter(item => item.status === 'OPEN')); })
      .catch(error => { if (active) onError(error); });
    return () => { active = false; };
  }, [register, course, onError]);

  async function open(row) {
    setOptions({ row, items: [] });
    setChosen('');
    setBusy(true);
    onError(null);
    try { setOptions({ row, items: await api.assignmentClasses(row.id) }); }
    catch (error) { onError(error); } finally { setBusy(false); }
  }
  async function assign(row) {
    setBusy(true);
    try {
      await api.assignClass(row.id, row.classId, chosen);
      setRows(previous => previous.filter(item => item.id !== row.id));
      setOptions(null);
      setMessage('Đã xếp lớp thành công cho ' + row.fullName + '.');
      setRevision(value => value + 1);
    } catch (error) { onError(error); } finally { setBusy(false); }
  }
  async function create(event) {
    event.preventDefault();
    setBusy(true);
    try {
      const result = await api.staffCounter({ studentId: person.id, classId: preference, preferredShift: shift });
      setMessage('Đã tạo đăng ký chờ thu tiền. Mã đơn ' + result.orderCode + '.');
      setRegister(false);
    } catch (error) { onError(error); } finally { setBusy(false); }
  }

  return <section className="panel">
    <h1>Đăng ký và xếp lớp</h1>
    {message && <StatusToast onClose={() => setMessage('')}>{message}</StatusToast>}
    {!course ? <>
      <label>Tìm khóa học<input value={query} onChange={event => { setQuery(event.target.value); setCoursePage(1); }} /></label>
      {matchingCourses.length === 0 ? <p>Không có khóa học phù hợp.</p> : <div className="course-gallery detail-section">
        {matchingCourses.slice((coursePage - 1) * pageSize, coursePage * pageSize).map(item =>
          <button type="button" className="course-tile course-tile-button" key={item.id}
            aria-label={'Mở danh sách của ' + item.name}
            onClick={() => { setCourse(item.id); setPage(1); setRows([]); }}>
            <img src="/course-cover.jpg" alt="" loading="lazy" />
            <div className="course-tile-body">
              <h2>{item.name}</h2>
              <span>{counts[item.id] ?? 0} chờ xếp lớp</span>
              {item.description && <p>{item.description}</p>}
            </div>
          </button>)}
      </div>}
      {matchingCourses.length > pageSize && <div className="action-row pager">
        <button className="secondary" disabled={coursePage === 1} onClick={() => setCoursePage(coursePage - 1)}>Trang trước</button>
        <span>Trang {coursePage}/{Math.ceil(matchingCourses.length / pageSize)}</span>
        <button className="secondary" disabled={coursePage * pageSize >= matchingCourses.length}
          onClick={() => setCoursePage(coursePage + 1)}>Trang sau</button>
      </div>}
    </> : <>
      <div className="action-row">
        <button className="secondary" disabled={busy} onClick={() => {
          setCourse(''); setOptions(null); setRegister(false); setPreference(''); setShift(''); setPreferences([]);
        }}>Tất cả khóa học</button>
        <strong>{courses.find(item => item.id === course)?.name}</strong>
        <button className="outline" onClick={() => setRegister(value => !value)}>{register ? 'Đóng đăng ký' : 'Đăng ký hộ học viên'}</button>
      </div>
      <SearchStudent person={person} onError={onError} onPick={item => {
        setPerson(item);
        setPage(1);
        setOptions(null);
        if (!item && student) onClear();
      }} />
      {register && !newPhone && <ActionDialog title="Đăng ký hộ học viên" busy={busy} onClose={() => setRegister(false)}>
      <SearchStudent person={person} onError={onError} onPick={setPerson} onCreate={phone => { setQuickError(''); setNewPhone(phone); }} />
      <form onSubmit={create}>
        <p>{person ? 'Học viên ' + person.fullName : 'Chọn học viên để đăng ký.'}</p>
        <label>Ca học<select value={shift} required onChange={event => setShift(event.target.value)}>
          <option value="">Chọn ca</option>{Object.entries(shifts).filter(([key]) => key).map(([key, name]) =>
            <option key={key} value={key}>{name}</option>)}</select></label>
        <SearchableSelect label="Lớp mong muốn" value={preference} required onChange={setPreference}
          placeholder="Gõ mã lớp" options={preferences.map(item => ({ value: item.id, label: item.classCode }))} />
        <button disabled={busy || !person || !shift || !preference}>Tạo đăng ký thu tại quầy</button>
      </form></ActionDialog>}
      {newPhone && <ActionDialog title="Tạo tài khoản học viên" busy={busy} onClose={() => setNewPhone('')}>
        <form onSubmit={createAccount}><fieldset disabled={busy}>
          <label>Số điện thoại<input value={newPhone} readOnly /></label>
          <label>Họ và tên<input name="name" required maxLength={150} /></label>
          <label>Email nhận link kích hoạt<input name="email" type="email" required maxLength={254} /></label>
          {quickError && <p role="alert">{quickError}</p>}
          <button>Tạo tài khoản và tiếp tục</button>
        </fieldset></form>
      </ActionDialog>}
      {assigning && <ActionDialog title={'Xếp lớp cho ' + assigning.fullName} busy={busy} onClose={() => setOptions(null)}>
        <SearchableSelect label="Lớp nhận" disabled={busy} value={chosen} onChange={setChosen}
          placeholder={busy ? 'Đang xử lý…' : 'Gõ mã lớp'}
          options={options.items.filter(item =>
            !assigning.preferredShift || item.shifts?.split(',').includes(assigning.preferredShift))
            .map(item => ({ value: item.id, label: item.classCode + ' · Còn ' + item.remaining + ' chỗ' }))} />
        <div className="action-row">
          <button disabled={busy || !chosen} onClick={() => assign(assigning)}>Xác nhận xếp lớp</button>
          <button className="secondary" disabled={busy} onClick={() => setOptions(null)}>Đóng</button>
        </div>
      </ActionDialog>}
      {!rows.length && <p>Chưa có đăng ký đã thanh toán đang chờ xếp lớp.</p>}
      {Object.entries(shifts).map(([key, label]) => {
        const group = rows.filter(row => (row.preferredShift ?? '') === key);
        if (!group.length) return null;
        return <section key={key}><h2>{label}</h2><div className="table-scroll"><table className="orders-table">
          <thead><tr><th scope="col">Học viên</th><th scope="col">Lớp mong muốn</th><th scope="col">Thao tác</th></tr></thead>
          <tbody>{group.map(row =>
            <tr key={row.id}><td>{row.fullName}<small><code title={row.id}>DK-{row.id.slice(0, 8).toUpperCase()}</code></small></td><td>{row.classCode}</td>
              <td><button className="outline" disabled={busy} onClick={() => open(row)}>Xếp lớp</button></td></tr>
          )}</tbody>
        </table></div></section>;
      })}
      <div className="action-row pager"><button className="secondary" disabled={page <= 1} onClick={() => setPage(page - 1)}>Trang trước</button>
        <span>Trang {page}</span><button className="secondary" disabled={rows.length < pageSize} onClick={() => setPage(page + 1)}>Trang sau</button></div>
    </>}
  </section>;
}
