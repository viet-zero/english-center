import React, { useEffect, useState } from 'react';

export const PAYMENT_WINDOW_MS = 5 * 60 * 1000;

export default function PaymentCountdown({ deadline, onExpire, busy = false }) {
  const [now, setNow] = useState(Date.now);
  const seconds = Math.max(0, Math.ceil((deadline - now) / 1000));

  useEffect(() => {
    const update = () => setNow(Date.now());
    update();
    const timer = setInterval(update, 250);
    return () => clearInterval(timer);
  }, [deadline]);

  useEffect(() => {
    if (seconds === 0 && !busy) onExpire();
  }, [seconds, busy, onExpire]);

  const remaining = [Math.floor(seconds / 60), seconds % 60].map(value => String(value).padStart(2, '0')).join(':');
  return <p>Đơn tự hủy sau <strong>{remaining}</strong> nếu chưa xác nhận.</p>;
}
