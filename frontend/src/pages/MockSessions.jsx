import NumericInput from '../components/NumericInput.jsx';
import React,{useState,useEffect} from 'react';
import {request,json} from '../services/api.js';

const VIETNAM_OFFSET = 7 * 60 * 60 * 1000;
function vnNow() { return new Date(Date.now() + VIETNAM_OFFSET).toISOString().slice(0,16); }
function addMinutes(value, minutes) {
  const instant = new Date(value + ':00+07:00');
  return Number.isNaN(instant.valueOf()) ? '' : new Date(instant.valueOf() + minutes*60000 + VIETNAM_OFFSET).toISOString().slice(0,16);
}
function asVietnamDate(value) {
  const text=String(value ?? '').replace(' ','T');
  return new Date(/[zZ]|[+-]\d{2}:?\d{2}$/.test(text) ? text : text+'+07:00');
}
const dateTime = value => {
  const parsed=asVietnamDate(value);
  return Number.isNaN(parsed.valueOf()) ? '—' : new Intl.DateTimeFormat('vi-VN',{
    timeZone:'Asia/Ho_Chi_Minh',day:'2-digit',month:'2-digit',year:'numeric',hour:'2-digit',minute:'2-digit',hourCycle:'h23'
  }).format(parsed);
};
const modelName = model => ({GENERAL_10:'Thang điểm 10',IELTS:'IELTS',TOEIC_LR:'TOEIC · Nghe và Đọc'})[model] ?? model;

export default function MockSessions({scope,onError}) {
  const training=scope==='training', teacher=scope==='teacher';
  const base=(training?'/training':'/academics/'+scope)+'/mock-exams';
  const [rows,setRows]=useState([]),[options,setOptions]=useState(null),[active,setActive]=useState(null),[roster,setRoster]=useState([]);
  const [loadState,setLoadState]=useState('loading'),[loadError,setLoadError]=useState(null);
  const [busy,setBusy]=useState(false),[message,setMessage]=useState('');
  const [courseId,setCourseId]=useState(''),[capacity,setCapacity]=useState('');
  const [schedule,setSchedule]=useState(()=>{const opens=vnNow(),closes=addMinutes(opens,5*24*60),starts=addMinutes(closes,60);return {opens,closes,starts,ends:addMinutes(starts,60)};});
  useEffect(()=>{let alive=true;setActive(null);setLoadState('loading');setLoadError(null);
    Promise.all([request(base),training?request(base+'/options'):Promise.resolve(null)]).then(([data,choices])=>{
      if(alive){setRows(data);setOptions(choices);setLoadState('ready');}
    }).catch(error=>{if(alive){setLoadError(error);setLoadState('error');}});return ()=>{alive=false;};
  },[base,training,onError]);
  async function run(action,message){
    setBusy(true);try{await action();setRows(await request(base));if(message)setMessage(message);}catch(e){onError(e);}finally{setBusy(false);}
  }
  async function select(row){setRoster(await request(base+'/'+row.id+'/roster'));setActive(row);}
  const course=options?.courses.find(item=>item.id===courseId);
  const field=(key,label,list)=><label key={key}>{label}<select required name={key} defaultValue=""><option disabled value="">Chọn {label.toLowerCase()}</option>
    {list.map(x=><option key={x.id} value={x.id}>{x.name}</option>)}</select></label>;
  function setDate(key,value) {
    setSchedule(current=>{
      const next={...current,[key]:value};
      if(key==='closes' && next.starts && next.starts<=value){next.starts=addMinutes(value,60);next.ends=addMinutes(next.starts,60);}
      if(key==='starts' && next.ends && next.ends<=value) next.ends=addMinutes(value,60);
      return next;
    });
  }
  function extendRegistration() {
    setSchedule(current=>{
      const closes=addMinutes(current.closes,5*24*60);
      const starts=current.starts<=closes?addMinutes(closes,60):current.starts;
      return {...current,closes,starts,ends:current.ends<=starts?addMinutes(starts,60):current.ends};
    });
  }
  async function create(event) {
    event.preventDefault();const form=event.currentTarget;const values=Object.fromEntries(new FormData(form));
    values.capacity=String(capacity);
    await run(async()=>{await json(base,values);form.reset();setCourseId('');setCapacity('');},'Đã tạo đợt thi thử.');
  }
  return <section className="panel mock-sessions-page"><h1>Thi thử theo khóa</h1>{message && <p role="status">{message}</p>}
    {training && options && <form className="mock-session-form" onSubmit={create}>
      <fieldset disabled={busy}><legend>Tạo đợt thi thử miễn phí</legend>
        <p className="mock-session-help">Giờ Việt Nam (UTC+7). Mặc định mở đăng ký 5 ngày; kỳ thi bắt đầu sau khi đăng ký đóng.</p>
        {options.testMode && <p className="notice" role="status">Chế độ Test đang bật: học viên đủ điều kiện được đăng ký đến khi cuộc thi kết thúc, kể cả khi đã qua ngày đóng đăng ký.</p>}
        <div className="fields mock-session-create-fields">
          <label className="mock-session-title">Tên đợt thi<input required name="title" maxLength={150} placeholder="Ví dụ: Thi thử IELTS tháng 12"/></label>
          <label>Khóa học<select name="courseId" required value={courseId} onChange={event=>{
            const id=event.target.value;setCourseId(id);const found=options.courses.find(item=>item.id===id);setCapacity(found?.activeStudents?String(found.activeStudents):'');
          }}><option value="">Chọn khóa học</option>{options.courses.map(item=><option key={item.id} value={item.id}>{item.name} · {item.activeStudents} đang học</option>)}</select></label>
          {field('roomId','Phòng thi',options.rooms)}{field('teacherId','Giảng viên',options.teachers)}
          {field('model','Thang điểm',[{id:'GENERAL_10',name:'Thang điểm 10'},{id:'IELTS',name:'IELTS'},{id:'TOEIC_LR',name:'TOEIC · Nghe và Đọc'}])}
          <label>Số chỗ tối đa<NumericInput required min="1" max={course?.activeStudents ?? 0} disabled={!course?.activeStudents}
             step="1" name="capacity" value={capacity} onChange={event=>setCapacity(event.target.value)}/>
            <small>{course ? `${course.activeStudents} học viên đang học; không thể vượt quá số này.` : 'Chọn khóa học để lấy số học viên đang học.'}</small></label>
          <label>Mở đăng ký<input required type="datetime-local" name="opens" value={schedule.opens} onChange={e=>setDate('opens',e.target.value)}/></label>
          <div className="mock-session-close-field"><label>Đóng đăng ký<input required type="datetime-local" name="closes" min={schedule.opens} value={schedule.closes} onChange={e=>setDate('closes',e.target.value)}/></label>
            <button type="button" className="secondary" onClick={extendRegistration}>Gia hạn thêm 5 ngày</button></div>
          <label>Bắt đầu thi<input required type="datetime-local" name="starts" min={addMinutes(schedule.closes,1)} value={schedule.starts} onChange={e=>setDate('starts',e.target.value)}/></label>
          <label>Kết thúc thi<input required type="datetime-local" name="ends" min={addMinutes(schedule.starts,1)} value={schedule.ends} onChange={e=>setDate('ends',e.target.value)}/></label>
        </div>
        {!options.courses.length && <p role="status">Chưa có khóa học đang mở.</p>}
        {!options.rooms.length && <p role="status">Chưa có phòng thi khả dụng.</p>}
        {!options.teachers.length && <p role="status">Chưa có giảng viên đang hoạt động.</p>}
        <button disabled={!course?.activeStudents || !options.rooms.length || !options.teachers.length}>Tạo đợt thi</button>
      </fieldset></form>}
    {loadState==='loading' && <p role="status">Đang tải danh sách thi thử…</p>}
    {loadState==='error' && <p role="alert" className="notice">
      {loadError?.status===404 ? 'Máy chủ hiện tại chưa có chức năng thi thử. Hãy khởi động lại backend mới nhất.'
        : loadError?.status===403 ? 'Tài khoản không có quyền xem danh sách thi thử.'
        : 'Không tải được danh sách thi thử. Vui lòng kiểm tra kết nối và tải lại trang.'}
    </p>}
    {loadState==='ready' && !rows.length && <p>Chưa có đợt thi thử được phân công hoặc phù hợp với tài khoản này.</p>}
    <div className="mock-session-list">{rows.map(row=><article className="detail-section mock-session-card" key={row.id}>
      <header className="mock-session-card-heading"><h2>{row.title}</h2><span className={'mock-session-status'+(row.published_at?' published':'')}>{row.published_at?'Đã công bố':row.ended?'Đã kết thúc':'Sắp diễn ra'}</span></header>
      <p className="mock-session-course">{row.courseName} · {row.roomName} · {row.teacherName} · {modelName(row.grading_model)}</p>
      <dl className="mock-session-details"><div><dt>Thời gian thi</dt><dd>{dateTime(row.starts_at)} – {dateTime(row.ends_at)}</dd></div>
        <div><dt>Thời gian đăng ký</dt><dd>{dateTime(row.opens_at)} – {dateTime(row.closes_at)}{row.testMode?' · Mở đến khi thi kết thúc (Test)':''}</dd></div>
        <div><dt>Số chỗ</dt><dd>{row.registered}/{row.capacity} đã đăng ký{training && row.ended?` · ${row.scored}/${row.registered} đã có điểm`:''}</dd></div></dl>
      <div className="action-row mock-session-actions">
        {training||teacher ? <button type="button" className="outline" disabled={busy} onClick={()=>run(()=>select(row),'')}>Danh sách dự thi</button> :
          <><button type="button" className="outline" disabled={busy || (row.testMode?Boolean(row.ended):!row.registrationOpen) || (!row.joined && Number(row.registered)>=Number(row.capacity))}
            onClick={()=>run(()=>json(base+'/'+row.id,{join:!row.joined},'PUT'),row.joined?'Đã hủy đăng ký.':'Đã đăng ký.')}>{row.joined?'Hủy đăng ký':'Đăng ký'}</button>
            {row.result && <p className="mock-session-result">Kết quả: <strong>{row.result.score}</strong>{Object.entries(typeof row.result.components==='string'?JSON.parse(row.result.components):row.result.components ?? {}).length>0 && <small>{Object.entries(typeof row.result.components==='string'?JSON.parse(row.result.components):row.result.components ?? {}).map(([k,v])=>k+' '+v).join(' · ')}</small>}</p>}</>}
        {training && !row.published_at && <button type="button" disabled={busy || !row.ended || Number(row.registered)===0 || Number(row.scored)<Number(row.registered)}
          title={!row.ended?'Chỉ công bố sau khi kỳ thi kết thúc.':Number(row.scored)<Number(row.registered)?'Cần nhập đủ điểm cho người đã đăng ký.':''}
          onClick={()=>run(()=>json(base+'/'+row.id+'/publish',{}),'Đã công bố kết quả.')}>Công bố kết quả</button>}
      </div>
    </article>)}</div>
    {active && <section className="mock-session-roster"><h2>Danh sách dự thi · {active.title}</h2>{!roster.length && <p>Chưa có học viên đăng ký.</p>}
      {roster.map(s=><form className="mock-session-score-form" key={active.id+s.id} onSubmit={e=>{e.preventDefault();const data=Object.fromEntries(new FormData(e.currentTarget));
        run(async()=>{await json(base+'/'+active.id+'/scores/'+s.id,data,'PUT');await select(active);},'Đã lưu điểm.');}}>
        <fieldset disabled={busy}><legend>{s.studentCode} · {s.name}</legend><p>Điểm đã lưu: {s.score ?? 'Chưa nhập'}</p>
        {teacher && !active.published_at && (active.ended ? <div className="fields">{(active.grading_model==='IELTS'?['listening','reading','writing','speaking']:
          active.grading_model==='TOEIC_LR'?['listening','reading']:['score']).map(k=><label key={k}>{({listening:'Nghe',reading:'Đọc',writing:'Viết',speaking:'Nói',score:'Điểm'})[k]}<NumericInput required name={k}  min={active.grading_model==='TOEIC_LR'?5:0} max={active.grading_model==='IELTS'?9:active.grading_model==='TOEIC_LR'?495:10}
          step={active.grading_model==='IELTS'?0.5:active.grading_model==='TOEIC_LR'?5:0.01}/></label>)}<button>Lưu điểm</button></div> : <p>Chỉ nhập điểm sau khi kỳ thi kết thúc.</p>)}</fieldset></form>)}</section>}
  </section>;
}
