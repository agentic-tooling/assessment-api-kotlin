CREATE TABLE responses (
    id            UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    assessment_id UUID        NOT NULL REFERENCES assessments (id) ON DELETE CASCADE,
    question_id   UUID        NOT NULL REFERENCES questions (id),
    value         INT         NOT NULL,
    notes         TEXT,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (assessment_id, question_id)
);

CREATE INDEX idx_responses_assessment_id ON responses (assessment_id);
CREATE INDEX idx_responses_question_id ON responses (question_id);
