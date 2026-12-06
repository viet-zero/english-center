import React from 'react';

export default function NumericInput({ min = 0, ...props }) {
  return <input {...props} type="number" min={min}
    onKeyDown={event => {
      if (['-', '+', 'e', 'E'].includes(event.key) && !event.ctrlKey && !event.metaKey) event.preventDefault();
    }}
    onPaste={event => {
      if (/[+eE-]/.test(event.clipboardData.getData('text'))) event.preventDefault();
    }}
    onInput={event => {
      if (event.currentTarget.valueAsNumber < 0) event.currentTarget.value = '';
    }} />;
}
