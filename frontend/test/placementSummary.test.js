import assert from 'node:assert/strict';
import { test } from 'node:test';
import { classShift, queueShift, placementGroups, placementMetrics, inPlacementShift, inQueueShift,
  assignedPlaces, availablePlaces } from '../src/services/placementSummary.js';

test('a learner enrolled twice counts as two placements, with reservations counted only against capacity', () => {
  const overview = { classes: [
    { shifts: 'MORNING', status: 'OPEN', assigned: 7, occupied: 8, capacity: 20, canAccept: true },
    { shifts: 'EVENING', status: 'OPEN', assigned: 4, occupied: 4, capacity: 20, canAccept: true },
  ], waiting: [{ shift: null, total: 1 }] };
  assert.deepEqual(placementMetrics(overview), { waiting: 1, classes: 2, assigned: 11, seats: 28 });
  const groups = placementGroups(overview, [['MORNING', 'Sáng'], ['AFTERNOON', 'Chiều'], ['EVENING', 'Tối']]);
  assert.ok(groups.some(([id]) => id === 'UNASSIGNED'));
  assert.equal(groups.reduce((sum, [shift]) => sum + assignedPlaces(overview.classes.filter(item => inPlacementShift(item, shift))), 0), 11);
  assert.equal(groups.reduce((sum, [shift]) => sum + overview.waiting.filter(item => inQueueShift(item, shift)).reduce((n, item) => n + item.total, 0), 0), 1);
});

test('a multi-shift class belongs to one separate group, so its class and available seats are never doubled', () => {
  const item = { shifts: 'EVENING,MORNING,EVENING', status: 'OPEN', assigned: 3, occupied: 5, capacity: 12, canAccept: 1 };
  assert.equal(classShift(item), 'MULTIPLE');
  const overview = { classes: [item], waiting: [] };
  const groups = placementGroups(overview, [['MORNING', 'Sáng'], ['EVENING', 'Tối']]);
  assert.equal(groups.filter(([shift]) => inPlacementShift(item, shift)).length, 1);
  assert.equal(groups.reduce((sum, [shift]) => sum + availablePlaces(overview.classes.filter(row => inPlacementShift(row, shift))), 0), 7);
});

test('closed, started and cancelled classes do not advertise intake seats; overbooking never shows negative seats', () => {
  const rows = [
    { status: 'CLOSED', assigned: 2, capacity: 20, occupied: 2, canAccept: false },
    { status: 'IN_PROGRESS', assigned: 3, capacity: 20, occupied: 3, canAccept: 0 },
    { status: 'CANCELLED', assigned: 9, capacity: 20, occupied: 9, canAccept: true },
    { status: 'OPEN', assigned: 2, capacity: 1, occupied: 2, canAccept: true },
  ];
  assert.equal(assignedPlaces(rows), 7);
  assert.equal(availablePlaces(rows), 0);
});

test('missing preferences and unscheduled classes remain visible even when their group becomes empty after refresh', () => {
  assert.equal(classShift({ shifts: null }), 'UNASSIGNED');
  assert.equal(queueShift({ preferredShift: null }), 'UNASSIGNED');
  assert.equal(queueShift({ shift: 'EVENING' }), 'EVENING');
  assert.deepEqual(placementGroups({ classes: [], waiting: [] }, [], 'UNASSIGNED'), [['UNASSIGNED', 'Chưa xác định ca']]);
});
