import NumericInput from '../components/NumericInput.jsx';
import CourseCover from '../components/CourseCover.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import React, { useEffect, useState } from 'react';
import LearningContent from './LearningContent.jsx';
import StatusBadge, { attendanceLabels, examStatus } from '../components/StatusBadge.jsx';
import { api } from '../services/api.js';
import PaginatedTable from '../components/PaginatedTable.jsx';


const formatTime = value => String(value).replace('T', ' ').slice(0, 16);

const weekdays = ['Thứ 2', 'Thứ 3', 'Thứ 4', 'Thứ 5', 'Thứ 6', 'Thứ 7', 'Chủ nhật'];
const classTitle = item => item?.course || item?.class_code || 'Chi tiết lớp';

function StudentClassCard({ item, busy, onOpen }) {
  const times = new Map();
  for (const entry of item.schedule?.split('|') ?? []) {
    const [day, hours] = entry.split(' ');
    if (!times.has(hours)) times.set(hours, []);
    times.get(hours).push(weekdays[Number(day)]);
  }
  const room = item.rooms || 'Chưa xếp phòng';
  const online = /^https?:\/\/\S+$/i.test(room);
  const total = Number(item.total_lessons ?? 0);
  const completed = Number(item.completed_lessons ?? 0);
  const percentage = total ? Math.round(completed * 100 / total) : 0;

  return <article className="my-class-card">
    <CourseCover src={item.courseImageUrl} />
    <div>
      <h3>{classTitle(item)}</h3>
      {item.teacher && <p>Giảng viên <strong>{item.teacher}</strong></p>}
      <p>Phòng học {online ? <a href={room} target="_blank" rel="noopener noreferrer">Phòng trực tuyến</a> : <strong>{room}</strong>}</p>
      <div aria-label="Lịch học">
        {times.size ? [...times].map(([hours, days]) => <p key={hours}>{days.join(' · ')} | {hours}</p>) : <p>Chưa có lịch học</p>}
      </div>
      <label className="my-class-progress">
        <span>Tiến độ {percentage}% · {completed}/{total} buổi</span>
        <progress max={100} value={percentage} />
      </label>
    </div>
    <button className="outline" type="button" disabled={busy} onClick={onOpen}>Vào lớp học</button>
  </article>;
}
export default function AcademicsPage({ teacher, openedClass, onRegister, onOpenClass, onError }) {
  const scope = teacher ? 'teacher' : 'student';
  const [classes, setClasses] = useState(null);
  const [classId, setClassId] = useState('');
  const [view, setView] = useState(null);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [loadingClasses, setLoadingClasses] = useState(true);

  async function load(action) {
    setBusy(true);
    onError(null);
    setMessage('');
    try {
      await action();
    } catch (error) {
      onError(error);
    } finally {
      setBusy(false);
    }
  }

  useEffect(() => {
    let active = true;
    api.academicClasses(scope).then(result => { if (active) setClasses(result); })
      .catch(error => { if (active) onError(error); })
      .finally(() => { if (active) setLoadingClasses(false); });
    return () => { active = false; };
  }, [scope, onError]);

  useEffect(() => {
    if (!teacher || !openedClass) return;
    let active = true;
    setClassId(openedClass);
    setView(null);
    setBusy(true);
    api.academicClass(scope, openedClass).then(result => { if (active) setView(result); })
      .catch(error => { if (active) onError(error); })
      .finally(() => { if (active) setBusy(false); });
    return () => { active = false; };
  }, [teacher, openedClass, scope, onError]);

  function choose(next) {
    setClassId(next);
    setView(null);
    if (next) load(async () => setView(await api.academicClass(scope, next)));
  }

  function submit(action) {
    return event => {
      event.preventDefault();
      const form = event.currentTarget;
      const values = Object.fromEntries(new FormData(form));
      load(async () => {
        await action(values);
        setMessage('Đã lưu.');
        setView(await api.academicClass(scope, classId));
        form.reset();
      });
    };
  }

  return <section className="panel">
    <h2>{teacher ? 'Quản lý lớp giảng dạy' : 'Lớp của tôi'}</h2>
    {teacher ? <><div className="class-grid">
      {(classes ?? []).map(item => <button type="button" className="teacher-class-card" key={item.id}
        disabled={busy} onClick={() => onOpenClass ? onOpenClass(item.id) : choose(item.id)}>
        <strong><code>{item.class_code}</code></strong>
        <span>{item.course}</span>
        <span>{item.rooms ?? 'Chưa xếp phòng'} · {item.student_count} học viên</span>
        <span>{item.start_date} – {item.end_date}</span>
        {item.progress_percent != null && <span>Tiến độ {item.progress_percent}%</span>}
      </button>)}
      {classes?.length === 0 && <p>Chưa có lớp học.</p>}
    </div>
    <button type="button" disabled={busy} onClick={() => load(async () => {
      setClasses(await api.academicClasses(scope));
      setClassId('');
      setView(null);
    })}>Xem danh sách lớp</button>
    </> : <div className="my-class-list">
      {loadingClasses && <p role="status">Đang tải lớp học…</p>}
      {(classes ?? []).map(item => <StudentClassCard key={item.id} item={item} busy={busy} onOpen={() => choose(item.id)} />)}
      {!loadingClasses && classes?.length === 0 && <div className="my-class-empty">
        <p>Bạn chưa đăng ký lớp học nào</p>
        <button type="button" onClick={onRegister}>Đăng ký khóa học</button>
      </div>}
    </div>}
    {message && <p role="status">{message}</p>}
    {view && <ActionDialog title={teacher ? classes?.find(item => item.id === classId)?.class_code ?? 'Chi tiết lớp' : classTitle(classes?.find(item => item.id === classId))} busy={busy} onClose={() => setView(null)}>
      <LearningContent key={classId} classId={classId} teacher={teacher} onError={onError} />
      <h3>Lịch thi và điểm thi</h3>
      <PaginatedTable key={classId + '-exams'} label="Lịch thi và điểm thi" rows={view.exams}
        rowKey={exam => exam.id} empty="Chưa có lịch thi." columns={[
          { label: 'Kỳ thi', render: exam => exam.title },
          { label: 'Thời gian', render: exam => formatTime(exam.starts_at) + ' – ' + formatTime(exam.ends_at) },
          { label: 'Phòng hoặc địa chỉ', render: exam => exam.room || '—' },
          { label: 'Hình thức', render: exam => exam.exam_format === 'ONLINE' ? 'Trực tuyến' : 'Trực tiếp' },
          { label: 'Giám thị', render: exam => exam.invigilator || '—' },
          { label: 'Trạng thái', render: exam => <StatusBadge status={examStatus(exam, new Date(view.classroom.businessNow))} /> },
          ...(!teacher ? [{ label: 'Điểm', render: exam => view.grades.find(grade => grade.exam_id === exam.id)?.score ?? 'Chưa có' }] : []),
        ]} />
      <h3>Điểm danh</h3>
      <PaginatedTable key={classId + '-lessons'} label="Danh sách buổi học" rows={view.lessons}
        rowKey={lesson => lesson.id} empty="Chưa có buổi học." columns={[
          { label: 'Ngày', render: lesson => lesson.lesson_date },
          { label: 'Bắt đầu', render: lesson => lesson.start_time },
          { label: 'Kết thúc', render: lesson => lesson.end_time },
          ...(!teacher ? [{
            label: 'Trạng thái',
            render: lesson => <StatusBadge status={view.attendance.find(row => row.lesson_id === lesson.id)?.attendance_status ?? 'UNMARKED'} />,
          }] : []),
        ]} />
      {teacher && <div className="fields">
        <form onSubmit={submit(values => api.createExam(classId, values))}>
          <label>Loại kỳ thi<select required name="examKind"><option value="FINAL">Cuối khóa</option><option value="QUIZ">Kiểm tra</option></select></label>
          <fieldset disabled={busy}>
            <legend>Tạo lịch thi</legend>
            <label>Bắt đầu<input name="startsAt" type="datetime-local" required /></label>
            <label>Kết thúc<input name="endsAt" type="datetime-local" required /></label>
            <label>Phòng thi<input name="room" required maxLength={100} /></label>
            <button>Lưu lịch thi</button>
          </fieldset>
        </form>
        <form onSubmit={submit(values => api.attendance(classId, values.lessonId, values.enrollmentId, values.status))}>
          <fieldset disabled={busy || !view.lessons.length || !view.students.length}>
            <legend>Điểm danh</legend>
            <label>Buổi học<select name="lessonId" required>
              {view.lessons.map(item => <option key={item.id} value={item.id}>{item.lesson_date} · {item.start_time}</option>)}
            </select></label>
            <StudentSelect students={view.students} />
            <label>Trạng thái<select name="status">
              {Object.entries(attendanceLabels).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
            </select></label>
            <button>Lưu điểm danh</button>
          </fieldset>
        </form>
        <form onSubmit={submit(values => api.grade(classId, values.examId, values.enrollmentId, Object.fromEntries((view.classroom.gradingModel==='IELTS'?['listening','reading','writing','speaking']:view.classroom.gradingModel==='TOEIC_LR'?['listening','reading']:['score']).map(k=>[k,Number(values[k])]))))}>
          <fieldset disabled={busy || !view.exams.length || !view.students.length}>
            <legend>Nhập điểm</legend>
            <label>Kỳ thi<select name="examId" required>
              {view.exams.map(item => <option key={item.id} value={item.id}>{item.title} · {formatTime(item.starts_at)}</option>)}
            </select></label>
            <StudentSelect students={view.students} />
            {(view.classroom.gradingModel==='IELTS'?['listening','reading','writing','speaking']:view.classroom.gradingModel==='TOEIC_LR'?['listening','reading']:['score']).map(k=><label key={k}>{({score:'Điểm',listening:'Listening',reading:'Reading',writing:'Writing',speaking:'Speaking'})[k]}<NumericInput name={k} required min={view.classroom.gradingModel==='TOEIC_LR'?5:0} max={view.classroom.gradingModel==='TOEIC_LR'?495:view.classroom.gradingModel==='IELTS'?9:10} step={view.classroom.gradingModel==='TOEIC_LR'?5:view.classroom.gradingModel==='IELTS'?0.5:0.01}/></label>)}
            <button>Lưu điểm</button>
          </fieldset>
        </form>
      </div>}
      {teacher && (view.attendance.length > 0 || view.grades.length > 0) && <>
        <h3>Kết quả đã lưu</h3>
        <PaginatedTable key={classId + '-attendance'} label="Điểm danh đã lưu" rows={view.attendance}
          rowKey={row => row.lesson_id + ':' + row.enrollment_id} columns={[
            { label: 'Học viên', render: row => view.students.find(item => item.id === row.enrollment_id)?.full_name ?? row.enrollment_id },
            { label: 'Buổi học', render: row => view.lessons.find(item => item.id === row.lesson_id)?.lesson_date ?? '—' },
            { label: 'Trạng thái', render: row => <StatusBadge status={row.attendance_status} /> },
          ]} />
        <PaginatedTable key={classId + '-grades'} label="Điểm thi đã lưu" rows={view.grades}
          rowKey={row => row.exam_id + ':' + row.enrollment_id} columns={[
            { label: 'Học viên', render: row => view.students.find(item => item.id === row.enrollment_id)?.full_name ?? row.enrollment_id },
            { label: 'Kỳ thi', render: row => view.exams.find(item => item.id === row.exam_id)?.title ?? '—' },
            { label: 'Điểm', render: row => row.score + '/' + (view.classroom.gradingModel==='TOEIC_LR'?990:view.classroom.gradingModel==='IELTS'?9:10) },
          ]} />
      </>}
    </ActionDialog>}
  </section>;
}

function StudentSelect({ students }) {
  return <label>Học viên<select name="enrollmentId" required>
    {students.map(student => <option key={student.id} value={student.id}>{student.full_name}</option>)}
  </select></label>;
}
