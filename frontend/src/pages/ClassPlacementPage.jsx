import React, { useEffect, useRef, useState } from 'react';
import studyShifts from '../../../src/main/resources/study-shifts.json';
import CourseCover from '../components/CourseCover.jsx';
import AddClassModal from './AddClassModal.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import { normalizeSearch } from '../components/SearchableSelect.jsx';
import { entranceRule, validEntranceScore } from '../services/scoreRules.js';
import NumericInput from '../components/NumericInput.jsx';
import PaginatedTable from '../components/PaginatedTable.jsx';
import { api } from '../services/api.js';
import { filterPlacementHistory, placementHistoryLabels } from '../services/placementHistory.js';
import { inPlacementShift as inShift, inQueueShift as belongsToQueue, queueShift,
  assignedPlaces as occupiedSeats, availablePlaces as freeSeats, placementGroups, placementMetrics } from '../services/placementSummary.js';

const shifts = Object.entries(studyShifts).map(([id, item]) => [id, item.label]);
const today = () => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh',
  year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date());
const className = item => item.className || item.courseName + ' · ' + (item.rooms || 'Chưa xếp phòng');
const days = value => value?.split(',').map(day => day === '8' ? 'Chủ nhật' : 'Thứ ' + day).join(', ');

const isOpen = item => item.canAccept === true || Number(item.canAccept) === 1;
const hasRoom = item => isOpen(item) && Number(item.occupied) < Number(item.capacity);
const remainingSeats = item => hasRoom(item) ? Number(item.capacity) - Number(item.occupied) : 0;
const statuses = { OPEN: 'Mở đăng ký', IN_PROGRESS: 'Đang học', CLOSED: 'Đóng đăng ký', CANCELLED: 'Đã hủy', FINALIZED: 'Đã chốt kết quả' };
const classStatus = item => item.finalizedAt ? 'FINALIZED' : item.status;
const clock = id => studyShifts[id] ? studyShifts[id].start + '–' + studyShifts[id].end : '';

export default function ClassPlacementPage({ onError, courseId = '', initialShift = 'ALL', onSelectCourse }) {
  const [courses, setCourses] = useState([]);
  const [creating, setCreating] = useState(null);
  const [loadingTeachers, setLoadingTeachers] = useState(false);
  const courseHeading = useRef(null);
  const classDetails = useRef(null);
  const classNavigation = useRef(false);
  const [overview, setOverview] = useState(null);
  const [preference, setPreference] = useState(null);
  const [prefShift, setPrefShift] = useState('');
  const [prefDays, setPrefDays] = useState([]);
  const [prefScore, setPrefScore] = useState('');
  const [prefScoreInvalid, setPrefScoreInvalid] = useState(false);
  const shift = initialShift;
  const [courseFilter, setCourseFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [search, setSearch] = useState('');
  const [history, setHistory] = useState(null);
  const [historyBusy, setHistoryBusy] = useState(false);
  const [hasMoreHistory, setHasMoreHistory] = useState(false);
  const [historyTerm, setHistoryTerm] = useState('');
  const [historyAction, setHistoryAction] = useState('');
  const [historyFrom, setHistoryFrom] = useState('');
  const [historyTo, setHistoryTo] = useState('');
  const [historySort, setHistorySort] = useState('newest');
  const [classId, setClassId] = useState('');
  const [data, setData] = useState(null);
  const [matches, setMatches] = useState(null);
  const [roster, setRoster] = useState(null);
  const [tab, setTab] = useState('eligible');
  const [showOther, setShowOther] = useState(false);
  const [exclusions, setExclusions] = useState(null);

  const [query, setQuery] = useState('');
  const [day, setDay] = useState('');
  const [level, setLevel] = useState('');
  const [checked, setChecked] = useState([]);
  const [move, setMove] = useState(null);
  const [moveTargets, setMoveTargets] = useState(null);
  const [targetId, setTargetId] = useState('');
  const [revision, setRevision] = useState(0);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  useEffect(() => {
    courseHeading.current?.closest('main')?.scrollTo({ top: 0, behavior: 'instant' });
    courseHeading.current?.focus({ preventScroll: true });
  }, [courseId]);

  useEffect(() => {
    if (classNavigation.current && classId && matches && (!showOther || exclusions || error)) {
      classDetails.current?.scrollIntoView({block:'start'});
      classDetails.current?.focus({preventScroll:true});
      classNavigation.current = false;
    }
  },[classId,matches,showOther,exclusions,error]);

  useEffect(() => {
    if (!showOther || !courseId || !classId) return;
    const controller = new AbortController();
    setExclusions(null);
    api.placementExclusions(courseId,classId,controller.signal)
      .then(rows => { if (!controller.signal.aborted) setExclusions(rows); })
      .catch(failure => { if (!controller.signal.aborted) setError(failure.message); });
    return () => controller.abort();
  }, [showOther,courseId,classId,revision]);

  useEffect(() => {
    let active = true;
    api.trainingCourses().then(items => { if (active) setCourses(items); })
      .catch(error => { if (active) onError(error); });
    return () => { active = false; };
  }, [onError]);

  useEffect(() => {
    const controller = new AbortController();
    api.placementOverview(controller.signal)
      .then(result => { if (!controller.signal.aborted) setOverview(result); })
      .catch(failure => { if (!controller.signal.aborted) setError(failure.message); });
    return () => controller.abort();
  }, [revision]);

  useEffect(() => {
    if (!courseId) return;
    const controller = new AbortController();
    setData(null);
    Promise.all([api.placementQueue(courseId, '', controller.signal), api.registrationClasses(courseId, controller.signal, true)])
      .then(async ([waiting, classes]) => {
        if (controller.signal.aborted) return;
        setData({ waiting, classes });
        const counts = {};
        const scheduled = classes.filter(item => item.weekdays && hasRoom(item) && inShift(item, shift));
        for (let index = 0; index < scheduled.length; index += 4) {
          await Promise.all(scheduled.slice(index,index+4).map(async item => {
            const matches = await api.placementQueue(courseId,item.id,controller.signal);
            counts[item.id] = matches.length;
          }));
          if (controller.signal.aborted) return;
          setData({ waiting, classes, counts: { ...counts } });
        }
      })
      .catch(failure => { if (!controller.signal.aborted) setError(failure.message); });
    return () => controller.abort();
  }, [courseId, shift, revision]);

  useEffect(() => {
    if (!courseId || !classId) return;
    const controller = new AbortController();
    setMatches(null);
    setRoster(null);
    Promise.all([api.placementQueue(courseId, classId, controller.signal), api.placementRoster(classId,controller.signal)])
      .then(([items,members]) => {
        if (!controller.signal.aborted) {
          setMatches(items); setRoster(members);
          if (!items.length) setShowOther(true);
        }
      })
      .catch(failure => { if (!controller.signal.aborted) setError(failure.message); });
    return () => controller.abort();
  }, [courseId, classId, shift, revision]);

  useEffect(() => {
    if (!classId || tab !== 'history') return;
    const controller = new AbortController();
    setHistory(null);
    api.placementHistory(classId, null, controller.signal)
      .then(rows => { if (!controller.signal.aborted) { setHistory(rows); setHasMoreHistory(rows.length === 50); } })
      .catch(failure => { if (!controller.signal.aborted) setError(failure.message); });
    return () => controller.abort();
  }, [classId, tab, revision]);

  async function moreHistory() {
    setHistoryBusy(true);
    try {
      const rows = await api.placementHistory(classId, history.at(-1).id);
      setHistory(previous => previous ? [...previous, ...rows] : previous);
      setHasMoreHistory(rows.length === 50);
    } catch (failure) { setError(failure.message); }
    finally { setHistoryBusy(false); }
  }

  async function act(action, confirmation) {
    if (busy) return;
    setBusy(true);
    setError('');
    setMessage('');
    try {
      await action();
      setMessage(confirmation);
      setChecked([]);
      setMove(null);
      setPreference(null);
    } catch (failure) { setError(failure.message); }
    finally { setRevision(value => value + 1); setBusy(false); }
  }

  const matchesSearch = item => normalizeSearch([item.fullName,item.studentCode].join(' ')).includes(normalizeSearch(query));
  const matchesLevel = item => !level || (level === 'missing' ? item.entranceScore == null
    : item.entranceScore != null && Number(item.entranceScore) >= Number(level));
  const overviewClasses = overview?.classes ?? [];
  const classes = overviewClasses.filter(item => item.courseId === courseId);
  const selectedClass = classes.find(item => item.id === classId);
  const visibleHistory = filterPlacementHistory(history ?? [], {
    term: historyTerm, action: historyAction, from: historyFrom, to: historyTo, sort: historySort,
  });
  const invalidHistoryDates = historyFrom && historyTo && historyFrom > historyTo;
  const matchesClassFilter = item => (!statusFilter || classStatus(item) === statusFilter);
  const matchesText = (...words) => normalizeSearch(words.filter(Boolean).join(' ')).includes(normalizeSearch(search));
  const visibleClasses = classes.filter(item => inShift(item, shift) && matchesClassFilter(item)
    && (!day || item.weekdays?.split(',').includes(day))
    && matchesText(item.courseName, item.className, item.classCode, item.teacherName, item.rooms));
  const waiting = data?.waiting.filter(item => belongsToQueue(item, shift)) ?? [];
  const shownMatches = matches?.filter(item => matchesSearch(item) && matchesLevel(item));
  const selectedRows = shownMatches?.filter(item => checked.includes(item.id)) ?? [];
  const remaining = selectedClass ? remainingSeats(selectedClass) : 0;
  const selectedCourse = courses.find(item => item.id === courseId);
  const prefModel = preference?.courseGradingModel ?? selectedCourse?.gradingModel;
  const prefRule = entranceRule(prefModel);
  const prefScoreValid = !prefScoreInvalid && (prefScore === '' || validEntranceScore(prefScore, prefModel));
  function editPreference(item) {
    setPreference(item); setPrefShift(item.preferredShift ?? '');
    setPrefDays(item.preferredDays?.split(',').map(Number) ?? []);
    setPrefScore(item.entranceGradingModel === (item.courseGradingModel ?? selectedCourse?.gradingModel)
      ? String(item.entranceScore ?? '') : '');
    setPrefScoreInvalid(false); setError('');
  }
  const waitingGroups = overview?.waiting ?? [];
  const visibleShifts = placementGroups(overview, shifts, shift);
  const waitingCount = (value, id) => waitingGroups.filter(row =>
    (!id || row.courseId === id) && (value === 'ALL' || queueShift(row) === value))
    .reduce((sum, row) => sum + Number(row.total), 0);
  const shiftClasses = (value, id) => overviewClasses.filter(item => (!id || item.courseId === id) && inShift(item, value));
  const listedCourses = courses.filter(course => !courseFilter || course.id === courseFilter).map(course => ({
    ...course, pending: waitingCount(shift, course.id), classes: shiftClasses(shift, course.id),
  })).filter(course => {
    const relevant = course.classes.some(matchesClassFilter);
    if (statusFilter && !relevant) return false;
    if (shift !== 'ALL' && !course.classes.length && !course.pending) return false;
    if (!course.classes.length && !course.pending && course.status !== 'ACTIVE') return false;
    return matchesText(course.name, course.courseCode) || course.classes.some(item => matchesClassFilter(item)
      && matchesText(item.className, item.classCode, item.teacherName, item.rooms));
  });
  const readyToAdd = Math.min(matches?.length ?? 0, remaining);
  const scopedReady = overview != null;
  const metrics = placementMetrics(overview);
  const totals = [
    ['Lượt chờ xếp', metrics.waiting],
    ['Tổng lớp', metrics.classes],
    ['Lượt đã xếp', metrics.assigned],
    ['Chỗ có thể xếp', metrics.seats],
  ];
  const dayGroups = Object.entries(waiting.reduce((groups,item) => {
    const key = item.preferredDays ?? '';
    groups[key] = (groups[key] ?? 0) + 1;
    return groups;
  }, {}));
  const canPlaceInShift = visibleClasses.some(item => hasRoom(item) && item.weekdays
    && (data?.counts?.[item.id] ?? 0) > 0);
  const checkingMatches = visibleClasses.some(item => hasRoom(item) && item.weekdays && data?.counts?.[item.id] == null);
  const hasReceivingClasses = visibleClasses.some(item => hasRoom(item) && item.weekdays);

  function selectCourse(id) {
    if (id !== courseId) onSelectCourse(id, shift);
    setClassId('');
    setMatches(null);
    setData(null);
    setDay('');
    setQuery('');
    setLevel('');
    setChecked([]);
    setShowOther(false);
    setHistoryTerm(''); setHistoryAction(''); setHistoryFrom(''); setHistoryTo(''); setHistorySort('newest');
    setError('');
    setMessage('');
  }

  function selectShift(value) {
    if (value === shift) return;
    onSelectCourse(courseId, value);
  }

  async function createForGroup(key) {
    if (loadingTeachers || selectedCourse?.status !== 'ACTIVE') return;
    setLoadingTeachers(true);
    setError('');
    try {
      const teachers = await api.invigilators(true);
      setCreating({ course: selectedCourse, teachers, preferredDays: key ? key.split(',') : [] });
    } catch (failure) { setError(failure.message); }
    finally { setLoadingTeachers(false); }
  }

  function addAll() {
    const rows = matches.slice(0, readyToAdd);
    let added = 0;
    return act(async () => {
      try {
        for (let index = 0; index < rows.length; index += 50) {
          const batch = rows.slice(index, index + 50);
          await api.assignClassBatch(classId, batch.map(item => ({ enrollmentId: item.id, expectedClassId: item.classId })));
          added += batch.length;
        }
      } catch (failure) {
        throw new Error(added ? 'Đã thêm ' + added + ' học viên. ' + failure.message : failure.message);
      }
    }, 'Đã thêm ' + rows.length + ' học viên vào lớp.');
  }

  function startMove(item) {
    setMove(item);
    setTargetId('');
    setMoveTargets(null);
    api.assignmentClasses(item.id).then(setMoveTargets)
      .catch(failure => { setMove(null); setError(failure.message); });
  }
  return <section className="panel">
    {!courseId && <>
    <h1 ref={courseHeading} tabIndex={-1}>Xếp lớp theo ca</h1>
    <h2>Tổng quan toàn trung tâm</h2>
    <p className="muted">Thống kê theo lượt đăng ký khóa học; một học viên có thể có nhiều lượt. Chỗ có thể xếp chỉ tính lớp còn nhận học viên.</p>
    <dl className="training-stats placement-totals">
      {totals.map(([label,value]) => <div key={label}><dt>{label}</dt><dd>{scopedReady ? value : '…'}</dd></div>)}
    </dl>
    {!courseId && error && <p role="alert" className="notice">{error}</p>}
    {message && <p role="status">{message}</p>}
    <div className="fields placement-filters">
      <label>Khóa học<select value={courseFilter} disabled={busy || historyBusy} onChange={event => {
        setCourseFilter(event.target.value); selectCourse('');
      }}>
        <option value="">Tất cả khóa học</option>
        {courses.map(course => <option key={course.id} value={course.id}>{course.name}</option>)}
      </select></label>
      <label>Ca học<select value={shift} disabled={busy || historyBusy} onChange={event => selectShift(event.target.value)}>
        <option value="ALL">Tất cả ca</option>
        {visibleShifts.map(([id,label]) => <option key={id} value={id}>{label}</option>)}
      </select></label>
      <label>Trạng thái lớp<select value={statusFilter} disabled={busy || historyBusy} onChange={event => {
        setStatusFilter(event.target.value); setClassId(''); setChecked([]);
      }}>
        <option value="">Tất cả trạng thái</option>
        {Object.entries(statuses).map(([id,label]) => <option key={id} value={id}>{label}</option>)}
      </select></label>
      <label>Tìm khóa học hoặc lớp<input value={search} disabled={busy || historyBusy}
        onChange={event => { setSearch(event.target.value); setClassId(''); setChecked([]); }}
        placeholder="Tên khóa, mã lớp, giảng viên hoặc phòng" /></label>
    </div>
    <nav className="placement-shifts" aria-label="Ca học">
      {visibleShifts.map(([value, label]) =>
          <button key={value} type="button" className="secondary placement-shift" aria-pressed={shift === value}
            disabled={busy || historyBusy} onClick={() => selectShift(value)}>
            <span className="placement-shift-title"><strong>{label}</strong><small>{clock(value)}</small></span>
            <span className="placement-shift-metrics">
              <span><b>{scopedReady ? waitingCount(value) : '…'}</b>Đang chờ</span>
              <span><b>{scopedReady ? shiftClasses(value).length : '…'}</b>Lớp</span>
              <span><b>{scopedReady ? occupiedSeats(shiftClasses(value)) : '…'}</b>Lượt đã xếp</span>
              <span><b>{scopedReady ? freeSeats(shiftClasses(value)) : '…'}</b>Chỗ có thể xếp</span>
            </span>
          </button>)}
    </nav>
    <h2 className="detail-section">Khóa học · {visibleShifts.find(([id]) => id === shift)?.[1] ?? 'Tất cả ca'}</h2>
    {scopedReady && !listedCourses.length && <p>Không có khóa học phù hợp với bộ lọc.</p>}
    <div className="class-grid">
      {listedCourses.map(course => <button type="button" key={course.id} className="outline placement-course" aria-pressed={courseId === course.id}
          disabled={busy || historyBusy} onClick={() => { if (courseId !== course.id) selectCourse(course.id); }}>
          <CourseCover src={course.imageUrl} />
          <strong>{course.name}</strong>
          <span>{course.classes.length} lớp · {course.pending} đang chờ</span>
          <span>{occupiedSeats(course.classes)} lượt đã xếp · {freeSeats(course.classes)} chỗ có thể xếp</span>
        </button>)}
    </div>
    </>}
    {courseId && <div className="placement-course-detail">
      <div className="action-row">
        <button type="button" className="secondary" disabled={busy || historyBusy || loadingTeachers}
          onClick={() => selectCourse('')}>← Danh sách khóa học</button>
        {selectedCourse?.status === 'ACTIVE' && <button type="button" disabled={busy || historyBusy || loadingTeachers}
          onClick={() => createForGroup('')}>{loadingTeachers ? 'Đang tải giảng viên…' : 'Tạo lớp'}</button>}
      </div>
      <h1 ref={courseHeading} tabIndex={-1}>Lớp học · {selectedCourse?.name ?? (courses.length ? 'Không tìm thấy khóa học' : 'Đang tải khóa học…')}</h1>
      {courses.length > 0 && !selectedCourse && <p role="alert" className="notice">Không tìm thấy khóa học. Vui lòng quay lại danh sách khóa học.</p>}
      <div className="fields placement-filters">
        <label>Ca học<select value={shift} disabled={busy || historyBusy || loadingTeachers} onChange={event => selectShift(event.target.value)}>
          <option value="ALL">Tất cả ca</option>{visibleShifts.map(([id,label]) => <option key={id} value={id}>{label}</option>)}
        </select></label>
        <label>Trạng thái lớp<select value={statusFilter} disabled={busy || historyBusy} onChange={event => {
          setStatusFilter(event.target.value); setClassId(''); setChecked([]);
        }}><option value="">Tất cả trạng thái</option>{Object.entries(statuses).map(([id,label]) => <option key={id} value={id}>{label}</option>)}</select></label>
        <label>Tìm lớp<input value={search} disabled={busy || historyBusy} onChange={event => {
          setSearch(event.target.value); setClassId(''); setChecked([]);
        }} placeholder="Mã lớp, giảng viên hoặc phòng" /></label>
      </div>
      {error && <p role="alert" className="notice">{error}</p>}
      {message && <p role="status">{message}</p>}
      {!data && !error && <p role="status">Đang tải danh sách xếp lớp…</p>}
    </div>}
    {data && selectedCourse && <>
      <div className="fields detail-section">
        <label>Ngày học<select value={day} onChange={event => { setDay(event.target.value); setClassId(''); setChecked([]); }}>
          <option value="">Tất cả ngày</option>{[2,3,4,5,6,7,8].map(value => <option key={value} value={value}>{days(String(value))}</option>)}
        </select></label>
        <label>Điểm đầu vào<select value={level} onChange={event => setLevel(event.target.value)}>
          <option value="">Tất cả trình độ</option><option value="5">Từ 5 điểm</option><option value="7">Từ 7 điểm</option>
          <option value="missing">Chưa có điểm</option>
        </select></label>
        <label>Tìm học viên<input value={query} onChange={event => setQuery(event.target.value)}
          placeholder="Tên hoặc mã học viên" /></label>
      </div>
      <h2>Lớp theo ca</h2>
      {visibleClasses.length ? <div className="class-grid">
        {visibleClasses.map(item => <article key={item.id} className={'course-tile course-tile-body placement-class' + (classId === item.id ? ' placement-class-selected' : '')}>
          <h3>{className(item)}</h3>
          <small className="placement-class-code">{item.classCode}</small>
          <p>Giảng viên {item.teacherName || 'Chưa xác định'}</p>
          {item.entryScore != null && <p>Điểm đầu vào ≥ {item.entryScore}/{entranceRule(selectedCourse.gradingModel).max}</p>}
          <p>{item.rooms || 'Chưa có phòng'} · {(item.shifts ?? '').split(',').map(id => shifts.find(([value]) => value === id)?.[1]).join(', ')}</p>
          <p>{item.weekdays ? [days(item.weekdays), item.lessonTimes].filter(Boolean).join(' · ') : 'Chưa có lịch học'}</p>
          <p>Khai giảng {String(item.startDate).slice(0,10).split('-').reverse().join('/')} · {statuses[classStatus(item)]}</p>
          <p>{!isOpen(item) ? (item.intakeReason || 'Không nhận thêm') : !item.weekdays ? 'Cần xếp lịch trước' : !hasRoom(item) ? 'Đã đầy' : 'Đang nhận học viên'}</p>
          <label>Sĩ số {item.occupied}/{item.capacity} · Còn {remainingSeats(item)} chỗ
            <progress max={item.capacity} value={item.occupied} /></label>
          <p>{!hasRoom(item) || !item.weekdays ? 0 : data.counts?.[item.id] ?? '…'} học viên phù hợp</p>
          <button type="button" className="outline" aria-pressed={classId === item.id} disabled={busy || historyBusy}
            onClick={() => { classNavigation.current = true; if (classId !== item.id) { setRoster(null); setMatches(null); setExclusions(null); setHistory(null); setHistoryTerm(''); setHistoryAction(''); setHistoryFrom(''); setHistoryTo(''); setHistorySort('newest'); } else { classDetails.current?.scrollIntoView({block:'start'}); } setClassId(item.id); setTab(hasRoom(item) && item.weekdays ? 'eligible' : 'roster'); setChecked([]); setShowOther(data.counts?.[item.id] === 0 && waiting.length > 0); setError(''); }}>
            {hasRoom(item) && data.counts?.[item.id] === 0 && waiting.length > 0 ? 'Xem lý do chưa xếp được' : 'Xem chi tiết lớp'}</button>
        </article>)}
      </div> : <p>Chưa có lớp ở ca và ngày đã chọn.</p>}
      {!statusFilter && !search.trim() && !canPlaceInShift && !checkingMatches && waiting.length > 0 && selectedCourse?.status === 'ACTIVE' && <section className="placement-empty detail-section">
        <strong>{hasReceivingClasses ? 'Lớp còn chỗ, nhưng chưa có học viên đủ điều kiện xếp vào.' : 'Chưa có lớp phù hợp với nhóm học viên đang chờ.'}</strong>
        {hasReceivingClasses && <p>Chọn “Xem lý do chưa xếp được” ở lớp bên trên để kiểm tra điểm đầu vào, nguyện vọng và lịch học trước khi tạo thêm lớp.</p>}
        <ul>{dayGroups.map(([key,count]) => <li key={key} className="action-row">
          <span>{days(key) || 'Chưa chọn ngày'} · {count} học viên</span>
          {!hasReceivingClasses && <button type="button" className="outline" disabled={busy || loadingTeachers} onClick={() => createForGroup(key)}>Tạo lớp mới</button>}
        </li>)}</ul>
      </section>}
      {classId && !selectedClass && <p>Lớp đã đủ chỗ hoặc không còn mở.</p>}
      {selectedClass ? <section ref={classDetails} tabIndex={-1} className="detail-section" style={{scrollMarginTop:90}}>
        <h2>Lớp đang xem · {selectedClass.classCode} · {className(selectedClass)}</h2>
        <p>{selectedClass.occupied}/{selectedClass.capacity} học viên · Còn {remaining} chỗ có thể xếp</p>
        <nav className="action-row" aria-label="Danh sách học viên">
          <button type="button" className="outline" aria-pressed={tab === 'eligible'} onClick={() => setTab('eligible')}>Học viên phù hợp</button>
          <button type="button" className="outline" aria-pressed={tab === 'roster'} disabled={historyBusy} onClick={() => setTab('roster')}>Học viên trong lớp</button>
          <button type="button" className="outline" aria-pressed={tab === 'history'} onClick={() => setTab('history')}>Lịch sử xếp lớp</button>
        </nav>
        {tab === 'eligible' && (!matches ? <p role="status">Đang kiểm tra học viên phù hợp…</p> : <>
          {readyToAdd > 0 && <button type="button" disabled={busy} onClick={addAll}>
            {matches.length <= remaining ? 'Thêm tất cả học viên phù hợp' : 'Thêm ' + readyToAdd + ' học viên theo thứ tự đăng ký'}
          </button>}
          {selectedRows.length > 0 && <div className="action-row">
            <button type="button" disabled={busy || selectedRows.length > Math.min(remaining, 50)}
              onClick={() => act(() => api.assignClassBatch(classId, selectedRows.map(item => ({
                enrollmentId: item.id, expectedClassId: item.classId
              }))), 'Đã thêm ' + selectedRows.length + ' học viên vào lớp.')}>Thêm {selectedRows.length} học viên</button>
            {selectedRows.length > Math.min(remaining,50) && <p>Chọn tối đa {Math.min(remaining,50)} học viên mỗi lần.</p>}
          </div>}
          <PaginatedTable key={classId + revision} label="Học viên phù hợp" rows={shownMatches} empty="Chưa có học viên phù hợp."
            columns={['Chọn','Học viên','Đăng ký','Nguyện vọng','Thao tác']} renderRow={item => <tr key={item.id}>
              <td><input type="checkbox" aria-label={'Chọn ' + item.fullName} checked={checked.includes(item.id)}
                disabled={busy} onChange={event => setChecked(previous => event.target.checked ? [...previous,item.id] : previous.filter(id => id !== item.id))} /></td>
              <td><span className="header-avatar placement-avatar" aria-hidden="true">{item.fullName.trim().split(/\s+/).slice(-2).map(word => word[0]).join('')}</span>
                {item.fullName}<br /><small>{item.studentCode} · Điểm đầu vào {item.entranceScore ?? 'chưa có'}</small></td>
              <td>{item.courseName}<br /><small>Đã thanh toán · {String(item.registeredAt ?? '').slice(0,10)}</small></td>
              <td>{shifts.find(([id]) => id === item.preferredShift)?.[1] ?? 'Chưa chọn ca'} · {days(item.preferredDays) ?? 'Chưa chọn ngày'}
                {item.preferenceNote && <p>{item.preferenceNote}</p>}</td>
              <td><button type="button" className="outline" disabled={busy || remaining <= 0}
                onClick={() => act(() => api.assignClass(item.id,item.classId,classId),'Đã thêm ' + item.fullName + ' vào lớp.')}>Thêm vào lớp</button></td>
            </tr>} />
          <button type="button" className="secondary" aria-expanded={showOther} onClick={() => setShowOther(value => !value)}>
            {showOther ? 'Ẩn học viên không phù hợp' : 'Xem học viên không phù hợp'}
          </button>
          {showOther && (exclusions ? <PaginatedTable label="Học viên không phù hợp"
            rows={exclusions.filter(item => matchesSearch(item) && matchesLevel(item))}
            columns={['Học viên','Lý do','Thao tác']} empty="Không có học viên bị loại."
            renderRow={item => <tr key={item.id}><td>{item.fullName} · {item.studentCode}</td><td>
              {item.reason === 'Trùng lịch học ở lớp khác.' && item.scheduleConflict ? item.scheduleConflict : item.reason}
              {item.entranceScore == null && Number(item.entryScore)>0 && <p>Khóa học yêu cầu từ {Number(item.entryScore)}/{entranceRule(item.courseGradingModel ?? selectedCourse.gradingModel).max}. Cần cập nhật kết quả kiểm tra đầu vào thực tế.</p>}
              {item.scheduleConflict && item.reason !== 'Trùng lịch học ở lớp khác.' && <p>Đồng thời: {item.scheduleConflict}</p>}
            </td><td><button type="button" className="outline" disabled={busy} onClick={() => editPreference(item)}>Sửa nguyện vọng</button></td></tr>} />
            : !error && <p role="status">Đang kiểm tra điều kiện…</p>)}
        </>)}
        {tab === 'history' && (history ? <>
          <div className="fields order-filters" aria-label="Bộ lọc lịch sử xếp lớp">
            <label>Tìm lịch sử<input value={historyTerm} maxLength="100" placeholder="Học viên, mã lớp hoặc nhân viên"
              onChange={event => setHistoryTerm(event.target.value)} /></label>
            <label>Thao tác / trạng thái<select value={historyAction} onChange={event => setHistoryAction(event.target.value)}>
              <option value="">Tất cả thao tác</option>{Object.entries(placementHistoryLabels).map(([value,label]) => <option key={value} value={value}>{label}</option>)}
            </select></label>
            <label>Từ ngày<input type="date" value={historyFrom} onChange={event => setHistoryFrom(event.target.value)} /></label>
            <label>Đến ngày<input type="date" value={historyTo} aria-invalid={!!invalidHistoryDates}
              onChange={event => setHistoryTo(event.target.value)} /></label>
          </div>
          <div className="results-bar">
            <p role="status">{invalidHistoryDates ? 'Khoảng ngày không hợp lệ' : `Tìm thấy ${visibleHistory.length} thao tác`}</p>
            <label>Sắp xếp<select value={historySort} onChange={event => setHistorySort(event.target.value)}>
              <option value="newest">Mới nhất</option><option value="oldest">Cũ nhất</option>
            </select></label>
          </div>
          {invalidHistoryDates && <p role="alert">Ngày kết thúc phải bằng hoặc sau ngày bắt đầu.</p>}
          {!invalidHistoryDates && <PaginatedTable key={classId} rows={visibleHistory} label="Lịch sử xếp lớp" empty="Chưa có lịch sử xếp lớp phù hợp."
            columns={['Thời điểm','Học viên','Thao tác','Từ lớp','Đến lớp','Người thực hiện']}
            renderRow={row => <tr key={row.id}><td>{String(row.performedAt).replace('T',' ').slice(0,19)}</td>
              <td>{row.fullName} · {row.studentCode}</td><td>{placementHistoryLabels[row.action] ?? row.action}</td>
              <td>{row.fromClassCode ?? '—'}</td><td>{row.toClassCode ?? '—'}</td><td>{row.employeeName}</td></tr>} />}
          {hasMoreHistory && <button type="button" className="outline" disabled={historyBusy} onClick={moreHistory}>Tải lịch sử cũ hơn</button>}
        </> : !error && <p role="status">Đang tải lịch sử xếp lớp…</p>)}
        {tab === 'roster' && (!roster ? <p role="status">Đang tải học viên trong lớp…</p> :
          <PaginatedTable label="Học viên trong lớp" rows={roster.filter(matchesSearch)} empty="Lớp chưa có học viên."
            columns={['Học viên','Trạng thái','Thao tác']} renderRow={item => <tr key={item.id}>
              <td>{item.fullName} · {item.studentCode}</td><td>{item.status === 'COMPLETED' ? 'Hoàn thành' : 'Đã xếp lớp'}</td>
              <td>{item.status === 'CONFIRMED' && <div className="action-row">
                <button type="button" className="outline" disabled={busy} onClick={() => startMove(item)}>Chuyển lớp</button>
                <button type="button" className="outline" disabled={busy} onClick={() => setMove({ ...item, undo: true })}>Hủy xếp lớp</button>
              </div>}</td>
            </tr>} />)}
      </section> : !classId && <PaginatedTable label="Học viên chờ xếp lớp" rows={waiting.filter(item => matchesSearch(item) && matchesLevel(item))}
        empty="Chưa có học viên chờ ở ca này." columns={['Học viên','Ngày mong muốn','Thao tác']}
        renderRow={item => <tr key={item.id}><td>{item.fullName} · {item.studentCode}</td><td>{days(item.preferredDays) ?? '—'}</td>
          <td><button type="button" className="outline" disabled={busy} onClick={() => editPreference(item)}>Sửa nguyện vọng</button></td>
        </tr>} />}
    </>}
    {creating && <AddClassModal {...creating} shift={studyShifts[shift] ?? studyShifts[shifts[0][0]]}
      firstDay={today()} onClose={() => setCreating(null)} onCreated={() => {
        setCreating(null); setMessage('Đã tạo lớp mới.'); setRevision(value => value + 1);
      }} />}
    {preference && <ActionDialog title={'Nguyện vọng · ' + preference.fullName} busy={busy} onClose={() => setPreference(null)}>
      <label>Điểm đầu vào (thang {prefRule.max})
        <NumericInput min={prefRule.min} max={prefRule.max} step={prefRule.step} value={prefScore} disabled={busy}
          onValidityChange={valid => setPrefScoreInvalid(!valid)} onChange={event => setPrefScore(event.target.value)} />
        <small>{prefRule.min}–{prefRule.max}, bước {String(prefRule.step).replace('.', ',')}. Điểm lưu vào hồ sơ học viên; để trống nếu không cập nhật.</small>
      </label>
      {preference.entranceScore != null && preference.entranceGradingModel !== prefModel && <p role="status">
        Điểm trong hồ sơ thuộc thang khác. Nhập kết quả kiểm tra theo thang của khóa này để cập nhật hồ sơ học viên.
      </p>}
      {prefScore !== '' && prefScoreValid && Number(prefScore) < Number(preference.entryScore ?? 0) && <p role="status">
        Điểm này chưa đạt mức {preference.entryScore}/{prefRule.max}; học viên vẫn chưa đủ điều kiện xếp lớp.
      </p>}
      <label>Ca học<select value={prefShift} onChange={event => setPrefShift(event.target.value)}>
        <option value="">Chọn ca</option>{shifts.map(([id,label]) => <option key={id} value={id}>{label}</option>)}
      </select></label>
      <fieldset><legend>Ngày có thể học</legend><div className="action-row">
        {[2,3,4,5,6,7,8].map(value => <label className="check" key={value}>
          <input type="checkbox" checked={prefDays.includes(value)} onChange={event =>
            setPrefDays(previous => event.target.checked ? [...previous,value] : previous.filter(day => day !== value))} />
          {days(String(value))}
        </label>)}
      </div></fieldset>
      {error && <p role="alert">{error}</p>}
      <button type="button" disabled={!prefShift || !prefScoreValid || busy} onClick={() => act(
        () => api.updatePlacementPreference(preference.id,{ shift: prefShift, days: prefDays,
          entranceScore: prefScore === '' ? null : Number(prefScore) }), prefScore === '' ? 'Đã lưu nguyện vọng học.' : 'Đã lưu nguyện vọng và điểm đầu vào.')}>Lưu nguyện vọng</button>
    </ActionDialog>}
    {move && <ActionDialog title={(move.undo ? 'Hủy xếp lớp' : 'Chuyển lớp') + ' · ' + move.fullName} busy={busy} onClose={() => setMove(null)}>
      {error && <p role="alert">{error}</p>}
      {move.undo ? <p>Đăng ký sẽ trở về danh sách chờ xếp lớp. Học phí đã đóng vẫn được ghi nhận.</p>
        : !moveTargets ? <p role="status">Đang tải lớp nhận…</p> : <label>Lớp nhận<select value={targetId} onChange={event => setTargetId(event.target.value)}>
          <option value="">Chọn lớp</option>{moveTargets.filter(item => !move.preferredShift || item.shifts?.split(',').includes(move.preferredShift))
            .map(item => <option key={item.id} value={item.id}>{item.classCode} · Còn {item.remaining} chỗ</option>)}
        </select></label>}
      <button type="button" disabled={busy || (!move.undo && !targetId)} onClick={() => move.undo
        ? act(() => api.unassignClass(move.id,move.classId),'Đã đưa học viên về danh sách chờ.')
        : act(() => api.assignClass(move.id,move.classId,targetId),'Đã chuyển lớp cho học viên.')}>Xác nhận</button>
    </ActionDialog>}
  </section>;
}
