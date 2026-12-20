import PasswordField from "../components/PasswordField.jsx";
import React, { useState } from 'react';
import { api } from '../services/api.js';
import { passwordErrors } from '../services/passwordRules.js';

export default function PasswordRecoveryPage({ token, onBack }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [useTemporary, setUseTemporary] = useState(false);
  const [recoveryUsername, setRecoveryUsername] = useState('');
  const settingPassword = Boolean(token) || useTemporary;
  const [done, setDone] = useState(false);
  async function submit(event) {
    event.preventDefault();
    const data = Object.fromEntries(new FormData(event.currentTarget));
    if (settingPassword) {
      const invalid = passwordErrors(data.newPassword, data.confirmPassword);
      if (invalid.length) { setError(invalid.join(' ')); return; }
    }
    setBusy(true);
    setError('');
    setMessage('');
    try {
      if (settingPassword) {
        const result = await api.resetPassword({
          token: token || data.temporaryPassword.trim(),
          newPassword: data.newPassword,
          confirmPassword: data.confirmPassword,
        });
        setDone(true);
        setMessage(`Đã đặt mật khẩu. Tên đăng nhập của bạn là ${result.username}. Hãy dùng tên này cùng mật khẩu mới.`);
      } else {
        const username = data.username.trim();
        setRecoveryUsername(username);
        const result = await api.forgotPassword(username);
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
      : 'Nhập tên đăng nhập cần khôi phục. Mật khẩu tạm sẽ được gửi đến email liên hệ của đúng tài khoản đó.'}</p>
    {error && <p role="alert">{error}</p>}
    {message && <p role="status">{message}</p>}
    {!done && <form onSubmit={submit}><fieldset disabled={busy}>
      {settingPassword ? <>
        {useTemporary && recoveryUsername && <p className="recovery-phone">Tên đăng nhập: <strong>{recoveryUsername}</strong></p>}
        {useTemporary && <PasswordField label="Mật khẩu tạm" name="temporaryPassword" required
          autoComplete="one-time-code" maxLength={43} />}
        <p>Điều kiện mật khẩu mới: ít nhất 8 ký tự; tối đa 72 byte UTF-8; có ít nhất một chữ hoa, một chữ thường và một chữ số; xác nhận phải trùng khớp; mật khẩu mới phải khác mật khẩu hiện tại.</p>
        <PasswordField label="Mật khẩu mới" name="newPassword" required minLength={8} maxLength={72} autoComplete="new-password" />
        <PasswordField label="Xác nhận mật khẩu mới" name="confirmPassword" required maxLength={72} autoComplete="new-password" />
      </> : <label>Tên đăng nhập<input name="username" type="text" autoComplete="username"
        autoCapitalize="none" spellCheck={false} required maxLength={100} /></label>}
      <button>{busy ? 'Đang xử lý…' : settingPassword ? 'Lưu mật khẩu mới' : 'Gửi mật khẩu tạm'}</button>
    </fieldset></form>}
    {!token && !done && <button className="outline" disabled={busy} onClick={() => {
      setUseTemporary(value => !value); setError(''); setMessage('');
    }}>{useTemporary ? 'Yêu cầu mật khẩu tạm mới' : 'Tôi có mật khẩu tạm'}</button>}
    <button className="outline" disabled={busy} onClick={onBack}>Quay lại</button>
  </section>;
}
