import test from 'node:test';
import assert from 'node:assert/strict';
import { filterStudentClassHistory } from '../src/services/studentClassHistory.js';

const rows = [
  { enrollmentId: 'e1', courseId: 'c1', courseName: 'TOEIC', classCode: 'TOEIC-S-246-01', teacherName: 'Lan', enrollmentStatus: 'COMPLETED', finalizedAt: '2026-03-10 10:00', decision: 'PASS' },
  { enrollmentId: 'e2', courseId: 'c2', courseName: 'IELTS', classCode: 'IELTS-C-357-01', teacherName: 'Minh', enrollmentStatus: 'CONFIRMED', endDate: '2026-05-10', classSchedule: '3 13:30–16:30' },
  { enrollmentId: 'e3', courseId: 'c2', courseName: 'IELTS', classCode: null, teacherName: null, enrollmentStatus: 'PAID_PENDING_ASSIGNMENT', registeredAt: '2026-04-10 08:00', preferredDays: '2,4,6' },
];

test('filters student class history by term, course, status and date range', () => {
  assert.deepEqual(filterStudentClassHistory(rows, {
    term: 'minh', courseId: 'c2', status: 'CONFIRMED', from: '2026-05-01', to: '2026-05-31',
  }).map(row => row.enrollmentId), ['e2']);
  assert.deepEqual(filterStudentClassHistory(rows, { status: 'PAID_PENDING_ASSIGNMENT' }).map(row => row.enrollmentId), ['e3']);
});

test('sorts history by completion, class end or registration time', () => {
  assert.deepEqual(filterStudentClassHistory(rows, { sort: 'oldest' }).map(row => row.enrollmentId), ['e1', 'e3', 'e2']);
});
