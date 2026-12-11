import assert from 'node:assert/strict';
import {test} from 'node:test';
import {validScore,validEntranceScore} from '../src/services/scoreRules.js';
test('scores obey the scale, including zero and missing values',()=>{
  for(const value of ['',null,undefined,'-5','55555','Infinity','1e1','10.01','5.555'])assert.equal(validScore(value),false,String(value));
  for(const value of ['0','5.55','10'])assert.equal(validScore(value),true,value);
});
test('TOEIC skills use 5 through 495 in steps of five',()=>{
  for(const value of ['-5','0','4','496','500','351'])assert.equal(validScore(value,'TOEIC_LR'),false,value);
  for(const value of ['5','350','495'])assert.equal(validScore(value,'TOEIC_LR'),true,value);
});
test('IELTS skills use zero through nine in half bands',()=>{
  for(const value of ['-0.5','9.5','6.2'])assert.equal(validScore(value,'IELTS'),false,value);
  for(const value of ['0','6.5','9'])assert.equal(validScore(value,'IELTS'),true,value);
});

test('course entrance scores use total TOEIC scale, not the skill or ten-point scale',()=>{
  assert.equal(validEntranceScore(500,'TOEIC_LR'),true);
  assert.equal(validEntranceScore(990,'TOEIC_LR'),true);
  for(const n of [0,5,503,995])assert.equal(validEntranceScore(n,'TOEIC_LR'),false);
  assert.equal(validEntranceScore(6.5,'IELTS'),true);
  assert.equal(validEntranceScore(10,'IELTS'),false);
});
