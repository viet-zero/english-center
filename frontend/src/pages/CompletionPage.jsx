const scaleMax = model => model === 'TOEIC_LR' ? 990 : model === 'IELTS' ? 9 : 10;
import React, { useEffect, useState } from 'react';
import CompletionDetail from './CompletionDetail.jsx';
import { api } from '../services/api.js';
import ActionDialog from '../components/ActionDialog.jsx';
import PaginatedTable from '../components/PaginatedTable.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import studyShifts from '../../../src/main/resources/study-shifts.json';
import { scheduleForDays } from '../services/studySchedule.js';
import { json, request } from '../services/api.js';
import { decisionLabels, enrollmentStatusLabels, filterStudentClassHistory } from '../services/studentClassHistory.js';

const weekdayLabels = { 2: 'Thứ 2', 3: 'Thứ 3', 4: 'Thứ 4', 5: 'Thứ 5', 6: 'Thứ 6', 7: 'Thứ 7', 8: 'Chủ nhật' };
const classStatusLabels = { OPEN: 'Đang mở', IN_PROGRESS: 'Đang học', CLOSED: 'Đã kết thúc', CANCELLED: 'Đã hủy' };
const certificateStatus = item => item.certificateIssued ? 'Đã cấp'
  : item.decision === 'FINANCIAL_HOLD' ? 'Chờ hoàn tất học phí'
    : item.decision === 'PASS' ? 'Đang xét điều kiện khóa'
      : item.decision === 'FAIL' ? 'Chưa đủ điều kiện' : 'Chưa xét';
const scheduleText = item => item.classSchedule
  ? String(item.classSchedule).split('|').map(entry => {
    const [day, hours] = entry.split(' ');
    return `${weekdayLabels[day] ?? 'Ngày ' + day} · ${hours}`;
  }).join(' / ')
  : scheduleForDays(String(item.preferredDays ?? '').split(',').filter(Boolean).map(Number))?.label ?? 'Chưa chọn lịch';
const shiftText = item => {
  const configured = Object.values(studyShifts).find(shift => shift.start === item.classStartTime && shift.end === item.classEndTime);
  if (configured) return configured.label;
  if (item.classStartTime && item.classEndTime) return `Theo khung ${item.classStartTime}–${item.classEndTime}`;
  return studyShifts[item.preferredShift]?.label ?? 'Chưa chọn ca';
};

export default function CompletionPage({ scope, onError, onNavigate, initialClass, onBackToClass }) {
  const [studentQuery,setStudentQuery]=useState(''),[decision,setDecision]=useState(''),[order,setOrder]=useState('name');
  const [course, setCourse] = useState(null);
  const [classes, setClasses] = useState([]);
  const [classId, setClassId] = useState('');
  const [view, setView] = useState(null);
  const [exams,setExams]=useState([]);
  const [results, setResults] = useState([]);
  const [certificates, setCertificates] = useState([]);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [historyFilters, setHistoryFilters] = useState({ term: '', status: '', courseId: '', from: '', to: '' });
  const [historySort, setHistorySort] = useState('newest');
  const historyDateInvalid = historyFilters.from && historyFilters.to && historyFilters.from > historyFilters.to;

  useEffect(() => {
    let active = true;
    async function load() {
      try {
        if (scope === 'student') {
          const [rows, documents, exams] = await Promise.all([api.studentClassHistory(), api.certificates(),request('/academics/student/official-exams')]);
          if (active) { setExams(exams); setResults(rows); setCertificates(documents); }
        } else {
          const list = await api.completionClasses(scope);
          if (active) setClasses(list);
          const target = initialClass && list.find(item => item.id === initialClass);
          if (active && target) {
            const detail = await api.completionClass(scope, target.id);
            if (active) { setCourse(target.courseId); setClassId(target.id); setView(detail); }
          }
        }
      } catch (error) { if (active) onError(error); }
    }
    load();
    return () => { active = false; };
  }, [scope, onError, initialClass]);

  async function run(action, confirmation) {
    setBusy(true);
    setMessage('');
    onError(null);
    try { await action(); setMessage(confirmation); }
    catch (error) { onError(error); }
    finally { setBusy(false); }
  }

  if (scope === 'student') {
    const history = filterStudentClassHistory(results, { ...historyFilters, sort: historySort });
    const coursesInHistory = [...new Map(results.map(item => [item.courseId, item.courseName])).entries()];
    const activeHistoryFilters = Object.entries(historyFilters).filter(([, value]) => value);
    const courseName = id => coursesInHistory.find(([courseId]) => String(courseId) === String(id))?.[1] ?? id;
    return <section className="panel student-filter-panel">
    <h1>Kết quả và chứng chỉ</h1>
    <h2>Chứng chỉ khóa học</h2>
    <p>Chứng chỉ được cấp khi đạt điểm các học phần và hoàn tất học phí của khóa.</p>
    <PaginatedTable label="Chứng chỉ khóa học" rows={certificates} rowKey={item => item.id}
      empty="Chưa có chứng chỉ được cấp." columns={[
        { label: 'Mã chứng chỉ', render: item => item.code },
        { label: 'Khóa học', render: item => item.courseName },
        { label: 'Điểm', render: item => item.finalScore + '/' + scaleMax(item.gradingModel) },
        { label: 'Ngày cấp', render: item => String(item.issuedAt ?? '').slice(0, 10) || '—' },
        { label: 'Thao tác', render: item => <><a target="_blank" rel="noreferrer" href={'/api/academics/student/certificates/'+encodeURIComponent(item.id)+'/pdf?preview=true'}>Xem trước</a> · <a href={'/api/academics/student/certificates/' + encodeURIComponent(item.id) + '/pdf'}>Tải PDF {item.code}</a></> },
      ]} />
    <h2>Lịch thi và kết quả chính thức</h2>
    <PaginatedTable label="Kỳ thi của tôi" rows={exams} rowKey={e=>e.id} empty="Chưa có kỳ thi." columns={[
      {label:'Lớp · kỳ thi',render:e=>e.classCode+' · '+e.title},{label:'Thời gian · phòng',render:e=>String(e.startsAt).replace('T',' ')+' · '+e.room},
      {label:'Kết quả',render:e=>e.score==null?'Chưa công bố':e.score+'/'+scaleMax(e.gradingModel)},
      {label:'Kỹ năng',render:e=>['listening','reading','writing','speaking'].filter(k=>e[k]!=null).map(k=>k+': '+e[k]).join(' · ') || '—'}]} />
    <details className="detail-section"><summary>Lịch sử lớp học và chuyển lớp</summary>
    <div className="fields order-filters history-filters" aria-label="Bộ lọc lịch sử lớp học">
      <label>Tìm lớp<input value={historyFilters.term} maxLength="100" placeholder="Mã lớp, khóa, giảng viên hoặc phòng"
        onChange={event => setHistoryFilters(previous => ({ ...previous, term: event.target.value }))} /></label>
      <label>Trạng thái<select value={historyFilters.status} onChange={event => setHistoryFilters(previous => ({ ...previous, status: event.target.value }))}>
        <option value="">Tất cả trạng thái</option>{Object.entries(enrollmentStatusLabels).map(([value,label]) => <option key={value} value={value}>{label}</option>)}
      </select></label>
      <label>Khóa học<select value={historyFilters.courseId} onChange={event => setHistoryFilters(previous => ({ ...previous, courseId: event.target.value }))}>
        <option value="">Tất cả khóa học</option>{coursesInHistory.map(([id,name]) => <option key={id} value={id}>{name}</option>)}
      </select></label>
      <div className="history-date-range">
        <label>Từ ngày<input type="date" value={historyFilters.from} onChange={event => setHistoryFilters(previous => ({ ...previous, from: event.target.value }))} /></label>
        <label>Đến ngày<input type="date" value={historyFilters.to} aria-invalid={!!historyDateInvalid}
          onChange={event => setHistoryFilters(previous => ({ ...previous, to: event.target.value }))} /></label>
      </div>
    </div>
    {historyDateInvalid && <p role="alert">Ngày kết thúc phải bằng hoặc sau ngày bắt đầu.</p>}
    {activeHistoryFilters.length > 0 && <div className="action-row filter-chips">
      {activeHistoryFilters.map(([key,value]) => <button type="button" className="secondary" key={key}
        onClick={() => setHistoryFilters(previous => ({ ...previous, [key]: '' }))}>{key === 'term' ? 'Từ khóa' : key === 'status' ? 'Trạng thái' : key === 'courseId' ? 'Khóa học' : key === 'from' ? 'Từ ngày' : 'Đến ngày'} · {key === 'status' ? enrollmentStatusLabels[value] : key === 'courseId' ? courseName(value) : value} ×</button>)}
      <button type="button" className="outline" onClick={() => setHistoryFilters({ term: '', status: '', courseId: '', from: '', to: '' })}>Xóa bộ lọc</button>
    </div>}
    <div className="results-bar">
      <p role="status">Tìm thấy {historyDateInvalid ? 0 : history.length} lớp</p>
      <label>Sắp xếp<select value={historySort} onChange={event => setHistorySort(event.target.value)}>
        <option value="newest">Mới nhất</option><option value="oldest">Cũ nhất</option>
      </select></label>
    </div>
    {!historyDateInvalid && <PaginatedTable label="Lịch sử lớp học" rows={history} rowKey={item => item.enrollmentId}
      empty="Chưa có lớp học phù hợp bộ lọc." columns={['Mã lớp','Khóa / học phần','Giảng viên · phòng','Ca học · lịch','Thời gian','Trạng thái lớp','Kết quả','Hoàn thành','Chứng chỉ','Lịch sử chuyển lớp']}
      renderRow={item => <tr key={item.enrollmentId}>
        <td>{item.classId && ['CONFIRMED','COMPLETED'].includes(item.enrollmentStatus)
          ? <button type="button" className="text-button" onClick={() => onNavigate?.('study', item.classId)}>{item.classCode}</button>
          : item.classCode ?? 'Chờ xếp lớp'}</td>
        <td>{item.courseName}{item.moduleName && <small>{item.moduleName}</small>}</td>
        <td>{item.teacherName ?? '—'}<small>{item.rooms ?? 'Chưa xếp phòng'}</small></td>
        <td>{shiftText(item)}<small>{scheduleText(item)}</small></td>
        <td>{item.startDate ?? '—'} – {item.endDate ?? '—'}</td>
        <td>{classStatusLabels[item.classStatus] ?? (item.classId ? item.classStatus : 'Chưa xếp lớp')}</td>
        <td>{item.finalScore == null ? (item.decision ? decisionLabels[item.decision] : 'Chưa chốt') : `${item.finalScore}/${scaleMax(item.gradingModel)} · ${decisionLabels[item.decision] ?? '—'}`}</td>
        <td>{String(item.finalizedAt ?? item.classFinalizedAt ?? '').slice(0, 10) || '—'}</td>
        <td>{certificateStatus(item)}</td>
        <td>{item.transferHistory ?? 'Chưa chuyển lớp'}</td>
      </tr>} />}
    </details>
  </section>;
  }

  if (view) return <section className="panel completion-page"><CompletionDetail view={view} scope={scope} busy={busy} run={run} backLabel={onBackToClass?'← Quay lại lớp':'← Quay lại danh sách'}
    message={message} query={studentQuery} setQuery={setStudentQuery} filter={decision} setFilter={setDecision} sort={order} setSort={setOrder}
    onBack={()=>{if(onBackToClass){onBackToClass();return;}setView(null);setClassId('');setMessage('');setStudentQuery('');setDecision('');}}
    onRefresh={async()=>{setView(await api.completionClass(scope,classId));setClasses(await api.completionClasses(scope));}}/></section>;
  return <section className="panel completion-page">
    <h1>{scope==='training'?'Chốt kết quả cuối khóa':'Kết quả lớp học'}</h1>
    {course && <button className="secondary" onClick={()=>setCourse(null)}>← Tất cả khóa học</button>}
    {message && <p role="status">{message}</p>}
    <div className="course-gallery detail-section">
      {course ? classes.filter(item=>item.courseId===course).map(item=><button key={item.id} className="outline completion-class-card" disabled={busy} onClick={()=>{
        setClassId(item.id);run(async()=>setView(await api.completionClass(scope,item.id)),'');
      }}><strong>{item.classCode}</strong><StatusBadge status={item.finalizedAt?'CLOSED':item.status}/><small>{item.studentCount} học viên</small></button>)
      : [...Map.groupBy(classes,item=>item.courseId)].map(([id,rows])=><button key={id} className="outline completion-class-card" onClick={()=>setCourse(id)}><strong>{rows[0].courseName}</strong><small>{rows.length} lớp</small></button>)}
    </div>
    {!classes.length && <p>Chưa có lớp để xem kết quả.</p>}
  </section>;
}
