-- Phase 2: production data types, an allowed-status rule, a timestamp, and indexes.
-- Flyway runs each V<n>__*.sql file once, in order, and records it in flyway_schema_history.

-- Money must be exact. DOUBLE PRECISION is binary floating point (0.1 + 0.2 != 0.3).
-- NUMERIC(12,2) stores exact decimals: up to 9,999,999,999.99.
ALTER TABLE reimbursement_requests
    ALTER COLUMN amount TYPE NUMERIC(12, 2) USING ROUND(amount::numeric, 2);

-- Only known statuses can be stored, even if a bug or a manual SQL update tries otherwise.
ALTER TABLE reimbursement_requests
    ADD CONSTRAINT chk_reimbursement_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'));

-- When the request was filed. Existing rows get "now" because their real time is unknown.
ALTER TABLE reimbursement_requests
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now();

-- "My requests, newest first" is the most common query, so index exactly that.
CREATE INDEX idx_reimbursement_user_created ON reimbursement_requests (user_id, created_at DESC);

-- Managers list everything newest first.
CREATE INDEX idx_reimbursement_created ON reimbursement_requests (created_at DESC);

-- Roles are a closed set too.
ALTER TABLE users
    ADD CONSTRAINT chk_users_role CHECK (role IN ('EMPLOYEE', 'MANAGER'));
