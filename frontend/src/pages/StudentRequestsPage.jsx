import StatusToast from '../components/StatusToast.jsx';
import React, { useEffect, useState } from 'react';
import PaginatedTable from '../components/PaginatedTable.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';


const requestKinds = { CANCEL: 'Hủy lớp', HOLD: 'Bảo lưu', TRANSFER: 'Đổi lớp', RESUME: 'Học trở lại' };
const requestFilters = requestKinds;
const statuses = { PENDING: 'Chờ đào tạo duyệt', APPROVED: 'Đã duyệt', REJECTED: 'Đã từ chối', REFUNDED: 'Đã hoàn tiền demo' };

export default function StudentRequestsPage({ scope, onError, student, onClearStudent }) {
  const [items, setItems] = useState([]);
  const [enrollments, setEnrollments] = useState([]);
  const [credits, setCredits] = useState([]);
  const [accountingCredits, setAccountingCredits] = useState({ credits: [], uses: [] });
  const [resumeCourses, setResumeCourses] = useState([]);
  const [resumeCreditId, setResumeCreditId] = useState('');
  const [demo, setDemo] = useState(false);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [receiptId, setReceiptId] = useState('');
  const [review, setReview] = useState(null);
  const [kind, setKind] = useState('CANCEL');
  const [approved, setApproved] = useState(true);
  const [destinations, setDestinations] = useState([]);
  useEffect(() => {
    if (!['TRANSFER', 'RESUME'].includes(review?.kind)) return;
    let active = true;
    (review.kind === 'RESUME' ? api.resumeClasses(review.id) : api.assignmentClasses(review.enrollmentId))
      .then(rows => { if (active) setDestinations(rows); })
      .catch(error => { if (active) onError(error); });
    return () => { active = false; };
  }, [review, onError]);
  const [processed, setProcessed] = useState('waiting');
  const [kinds, setKinds] = useState([]);
  const [query, setQuery] = useState('');
  const fold = value => String(value ?? '').toLowerCase().normalize('NFD').replace(/\p{Diacritic}/gu, '').replaceAll('đ','d');
  const receipt = scope === 'accountant' ? items.find(item => item.id === receiptId && item.status === 'APPROVED') : null;
  const visibleItems = items.filter(item => {
    const waiting = item.status === (scope === 'accountant' ? 'APPROVED' : 'PENDING');
    return (!student || item.studentId === student.id) && (!kinds.length || kinds.includes(item.kind))
      && ((processed === 'waiting') === waiting)
      && fold([item.fullName, item.courseName, item.targetCourseName, item.classCode, item.invoiceCode, item.studentPhone].join(' ')).includes(fold(query.trim()));
  });

  async function refresh() {
    if (scope === 'student') {
      const [rows, registrations, balances] = await Promise.all([api.studentRequests(), api.requestEnrollments(), api.retentionCredits()]);
      setItems(rows);
      setEnrollments(registrations);
      setCredits(balances);
    } else if (scope === 'training') {
      setItems(await api.trainingRequests());
    } else {
      const [data, balances] = await Promise.all([api.studentRefunds(), api.retentionAccounting()]);
      setItems(data.items);
      setDemo(data.demo);
      setAccountingCredits(balances);
    }
  }

  useEffect(() => {
    let active = true;
    async function initial() {
      try {
        if (scope === 'student') {
          const [rows, registrations, balances] = await Promise.all([api.studentRequests(), api.requestEnrollments(), api.retentionCredits()]);
          if (active) { setItems(rows); setEnrollments(registrations); setCredits(balances); }
        } else if (scope === 'training') {
          const rows = await api.trainingRequests();
          if (active) setItems(rows);
        } else {
          const [data, balances] = await Promise.all([api.studentRefunds(), api.retentionAccounting()]);
          if (active) { setItems(data.items); setDemo(data.demo); setAccountingCredits(balances); }
        }
      } catch (error) { if (active) onError(error); }
    }
    initial();
    return () => { active = false; };
  }, [scope, onError]);

  async function run(action, confirmation) {
    setBusy(true);
    setMessage('');
    onError(null);
    try { await action(); await refresh(); window.dispatchEvent(new Event('work-queue-refresh')); setMessage(confirmation); }
    catch (error) { onError(error); }
    finally { setBusy(false); }
  }

  function submit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = Object.fromEntries(new FormData(form));
    run(async () => { await api.submitStudentRequest(data); form.reset(); setKind('CANCEL'); }, 'Đã gửi yêu cầu chờ đào tạo duyệt.');
  }

  async function submitResume(event) {
    event.preventDefault();
    const form=event.currentTarget;
    const data=Object.fromEntries(new FormData(form));
    await run(async()=>{ await api.submitResumeRequest(data); form.reset(); setResumeCreditId(''); setResumeCourses([]); },'Đã gửi yêu cầu học trở lại cho Đào tạo.');
  }

  async function selectResumeCredit(value) {
    setResumeCreditId(value); setResumeCourses([]);
    if (!value) return;
    try { setResumeCourses(await api.resumeCourses(value)); } catch(error) { onError(error); }
  }

  if (receipt) return <section className="panel">
    <nav className="breadcrumbs" aria-label="Đường dẫn">
      <button className="secondary" disabled={busy} onClick={() => setReceiptId('')}>Yêu cầu hoàn tiền</button>
      <span aria-current="page">Phiếu chi / {receipt.fullName}</span>
    </nav>
    <h1>Tạo phiếu chi</h1>
    <ol className="workflow-steps" aria-label="Các bước hoàn tiền">
      <li>Yêu cầu đã duyệt</li><li aria-current="step">Phiếu chi</li><li>Xác nhận</li>
    </ol>
    <article>
      <h2>{receipt.fullName}</h2>
      <p>Lớp <code>{receipt.classCode || receipt.courseName}</code> · Hóa đơn <code>{receipt.invoiceCode}</code></p>
      <p>Số tiền đã duyệt <strong className="money">{money(receipt.remainingValue)}</strong></p>
    </article>
    <p>{demo ? 'Xác nhận phiếu chi sau khi đã hoàn tiền cho học viên.' : 'Tính năng xác nhận phiếu chi đang dành cho môi trường demo.'}</p>
    <form onSubmit={event => {
      event.preventDefault();
      const fields = new FormData(event.currentTarget);
      if (!window.confirm('Xác nhận ghi phiếu chi demo ' + money(receipt.remainingValue) + '?')) return;
      run(async () => {
        await api.refundStudentRequest(receipt.id, { note: fields.get('note'), method: fields.get('method') });
        setReceiptId('');
      }, 'Đã ghi nhận phiếu chi demo.');
    }}><fieldset disabled={busy || !demo}>
      <label>Phương thức<select name="method"><option value="CASH">Tiền mặt</option>
        <option value="BANK_TRANSFER">Chuyển khoản do kế toán ghi nhận</option></select></label>
      <label>Chứng từ hoặc ghi chú<textarea name="note" required maxLength={1000} /></label>
      <button className="danger">Xác nhận phiếu chi demo</button>
    </fieldset></form>
  </section>;

  return <section className={`panel requests-page requests-page--${scope}`}>
    <header className="requests-page__header">
      <div>
        <h1>{scope === 'accountant' ? 'Hoàn tiền yêu cầu hủy' : scope === 'training' ? 'Duyệt yêu cầu học viên' : 'Yêu cầu học viên'}</h1>
        <p>{scope === 'student'
          ? 'Tạo yêu cầu mới tại đây và xem tiến độ xử lý trong lịch sử bên dưới.'
          : scope === 'accountant'
            ? 'Theo dõi yêu cầu hoàn tiền, số dư bảo lưu và các khoản đối trừ.'
            : 'Xét duyệt yêu cầu theo điều kiện thanh toán, tiến độ học và lịch của lớp.'}</p>
      </div>
      <button className="outline" disabled={busy} onClick={() => run(refresh, 'Đã tải lại danh sách.')}>Tải lại</button>
    </header>
    {message && <StatusToast onClose={() => setMessage('')}>{message}</StatusToast>}
    {scope === 'student' && <>
      <h2>Giá trị bảo lưu</h2>
      {credits.length ? <div className="retention-credit-list">{credits.map(item => <article className="retention-credit-card" key={item.retentionId}>
        <strong>{item.courseName}</strong>
        <span>Còn lại <b className="money">{money(item.remainingValue)}</b></span>
        <small>Hết hạn {new Date(item.expiresAt).toLocaleDateString('vi-VN')} · {item.status === 'EXPIRED' ? 'Đã hết hạn' : item.status === 'EXHAUSTED' ? 'Đã sử dụng hết' : 'Còn hiệu lực'}</small>
      </article>)}</div> : <p className="requests-empty-note">Bạn chưa có giá trị bảo lưu.</p>}
      {credits.some(item => ['AVAILABLE','PARTIAL'].includes(item.status) && Number(item.remainingValue)>0) && <form onSubmit={submitResume}>
        <fieldset disabled={busy} className="request-form-fields"><h3>Đăng ký học trở lại</h3>
          <label>Giá trị bảo lưu<select name="retentionId" required value={resumeCreditId} onChange={event=>selectResumeCredit(event.target.value)}>
            <option value="">Chọn giá trị bảo lưu</option>{credits.filter(item=>['AVAILABLE','PARTIAL'].includes(item.status)&&Number(item.remainingValue)>0).map(item=><option key={item.retentionId} value={item.retentionId}>{item.courseName} · còn {money(item.remainingValue)}</option>)}
          </select></label>
          <label>Khóa muốn học<select name="courseId" required disabled={!resumeCreditId}><option value="">Chọn khóa học</option>{resumeCourses.map(course=><option key={course.id} value={course.id}>{course.name} · học phí {money(course.tuitionAmount)}</option>)}</select></label>
          <label>Lý do / ghi chú<textarea name="reason" required maxLength={1000}/></label><button disabled={!resumeCreditId}>Gửi yêu cầu học trở lại</button>
        </fieldset>
      </form>}
    </>}
    {scope === 'accountant' && <>
      <h2>Theo dõi giá trị bảo lưu và đối trừ</h2>
      <PaginatedTable label="Số dư bảo lưu" rows={accountingCredits.credits} empty="Chưa có số dư bảo lưu."
        columns={['Học viên','Khóa gốc','Giá trị ban đầu','Còn lại','Hết hạn','Trạng thái']}
        renderRow={row=><tr key={row.id}><td>{row.fullName}</td><td>{row.sourceCourse}</td><td>{money(row.originalValue)}</td><td>{money(row.remainingValue)}</td><td>{new Date(row.expiresAt).toLocaleDateString('vi-VN')}</td><td>{row.status}</td></tr>} />
      <h3>Các lần đối trừ và khoản phải thu</h3>
      <PaginatedTable label="Lịch sử dùng bảo lưu" rows={accountingCredits.uses} empty="Chưa có lần sử dụng bảo lưu."
        columns={['Học viên','Khóa chuyển đến','Đã đối trừ','Hóa đơn','Còn phải thu','Thời điểm']}
        renderRow={row=><tr key={row.invoiceCode+row.usedAt}><td>{row.fullName}</td><td>{row.targetCourse}</td><td>{money(row.amount)}</td><td>{row.invoiceCode}</td><td>{money(row.remainingReceivable)}</td><td>{new Date(row.usedAt).toLocaleString('vi-VN')}</td></tr>} />
    </>}
    {review && <ActionDialog key={review.id} title={'Xử lý yêu cầu của ' + review.fullName} busy={busy} onClose={() => setReview(null)}>
    <form onSubmit={event => {
      event.preventDefault();
      const fields = new FormData(event.currentTarget);
      run(async () => {
        await api.reviewStudentRequest(review.id, { approved: fields.get('approved') === 'true', note: fields.get('note'), targetClassId: approved ? fields.get('targetClassId') : null });
        setReview(null);
      }, 'Đã xử lý yêu cầu.');
    }}><fieldset disabled={busy}>
      <p>{requestKinds[review.kind]} · {review.classCode || review.courseName} · {review.reason}</p>
      <label>Quyết định<select name="approved" value={String(approved)} onChange={event => setApproved(event.target.value === "true")}><option value="true">Duyệt yêu cầu</option><option value="false">Từ chối</option></select></label>
      {['TRANSFER','RESUME'].includes(review.kind) && approved && <label>Lớp nhận<select name="targetClassId" required>
        <option value="">Chọn lớp nhận</option>
        {destinations.map(row => <option key={row.id} value={row.id}>{row.classCode} · {row.startDate} · Còn {(row.remaining ?? (row.capacity-row.occupied))} chỗ</option>)}
      </select></label>}
      <label>Ghi chú duyệt<textarea name="note" required maxLength={1000} /></label>
      <div className="action-row">
        <button>Xác nhận</button>
        <button className="outline" type="button" onClick={() => setReview(null)}>Đóng</button>
      </div>
    </fieldset></form></ActionDialog>}
    {scope === 'student' && <form onSubmit={submit}><fieldset disabled={busy} className="request-form-fields">
      <h2>Tạo yêu cầu mới</h2>
      <label>Khóa học hoặc lớp gửi yêu cầu<select name="enrollmentId" required>
        <option value="">Chọn khóa học hoặc lớp đã thanh toán</option>
        {enrollments.map(item => <option key={item.id} value={item.id}
          disabled={(item.awaitingClass ? kind !== 'CANCEL' : kind === 'TRANSFER' ? !item.canTransfer : !item.totalLessons || item.elapsedLessons * 2 > item.totalLessons) || items.some(row => row.enrollmentId === item.id && row.status === 'PENDING')}>
          {item.courseName} · {item.awaitingClass ? 'Đã đóng tiền, chờ xếp lớp' : (item.classCode + ' · Đã qua ' + item.elapsedLessons + '/' + item.totalLessons + ' buổi')}
        </option>)}
      </select></label>
      <label>Loại yêu cầu<select name="kind" value={kind} onChange={event => { event.currentTarget.form.elements.enrollmentId.value = ""; setKind(event.target.value); }}><option value="CANCEL">Hủy đăng ký và hoàn tiền</option><option value="HOLD">Bảo lưu học phí</option></select></label>
      <label>Lý do yêu cầu<textarea name="reason" required maxLength={1000} /></label>
      <button>Gửi yêu cầu</button>
    </fieldset></form>}
    <section className="request-history">
    <header className="request-history__header">
      <div><h2>{scope === 'student' ? 'Lịch sử yêu cầu' : 'Danh sách yêu cầu'}</h2><p>{visibleItems.length} yêu cầu phù hợp</p></div>
      <div className="filter-chips action-row" role="group" aria-label="Tiến độ xử lý">
        {[['waiting', 'Chưa xử lý'], ['done', 'Đã xử lý']].map(([value, label]) =>
          <button type="button" className="secondary" key={value} aria-pressed={processed === value}
            onClick={() => setProcessed(value)}>{label}</button>)}
      </div>
    </header>
    <div className="fields request-history__filters">
      {scope === 'training' && <label>Lọc loại yêu cầu<select value={kinds[0] || ''} onChange={event => setKinds(event.target.value ? [event.target.value] : [])}>
        <option value="">Tất cả loại yêu cầu</option>
        {Object.entries(requestFilters).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select></label>}
      <label>Tìm yêu cầu<input value={query} placeholder="Tên, số điện thoại, lớp, hóa đơn" onChange={event => setQuery(event.target.value)} /></label>
    </div>
    {student && <div className="filter-chips"><button className="secondary" onClick={onClearStudent}>{student.fullName} ×</button></div>}
    <PaginatedTable label="Danh sách yêu cầu học viên" key={JSON.stringify([processed, kinds, query, student?.id])}
      rows={visibleItems} empty="Chưa có yêu cầu phù hợp."
      columns={['Học viên', 'Lớp và hóa đơn', 'Loại', 'Lý do', 'Giá trị hoàn/bảo lưu', 'Trạng thái', ...(scope === 'student' ? [] : ['Thao tác'])]}
      renderRow={item => <tr key={item.id}>
        <td>{item.fullName}</td>
        <td><code>{item.kind === 'RESUME' ? `${item.courseName} → ${item.targetCourseName}` : (item.classCode || item.courseName) + (item.targetClassCode ? " → " + item.targetClassCode : "")}</code><small>{item.invoiceCode}</small></td>
        <td>{requestKinds[item.kind]}</td>
        <td style={{ overflowWrap: 'anywhere' }}>{item.reason}</td>
        <td>{item.remainingValue == null ? '—' : <>
          <span className="money">{money(item.remainingValue)}</span>
          <small>{item.totalLessons > 0 && (item.elapsedLessons + '/' + item.totalLessons + ' buổi · ')}Thực đóng {money(item.paidAmount)}</small>
        </>}</td>
        <td>{statuses[item.status]}
          {item.reviewNote && <small style={{ overflowWrap: 'anywhere' }}>{item.reviewedBy} · {item.reviewNote}</small>}
          {item.refundNote && <small style={{ overflowWrap: 'anywhere' }}>{item.refundNote}</small>}
        </td>
        {scope === 'training' && <td>{item.status === 'PENDING' ? <button className="outline" disabled={busy} onClick={() => {
          setDestinations([]); setApproved(true); setReview({ ...item }); setMessage(''); onError(null);
        }}>Xử lý</button> : '—'}</td>}
        {scope === 'accountant' && <td>{item.status === 'APPROVED' ? <button className="outline" disabled={busy} onClick={() => {
          setReceiptId(item.id); setMessage(''); onError(null);
        }}>Tạo phiếu chi</button> : '—'}</td>}
      </tr>} />
    </section>
  </section>;
}
