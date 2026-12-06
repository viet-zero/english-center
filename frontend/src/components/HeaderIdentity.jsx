import React, { useState } from 'react';

export default function HeaderIdentity({ user, label }) {
  const [imageFailed, setImageFailed] = useState(false);
  const name = user.fullName?.trim() || 'Tài khoản';
  const parts = name.split(/\s+/);
  const initials = parts.slice(-2).reverse().map(word => [...word][0]).join('').toLocaleUpperCase('vi');
  return <div className="header-identity">
      {user.avatarUrl && !imageFailed ? <img className="header-avatar" alt="" src={user.avatarUrl}
        onError={() => setImageFailed(true)} /> : <span className="header-avatar" aria-hidden="true">{initials}</span>}
      <div><strong>{name}</strong><small>{label}</small></div>
  </div>;
}
