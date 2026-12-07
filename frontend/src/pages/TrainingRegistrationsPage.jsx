import studyShifts from '../../../src/main/resources/study-shifts.json';
import StatusBadge from '../components/StatusBadge.jsx';
import StatusToast from '../components/StatusToast.jsx';
import React, { useEffect, useRef, useState } from 'react';
import { StudentAccountForm } from './AdminPage.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import SearchableSelect, { normalizeSearch } from '../components/SearchableSelect.jsx';
import CourseCover from '../components/CourseCover.jsx';
import { money } from './TuitionPage.jsx';
import { api } from '../services/api.js';

const shifts = Object.fromEntries(Object.entries(studyShifts).map(([key, shift]) => [key, shift.label]));
shifts[''] = 'Chưa chọn ca';
const pageSize = 20;
const weekdayLabel = day => Number(day) === 8 ? 'Chủ nhật' : 'Thứ ' + day;

function SearchStudent({ person, onPick, onError, onCreate }) {
  const [term, setTerm] = useState('');
  const [result, setResult] = useState(null);
  const query = term.trim();
  useEffect(() => {
    const controller = new AbortController();
    const timer = setTimeout(() => api.staffStudents(query, controller.signal)
      .then(items => { if (!controller.signal.aborted) setResult({ query, items }); })
      .catch(error => {
        if (controller.signal.aborted) return;
        setResult({ query, items: [], error: true });
        onError(error);
      }), query ? 300 : 0);
    return () => { clearTimeout(timer); controller.abort(); };
  }, [query, onError]);
  const current = result?.query === query ? result : null;
  const items = current?.items ?? [];
  const options = [...items, ...(person && !items.some(item => item.id === person.id) ? [person] : [])]
    .map(item => ({
      value: item.id,
      label: [item.fullName, item.studentCode, item.phone].filter(Boolean).join(' · '),
      item,
      hidden: person?.id === item.id && !items.includes(item) && Boolean(query),
    }));
  const create = onCreate && current && !current.error && items.length === 0;
  return <SearchableSelect label="Học viên" placeholder="Nhập tên, mã, số điện thoại hoặc email…"
    value={person?.id ?? ''} options={options} onQueryChange={setTerm} clearOnEmpty pending={!current}
    emptyText={current?.error ? 'Không tải được kết quả. Hãy thử lại.' : 'Không tìm thấy học viên'}
    emptyAction={create && <div className="training-student-empty">
      <p>Tạo hồ sơ nếu học viên chưa có tài khoản.</p>
      <CreateStudentButton onClick={() => onCreate(query)} />
    </div>}
    onChange={(_value, option) => onPick(option.item ?? null)} />;
}

function CreateStudentButton({ onClick }) {
  return <button type="button" className="outline training-create-student" onClick={onClick}>
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" aria-hidden="true">
      <circle cx="9" cy="7" r="3" /><path d="M3 21v-2a5 5 0 0 1 5-5h2a5 5 0 0 1 5 5v2m3-12v6m-3-3h6" />
    </svg>
    Tạo học viên mới
  </button>;
}

function CourseCard({ item, registration, disabled, onAction, onResume }) {
  const status = registration?.status;
  const action = !status ? 'Đăng ký' : status === 'PENDING'
    ? (registration.invoiceCode ? 'Xem hóa đơn' : 'Xem đơn')
    : status === 'PAID_PENDING_ASSIGNMENT' ? 'Xếp lớp' : 'Xem lớp học';
  return <article className="course-tile training-course">
    <CourseCover src={item.imageUrl || item.courseImageUrl} />
    <div className="course-tile-body">
      <h3>{item.name ?? item.courseName}</h3>
      <p>{item.description ?? item.courseDescription}</p>
      <div className="training-course-actions">
        <strong>{Number(registration?.amount ?? item.tuition) > 0 ? money(registration?.amount ?? item.tuition) : 'Chưa có học phí'}</strong>
        {status && <div><StatusBadge status={status === 'PENDING' ? 'COUNTER_COLLECTION' : status} /></div>}
        <button type="button" disabled={disabled || (action === 'Xem lớp học' && !registration.classId)}
          className={registration ? 'outline' : undefined} onClick={onAction}>{action}</button>
        {registration?.status === 'PENDING' && registration.hasStaffQr &&
          <button type="button" disabled={disabled} onClick={onResume}>Tiếp tục thanh toán VietQR</button>}
      </div>
    </div>
  </article>;
}

const dateLabel = value => value ? String(value).slice(0, 10).split('-').reverse().join('/') : '—';

export default function TrainingRegistrationsPage({ student, initialCourse, onError }) {
  const [counts, setCounts] = useState({});
  const [newStudent, setNewStudent] = useState(null);
  const [courses, setCourses] = useState(null);
  const catalog = courses ?? [];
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
  const [tab, setTab] = useState('catalog');
  const [overview, setOverview] = useState(null);
  const [overviewError, setOverviewError] = useState('');
  const [detail, setDetail] = useState(null);
  const [changingStudent, setChangingStudent] = useState(false);
  const activeOverview = overview?.student.id === person?.id ? overview : null;
  const studentDetails = activeOverview?.student ?? person;
  const registered = activeOverview?.items ?? [];
  const byCourse = new Map();
  for (const item of registered) {
    if (!byCourse.has(item.courseId)) byCourse.set(item.courseId, item);
  }
  useEffect(() => {
    if (!person?.id) return;
    const controller = new AbortController();
    let loading = false;
    const refresh = () => {
      if (loading) return;
      loading = true;
      return api.trainingStudentRegistrations(person.id, controller.signal)
      .then(data => {
        if (!controller.signal.aborted) { setOverview(data); setOverviewError(''); }
      }).catch(error => {
        if (!controller.signal.aborted) {
          setOverviewError(error.message);
          if (error.status === 401) onError(error);
        }
      }).finally(() => { loading = false; });
    };
    refresh();
    const timer = setInterval(refresh, 10000);
    window.addEventListener('focus', refresh);
    return () => { controller.abort(); clearInterval(timer); window.removeEventListener('focus', refresh); };
  }, [person?.id, revision, onError]);

  function pickStudent(item) {
    if (item?.id !== person?.id) { setOverview(null); setOverviewError(''); }
    setPerson(item);
    setChangingStudent(false);
    setCoursePage(1);
    setPage(1);
    setRows([]);
    setOptions(null);
  }

  function registrationAction(item) {
    if (item.status === 'PAID_PENDING_ASSIGNMENT') {
      open({ ...item, id: item.enrollmentId, classId: item.placementClassId, fullName: studentDetails.fullName });
    } else setDetail(item);
  }
  const [register, setRegister] = useState(false);
  const [cashRegistration, setCashRegistration] = useState(null);
  const submittingRegistration = useRef(false);
  const [registrationCourse, setRegistrationCourse] = useState('');
  const [registrationError, setRegistrationError] = useState('');
  const [preferences, setPreferences] = useState([]);
  const [shift, setShift] = useState('');
  const [preference, setPreference] = useState('');
  const [preferredDays, setPreferredDays] = useState([]);
  const [method, setMethod] = useState('CASH');
  const [transfer, setTransfer] = useState(null);
  const [transferError, setTransferError] = useState('');

  async function resumeTransfer(item) {
    if (submittingRegistration.current) return;
    submittingRegistration.current = true;
    setBusy(true);
    try {
      const payment = await api.staffCounterStatus(item.orderCode);
      setDetail(null);
      if (payment.status === 'PENDING' && payment.qrUrl) {
        setTransferError('');
        setTransfer({ orderCode: item.orderCode, payment });
      } else {
        setMessage('Đơn đã đổi trạng thái. Danh sách đăng ký đã được làm mới.');
        setRevision(value => value + 1);
      }
    } catch (error) {
      onError(error);
    } finally {
      submittingRegistration.current = false;
      setBusy(false);
    }
  }

  async function confirmTransfer() {
    if (submittingRegistration.current) return;
    submittingRegistration.current = true;
    setBusy(true);
    setTransferError('');
    try {
      const payment = await api.reportStaffTransfer(transfer.orderCode);
      setTransfer(null);
      setMessage(payment.status === 'PENDING' ? 'Đã báo chuyển khoản. Đơn đang chờ xác minh.'
        : ['ENROLLED', 'PAID_PENDING_ASSIGNMENT'].includes(payment.status) ? 'Đã ghi nhận học phí chuyển khoản.'
          : 'Đơn đã đổi trạng thái. Xem chi tiết ở Kế toán.');
      setRevision(value => value + 1);
    } catch (error) {
      setTransferError(error.message);
    } finally {
      submittingRegistration.current = false;
      setBusy(false);
    }
  }

  const transferCode = transfer?.orderCode;
  useEffect(() => {
    if (!transferCode) return;
    const controller = new AbortController();
    let checking = false;
    const timer = setInterval(async () => {
      if (checking || submittingRegistration.current) return;
      checking = true;
      try {
        const payment = await api.staffCounterStatus(transferCode, controller.signal);
        if (controller.signal.aborted || payment.status === 'PENDING') return;
        setTransfer(null);
        setMessage(['ENROLLED', 'PAID_PENDING_ASSIGNMENT'].includes(payment.status)
          ? 'Đã ghi nhận học phí chuyển khoản.' : 'Đơn đã đổi trạng thái. Xem chi tiết ở Kế toán.');
        setRevision(value => value + 1);
      } catch {
        // Keep the QR available while the connection recovers.
      } finally { checking = false; }
    }, 3000);
    return () => { controller.abort(); clearInterval(timer); };
  }, [transferCode]);
  const assigning = options?.row;
  const matchingCourses = catalog.filter(item => item.status === 'ACTIVE' && item.catalogListed !== false).filter(item => normalizeSearch(item.name + ' ' + item.id).includes(normalizeSearch(query)))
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
    api.staffRegistrations(person?.id, page, controller.signal, course, true).then(result => { if (!controller.signal.aborted) setRows(result); })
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
    setChangingStudent(false);
    setRegistrationCourse(courseId);
    setPreferences([]);
    setPreference('');
    setShift('');
    setPreferredDays([]); setMethod('CASH');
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
      setRows(previous => previous.map(item => item.id === row.id ? { ...item, status: "CONFIRMED", classCode: options.items.find(target => target.id === chosen)?.classCode } : item));
      setOptions(null);
      setMessage('Đã xếp lớp thành công cho ' + row.fullName + '.');
      setRevision(value => value + 1);
    } catch (error) { onError(error); } finally { setBusy(false); }
  }
  const registrationCourseDetails = catalog.find(item => item.id === registrationCourse);
  const hasTuition = Number(registrationCourseDetails?.tuition) > 0;

  function prepareCounter(event) {
    event.preventDefault();
    if (!person || !hasTuition || !activeOverview || byCourse.has(registrationCourse)) return;
    setRegistrationError('');
    const draft = {
      courseName: registrationCourseDetails.name, studentName: person.fullName,
      request: { studentId: person.id, courseId: registrationCourse,
        classId: preference || null, autoPlace: method === 'BANK_TRANSFER' && Boolean(preference),
        preferredShift: preference ? null : shift || null, preferredDays: preference ? [] : preferredDays, method },
    };
    createCounter(draft);
  }

  async function createCounter(draft) {
    if (submittingRegistration.current) return;
    submittingRegistration.current = true;
    setBusy(true);
    setRegistrationError('');
    try {
      const result = await api.staffCounter(draft.request);
      if (draft.request.method === 'CASH') {
        setCashRegistration({ ...result, studentName: draft.studentName, courseName: draft.courseName });
      } else if (result.payment?.status === 'PENDING') {
        setTransferError('');
        setTransfer(result);
      } else {
        setMessage('Đơn đã được ghi nhận.');
      }
      setRegister(false);
      setTab('registered');
      setCourse('');
      setCoursePage(1);
      setRevision(value => value + 1);
    } catch (failure) { setRegistrationError(failure.message); }
    finally {
      submittingRegistration.current = false;
      setBusy(false);
    }
  }

  const cards = tab === 'catalog' ? matchingCourses : registered;
  const currentPage = Math.min(coursePage, Math.max(1, Math.ceil(cards.length / pageSize)));
  const selectedClass = preferences.find(item => item.id === preference);

  return <section className="panel">
    <h1>Đăng ký và xếp lớp</h1>
    <div className="training-student-picker">
      <SearchStudent person={person} onError={onError} onPick={pickStudent} onCreate={setNewStudent} />
      <CreateStudentButton onClick={() => setNewStudent('')} />
      {studentDetails && <p><strong>{studentDetails.fullName}</strong> · {studentDetails.studentCode ?? studentDetails.phone}</p>}
    </div>
    {person && activeOverview && <dl className="training-stats">
      <div><dt>Chờ thanh toán</dt><dd>{registered.filter(item => item.status === 'PENDING').length}</dd></div>
      <div><dt>Chờ xếp lớp</dt><dd>{registered.filter(item => item.status === 'PAID_PENDING_ASSIGNMENT').length}</dd></div>
      <div><dt>Đã xếp lớp</dt><dd>{registered.filter(item => ['ENROLLED', 'COMPLETED'].includes(item.status)).length}</dd></div>
    </dl>}
    {overviewError && <p role="alert">{overviewError} <button type="button" className="secondary"
      onClick={() => setRevision(value => value + 1)}>Thử lại</button></p>}
    {person && !activeOverview && !overviewError && <p role="status">Đang tải đăng ký…</p>}
    <nav className="action-row training-tabs" aria-label="Đăng ký và xếp lớp">
      {[['catalog', 'Đăng ký khóa học'], ['registered', 'Khóa học đã đăng ký']].map(([value, label]) =>
        <button key={value} type="button" className="secondary" aria-pressed={tab === value}
          onClick={() => { setTab(value); setCoursePage(1); setCourse(''); }}>{label}</button>)}
    </nav>
    {message && <StatusToast onClose={() => setMessage('')}>{message}</StatusToast>}
    {transfer && <ActionDialog title="Chuyển khoản học phí" busy={busy} onClose={() => {
      setTransfer(null);
      setMessage('Đơn chuyển khoản vẫn đang chờ ghi nhận.');
    }}>
      <div className="qr-payment">
        <img src={transfer.payment.qrUrl} alt="Mã VietQR chuyển khoản học phí" referrerPolicy="no-referrer" />
        <div className="qr-payment-details">
          <strong>{money(transfer.payment.amount)}</strong>
          <p>Tài khoản nhận <strong>{transfer.payment.receivingAccount}</strong></p>
          <label>Nội dung chuyển khoản<input value={transfer.payment.paymentCode} readOnly /></label>
          <p role="status">Đang chờ giao dịch chuyển khoản.</p>
          {transferError && <p className="notice" role="alert">{transferError}</p>}
          <button type="button" disabled={busy} onClick={confirmTransfer}>
            {busy ? 'Đang xử lý…' : 'Xác nhận đã thanh toán'}
          </button>
        </div>
      </div>
    </ActionDialog>}
    {cashRegistration && <ActionDialog title="Đăng ký thành công" showCloseButton={false}
      onClose={() => setCashRegistration(null)}>
      <p><span aria-hidden="true">✓ </span>Đơn đăng ký đã được chuyển đến bộ phận kế toán.</p>
      <dl className="fields detail-section">
        <div><dt>Học viên</dt><dd>{cashRegistration.studentName}</dd></div>
        <div><dt>Mã học viên</dt><dd>{cashRegistration.studentCode}</dd></div>
        <div><dt>Khóa học</dt><dd>{cashRegistration.courseName}</dd></div>
        <div><dt>Mã hóa đơn</dt><dd><code>{cashRegistration.invoiceCode}</code></dd></div>
        <div><dt>Học phí</dt><dd>{money(cashRegistration.amount)}</dd></div>
        <div><dt>Phương thức</dt><dd>Tiền mặt tại quầy</dd></div>
        <div><dt>Trạng thái</dt><dd><StatusBadge status="COUNTER_COLLECTION" /></dd></div>
      </dl>
      <p>Vui lòng hướng dẫn học viên đến quầy kế toán để đóng học phí. Sau khi thanh toán, đăng ký sẽ chuyển sang chờ xếp lớp.</p>
      <form method="dialog"><button type="submit">Hoàn tất</button></form>
    </ActionDialog>}
      {register && newStudent === null && <ActionDialog title="Đăng ký khóa học" busy={busy} className="training-registration-dialog" onClose={() => setRegister(false)}>
      <form onSubmit={prepareCounter} className="training-registration-form">
      <div className="training-registration-body">
        <fieldset disabled={busy}><legend>Học viên</legend>
          {(!person || changingStudent) ? <>
            <SearchStudent person={null} onError={onError} onPick={pickStudent} onCreate={setNewStudent} />
            <CreateStudentButton onClick={() => setNewStudent('')} />
          </> : <div className="action-row">
            <strong>{studentDetails.fullName}{studentDetails.studentCode && ' · ' + studentDetails.studentCode}</strong>
            <button type="button" className="outline" onClick={() => setChangingStudent(true)}>Đổi học viên</button>
          </div>}
        </fieldset>
        <fieldset disabled={busy}><legend>Khóa học</legend>
        {registrationCourseDetails && <div className="training-course-preview"><CourseCover src={registrationCourseDetails.imageUrl} /></div>}
        <label>Khóa học<select value={registrationCourse} required onChange={event => {
          setRegistrationCourse(event.target.value); setPreference(''); setPreferences([]); setRegistrationError('');
        }}><option value="">Chọn khóa học</option>{catalog.filter(item => item.status === 'ACTIVE' && item.catalogListed !== false).map(item =>
          <option value={item.id} key={item.id}>{item.name}</option>)}</select></label>
        </fieldset>
        <fieldset disabled={busy || !person || !registrationCourse}><legend>Lớp học</legend>
        <label>Phương án xếp lớp<select value={preference} disabled={!registrationCourse}
          onChange={event => setPreference(event.target.value)}>
          <option value="">Đăng ký trước, xếp lớp sau</option>
          {preferences.map(item => <option key={item.id} value={item.id}>{item.classCode} · {item.occupied}/{item.capacity} đã xếp
            {item.weekdays && ' · ' + item.weekdays.split(',').map(day => day === '8' ? 'CN' : 'Thứ ' + day).join(', ')}
            {item.shifts && ' · ' + item.shifts.split(',').map(key => shifts[key]).join(', ')}</option>)}
        </select></label>
        {selectedClass && <p>{[selectedClass.weekdays?.split(',').map(weekdayLabel).join(', '), selectedClass.lessonTimes]
          .filter(Boolean).join(' · ') || 'Lớp chưa có lịch học.'}</p>}
        {!preference && <label>Ca học mong muốn<select value={shift} onChange={event => setShift(event.target.value)}>
          <option value="">Chưa chọn ca</option>{Object.entries(shifts).filter(([key]) => key).map(([key, name]) =>
            <option key={key} value={key}>{name}</option>)}</select></label>}
        {!preference && <fieldset><legend>Ngày có thể học</legend><div className="action-row">
          {[2, 3, 4, 5, 6, 7, 8].map(day => <label className="check" key={day}>
            <input type="checkbox" checked={preferredDays.includes(day)} onChange={event =>
              setPreferredDays(previous => event.target.checked ? [...previous, day] : previous.filter(value => value !== day))} />
            {weekdayLabel(day)}
          </label>)}
        </div></fieldset>}
        </fieldset>
        <fieldset disabled={busy}><legend>Thanh toán</legend>
        <label>Phương thức<select value={method} onChange={event => setMethod(event.target.value)}>
          <option value="CASH">Tiền mặt</option><option value="BANK_TRANSFER">Chuyển khoản VietQR</option>
        </select></label>
        <p>{method === 'CASH' ? 'Hóa đơn sẽ chuyển đến Kế toán để thu tại quầy.' : 'Mã VietQR sẽ mở sau khi xác nhận đăng ký.'}</p>
        {registrationCourseDetails && !hasTuition && <p className="notice">Khóa học chưa có học phí. Hãy cập nhật trong Danh mục đào tạo.</p>}
        {preference && method === 'BANK_TRANSFER' && <p>Hệ thống tự xếp lớp khi đã thu đủ học phí và lớp còn chỗ.</p>}
        </fieldset>
        {person && byCourse.has(registrationCourse) && <p className="notice">Học viên đã đăng ký khóa này. Xem trạng thái ở tab Khóa học đã đăng ký.</p>}
        {overviewError && !activeOverview && <p role="alert">{overviewError}</p>}
        {registrationError && <p className="notice" role="alert">{registrationError}</p>}
        </div>
        <div className="training-registration-footer action-row">
        {hasTuition && <strong>Tổng học phí {money(registrationCourseDetails.tuition)}</strong>}
        <button type="button" className="secondary" disabled={busy} onClick={() => setRegister(false)}>Quay lại</button>
        <button disabled={busy || changingStudent || !person || !hasTuition || !activeOverview || byCourse.has(registrationCourse)}>
          {busy ? 'Đang xử lý…' : 'Xác nhận đăng ký'}
        </button>
        </div>
      </form></ActionDialog>}
      {newStudent !== null && <ActionDialog title="Tạo học viên mới" busy={busy} onClose={() => setNewStudent(null)}>
        <StudentAccountForm quick initialPhone={/^\d{9,15}$/.test(newStudent) ? newStudent : ''}
          initialName={/\p{L}/u.test(newStudent) && !newStudent.includes('@') ? newStudent : ''}
          submitLabel="Tạo tài khoản và tiếp tục" onBusy={setBusy} onCreated={(created, result) => {
            pickStudent(created);
            setNewStudent(null);
            if (result.delivery === 'FAILED') setMessage('Đã tạo tài khoản. Chưa gửi được email kích hoạt.');
          }} />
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
    {detail && <ActionDialog title={detail.status === 'PENDING'
      ? (detail.invoiceCode ? 'Hóa đơn ' + detail.invoiceCode : 'Đơn ' + detail.orderCode)
      : 'Lớp ' + detail.classCode} onClose={() => setDetail(null)}>
      <p><strong>{detail.courseName}</strong></p>
      <dl className="fields">
        <div><dt>Học viên</dt><dd>{studentDetails?.fullName}</dd></div>
        {detail.status === 'PENDING' ? <>
          <div><dt>Trạng thái</dt><dd><StatusBadge status="COUNTER_COLLECTION" /></dd></div>
          <div><dt>Học phí</dt><dd>{money(detail.amount)}</dd></div>
          <div><dt>Còn phải thu</dt><dd>{money(detail.amount - Number(detail.paidAmount ?? 0))}</dd></div>
        </> : <>
          <div><dt>Bắt đầu</dt><dd>{dateLabel(detail.startDate)}</dd></div>
          <div><dt>Kết thúc</dt><dd>{dateLabel(detail.endDate)}</dd></div>
        </>}
      </dl>
      {detail.status === 'PENDING' && (detail.hasStaffQr
        ? <button type="button" disabled={busy} onClick={() => resumeTransfer(detail)}>Tiếp tục thanh toán VietQR</button>
        : detail.provider === 'COUNTER' && <p>Hóa đơn đang chờ Kế toán thu tại quầy.</p>)}
    </ActionDialog>}
    {!course ? <>
      {tab === 'catalog' && <label>Tìm khóa học<input value={query} onChange={event => { setQuery(event.target.value); setCoursePage(1); }} /></label>}
      {tab === 'registered' && !person && <p>Chọn học viên để xem các khóa đã đăng ký.</p>}
      {tab === 'registered' && activeOverview && !registered.length && <p>Học viên chưa có đăng ký khóa học.</p>}
      {tab === 'catalog' && (courses === null ? <p role="status">Đang tải danh mục khóa học…</p>
        : !cards.length && <p>Không có khóa học phù hợp.</p>)}
      {cards.length > 0 && <div className="course-gallery detail-section">
        {cards.slice((currentPage - 1) * pageSize, currentPage * pageSize).map(item => {
          const registration = tab === 'registered' ? item : byCourse.get(item.id);
          return <CourseCard key={item.enrollmentId ?? item.orderCode ?? item.id} item={item}
            registration={registration} disabled={busy || Boolean(person && !activeOverview)}
            onAction={() => registration ? registrationAction(registration) : startRegistration(item.id)}
            onResume={() => resumeTransfer(registration)} />;
        })}
      </div>}
      {cards.length > pageSize && <div className="action-row pager">
        <button className="secondary" disabled={currentPage === 1} onClick={() => setCoursePage(currentPage - 1)}>Trang trước</button>
        <span>Trang {currentPage}/{Math.ceil(cards.length / pageSize)}</span>
        <button className="secondary" disabled={currentPage * pageSize >= cards.length}
          onClick={() => setCoursePage(currentPage + 1)}>Trang sau</button>
      </div>}
    </> : <>
      <div className="action-row">
        <button className="secondary" disabled={busy} onClick={() => {
          setCourse(''); setOptions(null); setRegister(false); setPreference(''); setShift(''); setPreferredDays([]); setMethod('CASH'); setPreferences([]);
        }}>Tất cả khóa học</button>
        <strong>{catalog.find(item => item.id === course)?.name}</strong>

      </div>
      {!rows.length && <p>Chưa có đăng ký đã thanh toán phù hợp.</p>}
      {Object.entries(shifts).map(([key, label]) => {
        const group = rows.filter(row => (row.preferredShift ?? '') === key);
        if (!group.length) return null;
        return <section key={key}><h2>{label}</h2><div className="table-scroll"><table className="orders-table">
          <thead><tr><th scope="col">Học viên</th><th scope="col">Lớp</th><th scope="col">Trạng thái</th><th scope="col">Ngày học mong muốn</th><th scope="col">Thao tác</th></tr></thead>
          <tbody>{group.map(row =>
            <tr key={row.id}><td>{row.fullName}<small><code title={row.id}>DK-{row.id.slice(0, 8).toUpperCase()}</code></small></td><td>{row.status === 'PAID_PENDING_ASSIGNMENT' ? (row.classCode || 'Chưa có lớp mong muốn') : row.classCode}</td><td>{row.status === 'PAID_PENDING_ASSIGNMENT' ? 'Chờ xếp lớp' : row.status === 'COMPLETED' ? 'Hoàn thành' : 'Đã xếp lớp'}</td><td>{row.preferredDays ? row.preferredDays.split(',').map(weekdayLabel).join(' · ') : (row.preferredSessions ? row.preferredSessions + ' buổi/tuần' : '—')}</td>
              <td>{row.status === "PAID_PENDING_ASSIGNMENT" && <button className="outline" disabled={busy} onClick={() => open(row)}>Xếp lớp</button>}</td></tr>
          )}</tbody>
        </table></div></section>;
      })}
      {(page > 1 || rows.length === pageSize) && <div className="action-row pager"><button className="secondary" disabled={page <= 1} onClick={() => setPage(page - 1)}>Trang trước</button>
        <span>Trang {page}</span><button className="secondary" disabled={rows.length < pageSize} onClick={() => setPage(page + 1)}>Trang sau</button></div>}
    </>}
  </section>;
}
