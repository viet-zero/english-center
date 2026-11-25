import PasswordField from "../components/PasswordField.jsx";
import React, { useState } from 'react';
import { api } from '../services/api.js';
import PasswordRecoveryPage from './PasswordRecoveryPage.jsx';

export default function LoginPage({ onLogin }) {
  const [forgot, setForgot] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  async function submit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    setBusy(true);
    setError('');
    try {
      onLogin(await api.login(data.get('phone').trim(), data.get('password')));
    } catch (failure) {
      setError(failure.status === 401 ? 'Số điện thoại hoặc mật khẩu không đúng.' : failure.message);
    } finally {
      form.elements.password.value = '';
      setBusy(false);
    }
  }

  if (forgot) return <PasswordRecoveryPage onBack={() => setForgot(false)} />;
  return <section className="panel login login-card">
    <h1>Đăng nhập</h1>
    <form onSubmit={submit}>
      <label>Số điện thoại<input name="phone" type="tel" inputMode="numeric" autoComplete="username" required pattern="[0-9]{9,15}" maxLength={15} /></label>
      <PasswordField label="Mật khẩu" name="password" autoComplete="current-password" required />
      <button type="button" className="login-forgot" disabled={busy} onClick={() => setForgot(true)}>Quên mật khẩu?</button>
      {error && <p role="alert">{error}</p>}
      <button className="login-submit" disabled={busy}>{busy ? 'Đang đăng nhập…' : 'Đăng nhập'}</button>
    </form>

  </section>;
}
