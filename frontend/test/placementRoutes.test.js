import test from 'node:test';
import assert from 'node:assert/strict';
import { placementHref, parsePlacementRoute } from '../src/services/placementRoutes.js';

test('placement list and course resolve independently on direct navigation', () => {
  assert.deepEqual(parsePlacementRoute('/dao-tao/placement'), { courseId: '', shift: 'ALL' });
  assert.deepEqual(parsePlacementRoute('/dao-tao/placement/catalog-2026-06', '?ca=MORNING'),
    { courseId: 'catalog-2026-06', shift: 'MORNING' });
});
test('course links encode identifiers and preserve the selected shift for reload and back', () => {
  assert.equal(placementHref('course 1', 'MORNING'), '/dao-tao/placement/course%201?ca=MORNING');
  assert.equal(placementHref('', 'MORNING'), '/dao-tao/placement?ca=MORNING');
  assert.deepEqual(parsePlacementRoute('/dao-tao/placement/course%201', '?ca=UNASSIGNED'),
    { courseId: 'course 1', shift: 'UNASSIGNED' });
});
test('unrelated, malformed or additional route segments are rejected', () => {
  for (const path of ['/tai-khoan/placement/a', '/dao-tao/placement/a/b', '/dao-tao/placement/%E0%A4%A', '/dao-tao/placement/a%2Fb'])
    assert.equal(parsePlacementRoute(path), null);
  assert.deepEqual(parsePlacementRoute('/dao-tao/placement/a', '?ca=unknown'), { courseId: 'a', shift: 'ALL' });
});
