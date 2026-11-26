# AGENTS.md — Zensy Asistente Bolivia Lab (`zensy-ia-bolivia-lab`)

Follow `CLAUDE.md` as the single source of truth (`ZENSY-BIA-PRD-UNIFIED-v1.1`).

## Key Commands
- **Kotlin Format, Unit/Property Tests & JaCoCo (>= 85%)**: `./gradlew spotlessApply check`
- **Frontend Typecheck & Unit Tests (Vitest)**: `npm run typecheck && npm test`
- **Playwright + Axe WCAG 2.2 AA E2E**: `npm run test:e2e`

## Multi-Agent CLI Policy on Jarvis
- For OpenAI/GPT tasks: invoke **`codex exec`** via CLI login (`unset OPENAI_API_KEY` in child env so CLI subscription auth is used, `0` raw API calls).
- For Anthropic/Claude tasks: invoke **`claude -p`** (`Claude Code` CLI login, `unset ANTHROPIC_API_KEY` in child env so CLI subscription auth is used, `0` raw API calls).
