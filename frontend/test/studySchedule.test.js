import assert from 'node:assert/strict';
import { test } from 'node:test';
import { daysForSchedule, scheduleForDays, scheduleGroups } from '../src/services/studySchedule.js';

test('only the three fixed study groups are selectable', () => {
  assert.deepEqual(scheduleGroups.map(group => group.id), ['246', '357', 'ALL']);
  assert.deepEqual(daysForSchedule('246'), [2, 4, 6]);
  assert.deepEqual(daysForSchedule('357'), [3, 5, 7]);
  assert.deepEqual(daysForSchedule('ALL'), [2, 3, 4, 5, 6, 7, 8]);
  assert.deepEqual(daysForSchedule('unknown'), []);
});

test('arbitrary and partial day selections are rejected', () => {
  assert.equal(scheduleForDays([2, 4]), null);
  assert.equal(scheduleForDays([2, 3, 4, 5, 6]), null);
  assert.equal(scheduleForDays([2, 4, 6, 7]), null);
  assert.equal(scheduleForDays([6, 2, 4]).id, '246');
});
