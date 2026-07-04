# CLAUDE.md — agent guidance for Arbiter of Knowledge

All-in-one Path of Exile 2 companion app (build planner, loot filter creator, build advisor). Kotlin Multiplatform, Gradle multi-module. The authoritative reference is [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — read it before structural changes; its Decision Records (DR-1…DR-8) are binding.

## Build & test

```sh
./gradlew build                      # compile all targets + all tests — MUST pass before any push
./gradlew test                       # tests only
./gradlew :core:dataset:jvmTest      # single-module tests
./gradlew :pipeline:ingest:run       # ingest CLI
```

JDK 21 via Gradle toolchains (auto-provisioned). Tests use [Kotest](https://kotest.io/) (`FunSpec` style used so far); serialization is kotlinx.serialization.

## Hard rules (review will block violations)

- **Module dependencies**: `:pipeline:*` may depend on `:core:dataset`, never the reverse. `:core:dataset` declares no project dependencies. Full target-state rules: ARCHITECTURE.md §2.
- **wasm compatibility (DR-7)**: `:core:*` (and future `:engine:*`, `:feature:*`, `:ui:*`) code in `commonMain` must compile for both `jvm` and `wasmJs`. No JVM-only APIs or dependencies in shared code — put platform needs behind interfaces.
- **Stat-ID-first (DR-1)**: never parse display text to derive game data. Everything is keyed by GGG internal stat/object IDs.
- **No PoB code or data (DR-2)**: Path of Building is inspiration only; PoB2 exists solely as a dev-time cross-check oracle.
- New modules follow the layout in `settings.gradle.kts` and the version catalog `gradle/libs.versions.toml` — add dependencies through the catalog, not inline versions.

## Working conventions for AI agents

- **Scope**: implement exactly what the issue asks. If the issue is unclear or you'd need to exceed its scope, stop and say so on the issue rather than improvising.
- **Branches**: `ai/issue-<n>` for orchestrator work.
- **Always run `./gradlew build` locally and get it green before pushing.** Every new behavior gets a Kotest spec in the owning module.
- **PRs**: title mirrors the issue title; body explains approach and trade-offs; end with `Closes #<n>`. Keep diffs small and single-purpose — the dual AI review gate (docs/AUTOMATION.md) rejects scope creep.
- **Docs**: if a change amends an architectural decision, update docs/ARCHITECTURE.md's Decision Records in the same PR.
