import React, { useEffect, useState } from 'react';
import ActionDialog from '../components/ActionDialog.jsx';
import LessonAttendance from './LessonAttendance.jsx';
import { api } from '../services/api.js';
import PaginatedTable from '../components/PaginatedTable.jsx';

const days = ['Thứ 2', 'Thứ 3', 'Thứ 4', 'Thứ 5', 'Thứ 6', 'Thứ 7', 'Chủ nhật'];
const shifts = [
  ['Ca sáng', '08:30–11:30', '12:00'],
  ['Ca chiều', '13:30–16:30', '17:00'],
  ['Ca tối', '18:00–20:00', '24:00'],
];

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
function eventColor(event) {
  if (event.kind === 'EXAM') return 'exam';
  if (/ielts/i.test(event.course)) return 'ielts';
  if (/toeic/i.test(event.course)) return 'toeic';
  return 'conversation';
}

export default function WeekPage({ scope, onError }) {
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

  const roomNames = [...new Set((events ?? []).map(item => item.room || 'Chưa có phòng'))].sort();
  const tableRows = byRoom
    ? roomNames.map(room => ({ label: room, matches: event => (event.room || 'Chưa có phòng') === room }))
    : shifts.map(([label, hours, end], index) => ({ label, hours,
      matches: event => event.start_time < end && (index === 0 || event.start_time >= shifts[index - 1][2])
    }));
  function eventCard(event) {
    return <div key={event.kind + event.id} className={'schedule-item ' + eventColor(event)}>
      <strong>{event.class_code}</strong>
      <span>{event.room || 'Chưa có phòng'} · {event.teacher || 'Chưa có giảng viên'}</span>
      <small>{event.start_time}–{event.end_time}{event.title && ' · ' + event.title}</small>
      {scope === 'teacher' && event.kind === 'LESSON' && <button type="button" className="outline"
        onClick={() => { setExpanded(null); onError(null); setLesson(event); }}>Điểm danh</button>}
    </div>;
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

  return <section className="panel">
    <h1>Thời khóa biểu tuần</h1>
    <div className="week-controls">
      <button className="outline" onClick={() => change(addDays(week, -7))}>Tuần trước</button>
      <strong>{week.toLocaleDateString('vi-VN')} – {dates[6].toLocaleDateString('vi-VN')}</strong>
      <button className="outline" onClick={() => change(addDays(week, 7))}>Tuần sau</button>
      <button onClick={() => { change(monday()); setPickedDay(today); }}>Hôm nay</button>
    </div>
    <div className="action-row">
      <button className="secondary" aria-pressed={!byRoom} onClick={() => setByRoom(false)}>Xem theo ca học</button>
      <button className="secondary" aria-pressed={byRoom} onClick={() => setByRoom(true)}>Xem theo phòng học</button>
    </div>
    {events === null && <p role="status">Đang tải lịch…</p>}
    {events?.length === 0 && <p>Tuần này chưa có lịch.</p>}
    <div className="table-scroll" tabIndex={0} aria-label="Bảng thời khóa biểu">
      <table className="week-table">
        <thead><tr><th scope="col">{byRoom ? "Phòng học" : "Ca học"}</th>{dates.map((date, index) =>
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
              <div className="calendar-cell-stack">{items.slice(0, 2).map(eventCard)}
                {items.length > 2 && <button className="secondary" onClick={() =>
                  setExpanded({ title: label + ' · ' + date.toLocaleDateString('vi-VN'), items })}>+{items.length - 2} lớp khác</button>}
              </div>
            </td>;
          })}
        </tr>)}</tbody>
      </table>
    </div>
    {expanded && <ActionDialog title={expanded.title} onClose={() => setExpanded(null)}>
      <div className="calendar-cell-stack">{expanded.items.map(eventCard)}</div>
    </ActionDialog>}
    {pickedDay && <ActionDialog title={'Lịch ngày ' + pickedDay.split('-').reverse().join('/')} onClose={() => setPickedDay(null)}>
      {events && <PaginatedTable key={pickedDay} label="Lịch theo ngày"
        rows={events.filter(item => item.day === pickedDay)} rowKey={item => item.kind + item.id}
        empty="Ngày này chưa có lịch." columns={[
          { label: 'Lớp', render: item => item.class_code },
          { label: 'Khóa học', render: item => item.course },
          { label: 'Nội dung', render: item => item.title || '—' },
          { label: 'Thời gian', render: item => item.start_time + '–' + item.end_time },
          { label: 'Phòng', render: item => item.room || '—' },
          { label: 'Giảng viên', render: item => item.teacher || '—' },
        ]} />}
    </ActionDialog>}
    <div className="legend">{[['ielts', 'IELTS'], ['toeic', 'TOEIC'], ['conversation', 'Giao tiếp / khóa khác'], ['exam', 'Lịch thi']]
      .map(([color, label]) => <span className={'schedule-item ' + color} key={color}>{label}</span>)}</div>
    {lesson && <LessonAttendance key={lesson.id} lesson={lesson} onError={onError} onClose={() => setLesson(null)} />}
  </section>;
}
