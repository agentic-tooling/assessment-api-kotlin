CREATE TABLE scores (
    id              UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    assessment_id   UUID          NOT NULL REFERENCES assessments (id) ON DELETE CASCADE,
    dimension_id    UUID          REFERENCES dimensions (id),
    score           DECIMAL(5,2)  NOT NULL CHECK (score >= 0 AND score <= 4),
    max_score       DECIMAL(5,2)  NOT NULL,
    maturity_level  VARCHAR(50)   NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now()
);

-- Unique constraint for per-dimension scores (dimension_id IS NOT NULL)
CREATE UNIQUE INDEX uq_scores_assessment_dimension
    ON scores (assessment_id, dimension_id)
    WHERE dimension_id IS NOT NULL;

-- Unique constraint for overall score (dimension_id IS NULL — one per assessment)
CREATE UNIQUE INDEX uq_scores_assessment_overall
    ON scores (assessment_id)
    WHERE dimension_id IS NULL;

CREATE INDEX idx_scores_assessment_id ON scores (assessment_id);
CREATE INDEX idx_scores_dimension_id ON scores (dimension_id);
