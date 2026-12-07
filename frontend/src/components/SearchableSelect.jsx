import React, { useEffect, useId, useRef, useState } from 'react';
import './SearchableSelect.css';

export const normalizeSearch = value =>
  String(value ?? '').trim().toLowerCase().normalize('NFD').replace(/\p{Diacritic}/gu, '').replaceAll('đ', 'd');

export default function SearchableSelect({
  label, options, value, onChange, name, required, disabled,
  placeholder = 'Gõ để tìm hoặc chọn', onQueryChange, clearOnEmpty = false, pending, emptyAction, emptyText = 'Không có lựa chọn phù hợp.',
}) {
  const inputId = useId();
  const listId = inputId + '-options';
  const input = useRef(null);
  const [open, setOpen] = useState(false);
  const [draft, setDraft] = useState(null);
  const [activeIndex, setActiveIndex] = useState(-1);
  const selected = options.find(option => option.value === value);
  const term = normalizeSearch(draft);
  const matches = options.filter(option => !option.hidden && (onQueryChange ||
    normalizeSearch(option.label + ' ' + (option.search ?? '')).includes(term)));
  const choices = !required && value && !term ? [{ value: '', label: 'Bỏ lựa chọn' }, ...matches] : matches;
  const expanded = open && !disabled;
  const activeId = expanded && !pending && choices[activeIndex] ? listId + '-' + activeIndex : undefined;

  useEffect(() => {
    input.current.setCustomValidity(required && !value ? 'Vui lòng chọn một mục trong danh sách.' : '');
  }, [required, value]);

  useEffect(() => {
    if (activeId) document.getElementById(activeId)?.scrollIntoView({ block: 'nearest' });
  }, [activeId]);

  function dismiss() {
    setOpen(false);
    setDraft(null);
    setActiveIndex(-1);
    onQueryChange?.('');
  }

  function choose(choice) {
    onChange(choice.value, choice);
    dismiss();
  }

  function handleKey(event) {
    if (event.nativeEvent.isComposing) return;
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      setOpen(true);
      const next = event.key === 'ArrowDown' ? activeIndex + 1 : activeIndex - 1;
      setActiveIndex(next < 0 ? choices.length - 1 : Math.min(next, choices.length - 1));
    } else if (event.key === 'Escape' && expanded) {
      event.preventDefault();
      dismiss();
    } else if (event.key === 'Enter' && expanded) {
      event.preventDefault();
      if (!pending && choices[activeIndex]) choose(choices[activeIndex]);
    }
  }

  return <div className="searchable-select" onBlur={event => {
    if (!event.currentTarget.contains(event.relatedTarget)) dismiss();
  }}>
    <label htmlFor={inputId}>{label}</label>
    <div className="searchable-select-field">
      <input id={inputId} ref={input} role="combobox" aria-autocomplete="list"
        aria-expanded={expanded} aria-controls={listId} aria-activedescendant={activeId}
        autoComplete="off" placeholder={placeholder} value={expanded && draft !== null ? draft : selected?.label ?? ''}
        required={required} disabled={disabled} onFocus={event => {
          setOpen(true);
          event.currentTarget.select();
        }} onClick={() => setOpen(true)}
        onKeyDown={handleKey}
        onChange={event => {
          setOpen(true);
          setDraft(event.target.value);
          setActiveIndex(-1);
          onQueryChange?.(event.target.value);
          if (clearOnEmpty && value && !event.target.value.trim()) onChange('', { value: '' });
        }} />
      <span aria-hidden="true">▾</span>
    </div>
    {name && <input type="hidden" name={name} value={value} disabled={disabled} />}
    <div className="searchable-select-menu" hidden={!expanded}>
      <ul id={listId} role="listbox" aria-label={label} aria-busy={pending || undefined}>
        {!pending && choices.map((choice, index) => <li key={choice.value} id={listId + '-' + index}
          role="option" aria-selected={index === activeIndex || (activeIndex < 0 && value === choice.value)}
          onMouseDown={event => event.preventDefault()} onClick={() => choose(choice)}>{choice.label}</li>)}
      </ul>
      {(pending || !choices.length) && <p role="status">{pending ? 'Đang tìm…' : emptyText}</p>}
      {!pending && emptyAction}
    </div>
  </div>;
}
