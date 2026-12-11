export const teacherHistoryTypeLabels = { lesson: 'Buổi học', exam: 'Kỳ thi', placement: 'Xếp lớp' };

export const teacherHistoryStatusLabels = {
  COMPLETED: 'Đã hoàn thành', CANCELLED: 'Đã hủy', SCHEDULED: 'Đã lên lịch',
  UPCOMING: 'Sắp tới', IN_PROGRESS: 'Đang diễn ra', ENDED: 'Đã kết thúc',
  ASSIGN: 'Xếp lớp', TRANSFER: 'Chuyển lớp', UNASSIGN: 'Đưa về hàng chờ',
};

const placementLabels = { ASSIGN: 'Xếp lớp', TRANSFER: 'Chuyển lớp', UNASSIGN: 'Đưa về hàng chờ' };

export function buildTeacherHistory({ classroom, lessons = [], exams = [], placementHistory = [] }, getExamStatus) {
  return [
    ...lessons.map(lesson => ({
      id: `lesson-${lesson.id}`, type: 'lesson', date: lesson.lesson_date,
      title: 'Buổi học', detail: `${lesson.start_time}–${lesson.end_time}`,
      status: lesson.status, search: `${classroom.classCode} ${classroom.courseName} ${lesson.lesson_date} ${lesson.status}`,
    })),
    ...exams.map(exam => ({
      id: `exam-${exam.id}`, type: 'exam', date: exam.starts_at,
      title: exam.title, detail: `${exam.ends_at} · ${exam.room}`,
      status: getExamStatus(exam), search: `${classroom.classCode} ${classroom.courseName} ${exam.title} ${exam.room} ${exam.starts_at} ${exam.ends_at}`,
    })),
    ...placementHistory.map(item => ({
      id: `placement-${item.action}-${item.performedAt}-${item.studentCode}`, type: 'placement', date: item.performedAt,
      title: `${placementLabels[item.action] ?? item.action} · ${item.fullName} (${item.studentCode})`,
      detail: `${item.fromClassCode ?? '—'} → ${item.toClassCode ?? '—'}`,
      status: item.action, actor: item.employeeName,
      search: `${item.fullName} ${item.studentCode} ${item.employeeName} ${item.fromClassCode} ${item.toClassCode} ${item.action} ${classroom.classCode} ${classroom.courseName}`,
    })),
  ];
}

export function teacherHistoryStatuses({ lessons = [], exams = [], placementHistory = [] }, getExamStatus) {
  return [...new Set([
    ...lessons.map(lesson => lesson.status),
    ...exams.map(exam => getExamStatus(exam)),
    ...placementHistory.map(item => item.action),
  ].filter(Boolean))];
}

export function filterTeacherHistory(entries, { term = '', type = '', status = '', from = '', to = '', sort = 'newest' } = {}) {
  const query = term.trim().toLocaleLowerCase('vi');
  return entries.filter(item => {
    const date = String(item.date ?? '').slice(0, 10);
    return (!type || item.type === type)
      && (!status || item.status === status)
      && (!query || String(item.search ?? '').toLocaleLowerCase('vi').includes(query))
      && (!from || date >= from)
      && (!to || date <= to);
  }).sort((a, b) => {
    const order = String(a.date ?? '').localeCompare(String(b.date ?? ''));
    return sort === 'oldest' ? order : -order;
  });
}
