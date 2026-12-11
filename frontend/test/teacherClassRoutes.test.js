import test from 'node:test';
import assert from 'node:assert/strict';
import { parseTeacherClassRoute, teacherClassHref } from '../src/services/teacherClassRoutes.js';

test('teacher subroutes resolve to their class tab on direct reload', () => {
  assert.deepEqual(parseTeacherClassRoute('/giang-vien/lop-hoc/class-123'), { classId: 'class-123', tab: 'overview' });
  assert.deepEqual(parseTeacherClassRoute('/giang-vien/lop-hoc/class-123/hoat-dong'), { classId: 'class-123', tab: 'activities' });
  assert.deepEqual(parseTeacherClassRoute('/giang-vien/lop-hoc/class-123/nhap-diem'), { classId: 'class-123', tab: 'grades' });
  assert.equal(teacherClassHref('class 123', 'grades'), '/giang-vien/lop-hoc/class%20123/nhap-diem');
});

test('unknown and malformed teacher subroutes do not resolve to a class', () => {
  assert.equal(parseTeacherClassRoute('/giang-vien/lop-hoc/class-123/unknown'), null);
  assert.equal(parseTeacherClassRoute('/giang-vien/lop-hoc/%E0%A4%A'), null);
});