import test from 'node:test';
import assert from 'node:assert/strict';
import { filterPlacementHistory } from '../src/services/placementHistory.js';

const rows = [
  { id: 1, action: 'ASSIGN', performedAt: '2026-02-01 09:00:00', fullName: 'Nguyễn An', studentCode: 'HV01', employeeName: 'Trần Bình' },
  { id: 2, action: 'TRANSFER', performedAt: '2026-02-05 10:00:00', fullName: 'Lê Mai', studentCode: 'HV02', employeeName: 'Trần Bình' },
  { id: 3, action: 'UNASSIGN', performedAt: '2026-02-08 11:00:00', fullName: 'Nguyễn An', studentCode: 'HV01', employeeName: 'Hoàng Vy' },
];

test('filters placement history by action, student, employee and date range', () => {
  assert.deepEqual(filterPlacementHistory(rows, { term: 'nguyễn an', action: 'UNASSIGN', from: '2026-02-07', to: '2026-02-09' }).map(row => row.id), [3]);
});

test('orders placement history newest or oldest first', () => {
  assert.deepEqual(filterPlacementHistory(rows).map(row => row.id), [3, 2, 1]);
  assert.deepEqual(filterPlacementHistory(rows, { sort: 'oldest' }).map(row => row.id), [1, 2, 3]);
});
