import { examTitle } from '../services/examTitle.js';
import React, { useEffect, useState } from 'react';
import DateTimeField from '../components/DateTimeField.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import SearchableSelect from '../components/SearchableSelect.jsx';
import StatusBadge, { examStatus } from '../components/StatusBadge.jsx';
import { api } from '../services/api.js';

function Invigilators({ people, selected, onChange }) {
  return <>
    <SearchableSelect label="Giám thị (Giảng viên / Nhân viên đào tạo)" value=""
      placeholder="Gõ tên hoặc mã nhân viên" options={people.filter(person => !selected.includes(person.id))
        .map(person => ({ value: person.id, label: [person.full_name, person.employee_code].filter(Boolean).join(' · ') }))}
      onChange={value => { if (value) onChange([...selected, value]); }} />
    <div className="action-row">{selected.map(id => <button key={id} type="button" className="secondary"
      onClick={() => onChange(selected.filter(value => value !== id))}>
      {people.find(person => person.id === id)?.full_name ?? 'Giám thị'} ×</button>)}</div>
  </>;
}

const examTime = value => Date.parse(value.replace(' ', 'T') + '+07:00');
const vietnamMinute = timestamp => new Date(timestamp + 7 * 3600000).toISOString().slice(0, 16);
const nextMinute = timestamp => (Math.floor(timestamp / 60000) + 1) * 60000;

export default function ExamManagementPage({ onError }) {
  const [joint, setJoint] = useState(null);
  const [data, setData] = useState(null);
  const [selected, setSelected] = useState('');
  const [busy, setBusy] = useState(false);
  const [saved, setSaved] = useState(false);
  const [invigilatorIds, setInvigilatorIds] = useState([]);
  const [past, setPast] = useState(false);
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, []);
  const hasEnded = item => examTime(item.ends_at) < now;
  const weekday = value => new Date(value.replace(' ', 'T')).toLocaleDateString('vi-VN', { weekday: 'long' });

  useEffect(() => {
    let active = true;
    Promise.all([api.trainingExams(), api.invigilators()])
      .then(([exams, people]) => { if (active) setData({ exams, people }); })
      .catch(error => { if (active) onError(error); });
    return () => { active = false; };
  }, [onError]);

  const exams = [...Map.groupBy((data?.exams ?? []).filter(item => hasEnded(item) === past), item => item.exam_format === 'ONSITE'
    ? JSON.stringify([item.title, item.room, item.starts_at, item.ends_at]) : item.id).values()];
  const exam = data?.exams.find(item => item.id === selected && !hasEnded(item));

  async function save(event) {
    event.preventDefault();
    const fields = new FormData(event.currentTarget);
    setSaved(false);
    setBusy(true);
    onError(null);
    try {
      await api.updateExam(exam.id, {
        room: fields.get('room'),
        format: fields.get('format'),
        invigilatorIds, startsAt: fields.get('startsAt'), endsAt: fields.get('endsAt'),
      });
      setData({ ...data, exams: await api.trainingExams() });
      setSaved(true);
      setSelected('');
    } catch (error) {
      onError(error);
    } finally {
      setBusy(false);
    }
  }

  return <section className="panel">
    <h1>Lịch thi</h1>
    <div className="action-row">
      <button type="button" className={past ? 'secondary' : ''} aria-pressed={!past} onClick={() => setPast(false)}>Lịch thi hiện tại và sắp tới</button>
      <button type="button" className={past ? '' : 'secondary'} aria-pressed={past} onClick={() => setPast(true)}>Lịch thi đã diễn ra (Chỉ xem)</button>
      {!past && <button type="button" className="outline" disabled={!data} onClick={() => { setSaved(false); setJoint([]); }}>Tạo lịch thi ghép</button>}
    </div>
    <div className="class-grid detail-section">
      {exams.map(group => <article key={group[0].id}>
        <h3>{examTitle(group[0].title)}</h3>
        <p>{weekday(group[0].starts_at)} · {group[0].starts_at} · {group[0].room}</p>
        <p>Gồm {group.length} lớp: {group.map(item => item.class_code).join(', ')}</p>
        {!past && group.length > 1 && <button type="button" className="outline" onClick={() => setJoint(group)}>Sửa lịch cả nhóm</button>}
        {!past && group.length === 1 && <button type="button" className="outline" onClick={() => {
          setSelected(group[0].id);
          setInvigilatorIds(group[0].invigilator_ids?.split(',') ?? []);
          setSaved(false);
        }}>Sửa lịch thi</button>}
      </article>)}
    </div>
    {joint && !joint.some(hasEnded) && <JointExam group={joint} people={data.people} now={now} onClose={() => setJoint(null)} onSaved={async () => {
      setData({ ...data, exams: await api.trainingExams() });
      setJoint(null);
      setSaved(true);
    }} />}
    {data && !exams.length && <p>{past ? 'Chưa có lịch thi đã diễn ra.' : 'Chưa có lịch thi hiện tại hoặc sắp tới.'}</p>}
    {exam && <ActionDialog key={exam.id} title={examTitle(exam.title)} busy={busy} onClose={() => setSelected('')}><form onSubmit={save}>
      <p>{exam.starts_at} – {exam.ends_at} <StatusBadge status={examStatus(exam)} /></p>
      <fieldset disabled={busy}>
        <div className="fields"><DateTimeField label="Bắt đầu" name="startsAt" initial={exam.starts_at} />
          <DateTimeField label="Kết thúc" name="endsAt" initial={exam.ends_at} /></div>
        <label>Phòng thi hoặc địa chỉ trực tuyến<input name="room" defaultValue={exam.room} required maxLength={100} /></label>
        <label>Hình thức thi<select name="format" defaultValue={exam.exam_format}>
          <option value="ONSITE">Trực tiếp</option><option value="ONLINE">Trực tuyến</option>
        </select></label>
        <Invigilators people={data.people} selected={invigilatorIds} onChange={setInvigilatorIds} />
        <button>Lưu lịch thi</button>
      </fieldset>
    </form></ActionDialog>}
    {saved && <p role="status">Đã cập nhật lịch thi.</p>}
  </section>;
}


function JointExam({ group, people, now, onClose, onSaved }) {
  const original = group[0];
  const [proctors, setProctors] = useState(() => original?.invigilator_ids?.split(',') ?? []);
  const [options, setOptions] = useState(null);
  const [course, setCourse] = useState(original?.courseId ?? '');
  const [classes, setClasses] = useState(() => group.map(item => item.classId));
  const [room, setRoom] = useState('');
  const [start, setStart] = useState(original?.starts_at ?? '');
  const earliest = nextMinute(now);
  const minEnd = vietnamMinute(Math.max(earliest, start ? examTime(start) + 60000 : earliest));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  useEffect(() => {
    let active = true;
    api.examOptions().then(value => {
      if (!active) return;
      setOptions(value);
      if (original) setRoom(value.rooms.find(item => item.name === original.room)?.id ?? '');
    })
      .catch(failure => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [original]);
  const courses = new Map((options?.courses ?? []).map(item => [item.id, item.name]));
  for (const item of options?.classes ?? []) courses.set(item.courseId, item.courseName);
  const courseClasses = (options?.classes ?? []).filter(item => item.courseId === course);
  const seats = (options?.classes ?? []).filter(item => classes.includes(item.id)).reduce((total, item) => total + Number(item.students), 0);
  async function submit(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setBusy(true);
    setError('');
    try {
      const exam = { title: examTitle(form.get('title')).trim(), courseId: course, classIds: classes, roomId: room,
        startsAt: form.get('start'), endsAt: form.get('end'), invigilatorIds: proctors };
      if (original) {
        await api.updateJointExam({ exam, examIds: group.map(item => item.id), expectedTitle: original.title,
          expectedRoom: original.room, expectedStart: original.starts_at.replace(' ', 'T'), expectedEnd: original.ends_at.replace(' ', 'T') });
      } else await api.createJointExam(exam);
      await onSaved();
    } catch (failure) { setError(failure.message); }
    finally { setBusy(false); }
  }
  return <ActionDialog title={original ? "Sửa lịch thi cả nhóm" : "Tạo lịch thi ghép"} busy={busy} onClose={onClose}>
    <form onSubmit={submit}><fieldset disabled={busy || !options}>
      <label>Tên kỳ thi<input name="title" defaultValue={examTitle(original?.title)} maxLength={150} required /></label>
      <label>Khóa học<select value={course} disabled={Boolean(original)} required onChange={event => {
        setCourse(event.target.value); setClasses([]); setRoom('');
      }}><option value="">Chọn khóa học</option>{[...courses].map(([id, name]) => <option key={id} value={id}>{name}</option>)}</select></label>
      {course && <fieldset><legend>Chọn lớp dự thi</legend>
        {!original && courseClasses.length === 0 && <p role="status">
          Khóa học chưa có lớp đủ điều kiện. Hãy tạo lớp trước khi lập lịch thi.
        </p>}
        {courseClasses.map(item => <label className="check" key={item.id}>
          <input type="checkbox" disabled={Boolean(original)} checked={classes.includes(item.id)} onChange={event => {
            setClasses(event.target.checked ? [...classes, item.id] : classes.filter(id => id !== item.id));
            setRoom('');
          }} />{item.classCode} · {item.students} học viên
        </label>)}
      </fieldset>}
      <p>Giờ thi theo giờ Việt Nam (UTC+7).</p>
      <div className="fields" onChange={() => setError('')}>
        <DateTimeField label="Bắt đầu" name="start" initial={original?.starts_at} onChange={setStart}
          min={original ? undefined : vietnamMinute(earliest)}
          minMessage="Giờ bắt đầu đã đến hoặc đã qua. Hãy chọn giờ trong tương lai." />
        <DateTimeField label="Kết thúc" name="end" initial={original?.ends_at} min={minEnd}
          minMessage="Giờ kết thúc phải sau giờ bắt đầu và sau thời điểm hiện tại." />
      </div>
      <label>Phòng thi · {seats} học viên<select value={room} required onChange={event => setRoom(event.target.value)}>
        <option value="">Chọn phòng đủ chỗ</option>
        {options?.rooms.filter(item => item.capacity >= seats).map(item => <option key={item.id} value={item.id}>{item.name} · {item.capacity} chỗ</option>)}
      </select></label>
      <Invigilators people={people} selected={proctors} onChange={setProctors} />
      <button disabled={!classes.length || !proctors.length}>{original ? "Lưu lịch cả nhóm" : "Tạo lịch thi"}</button>
    </fieldset></form>
    {error && <p role="alert">{error}</p>}
  </ActionDialog>;
}
