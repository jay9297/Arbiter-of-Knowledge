# AGENTS.md

Agent guidance for this repo lives in [CLAUDE.md](CLAUDE.md) — build/test commands, binding architecture rules, and working conventions. Read that file plus [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) before making changes.

Essentials:

- `./gradlew build` must pass before any push (compiles all targets incl. `wasmJs`, runs all Kotest specs).
- Module dependency rules and Decision Records DR-1…DR-8 in docs/ARCHITECTURE.md are binding; reviewers block violations.
- Reviewers: follow [docs/REVIEW_GUIDELINES.md](docs/REVIEW_GUIDELINES.md), including its verdict contract.
