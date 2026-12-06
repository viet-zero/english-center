import { ClassRoster } from './CatalogAdmin.jsx';
import { examTitle } from '../services/examTitle.js';
import studyShifts from '../../../src/main/resources/study-shifts.json';
import React, { useEffect, useState } from 'react';
import ActionDialog from '../components/ActionDialog.jsx';
import LessonAttendance from './LessonAttendance.jsx';
import { api } from '../services/api.js';
import PaginatedTable from '../components/PaginatedTable.jsx';

const days = ['Thứ 2', 'Thứ 3', 'Thứ 4', 'Thứ 5', 'Thứ 6', 'Thứ 7', 'Chủ nhật'];
const shifts = Object.values(studyShifts);

function addDays(date, count) {
  const next = new Date(date);
  next.setDate(next.getDate() + count);
  return next;
}
function dateKey(date) {
  return [date.getFullYear(), date.getMonth() + 1, date.getDate()]
    .map(value => String(value).padStart(2, '0')).join('-');
}
function monday() {
  const date = new Date();
  return addDays(date, -((date.getDay() + 6) % 7));
}
function StudentClassCards({ items }) {
  const classes = new Map();
  for (const event of items) {
    if (!classes.has(event.class_id)) classes.set(event.class_id, []);
    classes.get(event.class_id).push(event);
  }

  return <ul className="student-week-cards">{[...classes].map(([classId, meetings]) => {
    const { class_code, course, teacher } = meetings[0];
    return <li key={classId} className="student-week-card">
      <strong>{class_code || course}</strong>
      {class_code && course && <span>{course}</span>}
      {teacher && <span>GV: {teacher}</span>}
      {meetings.map(event => {
        const link = event.online_url || (/^https?:\/\//i.test(event.room ?? '') ? event.room : null);
        const joinUrl = /^https?:\/\//i.test(link ?? '') ? link : null;
        return <div className="student-week-meeting" key={event.kind + event.id}>
          <span>{event.start_time}–{event.end_time}</span>
          <span>{joinUrl && event.room === link ? 'Học online' : event.room || 'Chưa có phòng'}</span>
          {event.kind === 'EXAM' && <span>{examTitle(event.title) || 'Thi'}</span>}
          {joinUrl && <a href={joinUrl} target="_blank" rel="noopener noreferrer">Vào lớp online</a>}
        </div>;
      })}
    </li>;
  })}</ul>;
}
export default function WeekPage({ scope, onError }) {
  const [roster, setRoster] = useState(null);
  const [lesson, setLesson] = useState(null);
  const [week, setWeek] = useState(monday);
  const [events, setEvents] = useState(null);
  const [byRoom, setByRoom] = useState(false);
  const [expanded, setExpanded] = useState(null);
  const [pickedDay, setPickedDay] = useState(null);
  const start = dateKey(week);
  const today = dateKey(new Date());
  const dates = days.map((_, index) => addDays(week, index));

  useEffect(() => {
    let active = true;
    api.timetable(scope, start).then(rows => { if (active) setEvents(rows); })
      .catch(error => { if (active) { setEvents([]); onError(error); } });
    return () => { active = false; };
  }, [scope, start, onError]);

  const student = scope === 'student';
  const showRooms = !student && byRoom;
  const roomNames = [...new Set((events ?? []).map(item => item.room || 'Chưa có phòng'))].sort();
  const tableRows = showRooms
    ? roomNames.map(room => ({ label: room, matches: event => (event.room || 'Chưa có phòng') === room }))
    : shifts.map(({ label, start, end, from }, index) => ({ label, hours: start + "–" + end,
      matches: event => event.start_time >= from && (!shifts[index + 1] || event.start_time < shifts[index + 1].from)
    }));
  function renderShift() {
    const groups = Map.groupBy(expanded.items, event => event.class_id);
    return <section className="panel">
      <button type="button" className="outline" onClick={() => setExpanded(null)}>← Quay lại thời khóa biểu tuần</button>
      <h1>{expanded.title}</h1>
      <div className="course-gallery">{[...groups].map(([classId, meetings]) => {
        const event = meetings[0];
        const openRoster = () => setRoster({ id: classId, classCode: event.class_code });
        return <article className={'course-tile' + (scope === 'student' ? '' : ' class-roster-row')} key={classId}
          onClick={scope === 'student' ? undefined : click => {
            if (!click.target.closest('button')) openRoster();
          }}><div className="course-tile-body">
          <h2>{event.class_code}</h2>
          <p>{event.teacher || 'Chưa có giảng viên'} · {event.enrolled_count ?? 0} học viên</p>
          {meetings.map(meeting => <p key={meeting.kind + meeting.id}>
            {meeting.start_time}–{meeting.end_time} · {meeting.room || 'Chưa có phòng'}
            {meeting.kind === 'EXAM' && <> · {examTitle(meeting.title)}</>}
            {scope === 'teacher' && meeting.kind === 'LESSON' && <button type="button" className="outline"
              onClick={() => setLesson(meeting)}>Điểm danh</button>}
          </p>)}
          {scope !== 'student' && <button className="outline" type="button"
            onClick={openRoster}>Xem danh sách học viên</button>}
        </div></article>;
      })}</div>
      {roster && <ClassRoster classroom={roster} scope={scope} onClose={() => setRoster(null)} />}
      {lesson && <LessonAttendance key={lesson.id} lesson={lesson} onError={onError} onClose={() => setLesson(null)} />}
    </section>;
  }

  function change(next) {
    if (dateKey(next) === start) return;
    setLesson(null);
    setExpanded(null);
    setPickedDay(null);
    setEvents(null);
    onError(null);
    setWeek(next);
  }

  if (expanded) return renderShift();

  return <section className="panel">
    <h1>Thời khóa biểu tuần</h1>
    <div className="week-controls">
      <button className="outline" onClick={() => change(addDays(week, -7))}>Tuần trước</button>
      <strong>{week.toLocaleDateString('vi-VN')} – {dates[6].toLocaleDateString('vi-VN')}</strong>
      <button className="outline" onClick={() => change(addDays(week, 7))}>Tuần sau</button>
      <button onClick={() => { change(monday()); setPickedDay(today); }}>Hôm nay</button>
    </div>
    {!student && <div className="action-row">
      <button className="secondary" aria-pressed={!byRoom} onClick={() => setByRoom(false)}>Xem theo ca học</button>
      <button className="secondary" aria-pressed={byRoom} onClick={() => setByRoom(true)}>Xem theo phòng học</button>
    </div>}
    {events === null && <p role="status">Đang tải lịch…</p>}
    {events?.length === 0 && <p>Tuần này chưa có lịch.</p>}
    <div className="table-scroll" tabIndex={0} aria-label="Bảng thời khóa biểu">
      <table className="week-table">
        <thead><tr><th scope="col">{showRooms ? "Phòng học" : "Ca học"}</th>{dates.map((date, index) =>
          <th key={dateKey(date)} scope="col" className={dateKey(date) === today ? 'today' : ''}>
            <button className="text-button" onClick={() => setPickedDay(dateKey(date))}>{days[index]}</button>
            <small>{date.getDate()}/{date.getMonth() + 1}</small>
          </th>)}</tr></thead>
        <tbody>{tableRows.map(({ label, hours, matches }) => <tr key={label}>
          <th scope="row">{label}{hours && <small>{hours}</small>}</th>
          {dates.map(date => {
            const day = dateKey(date);
            const items = (events ?? []).filter(event => event.day === day && matches(event));
            return <td key={day} className={day === today ? 'today' : ''}>
              {items.length === 0 ? '—' : student ? <StudentClassCards items={items} /> : <button type="button" className="weekly-class-count" onClick={() =>
                setExpanded({ title: label + ' · ' + date.toLocaleDateString('vi-VN'), items })}>
                {new Set(items.map(item => item.class_id)).size} lớp
              </button>}
            </td>;
          })}
        </tr>)}</tbody>
      </table>
    </div>
    {pickedDay && <ActionDialog title={'Lịch ngày ' + pickedDay.split('-').reverse().join('/')} onClose={() => setPickedDay(null)}>
      {events && <PaginatedTable key={pickedDay} label="Lịch theo ngày"
        rows={events.filter(item => item.day === pickedDay)} rowKey={item => item.kind + item.id}
        empty="Ngày này chưa có lịch." columns={[
          { label: 'Lớp', render: item => item.class_code },
          { label: 'Khóa học', render: item => item.course },
          { label: 'Nội dung', render: item => examTitle(item.title) || '—' },
          { label: 'Thời gian', render: item => item.start_time + '–' + item.end_time },
          { label: 'Phòng', render: item => item.room || '—' },
          { label: 'Giảng viên', render: item => item.teacher || '—' },
        ]} />}
    </ActionDialog>}
  </section>;
}
