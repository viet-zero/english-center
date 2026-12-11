import React,{useEffect,useState} from 'react';
import {request,json} from '../services/api.js';
const stages=[['BEFORE','Chưa khai giảng'],['START','Bắt đầu khóa học'],['LEARNING','Đang học'],['MIDPOINT','Giữa khóa'],['SCHEDULE_END','Kết thúc lịch học'],['EXAMS_END','Kết thúc kỳ thi']];
const roles={ADMIN:'Quản trị viên',TRAINING_STAFF:'Đào tạo',ACCOUNTANT:'Kế toán',TEACHER:'Giảng viên',STUDENT:'Học viên'};
export default function DemonstrationPage(){
 const [view,setView]=useState(null),[selected,setSelected]=useState(''),[busy,setBusy]=useState(false),[error,setError]=useState(''),[message,setMessage]=useState(''),[prepared,setPrepared]=useState(null);
 async function refresh(){const data=await request('/admin/demo');setView(data);setSelected(id=>data.classes.some(c=>c.id===id)?id:data.classes[0]?.id??'');}
 useEffect(()=>{refresh().catch(e=>setError(e.message));},[]);
 async function run(work,success){if(busy)return;setBusy(true);setError('');setMessage('');try{await work();await refresh();setMessage(success);}catch(e){setError(e.message);}finally{setBusy(false);}}
 const classroom=view?.classes.find(c=>c.id===selected);
 return <section className="panel demo-page"><header className="demo-heading"><div><h1>Trình diễn đồ án</h1><p>Thời gian chỉ áp dụng cho lớp DEMO được chọn. Điểm và học phí vẫn được kiểm tra bình thường.</p></div><button className="outline" disabled={busy} onClick={()=>run(refresh,'Đã tải lại.')}>Tải lại</button></header>
 {error&&<p className="notice" role="alert">{error}</p>}{message&&<p role="status">{message}</p>}
 {view&&<><div className="action-row"><button disabled={busy} onClick={()=>run(()=>json('/admin/completion-test-mode',{enabled:!view.enabled},'PUT'),view.enabled?'Đã tắt điều khiển Test.':'Đã bật điều khiển Test.')}>{view.enabled?'Tắt chế độ Test':'Bật chế độ Test'}</button>
 {view.canPrepare&&<button className="outline" disabled={busy||!view.enabled} onClick={()=>run(async()=>{const result=await json('/admin/demo/datasets',{});setPrepared(result);setSelected(result.classes[0].id);},'Đã chuẩn bị bộ demo riêng. Hãy ghi lại các tài khoản bên dưới.')}>Chuẩn bị bộ demo mới</button>}</div>
 {!view.enabled&&<p className="demo-hint">Bật chế độ Test để chuyển giai đoạn hoặc ghi nhận thanh toán giả lập. Tắt Test không xóa dữ liệu và không làm thời gian lớp quay lùi.</p>}
 {prepared&&<section className="completion-box"><h2>{prepared.name}</h2><p>Ghi lại tài khoản trước khi rời trang. Mật khẩu chỉ hiển thị trong lần tạo này.</p><div className="table-scroll"><table><thead><tr><th>Vai trò</th><th>Số điện thoại</th><th>Mật khẩu demo</th></tr></thead><tbody>{prepared.accounts.map(a=><tr key={a.role}><td>{roles[a.role]}</td><td>{a.phone}</td><td><code>{a.password}</code></td></tr>)}</tbody></table></div></section>}
 <section className="completion-box"><h2>Chuyển giai đoạn lớp demo</h2><label>Lớp demo<select value={selected} onChange={e=>setSelected(e.target.value)}><option value="">Chọn lớp demo</option>{view.classes.map(c=><option key={c.id} value={c.id}>{c.classCode} · {c.courseName}</option>)}</select></label>
 {classroom&&<><dl className="demo-summary"><div><dt>Giai đoạn</dt><dd>{stages.find(s=>s[0]===classroom.stage)?.[1]}</dd></div><div><dt>Thời gian nghiệp vụ · Việt Nam</dt><dd>{String(classroom.businessNow).replace('T',' ')}</dd></div><div><dt>Lớp</dt><dd>{classroom.finalizedAt?'Đã hoàn thành':'Chưa hoàn thành'}</dd></div></dl>
 <div className="demo-stages">{stages.map(([stage,label])=><button key={stage} type="button" className="outline" aria-pressed={classroom.stage===stage} disabled={busy||!view.enabled||Boolean(classroom.finalizedAt)} onClick={()=>run(()=>json('/admin/demo/classes/'+classroom.id+'/stage',{stage,revision:classroom.revision},'PUT'),'Đã chuyển giai đoạn. Tải lại trang Giảng viên/Đào tạo để xem trạng thái mới.')}>{label}</button>)}</div></>}
 {!view.classes.length&&<p>Chưa có lớp demo. Bật Test và nhấn “Chuẩn bị bộ demo mới”. Các lớp hiện có không bị thay đổi.</p>}
 <p className="demo-hint">Để bắt đầu lại, tạo một bộ demo mới. Không xóa hoặc đặt lại bảng dữ liệu chung.</p></section>
 <section className="completion-box"><h2>Thanh toán giả lập</h2><p>Chỉ Quản trị viên được ghi nhận các đơn DEMO. Giao dịch giả lập được đánh dấu và không cộng vào báo cáo tài chính thật.</p>
 {!view.paymentDemo&&<p className="notice">Máy chủ đang dùng chế độ thanh toán thật. Chức năng giả lập chưa được bật trong cấu hình.</p>}
 <div className="table-scroll"><table><thead><tr><th>Học viên</th><th>Khóa học</th><th>Số tiền</th><th>Thao tác</th></tr></thead><tbody>{view.orders.map(o=><tr key={o.orderCode}><td>{o.studentName}</td><td>{o.courseName}</td><td>{Number(o.amount).toLocaleString('vi-VN')} đ</td><td><button disabled={busy||!view.enabled||!view.paymentDemo} onClick={()=>run(()=>json('/admin/demo/orders/'+o.orderCode+'/pay',{}),'Đã ghi nhận giao dịch GIẢ LẬP, không có tiền ngân hàng thật.')}>Ghi nhận giả lập</button></td></tr>)}</tbody></table></div>{!view.orders.length&&<p>Chưa có đơn QR giả lập đang chờ của học viên demo.</p>}</section></>}
 </section>;
}
