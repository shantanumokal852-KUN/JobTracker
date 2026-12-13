-- Optimize refresh_tokens sizing/indexes and add composite query indexes
ALTER TABLE refresh_tokens
    MODIFY COLUMN token VARCHAR(128) NOT NULL;

CREATE INDEX idx_refresh_tokens_user_revoked ON refresh_tokens (user_id, revoked);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens (expires_at);

CREATE INDEX idx_applications_user_status_date ON applications (user_id, status, application_date, created_at);
CREATE INDEX idx_interviews_app_outcome_date ON interviews (application_id, outcome, interview_date);
