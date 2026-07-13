# Arbiter of Knowledge

An all-in-one companion application for Path of Exile 2: build planner, loot filter creator, and build advisor. Net-new project — Path of Building is inspiration, not a dependency.

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the full architecture specification, decision records, and roadmap. Work is tracked as phased epics in the [issue tracker](https://github.com/jay9297/Arbiter-of-Knowledge/issues).

## Repository layout

Gradle Kotlin Multiplatform multi-module build. Current modules (Phase 0 scaffold — the [target module map](docs/ARCHITECTURE.md#2-target-module-map) grows per phase):

| Module | Type | Purpose |
|---|---|---|
| `:core:dataset` | KMP (`jvm` + `wasmJs`), pure `commonMain` | Typed models + serialization for pipeline artifacts (manifest, tree, stats, mods, gems, item bases). The contract every pipeline track and the app runtime build against. |
| `:pipeline:ingest` | JVM CLI | Offline data pipeline: GGG tree JSON ingestion, game-file extraction, `.datc64` parsing, domain mapping. Runs at patch time, never shipped in the app. |
| `:pipeline:registry` | JVM library | Stat-behavior registry loading/validation and the unmapped-stats report — the one hand-curated data layer. |

The dataset artifact schema is documented in [docs/DATASET_SCHEMA.md](docs/DATASET_SCHEMA.md); hand-written example files under [`fixtures/`](fixtures) are the reference the pipeline tracks develop against.

### Dependency rules

- `:pipeline:*` depend on `:core:dataset`, never the reverse. `:core:dataset` declares no project dependencies, so a reverse edge is impossible without a build-file change that review will catch (and Gradle would reject as a cycle).
- `:core:dataset` is pure `commonMain` and compiles for **both** `jvm` and `wasmJs` in every build. A JVM-only dependency in shared code fails the PR that introduces it, not the web epic later (see DR-7).
- `pipeline/` modules are JVM-only and will never be a runtime dependency of the app; the app consumes their *output* (versioned datasets).

## Building

Requires JDK 21 (the build uses Gradle toolchains, so a matching JDK is provisioned automatically if missing).

```sh
./gradlew build   # compile all targets + run all tests
./gradlew test    # tests only
```

## Running the ingest CLI (stub)

```sh
./gradlew :pipeline:ingest:run
```

The CLI is a stub: it prints a banner and exits. Real ingest steps arrive with the Phase 0 stories ([#1](https://github.com/jay9297/Arbiter-of-Knowledge/issues/1)).

## Testing

Tests use [Kotest](https://kotest.io/). Each module has at least one spec proving the toolchain; run a single module's tests with e.g.

```sh
./gradlew :core:dataset:jvmTest
./gradlew :pipeline:ingest:test
./gradlew :pipeline:registry:test
```

CI (GitHub Actions) runs `./gradlew build` on every PR and on pushes to `main`.

## Autonomous workflow

During the pre-community phases, issues are implemented by AI agents and every PR must be approved by **two independent AI reviewers** (Claude and GLM-5.2) plus green CI before it auto-merges. How it works, one-time setup, and the runbook: [docs/AUTOMATION.md](docs/AUTOMATION.md). Agent conventions live in [CLAUDE.md](CLAUDE.md); the shared review rubric is [docs/REVIEW_GUIDELINES.md](docs/REVIEW_GUIDELINES.md).

## License

[MIT](LICENSE)
