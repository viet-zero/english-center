import studyShifts from '../../../src/main/resources/study-shifts.json';
import ActionDialog from '../components/ActionDialog.jsx';
import React, { useEffect, useState } from 'react';
import SearchableSelect from '../components/SearchableSelect.jsx';
import { api } from '../services/api.js';

const daysOfWeek = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
const vietnameseDate = value => value.split('-').reverse().join('/');

export default function RoomSchedulingPage({ onError }) {
  const [classes, setClasses] = useState([]);
  const [classId, setClassId] = useState('');
  const [total, setTotal] = useState('24');
  const [days, setDays] = useState(['MONDAY', 'WEDNESDAY', 'FRIDAY']);
  const [shift, setShift] = useState('MORNING');
  const [preview, setPreview] = useState(null);
  const [roomId, setRoomId] = useState('');
  const [busy, setBusy] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [revision, setRevision] = useState(0);
  const [rooms, setRooms] = useState(null);
  const [roomEditor, setRoomEditor] = useState(null);
  const [catalogError, setCatalogError] = useState('');

  useEffect(() => {
    const controller = new AbortController();
    api.roomCatalog(controller.signal).then(items => {
      if (!controller.signal.aborted) setRooms(items);
    }).catch(failure => {
      if (!controller.signal.aborted) setCatalogError(failure.message);
    });
    return () => controller.abort();
  }, [revision]);

  async function saveRoom(event) {
    event.preventDefault();
    if (busy) return;
    const form = new FormData(event.currentTarget);
    setBusy(true);
    setCatalogError('');
    try {
      if (roomEditor.id) await api.deleteRoom(roomEditor.id);
      else await api.createRoom({ name: form.get('name').trim(), capacity: Number(form.get('capacity')) });
      setMessage(roomEditor.id ? 'Đã xóa phòng.' : 'Đã thêm phòng.');
      setRoomEditor(null);
      setPreview(null);
      setRevision(value => value + 1);
    } catch (failure) {
      setCatalogError(failure.message);
    } finally {
      setBusy(false);
    }
  }
  const valid = classId && Number.isInteger(Number(total)) && Number(total) >= 1 && Number(total) <= 365 && days.length;

  useEffect(() => {
    let active = true;
    api.schedulingClasses().then(items => { if (active) setClasses(items); })
      .catch(failure => { if (active) onError(failure); });
    return () => { active = false; };
  }, [onError]);

  useEffect(() => {
    if (!valid) return;
    const controller = new AbortController();
    api.roomSessionOptions({ classId, total, days: days.join(','), shift }, controller.signal)
      .then(result => {
        if (controller.signal.aborted) return;
        setPreview(result);
        setRoomId(current => result.rooms.some(room => room.id === current) ? current : '');
      })
      .catch(failure => { if (!controller.signal.aborted) setError(failure.message); });
    return () => controller.abort();
  }, [classId, total, days, shift, valid, revision]);

  useEffect(() => {
    if (!classId) return;
    let active = true;
    let socket;
    let reconnect;
    let refresh;
    function connect() {
      const protocol = location.protocol === 'https:' ? 'wss:' : 'ws:';
      socket = new WebSocket(protocol + '//' + location.host + '/api/training/room-updates');
      socket.onopen = socket.onmessage = () => {
        if (!active) return;
        clearTimeout(refresh);
        refresh = setTimeout(() => setRevision(value => value + 1), 250);
      };
      socket.onclose = () => { if (active) reconnect = setTimeout(connect, 3000); };
    }
    connect();
    return () => {
      active = false;
      clearTimeout(reconnect);
      clearTimeout(refresh);
      socket?.close();
    };
  }, [classId]);

  function change(set, value) {
    setPreview(null);
    setRoomId('');
    setMessage('');
    setError('');
    set(value);
  }

  async function save() {
    setBusy(true);
    setError('');
    try {
      const { dates } = await api.scheduleRoomSessions({ classId, roomId, total: Number(total), days, shift });
      setMessage('Đã xếp phòng cho ' + dates.length + ' buổi. Buổi cuối ngày ' + vietnameseDate(dates.at(-1)) + '.');
    } catch (failure) {
      setError(failure.message);
      setPreview(null);
      setRoomId('');
      setRevision(value => value + 1);
    } finally {
      setConfirming(false);
      setBusy(false);
    }
  }

  return <section className="panel">
    <h1>Xếp phòng học</h1>
    <section className="detail-section">
      <div className="action-row">
        <h2>Danh sách phòng học</h2>
        <button type="button" disabled={busy} onClick={() => { setCatalogError(''); setRoomEditor({}); }}>Thêm phòng</button>
      </div>
      {catalogError && !roomEditor && <p role="alert">{catalogError}</p>}
      {!rooms ? (!catalogError && <p role="status">Đang tải phòng học…</p>)
        : !rooms.length ? <p>Chưa có phòng học.</p> : <div className="table-scroll"><table className="orders-table">
          <thead><tr><th scope="col">Phòng</th><th scope="col">Sức chứa</th><th scope="col">Thao tác</th></tr></thead>
          <tbody>{rooms.map(room => <tr key={room.id}>
            <td>{room.name}</td><td>{room.capacity} chỗ</td>
            <td>{room.assigned ? 'Đã có lịch' : <button type="button" className="outline" disabled={busy}
              onClick={() => { setCatalogError(''); setRoomEditor(room); }}>Xóa phòng</button>}</td>
          </tr>)}</tbody>
        </table></div>}
    </section>
    {roomEditor && <ActionDialog title={roomEditor.id ? 'Xóa phòng' : 'Thêm phòng học'}
      busy={busy} onClose={() => { setRoomEditor(null); setCatalogError(''); }}>
      <form onSubmit={saveRoom}>
        {roomEditor.id ? <p>Xóa phòng <strong>{roomEditor.name}</strong> khỏi danh mục?</p> : <>
          <label>Tên phòng<input name="name" required maxLength={100} /></label>
          <label>Sức chứa<input name="capacity" type="number" required min={1} max={2147483647} /></label>
        </>}
        {catalogError && <p role="alert">{catalogError}</p>}
        <button type="submit" disabled={busy}>{roomEditor.id ? 'Xác nhận xóa' : 'Lưu phòng'}</button>
      </form>
    </ActionDialog>}
    <fieldset disabled={busy}>
      <div className="fields">
        <SearchableSelect label="Lớp học" value={classId} onChange={value => change(setClassId, value)}
          options={classes.map(item => ({ value: item.id, label: item.class_code }))} />
        <label>Tổng số buổi học<input type="number" min="1" max="365" value={total}
          onChange={event => change(setTotal, event.target.value)} /></label>
        <label>Ca học<select value={shift} onChange={event => change(setShift, event.target.value)}>
          {Object.entries(studyShifts).map(([key, item]) => <option key={key} value={key}>{item.label} · {item.start}–{item.end}</option>)}
        </select></label>
      </div>
      <fieldset><legend>Lịch học tuần</legend><div className="action-row">
        {daysOfWeek.map((day, index) => <label className="check" key={day}>
          <input type="checkbox" checked={days.includes(day)} onChange={event => change(setDays,
            event.target.checked ? [...days, day] : days.filter(value => value !== day))} />
          {index === 6 ? 'Chủ nhật' : 'Thứ ' + (index + 2)}
        </label>)}
      </div></fieldset>
      {Boolean(valid) && !preview && !error && <p role="status">Đang kiểm tra phòng trống…</p>}
      {preview && <>
        <p>{preview.dates.length} buổi · {vietnameseDate(preview.dates[0])} – {vietnameseDate(preview.dates.at(-1))}</p>
        {preview.rooms.length ? <SearchableSelect label="Phòng trống cho toàn bộ lịch" value={roomId}
          onChange={setRoomId} options={preview.rooms.map(room => ({
            value: room.id, label: room.name + ' · ' + room.capacity + ' chỗ',
          }))} /> : <p>Không có phòng đủ chỗ và trống trong toàn bộ lịch đã chọn.</p>}
      </>}
      <button type="button" disabled={!roomId || !preview} onClick={() => setConfirming(true)}>Xếp lớp vào phòng</button>
    </fieldset>
    {error && <p className="notice" role="alert">{error}</p>}
    {message && <p role="status">{message}</p>}
    {confirming && <ActionDialog title="Xác nhận xếp phòng" busy={busy} onClose={() => setConfirming(false)}>
      <p>{classes.find(item => item.id === classId)?.class_code} · {preview?.rooms.find(room => room.id === roomId)?.name} · {total} buổi</p>
      <button type="button" disabled={busy || !roomId} onClick={save}>Xác nhận xếp phòng</button>
    </ActionDialog>}
  </section>;
}
