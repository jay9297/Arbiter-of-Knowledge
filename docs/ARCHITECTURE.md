# Arbiter of Knowledge — Architecture Specification

An all-in-one companion application for Path of Exile 2: build planner, loot filter creator, and build advisor. Net-new project — Path of Building is inspiration, not a dependency.

This document is the reference the epics point at. Change it by PR; record significant direction changes in the [Decision Records](#7-decision-records).

---

## 1. Vision & goals

1. **Streamlined patch updates.** When GGG ships a patch, new nodes/items/gems flow into the app by running a data pipeline against GGG's published tree JSON and the game's own data files — not by waiting weeks for hand-written parser updates. The irreducible hand-maintained part (what a stat *means* for the math) is isolated into one validated, community-editable registry, and every gap is surfaced as a ranked triage queue instead of a silent wrong number.
2. **One-stop shop with a better UI.** Build planner, loot filter creator, and a build advisor that teaches new players buildcraft — modular by construction so features grow by adding modules and data packs, not by monumental refactors.
3. **Cross-platform, OS-agnostic.** One Kotlin Multiplatform codebase. Adoption order: **desktop first, web (wasm) second, Android last.**

## 2. Target module map

Gradle multi-module KMP. Modules below span all phases; each epic builds a slice.

```
core/
  :core:dataset      Typed models + serialization for pipeline artifacts (Phase 0)
  :core:data         Runtime dataset loading, validation, indices, patch switching
  :core:tree         Passive-tree graph model: allocation state, pathfinding, stat sums
  :core:build        User documents: builds & filters, persistence, versioning/migration
  :core:filter       Loot-filter rule model, .filter codegen, item-matching evaluator

engine/
  :engine:api        Typed CalcRequest/CalcResult + breakdown model — the stable boundary
  :engine:calc       Pure-Kotlin calculation engine (Phase 2); interprets the stat registry

feature/
  :feature:planner   Tree planner UX (renderer interactions, stat panels)
  :feature:filter    Filter editor UX (rule editing, live item preview)
  :feature:advisor   Upgrade finder + guided buildcraft (Phase 3)

ui/
  :ui:foundation     Theme, typography, shared components (wasm-compatible, no JVM deps)

app/
  :app:desktop       Compose Desktop entry point (first target)
  :app:web           Compose/wasm entry point (second target)
  :app:android       Android entry point (last target)

pipeline/            (Phase 0 — runs offline, not shipped in the app)
  :pipeline:extract  Bundle extraction from a local PoE2 install (index parsing + Oodle via libooz)
  :pipeline:ingest   GGG tree JSON + .datc64 parsing + domain mapping
  :pipeline:registry Stat-behavior registry loading/validation + unmapped-stats report

tooling/
  :tooling:pob-crosscheck  Dev-only differential harness vs PoB2 (never shipped)
```

### Dependency rules (enforced, not aspirational)

- `feature:*` depend on `core:*` and `:engine:api` only — never on `:engine:calc` directly, never on `app:*`.
- `:engine:calc` depends on `:engine:api`, `:core:dataset`, `:core:data`. No UI dependencies anywhere in `engine/` or `core/`.
- Nothing depends on `app:*`; apps are pure composition roots.
- `:core:*`, `:engine:*`, `:feature:*`, `:ui:*` must compile for `desktop` **and** `wasmJs` targets in CI from day one (web is the second platform; wasm-incompatibility must fail the PR that introduces it, not the web epic a year later). Platform-specific needs go behind interfaces implemented in `app:*`.
- `pipeline/` is JVM-only and never a runtime dependency of the app; the app consumes its *output* (datasets).

## 3. Data flow

```
GGG tree JSON ─────────┐
                       ├─► :pipeline:ingest ─► versioned dataset ─► GitHub Release
PoE2 install ─► extract ┘        │               (manifest + tree,      │
(.datc64 via community           │                stats, mods, gems,    ▼
 schemas)                        │                item-bases JSON)   :core:data (app runtime)
                                 ▼                                      │
                     :pipeline:registry                                 ▼
                     stat registry (hand-curated data) ──────────► :engine:calc
                                 │                                 interprets registry
                                 ▼                                 descriptors as data
                     unmapped-stats report ─► CI gate + triage queue
```

Key properties:

- **Everything keyed by GGG internal stat/object IDs — display text is never parsed for game data.** This is the single largest structural difference from PoB and the reason patch updates are cheap: new numbers on known stats flow through with zero human work.
- **The stat registry is the one hand-curated layer.** It maps stat IDs to declarative calc-behavior descriptors (aggregation form, target quantity, conditions), with per-entry provenance. Contributors teach the app new stats by data PR, never engine code.
- **The unmapped-stats loop is the patch-day process:** run pipeline → CI fails on unmapped stats in playable content → triage queue ranked by prevalence → registry PRs → green.
- Datasets are versioned, hash-verified, and delivered independently of app releases (bundled at install, updatable in-app).

## 4. Correctness strategy

Losing PoB's years-verified math was the accepted cost of building net-new. Trust is rebuilt three ways:

1. **In-game verification protocol** (established by Phase 2's defence-pools work): documented test characters reproduced in-game, sheet values recorded, engine must match exactly where the game shows a number. Offence verified per-archetype with an explicit tolerance policy.
2. **PoB2 as a development-time cross-check oracle** (`:tooling:pob-crosscheck`): translate a build, run PoB2 headless, diff selected stats. Disagreement produces an investigation report, not a verdict. Zero shared code or data; never shipped to users.
3. **Explainable breakdowns everywhere**: every displayed number carries a source-by-source trail (deep-linked to tree nodes/items). Breakdowns are threaded through the engine from the first stat — retrofitting them roughly doubles calc work (lesson from the PoB2 architecture review).

Plus the standing Phase 0 machinery: registry schema validation, dataset referential-integrity suites, cross-patch drift alarms, golden snapshots.

## 5. Platform strategy

Order: **desktop → web (wasm) → Android.**

- **Desktop** (Phase 1): Compose Desktop, jpackage installers, full feature surface. The development and release baseline.
- **Web** (post-Phase-1 epic, may overlap Phase 2): the highest-reach target and the priority after desktop. Consequences accepted *now*: all shared modules compile to `wasmJs` in CI from the first scaffold; no JVM-only libraries in shared code; storage behind an interface (desktop: app-data dir; web: OPFS/IndexedDB); tree-renderer perf validated on wasm during Phase 1 (smoke test), not discovered during the web epic. Known risks owned deliberately: Compose/wasm maturity, browser memory for the full tree, bundle size.
- **Android** (last): lowest priority. Mobile is a *redesign* of information density, not a responsive shrink — planned as its own epic when the product has earned it. iOS is out of scope until Android proves the mobile UX.

## 6. Contribution & modularity model

- **Lowest barrier first — data PRs:** stat-registry entries, advisor rule packs, filter presets, build templates. Schema-validated in CI; a contributor needs game knowledge, not engine knowledge.
- **Module boundaries are the extension mechanism** for code contributions: features are isolated Gradle modules against stable `core`/`engine:api` surfaces, so a new feature (or a community fork of one) doesn't require understanding the whole app.
- **No runtime plugin system until there are plugins.** Revisit when at least two concrete community features are blocked on it (recorded as DR-6).
- Concurrency discipline: at most ~3 parallel workstreams; beyond that, review debt outpaces speed (this shaped every epic's track structure).

## 7. Decision records

Short-form ADRs. Amend by PR with a new entry; don't rewrite history.

| # | Decision | Rationale | Rejected alternative |
|---|---|---|---|
| DR-1 | **Stat-ID-first data pipeline; never parse display text for game data.** | Text parsing is why PoB needs ~3,800 hand-written patterns and weeks per patch; stat IDs make numeric patch changes fully automatic. | PoB-style English mod-text parser. |
| DR-2 | **Pure-Kotlin engine; no embedded Lua, no PoB code/data.** | Project goal is full divorce; pure KMP removes all per-platform interop and licensing entanglement. PoB2 kept only as a dev-time oracle (§4). | Strangler-fig embedding of PoB's Lua engine (earlier plan, withdrawn on the net-new decision). |
| DR-3 | **Consume GGG-published tree JSON + game-file extraction via community schemas.** | Primary sources; no third-party tool's release cadence in the patch-day critical path (a documented stopgap extractor binary is acceptable short-term). | Consuming PoB's generated data files. |
| DR-4 | **Kotlin Multiplatform + Compose Multiplatform; kotlinx.serialization; Kotest.** | Maintainer expertise; one codebase across desktop/web/Android; mainstream language lowers the contribution barrier for everything around the engine. | Per-platform native apps; Lua fork improvement. |
| DR-5 | **StatId = value class over interned string + build-time literal validation. No generated enum.** | Closed enums explode per patch and break on dynamically-composed ids; validation gives the typo-safety without the churn. | Generated `StatId` enum. |
| DR-6 | **No runtime plugin loader in v1; extensibility = data packs + module boundaries.** | Plugin systems built before plugins exist are speculative complexity; data packs cover the near-term community surface. | Dynamic plugin architecture up front. |
| DR-7 | **Desktop → web → Android adoption order; shared code wasm-compatible from day one.** | Web is the reach play and the user's priority; paying the wasm-compat constraint early is cheap, retrofitting it is not. Android demand is unproven. | Desktop → Android → web (original draft order). |
| DR-8 | **Phase 3 (advisor) hard-gated on Phase 2 engine trust criteria.** | Advice built on wrong math harms the exact users it targets. | Ship advisor early on data-level heuristics. |
| DR-9 | **Own bundle/index parsing in Kotlin; Oodle decompression behind a one-method interface bound to libooz via JNA; `bun_extract_file` kept as documented stopgap.** | Keeps patch-day format fixes in our hands with the thinnest possible native seam; full analysis in [docs/spikes/P0-4-bundle-extraction.md](spikes/P0-4-bundle-extraction.md). | Wrapping a community extractor wholesale (Windows-only / AGPL / Node-runtime options all worse). |

## 8. Roadmap

| Phase | Epic | Scope | Estimate | Status |
|---|---|---|---|---|
| 0 | [#1 — Data Pipeline](https://github.com/jay9297/Arbiter-of-Knowledge/issues/1) | GGG data → versioned datasets + stat registry + unmapped-stats CI | 4–8 weeks | Specced (stories #2–#11) |
| 1 | [#12 — App Shell & First Verticals](https://github.com/jay9297/Arbiter-of-Knowledge/issues/12) | Desktop app: tree planner (no calc) + loot filter editor → **first public release** | ~2–3 months | Specced (stories #13–#22) |
| — | Web target epic | `:app:web` on wasm; created after Phase 1 ships, may overlap Phase 2 | TBD | Not yet specced (see DR-7) |
| 2 | [#23 — Calc Engine & Item Import](https://github.com/jay9297/Arbiter-of-Knowledge/issues/23) | Pure-Kotlin engine (defence → offence), breakdowns, item import, PoB cross-check | 4–8 months | Coarse (stories #24–#29, `needs-refinement`) |
| 3 | [#30 — Build Advisor & Expansion](https://github.com/jay9297/Arbiter-of-Knowledge/issues/30) | Upgrade finder, guided buildcraft, community content packs | 1–3 months MVP, open-ended | Coarse (stories #31–#34, gated on Phase 2) |

Estimates assume one experienced Kotlin engineer orchestrating multiple LLM agents (≤3 concurrent workstreams); the constraint is human review and in-game verification, not code throughput. Cumulative milestones: first public release ~3–4 months in; trustworthy build math ~9–15 months; advisor after. Ongoing per-patch cost: run the pipeline, triage the unmapped-stats queue — cheap by design, never zero.
