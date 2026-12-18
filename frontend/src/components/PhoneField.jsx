import React from 'react';

export const phoneMessage = 'Số điện thoại phải gồm đúng 10 chữ số.';
export const validPhone = value => /^[0-9]{10}$/.test(value ?? '');

export default function PhoneField(props) {
  return <input {...props} type="tel" inputMode="numeric" required pattern="[0-9]{10}"
    minLength={10} maxLength={10} title={phoneMessage}
    onInvalid={event => event.currentTarget.setCustomValidity(phoneMessage)}
    onInput={event => { event.currentTarget.setCustomValidity(''); props.onInput?.(event); }} />;
}
