export const UNASSIGNED_SHIFT = 'UNASSIGNED';
export const MULTIPLE_SHIFTS = 'MULTIPLE';
const known = new Set(['MORNING', 'AFTERNOON', 'EVENING']);

export function classShift(item) {
  const values = [...new Set((item.shifts ?? '').split(',').map(value => value.trim()).filter(value => known.has(value)))];
  return values.length > 1 ? MULTIPLE_SHIFTS : values[0] ?? UNASSIGNED_SHIFT;
}

export const queueShift = item => known.has(item.shift ?? item.preferredShift)
  ? item.shift ?? item.preferredShift : UNASSIGNED_SHIFT;
export const inPlacementShift = (item, shift) => shift === 'ALL' || classShift(item) === shift;
export const inQueueShift = (item, shift) => shift === 'ALL' || queueShift(item) === shift;
export const assignedPlaces = rows => rows.reduce((sum, item) => sum
  + (item.status === 'CANCELLED' ? 0 : Number(item.assigned ?? 0)), 0);
export const availablePlaces = rows => rows.reduce((sum, item) => sum
  + (item.status !== 'CANCELLED' && (item.canAccept === true || Number(item.canAccept) === 1)
    ? Math.max(0, Number(item.capacity) - Number(item.occupied)) : 0), 0);

export function placementGroups(overview, standard, selected = 'ALL') {
  const classes = overview?.classes ?? [], waiting = overview?.waiting ?? [];
  const groups = [...standard];
  if (selected === UNASSIGNED_SHIFT || classes.some(item => classShift(item) === UNASSIGNED_SHIFT)
      || waiting.some(item => queueShift(item) === UNASSIGNED_SHIFT)) {
    groups.push([UNASSIGNED_SHIFT, 'Chưa xác định ca']);
  }
  if (selected === MULTIPLE_SHIFTS || classes.some(item => classShift(item) === MULTIPLE_SHIFTS)) {
    groups.push([MULTIPLE_SHIFTS, 'Lớp học nhiều ca']);
  }
  return groups;
}

export function placementMetrics(overview) {
  const classes = overview?.classes ?? [];
  return {
    waiting: (overview?.waiting ?? []).reduce((sum, item) => sum + Number(item.total), 0),
    classes: classes.length,
    assigned: assignedPlaces(classes),
    seats: availablePlaces(classes),
  };
}
