ALTER TABLE learning_sessions ADD COLUMN proposal_key VARCHAR(80);
ALTER TABLE learning_sessions ADD COLUMN proposal_fingerprint VARCHAR(64);
CREATE UNIQUE INDEX uq_session_proposal_key ON learning_sessions(proposer_id, proposal_key);
CREATE INDEX idx_session_proposal_fingerprint ON learning_sessions(proposer_id, proposal_fingerprint, status);
