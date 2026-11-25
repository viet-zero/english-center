import React, { useEffect, useState } from 'react';
import SearchableSelect from '../components/SearchableSelect.jsx';
import { api } from '../services/api.js';
import { money } from './TuitionPage.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import StatusToast from '../components/StatusToast.jsx';
import ActionDialog from '../components/ActionDialog.jsx';

const isPaid = status => ['PAID_PENDING_ASSIGNMENT', 'ENROLLED'].includes(status);

export default function CoursesPage({ openedOrder, initialCourse, onInvoice, onError }) {
  const [demo, setDemo] = useState(false);
  const [courses, setCourses] = useState([]);
  const [registered, setRegistered] = useState([]);
  const availableCourses = courses.filter(item => !registered.includes(item.id));
  const [courseId, setCourseId] = useState(initialCourse ?? '');
  const [couponCode, setCouponCode] = useState('');
  const [preferredShift, setPreferredShift] = useState('');
  const [coursePage, setCoursePage] = useState(1);
  const pageCount = Math.max(1, Math.ceil(availableCourses.length / 20));
  const currentPage = Math.min(coursePage, pageCount);
  const selectedCourse = availableCourses.find(course => course.id === courseId);
  const [order, setOrder] = useState(null);
  const [paymentOpen, setPaymentOpen] = useState(false);
  const [qrFailed, setQrFailed] = useState(false);
  const [checkingMessage, setCheckingMessage] = useState('');
  const [paymentError, setPaymentError] = useState('');
  const showQr = order?.status === 'PENDING' && !order.expired && Boolean(order.qrUrl);
  const [paymentNotice, setPaymentNotice] = useState(null);
  useEffect(() => setQrFailed(false), [order?.qrUrl]);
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
    if (!['PENDING', 'REVIEW'].includes(order?.status)) return;
    let active = true;
    let checking = false;
    const timer = setInterval(() => {
      if (checking) return;
      checking = true;
      api.checkoutStatus(order.orderCode).then(result => {
        if (active) setOrder(previous => previous?.orderCode === result.orderCode && !isPaid(previous.status) ? result : previous);
      }).catch(() => {}).finally(() => { checking = false; });
    }, 3000);
    return () => { active = false; clearInterval(timer); };
  }, [order?.orderCode, order?.status]);

  useEffect(() => {
    const code = openedOrder;
    if (!code) return;
    let active = true;
    api.checkoutStatus(code).then(result => {
      if (active && ['PENDING', 'REVIEW'].includes(result.status)) {
        setOrder(result);
        setPaymentOpen(true);
      }
    }).catch(error => { if (active && openedOrder) onError(error); });
    return () => { active = false; };
  }, [openedOrder, onError]);
  const [busy, setBusy] = useState(true);

  useEffect(() => {
    let active = true;
    Promise.all([api.courses(), api.paymentMode(), api.registeredCourses()]).then(([items, mode, ids]) => {
      if (active) { setCourses(items); setDemo(mode.demo); setRegistered(ids); }
    })
      .catch(error => { if (active) onError(error); })
      .finally(() => { if (active) setBusy(false); });
    return () => { active = false; };
  }, [onError]);

  async function load(loader) {
    setBusy(true);
    onError(null);
    setPaymentError('');
    try {
      await loader();
    } catch (error) {
      if (paymentOpen && error.status !== 401) setPaymentError(error.message);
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
    setCheckingMessage('');
  }

  function payForCourse() {
    load(async () => {
      const checkout = await api.openCourseCheckout(courseId, couponCode, preferredShift);
      setOrder(checkout);
      setCheckingMessage('');
      setPaymentOpen(true);
    });
  }

  function requestCounterInvoice() {
    load(async () => {
      const checkout = await api.openCourseCounter(courseId, preferredShift);
      setOrder(checkout);
      setRegistered(previous => previous.includes(courseId) ? previous : [...previous, courseId]);
      setCheckingMessage('');
      setPaymentOpen(true);
    });
  }

  return <section className="panel">
    {paymentNotice && <StatusToast centered onClose={() => setPaymentNotice(null)}>
      <strong>Thanh toán thành công</strong>
      <p>Đã nhận {money(paymentNotice.amount)} cho đơn <code>{paymentNotice.orderCode}</code>.</p>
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
          <img src="/course-cover.jpg" alt="" loading="lazy" />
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
      <option value="">Chọn ca học</option><option value="MORNING">Ca sáng</option>
      <option value="AFTERNOON">Ca chiều</option><option value="EVENING">Ca tối</option>
    </select></label>}
    {selectedCourse && <label>Mã giảm giá (không bắt buộc)<input value={couponCode} disabled={busy} maxLength={30} onChange={event => setCouponCode(event.target.value)} /></label>}
    {selectedCourse && preferredShift && <div className="action-row detail-section">
      <button disabled={busy || !(Number(selectedCourse.tuition) > 0)} onClick={payForCourse}>Thanh toán học phí</button>
      <button className="outline" disabled={busy || !(Number(selectedCourse.tuition) > 0)}
        onClick={requestCounterInvoice}>Lấy hóa đơn thu tại quầy</button>
    </div>}
    {paymentOpen && order && !isPaid(order.status) && <ActionDialog title="Thanh toán học phí" busy={busy}
      className={showQr ? 'qr-payment-dialog' : ''} onClose={() => setPaymentOpen(false)}>
    {showQr ? <div className="qr-payment">
      {qrFailed ? <div role="status">Chưa tải được ảnh QR. Bạn có thể thử lại hoặc nhập thông tin chuyển khoản đã hiển thị.
        <button type="button" className="secondary" onClick={() => setQrFailed(false)}>Tải lại QR</button>
      </div> : <img src={order.qrUrl} alt="Mã QR chuyển khoản học phí" referrerPolicy="no-referrer" onError={() => setQrFailed(true)} />}
      <div className="qr-payment-details">
        <StatusBadge status={order.status} />
        <strong className="qr-payment-amount">{money(order.amount)}</strong>
        <small>Tài khoản nhận · <strong>{order.receivingAccount}</strong></small>
        <label>Nội dung chuyển khoản<input value={order.paymentCode} readOnly onFocus={event => event.currentTarget.select()} /></label>
        <p>Giữ nguyên số tiền và nội dung khi chuyển khoản.</p>
        <div className="action-row"><button type="button" disabled={busy} onClick={() => load(async () => {
          const current = await api.checkoutStatus(order.orderCode);
          setOrder(previous => isPaid(previous?.status) ? previous : current);
          setCheckingMessage(current.status === 'PENDING' ? 'Chưa ghi nhận tiền về. Web sẽ tự kiểm tra lại.' : '');
        })}>Đã chuyển khoản</button>
        <button type="button" className="outline" disabled={busy} onClick={() => load(async () => {
          if (window.confirm('Hủy đơn đang chờ thanh toán?')) setOrder(await api.cancelCheckout(order.orderCode));
        })}>Hủy đơn</button></div>
        {(checkingMessage || paymentError) && <p role={paymentError ? 'alert' : 'status'}>{paymentError || checkingMessage}</p>}
      </div>
    </div> : <div aria-live="polite">
      {paymentError && <p role="alert" className="notice">{paymentError}</p>}
      <h3>{order.provider === 'COUNTER' ? 'Đơn thu tại quầy' : order.qrUrl ? 'Đơn SePay' :
        order.provider === 'SEPAY' && order.amount > 0 ? 'Đơn thanh toán demo' : 'Đơn học phí'} <code>{order.orderCode}</code></h3>
      <StatusBadge status={order.status} />
      <p>Học phí gốc {money(order.tuitionAmount ?? order.amount)} · Giảm {money(order.discountAmount ?? 0)}</p>
      {order.couponCode && <p>Mã áp dụng <strong>{order.couponCode}</strong></p>}
      <p>{order.status === 'PENDING' ? 'Cần thanh toán' : 'Giá trị đơn'} <strong>{money(order.amount)}</strong></p>
      {order.status === 'PENDING' && order.expired && <p>Mã đã hết hạn. Chọn lại lớp để tạo mã mới hoặc hủy đơn.</p>}
      {order.status === 'PENDING' && order.provider !== 'COUNTER' && <button className="danger" disabled={busy} onClick={() => load(async () => {
        if (window.confirm('Hủy đơn đang chờ thanh toán?')) setOrder(await api.cancelCheckout(order.orderCode));
      })}>Hủy đơn chưa thanh toán</button>}
      {order.status === 'PENDING' && order.provider === 'COUNTER' && <p>Mở hóa đơn để lấy mã và đưa cho kế toán tại quầy.</p>}
      {order.status === 'PENDING' && order.provider !== 'COUNTER' && !order.expired && <>
        <p>Sau khi xác nhận đủ tiền, đăng ký sẽ chuyển sang chờ Đào tạo xếp lớp.</p>
        {order.amount === 0 ? <button disabled={busy} onClick={() => load(async () => {
          setOrder(await api.confirmFree(order.orderCode));
        })}>Xác nhận học phí 0 ₫</button> : order.provider === 'SEPAY' && (demo ? <>
            <p>Thanh toán giả lập cho đồ án.</p>
            <button disabled={busy} onClick={() => load(async () => {
              setOrder(await api.demoPayment(order.orderCode));
            })}>Thanh toán demo</button>
          </> : <p>Đơn này được tạo ở chế độ demo. Hãy hủy đơn chờ này rồi tạo mã QR SePay mới.</p>)}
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

