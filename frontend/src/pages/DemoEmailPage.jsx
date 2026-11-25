import React, { useCallback, useEffect, useState } from 'react';
import PaginatedTable from '../components/PaginatedTable.jsx';
import { api } from '../services/api.js';

export default function DemoEmailPage({ onError }) {
  const [items, setItems] = useState([]);
  const [disabled, setDisabled] = useState(false);
  const [busy, setBusy] = useState(true);
  const [loaded, setLoaded] = useState(false);

  const refresh = useCallback(async (active = () => true) => {
    setBusy(true);
    setLoaded(false);
    onError(null);
    try {
      const rows = await api.passwordResetEmails();
      if (!active()) return;
      setItems(rows);
      setDisabled(false);
      setLoaded(true);
    } catch (error) {
      if (active()) {
        if (error.status === 404) setDisabled(true);
        else onError(error);
      }
    } finally {
      if (active()) setBusy(false);
    }
  }, [onError]);
  useEffect(() => {
    let mounted = true;
    refresh(() => mounted);
    return () => { mounted = false; };
  }, [refresh]);

  return <section className="panel">
    <h1>Hộp thư khôi phục demo</h1>
    <p>Dùng để thử chức năng Quên mật khẩu. Khi bật chế độ demo, liên kết đặt lại mật khẩu xuất hiện ở đây thay cho email gửi đến người dùng.</p>
    <button disabled={busy} onClick={() => refresh()}>Tải lại hộp thư demo</button>
    {busy && <p role="status">Đang tải hộp thư…</p>}
    {!busy && disabled && <p>Máy chủ đang tắt chế độ email demo.</p>}
    {!busy && loaded && <PaginatedTable label="Hộp thư khôi phục demo" rows={items} empty="Chưa có email khôi phục."
      columns={['Người nhận', 'Tiêu đề', 'Hết hạn', 'Trạng thái', 'Thao tác']}
      renderRow={item => <tr key={item.id}>
        <td>{item.recipient}</td>
        <td>{item.subject}</td>
        <td>{item.expiresAt ? new Date(item.expiresAt).toLocaleString('vi-VN') : 'Khi dùng hoặc yêu cầu mã mới'}</td>
        <td>{item.valid ? 'Còn hiệu lực' : 'Đã hết hiệu lực'}</td>
        <td>{item.valid ? <a href={item.resetUrl} target="_blank" rel="noreferrer">Mở liên kết đặt lại mật khẩu</a> : '—'}</td>
      </tr>} />}
  </section>;
}
