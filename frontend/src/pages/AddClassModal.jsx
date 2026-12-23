import studyShifts from '../../../src/main/resources/study-shifts.json';
import React, { useEffect, useMemo, useRef, useState } from 'react';
import ActionDialog from '../components/ActionDialog.jsx';
import DateTimeField from '../components/DateTimeField.jsx';
import SearchableSelect from '../components/SearchableSelect.jsx';
import { api } from '../services/api.js';
import { scheduleGroups } from '../services/studySchedule.js';

const shiftCodeFor = shift => Object.entries(studyShifts).find(([, preset]) => preset.label === shift?.label)?.[0] ?? '';
export default function AddClassModal({ course, shift, firstDay, teachers, onClose, onCreated }) {
  const [teacherId, setTeacherId] = useState('');
  const [shiftCode, setShiftCode] = useState(shiftCodeFor(shift));
  const [scheduleId, setScheduleId] = useState('');
  const [startDate, setStartDate] = useState('');
  const [startTime, setStartTime] = useState(shift?.start ?? '');
  const [endTime, setEndTime] = useState(shift?.end ?? '');
  const gradingModel = course.gradingModel ?? "GENERAL_10";
  const passScore = course.passScore ?? "";
  const [capacity, setCapacity] = useState('');
  const [capacities, setCapacities] = useState(null);
  const [capacityError, setCapacityError] = useState('');
  const [roomId, setRoomId] = useState('');
  const [roomCheck, setRoomCheck] = useState(null);
  const [roomAttempt, setRoomAttempt] = useState(0);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [waiting, setWaiting] = useState([]);
  const [teacherCheck, setTeacherCheck] = useState(null);
  const [teacherAttempt, setTeacherAttempt] = useState(0);
  const teacherNotice = useRef(null);
  useEffect(() => {
    const controller = new AbortController();
    api.placementQueue(course.id, null, controller.signal)
      .then(rows => { if (!controller.signal.aborted) setWaiting(rows); })
      .catch(() => { if (!controller.signal.aborted) setWaiting([]); });
    return () => controller.abort();
  }, [course.id]);
  const schedule = scheduleGroups.find(group => group.id === scheduleId);
  const days = schedule?.weekdays;
  const preset = shiftCode ? studyShifts[shiftCode] : null;
  const timeFitsShift = Boolean(preset && startTime >= preset.start && endTime > startTime && endTime <= preset.end);
  const endDate = useMemo(() => {
    if (!startDate || !schedule || !preset || !(course.durationHours > 0)) return '';
    const minutes = time => Number(time.slice(0, 2)) * 60 + Number(time.slice(3, 5));
    let sessions = Math.ceil(course.durationHours * 60 / (minutes(preset.end) - minutes(preset.start)));
    const date = new Date(startDate + 'T12:00:00Z');
    for (let offset = 0; offset <= 366; offset++, date.setUTCDate(date.getUTCDate() + 1)) {
      const day = (date.getUTCDay() + 6) % 7 + 2;
      if (schedule.days.includes(day) && --sessions === 0) return date.toISOString().slice(0, 10);
    }
    return '';
  }, [startDate, schedule, preset, course.durationHours]);
  const validDates = Boolean(startDate && endDate && startDate >= firstDay);
  const teacherReady = Boolean(teacherId && shiftCode && schedule && validDates && timeFitsShift);
  const teacherKey = JSON.stringify([teacherId,startDate,endDate,startTime,endTime,scheduleId,teacherAttempt]);
  const currentTeacherCheck = teacherCheck?.key === teacherKey ? teacherCheck : null;
  const teacherAvailable = teacherReady && currentTeacherCheck?.result?.available === true;
  const ready = Boolean(teacherAvailable && capacity && Number(capacity) > 0);
  const roomKey = JSON.stringify([teacherKey,capacity,roomAttempt]);
  const currentRoomCheck = ready && roomCheck?.key === roomKey ? roomCheck : null;
  const rooms = currentRoomCheck?.items ?? null;
  const roomError = currentRoomCheck?.error ?? '';
  const blockedRooms = rooms?.filter(room => !room.available) ?? [];
  const selectedRoomAvailable = rooms?.some(room => room.id === roomId && room.available === true);

  useEffect(() => {
    if (currentTeacherCheck?.error || currentTeacherCheck?.result?.available === false)
      teacherNotice.current?.scrollIntoView({block:'nearest'});
  },[currentTeacherCheck]);

  useEffect(() => {
    setError('');
    if (!teacherReady) { setTeacherCheck(null); return; }
    const controller = new AbortController();
    const deadline = AbortSignal.timeout(20000);
    const timer = setTimeout(() => {
      api.teacherAvailability({teacherId,startDate,endDate,startTime,endTime,days:days.join(',')},
        AbortSignal.any([controller.signal,deadline]))
        .then(result => { if (!controller.signal.aborted) setTeacherCheck({key:teacherKey,result}); })
        .catch(failure => { if (!controller.signal.aborted) setTeacherCheck({key:teacherKey,
          error:deadline.aborted ? 'Kiểm tra lịch giảng viên quá thời gian chờ.' : failure.message}); });
    },200);
    return () => { clearTimeout(timer); controller.abort(); };
  },[teacherReady,teacherKey]);

  useEffect(() => {
    const controller = new AbortController();
    api.roomCatalog(controller.signal)
      .then(items => {
        if (controller.signal.aborted) return;
        const values = [...new Set(items.filter(room => room.status === 'AVAILABLE').map(room => Number(room.capacity)))]
          .filter(value => Number.isInteger(value) && value > 0).sort((a, b) => a - b);
        setCapacities(values);
        if (!values.length) setCapacityError('Chưa có phòng đang hoạt động với sức chứa hợp lệ.');
      })
      .catch(failure => { if (!controller.signal.aborted) setCapacityError(failure.message); });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    if (capacity && capacities && !capacities.includes(Number(capacity))) {
      setCapacity(''); setRoomId('');
    }
  }, [capacity, capacities]);

  useEffect(() => {
    setRoomCheck(null); setRoomId('');
    if (!ready) return;
    const controller = new AbortController();
    const deadline = AbortSignal.timeout(20000);
    const timer = setTimeout(() => {
      api.roomAvailability({ startDate, endDate, startTime, endTime, days: days.join(','), capacity },
        AbortSignal.any([controller.signal,deadline]))
        .then(items => { if (!controller.signal.aborted) setRoomCheck({key:roomKey,
          items:items.filter(room => Number(room.capacity) === Number(capacity))}); })
        .catch(failure => { if (!controller.signal.aborted) setRoomCheck({key:roomKey,
          error:deadline.aborted ? 'Kiểm tra lịch phòng quá thời gian chờ.' : failure.message}); });
    }, 200);
    return () => { clearTimeout(timer); controller.abort(); };
  }, [ready, roomKey]);

  async function save(event) {
    event.preventDefault();
    if (busy || !ready || !selectedRoomAvailable) return;
    setError(''); setBusy(true);
    try {
      if (passScore === '') throw new Error('Khóa học chưa có ngưỡng đạt. Hãy thiết lập trước khi tạo lớp.');
      const classroom = { gradingModel, passScore: Number(passScore), teacherId, startDate, endDate, details: { maxStudents: Number(capacity), status: 'OPEN' } };
      const created = await api.createScheduledCourseClass(course.id,
        { classroom, roomId, shift: shiftCode, startTime, endTime, days });
      onCreated(created);
    } catch (failure) {
      setError(failure.name === 'TimeoutError' || failure instanceof TypeError
        ? 'Chưa nhận được phản hồi. Đóng biểu mẫu và kiểm tra danh sách lớp trước khi gửi lại.'
        : failure.message || 'Không thể tạo lớp học.');
    } finally { setBusy(false); }
  }

  return <ActionDialog title={'Tạo lớp · ' + course.name} className="add-class-dialog" busy={busy} onClose={onClose}>
    <form onSubmit={save}><fieldset className="compact-class-form" disabled={busy}>
      <SearchableSelect label="Giảng viên" name="teacherId" required value={teacherId} onChange={setTeacherId}
        options={teachers.map(item => ({ value: item.id, label: [item.full_name, item.employee_code].filter(Boolean).join(' · ') }))} />
      <label>Ca học<select required value={shiftCode} onChange={event => {
        const value = event.target.value; setShiftCode(value);
        const hours = studyShifts[value]; setStartTime(hours?.start ?? ''); setEndTime(hours?.end ?? '');
      }}><option value="">Chọn ca học</option>
        {Object.entries(studyShifts).map(([key, value]) => <option value={key} key={key}>{value.label}</option>)}
      </select></label>
      <div className="class-form-policy"><strong>Quy chế</strong><span>{gradingModel === 'TOEIC_LR' ? 'TOEIC Listening & Reading' : gradingModel === 'IELTS' ? 'IELTS' : 'Tiếng Anh thông thường'} · Cuối khóa</span></div>
      <div className="class-form-policy"><strong>Ngưỡng đạt</strong><span>{passScore === '' ? 'Chưa thiết lập' : passScore} · theo khóa học</span></div>
      <label>Sĩ số tối đa<select required value={capacity} onChange={event => { setCapacity(event.target.value); setRoomId(''); }}>
        <option value="">{capacities ? 'Chọn sức chứa' : 'Đang tải sức chứa phòng…'}</option>
        {capacities?.map(value => <option value={value} key={value}>{value} học viên</option>)}
      </select></label>
      {capacityError && <p className="notice class-form-wide" role="alert">{capacityError}</p>}
      <DateTimeField label="Ngày bắt đầu" time={false} min={firstDay} minMessage="Ngày bắt đầu phải từ hôm nay." onChange={setStartDate} />
      <div className="class-form-policy"><strong>Ngày kết thúc</strong><span>{endDate ? endDate.split('-').reverse().join('/') : !course.durationHours ? 'Cần thiết lập thời lượng khóa học' : startDate && schedule && preset ? 'Lịch vượt giới hạn 366 ngày' : 'Chọn ngày bắt đầu và lịch học'}</span></div>
      <div className="class-form-policy"><strong>Giờ học cố định</strong><span>{preset ? `${preset.start} – ${preset.end}` : 'Chọn ca học'}</span></div>
      {preset && !timeFitsShift && startTime && endTime && <p className="notice class-form-wide" role="alert">Giờ học phải nằm trong {preset.label.toLowerCase()} ({preset.start}–{preset.end}).</p>}
      <fieldset className="class-form-wide"><legend>Lịch học cố định</legend>
        <div className="training-registration-shifts">{scheduleGroups.map(group => <label className="training-registration-choice" key={group.id}>
          <input type="radio" name="classSchedule" value={group.id} checked={scheduleId === group.id}
            onChange={() => setScheduleId(group.id)} /><span>{group.label}{waiting.some(row => (!row.preferredShift || row.preferredShift === shiftCode)
              && String(row.preferredDays).split(',').map(Number).sort((a,b) => a-b).join(',') === group.days.join(',')) &&
              <span className="class-attention" title="Có học viên chờ lịch này" aria-label="Có học viên chờ lịch này">!</span>}</span>
        </label>)}</div>
      </fieldset>
      {teacherReady && <div ref={teacherNotice} className="class-form-wide" aria-live="polite">
        {!currentTeacherCheck && <p role="status">Đang kiểm tra lịch giảng viên…</p>}
        {currentTeacherCheck?.error && <p className="notice" role="alert">{currentTeacherCheck.error}{' '}
          <button type="button" className="outline" onClick={() => setTeacherAttempt(value => value+1)}>Thử lại kiểm tra lịch</button></p>}
        {currentTeacherCheck?.result?.available === false && <div className="notice" role="alert">
          <strong>Giảng viên bị trùng lịch.</strong>
          <ul>{currentTeacherCheck.result.conflicts.slice(0,3).map((item,index) => <li key={index}>
            {String(item.lessonDate).split('-').reverse().join('/')} · {item.startTime}–{item.endTime} · {item.kind === 'EXAM' ? 'Lịch thi' : 'Lớp'} {item.classCode}
          </li>)}</ul>
          <p>Vui lòng chọn giảng viên hoặc thời gian khác.</p>
        </div>}
        {teacherAvailable && <p role="status">Giảng viên không trùng lịch trong thời gian đã chọn.</p>}
      </div>}
      <label className="class-form-wide">Phòng học<select required value={roomId} disabled={!ready || !rooms?.some(room => room.available === true)}
        onChange={event => setRoomId(event.target.value)}>
        <option value="">{teacherReady && !teacherAvailable ? 'Cần giảng viên không trùng lịch trước khi chọn phòng' : !ready ? 'Chọn giảng viên, ca, lịch, ngày và sĩ số trước' : roomError ? 'Không tải được phòng'
          : !rooms ? 'Đang kiểm tra phòng…' : rooms.some(room => room.available === true) ? 'Chọn phòng' : 'Không có phòng trống phù hợp'}</option>
        {rooms?.map(room => <option key={room.id} value={room.id} disabled={room.available !== true}>
          {room.name} · {room.capacity} chỗ{!room.available ? ' · Trùng lịch — không thể chọn' : ''}
        </option>)}
      </select></label>
      {blockedRooms.length>0 && <div className="notice class-form-wide" role="status">
        <strong>Phòng bị trùng lịch: {blockedRooms.map(room => room.name).join(', ')}.</strong>
        <p>Các phòng này không thể chọn. Hãy chọn phòng khác hoặc đổi thời gian.</p>
        <details><summary>Xem lịch học/lịch thi bị trùng</summary>
          <ul>{blockedRooms.map(room => <li key={room.id}><strong>{room.name}</strong>
            <ul>{room.conflicts.map((item,index) => <li key={index}>
              {String(item.lessonDate).split('-').reverse().join('/')} · {item.startTime}–{item.endTime} · {item.kind === 'EXAM' ? 'Lịch thi' : 'Lớp'} {item.classCode}
            </li>)}</ul>
          </li>)}</ul>
        </details>
      </div>}
      {roomError && <p className="notice class-form-wide" role="alert">{roomError}{' '}
        <button type="button" className="outline" onClick={() => setRoomAttempt(value => value+1)}>Thử lại kiểm tra phòng</button></p>}
      {error && <p className="notice class-form-wide" role="alert">{error}</p>}
      <button className="class-form-wide" disabled={!ready || !selectedRoomAvailable}>
        {busy ? 'Đang tạo lớp…' : 'Thêm lớp'}
      </button>
    </fieldset></form>
  </ActionDialog>;
}
