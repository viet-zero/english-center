const vietnamTime = now => new Intl.DateTimeFormat('sv-SE', {
  timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit',
  hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23',
}).format(now).replace(' ', 'T');

function wallTime(value) {
  // API timestamps are local business time, without a UTC offset.
  const text = String(value ?? '').replace(' ', 'T');
  const match = /^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2})(?::(\d{2}))?(?:\.\d+)?$/.exec(text);
  return match ? match[1] + ':' + (match[2] ?? '00') : null;
}

export function gradeEntryIssue(classroom, exam, now = new Date()) {
  if (classroom.finalizedAt) return 'Lớp đã hoàn thành, không thể sửa điểm.';
  if (classroom.submittedAt) return 'Bảng điểm đã gửi đến Đào tạo, không thể sửa điểm.';
  if (classroom.status === 'CANCELLED') return 'Lớp đã bị hủy, không thể lưu điểm.';
  if (!exam) return 'Chọn kỳ thi để nhập điểm.';
  const end = wallTime(exam.ends_at);
  const current = wallTime(classroom.businessTime?.dataset_id ? classroom.businessNow : vietnamTime(now));
  if (!end || !current) return 'Không xác định được thời gian kỳ thi. Hãy tải lại lớp.';
  return end > current ? 'Kỳ thi chưa kết thúc. Chỉ lưu điểm sau giờ kết thúc kỳ thi.' : '';
}

export function mergeGradeRefresh(freshGrades, draftGrades, dirtyKeys, savedKey) {
  const key = row => row.exam_id + ':' + row.enrollment_id;
  const keepDraft = row => dirtyKeys.has(key(row)) && key(row) !== savedKey;
  return [...freshGrades.filter(row => !keepDraft(row)), ...draftGrades.filter(keepDraft)];
}
