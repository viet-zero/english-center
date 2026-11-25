import ActionDialog from '../components/ActionDialog.jsx';
import React, { useState } from 'react';
import { api } from '../services/api.js';

const roles = { TEACHER: 'Giảng viên', TRAINING_STAFF: 'Đào tạo', ACCOUNTANT: 'Kế toán', ADMIN: 'Quản trị viên' };

export default function AdminPage({ onError, employee = false }) {
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [saved, setSaved] = useState(false);
  const [message, setMessage] = useState('');

  async function submit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const fields = new FormData(form);
    const phone = fields.get('phone').trim();
    const account = {
      fullName: fields.get('fullName').trim(),
      username: phone,
      phone,
      email: fields.get('email').trim(),
    };
    const selected = fields.getAll('roles');
    setSaved(false);
    setMessage('');
    onError(null);
    if (employee && !selected.length) {
      setMessage('Chọn ít nhất một vai trò.');
      form.querySelector('[name="roles"]')?.focus();
      return;
    }
    if (!account.fullName) {
      setMessage('Nhập họ và tên.');
      return;
    }
    setBusy(true);
    try {
      const result = employee
        ? await api.createEmployee({ employee: { account }, roles: selected, emailActivation: true })
        : await api.createStudent({ account, emailActivation: true });
      form.reset();
      setSaved(result.delivery);
      setOpen(false);
    } catch (error) {
      if (error.status === 409 && error.message === 'Duplicate data or invalid reference') {
        setMessage(employee
          ? 'Số điện thoại hoặc email đã được dùng. Kiểm tra trong Quản lý tài khoản.'
          : 'Số điện thoại, email hoặc mã học viên đã được dùng.');
      } else {
        onError(error);
      }
    } finally {
      setBusy(false);
    }
  }

  const title = employee ? "Tạo tài khoản nhân viên" : "Tạo tài khoản học viên";
  return <section className="panel">
    <h1>{title}</h1>
    <button type="button" onClick={() => { setMessage(''); setOpen(true); }}>{title}</button>
    {open && <ActionDialog title={title} busy={busy} onClose={() => setOpen(false)}><form key={String(employee)} onSubmit={submit}>
      <fieldset disabled={busy}>
        <div className="fields">
          <label>Họ và tên<input name="fullName" required maxLength={150} /></label>
          <label>Số điện thoại đăng nhập<input name="phone" type="tel" autoComplete="tel" required
            pattern="[0-9]{9,15}" maxLength={15} title="Nhập từ 9 đến 15 chữ số" /></label>
          <label>Email nhận link kích hoạt<input name="email" type="email" required maxLength={254} /></label>
        </div>
        <p>{employee ? 'Mã nhân viên được cấp tự động sau khi lưu.' : 'Mã học viên được cấp tự động sau khi lưu.'}</p>
        {employee && <fieldset><legend>Vai trò</legend>
          <div className="action-row">
            {Object.entries(roles).map(([id, name]) => <label className="check" key={id}>
              <input type="checkbox" name="roles" value={id} />{name}
            </label>)}
          </div>
        </fieldset>}
        {message && <p className="notice" role="alert">{message}</p>}
        <button>{busy ? 'Đang tạo…' : 'Tạo tài khoản'}</button>
      </fieldset>
    </form></ActionDialog>}
    {saved && <p role="status">{saved === 'SENT' ? 'Đã tạo tài khoản. Brevo đã nhận yêu cầu gửi email kích hoạt.'
      : saved === 'FAILED' ? 'Đã tạo tài khoản nhưng chưa gửi được email. Sau khi dịch vụ gửi hoạt động, học viên có thể dùng Quên mật khẩu để lấy liên kết mới.'
      : saved === 'DEMO' ? 'Đã tạo tài khoản. Liên kết đã vào hộp thư giả lập.'
      : 'Đã tạo tài khoản.'}</p>}
  </section>;
}
