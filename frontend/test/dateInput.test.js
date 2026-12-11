import assert from 'node:assert/strict';
import {test} from 'node:test';
import {parseDateTime,dateError} from '../src/services/dateInput.js';
test('manual dates accept one or two digit days and reject impossible dates',()=>{
  assert.equal(parseDateTime('9/12/2025'),'2025-12-09');
  assert.equal(parseDateTime('10/12/2026'),'2026-12-10');
  assert.equal(parseDateTime('29/02/2028'),'2028-02-29');
  assert.equal(parseDateTime('29/02/2027'),'');
  assert.equal(parseDateTime('31/02/2027'),'');
});
test('past and malformed manual dates show an explanation, not just a disabled button',()=>{
  assert.equal(dateError('9/12/2025',false,'2026-12-10',undefined,'Ngày bắt đầu phải từ hôm nay.'),'Ngày bắt đầu phải từ hôm nay.');
  assert.match(dateError('31/02/2027',false),/hợp lệ/);
  assert.equal(dateError('10/12/2026',false,'2026-12-10'),'');
  assert.match(dateError('11/12/2026',false,undefined,'2026-12-10'),/không được sau/);
});
