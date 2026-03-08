# Workspace Instructions

## Skills
A skill is a set of local instructions to follow that is stored in a `SKILL.md` file. Below is the list of skills that can be used. Each entry includes a name, description, and file path so you can open the source for full instructions when using a specific skill.

### Available project skills
- bmad-agent-bmad-master: bmad-master agent (file: D:/projects/hospital-management-system-v2/.agents/skills/bmad-agent-bmad-master/SKILL.md)
- bmad-brainstorming: Facilitate interactive brainstorming sessions using diverse creative techniques and ideation methods. Use when the user says help me brainstorm or help me ideate. (file: D:/projects/hospital-management-system-v2/.agents/skills/bmad-brainstorming/SKILL.md)
- bmad-editorial-review-prose: Execute editorial-review-prose (file: D:/projects/hospital-management-system-v2/.agents/skills/bmad-editorial-review-prose/SKILL.md)
- bmad-editorial-review-structure: Execute editorial-review-structure (file: D:/projects/hospital-management-system-v2/.agents/skills/bmad-editorial-review-structure/SKILL.md)
- bmad-help: Execute help (file: D:/projects/hospital-management-system-v2/.agents/skills/bmad-help/SKILL.md)
- bmad-index-docs: Execute index-docs (file: D:/projects/hospital-management-system-v2/.agents/skills/bmad-index-docs/SKILL.md)
- bmad-party-mode: Orchestrates group discussions between all installed BMAD agents, enabling natural multi-agent conversations. Use when user requests party mode. (file: D:/projects/hospital-management-system-v2/.agents/skills/bmad-party-mode/SKILL.md)
- bmad-review-adversarial-general: Execute review-adversarial-general (file: D:/projects/hospital-management-system-v2/.agents/skills/bmad-review-adversarial-general/SKILL.md)
- bmad-review-edge-case-hunter: Execute review-edge-case-hunter (file: D:/projects/hospital-management-system-v2/.agents/skills/bmad-review-edge-case-hunter/SKILL.md)
- bmad-shard-doc: Execute shard-doc (file: D:/projects/hospital-management-system-v2/.agents/skills/bmad-shard-doc/SKILL.md)
- api-design: REST API design patterns including resource naming, status codes, pagination, filtering, error responses, versioning, and rate limiting for production APIs. (file: D:/projects/hospital-management-system-v2/.agents/skills/api-design/SKILL.md)
- article-writing: Write articles, guides, blog posts, tutorials, newsletter issues, and other long-form content in a distinctive voice derived from supplied examples or brand guidance. Use when the user wants polished written content longer than a paragraph, especially when voice consistency, structure, and credibility matter. (file: D:/projects/hospital-management-system-v2/.agents/skills/article-writing/SKILL.md)
- backend-patterns: Backend architecture patterns, API design, database optimization, and server-side best practices for Node.js, Express, and Next.js API routes. (file: D:/projects/hospital-management-system-v2/.agents/skills/backend-patterns/SKILL.md)
- coding-standards: Universal coding standards, best practices, and patterns for TypeScript, JavaScript, React, and Node.js development. (file: D:/projects/hospital-management-system-v2/.agents/skills/coding-standards/SKILL.md)
- content-engine: Create platform-native content systems for X, LinkedIn, TikTok, YouTube, newsletters, and repurposed multi-platform campaigns. Use when the user wants social posts, threads, scripts, content calendars, or one source asset adapted cleanly across platforms. (file: D:/projects/hospital-management-system-v2/.agents/skills/content-engine/SKILL.md)
- e2e-testing: Playwright E2E testing patterns, Page Object Model, configuration, CI/CD integration, artifact management, and flaky test strategies. (file: D:/projects/hospital-management-system-v2/.agents/skills/e2e-testing/SKILL.md)
- eval-harness: Formal evaluation framework for Claude Code sessions implementing eval-driven development (EDD) principles. (file: D:/projects/hospital-management-system-v2/.agents/skills/eval-harness/SKILL.md)
- frontend-patterns: Frontend development patterns for React, Next.js, state management, performance optimization, and UI best practices. (file: D:/projects/hospital-management-system-v2/.agents/skills/frontend-patterns/SKILL.md)
- frontend-slides: Create stunning, animation-rich HTML presentations from scratch or by converting PowerPoint files. Use when the user wants to build a presentation, convert a PPT/PPTX to web, or create slides for a talk or pitch. Helps non-designers discover their aesthetic through visual exploration rather than abstract choices. (file: D:/projects/hospital-management-system-v2/.agents/skills/frontend-slides/SKILL.md)
- investor-materials: Create and update pitch decks, one-pagers, investor memos, accelerator applications, financial models, and fundraising materials. Use when the user needs investor-facing documents, projections, use-of-funds tables, milestone plans, or materials that must stay internally consistent across multiple fundraising assets. (file: D:/projects/hospital-management-system-v2/.agents/skills/investor-materials/SKILL.md)
- investor-outreach: Draft cold emails, warm intro blurbs, follow-ups, update emails, and investor communications for fundraising. Use when the user wants outreach to angels, VCs, strategic investors, or accelerators and needs concise, personalized, investor-facing messaging. (file: D:/projects/hospital-management-system-v2/.agents/skills/investor-outreach/SKILL.md)
- market-research: Conduct market research, competitive analysis, investor due diligence, and industry intelligence with source attribution and decision-oriented summaries. Use when the user wants market sizing, competitor comparisons, fund research, technology scans, or research that informs business decisions. (file: D:/projects/hospital-management-system-v2/.agents/skills/market-research/SKILL.md)
- security-review: Use this skill when adding authentication, handling user input, working with secrets, creating API endpoints, or implementing payment or sensitive features. Provides a comprehensive security checklist and patterns. (file: D:/projects/hospital-management-system-v2/.agents/skills/security-review/SKILL.md)
- strategic-compact: Suggests manual context compaction at logical intervals to preserve context through task phases rather than arbitrary auto-compaction. (file: D:/projects/hospital-management-system-v2/.agents/skills/strategic-compact/SKILL.md)
- tdd-workflow: Use this skill when writing new features, fixing bugs, or refactoring code. Enforces test-driven development with 80%+ coverage including unit, integration, and E2E tests. (file: D:/projects/hospital-management-system-v2/.agents/skills/tdd-workflow/SKILL.md)
- verification-loop: A comprehensive verification system for Claude Code sessions. (file: D:/projects/hospital-management-system-v2/.agents/skills/verification-loop/SKILL.md)

### Available global system skills
- skill-creator: Guide for creating effective skills. This skill should be used when users want to create a new skill (or update an existing skill) that extends Codex's capabilities with specialized knowledge, workflows, or tool integrations. (file: C:/Users/NITRO/.codex/skills/.system/skill-creator/SKILL.md)
- skill-installer: Install Codex skills into $CODEX_HOME/skills from a curated list or a GitHub repo path. Use when a user asks to list installable skills, install a curated skill, or install a skill from another repo (including private repos). (file: C:/Users/NITRO/.codex/skills/.system/skill-installer/SKILL.md)

### How to use skills
- Discovery: The lists above are the skills available in this workspace. Skill bodies live on disk at the listed paths.
- Trigger rules: If the user names a skill (with `$SkillName` or plain text) OR the task clearly matches a skill's description shown above, you must use that skill for that turn. Multiple mentions mean use them all. Do not carry skills across turns unless re-mentioned.
- Missing or blocked: If a named skill is not in the list or the path cannot be read, say so briefly and continue with the best fallback.
- How to use a skill (progressive disclosure):
  1. After deciding to use a skill, open its `SKILL.md`. Read only enough to follow the workflow.
  2. When `SKILL.md` references relative paths (for example `scripts/foo.py`), resolve them relative to the skill directory listed above first, and only consider other paths if needed.
  3. If `SKILL.md` points to extra folders such as `references/`, load only the specific files needed for the request; do not bulk-load everything.
  4. If `scripts/` exist, prefer running or patching them instead of retyping large code blocks.
  5. If `assets/` or templates exist, reuse them instead of recreating from scratch.
- Coordination and sequencing:
  1. If multiple skills apply, choose the minimal set that covers the request and state the order you will use them.
  2. BMAD skills are the default fit for brainstorming, editorial review, document indexing, sharding, and party-mode workflows.
  3. ECC skills are the default fit for implementation patterns, API design, frontend work, testing, verification, security review, evaluation, and research or content workflows.
  4. If a request cleanly matches a system skill such as `skill-creator` or `skill-installer`, use that directly instead of inventing a local workaround.
- Announce which skill or skills you are using and why in one short line. If you skip an obvious skill, say why.
- Context hygiene:
  1. Keep context small: summarize long sections instead of pasting them, and only load extra files when needed.
  2. Avoid deep reference-chasing: prefer opening only files directly linked from `SKILL.md` unless blocked.
  3. When variants exist (frameworks, providers, domains), pick only the relevant reference files and note that choice.
- Safety and fallback: If a skill cannot be applied cleanly because of missing files or unclear instructions, state the issue, pick the next-best approach, and continue.

## ECC Integration
- ECC Codex support is installed at `D:/projects/hospital-management-system-v2/.codex/`.
- The Codex-specific supplement is `D:/projects/hospital-management-system-v2/.codex/AGENTS.md`.
- ECC skills were installed into `D:/projects/hospital-management-system-v2/.agents/skills/` and coexist with the existing BMAD skills.
- The project-level Codex config is `D:/projects/hospital-management-system-v2/.codex/config.toml`.
- ECC OpenCode support is installed at `D:/projects/hospital-management-system-v2/.opencode/`.
- The project-level OpenCode config is `D:/projects/hospital-management-system-v2/opencode.json`, with `.opencode/opencode.json` kept as the ECC mirror/reference copy.
- OpenCode is configured to load the shared ECC skills from `D:/projects/hospital-management-system-v2/.agents/skills/`.
