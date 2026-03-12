CREATE TABLE dimensions (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(255) NOT NULL,
    slug        VARCHAR(100) UNIQUE NOT NULL,
    description TEXT,
    sort_order  INT          NOT NULL DEFAULT 0
);

CREATE INDEX idx_dimensions_slug ON dimensions (slug);
CREATE INDEX idx_dimensions_sort_order ON dimensions (sort_order);

CREATE TABLE questions (
    id           UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    dimension_id UUID          NOT NULL REFERENCES dimensions (id) ON DELETE CASCADE,
    text         TEXT          NOT NULL,
    weight       DECIMAL(3,2)  NOT NULL DEFAULT 1.00,
    choices      JSONB         NOT NULL,
    sort_order   INT           NOT NULL DEFAULT 0,
    active       BOOLEAN       NOT NULL DEFAULT true
);

CREATE INDEX idx_questions_dimension_id ON questions (dimension_id);
CREATE INDEX idx_questions_active ON questions (active);
CREATE INDEX idx_questions_dimension_sort ON questions (dimension_id, sort_order);
