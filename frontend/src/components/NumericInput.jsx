import React, { useId, useState } from 'react';

export default function NumericInput({ min = 0, enforceMax = true, onInput, onChange, onBlur, onKeyDown, onPaste, onValidityChange, ...props }) {
  const [error,setError]=useState('');
  const errorId=useId();
  const limitMessage=props.max!=null ? `Giá trị phải từ ${min} đến ${props.max}.` : `Giá trị phải từ ${min} trở lên.`;
  function invalid(raw) {
    return raw!=='' && (/[eE+\-]/.test(raw) || !Number.isFinite(Number(raw)) || Number(raw)<0 || enforceMax && props.max!=null && Number(raw)>Number(props.max));
  }
  return <><input {...props} type="number" min={min} aria-invalid={error ? true : props['aria-invalid']}
    aria-describedby={[props['aria-describedby'],error ? errorId : ''].filter(Boolean).join(' ') || undefined}
    onKeyDown={event=>{if(['-','+','e','E'].includes(event.key) && !event.ctrlKey && !event.metaKey)event.preventDefault();onKeyDown?.(event);}}
    onPaste={event=>{
      if(invalid(event.clipboardData.getData('text').trim())) {
        event.preventDefault();event.currentTarget.value='';event.currentTarget.setCustomValidity(limitMessage);setError(limitMessage);onValidityChange?.(false);onChange?.(event);
      }
      onPaste?.(event);
    }}
    onInput={event=>{
      if(invalid(event.currentTarget.value)){event.currentTarget.value='';event.currentTarget.setCustomValidity(limitMessage);setError(limitMessage);onValidityChange?.(false);}
      else {event.currentTarget.setCustomValidity('');setError('');onValidityChange?.(event.currentTarget.validity.valid);}
      onInput?.(event);
    }}
    onChange={event=>{if(invalid(event.currentTarget.value)){event.currentTarget.value='';setError(limitMessage);}onChange?.(event);}}
    onBlur={event=>{const input=event.currentTarget;if(input.value!=='' && !input.validity.valid)setError(input.validity.stepMismatch?`Giá trị phải đúng bước ${props.step ?? 1}. ${limitMessage}`:limitMessage);onBlur?.(event);}}
  />{error && <small id={errorId} className="numeric-input-error" role="alert">{error}</small>}</>;
}
