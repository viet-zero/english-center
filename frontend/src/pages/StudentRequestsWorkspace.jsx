import React, { useCallback, useEffect, useMemo, useState } from 'react';
import ActionDialog from '../components/ActionDialog.jsx';
import StatusToast from '../components/StatusToast.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';

const requestTypes = [
  { id: 'CANCEL', title: 'Hủy đăng ký', icon: '×', description: 'Gửi yêu cầu hủy khóa học đã thanh toán.' },
  { id: 'HOLD', title: 'Bảo lưu', icon: '◷', description: 'Giữ lại giá trị học phí theo quy chế.' },
  { id: 'TRANSFER', title: 'Đổi lớp', icon: '⇄', description: 'Đề nghị chuyển sang lớp phù hợp khác.' },
  { id: 'RESUME', title: 'Học trở lại', icon: '↗', description: 'Dùng giá trị bảo lưu để đăng ký học.' },
];
const requestTypeName = Object.fromEntries(requestTypes.map(({ id, title }) => [id, title]));
const statusName = { PENDING: 'Chờ xử lý', APPROVED: 'Đã chấp thuận', REJECTED: 'Đã từ chối', REFUNDED: 'Đã hoàn tiền' };
const typeIcons = { CANCEL: '×', HOLD: '◷', TRANSFER: '⇄', RESUME: '↗' };

const amount = value => Number(value || 0);
const date = value => value ? new Date(value).toLocaleDateString('vi-VN') : '—';
const dateTime = value => value ? new Date(value).toLocaleString('vi-VN') : '—';
const shortCode = id => `YC-${String(id || '').slice(0, 8).toUpperCase()}`;

export default function StudentRequestsWorkspace({ onError }) {
  const [items, setItems] = useState([]);
  const [enrollments, setEnrollments] = useState([]);
  const [credits, setCredits] = useState([]);
  const [resumeCourses, setResumeCourses] = useState([]);
  const [selectedEnrollmentId, setSelectedEnrollmentId] = useState('');
  const [selectedCreditId, setSelectedCreditId] = useState('');
  const [selectedCourseId, setSelectedCourseId] = useState('');
  const [transferClasses, setTransferClasses] = useState([]);
  const [transferLoading, setTransferLoading] = useState(false);
  const [transferClassId, setTransferClassId] = useState('');
  const [type, setType] = useState('CANCEL');
  const [requestReason, setRequestReason] = useState('');
  const [tab, setTab] = useState('all');
  const [historyType, setHistoryType] = useState('');
  const [query, setQuery] = useState('');
  const [details, setDetails] = useState(null);
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [message, setMessage] = useState('');

  const refresh = useCallback(async () => {
    const [requests, registrations, balances] = await Promise.all([
      api.studentRequests(), api.requestEnrollments(), api.retentionCredits(),
    ]);
    setItems(requests);
    setEnrollments(registrations);
    setCredits(balances);
  }, []);

  useEffect(() => {
    let active = true;
    Promise.all([api.studentRequests(), api.requestEnrollments(), api.retentionCredits()])
      .then(([requests, registrations, balances]) => {
        if (!active) return;
        setItems(requests); setEnrollments(registrations); setCredits(balances);
      })
      .catch(error => { if (active) onError(error); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [onError]);

  useEffect(() => {
    let active = true;
    setTransferClasses([]); setTransferClassId('');
    if (type !== 'TRANSFER' || !selectedEnrollmentId) { setTransferLoading(false); return () => { active = false; }; }
    setTransferLoading(true);
    api.studentTransferClasses(selectedEnrollmentId)
      .then(rows => { if (active) setTransferClasses(rows); })
      .catch(error => { if (active) onError(error); })
      .finally(() => { if (active) setTransferLoading(false); });
    return () => { active = false; };
  }, [type, selectedEnrollmentId, onError]);

  useEffect(() => {
    let active = true;
    setResumeCourses([]); setSelectedCourseId('');
    if (type !== 'RESUME' || !selectedCreditId) return () => { active = false; };
    api.resumeCourses(selectedCreditId)
      .then(rows => { if (active) setResumeCourses(rows); })
      .catch(error => { if (active) onError(error); });
    return () => { active = false; };
  }, [type, selectedCreditId, onError]);

  const pendingEnrollmentIds = useMemo(() => new Set(items.filter(row => row.status === 'PENDING').map(row => row.enrollmentId)), [items]);
  const availableCredits = credits.filter(row => ['AVAILABLE', 'PARTIAL'].includes(row.status) && amount(row.remainingValue) > 0);
  const selectedEnrollment = enrollments.find(row => row.id === selectedEnrollmentId);
  const selectedCredit = availableCredits.find(row => row.retentionId === selectedCreditId);
  const selectedCourse = resumeCourses.find(row => row.id === selectedCourseId);
  const eligibleEnrollments = enrollments.filter(row => {
    if (pendingEnrollmentIds.has(row.id)) return false;
    if (type === 'CANCEL') return Boolean(row.canCancelRequest ?? row.eligibleForCancel);
    if (type === 'HOLD') return Boolean(row.canHoldRequest ?? row.eligibleForHold);
    if (type === 'TRANSFER') return Boolean(row.canTransfer);
    return false;
  });
  const elapsed = Number(selectedEnrollment?.elapsedLessons || 0);
  const total = Number(selectedEnrollment?.totalLessons || 0);
  const remainingLessons = Math.max(0, total - elapsed);
  const projectedValue = amount(selectedEnrollment?.estimatedRequestValue);
  const offsetAmount = amount(selectedCourse?.offsetAmount);
  const amountDue = amount(selectedCourse?.amountDue);

  const filteredItems = items.filter(item => {
    if (tab === 'pending' && item.status !== 'PENDING') return false;
    if (tab === 'done' && item.status === 'PENDING') return false;
    if (historyType && item.kind !== historyType) return false;
    const haystack = [shortCode(item.id), item.id, item.courseName, item.targetCourseName, item.classCode, item.targetClassCode].join(' ').toLocaleLowerCase('vi');
    return haystack.includes(query.trim().toLocaleLowerCase('vi'));
  });
  const retainedTotal = availableCredits.reduce((sum, row) => sum + amount(row.remainingValue), 0);
  const counts = {
    pending: items.filter(row => row.status === 'PENDING').length,
    approved: items.filter(row => ['APPROVED', 'REFUNDED'].includes(row.status)).length,
    rejected: items.filter(row => row.status === 'REJECTED').length,
  };

  function chooseType(nextType) {
    setType(nextType); setRequestReason(''); setSelectedEnrollmentId(''); setSelectedCreditId('');
    setTransferClasses([]); setResumeCourses([]); setMessage('');
  }

  async function submit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    if (!form.reportValidity()) return;
    const formData = new FormData(form);
    const reason = String(formData.get('reason') || '').trim();
    if (!reason) return;
    let confirmation = '';
    let action;
    if (type === 'RESUME') {
      confirmation = `Gửi yêu cầu học trở lại khóa “${selectedCourse?.name}” và đối trừ ${money(offsetAmount)}?`;
      action = () => api.submitResumeRequest({ retentionId: selectedCreditId, courseId: selectedCourseId, reason });
    } else {
      const selectedClass = transferClasses.find(row => row.id === transferClassId);
      const preference = type === 'TRANSFER' && selectedClass
        ? `\nLớp mong muốn: ${selectedClass.classCode} (${selectedClass.starts}). Đào tạo xác nhận khi duyệt.` : '';
      const finalReason = preference
        ? `${reason.slice(0, Math.max(0, 1000 - preference.length)).trimEnd()}${preference}` : reason;
      confirmation = `Gửi yêu cầu ${requestTypeName[type]?.toLocaleLowerCase('vi')} cho ${selectedEnrollment?.courseName}?`;
      action = () => api.submitStudentRequest({ enrollmentId: selectedEnrollmentId, kind: type, reason: finalReason });
    }
    if (!window.confirm(confirmation)) return;
    setBusy(true); setMessage(''); onError(null);
    try {
      await action();
      form.reset(); setRequestReason('');
      setSelectedEnrollmentId(''); setSelectedCreditId(''); setSelectedCourseId('');
      setTransferClasses([]); setTransferClassId(''); setResumeCourses([]);
      setMessage('Đã gửi yêu cầu. Lịch sử vừa được cập nhật.');
      try { await refresh(); }
      catch (error) {
        setMessage('Yêu cầu đã được gửi, nhưng chưa tải lại được lịch sử. Thử nút Tải lại.');
        onError(error);
      }
    } catch (error) { onError(error); }
    finally { setBusy(false); }
  }

  async function reload() {
    setBusy(true); setMessage(''); onError(null);
    try { await refresh(); setMessage('Đã cập nhật thông tin mới nhất.'); }
    catch (error) { onError(error); }
    finally { setBusy(false); }
  }

  const emptyReason = type === 'CANCEL'
    ? 'Không có đăng ký đã thanh toán nào đủ điều kiện hủy. Yêu cầu đang chờ xử lý cũng không thể gửi trùng.'
    : type === 'HOLD'
      ? 'Không có khóa học đủ điều kiện bảo lưu. Điều kiện số buổi và học phí được kiểm tra theo quy chế hiện hành.'
      : 'Không có lớp hiện tại đủ điều kiện đổi sang lớp khác.';

  return <section className="panel requests-page requests-page--student requests-workspace">
    <header className="requests-page__header">
      <div><h1>Yêu cầu học vụ</h1><p>Theo dõi và gửi yêu cầu liên quan đến khóa học của bạn.</p></div>
      <button type="button" className="outline" disabled={busy || loading} onClick={reload}>↻ Tải lại</button>
    </header>
    {message && <StatusToast onClose={() => setMessage('')}>{message}</StatusToast>}

    <section className="request-stats" aria-label="Thống kê yêu cầu học vụ">
      <article><span aria-hidden="true">₫</span><small>Giá trị học phí bảo lưu</small><strong>{loading ? '—' : money(retainedTotal)}</strong></article>
      <article><span aria-hidden="true">◷</span><small>Yêu cầu chờ xử lý</small><strong>{loading ? '—' : counts.pending}</strong></article>
      <article><span aria-hidden="true">✓</span><small>Yêu cầu đã chấp thuận</small><strong>{loading ? '—' : counts.approved}</strong></article>
      <article><span aria-hidden="true">!</span><small>Yêu cầu đã từ chối</small><strong>{loading ? '—' : counts.rejected}</strong></article>
    </section>

    <details className="request-policy"><summary>Xem chính sách</summary>
      <p>Điều kiện hủy và bảo lưu được xác định theo học phí thực đóng, lịch học đã kết thúc và quy chế đang áp dụng. Bảo lưu không tự động hoàn tiền. Mỗi đăng ký chỉ tiếp nhận tối đa một yêu cầu đang chờ xử lý.</p>
      <p>Yêu cầu đổi lớp và học trở lại cần Đào tạo xác nhận lớp phù hợp, lịch học và chỗ trống. Phần học phí chênh lệch khi học lại được tính theo số dư bảo lưu và học phí khóa do hệ thống cung cấp.</p>
    </details>

    <section className="request-create" aria-labelledby="request-create-title">
      <div className="request-section-heading"><div><h2 id="request-create-title">Tạo yêu cầu</h2><p>Chọn một loại để xem biểu mẫu tương ứng.</p></div></div>
      <div className="request-type-cards" role="group" aria-label="Chọn loại yêu cầu">
        {requestTypes.map(item => <button key={item.id} type="button" className={`request-type-card${type === item.id ? ' is-selected' : ''}`}
          aria-pressed={type === item.id} onClick={() => chooseType(item.id)}>
          <span className="request-type-icon" aria-hidden="true">{item.icon}</span><strong>{item.title}</strong><small>{item.description}</small>
        </button>)}
      </div>

      <form key={type} className="request-create-form" onSubmit={submit}>
        {type !== 'RESUME' ? <>
          <h3>{requestTypeName[type]}</h3>
          <label>Khóa học hoặc lớp<select required name="enrollmentId" value={selectedEnrollmentId} onChange={event => setSelectedEnrollmentId(event.target.value)}>
            <option value="">Chọn đăng ký đủ điều kiện</option>
            {eligibleEnrollments.map(row => <option key={row.id} value={row.id}>{row.courseName} · {row.classCode || 'Chờ xếp lớp'}{pendingEnrollmentIds.has(row.id) ? ' · Đang chờ xử lý' : ''}</option>)}
          </select></label>
          {!eligibleEnrollments.length && <p className="request-empty-state">{loading ? 'Đang tải các đăng ký đủ điều kiện…' : emptyReason}</p>}

          {selectedEnrollment && type !== 'TRANSFER' && <div className="request-preview-grid" aria-live="polite">
            <div><small>Học phí thực đóng</small><strong>{money(selectedEnrollment.paidAmount)}</strong></div>
            <div><small>Tổng số buổi</small><strong>{selectedEnrollment.awaitingClass ? 'Chưa xếp lớp' : total}</strong></div>
            <div><small>Đã kết thúc</small><strong>{selectedEnrollment.awaitingClass ? '—' : elapsed}</strong></div>
            <div><small>{type === 'CANCEL' ? 'Hoàn dự kiến' : 'Buổi còn lại / bảo lưu dự kiến'}</small><strong>{selectedEnrollment.awaitingClass ? money(projectedValue) : `${remainingLessons} buổi · ${money(projectedValue)}`}</strong></div>
          </div>}

          {type === 'TRANSFER' && selectedEnrollment && <>
            <div className="request-current-class"><span>Lớp hiện tại</span><strong>{selectedEnrollment.classCode}</strong></div>
            <label>Lớp mong muốn<select required value={transferClassId} onChange={event => setTransferClassId(event.target.value)}>
              <option value="">Chọn lớp phù hợp còn chỗ</option>
              {transferClasses.map(row => <option key={row.id} value={row.id}>{row.classCode} · {date(row.starts)} · {row.shifts || 'Ca chưa xác định'} · {row.studyDays || 'Lịch chưa xác định'} · Còn {row.remaining} chỗ</option>)}
            </select></label>
            {transferClasses.length === 0 && <p className="request-empty-state">{transferLoading ? 'Đang tải lớp phù hợp…' : 'Chưa có lớp phù hợp còn chỗ. Đào tạo có thể kiểm tra thêm khi tiếp nhận.'}</p>}
            {transferClasses.find(row => row.id === transferClassId) && <div className="request-current-class"><span>Ca · ngày học · chỗ trống</span><strong>{transferClasses.find(row => row.id === transferClassId).shifts || 'Chưa xác định'} · {transferClasses.find(row => row.id === transferClassId).studyDays || 'Lịch chưa xác định'} · {transferClasses.find(row => row.id === transferClassId).remaining} chỗ</strong></div>}
          </>}
          <label>{type === 'TRANSFER' ? 'Lý do đổi lớp' : 'Lý do'}<textarea required name="reason" maxLength={1000} value={requestReason} onChange={event => setRequestReason(event.target.value)} /></label>
          <button type="submit" disabled={busy || loading || !requestReason.trim() || !selectedEnrollmentId || (type === 'TRANSFER' && !transferClassId)}>{busy ? 'Đang gửi…' : 'Gửi yêu cầu'}</button>
        </> : <>
          <h3>Học trở lại</h3>
          {!availableCredits.length && <p className="request-empty-state">{loading ? 'Đang tải giá trị bảo lưu…' : 'Bạn chưa có khoản bảo lưu còn hiệu lực để đăng ký học trở lại.'}</p>}
          <label>Khoản bảo lưu<select required value={selectedCreditId} onChange={event => setSelectedCreditId(event.target.value)} disabled={!availableCredits.length}>
            <option value="">Chọn khoản bảo lưu</option>
            {availableCredits.map(row => <option key={row.retentionId} value={row.retentionId}>{row.courseName} · còn {money(row.remainingValue)} · hết hạn {date(row.expiresAt)}</option>)}
          </select></label>
          {selectedCredit && <div className="request-current-class"><span>Giá trị còn lại</span><strong>{money(selectedCredit.remainingValue)} · hết hạn {date(selectedCredit.expiresAt)}</strong></div>}
          <label>Khóa học muốn học<select required value={selectedCourseId} onChange={event => setSelectedCourseId(event.target.value)} disabled={!selectedCreditId}>
            <option value="">{selectedCreditId ? 'Chọn khóa học' : 'Chọn khoản bảo lưu trước'}</option>
            {resumeCourses.map(row => <option key={row.id} value={row.id}>{row.name} · học phí {money(row.tuitionAmount)}</option>)}
          </select></label>
          {selectedCourse && <div className="request-preview-grid request-preview-grid--three">
            <div><small>Học phí khóa mới</small><strong>{money(selectedCourse.tuitionAmount)}</strong></div>
            <div><small>Được đối trừ</small><strong>{money(offsetAmount)}</strong></div>
            <div><small>Cần đóng thêm</small><strong>{money(amountDue)}</strong></div>
          </div>}
          <p className="request-form-note">Đào tạo sẽ chọn lớp phù hợp trong khóa học sau khi xét duyệt yêu cầu.</p>
          <label>Lý do / ghi chú<textarea required name="reason" maxLength={1000} value={requestReason} onChange={event => setRequestReason(event.target.value)} /></label>
          <button type="submit" disabled={busy || loading || !requestReason.trim() || !selectedCreditId || !selectedCourseId}>{busy ? 'Đang gửi…' : 'Gửi yêu cầu học trở lại'}</button>
        </>}
      </form>
    </section>

    <section className="request-history request-history--student" aria-labelledby="request-history-title">
      <div className="request-section-heading"><div><h2 id="request-history-title">Lịch sử yêu cầu</h2><p>{filteredItems.length} yêu cầu</p></div></div>
      <div className="request-history-controls">
        <div className="request-history-tabs" role="tablist" aria-label="Lọc trạng thái yêu cầu">
          {[[ 'all', 'Tất cả' ], [ 'pending', 'Chờ xử lý' ], [ 'done', 'Đã xử lý' ]].map(([value, label]) =>
            <button type="button" key={value} role="tab" aria-selected={tab === value} className={tab === value ? 'is-active' : ''} onClick={() => setTab(value)}>{label}</button>)}
        </div>
        <label>Loại yêu cầu<select value={historyType} onChange={event => setHistoryType(event.target.value)}>
          <option value="">Tất cả loại</option>{requestTypes.map(row => <option key={row.id} value={row.id}>{row.title}</option>)}
        </select></label>
        <label className="request-history-search">Tìm theo mã, khóa hoặc lớp<input value={query} onChange={event => setQuery(event.target.value)} placeholder="Ví dụ: YC-1234, TOEIC, lớp A01" /></label>
      </div>
      {loading ? <p className="request-empty-state">Đang tải lịch sử yêu cầu…</p> : filteredItems.length ? <div className="request-history-list">
        {filteredItems.map(row => <article className="request-history-card" key={row.id}>
          <div className="request-history-card__top"><span className={`request-kind-mark request-kind-mark--${row.kind}`} aria-hidden="true">{typeIcons[row.kind] || '•'}</span>
            <div><small>Mã yêu cầu</small><strong>{shortCode(row.id)}</strong></div><span className={`request-status request-status--${String(row.status).toLowerCase()}`}>{statusName[row.status] || row.status}</span></div>
          <div className="request-history-card__body">
            <div><small>Loại yêu cầu</small><strong>{requestTypeName[row.kind] || row.kind}</strong></div>
            <div><small>Khóa / lớp</small><strong>{row.kind === 'RESUME' ? `${row.courseName || '—'} → ${row.targetCourseName || 'Đang chờ xếp lớp'}` : `${row.classCode || row.courseName || '—'}${row.targetClassCode ? ` → ${row.targetClassCode}` : ''}`}</strong></div>
            <div><small>Ngày gửi</small><strong>{dateTime(row.createdAt)}</strong></div>
            <div><small>{row.kind === 'RESUME' ? 'Đã đối trừ' : 'Hoàn / bảo lưu'}</small><strong>{row.remainingValue != null ? money(row.remainingValue) : row.retainedUsed != null ? money(row.retainedUsed) : '—'}</strong></div>
          </div>
          {row.status === 'REJECTED' && row.reviewNote && <p className="request-rejection-note"><strong>Lý do từ chối:</strong> {row.reviewNote}</p>}
          <button type="button" className="outline" onClick={() => setDetails(row)}>Xem chi tiết</button>
        </article>)}
      </div> : <div className="request-empty-state request-empty-state--large"><span aria-hidden="true">▤</span><strong>Chưa có yêu cầu phù hợp</strong><p>{query || historyType || tab !== 'all' ? 'Thử đổi bộ lọc hoặc từ khóa tìm kiếm.' : 'Các yêu cầu bạn gửi sẽ xuất hiện tại đây.'}</p></div>}
    </section>
    {details && <ActionDialog title={`Chi tiết ${shortCode(details.id)}`} onClose={() => setDetails(null)}>
      <dl className="request-detail-grid">
        <div><dt>Loại yêu cầu</dt><dd>{requestTypeName[details.kind] || details.kind}</dd></div>
        <div><dt>Trạng thái</dt><dd>{statusName[details.status] || details.status}</dd></div>
        <div><dt>Ngày gửi</dt><dd>{dateTime(details.createdAt)}</dd></div>
        <div><dt>Khóa / lớp</dt><dd>{details.kind === 'RESUME' ? `${details.courseName || '—'} → ${details.targetCourseName || 'Đang chờ xếp lớp'}` : `${details.classCode || details.courseName || '—'}${details.targetClassCode ? ` → ${details.targetClassCode}` : ''}`}</dd></div>
        <div><dt>{details.kind === 'RESUME' ? 'Giá trị đã đối trừ' : 'Giá trị hoàn / bảo lưu'}</dt><dd>{details.remainingValue != null ? money(details.remainingValue) : details.retainedUsed != null ? money(details.retainedUsed) : 'Chưa có kết quả duyệt'}</dd></div>
        {details.paidAmount != null && <div><dt>Học phí thực đóng</dt><dd>{money(details.paidAmount)}</dd></div>}
        <div className="request-detail-grid__wide"><dt>Lý do đã gửi</dt><dd>{details.reason || '—'}</dd></div>
        {details.reviewNote && <div className="request-detail-grid__wide"><dt>{details.status === 'REJECTED' ? 'Lý do từ chối' : 'Ghi chú xử lý'}</dt><dd>{details.reviewNote}</dd></div>}
      </dl>
    </ActionDialog>}
  </section>;
}
