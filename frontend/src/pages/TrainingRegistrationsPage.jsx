import studyShifts from '../../../src/main/resources/study-shifts.json';
import StatusToast from '../components/StatusToast.jsx';
import React, { useEffect, useState } from 'react';
import { StudentAccountForm } from './AdminPage.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import CounterCheckoutDialog from '../components/CounterCheckoutDialog.jsx';
import { PAYMENT_WINDOW_MS } from '../components/PaymentCountdown.jsx';
import SearchableSelect, { normalizeSearch } from '../components/SearchableSelect.jsx';
import CourseCover from '../components/CourseCover.jsx';
import { api } from '../services/api.js';

const shifts = Object.fromEntries(Object.entries(studyShifts).map(([key, shift]) => [key, shift.label]));
shifts[''] = 'Chưa chọn ca';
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
  const create = onCreate && current && !current.error && items.length === 0;
  return <SearchableSelect label="Học viên" placeholder="Gõ họ tên hoặc số điện thoại"
    value={person?.id ?? ''} options={options} onQueryChange={setTerm} pending={query.length >= 2 && !current}
    emptyText={current?.error ? 'Chưa tải được kết quả.' : query.length < 2 ?
      'Nhập ít nhất 2 ký tự để tìm học viên.' : 'Không tìm thấy học viên.'}
    emptyAction={create && <button type="button" className="outline" onClick={() => onCreate(query)}>
      + Không tìm thấy? Tạo nhanh tài khoản học viên
    </button>}
    onChange={(_value, option) => onPick(option.item ?? null)} />;
}

export default function TrainingRegistrationsPage({ student, initialCourse, onClear, onError }) {
  const [counts, setCounts] = useState({});
  const [newStudent, setNewStudent] = useState('');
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
  const [paymentDraft, setPaymentDraft] = useState(null);
  const [registrationCourse, setRegistrationCourse] = useState('');
  const [registrationError, setRegistrationError] = useState('');
  const [preferences, setPreferences] = useState([]);
  const [shift, setShift] = useState('');
  const [preference, setPreference] = useState('');
  const [sessions, setSessions] = useState('');

  const assigning = options?.row;
  const matchingCourses = courses.filter(item => normalizeSearch(item.name + ' ' + item.id).includes(normalizeSearch(query)))
    .sort((a, b) => Number(Boolean(counts[b.id])) - Number(Boolean(counts[a.id])) || a.name.localeCompare(b.name, 'vi'));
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

  useEffect(() => {
    if (!course) return;
    const controller = new AbortController();
    api.staffRegistrations(person?.id, page, controller.signal, course).then(setRows)
      .catch(error => { if (!controller.signal.aborted) onError(error); });
    return () => controller.abort();
  }, [person?.id, course, page, revision, onError]);
  useEffect(() => {
    if (!register || !registrationCourse) return;
    const controller = new AbortController();
    api.registrationClasses(registrationCourse, controller.signal)
      .then(items => { if (!controller.signal.aborted) setPreferences(items); })
      .catch(failure => { if (!controller.signal.aborted) setRegistrationError(failure.message); });
    return () => controller.abort();
  }, [register, registrationCourse]);

  function startRegistration(courseId = '') {
    setRegistrationCourse(courseId);
    setPreferences([]);
    setPreference('');
    setShift('');
    setSessions('');
    setRegistrationError('');
    setRegister(true);
  }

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
  function prepareCounter(event) {
    event.preventDefault();
    const selected = courses.find(item => item.id === registrationCourse);
    if (!person || !selected) return;
    setRegistrationError('');
    setPaymentDraft({
      deadline: Date.now() + PAYMENT_WINDOW_MS,
      courseName: selected.name, amount: selected.tuition, studentName: person.fullName,
      request: { studentId: person.id, courseId: registrationCourse,
        classId: preference || null, autoPlace: Boolean(preference),
        preferredShift: preference ? null : shift || null, preferredSessions: sessions ? Number(sessions) : null },
    });
  }

  function discardCounter() {
    setPaymentDraft(null);
    setRegister(false);
    setMessage('Đã hủy đăng ký hộ.');
  }

  async function createCounter() {
    setBusy(true);
    setRegistrationError('');
    try {
      const result = await api.staffCounter(paymentDraft.request);
      setMessage('Đã chuyển đơn ' + result.orderCode + ' cho Kế toán thu học phí.');
      setPaymentDraft(null);
      setRegister(false);
      setRevision(value => value + 1);
    } catch (failure) { setRegistrationError(failure.message); }
    finally { setBusy(false); }
  }

  return <section className="panel">
    <div className="action-row"><h1>Đăng ký và xếp lớp</h1>
      <button type="button" onClick={() => startRegistration(courses.some(item => item.id === course && item.status === 'ACTIVE' && item.catalogListed !== false) ? course : '')}>
        Đăng ký hộ học viên
      </button>
    </div>
    {message && <StatusToast onClose={() => setMessage('')}>{message}</StatusToast>}
    {paymentDraft && <CounterCheckoutDialog draft={paymentDraft} busy={busy} error={registrationError}
      onConfirm={createCounter} onClose={discardCounter} />}
      {register && !newStudent && !paymentDraft && <ActionDialog title="Đăng ký hộ học viên" busy={busy} onClose={() => setRegister(false)}>
      <SearchStudent person={person} onError={onError} onPick={setPerson} onCreate={setNewStudent} />
      <form onSubmit={prepareCounter}>
        <p>{person ? 'Học viên ' + person.fullName : 'Chọn học viên để đăng ký.'}</p>
        <label>Khóa học<select value={registrationCourse} required onChange={event => {
          setRegistrationCourse(event.target.value); setPreference(''); setPreferences([]); setRegistrationError('');
        }}><option value="">Chọn khóa học</option>{courses.filter(item => item.status === 'ACTIVE' && item.catalogListed !== false).map(item =>
          <option value={item.id} key={item.id}>{item.name}</option>)}</select></label>
        <label>Lớp học trực tiếp<select value={preference} disabled={!registrationCourse}
          onChange={event => setPreference(event.target.value)}>
          <option value="">Xếp vào danh sách chờ (Chưa chọn lớp)</option>
          {preferences.map(item => <option key={item.id} value={item.id}>{item.classCode} · {item.occupied}/{item.capacity} đã xếp
            {item.weekdays && ' · ' + item.weekdays.split(',').map(day => day === '8' ? 'CN' : 'Thứ ' + day).join(', ')}
            {item.shifts && ' · ' + item.shifts.split(',').map(key => shifts[key]).join(', ')}</option>)}
        </select></label>
        {!preference && <label>Ca học mong muốn<select value={shift} onChange={event => setShift(event.target.value)}>
          <option value="">Chưa chọn ca</option>{Object.entries(shifts).filter(([key]) => key).map(([key, name]) =>
            <option key={key} value={key}>{name}</option>)}</select></label>}
        <label>Số buổi có thể học/tuần<input type="number" min="1" max="7" step="1" value={sessions}
          onChange={event => setSessions(event.target.value)} /></label>
        {preference && <p>Hệ thống tự xếp lớp khi đã thu đủ học phí và lớp còn chỗ.</p>}
        {registrationError && <p className="notice" role="alert">{registrationError}</p>}
        <button disabled={busy || !person || !registrationCourse}>Tiếp tục thanh toán</button>
      </form></ActionDialog>}
      {newStudent && <ActionDialog title="Tạo tài khoản học viên nhanh" busy={busy} onClose={() => setNewStudent('')}>
        <StudentAccountForm quick initialPhone={/^\d{9,15}$/.test(newStudent) ? newStudent : ''}
          initialName={/\p{L}/u.test(newStudent) ? newStudent : ''}
          submitLabel="Tạo tài khoản và tiếp tục" onBusy={setBusy} onCreated={(created, result) => {
            setPerson(created);
            setPage(1);
            setNewStudent('');
            if (result.delivery === 'FAILED') setMessage('Đã tạo tài khoản. Chưa gửi được email kích hoạt.');
          }} />
      </ActionDialog>}
    {!course ? <>
      <label>Tìm khóa học<input value={query} onChange={event => { setQuery(event.target.value); setCoursePage(1); }} /></label>
      {matchingCourses.length === 0 ? <p>Không có khóa học phù hợp.</p> : <div className="course-gallery detail-section">
        {matchingCourses.slice((coursePage - 1) * pageSize, coursePage * pageSize).map(item =>
          <button type="button" className="course-tile course-tile-button" key={item.id}
            aria-label={'Mở danh sách của ' + item.name}
            onClick={() => { setCourse(item.id); setPage(1); setRows([]); }}>
            <CourseCover src={item.imageUrl} />
            <div className="course-tile-body">
              <h2>{item.name}</h2>
              {counts[item.id] > 0 && <span className="placement-pending">Chờ xếp {counts[item.id]} HV</span>}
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
          setCourse(''); setOptions(null); setRegister(false); setPreference(''); setShift(''); setSessions(''); setPreferences([]);
        }}>Tất cả khóa học</button>
        <strong>{courses.find(item => item.id === course)?.name}</strong>

      </div>
      <SearchStudent person={person} onError={onError} onPick={item => {
        setPerson(item);
        setPage(1);
        setOptions(null);
        if (!item && student) onClear();
      }} />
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
          <thead><tr><th scope="col">Học viên</th><th scope="col">Lớp mong muốn</th><th scope="col">Buổi/tuần</th><th scope="col">Thao tác</th></tr></thead>
          <tbody>{group.map(row =>
            <tr key={row.id}><td>{row.fullName}<small><code title={row.id}>DK-{row.id.slice(0, 8).toUpperCase()}</code></small></td><td>{row.classCode || 'Chưa chọn lớp'}</td><td>{row.preferredSessions ?? '—'}</td>
              <td><button className="outline" disabled={busy} onClick={() => open(row)}>Xếp lớp</button></td></tr>
          )}</tbody>
        </table></div></section>;
      })}
      <div className="action-row pager"><button className="secondary" disabled={page <= 1} onClick={() => setPage(page - 1)}>Trang trước</button>
        <span>Trang {page}</span><button className="secondary" disabled={rows.length < pageSize} onClick={() => setPage(page + 1)}>Trang sau</button></div>
    </>}
  </section>;
}
