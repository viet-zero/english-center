import React, { useEffect, useState } from 'react';
import PaginatedTable from '../components/PaginatedTable.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import SearchableSelect from '../components/SearchableSelect.jsx';
import CourseCover from '../components/CourseCover.jsx';
import { saveWorkbook } from '../services/revenueWorkbook.js';
import { api } from '../services/api.js';

const percent = (count, capacity) => capacity ? Math.round(count * 1000 / capacity) / 10 + '%' : '—';
const statuses = { OPEN: 'Mở đăng ký', IN_PROGRESS: 'Đang học', CLOSED: 'Đóng đăng ký', CANCELLED: 'Đã hủy' };
const columns = [
  { label: 'Mã lớp', render: item => item.classCode },
  { label: 'Giảng viên', render: item => item.teacher },
  { label: 'Thời gian', render: item => item.startDate + ' – ' + item.endDate },
  { label: 'Sĩ số', render: item => item.enrolled + ' / ' + item.capacity },
  { label: 'Lấp đầy', render: item => percent(item.enrolled,item.capacity) },
  { label: 'Trạng thái', render: item => item.finalizedAt ? 'Đã chốt kết quả' : statuses[item.status] ?? item.status },
];
export default function ManagementCatalogPage({ initialCourse, onError }) {
  const [courses, setCourses] = useState([]);
  const [coursesLoaded, setCoursesLoaded] = useState(false);
  const [courseId, setCourseId] = useState(initialCourse ?? '');
  const [result, setResult] = useState(null);
  const [selected, setSelected] = useState(null);
  useEffect(() => {
    let active = true;
    api.trainingCourses().then(items => {
      if (active) {
        setCourses(items);
        setCourseId(current => items.some(course => course.id === current) ? current : (items[0]?.id ?? ''));
      }
    }).catch(error => { if (active) onError(error); })
      .finally(() => { if (active) setCoursesLoaded(true); });
    return () => { active = false; };
  },[onError]);
  useEffect(() => {
    if (!courseId) return;
    const controller = new AbortController();
    api.managementClasses(courseId,controller.signal).then(items => {
      if (!controller.signal.aborted) setResult({ courseId, items });
    }).catch(error => { if (!controller.signal.aborted) onError(error); });
    return () => controller.abort();
  },[courseId,onError]);
  const data = result?.courseId === courseId ? result.items : null;
  const selectedCourse = courses.find(course => course.id === courseId);
  return <section className="panel">
    <h1>Tra cứu và thống kê khóa học</h1>
    <SearchableSelect label="Khóa học" value={courseId} onChange={setCourseId}
      options={courses.map(course => ({ value: course.id, label: [course.courseCode,course.name].filter(Boolean).join(' · ') }))} />
    {coursesLoaded && !courses.length && <p role="status">Chưa có khóa học trong danh mục.</p>}
    {data && <>
      <div className="training-course-preview">
        <CourseCover src={selectedCourse?.imageUrl} />
        <div><h2>{data.course.name}</h2>
          {selectedCourse?.courseCode && <small>{selectedCourse.courseCode}</small>}
        </div>
      </div>
      <p>{data.classes.length} lớp · {data.classes.reduce((sum,row) => sum + Number(row.enrolled),0)} đã ghi danh · {data.pending} chờ xếp lớp</p>
      <button type="button" className="outline" onClick={() => saveWorkbook('thong-ke-lop.xlsx', [{
        name: 'Tình trạng lớp', rows: [[data.course.name], ['Chờ xếp lớp',data.pending], columns.map(column => column.label),
          ...data.classes.map(item => columns.map(column => column.render(item)))],
      }])}>Xuất thống kê Excel</button>
      <PaginatedTable key={courseId} label="Tình trạng lớp" rows={data.classes} rowKey={item => item.id}
        empty="Khóa học chưa có lớp." columns={[...columns, { label: 'Lịch và phòng', render: item =>
          <button type="button" className="outline" onClick={() => setSelected(item)}>Xem lịch</button> }]} />
    </>}
    {courseId && !data && <p role="status">Đang tải số liệu lớp…</p>}
    {selected && <ManagementSchedule classroom={selected} onClose={() => setSelected(null)} />}
  </section>;
}

function ManagementSchedule({ classroom, onClose }) {
  const [rows, setRows] = useState(null);
  const [error, setError] = useState('');
  useEffect(() => {
    const controller = new AbortController();
    api.managementSchedule(classroom.id,controller.signal).then(data => { if (!controller.signal.aborted) setRows(data); })
      .catch(failure => { if (!controller.signal.aborted) setError(failure.message); });
    return () => controller.abort();
  },[classroom.id]);
  return <ActionDialog title={'Lịch học và phòng · ' + classroom.classCode} onClose={onClose}>
    {error && <p role="alert">{error}</p>}
    {!rows && !error && <p role="status">Đang tải lịch…</p>}
    {rows && <PaginatedTable label="Lịch và phòng" rows={rows} rowKey={item => item.id} empty="Lớp chưa có buổi học."
      columns={[{ label: 'Ngày', render: item => item.day },
        { label: 'Giờ', render: item => item.starts + '–' + item.ends }, { label: 'Phòng', render: item => item.room }]} />}
  </ActionDialog>;
}
