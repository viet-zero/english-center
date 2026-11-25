import DateTimeField from '../components/DateTimeField.jsx';
import ActionDialog from '../components/ActionDialog.jsx';
import React, { useEffect, useState } from 'react';
import SearchableSelect from '../components/SearchableSelect.jsx';
import { api } from '../services/api.js';

const shifts = [
  ['MORNING', 'Ca sáng · 08:30–11:30'],
  ['AFTERNOON', 'Ca chiều · 13:30–16:30'],
  ['EVENING', 'Ca tối · 18:00–20:00'],
];

export default function RoomSchedulingPage({ onError }) {
  const [classes, setClasses] = useState([]);
  const [classId, setClassId] = useState('');
  const [day, setDay] = useState(() => new Date().toLocaleDateString('sv-SE'));
  const [shift, setShift] = useState('');
  const [rooms, setRooms] = useState([]);
  const [roomId, setRoomId] = useState('');
  const [busy, setBusy] = useState(false);
  const [loadingRooms, setLoadingRooms] = useState(false);
  const [revision, setRevision] = useState(0);
  const [confirming, setConfirming] = useState(false);
  const [saved, setSaved] = useState(false);
  const [conflict, setConflict] = useState(null);
  const [connected, setConnected] = useState(false);
  const classroom = classes.find(item => item.id === classId);
  const roomRows = rooms.filter(room => !classroom || Number(room.capacity) >= Number(classroom.max_students));

  useEffect(() => {
    let active = true;
    api.schedulingClasses().then(rows => { if (active) setClasses(rows); })
      .catch(error => { if (active) onError(error); });
    return () => { active = false; };
  }, [onError]);

  useEffect(() => {
    if (!day) return;
    let active = true;
    setLoadingRooms(true);
    Promise.all(shifts.map(async ([key]) => [key, await api.schedulingRooms(day, key)]))
      .then(results => {
        if (!active) return;
        const byShift = Object.fromEntries(results.map(([key, rows]) => [key, new Map(rows.map(row => [row.id, row]))]));
        setRooms(results[0][1].map(room => ({
          ...room, bookings: Object.fromEntries(shifts.map(([key]) => [key, byShift[key].get(room.id)])),
        })));
      })
      .catch(error => { if (active) onError(error); })
      .finally(() => { if (active) setLoadingRooms(false); });
    return () => { active = false; };
  }, [day, revision, onError]);

  useEffect(() => {
    if (!day) return;
    let socket;
    let timer;
    let active = true;

    function connect() {
      const protocol = location.protocol === 'https:' ? 'wss:' : 'ws:';
      socket = new WebSocket(protocol + '//' + location.host + '/api/training/room-updates');
      socket.onopen = () => {
        if (!active) return;
        setConnected(true);
        setRevision(value => value + 1);
      };
      socket.onmessage = event => {
        if (active && event.data === day) setRevision(value => value + 1);
      };
      socket.onclose = () => {
        if (!active) return;
        setConnected(false);
        timer = setTimeout(connect, 3000);
      };
    }

    connect();
    return () => {
      active = false;
      setConnected(false);
      clearTimeout(timer);
      socket?.close();
    };
  }, [day]);

  useEffect(() => {
    if (!roomId || busy || loadingRooms) return;
    if (rooms.some(room => room.id === roomId && room.bookings[shift]?.booked_classes)) {
      setRoomId('');
      setConflict({ roomId, shift });
    }
  }, [rooms, roomId, shift, busy, loadingRooms]);

  function changeSlot(update, value) {
    setConflict(null);
    update(value);
    setRooms([]);
    setRoomId('');
    setSaved(false);
    onError(null);
  }

  async function save() {
    setConflict(null);
    setBusy(true);
    setSaved(false);
    onError(null);
    try {
      await api.scheduleRoom({ classId, roomId, day, shift });
      setSaved(true);
      setConfirming(false);
    } catch (error) {
      onError(error);
    } finally {
      setConfirming(false);
      setRoomId('');
      setRooms([]);
      setRevision(value => value + 1);
      setBusy(false);
    }
  }

  return <section className="panel">
    <h1>Xếp phòng học</h1>
    {day && <p>{connected ? 'Đang cập nhật phòng trực tiếp' : 'Đang kết nối cập nhật phòng…'}</p>}
    {conflict && <p role="alert" className="notice">Phòng vừa được xếp. Vui lòng chọn phòng khác.</p>}
    <div>
      <fieldset disabled={busy}>
        <div className="fields">
          <SearchableSelect label="Lớp học" value={classId} placeholder="Gõ mã lớp" onChange={value => {
            setClassId(value);
            const next = classes.find(item => item.id === value);
            const today = new Date().toLocaleDateString('sv-SE');
            setDay(next && (today < next.start_date || today > next.end_date) ? next.start_date : today);
            setLoadingRooms(false);
            changeSlot(setRoomId, '');
            setRevision(value => value + 1);
          }} required disabled={busy} options={classes.map(item => ({
            value: item.id, label: item.class_code + ' · ' + item.max_students + ' học viên',
          }))} />
          {classroom && <DateTimeField key={classId} label="Ngày học" time={false} initial={day}
            onChange={nextDay => {
              if (nextDay === day) return;
              setLoadingRooms(Boolean(nextDay));
              changeSlot(setDay, nextDay);
            }} />}
        </div>
        {day && loadingRooms && <p role="status">Đang tải phòng…</p>}
        {day && !loadingRooms && roomRows.length === 0 && <p>Chưa có phòng đủ sức chứa.</p>}
        {day && !loadingRooms && roomRows.length > 0 && <div className="table-scroll" tabIndex={0} aria-label="Lưới xếp phòng">
          <table className="room-grid">
            <thead><tr><th scope="col">Phòng học</th>{shifts.map(([key, label]) =>
              <th key={key} scope="col">{label}</th>)}</tr></thead>
            <tbody>{roomRows.map(room => <tr key={room.id}>
              <th scope="row">{room.name}<small>{room.capacity} chỗ</small></th>
              {shifts.map(([key, label]) => {
                const booking = room.bookings[key]?.booked_classes;
                const staffCodes = room.bookings[key]?.booked_by_codes;
                const reason = room.status !== 'AVAILABLE' ? 'Bảo trì' : '';
                const selected = roomId === room.id && shift === key;
                const justBooked = booking && conflict?.roomId === room.id && conflict.shift === key;
                const text = booking || reason || (selected ? 'Đã chọn' : 'Trống');
                return <td key={key}>
                  <button type="button" className="room-slot" disabled={Boolean(!classroom || reason || booking)}
                    data-state={justBooked ? 'conflict' : booking ? 'booked' : reason ? 'unavailable' : 'free'}
                    aria-pressed={selected} aria-label={room.name + ', ' + label + ', ' + text + (staffCodes ? ', Người xếp: ' + staffCodes : '')}
                    onClick={() => { setRoomId(room.id); setShift(key); setSaved(false); setConflict(null); }}>
                    {text}{booking && staffCodes && <small>Người xếp: {staffCodes}</small>}
                  </button>
                </td>;
              })}
            </tr>)}</tbody>
          </table>
        </div>}
        <button type="button" disabled={!classId || !day || !roomId || loadingRooms} onClick={() => setConfirming(true)}>Xếp lớp vào phòng</button>
      </fieldset>
    </div>
    {confirming && <ActionDialog title="Xác nhận xếp phòng" busy={busy} onClose={() => setConfirming(false)}>
      <p>{classroom?.class_code} · {roomRows.find(room => room.id === roomId)?.name} · {day} · {shifts.find(item => item[0] === shift)?.[1]}</p>
      <button type="button" disabled={busy || !roomId} onClick={save}>Xác nhận xếp phòng</button>
    </ActionDialog>}
    {saved && <p role="status">Đã xếp phòng. Buổi học đã có trên thời khóa biểu.</p>}
  </section>;
}
