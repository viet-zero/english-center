import React, { useEffect, useState } from 'react';

import { api } from '../services/api.js';

export default function EligibleStudents({ course, classroom, canAdd, onPlaced }) {
  const [items, setItems] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [page, setPage] = useState(1);
  const [excluded, setExcluded] = useState([]);
  const [placed, setPlaced] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    setItems(null);
    api.placementExclusions(course.id, classroom.id, controller.signal).then(rows => { if (!controller.signal.aborted) setExcluded(rows); }).catch(failure => { if (!controller.signal.aborted) setError(failure.message); });
    api.placementQueue(course.id, classroom.id, controller.signal)
      .then(rows => { if (!controller.signal.aborted) setItems(rows); })
      .catch(failure => { if (!controller.signal.aborted) setError(failure.message); });
    return () => controller.abort();
  }, [course.id, classroom.id, placed]);

  async function assign(row) {
    setBusy(true);
    setError('');
    try {
      await api.assignClass(row.id,row.classId,classroom.id);
      setPage(1);
      setPlaced(count => count + 1);
      onPlaced();
    } catch (failure) { setError(failure.message); }
    finally { setBusy(false); }
  }

  const visibleItems = items?.slice((page - 1) * 20, page * 20);

  return <section><h2>Học viên phù hợp của khóa {course.name}</h2>
    {error && <p className="notice" role="alert">{error}</p>}
    {placed > 0 && <p role="status">Đã xếp {placed} học viên vào lớp.</p>}
    {!items && !error && <p role="status">Đang tải danh sách…</p>}
    {items?.length === 0 && <p>Không có học viên đủ điều kiện vào lớp này.</p>}
    {excluded.length > 0 && <details open={!items?.length}><summary>Học viên đang chờ chưa thể thêm ({excluded.length})</summary>
      <ul>{excluded.map(row => <li key={row.id}>{row.fullName} · {row.reason}</li>)}</ul></details>}
    {items?.length > 0 && <div className="table-scroll"><table className="orders-table">
      <thead><tr><th>Học viên</th><th>Ca mong muốn</th><th>Thao tác</th></tr></thead>
      <tbody>{visibleItems.map(row => <tr key={row.id}><td>{row.fullName}</td>
        <td>{{ MORNING: 'Ca sáng', AFTERNOON: 'Ca chiều', EVENING: 'Ca tối' }[row.preferredShift] ?? '—'}</td>
        <td><button type="button" className="outline" disabled={busy || !canAdd}
          onClick={() => assign(row)}>Thêm vào lớp</button></td>
      </tr>)}</tbody>
    </table></div>}
    {items?.length > 20 && <div className="action-row">
      <button type="button" disabled={busy || page === 1} onClick={() => setPage(page - 1)}>Trang trước</button>
      <span>Trang {page}</span>
      <button type="button" disabled={busy || page * 20 >= items.length} onClick={() => setPage(page + 1)}>Trang sau</button>
    </div>}
  </section>;
}
