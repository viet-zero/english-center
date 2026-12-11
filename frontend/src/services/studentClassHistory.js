export const enrollmentStatusLabels = {
  PENDING_PAYMENT: 'Chưa thanh toán', PAID_PENDING_ASSIGNMENT: 'Đã thanh toán · Chờ xếp lớp',
  CONFIRMED: 'Đang học', COMPLETED: 'Hoàn thành', FAILED: 'Chưa đạt',
  ON_HOLD: 'Bảo lưu', CANCELLED: 'Đã hủy',
};

export const decisionLabels = {
  INCOMPLETE: 'Chưa đủ điểm', PASS: 'Đạt', FAIL: 'Chưa đạt điểm', FINANCIAL_HOLD: 'Chờ hoàn tất học phí',
};

export function filterStudentClassHistory(rows, { term = '', status = '', courseId = '', from = '', to = '', sort = 'newest' } = {}) {
  const query = term.trim().toLocaleLowerCase('vi');
  return rows.filter(row => {
    const date = String(row.finalizedAt ?? row.classFinalizedAt ?? row.endDate ?? row.registeredAt ?? '').slice(0, 10);
    const searchable = [row.classCode,row.courseName,row.moduleName,row.teacherName,row.rooms,
      row.classSchedule,row.classStatus,row.enrollmentStatus,row.decision,row.transferHistory]
      .map(value => String(value ?? '')).join(' ').toLocaleLowerCase('vi');
    return (!status || row.enrollmentStatus === status)
      && (!courseId || String(row.courseId) === String(courseId))
      && (!query || searchable.includes(query))
      && (!from || date >= from)
      && (!to || date <= to);
  }).sort((a, b) => {
    const dateA = String(a.finalizedAt ?? a.classFinalizedAt ?? a.endDate ?? a.registeredAt ?? '');
    const dateB = String(b.finalizedAt ?? b.classFinalizedAt ?? b.endDate ?? b.registeredAt ?? '');
    const order = dateA.localeCompare(dateB);
    return sort === 'oldest' ? order : -order;
  });
}
