import StatusToast from '../components/StatusToast.jsx';
import React, { useEffect, useState } from 'react';
import PaginatedTable from '../components/PaginatedTable.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';


const requestKinds = { CANCEL: 'Hủy lớp', HOLD: 'Bảo lưu', TRANSFER: 'Đổi lớp' };
const statuses = { PENDING: 'Chờ đào tạo duyệt', APPROVED: 'Đã duyệt', REJECTED: 'Đã từ chối', REFUNDED: 'Đã hoàn tiền demo' };

export default function StudentRequestsPage({ scope, onError, student, onClearStudent }) {
  const [items, setItems] = useState([]);
  const [enrollments, setEnrollments] = useState([]);
  const [demo, setDemo] = useState(false);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [receiptId, setReceiptId] = useState('');
  const [review, setReview] = useState(null);
  const [kind, setKind] = useState('CANCEL');
  const [approved, setApproved] = useState(true);
  const [destinations, setDestinations] = useState([]);
  useEffect(() => {
    if (review?.kind !== 'TRANSFER') return;
    let active = true;
    api.assignmentClasses(review.enrollmentId)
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
      && fold([item.fullName, item.courseName, item.classCode, item.invoiceCode, item.studentPhone].join(' ')).includes(fold(query.trim()));
  });

  async function refresh() {
    if (scope === 'student') {
      const [rows, registrations] = await Promise.all([api.studentRequests(), api.requestEnrollments()]);
      setItems(rows);
      setEnrollments(registrations);
    } else if (scope === 'training') {
      setItems(await api.trainingRequests());
    } else {
      const data = await api.studentRefunds();
      setItems(data.items);
      setDemo(data.demo);
    }
  }

  useEffect(() => {
    let active = true;
    async function initial() {
      try {
        if (scope === 'student') {
          const [rows, registrations] = await Promise.all([api.studentRequests(), api.requestEnrollments()]);
          if (active) { setItems(rows); setEnrollments(registrations); }
        } else if (scope === 'training') {
          const rows = await api.trainingRequests();
          if (active) setItems(rows);
        } else {
          const data = await api.studentRefunds();
          if (active) { setItems(data.items); setDemo(data.demo); }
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
    try { await action(); await refresh(); setMessage(confirmation); }
    catch (error) { onError(error); }
    finally { setBusy(false); }
  }

  function submit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = Object.fromEntries(new FormData(form));
    run(async () => { await api.submitStudentRequest(data); form.reset(); setKind('CANCEL'); }, 'Đã gửi yêu cầu chờ đào tạo duyệt.');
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

  return <section className="panel">
    <h1>{scope === 'accountant' ? 'Hoàn tiền yêu cầu hủy' : 'Yêu cầu hủy, bảo lưu và đổi lớp'}</h1>
    <p>Chỉ tiếp nhận khi đã thanh toán đủ và số buổi đã kết thúc không quá 50% lịch học. Khóa đang chờ xếp lớp có thể gửi yêu cầu hủy và hoàn toàn bộ học phí.
      Khoản hoàn hoặc giá trị bảo lưu tính theo số tiền thực đóng × số buổi còn lại / tổng số buổi, làm tròn xuống đồng.</p>
    <button className="outline" disabled={busy} onClick={() => run(refresh, 'Đã tải lại danh sách.')}>Tải lại yêu cầu</button>
    {message && <StatusToast onClose={() => setMessage('')}>{message}</StatusToast>}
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
      {review.kind === 'TRANSFER' && approved && <label>Lớp nhận<select name="targetClassId" required>
        <option value="">Chọn lớp nhận</option>
        {destinations.map(row => <option key={row.id} value={row.id}>{row.classCode} · Còn {row.remaining} chỗ</option>)}
      </select></label>}
      <label>Ghi chú duyệt<textarea name="note" required maxLength={1000} /></label>
      <div className="action-row">
        <button>Xác nhận</button>
        <button className="outline" type="button" onClick={() => setReview(null)}>Đóng</button>
      </div>
    </fieldset></form></ActionDialog>}
    <div className="filter-chips action-row" role="group" aria-label="Tiến độ xử lý">
      {[['waiting', 'Chưa xử lý'], ['done', 'Đã xử lý']].map(([value, label]) =>
        <button type="button" className="secondary" key={value} aria-pressed={processed === value}
          onClick={() => setProcessed(value)}>{label}</button>)}
    </div>
    <div className="fields">
      {scope !== 'accountant' && <fieldset><legend>Loại yêu cầu</legend>
        <div className="action-row">
          {Object.entries(requestKinds).map(([value, label]) =>
            <label className="check" key={value}><input type="checkbox" checked={kinds.includes(value)}
              onChange={event => setKinds(event.target.checked ? [...kinds, value] : kinds.filter(kind => kind !== value))} />{label}</label>)}
        </div>
      </fieldset>}
      <label>Tìm yêu cầu<input value={query} placeholder="Tên, số điện thoại, lớp, hóa đơn" onChange={event => setQuery(event.target.value)} /></label>
    </div>
    {student && <div className="filter-chips"><button className="secondary" onClick={onClearStudent}>{student.fullName} ×</button></div>}
    {scope === 'student' && <form onSubmit={submit}><fieldset disabled={busy}>
      <label>Khóa học hoặc lớp gửi yêu cầu<select name="enrollmentId" required>
        <option value="">Chọn khóa học hoặc lớp đã thanh toán</option>
        {enrollments.map(item => <option key={item.id} value={item.id}
          disabled={(item.awaitingClass ? kind !== 'CANCEL' : kind === 'TRANSFER' ? !item.canTransfer : !item.totalLessons || item.elapsedLessons * 2 > item.totalLessons) || items.some(row => row.enrollmentId === item.id && row.status === 'PENDING')}>
          {item.moduleName} · {item.awaitingClass ? 'Đã đóng tiền, chờ xếp lớp' : (item.classCode + ' · Đã qua ' + item.elapsedLessons + '/' + item.totalLessons + ' buổi')}
        </option>)}
      </select></label>
      <label>Loại yêu cầu<select name="kind" value={kind} onChange={event => { event.currentTarget.form.elements.enrollmentId.value = ""; setKind(event.target.value); }}><option value="CANCEL">Hủy đăng ký và hoàn tiền</option><option value="HOLD">Bảo lưu học phí</option><option value="TRANSFER">Đổi lớp</option></select></label>
      <label>Lý do yêu cầu<textarea name="reason" required maxLength={1000} /></label>
      <button>Gửi yêu cầu</button>
    </fieldset></form>}
    <PaginatedTable label="Danh sách yêu cầu học viên" key={JSON.stringify([processed, kinds, query, student?.id])}
      rows={visibleItems} empty="Chưa có yêu cầu phù hợp."
      columns={['Học viên', 'Lớp và hóa đơn', 'Loại', 'Lý do', 'Giá trị hoàn/bảo lưu', 'Trạng thái', ...(scope === 'student' ? [] : ['Thao tác'])]}
      renderRow={item => <tr key={item.id}>
        <td>{item.fullName}</td>
        <td><code>{item.classCode || item.courseName}{item.targetClassCode && " → " + item.targetClassCode}</code><small>{item.invoiceCode}</small></td>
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
  </section>;
}
