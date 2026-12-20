import PhoneField, { validPhone, phoneMessage } from '../components/PhoneField.jsx';
import React, { useState } from 'react';
import { api } from '../services/api.js';

const roles = { TEACHER: 'Giảng viên', TRAINING_STAFF: 'Đào tạo', ACCOUNTANT: 'Kế toán', ADMIN: 'Quản trị viên' };

export function StudentAccountForm({ initialName = '', initialPhone = '', submitLabel = 'Tạo tài khoản', quick = false, onCreated, onBusy }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  async function submit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const fields = new FormData(form);
    const phone = fields.get('phone').trim();
    const username = fields.get('username').trim();
    const fullName = fields.get('fullName').trim();
    if (!validPhone(phone)) { setError(phoneMessage); return; }
    if (!fullName) { setError('Nhập họ và tên.'); return; }
    if (!username) { setError('Nhập tên đăng nhập.'); return; }
    setError('');
    setBusy(true);
    onBusy?.(true);
    try {
      const email = fields.get('email').trim();
      const result = quick ? await api.quickCreateStudent({ fullName, username, phone, email })
        : await api.createStudent({ emailActivation: true, account: { fullName, phone, username, email } });
      form.reset();
      onCreated({ id: result.profileId, fullName, phone }, result);
    } catch (failure) {
      setError(failure.status === 409 && failure.message === 'Duplicate data or invalid reference'
        ? 'Tên đăng nhập hoặc số điện thoại đã được dùng. Email có thể dùng chung.' : failure.message);
    } finally {
      setBusy(false);
      onBusy?.(false);
    }
  }
  return <form onSubmit={submit}><fieldset disabled={busy}>
    <label>Họ và tên<input name="fullName" defaultValue={initialName} required maxLength={150} /></label>
    <label>Tên đăng nhập<input name="username" required maxLength={100} autoComplete="off"
      autoCapitalize="none" spellCheck={false} /></label>
    <label>Số điện thoại liên hệ<PhoneField name="phone" defaultValue={initialPhone} autoComplete="tel" /></label>
    <label>Email nhận link kích hoạt<input name="email" type="email" required maxLength={254} /></label>
    <p>Tên đăng nhập phải duy nhất; email có thể dùng chung. Mã học viên được cấp tự động sau khi lưu.</p>
    {error && <p className="notice" role="alert">{error}</p>}
    <button>{busy ? 'Đang tạo…' : submitLabel}</button>
  </fieldset></form>;
}

export default function AdminPage({ onError, employee = false }) {
  const [isTeacher, setIsTeacher] = useState(false);
  const [busy, setBusy] = useState(false);
  const [saved, setSaved] = useState(false);
  const [message, setMessage] = useState('');
  const [createdUsername, setCreatedUsername] = useState('');

  async function submit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const fields = new FormData(form);
    const phone = fields.get('phone').trim();
    const account = {
      fullName: fields.get('fullName').trim(),
      username: fields.get('username').trim(),
      phone,
      email: fields.get('email').trim(),
    };
    const selected = fields.getAll('roles');
    setSaved(false);
    setMessage('');
    onError(null);
    if (!validPhone(phone)) { setMessage(phoneMessage); return; }
    if (!selected.length) {
      setMessage('Chọn ít nhất một vai trò.');
      form.querySelector('[name="roles"]')?.focus();
      return;
    }
    if (!account.fullName) {
      setMessage('Nhập họ và tên.');
      return;
    }
    if (!account.username) { setMessage('Nhập tên đăng nhập.'); return; }
    setBusy(true);
    try {
      const result = await api.createEmployee({
          employee: { account, ...(isTeacher && { qualifications: fields.get('qualifications').trim() }) },
          roles: selected, emailActivation: true,
        });
      form.reset();
      setSaved(result.delivery);
      setCreatedUsername(result.username);
      setIsTeacher(false);
    } catch (error) {
      if (error.status === 409 && error.message === 'Duplicate data or invalid reference') {
        setMessage(employee
          ? 'Tên đăng nhập hoặc số điện thoại đã được dùng. Email có thể dùng chung.'
          : 'Tên đăng nhập, số điện thoại hoặc mã học viên đã được dùng.');
      } else {
        onError(error);
      }
    } finally {
      setBusy(false);
    }
  }

  const title = employee ? "Tạo tài khoản nhân viên" : "Tạo tài khoản học viên";
  return <section className={employee ? 'panel employee-account-page' : 'panel'}>
    <h1>{title}</h1>
    {employee ? <form className="employee-create-form" onSubmit={submit}>
      <fieldset disabled={busy}>
        <fieldset className="employee-role-options"><legend>Vai trò nhân viên</legend>
          <div className="action-row">
            {Object.entries(roles).map(([id, name]) => <label className="check" key={id}>
              <input type="checkbox" name="roles" value={id}
                onChange={id === 'TEACHER' ? event => setIsTeacher(event.target.checked) : undefined} />{name}
            </label>)}
          </div>
        </fieldset>
        <div className="fields employee-account-fields">
          <label>Họ và tên<input name="fullName" required maxLength={150} /></label>
          <label>Tên đăng nhập<input name="username" required maxLength={100} autoComplete="off"
            autoCapitalize="none" spellCheck={false} /></label>
          <label>Số điện thoại liên hệ<PhoneField name="phone" autoComplete="tel" /></label>
          <label>Email nhận link kích hoạt<input name="email" type="email" required maxLength={254} /></label>
        </div>
        {isTeacher && <label>Bằng cấp / Chứng chỉ
          <input name="qualifications" placeholder="Ví dụ IELTS 8.0, TESOL hoặc CELTA" required maxLength={255} />
        </label>}
        <p>Tên đăng nhập phải duy nhất; email có thể dùng chung. Mã nhân viên được cấp tự động sau khi lưu.</p>
        {message && <p className="notice" role="alert">{message}</p>}
        <button>{busy ? 'Đang tạo…' : title}</button>
      </fieldset>
    </form> : <div style={{ maxWidth: '38rem', marginInline: 'auto' }}><StudentAccountForm onCreated={(_person, result) => {
      setSaved(result.delivery); setCreatedUsername(result.username);
    }} /></div>}
    {saved && <p role="status">{saved === 'SENT' ? 'Đã tạo tài khoản. Brevo đã nhận yêu cầu gửi email kích hoạt.'
      : saved === 'FAILED' ? 'Đã tạo tài khoản nhưng chưa gửi được email. Sau khi dịch vụ gửi hoạt động, học viên có thể dùng Quên mật khẩu để lấy liên kết mới.'
      : saved === 'DEMO' ? 'Đã tạo tài khoản. Liên kết đã vào hộp thư giả lập.'
      : 'Đã tạo tài khoản.'}</p>}
    {saved && createdUsername && <p>Tên đăng nhập: <strong>{createdUsername}</strong></p>}
  </section>;
}
