import { money } from './TuitionPage.jsx';
import React, { useEffect, useState } from 'react';
import { api } from '../services/api.js';

const monthTitle = new Intl.DateTimeFormat('vi-VN', { month: 'long', year: 'numeric' });
const weekdays = ['Thứ 2', 'Thứ 3', 'Thứ 4', 'Thứ 5', 'Thứ 6', 'Thứ 7', 'CN'];
const dateKey = date => [date.getFullYear(), date.getMonth() + 1, date.getDate()]
  .map(value => String(value).padStart(2, '0')).join('-');

export function StudentProfile({ user, compact = false }) {
  const name = user.fullName?.trim() || 'bạn';
  const initials = name.trim().split(/\s+/).slice(-2).map(word => word[0]).join('').toUpperCase();
  return <div className={compact ? 'student-profile compact' : 'student-profile'}>
    <span className="student-avatar" aria-hidden="true">{initials}</span>
    <div><strong>{name}</strong><small>{user.phone ?? user.username}</small>
      {!compact && <span className="student-profile-role">Học viên</span>}
    </div>
  </div>;
}

function StudentMonth() {
  const [month, setMonth] = useState(() => new Date(new Date().getFullYear(), new Date().getMonth(), 1));
  const [schedule, setSchedule] = useState(null);
  const [failure, setFailure] = useState(false);
  const offset = (month.getDay() + 6) % 7;
  const count = new Date(month.getFullYear(), month.getMonth() + 1, 0).getDate();
  const cells = Math.ceil((offset + count) / 7) * 7;
  const today = dateKey(new Date());
  const days = Array.from({ length: cells }, (_, i) => new Date(month.getFullYear(), month.getMonth(), 1 - offset + i));

  useEffect(() => {
    let active = true;
    const first = 1 - (month.getDay() + 6) % 7;
    const starts = Array.from({ length: cells / 7 }, (_, i) =>
      dateKey(new Date(month.getFullYear(), month.getMonth(), first + i * 7)));
    Promise.all(starts.map(start => api.timetable('student', start)))
      .then(results => { if (active) setSchedule(results.flat()); })
      .catch(() => { if (active) setFailure(true); });
    return () => { active = false; };
  }, [month, cells]);

  function move(step) {
    setSchedule(null);
    setFailure(false);
    setMonth(current => new Date(current.getFullYear(), current.getMonth() + step, 1));
  }

  return <section className="panel dashboard-calendar">
    <div className="results-bar">
      <div><h2>Lịch học</h2><span aria-live="polite">{monthTitle.format(month)}</span></div>
      <div className="action-row">
        <button className="outline" aria-label="Tháng trước" onClick={() => move(-1)}>‹</button>
        <button className="outline" aria-label="Tháng sau" onClick={() => move(1)}>›</button>
      </div>
    </div>
    {failure && <p role="alert">Chưa tải được lịch học.</p>}
    {!failure && !schedule && <p role="status">Đang tải lịch học…</p>}
    <div className="table-scroll"><table className="month-grid" aria-label={monthTitle.format(month)}>
      <thead><tr>{weekdays.map(day => <th scope="col" key={day}>{day}</th>)}</tr></thead>
      <tbody>{Array.from({ length: cells / 7 }, (_, week) => <tr key={week}>
        {days.slice(week * 7, week * 7 + 7).map(day => {
          const key = dateKey(day);
          return <td key={key} className={day.getMonth() === month.getMonth() ? '' : 'outside-month'}>
            <time dateTime={key} aria-current={key === today ? 'date' : undefined}>{day.getDate()}</time>
            {schedule?.filter(item => item.day === key).map(item =>
              <span className="month-event" key={item.kind + item.id} title={item.room}>
                {item.start_time} · {item.title || item.course}
              </span>)}
          </td>;
        })}
      </tr>)}</tbody>
    </table></div>
  </section>;
}

export function StudentNotifications({ compact = false }) {
  const [inbox, setInbox] = useState(null);
  const [error, setError] = useState(false);
  useEffect(() => {
    const controller = new AbortController();
    const refresh = () => api.notifications(controller.signal).then(data => {
      if (!controller.signal.aborted) { setInbox(data); setError(false); }
    }).catch(() => { if (!controller.signal.aborted) setError(true); });
    refresh();
    const timer = setInterval(refresh, 15000);
    return () => { controller.abort(); clearInterval(timer); };
  }, []);

  return <section className="panel">
    {compact ? <h2>Thông báo từ trung tâm</h2> : <h1>Thông báo</h1>}
    {error && <p role="alert">Chưa tải được thông báo.</p>}
    {!error && !inbox && <p role="status">Đang tải…</p>}
    {inbox?.items.length === 0 && <p>Chưa có thông báo.</p>}
    {inbox?.items.slice(0, compact ? 4 : undefined).map(item => <article className="dashboard-notification" key={item.id}>
      <p>{item.message}</p><time>{item.created_at}</time>
    </article>)}
  </section>;
}

export default function StudentDashboard({ user, onNavigate }) {
  const [stats, setStats] = useState(null);
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    const controller = new AbortController();
    api.tuitionSummary(controller.signal).then(data => {
      if (!controller.signal.aborted) setStats(data);
    })
      .catch(() => { if (!controller.signal.aborted) setFailed(true); });
    return () => controller.abort();
  }, []);
  return <div className="student-dashboard student-compact-dashboard">
    <div className="student-dashboard-top">
      <section className="student-welcome">
        <h1>Xin chào {user.fullName?.trim() || 'bạn'}</h1>
        <p>Cùng nhau học nhé!</p>
      </section>
      <div className="dashboard-stats">
        {[
          ['▤', 'Khóa học đã mua', stats?.courses, 'orders'],
          ['✓', 'Đã thanh toán', stats && money(stats.paid), 'paid'],
          ['◷', 'Chờ thanh toán', stats && money(stats.pending), 'pending'],
        ].map(([icon, label, value, target]) => <button className="dashboard-stat" key={target} onClick={() => onNavigate(target)}>
          <span className="dashboard-stat-icon" aria-hidden="true">{icon}</span>
          <strong>{value ?? '—'}</strong><span>{label}</span>
        </button>)}
      </div>
      {failed && <p role="alert">Chưa tải được thống kê thanh toán.</p>}
    </div>
    <div className="student-dashboard-calendar"><StudentMonth /></div>
    <aside className="dashboard-widgets" aria-label="Thông tin học viên">
      <section className="panel"><StudentProfile user={user} /></section>
      <StudentNotifications compact />
    </aside>
  </div>;
}
