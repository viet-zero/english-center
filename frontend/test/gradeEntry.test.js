import assert from 'node:assert/strict';
import {test} from 'node:test';
import {gradeEntryIssue, mergeGradeRefresh} from '../src/services/gradeEntry.js';

test('grading stays closed before the exam ends and opens exactly at its end in Vietnam time',()=>{
  const exam={ends_at:'2026-12-12 16:30:00'};
  assert.match(gradeEntryIssue({},exam,new Date('2026-12-12T09:29:59Z')),/chưa kết thúc/);
  assert.equal(gradeEntryIssue({},exam,new Date('2026-12-12T09:30:00Z')),'');
  assert.equal(gradeEntryIssue({},exam,new Date('2026-12-12T09:30:01Z')),'');
});
test('demo class uses its frozen business clock, even when real time has passed the exam',()=>{
  const classroom={businessTime:{dataset_id:'demo'},businessNow:'2026-12-12T16:20:00'};
  const exam={ends_at:'2026-12-12 16:30'};
  assert.match(gradeEntryIssue(classroom,exam,new Date('2027-01-01T12:00:00Z')),/chưa kết thúc/);
  assert.equal(gradeEntryIssue({...classroom,businessNow:'2026-12-12T16:30:00'},exam),'');
});
test('submitted, finalized, cancelled or unknown exam time never enables saving',()=>{
  const now=new Date('2026-12-12T12:00:00Z'),exam={ends_at:'2026-12-12T16:30:00'};
  assert.match(gradeEntryIssue({submittedAt:'yes'},exam,now),/đã gửi/);
  assert.match(gradeEntryIssue({finalizedAt:'yes'},exam,now),/hoàn thành/);
  assert.match(gradeEntryIssue({status:'CANCELLED'},exam,now),/bị hủy/);
  assert.match(gradeEntryIssue({},null,now),/Chọn kỳ thi/);
  assert.match(gradeEntryIssue({}, {ends_at:'invalid'},now),/Không xác định/);
});
test('save one grade keeps unsaved grades for other students AND other exams of the same student',()=>{
  const row=(exam,student,score)=>({exam_id:exam,enrollment_id:student,score});
  const fresh=[row('exam-1','a',8),row('exam-1','b',5),row('exam-2','a',4),row('exam-2','b',3)];
  const draft=[row('exam-1','a','8'),row('exam-1','b','0'),row('exam-2','a','9')];
  const result=mergeGradeRefresh(fresh,draft,new Set(['exam-1:a','exam-1:b','exam-2:a']),'exam-1:a');
  const score=(exam,student)=>result.find(r=>r.exam_id===exam && r.enrollment_id===student).score;
  assert.equal(score('exam-1','a'),8);
  assert.equal(score('exam-1','b'),'0');
  assert.equal(score('exam-2','a'),'9');
  assert.equal(score('exam-2','b'),3);
  assert.equal(result.length,4);
});
