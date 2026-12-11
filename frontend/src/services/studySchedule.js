export const scheduleGroups = [
  { id: '246', label: 'Thứ 2 – Thứ 4 – Thứ 6', days: [2, 4, 6], weekdays: ['MONDAY', 'WEDNESDAY', 'FRIDAY'] },
  { id: '357', label: 'Thứ 3 – Thứ 5 – Thứ 7', days: [3, 5, 7], weekdays: ['TUESDAY', 'THURSDAY', 'SATURDAY'] },
  { id: 'ALL', label: 'Cả tuần · Thứ 2 đến Chủ nhật', days: [2, 3, 4, 5, 6, 7, 8], weekdays: ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'] },
];

export const daysForSchedule = id => scheduleGroups.find(group => group.id === id)?.days ?? [];
export const scheduleForDays = days => {
  const sorted = [...(days ?? [])].map(Number).sort((a, b) => a - b);
  return scheduleGroups.find(group => group.days.length === sorted.length && group.days.every((day, index) => day === sorted[index])) ?? null;
};
