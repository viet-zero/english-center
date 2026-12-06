import studyShifts from '../../../src/main/resources/study-shifts.json';
import React, { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import SearchableSelect from '../components/SearchableSelect.jsx';
import CourseCover from '../components/CourseCover.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import StatusToast from '../components/StatusToast.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import CounterCheckoutDialog from '../components/CounterCheckoutDialog.jsx';
import PaymentCountdown, { PAYMENT_WINDOW_MS } from '../components/PaymentCountdown.jsx';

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

export default function CoursesPage({ openedOrder, initialCourse, onInvoice, onError }) {
  const [demo, setDemo] = useState(false);
  const [selfConfirm, setSelfConfirm] = useState(false);
  const [courses, setCourses] = useState([]);
  const [registered, setRegistered] = useState([]);
  const [submitted, setSubmitted] = useState([]);
  const availableCourses = courses.filter(item => !registered.includes(item.id) && !submitted.includes(item.id));
  const [courseId, setCourseId] = useState(initialCourse ?? '');
  const [couponCode, setCouponCode] = useState('');
  const [preferredShift, setPreferredShift] = useState('');
  const [coursePage, setCoursePage] = useState(1);
  const pageCount = Math.max(1, Math.ceil(availableCourses.length / 20));
  const currentPage = Math.min(coursePage, pageCount);
  const selectedCourse = availableCourses.find(course => course.id === courseId);
  const [order, setOrder] = useState(null);
  const [paymentOpen, setPaymentOpen] = useState(false);
  const [deadline, setDeadline] = useState(null);
  const [counterDraft, setCounterDraft] = useState(null);
  const [orderNotice, setOrderNotice] = useState('');
  const [qrFailed, setQrFailed] = useState(false);
  const [checkedOrderCode, setCheckedOrderCode] = useState(null);
  const [paymentError, setPaymentError] = useState('');
  const demoQr = demo && order?.provider === 'SEPAY' && order.amount > 0 && !order.qrUrl;
  const unconfirmed = order?.status === 'PENDING' && !order.transferReported;
  const showQr = unconfirmed && !order.expired && (demoQr || (!demo && Boolean(order.qrUrl)));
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

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    Promise.all([api.courses(), api.paymentMode(), api.registeredCourses(),
      submittedCourseIds('PENDING', controller.signal), submittedCourseIds('REVIEW', controller.signal),
    ]).then(([items, mode, ids, pending, review]) => {
      if (active) { setCourses(items); setDemo(mode.demo); setSelfConfirm(mode.selfConfirm === true); setRegistered(ids); setSubmitted([...pending, ...review]); }
    })
      .catch(error => { if (active) onError(error); })
      .finally(() => { if (active) setBusy(false); });
    return () => { active = false; controller.abort(); };
  }, [onError]);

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
    setOrder(null);
    setPaymentOpen(false);
    setCheckedOrderCode(null);
    setOrderNotice('');
  }

  function payForCourse() {
    load(async () => {
      const checkout = await api.openCourseCheckout(courseId, couponCode, preferredShift);
      if (hasSubmittedPayment(checkout)) setSubmitted(previous => [...previous, courseId]);
      openPayment(checkout);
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
      const current = demoQr ? await api.demoPayment(order.orderCode) : await api.reportTransfer(order.orderCode);
      updateCheckout(current);
      if (isPaid(current.status) || current.status === 'CANCELLED') return;
      if (courseId && hasSubmittedPayment(current)) setSubmitted(previous => [...previous, courseId]);
      setCheckedOrderCode(current.orderCode);
      setPaymentOpen(false);
    });
  }

  function prepareCounterInvoice() {
    setPaymentError('');
    setOrderNotice('');
    setCounterDraft({ courseId, preferredShift, courseName: selectedCourse.name, amount: selectedCourse.tuition,
      deadline: Date.now() + PAYMENT_WINDOW_MS });
  }

  function requestCounterInvoice() {
    load(async () => {
      const checkout = await api.openCourseCounter(counterDraft.courseId, counterDraft.preferredShift);
      setRegistered(previous => previous.includes(courseId) ? previous : [...previous, courseId]);
      setCounterDraft(null);
      openPayment(checkout);
    });
  }

  return <section className="panel">
    {orderNotice && <StatusToast onClose={() => setOrderNotice('')}>{orderNotice}</StatusToast>}
    {checkedOrder && !paymentOpen && <StatusToast centered onClose={() => setCheckedOrderCode(null)}>
      <strong>{checkedOrder.transferReported ? 'Đã thanh toán – Chờ xếp lớp' : 'Kết quả kiểm tra thanh toán'}</strong>
      <p>Đơn <code>{checkedOrder.orderCode}</code> · {money(checkedOrder.amount)}</p>
      {checkedOrder.status === 'PENDING' ? <p>Hệ thống sẽ tiếp tục kiểm tra. Nếu bạn đã chuyển tiền, vui lòng chờ và đừng chuyển lại.</p>
        : <StatusBadge status={checkedOrder.status} />}
    </StatusToast>}
    {paymentNotice && <StatusToast centered onClose={() => setPaymentNotice(null)}>
      <strong>Thanh toán thành công</strong>
      <p>{demo && paymentNotice.provider === 'SEPAY' && !paymentNotice.qrUrl ? 'Đã mô phỏng nhận' : 'Đã ghi nhận'} {money(paymentNotice.amount)} cho đơn <code>{paymentNotice.orderCode}</code>.</p>
      <p>{paymentNotice.status === 'ENROLLED' ? 'Bạn đã được xếp lớp.' : 'Đăng ký đang chờ Đào tạo xếp lớp.'}</p>
    </StatusToast>}
    <h1>Đăng ký khóa học</h1>
    <SearchableSelect label="Khóa học" value={courseId} placeholder="Gõ tên hoặc mã khóa" disabled={busy}
      onChange={chooseCourse} options={availableCourses.map(course => ({
        value: course.id, search: course.id,
        label: (/^[A-Z]+-\d+$/.test(course.id) ? course.id + ' · ' : '') + course.name,
      }))} />
    {!selectedCourse && !busy && <section className="detail-section">
      {availableCourses.length === 0 ? <p>Không có khóa học mới để đăng ký.</p> : <div className="course-gallery">
        {availableCourses.slice((currentPage - 1) * 20, currentPage * 20).map(item => <article className="course-tile" key={item.id}>
          <CourseCover src={item.imageUrl} />
          <div className="course-tile-body">
            <h2>{item.name}</h2>
            {item.description && <p>{item.description}</p>}
            <strong>{item.tuition == null ? 'Chưa công bố học phí' : money(item.tuition)}</strong>
            <button className="outline" aria-label={'Xem lớp của ' + item.name} onClick={() => chooseCourse(item.id)}>Xem lớp</button>
          </div>
        </article>)}
      </div>}
      {availableCourses.length > 20 && <div className="action-row pager">
        <button className="secondary" disabled={currentPage === 1} onClick={() => setCoursePage(currentPage - 1)}>Trang trước</button>
        <span>Trang {currentPage}/{pageCount}</span>
        <button className="secondary" disabled={currentPage >= pageCount}
          onClick={() => setCoursePage(currentPage + 1)}>Trang sau</button>
      </div>}
    </section>}
    {selectedCourse?.description && <p>{selectedCourse.description}</p>}
    {selectedCourse && <p>{selectedCourse.tuition == null ? 'Đào tạo chưa thiết lập học phí.' :
      'Học phí trọn khóa ' + money(selectedCourse.tuition)}</p>}
    {selectedCourse && <label>Ca học mong muốn<select required value={preferredShift} onChange={event => setPreferredShift(event.target.value)}>
      <option value="">Chọn ca học</option>{Object.entries(studyShifts).map(([code, shift]) => <option key={code} value={code}>{shift.label}</option>)}
    </select></label>}
    {selectedCourse && <label>Mã giảm giá (không bắt buộc)<input value={couponCode} disabled={busy} maxLength={30} onChange={event => setCouponCode(event.target.value)} /></label>}
    {selectedCourse && preferredShift && <div className="action-row detail-section">
      <button disabled={busy || !(Number(selectedCourse.tuition) > 0)} onClick={payForCourse}>Thanh toán học phí</button>
      <button className="outline" disabled={busy || !(Number(selectedCourse.tuition) > 0)}
        onClick={prepareCounterInvoice}>Lấy hóa đơn thu tại quầy</button>
    </div>}
    {counterDraft && <CounterCheckoutDialog draft={counterDraft} busy={busy} error={paymentError}
      onConfirm={requestCounterInvoice} onClose={() => {
        setCounterDraft(null);
        setOrderNotice('Đã hủy yêu cầu thu tại quầy.');
      }} />}
    {paymentOpen && order && !isPaid(order.status) && <ActionDialog title="Thanh toán học phí" busy={busy}
      className={showQr ? 'qr-payment-dialog' : ''} onClose={() => closePayment()}>
    {showQr ? <div className="qr-payment">
      {qrFailed ? <div role="status">Chưa tải được ảnh QR.
        <button type="button" className="secondary" onClick={() => setQrFailed(false)}>Tải lại QR</button>
      </div> : <img src={demoQr ? "/api/enrollments/checkout/" + order.orderCode + "/demo-qr" : order.qrUrl}
        alt={demoQr ? "Mã QR thanh toán thử nghiệm" : "Mã QR chuyển khoản học phí"}
        referrerPolicy="no-referrer" onError={() => setQrFailed(true)} />}
      <div className="qr-payment-details">
        <StatusBadge status="CHECKOUT_OPEN" />
        <strong className="qr-payment-amount">{money(order.amount)}</strong>
        {demoQr ? <p><strong>Thanh toán thử nghiệm.</strong> Quét QR để xem mã đơn và số tiền. Sau đó bấm Đã thanh toán để hoàn tất lượt thử.</p> : <>
          <small>Tài khoản nhận · <strong>{order.receivingAccount}</strong></small>
          <label>Nội dung chuyển khoản<input value={order.paymentCode} readOnly onFocus={event => event.currentTarget.select()} /></label>
          <p>Giữ nguyên số tiền và nội dung khi chuyển khoản.</p>
        </>}
        {deadline !== null && <PaymentCountdown deadline={deadline} busy={busy} onExpire={() => closePayment({ expired: true })} />}
        <div className="action-row">
          <button type="button" disabled={busy} onClick={confirmPayment}>Đã thanh toán</button>
          <button type="button" className="outline" disabled={busy} onClick={() => closePayment({ cancel: true })}>Hủy đơn</button>
        </div>
        {paymentError && <p role="alert">{paymentError}</p>}
      </div>
    </div> : <div aria-live="polite">
      {paymentError && <p role="alert" className="notice">{paymentError}</p>}
      <h3>{order.provider === 'COUNTER' ? 'Đơn thu tại quầy' : order.qrUrl ? 'Đơn SePay' :
        order.provider === 'SEPAY' && order.amount > 0 ? 'Đơn thanh toán demo' : 'Đơn học phí'} <code>{order.orderCode}</code></h3>
      <StatusBadge status={order.status !== 'PENDING' ? order.status :
        order.transferReported ? 'TRANSFER_REPORTED' : order.provider === 'COUNTER' ? 'COUNTER_COLLECTION' : 'CHECKOUT_OPEN'} />
      <p>Học phí gốc {money(order.tuitionAmount ?? order.amount)} · Giảm {money(order.discountAmount ?? 0)}</p>
      {order.couponCode && <p>Mã áp dụng <strong>{order.couponCode}</strong></p>}
      <p>{unconfirmed ? 'Cần thanh toán' : 'Giá trị đơn'} <strong>{money(order.amount)}</strong></p>
      {order.transferReported && order.status === 'PENDING' && selfConfirm && <button type="button" disabled={busy} onClick={confirmPayment}>Đã thanh toán</button>}
      {order.transferReported && order.status === 'PENDING' && !selfConfirm && <p>Hệ thống đang kiểm tra khoản chuyển. Vui lòng chờ và đừng chuyển lại.</p>}
      {unconfirmed && order.expired && <p>Mã đã hết hạn. Chọn lại lớp để tạo mã mới hoặc hủy đơn.</p>}
      {unconfirmed && deadline !== null && <PaymentCountdown deadline={deadline} busy={busy}
        onExpire={() => closePayment({ expired: true })} />}
      {unconfirmed && order.provider !== 'COUNTER' && <button className="danger" disabled={busy}
        onClick={() => closePayment({ cancel: true })}>Hủy đơn chưa thanh toán</button>}
      {order.status === 'PENDING' && order.provider === 'COUNTER' && <p>Mở hóa đơn để lấy mã và đưa cho kế toán tại quầy.</p>}
      {unconfirmed && order.provider !== 'COUNTER' && !order.expired && <>
        <p>Sau khi xác nhận đủ tiền, đăng ký sẽ chuyển sang chờ Đào tạo xếp lớp.</p>
        {order.amount === 0 ? <button disabled={busy} onClick={() => load(async () => {
          setOrder(await api.confirmFree(order.orderCode));
        })}>Xác nhận học phí 0 ₫</button> : order.provider === 'SEPAY' && <p>{demo
            ? 'Đơn chuyển khoản thật. Hãy tạo đơn thử nghiệm riêng.'
            : 'Đơn này được tạo ở chế độ demo. Hãy hủy đơn chờ này rồi tạo mã QR SePay mới.'}</p>}
      </>}
      {order.status === 'ENROLLED' && <>
        <p>Đào tạo đã xếp lớp.</p>
      </>}
      {order.status === 'PAID_PENDING_ASSIGNMENT' && <p>Đã thanh toán đủ. Đào tạo sẽ chọn lớp còn chỗ.</p>}
      {order.invoiceId && <button onClick={() => onInvoice(order.invoiceId)}>Xem hóa đơn</button>}
      {order.provider === "PAYOS" && order.status === "PENDING" && <p>Đơn cũ từ payOS. Hãy chọn lớp để tạo đơn SePay mới.</p>}
      {order.status === 'REFUNDED' && <p>Đã ghi nhận hoàn tiền demo.</p>}
      {order.status === 'REVIEW' && <p>Kế toán đang đối soát khoản chuyển này. Lớp chưa được ghi danh.</p>}
      {order.status === 'CANCELLED' && <p>Đơn đã hủy.</p>}
    </div>}
    </ActionDialog>}
    {busy && <p role="status">Đang xử lý…</p>}
  </section>;
}

