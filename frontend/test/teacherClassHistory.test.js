import test from 'node:test';
import assert from 'node:assert/strict';
import { buildTeacherHistory, filterTeacherHistory, teacherHistoryStatuses } from '../src/services/teacherClassHistory.js';

const classroom = { classCode: 'TOEIC-C-246-01', courseName: 'Luyện thi TOEIC' };
const lessons = [
  { id: 'l1', lesson_date: '2026-04-02', start_time: '13:00', end_time: '15:00', status: 'COMPLETED' },
  { id: 'l2', lesson_date: '2026-04-09', start_time: '13:00', end_time: '15:00', status: 'CANCELLED' },
];
const exams = [{ id: 'e1', title: 'Thi thử', starts_at: '2026-04-10 13:00', ends_at: '2026-04-10 15:00', room: 'A1' }];
const placementHistory = [{ action: 'TRANSFER', performedAt: '2026-04-05 09:30', studentCode: 'HV01', fullName: 'Nguyễn An', employeeName: 'Trần Bình', fromClassCode: 'TOEIC-C-246-00', toClassCode: classroom.classCode }];
const getExamStatus = () => 'UPCOMING';

test('builds a searchable timeline with lesson, exam and placement events', () => {
  const entries = buildTeacherHistory({ classroom, lessons, exams, placementHistory }, getExamStatus);
  assert.equal(entries.length, 4);
  assert.equal(entries[3].title, 'Chuyển lớp · Nguyễn An (HV01)');
  assert.deepEqual(teacherHistoryStatuses({ lessons, exams, placementHistory }, getExamStatus), [
    'COMPLETED', 'CANCELLED', 'UPCOMING', 'TRANSFER',
  ]);
});

test('filters by type, status, Vietnamese search, date range and sorts chronologically', () => {
  const entries = buildTeacherHistory({ classroom, lessons, exams, placementHistory }, getExamStatus);
  const filtered = filterTeacherHistory(entries, {
    term: 'nguyễn an', type: 'placement', status: 'TRANSFER', from: '2026-04-04', to: '2026-04-06', sort: 'oldest',
  });
  assert.equal(filtered.length, 1);
  assert.equal(filtered[0].id, 'placement-TRANSFER-2026-04-05 09:30-HV01');
  assert.deepEqual(filterTeacherHistory(entries, { from: '2026-04-08', sort: 'oldest' }).map(item => item.id), [
    'lesson-l2', 'exam-e1',
  ]);
});
