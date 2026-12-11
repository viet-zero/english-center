export function passwordErrors(next = '', confirm = '', current = '') {
  const errors = [];
  if (next.length < 8) errors.push('Mật khẩu cần ít nhất 8 ký tự.');
  if (new TextEncoder().encode(next).length > 72) errors.push('Mật khẩu không được vượt quá 72 byte UTF-8.');
  if (!/[A-Z]/.test(next)) errors.push('Mật khẩu cần ít nhất một chữ hoa.');
  if (!/[a-z]/.test(next)) errors.push('Mật khẩu cần ít nhất một chữ thường.');
  if (!/[0-9]/.test(next)) errors.push('Mật khẩu cần ít nhất một chữ số.');
  if (next !== confirm) errors.push('Xác nhận mật khẩu phải trùng khớp.');
  if (current && next === current) errors.push('Mật khẩu mới phải khác mật khẩu hiện tại.');
  return errors;
}

export function passwordError(next, confirm) {
  return passwordErrors(next, confirm).join(' ');
}
