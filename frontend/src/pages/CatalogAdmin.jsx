import React, { useEffect, useRef, useState } from 'react';
import PaginatedTable from '../components/PaginatedTable.jsx';
import SearchableSelect from '../components/SearchableSelect.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';

const classStatuses = { OPEN: 'Mở đăng ký', IN_PROGRESS: 'Đang học', CLOSED: 'Đóng đăng ký', CANCELLED: 'Đã hủy' };
const courseStatus = course => course.status === 'ACTIVE' ? 'Đang mở' : 'Ngừng mở';
const shortCode = code => code.length > 15 ? code.slice(0, 10) + '…' + code.slice(-3) : code;

function CourseFields({ course }) {
  return <>
    <label>Tên khóa học<input name="name" required maxLength={150} defaultValue={course?.name} /></label>
    <label>Mô tả<textarea name="description" maxLength={5000} defaultValue={course?.description ?? ''} /></label>
    <label>Học phí trọn khóa (₫)<input name="tuition" type="number" min="1" max="2147483647" step="1"
      required defaultValue={course?.tuition ?? ''} /></label>
  </>;
}

export default function CatalogAdmin({ onError }) {
  const [courses, setCourses] = useState([]);
  const [classes, setClasses] = useState([]);
  const [teachers, setTeachers] = useState([]);
  const [courseId, setCourseId] = useState('');
  const [teacherId, setTeacherId] = useState('');
  const [creating, setCreating] = useState(null);
  const [editor, setEditor] = useState(null);
  const [busy, setBusy] = useState(true);
  const [message, setMessage] = useState('');
  const course = courses.find(item => item.id === courseId);
  const editCourse = editor?.type === 'course' ? courses.find(item => item.id === editor.id) : null;
  const editClass = editor?.type === 'class' ? classes.find(item => item.id === editor.id) : null;
  const classListHeading = useRef(null);

  useEffect(() => {
    let active = true;
    Promise.all([api.trainingCourses(), api.invigilators()]).then(([catalog, staff]) => {
      if (active) { setCourses(catalog); setTeachers(staff); }
    }).catch(error => { if (active) onError(error); }).finally(() => { if (active) setBusy(false); });
    return () => { active = false; };
  }, [onError]);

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
    setTeacherId('');
    setClasses([]);
    if (id) run(async () => setClasses(await api.managedCourseClasses(id)));
  }

  function showEditor(type, id) {
    setEditor({ type, id });
    setMessage('');
    onError(null);
  }

  return <section className="panel">
    <h1>Quản lý khóa học và lớp</h1>
    {busy && <p role="status">Đang xử lý…</p>}
    {message && <p role="status">{message}</p>}
    {editCourse && <ActionDialog key={editCourse.id} title={'Sửa khóa học ' + editCourse.name} busy={busy} onClose={() => setEditor(null)}>
    <form onSubmit={submit(async fields => {
      await api.updateCourse(editCourse.id, fields);
      setCourses(await api.trainingCourses());
      setEditor(null);
    }, 'Đã cập nhật khóa học.')}><fieldset disabled={busy}>
      <CourseFields course={editCourse} />
      <label>Trạng thái<select name="status" defaultValue={editCourse.status}>
        <option value="ACTIVE">Đang mở</option><option value="INACTIVE">Ngừng mở</option>
      </select></label>
      <div className="action-row">
        <button>Lưu khóa học</button>
        <button className="outline" type="button" onClick={() => setEditor(null)}>Đóng chỉnh sửa</button>
      </div>
    </fieldset></form></ActionDialog>}
    {editClass && <ActionDialog key={editClass.id} title={'Sửa lớp ' + editClass.classCode} busy={busy} onClose={() => setEditor(null)}>
    <form onSubmit={submit(async fields => {
      await api.updateClass(editClass.id, { maxStudents: Number(fields.maxStudents), status: fields.status });
      setClasses(await api.managedCourseClasses(courseId));
      setEditor(null);
    }, 'Đã cập nhật lớp.')}><fieldset disabled={busy}>
      <p>Giảng viên {teachers.find(item => item.id === editClass.teacherId)?.full_name ?? 'chưa xác định'}</p>
      <label>Sĩ số tối đa<input name="maxStudents" type="number" min="1" required defaultValue={editClass.maxStudents} /></label>
      <label>Trạng thái<select name="status" defaultValue={editClass.status}>
        {Object.entries(classStatuses).filter(([key]) => key !== 'CANCELLED')
          .map(([key, value]) => <option key={key} value={key}>{value}</option>)}
      </select></label>
      <div className="action-row">
        <button>Lưu lớp</button>
        <button className="outline" type="button" onClick={() => setEditor(null)}>Đóng chỉnh sửa</button>
      </div>
    </fieldset></form></ActionDialog>}

    <button type="button" onClick={() => setCreating('course')}>Thêm khóa học</button>
    {creating === 'course' && <ActionDialog title="Thêm khóa học" busy={busy} onClose={() => setCreating(null)}>
      <form onSubmit={submit(async fields => {
        const created = await api.createCourse({ ...fields, status: 'ACTIVE' });
        setCourses(await api.trainingCourses());
        setCourseId(created.id);
        setEditor(null);
        setTeacherId('');
        setClasses([]);
        setCreating(null);
      }, 'Đã thêm khóa học.')}><fieldset disabled={busy}><CourseFields /><button>Thêm khóa học</button></fieldset></form>
    </ActionDialog>}

    <h2 tabIndex={-1} ref={classListHeading}>Lớp theo khóa học</h2>
    <SearchableSelect label="Khóa học" value={courseId} onChange={chooseCourse} disabled={busy}
      options={courses.map(item => ({ value: item.id, label: item.name, search: item.id }))}
      placeholder="Nhập mã hoặc tên khóa học" />

    {course && <section className="detail-section">
      <button type="button" onClick={() => setCreating('class')}>Thêm lớp</button>
      {creating === 'class' && <ActionDialog key={courseId} title={'Thêm lớp · ' + course.name} busy={busy} onClose={() => setCreating(null)}>
        <form onSubmit={submit(async fields => {
          await api.createCourseClass(course.id, {
            teacherId: fields.teacherId, startDate: fields.startDate, endDate: fields.endDate,
            details: { maxStudents: Number(fields.maxStudents), status: 'OPEN' },
          });
          setClasses(await api.managedCourseClasses(course.id));
          setTeacherId('');
          setCreating(null);
        }, 'Đã thêm lớp. Tiếp tục xếp phòng và lịch học.')}><fieldset disabled={busy || teachers.length === 0}>
          <SearchableSelect label="Giảng viên" name="teacherId" required disabled={busy} value={teacherId}
            onChange={setTeacherId} placeholder="Nhập tên hoặc mã giảng viên"
            options={teachers.map(item => ({
              value: item.id, label: [item.full_name, item.employee_code].filter(Boolean).join(' · '),
            }))} />
          <label>Ngày bắt đầu<input name="startDate" type="date" required /></label>
          <label>Ngày kết thúc<input name="endDate" type="date" required /></label>
          <label>Sĩ số tối đa<input name="maxStudents" type="number" min="1" required /></label>
          <button>Thêm lớp</button>
        </fieldset></form>
      </ActionDialog>}
      {(!busy || classes.length > 0) && <PaginatedTable key={courseId} label={'Lớp của ' + course.name} rows={classes} empty="Khóa học chưa có lớp."
        columns={['Mã lớp', 'Giảng viên', 'Ngày học', 'Sĩ số tối đa', 'Trạng thái', 'Thao tác']}
        renderRow={item => <tr key={item.id}>
          <td><code>{item.classCode}</code></td>
          <td>{teachers.find(teacher => teacher.id === item.teacherId)?.full_name ?? '—'}</td>
          <td>{item.startDate} – {item.endDate}</td>
          <td>{item.maxStudents}</td><td>{classStatuses[item.status]}</td>
          <td>{item.finalizedAt || item.status === 'CANCELLED' ? 'Đã khóa'
            : <button className="outline" disabled={busy} onClick={() => showEditor('class', item.id)}>Sửa</button>}</td>
        </tr>} />}
    </section>}

    <section className="detail-section">
      <h2>Danh sách khóa học</h2>
      {(!busy || courses.length > 0) && <PaginatedTable label="Danh sách khóa học" rows={courses} empty="Chưa có khóa học."
        columns={['Mã khóa', 'Tên khóa học', 'Học phí trọn khóa', 'Trạng thái', 'Thao tác']}
        renderRow={item => <tr key={item.id}>
          <td><code title={item.id}>{shortCode(item.id)}</code></td>
          <td>{item.name}</td>
          <td>{item.tuition == null ? 'Chưa thiết lập' : money(item.tuition)}</td>
          <td>{courseStatus(item)}</td>
          <td><div className="action-row">
            <button className="outline" disabled={busy} onClick={() => showEditor('course', item.id)}>Sửa</button>
            <button className="secondary" disabled={busy || item.id === courseId} onClick={() => {
              chooseCourse(item.id);
              classListHeading.current?.focus({ preventScroll: true });
              classListHeading.current?.scrollIntoView({ block: 'start' });
            }}>Xem lớp</button>
          </div></td>
        </tr>} />}
    </section>
  </section>;
}
