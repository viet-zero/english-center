import studyShifts from '../../../src/main/resources/study-shifts.json';
import { scheduleGroups } from '../services/studySchedule.js';
import React, { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import SearchableSelect from '../components/SearchableSelect.jsx';
import CourseCover from '../components/CourseCover.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import StatusToast from '../components/StatusToast.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import CounterCheckoutDialog from '../components/CounterCheckoutDialog.jsx';
import PaymentCountdown from '../components/PaymentCountdown.jsx';
import useRegistrationSchedule from '../hooks/useRegistrationSchedule.js';
import RegistrationScheduleNotice from '../components/RegistrationScheduleNotice.jsx';
import NumericInput from '../components/NumericInput.jsx';
import { entranceRule, validEntranceScore } from '../services/scoreRules.js';

const isPaid = status => ['PAID_PENDING_ASSIGNMENT', 'ENROLLED'].includes(status);
const hasSubmittedPayment = order => order.status === 'REVIEW' ||
  (order.status === 'PENDING' && (order.transferReported || order.provider === 'COUNTER'));

async function submittedCourseIds(status, signal) {
  const ids = new Set();
  for (let page = 1; ; page++) {
    const result = await api.browseOrders({ status, page }, signal);
    for (const order of result.items) {
      if (hasSubmittedPayment(order)) ids.add(order.courseId);
    }
    if (result.page !== page || page * 20 >= result.total) return [...ids];
  }
}

export default function CoursesPage({ openedOrder, initialCourse, onInvoice, onViewPayments, onError }) {
  const [courses, setCourses] = useState([]);
  const [registered, setRegistered] = useState([]);
  const [submitted, setSubmitted] = useState([]);
  const [catalogLoadError, setCatalogLoadError] = useState('');
  const [registrationReady, setRegistrationReady] = useState(false);
  const visibleCourses = courses.filter(item => item.status === 'ACTIVE' && item.catalogListed !== false
    && !registered.includes(item.id));
  const [courseId, setCourseId] = useState(initialCourse ?? '');
  const [couponCode, setCouponCode] = useState('');
  const [couponOptions, setCouponOptions] = useState([]);
  const [couponLoading, setCouponLoading] = useState(false);
  const [preferredShift, setPreferredShift] = useState('');
  const [preferredSchedule, setPreferredSchedule] = useState('');
  const [entranceScore, setEntranceScore] = useState('');
  const [entranceInvalid, setEntranceInvalid] = useState(false);
  const preferredDays = scheduleGroups.find(group => group.id === preferredSchedule)?.days ?? [];
  const [coursePage, setCoursePage] = useState(1);
  const pageCount = Math.max(1, Math.ceil(visibleCourses.length / 20));
  const currentPage = Math.min(coursePage, pageCount);
  const selectedCourse = visibleCourses.find(course => course.id === courseId);
  const entryRule = entranceRule(selectedCourse?.gradingModel);
  const entryRequired = Number(selectedCourse?.entryScore ?? 0) > 0;
  const entryValid = !entranceInvalid && (entranceScore === '' ? !entryRequired
    : validEntranceScore(entranceScore, selectedCourse?.gradingModel)
      && Number(entranceScore) >= Number(selectedCourse?.entryScore ?? 0));
  const requestedEntranceScore = entranceScore === '' ? null : Number(entranceScore);
  const selectedCoursePending = Boolean(selectedCourse && submitted.includes(selectedCourse.id));
  const registrationBlockReason = !selectedCourse ? '' : selectedCoursePending
    ? 'Khóa học này đã có đơn chờ xử lý. Xem lịch sử thanh toán để theo dõi, không cần tạo đơn mới.'
    : !(Number(selectedCourse.tuition) > 0)
      ? 'Khóa học chưa công bố học phí. Bạn có thể xem thông tin và đăng ký sau khi Đào tạo cập nhật.' : '';
  const canRegisterSelected = Boolean(selectedCourse && registrationReady && !registrationBlockReason);
  const registrationSchedule = useRegistrationSchedule({ courseId, shift: preferredShift, days: preferredDays,
    enabled: canRegisterSelected, onError });
  const courseAvailability = course => submitted.includes(course.id) ? 'Đã có đơn chờ xử lý'
    : course.id === courseId && registrationSchedule.checking ? 'Đang kiểm tra lịch học'
    : course.id === courseId && registrationSchedule.conflicts.length ? 'Trùng lịch đã chọn'
    : course.id === courseId && registrationSchedule.error ? 'Chưa kiểm tra được lịch học'
    : Number(course.tuition) > 0 ? 'Có thể đăng ký' : 'Chưa công bố học phí';
  const selectedCoupon = couponOptions.find(option => option.code === couponCode);
  const dueAfterDiscount = selectedCourse
    ? Math.max(0, Number(selectedCourse.tuition) - Number(selectedCoupon?.discountAmount ?? 0)) : 0;
  const [order, setOrder] = useState(null);
  const [paymentOpen, setPaymentOpen] = useState(false);
  const [deadline, setDeadline] = useState(null);
  const [counterDraft, setCounterDraft] = useState(null);
  const [orderNotice, setOrderNotice] = useState('');
  const [qrFailed, setQrFailed] = useState(false);
  const [checkedOrderCode, setCheckedOrderCode] = useState(null);
  const [paymentError, setPaymentError] = useState('');
  const unconfirmed = order?.status === 'PENDING' && !order.transferReported;
  const showQr = unconfirmed && !order.expired && Boolean(order.qrUrl);
  const draftCode = paymentOpen && deadline !== null && unconfirmed ? order.orderCode : null;
  const abandonableOrder = useRef(null);
  const mounted = useRef(false);
  const [paymentNotice, setPaymentNotice] = useState(null);
  const checkedOrder = order?.orderCode === checkedOrderCode && !isPaid(order.status) ? order : null;
  const updateCheckout = useCallback(result => {
    setOrder(previous => {
      if (previous?.orderCode !== result.orderCode || isPaid(previous.status)) return previous;
      if (result.status === 'PENDING' &&
          (previous.status !== 'PENDING' || (previous.transferReported && !result.transferReported))) return previous;
      return result;
    });
  }, []);

  const openPayment = useCallback(checkout => {
    if (!mounted.current) {
      if (checkout.remainingMillis != null) api.abandonCheckout(checkout.orderCode).catch(() => {});
      return;
    }
    if (checkout.remainingMillis != null) abandonableOrder.current = checkout.orderCode;
    setOrder(checkout);
    setDeadline(checkout.remainingMillis == null ? null : Date.now() + Math.max(0, checkout.remainingMillis));
    setCheckedOrderCode(null);
    setOrderNotice('');
    setPaymentOpen(true);
  }, []);

  useLayoutEffect(() => {
    abandonableOrder.current = draftCode;
  }, [draftCode]);
  useLayoutEffect(() => {
    mounted.current = true;
    function abandon() {
      const code = abandonableOrder.current;
      abandonableOrder.current = null;
      if (code !== null) api.abandonCheckout(code).catch(() => {});
    }
    window.addEventListener('pagehide', abandon);
    return () => {
      mounted.current = false;
      window.removeEventListener('pagehide', abandon);
      abandon();
    };
  }, []);

  useEffect(() => setQrFailed(false), [order?.qrUrl, order?.orderCode]);
  useEffect(() => {
    if (!isPaid(order?.status)) return;
    setPaymentOpen(false);
    if (courseId) setRegistered(previous => previous.includes(courseId) ? previous : [...previous, courseId]);
    api.registeredCourses().then(setRegistered).catch(onError);
    const key = 'english-center.payment-notice.' + order.orderCode;
    if (sessionStorage.getItem(key)) return;
    sessionStorage.setItem(key, '1');
    setPaymentNotice(order);
  }, [order, courseId, onError]);
  useEffect(() => {
    if (!paymentOpen || order?.status !== 'CANCELLED') return;
    setPaymentOpen(false);
    setCheckedOrderCode(null);
    setOrderNotice(order.expired ? 'Đơn đã tự hủy sau 5 phút.' : 'Đơn thanh toán đã hủy.');
  }, [paymentOpen, order?.status, order?.expired]);
  useEffect(() => {
    if (!['PENDING', 'REVIEW'].includes(order?.status)) return;
    let active = true;
    let checking = false;
    const timer = setInterval(() => {
      if (checking) return;
      checking = true;
      api.checkoutStatus(order.orderCode).then(result => {
        if (active) updateCheckout(result);
      }).catch(() => {}).finally(() => { checking = false; });
    }, 3000);
    return () => { active = false; clearInterval(timer); };
  }, [order?.orderCode, order?.status, updateCheckout]);

  useEffect(() => {
    const code = openedOrder;
    if (!code) return;
    let active = true;
    api.checkoutStatus(code).then(result => {
      if (active && ['PENDING', 'REVIEW'].includes(result.status)) {
        openPayment(result);
      }
    }).catch(error => { if (active && openedOrder) onError(error); });
    return () => { active = false; };
  }, [openedOrder, onError, openPayment]);
  const [busy, setBusy] = useState(true);

  const refreshCatalog = useCallback(async () => {
    setBusy(true);
    setCatalogLoadError('');
    const controller = new AbortController();
    const results = await Promise.allSettled([
      api.courses(), api.registeredCourses(),
      submittedCourseIds('PENDING', controller.signal), submittedCourseIds('REVIEW', controller.signal),
    ]);
    controller.abort();
    const errors = [];
    const [courseResult, registeredResult, pendingResult, reviewResult] = results;
    if (courseResult.status === 'fulfilled') setCourses(courseResult.value);
    else errors.push({ label: 'danh sách khóa học', error: courseResult.reason });
    if (registeredResult.status === 'fulfilled') setRegistered(registeredResult.value);
    else errors.push({ label: 'khóa học đã đăng ký', error: registeredResult.reason });
    const pending = pendingResult.status === 'fulfilled' ? pendingResult.value : [];
    const review = reviewResult.status === 'fulfilled' ? reviewResult.value : [];
    setSubmitted([...pending, ...review]);
    if (pendingResult.status === 'rejected') errors.push({ label: 'đơn đang chờ thanh toán', error: pendingResult.reason });
    if (reviewResult.status === 'rejected') errors.push({ label: 'đơn chờ xác nhận', error: reviewResult.reason });
    setRegistrationReady(errors.length === 0);
    if (errors.length) {
      const details = errors.map(({ label, error }) => `${label}${error?.status ? ` (HTTP ${error.status})` : ''}`);
      setCatalogLoadError(`Không tải được ${details.join('; ')}. Hãy thử tải lại.`);
    }
    setBusy(false);
  }, []);

  useEffect(() => { refreshCatalog(); }, [refreshCatalog]);

  useEffect(() => {
    if (!courseId || !selectedCourse || !canRegisterSelected) {
      setCouponOptions([]);
      setCouponCode('');
      setCouponLoading(false);
      return;
    }
    const controller = new AbortController();
    setCouponLoading(true);
    api.enrollmentCoupons(courseId, controller.signal).then(items => {
      if (!controller.signal.aborted) {
        setCouponOptions(items);
        setCouponCode(current => items.some(item => item.code === current) ? current : '');
      }
    }).catch(error => { if (!controller.signal.aborted) onError(error); })
      .finally(() => { if (!controller.signal.aborted) setCouponLoading(false); });
    return () => controller.abort();
  }, [courseId, selectedCourse?.id, canRegisterSelected, onError]);

  async function load(loader) {
    setBusy(true);
    onError(null);
    setPaymentError('');
    try {
      await loader();
    } catch (error) {
      if ((paymentOpen || counterDraft) && error.status !== 401) setPaymentError(error.message);
      else onError(error);
    } finally {
      setBusy(false);
    }
  }

  function chooseCourse(value) {
    setCourseId(value);
    setCouponCode('');
    setPreferredShift('');
    setPreferredSchedule('');
    setEntranceScore('');
    setEntranceInvalid(false);
    setOrder(null);
    setPaymentOpen(false);
    setCheckedOrderCode(null);
    setOrderNotice('');
  }

  async function proceedWithRegistration(method) {
    if (method === 'counter') {
      prepareCounterInvoice();
      return;
    }
    const checkout = await api.openCourseCheckout(courseId, couponCode, preferredShift, preferredDays, requestedEntranceScore);
    if (hasSubmittedPayment(checkout)) setSubmitted(previous => [...previous, courseId]);
    openPayment(checkout);
  }

  function beginRegistration(method) {
    if (!canRegisterSelected || !entryValid || registrationSchedule.blocked) return;
    load(async () => {
      const check = await api.courseScheduleCheck(courseId, preferredShift, preferredDays);
      registrationSchedule.update(check);
      if (!check.conflicts.length) await proceedWithRegistration(method);
    });
  }

  function closePayment({ cancel = false, expired = false } = {}) {
    setPaymentOpen(false);
    if (!unconfirmed || (draftCode === null && !cancel)) return;
    const code = order.orderCode;
    abandonableOrder.current = null;
    load(async () => {
      try {
        const closed = await api.cancelCheckout(code);
        updateCheckout(closed);
        if (closed.status === 'CANCELLED') setOrderNotice(expired || closed.expired ?
          'Đơn đã tự hủy sau 5 phút.' : 'Đơn thanh toán đã hủy.');
        else if (!isPaid(closed.status)) setCheckedOrderCode(code);
      } catch (error) {
        if (deadline == null || error.status === 401) onError(error);
        else setOrderNotice('Chưa gửi được yêu cầu hủy. Đơn sẽ tự hết hạn sau 5 phút kể từ khi tạo.');
      }
    });
  }

  function confirmPayment() {
    load(async () => {
      const current = await api.reportTransfer(order.orderCode);
      updateCheckout(current);
      if (isPaid(current.status)) { window.dispatchEvent(new Event('work-queue-refresh')); return; }
      if (current.status === 'CANCELLED') return;
      if (courseId && hasSubmittedPayment(current)) setSubmitted(previous => [...previous, courseId]);
      setCheckedOrderCode(current.orderCode);
      setPaymentOpen(false);
    });
  }

  function prepareCounterInvoice() {
    setPaymentError('');
    setOrderNotice('');
    setCounterDraft({ courseId, preferredShift, preferredDays, entranceScore: requestedEntranceScore, courseName: selectedCourse.name,
      tuition: selectedCourse.tuition, discount: selectedCoupon?.discountAmount ?? 0, couponCode,
      amount: dueAfterDiscount });
  }

  function requestCounterInvoice() {
    load(async () => {
      const checkout = await api.openCourseCounter(counterDraft.courseId, counterDraft.preferredShift, counterDraft.preferredDays, counterDraft.couponCode, counterDraft.entranceScore);
      setSubmitted(previous => previous.includes(counterDraft.courseId) ? previous : [...previous, counterDraft.courseId]);
      setCounterDraft(null);
      openPayment(checkout);
    });
  }

  return <section className="panel">
    {orderNotice && <StatusToast onClose={() => setOrderNotice('')}>{orderNotice}</StatusToast>}
    {checkedOrder && !paymentOpen && <StatusToast centered onClose={() => setCheckedOrderCode(null)}>
      <strong>{isPaid(checkedOrder.status) ? 'Đã ghi nhận thanh toán'
        : checkedOrder.transferReported ? 'Chưa ghi nhận thanh toán' : 'Kết quả kiểm tra thanh toán'}</strong>
      <p>Đơn <code>{checkedOrder.displayOrderCode ?? checkedOrder.orderCode}</code> · {money(checkedOrder.amount)}</p>
      {checkedOrder.status === 'PENDING' ? <p>Mở lại đơn và bấm “Đã thanh toán” sau khi hoàn tất chuyển khoản. Không chuyển tiền lần nữa cho cùng khoản đã thanh toán.</p>
        : <StatusBadge status={checkedOrder.status} />}
    </StatusToast>}
    {paymentNotice && <StatusToast centered onClose={() => setPaymentNotice(null)}>
      <strong>Thanh toán thành công</strong>
      <p>Số tiền {money(paymentNotice.amount)} · <code>{paymentNotice.invoiceCode?.replace(/^HD-?/, 'HD-') ?? 'Chưa cấp hóa đơn'}</code>.</p>
      <p>{paymentNotice.status === 'ENROLLED' ? 'Bạn đã được xếp lớp.' : 'Đăng ký đang chờ Đào tạo xếp lớp.'}</p>
    </StatusToast>}
    <h1>Đăng ký khóa học</h1>
    {catalogLoadError && <div className="notice" role="alert"><p>{catalogLoadError}</p>
      <button type="button" disabled={busy} onClick={refreshCatalog}>{busy ? 'Đang tải…' : 'Thử tải lại'}</button></div>}
    <div className="registration-picker"><SearchableSelect label="Khóa học" value={courseId} placeholder="Gõ tên hoặc mã khóa" disabled={busy || !registrationReady}
      onChange={chooseCourse} options={visibleCourses.map(course => ({
        value: course.id, search: course.id,
        label: (/^[A-Z]+-\d+$/.test(course.id) ? course.id + ' · ' : '') + course.name + ' · ' + courseAvailability(course),
      }))} /></div>
    {!selectedCourse && !busy && <section className="detail-section">
      {!catalogLoadError && visibleCourses.length > 0 && <p>Có {visibleCourses.length} khóa học chưa đăng ký. Chọn khóa để xem thông tin và trạng thái.</p>}
      {visibleCourses.length === 0 ? catalogLoadError ? null : <p>Không có khóa học mới để đăng ký.</p> : <div className="course-gallery registration-gallery">
        {visibleCourses.slice((currentPage - 1) * 20, currentPage * 20).map(item => <article className="course-tile registration-card" key={item.id}>
          <CourseCover src={item.imageUrl} />
          <div className="course-tile-body">
            <h2><button type="button" className="registration-card-link" onClick={() => chooseCourse(item.id)}>{item.name}</button></h2>
            {item.description && <p>{item.description}</p>}
            <strong>{Number(item.tuition) > 0 ? money(item.tuition) : 'Chưa công bố học phí'}</strong>
            {(submitted.includes(item.id) || Number(item.tuition) > 0) && <span className="registration-availability">{courseAvailability(item)}</span>}
          </div>
        </article>)}
      </div>}
      {visibleCourses.length > 20 && <div className="action-row pager">
        <button className="secondary" disabled={currentPage === 1} onClick={() => setCoursePage(currentPage - 1)}>Trang trước</button>
        <span>Trang {currentPage}/{pageCount}</span>
        <button className="secondary" disabled={currentPage >= pageCount}
          onClick={() => setCoursePage(currentPage + 1)}>Trang sau</button>
      </div>}
    </section>}
    {selectedCourse && <section className="registration-selection" aria-label="Khóa học đang xem">
      <CourseCover src={selectedCourse.imageUrl} />
      <div><h2>{selectedCourse.name}</h2><p>{courseAvailability(selectedCourse)}</p></div>
      <button type="button" className="outline" disabled={busy} onClick={() => chooseCourse('')}>Chọn khóa khác</button>
      {registrationBlockReason && <div className="registration-blocked" role="status">
        <p>{registrationBlockReason}</p>
        {selectedCourse.description && <p>{selectedCourse.description}</p>}
        {selectedCoursePending && onViewPayments && <button type="button" className="outline" onClick={onViewPayments}>Xem lịch sử thanh toán</button>}
      </div>}
    </section>}
    {selectedCourse && !registrationBlockReason && <div className="registration-options">
    {selectedCourse?.description && <p>{selectedCourse.description}</p>}
    {selectedCourse && <p>{selectedCourse.tuition == null ? 'Đào tạo chưa thiết lập học phí.' :
      'Học phí trọn khóa ' + money(selectedCourse.tuition)}</p>}
    {selectedCourse && selectedCoupon && <p>{selectedCoupon.name} · Mã {selectedCoupon.code}: giảm {money(selectedCoupon.discountAmount)} · Còn phải trả {money(dueAfterDiscount)}</p>}
    <label>Điểm đầu vào{entryRequired ? ` (yêu cầu từ ${selectedCourse.entryScore}/${entryRule.max})` : ` (không bắt buộc, thang ${entryRule.max})`}
      <NumericInput key={selectedCourse.id} required={entryRequired} disabled={busy} min={entryRule.min} max={entryRule.max}
        step={entryRule.step} value={entranceScore} onValidityChange={valid => setEntranceInvalid(!valid)}
        onChange={event => setEntranceScore(event.target.value)} />
      <small>Nhập kết quả kiểm tra đầu vào: {entryRule.min}–{entryRule.max}, bước {String(entryRule.step).replace('.', ',')}.</small>
    </label>
    {entryRequired && entranceScore === '' && <small role="status">Cần nhập điểm đầu vào để đăng ký khóa học này.</small>}
    {entranceScore !== '' && !entryValid && <p role="alert">Điểm phải đúng thang điểm và đạt mức đầu vào của khóa học.</p>}
    {selectedCourse && <label>Ca học mong muốn<select required disabled={busy} value={preferredShift} onChange={event => setPreferredShift(event.target.value)}>
      <option value="">Chọn ca học</option>{Object.entries(studyShifts).map(([code, shift]) => <option key={code} value={code}>{shift.label}</option>)}
    </select></label>}
    {selectedCourse && <label>Mã giảm giá (không bắt buộc)
      <select value={couponCode} disabled={busy || couponLoading} onChange={event => setCouponCode(event.target.value)}>
        <option value="">Không áp dụng mã giảm giá</option>
        {couponOptions.map(option => <option key={option.code} value={option.code}>
          {option.name} · {option.code} · giảm {money(option.discountAmount)}
        </option>)}
      </select>
      <small>{couponLoading ? 'Đang tải mã còn hiệu lực…' :
        couponOptions.length ? 'Chỉ hiện mã còn hạn, áp dụng cho khóa này và học viên chưa dùng.' : 'Hiện không có mã giảm giá phù hợp.'}</small>
    </label>}
    {selectedCourse && <fieldset className="detail-section"><legend>Lịch học mong muốn</legend>
      <div className="student-schedules">
      {scheduleGroups.map(group => <label className="schedule-radio" key={group.id}>
        <input type="radio" name="preferredSchedule" disabled={busy} value={group.id} checked={preferredSchedule === group.id}
          onChange={() => setPreferredSchedule(group.id)} />{group.label}
      </label>)}
      </div>
    </fieldset>}
    <RegistrationScheduleNotice schedule={registrationSchedule} busy={busy}
      onChooseAnother={() => { setPreferredShift(''); setPreferredSchedule(''); }}
      onRegisterLater={() => chooseCourse('')} />
    {selectedCourse && (!preferredShift || !preferredSchedule) && <small>Chọn { [!preferredShift && 'ca học', !preferredSchedule && 'lịch học'].filter(Boolean).join(' và ') } để thanh toán.</small>}
    {selectedCourse && <div className="action-row detail-section">
      <button disabled={busy || !canRegisterSelected || !entryValid || !preferredShift || !preferredSchedule || registrationSchedule.blocked} onClick={() => beginRegistration('online')}>Thanh toán học phí</button>
      <button className="outline" disabled={busy || !canRegisterSelected || !entryValid || !preferredShift || !preferredSchedule || registrationSchedule.blocked}
        onClick={() => beginRegistration('counter')}>Đã thanh toán tại quầy</button>
    </div>}
    </div>}
    {counterDraft && <CounterCheckoutDialog draft={counterDraft} busy={busy} error={paymentError}
      onConfirm={requestCounterInvoice} onClose={() => {
        setCounterDraft(null);
        setOrderNotice('Đã hủy yêu cầu thu tại quầy.');
      }} />}
    {paymentOpen && order && !isPaid(order.status) && <ActionDialog title={order.cashReported ? 'Học phí tại quầy' : 'Thanh toán học phí'} busy={busy}
      className={showQr ? 'qr-payment-dialog' : ''} onClose={() => closePayment()}>
    {showQr ? <div className="qr-payment">
      {qrFailed ? <div role="status">Chưa tải được ảnh QR.
        <button type="button" className="secondary" onClick={() => setQrFailed(false)}>Tải lại QR</button>
      </div> : <img src={order.qrUrl}
        alt="Mã QR chuyển khoản học phí"
        referrerPolicy="no-referrer" onError={() => setQrFailed(true)} />}
      <div className="qr-payment-details">
        <StatusBadge status="CHECKOUT_OPEN" />
        <strong className="qr-payment-amount">{money(order.amount)}</strong>
        <>
          <small>Tài khoản nhận · <strong>{order.receivingAccount}</strong></small>
          <label>Nội dung chuyển khoản<input value={order.paymentCode} readOnly onFocus={event => event.currentTarget.select()} /></label>
          <p>Giữ nguyên số tiền và nội dung khi chuyển khoản.</p>
        </>
        {deadline !== null && <PaymentCountdown deadline={deadline} busy={busy} onExpire={() => closePayment({ expired: true })} />}
        <div className="action-row">
          <button type="button" disabled={busy} onClick={confirmPayment}>Đã thanh toán</button>
          <button type="button" className="outline" disabled={busy} onClick={() => closePayment({ cancel: true })}>Hủy đơn</button>
        </div>
        {paymentError && <p role="alert">{paymentError}</p>}
      </div>
    </div> : order.cashReported && order.status === 'PENDING' ? <div aria-live="polite"><h3>Đã đóng học phí tại quầy</h3><p>Số tiền đã báo đóng <strong>{money(order.amount)}</strong></p>{order.invoiceCode && <small>Mã hóa đơn {order.invoiceCode.replace(/^HD-?/, 'HD-')}</small>}</div> : <div aria-live="polite">
      {paymentError && <p role="alert" className="notice">{paymentError}</p>}
      <h3>{order.provider === 'COUNTER' ? 'Đơn thu tại quầy' : order.qrUrl ? 'Đơn SePay' :
        order.provider === 'SEPAY' && order.amount > 0 ? 'Đơn chuyển khoản' : 'Đơn học phí'} <code>{order.displayOrderCode ?? order.orderCode}</code></h3>
      <StatusBadge status={order.status !== 'PENDING' ? order.status :
        order.transferReported ? 'TRANSFER_REPORTED' : order.provider === 'COUNTER' ? 'COUNTER_COLLECTION' : 'CHECKOUT_OPEN'} />
      <p>Học phí gốc {money(order.tuitionAmount ?? order.amount)} · Giảm {money(order.discountAmount ?? 0)}</p>
      {Number(order.retentionCreditApplied ?? 0) > 0 && <p>Đối trừ bảo lưu {money(order.retentionCreditApplied)}</p>}
      {order.couponCode && <p>Mã áp dụng <strong>{order.couponCode}</strong></p>}
      <p>{unconfirmed ? 'Cần thanh toán' : 'Giá trị đơn'} <strong>{money(order.amount)}</strong></p>
      {order.transferReported && order.status === 'PENDING' && <button type="button" disabled={busy} onClick={confirmPayment}>Đã thanh toán</button>}
      {unconfirmed && order.expired && <p>Mã đã hết hạn. Chọn lại lớp để tạo mã mới hoặc hủy đơn.</p>}
      {unconfirmed && deadline !== null && <PaymentCountdown deadline={deadline} busy={busy}
        onExpire={() => closePayment({ expired: true })} />}
      {unconfirmed && order.provider !== 'COUNTER' && <button className="danger" disabled={busy}
        onClick={() => closePayment({ cancel: true })}>Hủy đơn chưa thanh toán</button>}
      {order.status === 'PENDING' && order.provider === 'COUNTER' && <p>Đã báo thanh toán. Vui lòng chờ nhân viên Đào tạo xác nhận nhận tiền.</p>}
      {unconfirmed && order.provider !== 'COUNTER' && !order.expired && <>
        <p>Sau khi xác nhận đủ tiền, đăng ký sẽ chuyển sang chờ Đào tạo xếp lớp.</p>
        {order.amount === 0 ? <button disabled={busy} onClick={() => load(async () => {
          setOrder(await api.confirmFree(order.orderCode));
        })}>Xác nhận học phí 0 ₫</button> : order.provider === 'SEPAY' && <p>Đơn chưa có thông tin QR hợp lệ. Hãy hủy đơn chờ và tạo lại thông tin chuyển khoản.</p>}
      </>}
      {order.status === 'ENROLLED' && <>
        <p>Đào tạo đã xếp lớp.</p>
      </>}
      {order.status === 'PAID_PENDING_ASSIGNMENT' && <p>Đã thanh toán đủ. Đào tạo sẽ chọn lớp còn chỗ.</p>}
      {order.invoiceId && ['PAID', 'PAID_PENDING_ASSIGNMENT', 'ENROLLED'].includes(order.status) &&
        <button onClick={() => onInvoice(order.invoiceId)}>Xem hóa đơn</button>}
      {order.provider === "PAYOS" && order.status === "PENDING" && <p>Đơn cũ từ payOS. Hãy chọn lớp để tạo đơn SePay mới.</p>}
      {order.status === 'REFUNDED' && <p>Đã ghi nhận hoàn tiền.</p>}
      {order.status === 'REVIEW' && <p>Kế toán đang đối soát khoản chuyển này. Lớp chưa được ghi danh.</p>}
      {order.status === 'CANCELLED' && <p>Đơn đã hủy.</p>}
    </div>}
    </ActionDialog>}
    {busy && <p role="status">Đang xử lý…</p>}
  </section>;
}

