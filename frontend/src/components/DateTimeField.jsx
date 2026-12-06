import React, { useEffect, useId, useRef, useState } from 'react';

function parseDateTime(raw, time) {
  const match = /^(\d{2})\/(\d{2})\/(\d{4})(?:\s+(\d{2}):(\d{2}))?$/.exec(raw.trim());
  if (!match || (time && !match[4]) || (!time && match[4])) return '';
  const [, day, month, year, hour = '00', minute = '00'] = match;
  const date = new Date(Number(year), Number(month) - 1, Number(day), Number(hour), Number(minute));
  if (date.getFullYear() !== Number(year) || date.getMonth() + 1 !== Number(month)
    || date.getDate() !== Number(day) || date.getHours() !== Number(hour) || date.getMinutes() !== Number(minute)) return '';
  return year + '-' + month + '-' + day + (time ? 'T' + hour + ':' + minute : '');
}

export default function DateTimeField({ label, name, initial = '', time = true, min, minMessage, onChange }) {
  const id = useId();
  const native = useRef(null);
  const [value, setValue] = useState(initial.replace(' ', 'T').slice(0, time ? 16 : 10));
  const format = iso => iso ? iso.slice(0, 10).split('-').reverse().join('/') + (time ? ' ' + iso.slice(11, 16) : '') : '';
  const [draft, setDraft] = useState(() => format(value));
  const textInput = useRef(null);
  const tooEarly = Boolean(value && min && value < min);
  const error = tooEarly ? minMessage : draft && !value ? 'Ngày hoặc giờ chưa đúng định dạng.' : '';
  useEffect(() => { textInput.current?.setCustomValidity(error); }, [error]);
  function openCalendar() {
    try { native.current.showPicker(); } catch { native.current.focus(); }
  }
  function commit(iso) {
    setValue(iso);
    onChange?.(iso);
  }
  const weekday = value && new Date(value.slice(0, 10) + 'T12:00').toLocaleDateString('vi-VN', { weekday: 'long' });
  return <div className="date-time-field">
    <label htmlFor={id}>{label}</label>
    <div className="action-row">
      <input ref={textInput} id={id} onDoubleClick={openCalendar} aria-invalid={tooEarly || undefined} aria-describedby={tooEarly ? id + "-error" : undefined} value={draft} required placeholder={time ? 'dd/mm/yyyy hh:mm' : 'dd/mm/yyyy'}
        onChange={event => {
          const text = event.currentTarget.value;
          const iso = parseDateTime(text, time);
          setDraft(text); commit(iso);
        }} />
      <div className="date-time-calendar">
        <span aria-hidden="true">▦</span>
        <input ref={native} min={min} type={time ? 'datetime-local' : 'date'} aria-label={'Mở lịch cho ' + label} value={value}
          onClick={openCalendar}
          onChange={event => {
            const iso = event.target.value;
            setDraft(format(iso)); commit(iso);
          }} />
      </div>
    </div>
    {name && <input type="hidden" name={name} value={tooEarly ? '' : value} />}
    {tooEarly && <small id={id + "-error"} role="alert">{minMessage}</small>}
    {weekday && <small>{weekday}</small>}
  </div>;
}
