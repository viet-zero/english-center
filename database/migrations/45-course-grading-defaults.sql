ALTER TABLE khoa_hoc DROP CHECK khoa_hoc_chk_5,
 ADD grading_model VARCHAR(12) NOT NULL DEFAULT 'GENERAL_10',
 ADD learning_target VARCHAR(200),
 MODIFY pass_score DECIMAL(5,2),
 ADD CHECK ((grading_model='GENERAL_10' AND pass_score BETWEEN 0 AND 10)
 OR (grading_model='TOEIC_LR' AND pass_score BETWEEN 10 AND 990 AND MOD(pass_score,5)=0)
 OR (grading_model='IELTS' AND pass_score BETWEEN 0 AND 9 AND MOD(pass_score*2,1)=0));
ALTER TABLE lop_hoc ADD learning_target VARCHAR(200);
