import React, { useEffect, useRef, useState } from 'react';
import { api } from '../services/api.js';

const normalize = value => String(value).toLowerCase().normalize('NFD')
  .replace(/\p{Diacritic}/gu, '').replaceAll('đ', 'd').trim();

function matches(text, term) {
  const haystack = normalize(text);
  if (haystack.includes(term)) return true;
  if (term.length < 4 || /\d/.test(term)) return false;
  return haystack.split(/\s+/).some(word => {
    if (Math.abs(word.length - term.length) > 1) return false;
    const [shorter, longer] = word.length <= term.length ? [word, term] : [term, word];
    let start = 0;
    while (start < shorter.length && shorter[start] === longer[start]) start++;
    return shorter.slice(start + (shorter.length === longer.length ? 1 : 0)) === longer.slice(start + 1);
  });
}

export default function GlobalSearch({ role, user, onNavigate, onOrder }) {
  const wrapper = useRef(null);
  const input = useRef(null);
  const [open, setOpen] = useState(false);
  const [term, setTerm] = useState('');
  const [groups, setGroups] = useState([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(false);
  const student = role === 'STUDENT';
  const staff = ['TRAINING_STAFF', 'ACCOUNTANT'].includes(role);

  function show() {
    setOpen(true);
    input.current.focus();
  }

  useEffect(() => {
    function shortcut(event) {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault();
        show();
      }
    }
    window.addEventListener('keydown', shortcut);
    return () => window.removeEventListener('keydown', shortcut);
  }, []);

  useEffect(() => {
    setGroups([]);
    setError(false);
    const raw = term.trim();
    if (!open || raw.length < 2) { setBusy(false); return; }
    const controller = new AbortController();
    const normalized = normalize(raw);
    setBusy(true);
    const timer = setTimeout(async () => {
      try {
        if (staff) {
          const result = await api.staffSearch(raw, controller.signal);
          if (controller.signal.aborted) return;
          const training = role === 'TRAINING_STAFF';
          setGroups([
            ['Học viên', result.students.map(person => ({ key: person.id, label: person.fullName,
              code: person.phone ?? person.studentCode, page: training ? 'registrations' : 'requests', id: person }))],
            ['Hóa đơn', result.invoices.map(invoice => ({ key: invoice.id, label: invoice.fullName, code: invoice.code,
              page: training ? 'registrations' : 'invoice-lookup',
              id: training ? { id: invoice.studentId, fullName: invoice.fullName, phone: invoice.phone } : invoice.code }))],
            ['Khóa học', result.courses.map(course => ({ key: course.id, label: course.name,
              page: training ? 'registrations' : 'payment', id: { courseId: course.id, courseName: course.name } }))],
          ].filter(([, rows]) => rows.length));
          return;
        }
        const [classes, orders, courses] = await Promise.all([
          api.academicClasses(student ? 'student' : 'teacher', controller.signal),
          student ? api.browseOrders({ q: raw, page: 1 }, controller.signal) : null,
          student ? api.courses() : [],
        ]);
        if (controller.signal.aborted) return;
        const items = orders?.items ?? [];
        setGroups([
          ['Lớp học', classes.filter(item => matches(item.class_code, normalized)).slice(0, 5)
            .map(item => ({ key: item.id, label: item.class_code, page: student ? 'study' : 'teach', id: item.id }))],
          ['Học viên', student && matches([user?.fullName, user?.phone ?? user?.username].join(' '), normalized)
            ? [{ key: 'self', label: user.fullName ?? user.username, code: user.phone ?? user.username, page: 'overview' }] : []],
          ['Khóa học', student ? courses.filter(course => matches(course.name + ' ' + course.id, normalized)).slice(0, 5)
            .map(course => {
              const order = items.find(item => item.courseId === course.id &&
                ['ENROLLED', 'PAID_PENDING_ASSIGNMENT', 'PAID'].includes(item.status));
              return { key: course.id, label: course.name, page: 'courses', id: { courseId: course.id }, order };
            }) : []],
          ['Đăng ký', items.slice(0, 5).map(item => ({ key: item.orderCode,
            label: item.courseName, code: item.orderCode, order: item }))],
          ['Hóa đơn', items.filter(item => item.invoiceCode).slice(0, 5).map(item => ({ key: item.invoiceId,
            label: item.courseName, code: item.invoiceCode, page: 'tuition', id: item.invoiceId }))],
        ].filter(([, items]) => items.length));
      } catch {
        if (!controller.signal.aborted) setError(true);
      } finally {
        if (!controller.signal.aborted) setBusy(false);
      }
    }, 300);
    return () => { clearTimeout(timer); controller.abort(); };
  }, [term, open, student, staff, role, user]);

  return <div className="inline-search" ref={wrapper}
    onBlur={event => { if (!wrapper.current.contains(event.relatedTarget)) setOpen(false); }}
    onKeyDown={event => { if (event.key === 'Escape') setOpen(false); }}>
      <svg className="header-search-icon" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
        <circle cx="10.5" cy="10.5" r="6" /><path d="m15 15 5 5" />
      </svg>
      <input ref={input} type="search" aria-label="Tìm kiếm" value={term} maxLength={100}
        onFocus={show} onClick={show} onChange={event => { setOpen(true); setTerm(event.target.value); }}
        placeholder={staff ? 'Học viên, hóa đơn, khóa học' : 'Tìm khóa học, lớp, hóa đơn…'} />
      <kbd className="header-search-key">Ctrl K</kbd>
      {open && <div className="inline-search-results">
      {term.trim().length < 2 && <p>Nhập ít nhất 2 ký tự.</p>}
      {busy && <p role="status">Đang tìm…</p>}
      {error && <p role="alert">Không tải được kết quả. Hãy thử lại.</p>}
      {!busy && !error && term.trim().length >= 2 && groups.length === 0 && <p>Không tìm thấy kết quả. Thử từ khóa khác.</p>}
      {groups.map(([title, items]) => <section key={title}>
        <h3>{title}</h3>
        <ul>{items.map(item => <li key={item.key}>
          <button className="secondary" onClick={() => {
            setOpen(false); setTerm('');
            if (item.order) onOrder(item.order);
            else onNavigate(item.page, item.id);
          }}>{item.label} {item.code && <code>{item.code}</code>}</button>
        </li>)}</ul>
      </section>)}
      </div>}
  </div>;
}
