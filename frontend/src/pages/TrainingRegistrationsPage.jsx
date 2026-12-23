import { entranceRule, validEntranceScore as scoreMeetsScale } from '../services/scoreRules.js';
import NumericInput from '../components/NumericInput.jsx';
import CashHandover from './CashHandover.jsx';
import studyShifts from '../../../src/main/resources/study-shifts.json';
import { scheduleGroups, scheduleForDays } from '../services/studySchedule.js';
import StatusBadge from '../components/StatusBadge.jsx';
import StatusToast from '../components/StatusToast.jsx';
import React, { useEffect, useRef, useState } from 'react';
import { StudentAccountForm } from './AdminPage.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import SearchableSelect, { normalizeSearch } from '../components/SearchableSelect.jsx';
import CourseCover from '../components/CourseCover.jsx';
import { money } from './TuitionPage.jsx';
import { api } from '../services/api.js';
import useRegistrationSchedule from '../hooks/useRegistrationSchedule.js';
import RegistrationScheduleNotice from '../components/RegistrationScheduleNotice.jsx';

const shifts = Object.fromEntries(Object.entries(studyShifts).map(([key, shift]) => [key, shift.label]));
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
  const [assignmentError, setAssignmentError] = useState('');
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
    if (item?.id !== person?.id) setEntranceScore('');setEntranceInvalid(false);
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
  const [registrationCouponCode, setRegistrationCouponCode] = useState('');
  const [eligibleCoupons, setEligibleCoupons] = useState([]);
  const [couponLoading, setCouponLoading] = useState(false);
  const [registrationError, setRegistrationError] = useState('');
  const [preferenceNote, setPreferenceNote] = useState('');
  const [entranceScore, setEntranceScore] = useState('');
  const [entranceInvalid,setEntranceInvalid]=useState(false);
  const [shift, setShift] = useState('');
  const [preferredDays, setPreferredDays] = useState([]);
  const [method, setMethod] = useState('CASH');
  const [transfer, setTransfer] = useState(null);
  const [transferError, setTransferError] = useState('');
  const registrationSchedule = useRegistrationSchedule({ studentId: person?.id, courseId: registrationCourse,
    shift, days: preferredDays, staff: true,
    enabled: register && !changingStudent && Boolean(activeOverview) && !byCourse.has(registrationCourse), onError });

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
      window.dispatchEvent(new Event('work-queue-refresh'));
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
  const assignmentChoices = (options?.items ?? []).filter(item =>
    !assigning?.preferredShift || item.shifts?.split(',').includes(assigning.preferredShift));
  const matchingCourses = catalog.filter(item => item.status === 'ACTIVE' && item.catalogListed !== false && Number(item.tuition) > 0).filter(item => normalizeSearch(item.name + ' ' + item.id).includes(normalizeSearch(query)))
    .sort((a, b) => Number(Boolean(counts[b.id])) - Number(Boolean(counts[a.id])) || a.name.localeCompare(b.name, 'vi'));
  useEffect(() => {
    let active = true;
    api.trainingCourses().then(items => { if (active) setCourses(items); }).catch(onError);
    return () => { active = false; };
  }, [onError]);
  useEffect(() => {
    if (!person?.id || !registrationCourse) {
      setEligibleCoupons([]);
      setRegistrationCouponCode('');
      setCouponLoading(false);
      return;
    }
    const controller = new AbortController();
    setCouponLoading(true);
    api.trainingCoupons(person.id, registrationCourse, controller.signal).then(items => {
      if (!controller.signal.aborted) {
        setEligibleCoupons(items);
        setRegistrationCouponCode(current => items.some(item => item.code === current) ? current : '');
      }
    }).catch(error => { if (!controller.signal.aborted) onError(error); })
      .finally(() => { if (!controller.signal.aborted) setCouponLoading(false); });
    return () => controller.abort();
  }, [person?.id, registrationCourse, onError]);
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
  function startRegistration(courseId = '') {
    setChangingStudent(false);
    setRegistrationCourse(courseId);
    setRegistrationCouponCode('');
    setEligibleCoupons([]);
    setPreferenceNote('');
    setEntranceScore('');setEntranceInvalid(false);
    setShift('');
    setPreferredDays([]); setMethod('CASH');
    setRegistrationError('');
    setRegister(true);
  }

  async function open(row) {
    setOptions({ row, items: [] });
    setAssignmentError('');
    setChosen('');
    setBusy(true);
    onError(null);
    try { setOptions({ row, items: await api.assignmentClasses(row.id) }); }
    catch (error) { setAssignmentError(error.message); } finally { setBusy(false); }
  }
  async function assign(row) {
    if (busy || !chosen) return;
    setAssignmentError('');
    setBusy(true);
    try {
      await api.assignClass(row.id, row.classId, chosen);
      setRows(previous => previous.map(item => item.id === row.id ? { ...item, status: "CONFIRMED", classCode: options.items.find(target => target.id === chosen)?.classCode } : item));
      setOptions(null);
      setMessage('Đã xếp lớp thành công cho ' + row.fullName + '.');
      setRevision(value => value + 1);
    } catch (error) { setAssignmentError(error.message); } finally { setBusy(false); }
  }
  const registrationCourseDetails = catalog.find(item => item.id === registrationCourse);
  const selectedRegistrationCoupon = eligibleCoupons.find(item => item.code === registrationCouponCode);
  const registrationDue = registrationCourseDetails && Number(registrationCourseDetails.tuition) > 0
    ? Math.max(0, Number(registrationCourseDetails.tuition) - Number(selectedRegistrationCoupon?.discountAmount ?? 0)) : null;
  const hasTuition = Number(registrationCourseDetails?.tuition) > 0;
  const entryRule=entranceRule(registrationCourseDetails?.gradingModel);
  const entryRequired=Number(registrationCourseDetails?.entryScore ?? 0)>0;
  const validEntranceScore = !entranceInvalid && (entranceScore === '' ? !entryRequired : scoreMeetsScale(entranceScore,registrationCourseDetails?.gradingModel) && Number(entranceScore)>=Number(registrationCourseDetails?.entryScore ?? 0));

  function prepareCounter(event) {
    event.preventDefault();
    if (registrationSchedule.blocked) return;
    if (!validEntranceScore) {setRegistrationError('Điểm đầu vào không hợp lệ theo thang điểm khóa học.');return;}
    if (!shift || !scheduleForDays(preferredDays)) {
      setRegistrationError('Bắt buộc chọn ca học và một nhóm lịch học trước khi tạo đơn thanh toán.');
      return;
    }
    if (!person || !hasTuition || !activeOverview || byCourse.has(registrationCourse)) return;
    setRegistrationError('');
    const draft = {
      courseName: registrationCourseDetails.name, studentName: person.fullName,
      request: { studentId: person.id, courseId: registrationCourse, couponCode: registrationCouponCode || null,
        preferredShift: shift || null, preferredDays, preferenceNote: preferenceNote.trim() || null,
        entranceScore: registrationCourseDetails.entryScore != null && entranceScore !== '' ? Number(entranceScore) : null, method },
    };
    createCounter(draft);
  }

  async function createCounter(draft) {
    if (submittingRegistration.current) return;
    submittingRegistration.current = true;
    setBusy(true);
    setRegistrationError('');
    try {
      const check = await api.staffScheduleCheck(draft.request);
      registrationSchedule.update(check);
      if (check.conflicts.length) return;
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

  return <section className="panel">
    <h1>Đăng ký khóa học</h1>
    <CashHandover scope="training" onError={onError} onChanged={()=>setRevision(value=>value+1)} />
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
        <div><dt>Học phí</dt><dd>{money(cashRegistration.tuitionAmount ?? cashRegistration.amount)}</dd></div>
        {cashRegistration.couponCode && <div><dt>Mã giảm giá</dt><dd>{cashRegistration.couponCode}</dd></div>}
        {Number(cashRegistration.discountAmount) > 0 && <div><dt>Được giảm</dt><dd>{money(cashRegistration.discountAmount)}</dd></div>}
        <div><dt>Cần thu</dt><dd>{money(cashRegistration.amount)}</dd></div>
        <div><dt>Phương thức</dt><dd>Tiền mặt tại quầy</dd></div>
        <div><dt>Trạng thái</dt><dd><StatusBadge status="COUNTER_COLLECTION" /></dd></div>
      </dl>
      <p>Vui lòng hướng dẫn học viên đến quầy kế toán để đóng học phí. Sau khi thanh toán, đăng ký sẽ chuyển sang chờ xếp lớp.</p>
      <form method="dialog"><button type="submit">Hoàn tất</button></form>
    </ActionDialog>}
      {register && newStudent === null && <ActionDialog title="Đăng ký khóa học" busy={busy}
        className="training-registration-dialog" onClose={() => setRegister(false)}>
        <form onSubmit={prepareCounter} className="training-registration-form">
          <div className="training-registration-body">
            <div className="training-registration-column">
              <fieldset disabled={busy} aria-label="Học viên">
                {(!person || changingStudent) ? <div className="training-registration-student">
                  <SearchStudent person={null} onError={onError} onPick={pickStudent} onCreate={setNewStudent} />
                  <CreateStudentButton onClick={() => setNewStudent('')} />
                </div> : <div className="training-registration-student">
                  <div><span>Học viên</span>
                    <strong>{studentDetails.fullName}{studentDetails.studentCode && ' · ' + studentDetails.studentCode}</strong>
                  </div>
                  <button type="button" className="outline" onClick={() => setChangingStudent(true)}>Đổi học viên</button>
                </div>}
              </fieldset>
              <fieldset disabled={busy}>
                <label>Khóa học<select value={registrationCourse} required onChange={event => {
                  setRegistrationCourse(event.target.value); setRegistrationError(''); setEntranceScore('');setEntranceInvalid(false);
                }}><option value="">Chọn khóa học</option>{catalog.filter(item => item.status === 'ACTIVE' && item.catalogListed !== false).map(item =>
                  <option value={item.id} key={item.id}>{item.name}</option>)}</select></label>
                {registrationCourseDetails && <div className="training-course-preview">
                  <CourseCover src={registrationCourseDetails.imageUrl} />
                  <div>
                    <strong>{registrationCourseDetails.name}</strong>
                    {registrationCourseDetails.description && <p>{registrationCourseDetails.description}</p>}
                    <strong>{hasTuition ? money(registrationCourseDetails.tuition) : 'Chưa có học phí'}</strong>
                  </div>
                </div>}
                <label>Mã giảm giá (không bắt buộc)
                  <select value={registrationCouponCode} disabled={busy || couponLoading || !person || !registrationCourse}
                    onChange={event => setRegistrationCouponCode(event.target.value)}>
                    <option value="">Không áp dụng mã giảm giá</option>
                    {eligibleCoupons.map(option => <option key={option.code} value={option.code}>
                      {option.name} · {option.code} · giảm {money(option.discountAmount)}
                    </option>)}
                  </select>
                  <small>{!person ? 'Chọn học viên để xem mã giảm giá dùng chung còn hiệu lực.' :
                    !registrationCourse ? 'Chọn khóa học để xem mã giảm giá phù hợp.' : couponLoading ? 'Đang tải mã còn hiệu lực…' :
                    eligibleCoupons.length ? 'Chỉ hiện mã còn hạn và áp dụng cho học viên, khóa học này.' : 'Hiện không có mã giảm giá phù hợp.'}</small>
                </label>
              </fieldset>
              <fieldset disabled={busy}>
                <label>Phương thức thanh toán<select value={method} onChange={event => setMethod(event.target.value)}>
                  <option value="CASH">Tiền mặt</option>
                  <option value="BANK_TRANSFER">Chuyển khoản VietQR</option>
                </select></label>
                <p>{method === 'CASH' ? 'Hóa đơn sẽ chuyển đến Kế toán để thu tại quầy.' : 'Mã VietQR sẽ mở sau khi xác nhận đăng ký.'}</p>
                {registrationCourseDetails && !hasTuition && <p className="notice">Hãy cập nhật học phí trong Danh mục đào tạo.</p>}
              </fieldset>
            </div>

            <fieldset className="training-registration-column" disabled={busy || !person || !registrationCourse} aria-label="Nguyện vọng học">
              {registrationCourseDetails?.entryScore != null && <label>
                Điểm đầu vào (yêu cầu {registrationCourseDetails.entryScore}/{entryRule.max})
                <NumericInput  required={entryRequired} min={Math.max(entryRule.min,Number(registrationCourseDetails.entryScore ?? 0))} max={entryRule.max} step={entryRule.step} value={entranceScore} onValidityChange={valid=>setEntranceInvalid(!valid)}
                  onChange={event => setEntranceScore(event.target.value)} />
              </label>}
              <fieldset className="training-registration-options">
                <legend>Ca học mong muốn</legend>
                <div className="training-registration-shifts">
                  {Object.entries(shifts).map(([key, name]) => <label className="training-registration-choice" key={key}>
                    <input type="radio" name="preferredShift" required value={key} checked={shift === key} onChange={() => setShift(key)} />
                    <span>{name}</span>
                  </label>)}
                </div>
              </fieldset>
              <fieldset className="training-registration-options">
                <legend>Lịch học mong muốn</legend>
                <div className="training-registration-schedules">
                  {scheduleGroups.map(group => <label className="training-registration-choice" key={group.id}>
                    <input type="radio" name="preferredSchedule" required checked={scheduleForDays(preferredDays)?.id === group.id}
                      onChange={() => setPreferredDays([...group.days])} />
                    <span>{group.label}</span>
                  </label>)}
                </div>
              </fieldset>
              <RegistrationScheduleNotice schedule={registrationSchedule} busy={busy}
                onChooseAnother={() => { setShift(''); setPreferredDays([]); }}
                onRegisterLater={() => setRegister(false)} />
              <label>Ghi chú nguyện vọng<textarea rows={3} value={preferenceNote} maxLength={500}
                onChange={event => setPreferenceNote(event.target.value)} /></label>
            </fieldset>
            <div className="training-registration-feedback">
              {person && byCourse.has(registrationCourse) && <p className="notice">Học viên đã đăng ký khóa này. Xem trạng thái ở tab Khóa học đã đăng ký.</p>}
              {overviewError && !activeOverview && <p role="alert">{overviewError}</p>}
              {registrationError && <p className="notice" role="alert">{registrationError}</p>}
            </div>
          </div>
          <div className="training-registration-footer action-row">
            <strong>Học phí cần thu {registrationDue == null ? '—' : money(registrationDue)}</strong>
            {selectedRegistrationCoupon && <small>{selectedRegistrationCoupon.name} · mã {selectedRegistrationCoupon.code} · giảm {money(selectedRegistrationCoupon.discountAmount)}</small>}
            <button type="button" className="secondary" disabled={busy} onClick={() => setRegister(false)}>Quay lại</button>
            <button disabled={busy || changingStudent || !person || !hasTuition || !activeOverview || byCourse.has(registrationCourse) || !shift || !scheduleForDays(preferredDays) || !validEntranceScore || registrationSchedule.blocked}>
              {busy ? 'Đang xử lý…' : 'Xác nhận đăng ký'}
            </button>
          </div>
        </form>
      </ActionDialog>}

      {newStudent !== null && <ActionDialog title="Tạo học viên mới" busy={busy} onClose={() => setNewStudent(null)}>
        <StudentAccountForm quick initialPhone={/^\d{10}$/.test(newStudent) ? newStudent : ''}
          initialName={/\p{L}/u.test(newStudent) && !newStudent.includes('@') ? newStudent : ''}
          submitLabel="Tạo tài khoản và tiếp tục" onBusy={setBusy} onCreated={(created, result) => {
            pickStudent(created);
            setNewStudent(null);
            setMessage(`Đã tạo tài khoản. Tên đăng nhập: ${result.username}.${result.delivery === 'FAILED' ? ' Chưa gửi được email kích hoạt.' : ''}`);
          }} />
      </ActionDialog>}
      {assigning && <ActionDialog title={'Xếp lớp cho ' + assigning.fullName} busy={busy} onClose={() => setOptions(null)}>
        <SearchableSelect label="Lớp nhận" disabled={busy} value={chosen} onChange={setChosen}
          placeholder={busy ? 'Đang xử lý…' : 'Gõ mã lớp'}
          options={assignmentChoices.map(item => ({ value: item.id, label: item.classCode + ' · Còn ' + item.remaining + ' chỗ' }))} />
        {assignmentError && <p className="notice" role="alert">{assignmentError}</p>}
        {!busy && !assignmentError && assignmentChoices.length === 0 && <p role="status">
          {assigning.preferredShift
            ? 'Chưa có lớp đủ điều kiện trong ' + shifts[assigning.preferredShift].toLowerCase() + '.'
            : 'Khóa này chưa có lớp đang mở, chưa bắt đầu và còn chỗ.'}
        </p>}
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
          setCourse(''); setOptions(null); setRegister(false); setShift(''); setPreferredDays([]); setMethod('CASH'); setPreferenceNote('');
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
