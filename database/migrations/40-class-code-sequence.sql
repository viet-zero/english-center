CREATE TABLE lop_hoc_code_sequence (
    code_prefix VARCHAR(20) NOT NULL PRIMARY KEY,
    next_number BIGINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
