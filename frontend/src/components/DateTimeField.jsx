import React, { useEffect, useId, useRef, useState } from 'react';

import { parseDateTime, dateError } from '../services/dateInput.js';

const isoDate = value => value?.slice(0, 10) ?? '';
const shiftMonth = (date, amount) => new Date(date.getFullYear(), date.getMonth() + amount, 1, 12);

export default function DateTimeField({ label, name, initial = '', time = true, min, max, minMessage, onChange }) {
  const id = useId();
  const native = useRef(null);
  const [value, setValue] = useState(initial.replace(' ', 'T').slice(0, time ? 16 : 10));
  const format = iso => iso ? iso.slice(0, 10).split('-').reverse().join('/') + (time ? ' ' + iso.slice(11, 16) : '') : '';
  const [draft, setDraft] = useState(() => format(value));
  const [open, setOpen] = useState(false);
  const [month, setMonth] = useState(() => {
    const selected = value ? new Date(value.slice(0, 10) + 'T12:00:00') : new Date();
    return new Date(selected.getFullYear(), selected.getMonth(), 1, 12);
  });
  const textInput = useRef(null);
  const [touched,setTouched]=useState(false);
  const error=dateError(draft,time,min,max,minMessage);
  const showError=Boolean(error && (touched || /\d{1,2}\/\d{1,2}\/\d{4}/.test(draft)));
  const changeRef=useRef(onChange);changeRef.current=onChange;
  const emitted=useRef();
  useEffect(()=>{textInput.current?.setCustomValidity(error);const next=error?'':value;if(emitted.current!==next){emitted.current=next;changeRef.current?.(next);}},[error,value]);
  useEffect(() => {
    if (!open) return;
    function closeOutside(event) { if (!event.target.closest?.('.date-time-field')) setOpen(false); }
    function closeEscape(event) { if (event.key === 'Escape') setOpen(false); }
    document.addEventListener('pointerdown', closeOutside);
    document.addEventListener('keydown', closeEscape);
    return () => { document.removeEventListener('pointerdown', closeOutside); document.removeEventListener('keydown', closeEscape); };
  }, [open]);
  function commit(iso) { setValue(iso); }
  function chooseDate(date) {
    const iso = [date.getFullYear(), String(date.getMonth() + 1).padStart(2, '0'), String(date.getDate()).padStart(2, '0')].join('-');
    if (min && iso < min.slice(0, 10) || max && iso > max.slice(0,10)) return;
    setDraft(iso.split('-').reverse().join('/')); commit(iso); setOpen(false);
  }
  const currentDate = !error && value ? value.slice(0, 10) : '';
  const todayDate = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date());
  const weekday = !error && value && new Date(value.slice(0, 10) + 'T12:00').toLocaleDateString('vi-VN', { weekday: 'long' });
  const calendarStart = new Date(month.getFullYear(), month.getMonth(), 1, 12);
  const mondayOffset = (calendarStart.getDay() + 6) % 7;
  const gridStart = new Date(calendarStart); gridStart.setDate(1 - mondayOffset);
  const calendarDays = Array.from({ length: 42 }, (_, index) => { const date = new Date(gridStart); date.setDate(gridStart.getDate() + index); return date; });
  const monthTitle = new Intl.DateTimeFormat('vi-VN', { month: 'long', year: 'numeric' }).format(month);
  return <div className={'date-time-field' + (time ? '' : ' date-only-field')}>
    <label htmlFor={id}>{label}</label>
    <div className="action-row date-time-control">
      <input ref={textInput} id={id} onDoubleClick={() => time && native.current?.showPicker?.()} aria-invalid={showError || undefined} aria-describedby={showError ? id + '-error' : undefined} onBlur={()=>setTouched(true)} value={draft} required placeholder={time ? 'dd/mm/yyyy hh:mm' : 'dd/mm/yyyy'}
        onChange={event => { const text = event.currentTarget.value; const iso = parseDateTime(text, time); setDraft(text); commit(iso); if (!time && iso && !dateError(text,time,min,max,minMessage)) setMonth(new Date(iso + 'T12:00:00')); }} />
      <button type="button" className="date-time-calendar" aria-label={time ? 'Mở chọn ngày giờ' : 'Mở lịch chọn ngày'} aria-expanded={time ? undefined : open} onClick={() => time ? (native.current?.showPicker?.() ?? native.current?.focus()) : setOpen(v => !v)}>
        <span aria-hidden="true">▦</span>
      </button>
      {time && <input ref={native} className="date-time-native" type="datetime-local" min={min} max={max} value={value} onChange={event => { const iso = event.target.value; setDraft(format(iso)); commit(iso); }} />}
      {!time && open && <div className="date-picker-popover" role="dialog" aria-label={'Chọn ' + label}>
        <div className="date-picker-header"><button type="button" aria-label="Tháng trước" onClick={() => setMonth(m => shiftMonth(m, -1))}>‹</button><strong>{monthTitle}</strong><button type="button" aria-label="Tháng sau" onClick={() => setMonth(m => shiftMonth(m, 1))}>›</button></div>
        <div className="date-picker-grid date-picker-weekdays">{['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN'].map((day, i) => <span key={i}>{day}</span>)}</div>
        <div className="date-picker-grid">{calendarDays.map((day, i) => {
          const iso = [day.getFullYear(), String(day.getMonth() + 1).padStart(2, '0'), String(day.getDate()).padStart(2, '0')].join('-');
          const adjacent = day.getMonth() !== month.getMonth();
          return <button type="button" key={i} disabled={Boolean(min && iso < min.slice(0,10) || max && iso > max.slice(0,10))} className={['date-picker-day', adjacent ? 'adjacent' : '', iso === currentDate ? 'selected' : '', iso === todayDate ? 'today' : ''].filter(Boolean).join(' ')} aria-pressed={iso === currentDate} onClick={() => chooseDate(day)}>{day.getDate()}</button>;
        })}</div>
        <div className="date-picker-footer"><button type="button" onClick={() => { setDraft(''); commit(''); setOpen(false); }}>Xóa</button><button type="button" disabled={Boolean(min && todayDate < min.slice(0, 10))} onClick={() => chooseDate(new Date(todayDate + 'T12:00:00'))}>Hôm nay</button></div>
      </div>}
    </div>
    {name && <input type="hidden" name={name} value={error ? '' : value} />}
    {showError && <small id={id + '-error'} className="date-input-error" role="alert">{error}</small>}
    {weekday && <small>{weekday}</small>}
  </div>;
}
