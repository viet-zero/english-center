export const placementHistoryLabels = {
  ASSIGN: 'Xếp lớp', TRANSFER: 'Chuyển lớp', UNASSIGN: 'Đưa về hàng chờ',
};

export function filterPlacementHistory(rows, { term = '', action = '', from = '', to = '', sort = 'newest' } = {}) {
  const query = term.trim().toLocaleLowerCase('vi');
  return rows.filter(item => {
    const date = String(item.performedAt ?? '').slice(0, 10);
    const searchable = [item.fullName,item.studentCode,item.employeeName,item.fromClassCode,item.toClassCode,item.action]
      .map(value => String(value ?? '')).join(' ').toLocaleLowerCase('vi');
    return (!action || item.action === action)
      && (!query || searchable.includes(query))
      && (!from || date >= from)
      && (!to || date <= to);
  }).sort((a, b) => {
    const order = String(a.performedAt ?? '').localeCompare(String(b.performedAt ?? ''));
    return sort === 'oldest' ? order : -order;
  });
}
