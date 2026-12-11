const paths = {
  overview: '', students: 'hoc-vien', activities: 'hoat-dong', attendance: 'diem-danh',
  exams: 'lich-thi', grades: 'nhap-diem', results: 'ket-qua', history: 'lich-su',
};
const tabsByPath = Object.fromEntries(Object.entries(paths).filter(([, path]) => path).map(([key, path]) => [path, key]));

export function teacherClassHref(id, tab = 'overview') {
  return '/giang-vien/lop-hoc/' + encodeURIComponent(id) + (paths[tab] ? '/' + paths[tab] : '');
}

export function parseTeacherClassRoute(pathname) {
  const segments = pathname.split('/').filter(Boolean);
  if (segments[0] !== 'giang-vien' || segments[1] !== 'lop-hoc' || !segments[2] || segments.length > 4) return null;
  let classId;
  try { classId = decodeURIComponent(segments[2]); } catch { return null; }
  if (!classId) return null;
  const tab = segments.length === 3 ? 'overview' : tabsByPath[segments[3]];
  return tab ? { classId, tab } : null;
}