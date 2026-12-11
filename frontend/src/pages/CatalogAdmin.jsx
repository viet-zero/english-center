import { entranceRule } from '../services/scoreRules.js';
import NumericInput from '../components/NumericInput.jsx';
import studyShifts from '../../../src/main/resources/study-shifts.json';
import React, { useEffect, useState } from 'react';
import PaginatedTable from '../components/PaginatedTable.jsx';
import AddClassModal from './AddClassModal.jsx';
import CourseCover from '../components/CourseCover.jsx';
import EligibleStudents from './EligibleStudents.jsx';
import StatusToast from '../components/StatusToast.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';

const shifts = studyShifts;
const classStatuses = { OPEN: 'Mở đăng ký', IN_PROGRESS: 'Đang học', CLOSED: 'Đóng đăng ký', CANCELLED: 'Đã hủy' };
const courseStatus = course => course.status === 'ACTIVE' ? 'Đang mở' : 'Khóa học đã ngừng đăng ký';
const requireText = event => {
  const input = event.currentTarget;
  input.setCustomValidity(input.value.trim() ? '' : 'Vui lòng nhập nội dung, không chỉ dùng khoảng trắng.');
};
const today = () => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date());

function CourseFields({ course }) {
  const [model,setModel]=useState(course?.gradingModel ?? 'GENERAL_10');
  const rule=entranceRule(model);
  return <>
    <div className="fields">
      <label>Thời lượng (giờ)<NumericInput name="durationHours" min="1" max="2147483647"
        required defaultValue={course?.durationHours ?? ''} /></label>
      <label>Điểm đầu vào ({rule.min}–{rule.max})<NumericInput key={'entry-'+model} name="entryScore" min={rule.min} max={rule.max} step={rule.step}
        required defaultValue={model===course?.gradingModel ? course.entryScore ?? '' : ''} /></label>
      <label>Thang điểm<select required name="gradingModel" value={model} onChange={e=>{
        const next=e.target.value;
        setModel(next);
      }}>
        <option value="GENERAL_10">Thang 10</option><option value="TOEIC_LR">TOEIC L&amp;R</option><option value="IELTS">IELTS</option></select></label>
      <label>Ngưỡng điểm đạt<NumericInput key={'pass-'+model} name="passScore" min={rule.min} max={rule.max} step={rule.step}
        required defaultValue={model===course?.gradingModel ? course.passScore ?? '' : ''} />
        <small>{model==='TOEIC_LR' ? '10–990, bước 5' : model==='IELTS' ? '0–9, bước 0,5' : '0–10, tối đa 2 chữ số thập phân'}</small></label>
    </div>
    <label>Tên khóa học<input name="name" required onInput={requireText} maxLength={150} defaultValue={course?.name} /></label>
    <label>Mô tả<textarea name="description" required onInput={requireText} maxLength={5000} defaultValue={course?.description ?? ''} /></label>
    <label>Học phí trọn khóa (₫)<NumericInput name="tuition" min="1" max="2147483647" step="1"
      required defaultValue={course?.tuition ?? ''} /></label>
  </>;
}

function coursePayload(values) {
  return Object.fromEntries(Object.entries(values).filter(([key,value]) =>
    value !== '' || !['courseCode','durationHours','entryScore','passScore'].includes(key)));
}

export default function CatalogAdmin({ onError, training = false, initialCourse, onCompletion }) {
  const [selectedClass, setSelectedClass] = useState(null);
  const [rosterVersion, setRosterVersion] = useState(0);
  const [courses, setCourses] = useState([]);
  const [counts, setCounts] = useState({});
  const [summary, setSummary] = useState([]);
  const [classShift, setClassShift] = useState(null);
  const [createdMessage, setCreatedMessage] = useState('');
  const [classes, setClasses] = useState([]);
  const [teachers, setTeachers] = useState([]);
  const [courseId, setCourseId] = useState(initialCourse ?? '');
  const [creating, setCreating] = useState(null);
  const [editor, setEditor] = useState(null);
  const [cancelClass, setCancelClass] = useState(null);
  const [cancelError, setCancelError] = useState('');
  const [busy, setBusy] = useState(false);
  const [loadingCatalog, setLoadingCatalog] = useState(true);
  const [message, setMessage] = useState('');
  const course = courses.find(item => item.id === courseId);
  const readOnly = course?.status === 'INACTIVE';
  const editCourse = editor?.type === 'course' ? courses.find(item => item.id === editor.id) : null;
  const editClass = editor?.type === 'class' ? classes.find(item => item.id === editor.id) : null;

  const [catalogAttempt, setCatalogAttempt] = useState(0);
  const [catalogError, setCatalogError] = useState('');
  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 20000);
    const signal = controller.signal;
    function report(error) {
      if (active) onError(signal.aborted ? new Error('Tải dữ liệu quá thời gian chờ.') : error);
    }
    setLoadingCatalog(true);
    setCatalogError('');
    api.trainingCourses(signal).then(rows => { if (active) setCourses(current => [...rows, ...current.filter(course => !rows.some(row => row.id === course.id))]); })
      .catch(error => { if (active) setCatalogError(signal.aborted ? 'Tải danh sách khóa học quá thời gian chờ.' : error.message); })
      .finally(() => { if (active) setLoadingCatalog(false); });
    api.invigilators(true, signal).then(rows => { if (active) setTeachers(rows); }).catch(report);
    if (training) api.placementCounts(signal).then(rows => {
      if (active) setCounts(Object.fromEntries(rows.map(item => [item.courseId, item.pending])));
    }).catch(report);
    if (initialCourse) api.managedCourseClasses(initialCourse, signal)
      .then(rows => { if (active) setClasses(rows); }).catch(report);
    return () => { active = false; clearTimeout(timer); controller.abort(); };
  }, [onError, training, initialCourse, catalogAttempt]);
  async function run(action, confirmation = '') {
    setBusy(true);
    setMessage('');
    onError(null);
    try { await action(); setMessage(confirmation); }
    catch (error) { onError(error); }
    finally { setBusy(false); }
  }

  function submit(action, confirmation) {
    return event => {
      event.preventDefault();
      const form = event.currentTarget;
      const values = Object.fromEntries(new FormData(form));
      run(async () => { await action(values); form.reset(); }, confirmation);
    };
  }

  function chooseCourse(id) {
    if (id === courseId) return;
    setEditor(null);
    setCourseId(id);
    setClasses([]);
    setSummary([]);
    if (id) run(async () => {
      const [classRows, shiftRows] = await Promise.all([
        api.managedCourseClasses(id), training ? api.placementShiftSummary(id) : [],
      ]);
      setClasses(classRows);
      setSummary(shiftRows);
    });
  }

  function openClassForm(mode, shift = null) {
    if (readOnly) return;
    setClassShift(shift);
    setCreating(mode);
  }

  async function refreshClasses() {
    try {
      const [rows, shiftRows, pending] = await Promise.all([
        api.managedCourseClasses(courseId), training ? api.placementShiftSummary(courseId) : [],
        training ? api.placementCounts() : [],
      ]);
      setClasses(rows);
      setSummary(shiftRows);
      if (training) setCounts(Object.fromEntries(pending.map(item => [item.courseId,item.pending])));
    } catch (error) { onError(error); }
  }

  const [courseGuard, setCourseGuard] = useState(null);
  const editingId = editCourse?.id;
  useEffect(() => {
    if (!editingId) return;
    let active = true;
    api.managedCourseClasses(editingId).then(rows => {
      if (active) setCourseGuard({ id: editingId, count: rows.filter(row => ['OPEN', 'IN_PROGRESS'].includes(row.status)).length });
    }).catch(error => { if (active) setCourseGuard({ id: editingId, error: error.message }); });
    return () => { active = false; };
  }, [editingId]);
  const guard = courseGuard?.id === editingId ? courseGuard : null;
  function showEditor(type, id) {
    setCourseGuard(null);
    setEditor({ type, id });
    setMessage('');
    onError(null);
  }

  const canAdd = item => training && !readOnly && item.startDate > today() && item.status === 'OPEN'
    && !item.finalizedAt && (item.enrolledCount ?? 0) < item.maxStudents;
  const [eligibleClasses, setEligibleClasses] = useState(new Set());
  useEffect(() => {
    const controller = new AbortController();
    setEligibleClasses(new Set());
    if (training && courseId && !readOnly && !selectedClass) {
      for (const row of classes.filter(canAdd)) {
        api.placementQueue(courseId, row.id, controller.signal).then(items => {
          if (!controller.signal.aborted && items.length) setEligibleClasses(previous => new Set([...previous, row.id]));
        }).catch(() => {});
      }
    }
    return () => controller.abort();
  }, [classes, courseId, training, readOnly, selectedClass]);
  if (selectedClass) return <>
    <ClassDetailPage key={selectedClass.id + ':' + rosterVersion} classroom={selectedClass}
      course={course} teacherName={teachers.find(teacher => teacher.id === selectedClass.teacherId)?.full_name ?? '—'}
      canAdd={canAdd(selectedClass)} onCompletion={() => onCompletion(selectedClass.id)}
      training={training} onBack={() => setSelectedClass(null)} onPlaced={() => {
        refreshClasses();
        setSelectedClass(current => current ? { ...current, enrolledCount: (current.enrolledCount ?? 0) + 1 } : current);
        setRosterVersion(version => version + 1);
      }} />
  </>;

  return <section className="panel">
    <h1>{courseId ? 'Quản lý lớp' : 'Quản lý khóa học'}</h1>
    {(loadingCatalog || busy) && <p role="status">{busy ? 'Đang xử lý…' : 'Đang tải danh sách khóa học…'}</p>}
    {catalogError && <div role="alert">{catalogError} <button type="button" onClick={() => setCatalogAttempt(value => value + 1)}>Thử lại</button></div>}
    {!loadingCatalog && !busy && !catalogError && !courses.length && <p>Chưa có khóa học.</p>}
    {message && <p role="status">{message}</p>}
    {editCourse && <ActionDialog key={editCourse.id} title={'Sửa khóa học ' + editCourse.name} className="course-editor-dialog" busy={busy} onClose={() => setEditor(null)}>
    <form onSubmit={submit(async fields => {
      try { await api.updateCourse(editCourse.id, coursePayload(fields)); }
      catch (error) { setCourseGuard({ id: editCourse.id, error: error.message }); throw error; }
      setCourses(await api.trainingCourses());
      setEditor(null);
    }, 'Đã cập nhật khóa học.')}><fieldset className="course-editor-form" disabled={busy}>
      <CourseFields course={editCourse} />
      {guard?.count > 0 && <div className="notice" role="alert">🔴 Không thể ngừng đăng ký. Khóa học đang có {guard.count} lớp đang mở đăng ký hoặc đang học.</div>}
      {guard?.error && <div className="notice" role="alert">{guard.error}</div>}
      <label>Trạng thái<select name="status" defaultValue={editCourse.status}>
        <option value="ACTIVE">Đang mở</option><option value="INACTIVE" disabled={editCourse.status !== 'INACTIVE' && guard?.count !== 0}>Ngừng đăng ký</option>
      </select></label>
      <div className="action-row">
        <button>Lưu khóa học</button>
        <button className="outline" type="button" onClick={() => setEditor(null)}>Đóng chỉnh sửa</button>
      </div>
    </fieldset></form></ActionDialog>}
    {editClass && !readOnly && !cancelClass && <ActionDialog key={editClass.id} title={'Sửa lớp ' + editClass.classCode} busy={busy} onClose={() => setEditor(null)}>
    <form onSubmit={submit(async fields => {
      await api.updateClass(editClass.id, { maxStudents: Number(fields.maxStudents), status: fields.status });
      setClasses(await api.managedCourseClasses(courseId));
      setEditor(null);
    }, 'Đã cập nhật lớp.')}><fieldset disabled={busy}>
      <p>Giảng viên {teachers.find(item => item.id === editClass.teacherId)?.full_name ?? 'chưa xác định'}</p>
      <label>Sĩ số tối đa<NumericInput name="maxStudents" min="1" required defaultValue={editClass.maxStudents} /></label>
      <label>Trạng thái<select name="status" defaultValue={editClass.status}>
        {Object.entries(classStatuses).filter(([key]) => key !== 'CANCELLED')
          .map(([key, value]) => <option key={key} value={key}>{value}</option>)}
      </select></label>
      <div className="action-row">
        <button>Lưu lớp</button>
        <button type="button" className="outline" onClick={() => { setCancelError(''); setCancelClass(editClass); }}>Hủy lớp</button>
        <button className="outline" type="button" onClick={() => setEditor(null)}>Đóng chỉnh sửa</button>
      </div>
    </fieldset></form></ActionDialog>}

    {cancelClass && <ActionDialog title={'Hủy lớp ' + cancelClass.classCode} busy={busy} onClose={() => setCancelClass(null)}>
      <p>Hủy lớp sẽ giải phóng lịch sắp tới của giảng viên và phòng. Lớp đã hủy không thể mở lại.</p>
      {cancelError && <p className="notice" role="alert">{cancelError}</p>}
      <div className="action-row">
        <button type="button" disabled={busy} onClick={async () => {
          setBusy(true);
          setCancelError('');
          try {
            const saved = await api.updateClass(cancelClass.id, { maxStudents: cancelClass.maxStudents, status: 'CANCELLED' });
            setClasses(previous => previous.map(item => item.id === saved.id ? saved : item));
            setCancelClass(null);
            setEditor(null);
            setMessage('Đã hủy lớp và giải phóng lịch.');
          } catch (error) { setCancelError(error.message); }
          finally { setBusy(false); }
        }}>Xác nhận hủy lớp</button>
        <button type="button" className="secondary" disabled={busy} onClick={() => setCancelClass(null)}>Quay lại</button>
      </div>
    </ActionDialog>}
    {!courseId && <button type="button" onClick={() => setCreating('course')}>Thêm khóa học</button>}
    {!courseId && creating === 'course' && <ActionDialog title="Thêm khóa học" className="course-editor-dialog" busy={busy} onClose={() => setCreating(null)}>
      <form onSubmit={submit(async fields => {
        const created = await api.createCourse({ ...coursePayload(fields), status: 'ACTIVE' });
        setCourses(current => [...current.filter(course => course.id !== created.id), created]);
        setCourseId(created.id);
        setEditor(null);
            setClasses([]);
        setCreating(null);
      }, 'Đã thêm khóa học.')}><fieldset className="course-editor-form" disabled={busy}><CourseFields /><button>Thêm khóa học</button></fieldset></form>
    </ActionDialog>}

    {!course && <div className="course-gallery detail-section">
      {[...courses].sort((a,b) => Number(Boolean(counts[b.id])) - Number(Boolean(counts[a.id])) || a.name.localeCompare(b.name, 'vi')).map(item => <article className="course-tile" key={item.id}>
        <CourseCover src={item.imageUrl} />
        <div className="course-tile-body">
          <h2>{item.name}</h2>{counts[item.id] > 0 && <span className="placement-pending">Chờ xếp {counts[item.id]} HV</span>}
          <p>{courseStatus(item)} · {item.tuition == null ? 'Chưa thiết lập học phí' : money(item.tuition)}</p>
          <button type="button" className="secondary" disabled={busy} onClick={() => chooseCourse(item.id)}>Xem lớp &amp; Thao tác</button>
          <button type="button" className="outline" disabled={busy} onClick={() => showEditor('course', item.id)}>Sửa khóa học</button>
        </div>
      </article>)}
    </div>}
    {course && <section className="detail-section">
            <div className="action-row">
        <button type="button" className="secondary" disabled={busy} onClick={() => chooseCourse('')}>← Quay lại danh sách khóa học</button>
        <button type="button" disabled={busy || readOnly} onClick={() => openClassForm('quick', 'MORNING')}>Thêm lớp</button>
      </div>
      <h2>{course.name}</h2>
      {readOnly && <p className="notice" role="status">Khóa học đã ngừng đăng ký · Chỉ xem danh sách lớp</p>}
      {training && <div className="course-gallery detail-section">
        {Object.entries(shifts).map(([shift, { label, start, end }]) => {
          const stat = summary.find(item => item.shift === shift);
          return <button key={shift} type="button" className="secondary class-shift-card" disabled={busy || readOnly} aria-label={'Tạo lớp · ' + label} onClick={() => openClassForm('quick', shift)}>
            <strong>{label} · {start}–{end}</strong><span>{stat?.enrolled ?? 0} đã xếp · {stat?.pending ?? 0} chờ xếp</span>
          </button>;
        })}
      </div>}
      {creating === 'quick' && !readOnly && <AddClassModal course={course} shift={shifts[classShift]}
        firstDay={today()} teachers={teachers} onClose={() => setCreating(null)}
        onCreated={created => {
          setCreating(null);
          setClasses(items => [...items, created]);
          setCreatedMessage('Tạo lớp học thành công!');
          refreshClasses();
        }} />}
      {createdMessage && <StatusToast onClose={() => setCreatedMessage('')}>{createdMessage}</StatusToast>}
      {(!busy || classes.length > 0) && <PaginatedTable key={courseId} label={'Lớp của ' + course.name} rows={classes} empty="Khóa học chưa có lớp."
        columns={['Mã lớp', 'Giảng viên', 'Ngày học', 'Học viên đã ghi danh', 'Trạng thái', 'Thao tác']}
        renderRow={item => <tr key={item.id} className="class-roster-row" tabIndex={0}
          aria-label={'Mở danh sách học viên lớp ' + item.classCode}
          onClick={event => { if (!event.target.closest('button')) setSelectedClass(item); }}
          onKeyDown={event => { if ((event.key === 'Enter' || event.key === ' ') && !event.target.closest('button')) { event.preventDefault(); setSelectedClass(item); } }}>
          <td><code>{item.classCode}</code>{canAdd(item) && eligibleClasses.has(item.id) && <span className="class-attention" title="Có học viên đủ điều kiện để thêm" aria-label="Có học viên đủ điều kiện để thêm">!</span>}</td>
          <td>{teachers.find(teacher => teacher.id === item.teacherId)?.full_name ?? '—'}</td>
          <td>{item.startDate} – {item.endDate}</td>
                    <td>{item.enrolledCount ?? 0} học viên đã ghi danh</td><td>{classStatuses[item.status]}
            {(item.startDate <= today() || item.status === 'IN_PROGRESS' || item.finalizedAt) &&
              <p>Lớp đã bắt đầu · Không thể thêm học viên</p>}
          </td>
          <td><div className="action-row">
            {readOnly || item.finalizedAt || item.status === 'CANCELLED' ? <span>Đã khóa</span>
              : <button className="outline" type="button" disabled={busy} onClick={() => showEditor('class', item.id)}>Sửa</button>}
          </div></td>
        </tr>} />}
    </section>}

  </section>;
}

function ClassDetailPage({ classroom, course, teacherName, canAdd, training, onCompletion, onBack, onPlaced }) {
  const [rows, setRows] = useState(null);
  const [error, setError] = useState('');
  useEffect(() => {
    let active = true;
    api.classRoster(classroom.id).then(result => { if (active) setRows(result); })
      .catch(failure => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [classroom.id]);
  return <section className="panel class-detail-page">
    <div className="action-row class-detail-actions">
      {training && <button type="button" onClick={onCompletion}>Hoàn thành lớp và cấp chứng chỉ</button>}
      <button type="button" className="secondary" onClick={onBack}>← Quay lại danh sách lớp</button>

    </div>
    <h1>Danh sách học viên · {classroom.classCode}</h1>
    <p>{course?.name ?? classroom.courseName} · {teacherName} · {classroom.startDate} – {classroom.endDate}</p>
    <p>Học viên: {rows?.length ?? classroom.enrolledCount ?? 0}/{classroom.maxStudents} · {classStatuses[classroom.status]}</p>
    {error && <p className="notice" role="alert">{error}</p>}
    {!rows && !error && <p role="status">Đang tải danh sách học viên…</p>}
    {rows && <PaginatedTable label={'Học viên lớp ' + classroom.classCode} rows={rows}
      columns={['Mã học viên', 'Họ và tên', 'Trạng thái']} empty="Lớp chưa có học viên ghi danh."
      renderRow={item => <tr key={item.studentCode}>
        <td>{item.studentCode}</td><td>{item.fullName}</td>
        <td>{item.status === 'COMPLETED' ? 'Hoàn thành' : 'Đã ghi danh'}</td>
      </tr>} />}
    {training && <EligibleStudents course={course} classroom={classroom} canAdd={canAdd} onPlaced={onPlaced} />}
  </section>;
}

export function ClassRoster({ classroom, onClose, scope }) {
  const [rows, setRows] = useState(null);
  const [error, setError] = useState('');
  useEffect(() => {
    let active = true;
    const load = scope === 'teacher' ? api.teacherRoster : api.classRoster;
    load(classroom.id).then(result => { if (active) setRows(result); })
      .catch(failure => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [classroom.id, scope]);
  return <ActionDialog title={'Danh sách học viên · ' + classroom.classCode} onClose={onClose}>
    {error && <p role="alert">{error}</p>}
    {!rows && !error && <p role="status">Đang tải danh sách…</p>}
    {rows && <PaginatedTable label="Học viên đã ghi danh" rows={rows}
      columns={['Mã học viên', 'Họ và tên', 'Trạng thái']} empty="Lớp chưa có học viên ghi danh."
      renderRow={item => <tr key={item.studentCode}>
        <td>{item.studentCode}</td><td>{item.fullName}</td>
        <td>{item.status === 'COMPLETED' ? 'Hoàn thành' : 'Đã ghi danh'}</td>
      </tr>} />}
  </ActionDialog>;
}
