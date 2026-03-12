ALTER TABLE responses ADD CONSTRAINT chk_response_value CHECK (value >= 0 AND value <= 4);
