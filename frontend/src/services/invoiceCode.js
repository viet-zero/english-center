export const invoiceCode = value => {
  const digits = String(value ?? '').replace(/^HD/i, '');
  return /^\d+$/.test(digits) ? 'HD' + digits.padStart(2, '0') : '—';
};
