import ActionDialog from '../components/ActionDialog.jsx';
import React, { useEffect, useState } from 'react';
import LearningContent from './LearningContent.jsx';
import StatusBadge, { attendanceLabels, examStatus } from '../components/StatusBadge.jsx';
import { api } from '../services/api.js';
import PaginatedTable from '../components/PaginatedTable.jsx';


const formatTime = value => String(value).replace('T', ' ').slice(0, 16);

export default function AcademicsPage({ teacher, openedClass, onError }) {
  const scope = teacher ? 'teacher' : 'student';
  const [classes, setClasses] = useState([]);
  const [classId, setClassId] = useState('');
  const [view, setView] = useState(null);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const progress = classes.find(item => item.id === classId)?.progress_percent;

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
      .catch(error => { if (active) onError(error); });
    return () => { active = false; };
  }, [scope, onError]);

  useEffect(() => {
    if (!openedClass) return;
    let active = true;
    setClassId(openedClass);
    setView(null);
    setBusy(true);
    api.academicClass(scope, openedClass).then(result => { if (active) setView(result); })
      .catch(error => { if (active) onError(error); })
      .finally(() => { if (active) setBusy(false); });
    return () => { active = false; };
  }, [openedClass, scope, onError]);

  function choose(event) {
    const next = event.target.value;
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
    <div className="class-grid">
      {classes.map(item => <article key={item.id}><h3><code>{item.class_code}</code></h3>
        {teacher && <><p>{item.course}</p><p>{item.rooms ?? 'Chưa xếp phòng'} · {item.student_count} học viên</p>
          <p>{item.start_date} – {item.end_date}</p></>}
        {item.progress_percent != null && <p>Tiến độ {item.progress_percent}%</p>}
        <button className="outline" disabled={busy} onClick={() => choose({ target: { value: item.id } })}>
          {teacher ? 'Xem lớp và học viên' : 'Xem lớp'}
        </button></article>)}
      {!classes.length && <p>Chưa có lớp học.</p>}
    </div>
    <button type="button" disabled={busy} onClick={() => load(async () => setClasses(await api.academicClasses(scope)))}>Tải lại danh sách lớp</button>
    {message && <p role="status">{message}</p>}
    {!teacher && progress != null && <p>Tiến độ theo thời gian {Number(progress).toLocaleString('vi-VN')}%</p>}
    {view && <ActionDialog title={classes.find(item => item.id === classId)?.class_code ?? "Chi tiết lớp"} busy={busy} onClose={() => setView(null)}>
      <LearningContent key={classId} classId={classId} teacher={teacher} onError={onError} />
      <h3>Lịch thi và điểm thi</h3>
      <PaginatedTable key={classId + '-exams'} label="Lịch thi và điểm thi" rows={view.exams}
        rowKey={exam => exam.id} empty="Chưa có lịch thi." columns={[
          { label: 'Kỳ thi', render: exam => exam.title },
          { label: 'Thời gian', render: exam => formatTime(exam.starts_at) + ' – ' + formatTime(exam.ends_at) },
          { label: 'Phòng hoặc địa chỉ', render: exam => exam.room || '—' },
          { label: 'Hình thức', render: exam => exam.exam_format === 'ONLINE' ? 'Trực tuyến' : 'Trực tiếp' },
          { label: 'Giám thị', render: exam => exam.invigilator || '—' },
          { label: 'Trạng thái', render: exam => <StatusBadge status={examStatus(exam)} /> },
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
          <fieldset disabled={busy}>
            <legend>Tạo lịch thi</legend>
            <label>Tên kỳ thi<input name="title" required maxLength={150} /></label>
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
        <form onSubmit={submit(values => api.grade(classId, values.examId, values.enrollmentId, values.score))}>
          <fieldset disabled={busy || !view.exams.length || !view.students.length}>
            <legend>Nhập điểm</legend>
            <label>Kỳ thi<select name="examId" required>
              {view.exams.map(item => <option key={item.id} value={item.id}>{item.title} · {formatTime(item.starts_at)}</option>)}
            </select></label>
            <StudentSelect students={view.students} />
            <label>Điểm (0–10)<input name="score" type="number" required min="0" max="10" step="0.01" /></label>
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
            { label: 'Điểm', render: row => row.score + '/10' },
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
