const base = '/dao-tao/placement';
const shifts = new Set(['ALL', 'MORNING', 'AFTERNOON', 'EVENING', 'UNASSIGNED', 'MULTIPLE']);

export function placementHref(courseId = '', shift = 'ALL') {
  const path = base + (courseId ? '/' + encodeURIComponent(courseId) : '');
  return path + (shifts.has(shift) && shift !== 'ALL' ? '?ca=' + encodeURIComponent(shift) : '');
}

export function parsePlacementRoute(pathname, search = '') {
  const parts = pathname.split('/').filter(Boolean);
  if (parts[0] !== 'dao-tao' || parts[1] !== 'placement' || parts.length > 3) return null;
  let courseId = '';
  try { courseId = parts[2] ? decodeURIComponent(parts[2]) : ''; } catch { return null; }
  if (courseId.includes('/') || courseId.includes('?') || courseId.includes('#')) return null;
  const candidate = new URLSearchParams(search).get('ca') ?? 'ALL';
  return { courseId, shift: shifts.has(candidate) ? candidate : 'ALL' };
}
