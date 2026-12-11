import PasswordField from "../components/PasswordField.jsx";
import React, { useState } from 'react';
import { api } from '../services/api.js';
import { passwordErrors } from '../services/passwordRules.js';

export default function PasswordPage({ onChanged, onError, embedded = false }) {
  const [busy, setBusy] = useState(false);
  async function submit(event) {
    event.preventDefault();
    const data = Object.fromEntries(new FormData(event.currentTarget));
    const invalid = passwordErrors(data.newPassword, data.confirmPassword, data.currentPassword);
    if (invalid.length) { onError(new Error(invalid.join(' '))); return; }
    setBusy(true);
    onError(null);
    try { await api.changePassword(data); onChanged(); }
    catch (error) { onError(error); }
    finally { setBusy(false); }
  }
  return <section className={embedded ? undefined : 'panel'}>
    {!embedded && <h1>Đổi mật khẩu</h1>}
    <p>Điều kiện mật khẩu mới: ít nhất 8 ký tự; tối đa 72 byte UTF-8; có ít nhất một chữ hoa, một chữ thường và một chữ số; xác nhận phải trùng khớp; mật khẩu mới phải khác mật khẩu hiện tại. Đổi thành công sẽ yêu cầu đăng nhập lại trên các thiết bị.</p>
    <form onSubmit={submit}><fieldset disabled={busy}>
      <PasswordField label="Mật khẩu hiện tại" name="currentPassword" required maxLength={72} autoComplete="current-password" />
      <PasswordField label="Mật khẩu mới" name="newPassword" required minLength={8} maxLength={72} autoComplete="new-password" />
      <PasswordField label="Xác nhận mật khẩu mới" name="confirmPassword" required maxLength={72} autoComplete="new-password" />
      <button>Đổi mật khẩu</button>
    </fieldset></form>
  </section>;
}
