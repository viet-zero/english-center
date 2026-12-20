import PasswordField from "../components/PasswordField.jsx";
import React, { useState } from 'react';
import { api } from '../services/api.js';
import { passwordErrors } from '../services/passwordRules.js';

export default function PasswordRecoveryPage({ token, onBack }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [useTemporary, setUseTemporary] = useState(false);
  const [recoveryUsername, setRecoveryUsername] = useState(token ? new URLSearchParams(window.location.search).get('reset_username') || '' : '');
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
          username: recoveryUsername || undefined,
          newPassword: data.newPassword,
          confirmPassword: data.confirmPassword,
        });
        setDone(true);
        setMessage(`Đã đặt mật khẩu. Tên đăng nhập của bạn là ${result.username}. Hãy dùng tên này cùng mật khẩu mới.`);
      } else {
        const username = data.username.trim();
        const result = await api.forgotPassword(username);
        setRecoveryUsername(result.username);
        setMessage(result.message);
        setUseTemporary(true);
      }
    } catch (failure) { setError(failure.message); }
    finally { setBusy(false); }
  }
  return <section className="panel login recovery-card">
    <h1>{settingPassword ? 'Đặt mật khẩu' : 'Quên mật khẩu'}</h1>
    <p>{token
      ? 'Liên kết chỉ dùng một lần. Khi được cấp liên kết hoặc mã mới, liên kết cũ sẽ hết hiệu lực.'
      : useTemporary ? 'Nhập mật khẩu tạm trong email và đặt mật khẩu mới để đăng nhập.'
      : 'Nhập tên đăng nhập cần khôi phục. Mật khẩu tạm sẽ được gửi đến email liên hệ của đúng tài khoản đó.'}</p>
    {error && <p role="alert">{error}</p>}
    {message && <p role="status">{message}</p>}
    {!done && <form onSubmit={submit}><fieldset disabled={busy}>
      {settingPassword ? <>
        {recoveryUsername && <p className="recovery-account">Tên đăng nhập: <strong>{recoveryUsername}</strong></p>}
        {useTemporary && <PasswordField label="Mật khẩu tạm" name="temporaryPassword" required
          autoComplete="one-time-code" maxLength={43} />}
        <div className="recovery-rules"><strong>Mật khẩu mới cần:</strong><ul>
          <li>Ít nhất 8 ký tự.</li><li>Có chữ hoa (A–Z).</li><li>Có chữ thường (a–z).</li><li>Có chữ số (0–9).</li>
          <li>Khác mật khẩu cũ.</li><li>Hai ô mật khẩu mới trùng nhau.</li><li>Không quá 72 byte UTF-8.</li>
        </ul><small>Chữ có dấu có thể chiếm nhiều byte.</small></div>
        <PasswordField label="Mật khẩu mới" name="newPassword" required minLength={8} maxLength={72} autoComplete="new-password" />
        <PasswordField label="Xác nhận mật khẩu mới" name="confirmPassword" required maxLength={72} autoComplete="new-password" />
      </> : <label>Tên đăng nhập<input name="username" type="text" autoComplete="username"
        autoCapitalize="none" spellCheck={false} required maxLength={100} /></label>}
      <button>{busy ? 'Đang xử lý…' : settingPassword ? 'Lưu mật khẩu mới' : 'Gửi mật khẩu tạm'}</button>
    </fieldset></form>}
    <div className="recovery-navigation">
      {!token && !done && useTemporary && <button type="button" className="login-forgot" disabled={busy}
        onClick={() => { setUseTemporary(false); setError(''); setMessage(''); }}>Yêu cầu mật khẩu tạm mới</button>}
      <button type="button" className="login-forgot" disabled={busy} onClick={onBack}>← Về đăng nhập</button>
    </div>
  </section>;
}
