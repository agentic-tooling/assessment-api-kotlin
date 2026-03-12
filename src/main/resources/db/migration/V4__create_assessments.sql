CREATE TABLE assessments (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    title           VARCHAR(255),
    status          VARCHAR(20)  NOT NULL DEFAULT 'draft'
                        CHECK (status IN ('draft', 'in_progress', 'completed', 'archived')),
    completed_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_assessments_organization_id ON assessments (organization_id);
CREATE INDEX idx_assessments_status ON assessments (status);
CREATE INDEX idx_assessments_org_status ON assessments (organization_id, status);
CREATE INDEX idx_assessments_completed_at ON assessments (completed_at);
