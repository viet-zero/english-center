import React, { useEffect, useState } from 'react';
import { api } from '../services/api.js';

export default function HeaderIdentity({ user, role, label }) {
  const [imageFailed, setImageFailed] = useState(false);
  const [shift, setShift] = useState(null);
  const name = user.fullName?.trim() || 'Tài khoản';
  const parts = name.split(/\s+/);
  const initials = parts.slice(-2).reverse().map(word => [...word][0]).join('').toLocaleUpperCase('vi');
  useEffect(() => {
    if (!['TRAINING_STAFF', 'ACCOUNTANT'].includes(role)) return;
    let active = true;
    const refresh = () => api.headerShift().then(result => {
      if (active) setShift(result.has_active_shift);
    }).catch(() => { if (active) setShift(null); });
    refresh();
    const timer = setInterval(refresh, 10000);
    return () => { active = false; clearInterval(timer); };
  }, [role]);
  return <>
    {shift !== null && <span className={'header-shift ' + (shift ? 'open' : '')}>
      Ca tiền mặt: {shift ? 'Đang mở' : 'Chưa mở'}
    </span>}
    <div className="header-identity">
      {user.avatarUrl && !imageFailed ? <img className="header-avatar" alt="" src={user.avatarUrl}
        onError={() => setImageFailed(true)} /> : <span className="header-avatar" aria-hidden="true">{initials}</span>}
      <div><strong>{name}</strong><small>{label}</small></div>
    </div>
  </>;
}
