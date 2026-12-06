import React, { useEffect, useState } from 'react';
import { api } from '../services/api.js';

export function useActiveCashShift(enabled, onError) {
  const [status, setStatus] = useState(null);
  useEffect(() => {
    if (!enabled) return;
    let active = true;
    const refresh = () => api.activeCashShift()
      .then(result => { if (active) setStatus(result.has_active_shift); })
      .catch(error => { if (active) { setStatus(null); onError(error); } });
    refresh();
    const timer = setInterval(refresh, 10000);
    return () => { active = false; clearInterval(timer); };
  }, [enabled, onError]);
  return status;
}

export function ShiftWarning({ status, onOpenShift }) {
  if (status === true) return null;
  return <div className="notice" role="status">
    <p>{status === false
      ? 'Bạn chưa mở ca thu tiền! Vui lòng mở ca thu tiền trước khi thực hiện thu/chi tiền mặt.'
      : 'Đang kiểm tra trạng thái ca thu tiền.'}</p>
    <button type="button" className="secondary" onClick={onOpenShift}>Đến Ca thu tiền</button>
  </div>;
}
