# Dataset schema (v1)

The contract between the data pipeline and everything downstream. Kotlin models live in `:core:dataset` (`io.github.jay9297.arbiter.core.dataset`); hand-written example files live under [`fixtures/`](../fixtures) and are what the pipeline tracks develop against. This page summarizes the models — the KDoc on the models is authoritative.

## Hard rules

1. **Everything is keyed by GGG internal stat/object IDs.** Display text (`name`, `displayText`) is informational, never a key, never parsed (DR-1).
2. **Every artifact file carries an explicit `schemaVersion`** (currently **1**, `DatasetSchema.VERSION`). Consumers refuse mismatched files with a typed `SchemaMismatch` error instead of misreading them.
3. **Decoding is strict**: unknown keys are an error, so schema drift surfaces immediately. New fields must ship with default values (additive changes don't bump the version; breaking changes do).
4. `StatId` is a value class over the GGG stat-id string (DR-5) — no generated enums.

Use `DatasetJson.decode<T>(text)` to read artifacts; it returns `Success`, `SchemaMismatch(expected, actual)`, or `Malformed(message)` — it does not throw.

## Artifacts

A dataset is one `manifest.json` plus five artifact files, all JSON.

### `manifest.json` — `DatasetManifest`

Entry point and integrity root: `gamePatch` (as GGG publishes it), `generatedAt` (ISO-8601 UTC), and one `ArtifactRef` per artifact kind with `fileName`, `sha256` (lowercase hex, verify before loading), and `sizeBytes`. Kinds: `tree`, `stats-catalog`, `mods`, `gems`, `item-bases`.

### `tree.json` — `TreeArtifact`

Flat passive-tree graph. `nodes`: GGG numeric node `id`, `kind` (`normal` | `notable` | `keystone` | `jewel-socket` | `class-start`), informational `name`, granted `stats` (`StatValue`: stat id + magnitudes, empty list for flag stats), flattened layout `x`/`y`, optional `ascendancyId`. `edges`: undirected node-id pairs, each pair once.

### `stats-catalog.json` — `StatsCatalogArtifact`

Every known stat: `id` (`StatId`), optional informational `displayText` (null for hidden/flag stats), `isLocal` for stats that apply to the granting object rather than the character. The stat-behavior registry (P0-6) validates against this catalog.

### `mods.json` — `ModsArtifact`

Rollable modifiers: GGG mod `id`, `domain` and `generationType` as raw GGG strings (their sets change per patch), `requiredLevel`, `stats` (`StatRange`: stat id + inclusive `min`/`max`; equal for fixed rolls), and `spawnWeights` (tag + relative weight, 0 disables; empty for non-spawning mods such as implicits).

### `gems.json` — `GemsArtifact`

Skill/support gems: GGG gem `id`, informational `name`, `tags`, and `levels` — per gem level: `level`, `requiredCharacterLevel`, and granted `stats` (`StatValue`).

### `item-bases.json` — `ItemBasesArtifact`

Base item types: GGG object `id`, informational `name`, `itemClass` (raw GGG string), `dropLevel`, `tags` (spawn-weight tags resolve against these), `implicitModIds` (resolved against `mods.json`), and numeric `properties` keyed by GGG property id (a map — the property set varies by item class).

## Versioning workflow

- Breaking change to any model → bump `DatasetSchema.VERSION`, regenerate fixtures, note the change in this doc.
- The fixtures are kept loadable by `FixturesSpec` in `:core:dataset`; referential integrity across artifacts is spot-checked there and enforced properly by the P0-10 validation suite.
