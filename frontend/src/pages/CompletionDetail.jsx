import React from 'react';
import { api, json } from '../services/api.js';
import PaginatedTable from '../components/PaginatedTable.jsx';
import studyShifts from '../../../src/main/resources/study-shifts.json';
import { scheduleForDays } from '../services/studySchedule.js';

const date = value => { const day=String(value ?? '').slice(0,10); return /^\d{4}-\d{2}-\d{2}$/.test(day) ? day.split('-').reverse().join('/') : '—'; };
const maxScore = model => model==='TOEIC_LR'?990:model==='IELTS'?9:10;
const decisionText = {PASS:'Đạt',FAIL:'Chưa đạt',INCOMPLETE:'Thiếu điểm',FINANCIAL_HOLD:'Đạt · chờ học phí'};
const number = value => value==null?'—':new Intl.NumberFormat('vi-VN',{maximumFractionDigits:2}).format(value);

export default function CompletionDetail({view,scope,busy,run,onRefresh,onBack,backLabel='← Quay lại danh sách',query,setQuery,filter,setFilter,sort,setSort,message}) {
  const c=view.classroom, students=view.students, actions=view.actions ?? {}, completed=Boolean(c.finalized_at);
  const maximum=maxScore(c.grading_model);
  const passed=s=>s.finalScore!=null && s.finalScore>=Number(c.completion_pass_score) && !s.missingGrades;
  const stats=[['Tổng học viên',students.length],['Đạt',students.filter(passed).length],['Không đạt',students.filter(s=>s.finalScore!=null && !passed(s) && !s.missingGrades).length],['Thiếu điểm',students.filter(s=>s.finalScore==null || s.missingGrades>0).length],['Còn học phí',students.filter(s=>!s.paid).length],['Đủ điều kiện chứng nhận',students.filter(s=>s.certificateEligible).length],['Chứng nhận đã cấp',students.filter(s=>s.certificateIssued).length]];
  const dayEntries=String(c.classSchedule ?? '').split('|').filter(Boolean);
  const weekdays=[...new Set(dayEntries.map(e=>Number(e.split(' ')[0])))];
  const group=scheduleForDays(weekdays)?.label ?? (weekdays.length ? weekdays.map(d=>d===8?'Chủ nhật':'Thứ '+d).join(' · ') : 'Chưa xếp lịch');
  const start=String(c.classStartTime ?? '').slice(0,5), end=String(c.classEndTime ?? '').slice(0,5);
  const shift=Object.values(studyShifts).find(v=>v.start===start && v.end===end);
  const classStatus=completed?'Đã hoàn thành':({OPEN:'Đang mở',IN_PROGRESS:'Đang học',CLOSED:'Đã kết thúc',CANCELLED:'Đã hủy'}[c.status]??c.status??'Chưa xác định');
  const resultStatus=completed?'Đã chốt kết quả':c.reviewed_at?'Đã chốt điểm':c.submitted_at?'Chờ chốt điểm':'Chờ giảng viên gửi';
  const metadata=[['Ca học',shift ? shift.label+' · '+start+'–'+end : start ? start+'–'+end : 'Chưa xếp ca'],['Nhóm lịch học',group],['Phòng',c.rooms || 'Chưa xếp phòng'],['Ngày bắt đầu',date(c.start_date)],['Ngày kết thúc',date(c.end_date)],['Sĩ số tối đa',c.max_students],['Thang điểm',c.grading_model==='TOEIC_LR'?'TOEIC · 990':c.grading_model==='IELTS'?'IELTS · 9':'Thang 10'],['Ngưỡng đạt',number(c.completion_pass_score)+'/'+maximum]];
  if(c.businessTime?.dataset_id)metadata.push(['Thời gian DEMO',String(c.businessTime.business_now).replace('T',' ')]);
  const normalized=query.trim().toLocaleLowerCase('vi');
  const visible=students.filter(s=>(s.fullName+' '+(s.studentCode??'')).toLocaleLowerCase('vi').includes(normalized) && (!filter || (filter==='UNPAID'?!s.paid:filter==='CERTIFIED'?s.certificateIssued:s.decision===filter)))
    .sort((a,b)=>sort==='score'?(b.finalScore??-1)-(a.finalScore??-1):sort==='code'?(a.studentCode??'').localeCompare(b.studentCode??'','vi'):a.fullName.localeCompare(b.fullName,'vi'));
  async function act(path,confirmation) { const root=scope==='teacher'?'/academics/teacher/completion/classes/':'/training/completion/classes/'; await run(async()=>{await json(root+encodeURIComponent(c.id)+path,{});await onRefresh();},confirmation); }
  const reviewReason=completed?'Lớp đã hoàn thành.':c.reviewed_at?'Điểm đã được chốt.':!c.submitted_at?'Chờ giảng viên gửi kết quả.':!view.lessonsComplete?'Lịch học chưa hoàn tất.':!view.examsComplete?'Kỳ thi chính thức chưa kết thúc.':!view.gradesComplete?'Còn thiếu điểm bắt buộc.':'';
  const finishReason=completed?'Lớp đã hoàn thành.':!view.lessonsComplete?(view.checks??[]).find(x=>x.key==='lessons'&&!x.complete)?.reason??'Lịch học chưa hoàn tất.':!view.examsComplete?(view.checks??[]).find(x=>x.key==='exams'&&!x.complete)?.reason??'Kỳ thi chính thức chưa kết thúc.':!view.gradesComplete?'Còn học viên thiếu điểm.':!c.reviewed_at?'Cần chốt điểm trước.':(actions.blockingReasons??[])[0]??'';
  const issueReason=!completed?'Hoàn thành lớp trước khi cấp giấy.':'Chưa có học viên đủ điều kiện cấp giấy mới.';
  function components(student) {
    const rows=(student.components??[]).filter(g=>g.kind==='FINAL' || !c.final_only && ['MIDTERM','LEGACY_MOCK'].includes(g.kind));
    if(!rows.length) return <span className="muted">Chưa nhập</span>;
    return <div className="completion-components">{rows.map(g=><div key={g.examId}>{rows.length>1 && <small>{g.kind==='FINAL'?'Cuối khóa':g.kind==='MIDTERM'?'Giữa khóa':'Thi theo quy chế cũ'}</small>}{['listening','reading','writing','speaking'].some(k=>g[k]!=null)
      ? ['listening','reading','writing','speaking'].filter(k=>g[k]!=null).map(k=><span key={k}>{({listening:'Listening',reading:'Reading',writing:'Writing',speaking:'Speaking'})[k]} <b>{number(g[k])}</b></span>)
      : <span>Cuối khóa <b>{number(g.score)}</b></span>}</div>)}</div>;
  }
  return <div className="completion-detail">
    <div className="completion-heading"><div><p className="completion-eyebrow">{scope==='teacher'?'Kết quả lớp học':'Chốt kết quả cuối khóa'}</p><h1>{c.class_code}</h1><p className="completion-identity"><strong>{c.courseName}</strong><span>Giảng viên: {c.teacherName}</span></p></div><div className="completion-statuses"><span className="completion-status">{classStatus}</span><span className="completion-status completion-result-status">{resultStatus}</span></div></div>
    <div className="completion-actionbar" aria-label="Thao tác chốt kết quả">
      {scope==='training' && <>
        <div><button disabled={busy || !actions.canReview} title={reviewReason} onClick={()=>act('/review','Đã chốt điểm.')}>{c.reviewed_at?'Đã chốt điểm':'Chốt điểm'}</button>{!actions.canReview && !completed && reviewReason && <small>{reviewReason}</small>}</div>
        <div><button disabled={busy || !actions.canFinalize} title={finishReason} onClick={()=>{if(window.confirm('Hoàn thành lớp học này?'))act('/finalize','Đã hoàn thành lớp học.');}}>{completed?'Lớp đã hoàn thành':'Hoàn thành lớp học'}</button>{!actions.canFinalize && !completed && <small>{finishReason}</small>}</div>
        <div><button className="outline" disabled={busy || !actions.canIssue} title={issueReason} onClick={()=>act('/issue-eligible','Đã cấp giấy cho học viên đủ điều kiện.')}>Cấp giấy chứng nhận</button>{!actions.canIssue && <small>{issueReason}</small>}</div>
      </>}
      {scope==='teacher' && <div><button disabled={busy || !actions.canSubmit} title={!actions.canSubmit?'Cần hoàn tất lịch học, kỳ thi và nhập đủ điểm trước khi gửi.':''} onClick={()=>act('/submit','Đã gửi kết quả đến Đào tạo.')}>{c.submitted_at?'Đã gửi kết quả':'Gửi kết quả đến Đào tạo'}</button>{!actions.canSubmit && !c.submitted_at && <small>Chỉ gửi được khi lịch, kỳ thi đã xong và đủ điểm.</small>}</div>}
      <button type="button" className="secondary completion-back" disabled={busy} onClick={onBack}>{backLabel}</button>
    </div>

    {message && <div className="completion-message" role="status">{message}</div>}
    <section className="completion-statistics" aria-label="Thống kê học viên">{stats.map(([label,count])=><div className="completion-stat" key={label}><strong>{count}</strong><span>{label}</span></div>)}</section>
    <div className="completion-information">
      <section className="completion-box"><h2>Thông tin lớp</h2><dl className="completion-metadata">{metadata.map(([label,value])=><div key={label}><dt>{label}</dt><dd>{value??'—'}</dd></div>)}</dl></section>
      <section className="completion-box"><h2>Điều kiện hoàn thành</h2><ul className="completion-checklist">{(view.checks??[]).map(check=><li key={check.key} className={check.complete?'is-complete':'is-pending'}><span aria-hidden="true">{check.complete?'✓':'○'}</span><div><strong>{check.label}</strong><small>{check.reason}</small></div></li>)}</ul></section>
    </div>
    <section className="completion-box completion-students"><h2>Danh sách học viên</h2>
      <div className="completion-filters"><label>Tìm học viên<input value={query} maxLength={100} placeholder="Mã học viên hoặc họ tên" onChange={e=>setQuery(e.target.value)}/></label><label>Lọc kết quả<select value={filter} onChange={e=>setFilter(e.target.value)}><option value="">Tất cả</option>{Object.entries(decisionText).map(([key,name])=><option key={key} value={key}>{name}</option>)}<option value="UNPAID">Còn học phí</option><option value="CERTIFIED">Đã cấp chứng nhận</option></select></label><label>Sắp xếp<select value={sort} onChange={e=>setSort(e.target.value)}><option value="name">Họ tên</option><option value="code">Mã học viên</option><option value="score">Điểm cao nhất</option></select></label></div>
      <PaginatedTable key={c.id+query+filter+sort} label="Kết quả học viên" rows={visible} empty="Không có học viên phù hợp." columns={['Mã học viên','Họ tên','Điểm thành phần','Tổng kết','Học phí','Kết quả','Chứng nhận']} renderRow={s=><tr key={s.enrollmentId}>
        <td data-label="Mã học viên"><code>{s.studentCode??'—'}</code></td><td data-label="Họ tên"><strong>{s.fullName}</strong></td><td data-label="Điểm thành phần">{components(s)}</td><td data-label="Tổng kết"><strong>{s.finalScore==null?'Chưa đủ điểm':number(s.finalScore)+'/'+maximum}</strong></td><td data-label="Học phí"><span className={s.paid?'completion-positive':'completion-pending'}>{s.paid?'Đã hoàn tất':'Chưa hoàn tất'}</span></td><td data-label="Kết quả">{decisionText[s.decision]??'Chưa xét'}</td><td data-label="Chứng nhận">{s.certificateIssued?<span className="completion-positive">Đã cấp</span>:s.certificateEligible?<><span className="completion-positive">Đủ điều kiện</span>{scope==='training' && <button className="outline" disabled={busy} aria-label={'Cấp giấy cho '+s.fullName} onClick={()=>run(async()=>{await api.issueCertificate(c.id,s.enrollmentId);await onRefresh();},'Đã cấp giấy chứng nhận.')}>Cấp giấy</button>}</>:<span className="completion-certificate-reason">{s.issueReason??'Chưa đủ điều kiện'}</span>}</td>
      </tr>}/>
    </section>
  </div>;
}
