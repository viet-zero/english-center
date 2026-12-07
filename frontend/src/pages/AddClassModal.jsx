import studyShifts from '../../../src/main/resources/study-shifts.json';
import React, { useEffect, useState } from 'react';
import ActionDialog from '../components/ActionDialog.jsx';
import DateTimeField from '../components/DateTimeField.jsx';
import NumericInput from '../components/NumericInput.jsx';
import SearchableSelect from '../components/SearchableSelect.jsx';
import { api } from '../services/api.js';

const weekdays = {
  MONDAY: 'Thứ 2', TUESDAY: 'Thứ 3', WEDNESDAY: 'Thứ 4', THURSDAY: 'Thứ 5',
  FRIDAY: 'Thứ 6', SATURDAY: 'Thứ 7', SUNDAY: 'Chủ nhật',
};
export default function AddClassModal({ course, shift, firstDay, teachers, preferredDays = [], onClose, onCreated }) {
  const [teacherId, setTeacherId] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [startTime, setStartTime] = useState(shift?.start ?? '');
  const [endTime, setEndTime] = useState(shift?.end ?? '');
  const [capacity, setCapacity] = useState('');
  const [days, setDays] = useState(() => preferredDays.map(day => Object.keys(weekdays)[Number(day) - 2]).filter(Boolean));
  const [roomId, setRoomId] = useState('');
  const [rooms, setRooms] = useState(null);
  const [roomError, setRoomError] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const minimumEnd = new Date((startDate >= firstDay ? startDate : firstDay) + 'T00:00:00Z');
  minimumEnd.setUTCDate(minimumEnd.getUTCDate() + 1);
  const validDates = startDate >= firstDay && endDate > startDate;
  const ready = Boolean(shift && validDates && days.length && startTime && endTime > startTime &&
    Number.isInteger(Number(capacity)) && Number(capacity) > 0);

  useEffect(() => {
    setRooms(null);
    setRoomId('');
    setRoomError('');
    if (!ready) return;
    const controller = new AbortController();
    const timer = setTimeout(() => {
      api.vacantRooms({ startDate, endDate, startTime, endTime, days: days.join(','), capacity }, controller.signal)
        .then(items => { if (!controller.signal.aborted) setRooms(items); })
        .catch(failure => { if (!controller.signal.aborted) setRoomError(failure.message); });
    }, 200);
    return () => { clearTimeout(timer); controller.abort(); };
  }, [ready, startDate, endDate, startTime, endTime, days, capacity]);

  async function save(event) {
    event.preventDefault();
    if (busy || !validDates || (shift && !rooms?.some(room => room.id === roomId))) return;
    setError('');
    setBusy(true);
    try {
      const classroom = { teacherId, startDate, endDate, details: { maxStudents: Number(capacity), status: 'OPEN' } };
      const created = await api.createScheduledCourseClass(course.id, { classroom, roomId, startTime, endTime, days });
      onCreated(created);
    } catch (failure) {
      setError(failure.name === 'TimeoutError' || failure instanceof TypeError
        ? 'Chưa nhận được phản hồi. Đóng biểu mẫu và kiểm tra danh sách lớp trước khi gửi lại.'
        : failure.message || 'Không thể tạo lớp học.');
    } finally { setBusy(false); }
  }

  return <ActionDialog title={'Tạo lớp · ' + course.name} className="add-class-dialog"
    busy={busy} onClose={onClose}>
    <form onSubmit={save}><fieldset className="compact-class-form" disabled={busy}>
      <SearchableSelect label="Giảng viên" name="teacherId" required value={teacherId} onChange={setTeacherId}
        options={teachers.map(item => ({ value: item.id, label: [item.full_name, item.employee_code].filter(Boolean).join(' · ') }))} />
      <label>Sĩ số tối đa<NumericInput min="1" max="2147483647" required value={capacity}
        onChange={event => setCapacity(event.target.value)} /></label>
      <DateTimeField label="Ngày bắt đầu" time={false} min={firstDay} minMessage="Ngày bắt đầu phải từ hôm nay." onChange={setStartDate} />
      <DateTimeField label="Ngày kết thúc" time={false} min={minimumEnd.toISOString().slice(0, 10)}
        minMessage="Ngày kết thúc phải sau ngày bắt đầu." onChange={setEndDate} />
      {shift && <>
        <label className="class-form-wide">Ca học<select defaultValue={Object.keys(studyShifts).find(key => studyShifts[key].label === shift.label)}
          onChange={event => {
            const preset = studyShifts[event.target.value];
            setStartTime(preset.start);
            setEndTime(preset.end);
          }}>
          {Object.entries(studyShifts).map(([key, preset]) => <option value={key} key={key}>{preset.label}</option>)}
        </select></label>
        <label>Giờ bắt đầu<input type="time" required value={startTime} onChange={event => setStartTime(event.target.value)} /></label>
        <label>Giờ kết thúc<input type="time" required value={endTime} onChange={event => setEndTime(event.target.value)} /></label>
        <fieldset className="class-form-wide"><legend>Ngày học trong tuần</legend>
          <div className="action-row">{Object.entries(weekdays).map(([key, label]) => <label className="check" key={key}>
            <input type="checkbox" checked={days.includes(key)} onChange={event => setDays(event.target.checked
              ? [...days, key] : days.filter(day => day !== key))} />{label}
          </label>)}</div>
        </fieldset>
        <label className="class-form-wide">Phòng học<select required value={roomId} disabled={!rooms?.length}
          onChange={event => setRoomId(event.target.value)}>
          <option value="">{!ready ? 'Chọn ngày, giờ và sĩ số trước' : roomError ? 'Không tải được phòng'
            : !rooms ? 'Đang kiểm tra phòng…' : rooms.length ? 'Chọn phòng' : 'Không có phòng trống phù hợp'}</option>
          {rooms?.map(room => <option key={room.id} value={room.id}>{room.name} · {room.capacity} chỗ</option>)}
        </select></label>
      </>}
      {(error || roomError) && <p className="notice class-form-wide" role="alert">{error || roomError}</p>}
      <button className="class-form-wide" disabled={!teacherId || !validDates || (shift && (!ready || !roomId))}>
        {busy ? 'Đang tạo lớp…' : 'Thêm lớp'}
      </button>
    </fieldset></form>
  </ActionDialog>;
}
