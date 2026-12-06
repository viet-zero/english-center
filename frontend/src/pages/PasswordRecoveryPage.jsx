import PasswordField from "../components/PasswordField.jsx";
import React, { useState } from 'react';
import { api } from '../services/api.js';
import { passwordError } from '../services/passwordRules.js';

export default function PasswordRecoveryPage({ token, onBack }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [useTemporary, setUseTemporary] = useState(false);
  const settingPassword = Boolean(token) || useTemporary;
  const [done, setDone] = useState(false);
  async function submit(event) {
    event.preventDefault();
    const data = Object.fromEntries(new FormData(event.currentTarget));
    if (settingPassword) {
      const invalid = passwordError(data.newPassword, data.confirmPassword);
      if (invalid) { setError(invalid); return; }
    }
    setBusy(true);
    setError('');
    setMessage('');
    try {
      if (settingPassword) {
        await api.resetPassword({
          token: token || data.temporaryPassword.trim(),
          newPassword: data.newPassword,
          confirmPassword: data.confirmPassword,
        });
        setDone(true);
        setMessage('Đã đặt mật khẩu. Hãy đăng nhập bằng số điện thoại và mật khẩu mới.');
      } else {
        const result = await api.forgotPassword(data.phone.trim());
        setMessage(result.message);
      }
    } catch (failure) { setError(failure.message); }
    finally { setBusy(false); }
  }
  return <section className="panel login">
    <h1>{settingPassword ? 'Đặt mật khẩu' : 'Quên mật khẩu'}</h1>
    <p>{token
      ? 'Liên kết chỉ dùng một lần. Khi được cấp liên kết hoặc mã mới, liên kết cũ sẽ hết hiệu lực.'
      : useTemporary ? 'Nhập mật khẩu tạm trong email và đặt mật khẩu mới để đăng nhập.'
      : 'Nhập số điện thoại đăng nhập. Mật khẩu tạm sẽ được gửi đến email đã lưu trong hồ sơ.'}</p>
    {error && <p role="alert">{error}</p>}
    {message && <p role="status">{message}</p>}
    {!done && <form onSubmit={submit}><fieldset disabled={busy}>
      {settingPassword ? <>
        {useTemporary && <PasswordField label="Mật khẩu tạm" name="temporaryPassword" required
          autoComplete="one-time-code" maxLength={43} />}
        <PasswordField label="Mật khẩu mới" name="newPassword" required minLength={8} maxLength={72} autoComplete="new-password" />
        <PasswordField label="Xác nhận mật khẩu mới" name="confirmPassword" required maxLength={72} autoComplete="new-password" />
      </> : <label>Số điện thoại đăng nhập<input name="phone" type="tel" inputMode="numeric" required pattern="[0-9]{9,15}" maxLength={15} autoComplete="tel" /></label>}
      <button>{busy ? 'Đang xử lý…' : settingPassword ? 'Lưu mật khẩu mới' : 'Gửi mật khẩu tạm'}</button>
    </fieldset></form>}
    {!token && !done && <button className="outline" disabled={busy} onClick={() => {
      setUseTemporary(value => !value); setError(''); setMessage('');
    }}>{useTemporary ? 'Yêu cầu mật khẩu tạm mới' : 'Tôi có mật khẩu tạm'}</button>}
    <button className="outline" disabled={busy} onClick={onBack}>Quay lại</button>
  </section>;
}
