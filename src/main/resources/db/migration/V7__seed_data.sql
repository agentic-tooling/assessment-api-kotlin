-- =============================================================================
-- V7: Seed data for local development
-- Default admin user, AMM dimensions, and assessment questions
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1. Default admin user (password: admin123)
-- ---------------------------------------------------------------------------
INSERT INTO users (id, email, password_hash, roles)
VALUES (
    'a0000000-0000-0000-0000-000000000001',
    'admin@amm.dev',
    '$2b$10$gYciMzCmk88O6oH2iLoQI.w4sbLYQnmehy40sivSacQjTsKitqYJm',
    '{ADMIN,USER}'
);

-- ---------------------------------------------------------------------------
-- 2. Dimensions
-- ---------------------------------------------------------------------------
INSERT INTO dimensions (id, name, slug, description, sort_order) VALUES
(
    'd0000000-0000-0000-0000-000000000001',
    'Tooling & Infrastructure',
    'tooling-infrastructure',
    'Evaluates the maturity of the agentic tooling stack, including IDE integrations, CLI tools, agent runtimes, and supporting infrastructure that enable AI-assisted development workflows.',
    1
),
(
    'd0000000-0000-0000-0000-000000000002',
    'Autonomy Level',
    'autonomy-level',
    'Measures how autonomous AI agents are within the development workflow, from simple prompt-response interactions to fully automated pipelines that operate independently.',
    2
),
(
    'd0000000-0000-0000-0000-000000000003',
    'Human-in-the-Loop Patterns',
    'human-in-the-loop',
    'Assesses how human oversight is structured across the agentic workflow, including review gates, approval processes, and the balance between automation and human judgment.',
    3
),
(
    'd0000000-0000-0000-0000-000000000004',
    'Orchestration & Delegation',
    'orchestration-delegation',
    'Evaluates how tasks are distributed, coordinated, and delegated across agents, including task decomposition strategies and inter-agent communication patterns.',
    4
),
(
    'd0000000-0000-0000-0000-000000000005',
    'Quality & Review Process',
    'quality-review-process',
    'Measures how agent outputs are validated, tested, and reviewed before integration, covering automated testing, code review workflows, and acceptance criteria enforcement.',
    5
),
(
    'd0000000-0000-0000-0000-000000000006',
    'Observability & Monitoring',
    'observability-monitoring',
    'Assesses how agent behavior, performance, and outcomes are tracked, measured, and analyzed to drive continuous improvement of the agentic workflow.',
    6
);

-- ---------------------------------------------------------------------------
-- 3. Questions
-- ---------------------------------------------------------------------------

-- ===== Tooling & Infrastructure =====

INSERT INTO questions (id, dimension_id, text, weight, choices, sort_order) VALUES
(
    'e0000000-0000-0000-0001-000000000001',
    'd0000000-0000-0000-0000-000000000001',
    'What agentic coding tools are currently adopted in your development workflow?',
    1.50,
    '[
        {"value": 0, "label": "No agentic tools; developers rely solely on traditional IDE features and manual coding"},
        {"value": 1, "label": "Basic AI chat assistants (e.g., ChatGPT in browser) used ad hoc for code snippets"},
        {"value": 2, "label": "Integrated AI coding tools (e.g., Copilot, Cursor) embedded in the IDE with context awareness"},
        {"value": 3, "label": "Dedicated agentic CLI tools (e.g., Claude Code, Aider) with repo-level context and multi-file editing"},
        {"value": 4, "label": "Full agentic platform with orchestration runtime, tool use, and automated pipeline integration"}
    ]'::jsonb,
    1
),
(
    'e0000000-0000-0000-0001-000000000002',
    'd0000000-0000-0000-0000-000000000001',
    'How are agent configurations and instructions managed across your team?',
    1.00,
    '[
        {"value": 0, "label": "No shared configuration; each developer prompts from scratch every session"},
        {"value": 1, "label": "Informal sharing of prompts and tips via chat or documents"},
        {"value": 2, "label": "Shared system prompts or CLAUDE.md-style instruction files checked into repositories"},
        {"value": 3, "label": "Standardized agent configurations with per-project and per-team customization layers"},
        {"value": 4, "label": "Centrally managed agent configuration platform with versioning, rollout controls, and analytics"}
    ]'::jsonb,
    2
),
(
    'e0000000-0000-0000-0001-000000000003',
    'd0000000-0000-0000-0000-000000000001',
    'How is your development environment set up to support agentic workflows?',
    1.00,
    '[
        {"value": 0, "label": "Standard development environment with no agent-specific accommodations"},
        {"value": 1, "label": "Developers have installed AI tools individually with personal API keys"},
        {"value": 2, "label": "Team-provisioned API access with shared tooling and consistent local environments"},
        {"value": 3, "label": "Dedicated agent sandboxes with git worktree support and isolated execution environments"},
        {"value": 4, "label": "Cloud-native agent runtime with on-demand compute, sandboxed execution, and CI/CD integration"}
    ]'::jsonb,
    3
),
(
    'e0000000-0000-0000-0001-000000000004',
    'd0000000-0000-0000-0000-000000000001',
    'How do agents access and leverage codebase context in your workflow?',
    1.50,
    '[
        {"value": 0, "label": "No codebase context; agents only see what is manually pasted into the prompt"},
        {"value": 1, "label": "Manual context loading by copying relevant files into the conversation"},
        {"value": 2, "label": "Tools automatically index the local repository and provide relevant context to agents"},
        {"value": 3, "label": "Agents have structured access to repo, docs, APIs, and dependency graphs"},
        {"value": 4, "label": "Agents dynamically retrieve context from code, documentation, ticketing systems, and runtime telemetry"}
    ]'::jsonb,
    4
);

-- ===== Autonomy Level =====

INSERT INTO questions (id, dimension_id, text, weight, choices, sort_order) VALUES
(
    'e0000000-0000-0000-0002-000000000001',
    'd0000000-0000-0000-0000-000000000002',
    'What level of autonomy do your AI agents have in code generation tasks?',
    2.00,
    '[
        {"value": 0, "label": "Manual prompting with copy-paste workflow"},
        {"value": 1, "label": "Parallel prompt sessions with manual merge"},
        {"value": 2, "label": "Single agent handles delegated subtasks end-to-end"},
        {"value": 3, "label": "Multiple agents collaborate with human review gates"},
        {"value": 4, "label": "Fully automated pipeline from ticket to pull request"}
    ]'::jsonb,
    1
),
(
    'e0000000-0000-0000-0002-000000000002',
    'd0000000-0000-0000-0000-000000000002',
    'How do agents handle multi-step tasks that require planning and execution?',
    1.50,
    '[
        {"value": 0, "label": "Agents only respond to single-turn prompts with no task continuity"},
        {"value": 1, "label": "Developers manually break tasks down and prompt agents for each step sequentially"},
        {"value": 2, "label": "Agents can decompose a task into steps and execute them within a single session"},
        {"value": 3, "label": "Agents create and manage task lists, handling dependencies across multiple files and systems"},
        {"value": 4, "label": "Agents autonomously plan, execute, test, and iterate on multi-step tasks with minimal guidance"}
    ]'::jsonb,
    2
),
(
    'e0000000-0000-0000-0002-000000000003',
    'd0000000-0000-0000-0000-000000000002',
    'How do agents interact with external tools and services (e.g., git, APIs, databases)?',
    1.00,
    '[
        {"value": 0, "label": "Agents have no access to external tools; all actions are performed manually by developers"},
        {"value": 1, "label": "Agents suggest commands that developers review and execute manually"},
        {"value": 2, "label": "Agents can execute shell commands and tool calls with developer approval per action"},
        {"value": 3, "label": "Agents have pre-approved tool access with guardrails and can chain tool calls autonomously"},
        {"value": 4, "label": "Agents operate as fully autonomous actors with API keys, git access, and deployment capabilities"}
    ]'::jsonb,
    3
);

-- ===== Human-in-the-Loop Patterns =====

INSERT INTO questions (id, dimension_id, text, weight, choices, sort_order) VALUES
(
    'e0000000-0000-0000-0003-000000000001',
    'd0000000-0000-0000-0000-000000000003',
    'At what point do humans review agent-generated code changes?',
    2.00,
    '[
        {"value": 0, "label": "Every line is written and reviewed manually; agents are not used for code changes"},
        {"value": 1, "label": "Developers review each agent suggestion before accepting it inline"},
        {"value": 2, "label": "Agents produce complete changes that are reviewed as a batch before committing"},
        {"value": 3, "label": "Agents commit to feature branches; humans review via pull request before merge"},
        {"value": 4, "label": "Agents merge autonomously; humans review post-merge dashboards and can revert if needed"}
    ]'::jsonb,
    1
),
(
    'e0000000-0000-0000-0003-000000000002',
    'd0000000-0000-0000-0000-000000000003',
    'How are guardrails and safety boundaries defined for agent actions?',
    1.50,
    '[
        {"value": 0, "label": "No guardrails; agents are not given any autonomous capabilities"},
        {"value": 1, "label": "Informal team norms about what agents should and should not do"},
        {"value": 2, "label": "Explicit allow-lists of tools and commands agents can execute without approval"},
        {"value": 3, "label": "Policy-as-code guardrails with role-based permissions and audit logging"},
        {"value": 4, "label": "Dynamic risk-assessed guardrails that adapt based on change scope, blast radius, and agent track record"}
    ]'::jsonb,
    2
),
(
    'e0000000-0000-0000-0003-000000000003',
    'd0000000-0000-0000-0000-000000000003',
    'How does your team handle agent errors or unexpected behavior?',
    1.00,
    '[
        {"value": 0, "label": "No systematic approach; developers discard agent output and redo the work manually"},
        {"value": 1, "label": "Developers manually identify and fix agent mistakes during review"},
        {"value": 2, "label": "Agents are re-prompted with corrective feedback to fix their own errors"},
        {"value": 3, "label": "Automated test suites catch agent errors; agents self-correct based on test results"},
        {"value": 4, "label": "Automated error detection triggers rollback and re-assignment with root cause analysis"}
    ]'::jsonb,
    3
),
(
    'e0000000-0000-0000-0003-000000000004',
    'd0000000-0000-0000-0000-000000000003',
    'How is institutional knowledge and feedback captured from human reviews of agent work?',
    1.00,
    '[
        {"value": 0, "label": "No feedback loop; agent output is accepted or rejected with no record"},
        {"value": 1, "label": "Developers informally adjust their prompts based on past experience"},
        {"value": 2, "label": "Review comments on agent PRs are documented and used to update agent instructions"},
        {"value": 3, "label": "Structured feedback is collected and systematically incorporated into agent configuration"},
        {"value": 4, "label": "Continuous learning pipeline automatically refines agent behavior based on review outcomes"}
    ]'::jsonb,
    4
);

-- ===== Orchestration & Delegation =====

INSERT INTO questions (id, dimension_id, text, weight, choices, sort_order) VALUES
(
    'e0000000-0000-0000-0004-000000000001',
    'd0000000-0000-0000-0000-000000000004',
    'How are tasks decomposed and assigned to agents?',
    1.50,
    '[
        {"value": 0, "label": "No task delegation; developers do all work and may use agents for isolated questions"},
        {"value": 1, "label": "Developers manually decide which subtasks to delegate to agents on a case-by-case basis"},
        {"value": 2, "label": "A primary agent decomposes tasks and delegates subtasks to specialized sub-agents"},
        {"value": 3, "label": "An orchestrator assigns tasks from a backlog to agents based on capability and priority"},
        {"value": 4, "label": "Tickets automatically flow from the issue tracker to an orchestration layer that dispatches agents"}
    ]'::jsonb,
    1
),
(
    'e0000000-0000-0000-0004-000000000002',
    'd0000000-0000-0000-0000-000000000004',
    'How do multiple agents coordinate when working on related tasks?',
    1.50,
    '[
        {"value": 0, "label": "Only one agent is used at a time with no coordination needed"},
        {"value": 1, "label": "Multiple agents work in parallel on separate git worktrees with manual integration"},
        {"value": 2, "label": "A lead agent manages context sharing and sequencing between sub-agents"},
        {"value": 3, "label": "Agents communicate through shared state and message-passing with conflict resolution"},
        {"value": 4, "label": "Fully autonomous multi-agent system with dynamic task rebalancing and dependency resolution"}
    ]'::jsonb,
    2
),
(
    'e0000000-0000-0000-0004-000000000003',
    'd0000000-0000-0000-0000-000000000004',
    'How are agent specializations and roles defined in your workflow?',
    1.00,
    '[
        {"value": 0, "label": "No specialization; a general-purpose AI is used for everything"},
        {"value": 1, "label": "Different prompt templates are used for different task types (e.g., coding vs. review)"},
        {"value": 2, "label": "Distinct agent configurations exist for specific roles (e.g., coder, tester, reviewer)"},
        {"value": 3, "label": "Specialized agents with dedicated tool access and context for their domain"},
        {"value": 4, "label": "Self-organizing agent teams that dynamically assign roles based on task requirements"}
    ]'::jsonb,
    3
);

-- ===== Quality & Review Process =====

INSERT INTO questions (id, dimension_id, text, weight, choices, sort_order) VALUES
(
    'e0000000-0000-0000-0005-000000000001',
    'd0000000-0000-0000-0000-000000000005',
    'How is agent-generated code tested before integration?',
    2.00,
    '[
        {"value": 0, "label": "No automated testing; agent code is manually inspected and tested by developers"},
        {"value": 1, "label": "Developers manually run existing test suites after incorporating agent-generated code"},
        {"value": 2, "label": "Agents are instructed to run tests as part of their workflow and fix failures"},
        {"value": 3, "label": "Agents generate new tests alongside code; CI enforces coverage and quality gates"},
        {"value": 4, "label": "Automated test generation, mutation testing, and integration testing are part of the agent pipeline"}
    ]'::jsonb,
    1
),
(
    'e0000000-0000-0000-0005-000000000002',
    'd0000000-0000-0000-0000-000000000005',
    'How are agent-generated pull requests reviewed?',
    1.50,
    '[
        {"value": 0, "label": "Agents do not create pull requests; all PRs are authored by developers"},
        {"value": 1, "label": "Agent-generated code is manually incorporated into developer-authored PRs"},
        {"value": 2, "label": "Agents create PRs that receive the same human review process as developer PRs"},
        {"value": 3, "label": "Agent PRs undergo automated review by a reviewer agent before human review"},
        {"value": 4, "label": "Multi-stage automated review pipeline with human oversight on exceptions only"}
    ]'::jsonb,
    2
),
(
    'e0000000-0000-0000-0005-000000000003',
    'd0000000-0000-0000-0000-000000000005',
    'How do you ensure consistency and standards compliance in agent-generated code?',
    1.00,
    '[
        {"value": 0, "label": "No enforcement; agent output varies in style and quality"},
        {"value": 1, "label": "Developers manually adjust agent output to match coding standards"},
        {"value": 2, "label": "Linters and formatters are applied to agent output as part of the commit process"},
        {"value": 3, "label": "Agent instructions include project-specific style guides and architectural patterns"},
        {"value": 4, "label": "Automated architectural fitness functions and style enforcement are integrated into the agent pipeline"}
    ]'::jsonb,
    3
),
(
    'e0000000-0000-0000-0005-000000000004',
    'd0000000-0000-0000-0000-000000000005',
    'How is technical debt from agent-generated code managed?',
    1.00,
    '[
        {"value": 0, "label": "No awareness of technical debt; agent output is accepted as-is"},
        {"value": 1, "label": "Developers periodically refactor agent-generated code during manual review"},
        {"value": 2, "label": "Static analysis tools flag debt in agent-generated code during CI"},
        {"value": 3, "label": "Agents are tasked with refactoring and debt reduction as part of their workflow"},
        {"value": 4, "label": "Automated debt tracking with agent-driven remediation prioritized alongside feature work"}
    ]'::jsonb,
    4
);

-- ===== Observability & Monitoring =====

INSERT INTO questions (id, dimension_id, text, weight, choices, sort_order) VALUES
(
    'e0000000-0000-0000-0006-000000000001',
    'd0000000-0000-0000-0000-000000000006',
    'How do you track the usage and impact of agentic tools in your workflow?',
    1.50,
    '[
        {"value": 0, "label": "No tracking; usage of AI tools is unmonitored and unmeasured"},
        {"value": 1, "label": "Anecdotal tracking through developer self-reporting and team discussions"},
        {"value": 2, "label": "Basic usage metrics such as API call counts, token usage, and cost per team"},
        {"value": 3, "label": "Detailed telemetry including task completion rates, time savings, and quality metrics"},
        {"value": 4, "label": "Comprehensive observability platform with real-time dashboards, cost attribution, and ROI analysis"}
    ]'::jsonb,
    1
),
(
    'e0000000-0000-0000-0006-000000000002',
    'd0000000-0000-0000-0000-000000000006',
    'How do you monitor agent behavior for safety and correctness?',
    1.50,
    '[
        {"value": 0, "label": "No monitoring; agent interactions are ephemeral and unrecorded"},
        {"value": 1, "label": "Developers manually review agent conversation logs when issues arise"},
        {"value": 2, "label": "Agent sessions are logged and searchable for post-hoc debugging"},
        {"value": 3, "label": "Real-time monitoring of agent actions with alerts for policy violations or anomalies"},
        {"value": 4, "label": "Automated behavioral analysis with drift detection, anomaly scoring, and automatic intervention"}
    ]'::jsonb,
    2
),
(
    'e0000000-0000-0000-0006-000000000003',
    'd0000000-0000-0000-0000-000000000006',
    'How do you measure the quality of agent contributions over time?',
    1.00,
    '[
        {"value": 0, "label": "No quality measurement for agent-generated work"},
        {"value": 1, "label": "Qualitative assessment by developers based on their experience"},
        {"value": 2, "label": "Tracking PR approval rates and revision counts for agent-generated changes"},
        {"value": 3, "label": "Quality scorecards comparing agent vs. human contributions on defect rates and review cycles"},
        {"value": 4, "label": "Continuous quality benchmarking with automated regression detection and improvement tracking"}
    ]'::jsonb,
    3
);
