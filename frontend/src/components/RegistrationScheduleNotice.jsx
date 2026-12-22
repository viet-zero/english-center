import React from 'react';

const dateLabel = value => String(value).slice(0, 10).split('-').reverse().join('/');

export default function RegistrationScheduleNotice({ schedule, onChooseAnother, onRegisterLater, busy }) {
  if (schedule.checking) return <p role="status">Đang kiểm tra lịch học…</p>;
  if (schedule.error) return <div className="notice" role="alert">
    <p>{schedule.error}</p>
    <button type="button" className="outline" disabled={busy} onClick={schedule.retry}>Kiểm tra lại lịch</button>
  </div>;
  if (!schedule.conflicts.length) return null;
  return <div className="notice" role="alert" aria-label="Trùng lịch đăng ký">
    <strong>Chưa thể đăng ký: lịch học đã chọn bị trùng.</strong>
    <ul>{schedule.conflicts.map((item, index) => <li key={[item.id, item.classCode, index].join(':')}>
      {item.name}{item.classCode && <> · Lớp <strong>{item.classCode}</strong></>}
      {item.endsOn && <> · Dự kiến kết thúc {dateLabel(item.endsOn)}</>}
    </li>)}</ul>
    <p>Chọn ca hoặc nhóm ngày khác. Nếu giữ lịch này, hãy quay lại đăng ký sau khi lớp hiện tại kết thúc.</p>
    <div className="action-row">
      <button type="button" className="outline" disabled={busy} onClick={onChooseAnother}>Chọn lịch khác</button>
      <button type="button" className="secondary" disabled={busy} onClick={onRegisterLater}>Đăng ký sau</button>
    </div>
  </div>;
}
