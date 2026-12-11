-- Preserve rules for finalized and legacy classes. Apply final-only to unfinalized new-model classes.
ALTER TABLE lop_hoc ADD final_only BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE lop_hoc SET final_only=TRUE WHERE finalized_at IS NULL AND grading_model IN ('GENERAL_10','TOEIC_LR','IELTS');
