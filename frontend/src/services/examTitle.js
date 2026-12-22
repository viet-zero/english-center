export const examTitle = value => (value ?? '').replaceAll('Gi?a k?', 'Giữa kỳ')
  .replaceAll('Cu?i k?', 'Cuối kỳ');
