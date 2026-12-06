import React, { useId, useState } from 'react';

export default function PasswordField({ label, ...input }) {
  const id = useId();
  const [shown, setShown] = useState(false);
  return <div className="password-field">
    <label htmlFor={id}>{label}</label>
    <div className="password-control">
      <input {...input} id={id} type={shown ? 'text' : 'password'} />
      <button type="button" className="password-eye" aria-controls={id}
        aria-label={(shown ? 'Ẩn ' : 'Hiện ') + label.toLowerCase()}
        onClick={() => setShown(value => !value)}>
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true">
          <path d="M2 12s3.6-6 10-6 10 6 10 6-3.6 6-10 6-10-6-10-6Z" />
          <circle cx="12" cy="12" r="2.5" />
          {shown && <path d="m4 4 16 16" />}
        </svg>
      </button>
    </div>
  </div>;
}
