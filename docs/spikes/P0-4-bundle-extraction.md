# P0-4 spike: extracting data tables from a local PoE2 install

Status: **complete — extraction path proven against synthetic data and verified against a real install** (2026-07-10, Steam PoE2 on Linux; see [§5](#5-real-install-verification)).

Issue: [#5](https://github.com/jay9297/Arbiter-of-Knowledge/issues/5). Deliverables per the time-box: a working extraction path and a written decision on the long-term approach. Both are below.

---

## 1. How PoE2 stores its data

PoE2 installs (Steam/Epic/standalone since the bundle rework) keep game data as loose files under `Bundles2/`:

- **`_.index.bin`** — the catalog. Itself a *bundle* (see below); its decompressed payload has four sections:
  1. *bundle records*: bundle name (path, no extension) + uncompressed size;
  2. *file records*: `murmur64a(lowercased path)` → (bundle index, offset, size);
  3. *directory records*: `murmur64a(dir path)` → slice of the path-reps blob;
  4. *path-reps*: a nested bundle encoding all path strings via a prefix-reuse scheme.
- **`*.bundle.bin`** — containers: a 60-byte fixed header (uncompressed size, Oodle codec id, block count, block granularity of 256 KiB) + per-block compressed sizes + independently **Oodle**-compressed blocks (Kraken, id 8, in current data; Mermaid 9 / Leviathan 13 also reserved).
- A file is extracted by hashing its path, looking up (bundle, offset, size) in the index, and decompressing only the blocks of that bundle overlapping the slice.

Format reference: [poe-tool-dev ggpk.discussion wiki — Bundle scheme](https://github.com/poe-tool-dev/ggpk.discussion/wiki/Bundle-scheme); cross-checked against `bun.cpp` in [zao/ooz](https://github.com/zao/ooz) and `lib/src/bundles/` in [SnosMe/poe-dat-viewer](https://github.com/SnosMe/poe-dat-viewer).

Two details that matter on patch day:

- **Path hashing** is MurmurHash64A over the ASCII-lowercased path (trailing slashes stripped), seed `0x1337b33f` today. The seed is *not* guaranteed: the root directory record's hash is the murmur finalizer applied to the seed, and every finalizer step is invertible mod 2⁶⁴ — `bun` recovers the seed from the index at runtime rather than hard-coding it, and our parser does the same (`MurmurHash64A.recoverSeed`).
- Since patch 3.21.2 the index stores **no case information**; all paths are effectively lowercase. PoE2 has only ever used this scheme, so the legacy FNV path-hash variant is not implemented.

**Oodle is the hard part.** It is RAD Game Tools' proprietary codec with no official non-Windows redistributable and no JVM implementation. The community standard is **ooz** (powzix's clean-room decompressor; maintained fork [zao/ooz](https://github.com/zao/ooz), releases through Oct 2025), which everything else wraps: PoB2's `bun_extract_file.exe` is built from it, and poe-dat-viewer runs it compiled to WASM (`ooz-wasm`).

## 2. Ecosystem survey

| Tool | Stack | PoE2 | Notes |
|---|---|---|---|
| [zao/ooz](https://github.com/zao/ooz) (`libooz`, `bun_extract_file`) | C++ / CMake | yes | What PoB2 uses for data export. Prebuilt binaries: Windows x64 only. **Verified in this spike:** `libooz` + `ooz` CLI build cleanly on Linux x64/gcc; `bun_extract_file` from master does *not* (missing `unicase.h` in-tree). No license file (clean-room reimplementation of a proprietary codec) — fine for an offline pipeline tool, must never ship in the app. |
| [SnosMe/poe-dat-viewer](https://github.com/SnosMe/poe-dat-viewer) / `pathofexile-dat` npm lib | TypeScript / Node, MIT | yes | Reads a local Steam install or the patch CDN; decompresses via `ooz-wasm`. Cross-platform reference tool; also the schema source for P0-5. |
| [aianlinb/LibGGPK3 (LibBundle3)](https://github.com/aianlinb/LibGGPK3) | C# / .NET | yes | Cross-platform, active. **AGPL-3.0** — unacceptable license entanglement even dev-side; rejected. |
| Rust crates ([poe-bundle](https://github.com/ex-nihil/poe-bundle), [ggpk-explorer](https://github.com/juddisjudd/ggpk-explorer)) | Rust | partial | Same ooz dependency underneath; adds a second native toolchain for no benefit over C++ libooz. |

There is no JVM-native Oodle/bundle library; whatever we choose wraps ooz in some form.

## 3. Decision

**Own the container/index parsing in pure Kotlin; isolate Oodle block decompression behind a one-method `Decompressor` interface, implemented by a JNA binding to `libooz`. Keep `bun_extract_file` wrapped behind the same `BundleExtractor` interface as the documented stopgap/fallback.**

Implemented in this spike as `:pipeline:extract`:

```
BundleExtractor (interface)            ← the isolation boundary the AC requires
├── IndexBundleExtractor               ← chosen path: pure-Kotlin index/bundle parsing
│     └── Decompressor (interface)     ←   the only non-JVM seam
│           └── OozDecompressor        ←   JNA → libooz (Ooz_Decompress, 1 symbol)
└── BunExtractFileTool                 ← stopgap: shells out to zao/ooz's CLI
```

Rationale:

- **Patch-day independence is the whole point of Track B** (DR-3). Owning the index parser means a GGG format tweak is fixed by us the same day, not by waiting for a third-party release. The parser is small (~300 lines incl. seed recovery) and the format has been stable for years.
- **The JNA surface is minimal**: one C function (`Ooz_Decompress`, mirrors the `OodleLZ_Decompress` signature), no callbacks, no structs. This is the thinnest possible native seam; swapping it (e.g. for a WASM-based backend) touches one class.
- **Why not wrap a community tool wholesale**: `bun_extract_file` currently doesn't build from master on Linux (CI's platform); LibBundle3 is AGPL; `pathofexile-dat` would put Node in the pipeline's runtime and a third-party release cadence back on the critical path.
- **Considered and kept in reserve — `ooz-wasm` via a JVM WASM runtime** (e.g. Chicory): zero native code, fully portable, but adds a heavyweight dependency and unproven per-block overhead for a pipeline that runs offline anyway. Revisit only if native library management becomes painful.

### Native-dependency implications per OS

`libooz` is a single shared library with no dependencies of its own (the libsodium requirement applies only to the `bun` tools, not `libooz`):

| OS | Status |
|---|---|
| Linux x64 | **Verified in this spike**: `cmake -DCMAKE_BUILD_TYPE=Release && make libooz` on gcc/Ubuntu → `liblibooz.so`; JNA round-trip against a real Kraken stream passes (`OozDecompressorSpec`). This is the only OS the pipeline *must* support (CI). |
| Windows x64 | Prebuilt binaries ship with each zao/ooz release (`libooz.dll`); also buildable with MSVC (upstream ships the .sln). |
| macOS x64/arm64 | Upstream states x64+ARM64 build support; unverified here — verify when a mac contributor needs it. |

The library is discovered at runtime via the `ARBITER_LIBOOZ` env var (or `--libooz`), so nothing native is committed to the repo. A pinned-commit CI build step (or a checked-in prebuilt per platform under `tools/`) is P0-5-adjacent work.

### Patch-day failure modes

| Failure | Symptom | Response |
|---|---|---|
| GGG rotates the murmur seed | Historically plausible (seed changed at 3.21.2) | **Already handled**: seed is recovered from the root-dir hash and validated; only a full hash-algorithm change breaks us. |
| Hash algorithm / index layout change | `BundleIndex.parse` throws `IllegalStateException` (loud, immediate) | Fix the Kotlin parser (ours, same-day); fall back to `--tool bun_extract_file` if the community patches faster. |
| New Oodle codec in `first_file_encode` | `Ooz_Decompress` returns wrong size → `DecompressionException` naming the codec id | Rebuild libooz from updated ooz; stopgap tool has the same dependency, so the real hedge is that GGG has never changed codec mid-game. |
| Silent corruption | **ooz is not fuzz-safe** — corrupt input can decode to garbage without error (verified: a bit-flipped Kraken stream "succeeds") | Never trust the codec for integrity: dataset artifacts are hash-verified (P0-2 manifest) and `.datc64` parsing (P0-5) validates structure. Truncation *is* detected reliably. |
| Standalone client uses `Content.ggpk` container | `locateBundlesDir` fails with an explicit GGPK message | Steam/Epic installs use loose bundles (unverified for the PoE2 standalone client — open question). `BunExtractFileTool` reads GGPK; add GGPK framing to the Kotlin side only if real demand appears (it's a simple record format). |

## 4. What was proven in this spike

All of the following ran in this repo's CI-equivalent environment (Linux, JDK 21):

1. **Real Kraken decompression on the JVM** — `liblibooz.so` built from zao/ooz source; `OozDecompressorSpec` decompresses a committed, genuine Kraken stream (`src/test/resources/kraken/`, produced by `ooz -z --kraken -4`) byte-identically via JNA.
2. **Full extraction chain, end to end** — a synthetic `Bundles2/` install (three ~300 KB tables in a multi-block bundle, blocks Kraken-compressed with the real codec, index built to the byte-exact format incl. murmur hashes and path-reps) was extracted with the module's CLI; all three SHA-256 hashes matched the source bytes:
   ```
   gradle :pipeline:extract:run --args="--install <dir> --out <dir> --libooz <liblibooz.so> data/stats.datc64 ..."
   ```
3. **Format parsing under test without native code** — hermetic unit tests cover header parsing, block slicing (incl. exact-granularity and cross-block slices), index sections, path-reps expansion, case-insensitive lookup, and seed recovery from a rotated seed (39 tests, no native lib needed; the Oodle-backed spec is opt-in via `ARBITER_LIBOOZ`).
4. **Murmur implementation cross-checked** — Kotlin vectors generated from an independent Python port of the canonical C implementation; seed-recovery inverse verified for arbitrary seeds.

## 5. Real-install verification

Ran 2026-07-10 against a Steam PoE2 install on Linux (buildid 24032180, loose `Bundles2/` — confirming Steam installs do not use `Content.ggpk`). Reference tool: the Linux `bun_extract_file` + `liblibooz.so` from a local PathOfBuilding-PoE2 checkout (`src/Export/ggpk/`), which is exactly PoB2's export path. Same `liblibooz.so` supplied to our extractor via `--libooz`.

Findings:

- **Path move**: the tables are no longer at `data/*.datc64` — current PoE2 data has them under `data/balance/` (e.g. `data/balance/stats.datc64`), with per-language copies in `data/balance/<language>/`. Both tools agree; only the spike's assumed paths were stale.
- **Hash comparison (acceptance criterion, 4 tables)** — all SHA-256 identical between our extractor and `bun_extract_file`:

  | Table | Size | SHA-256 (both tools) |
  |---|---|---|
  | `data/balance/stats.datc64` | 5,262,028 | `5487fefc…d098e0a8` |
  | `data/balance/mods.datc64` | 13,539,600 | `6f05d975…b8f64785` |
  | `data/balance/skillgems.datc64` | 397,584 | `501b9ea4…d2447c63` |
  | `data/balance/baseitemtypes.datc64` | 2,816,986 | `9f6a9319…0ab66671` |

  *full hashes in the CLI output; every pair matched exactly.*
- **Index parsing at scale**: `--list` produced 4,202,097 paths, and the sorted listing is byte-identical to the reference tool's `list-files` output (seed recovered: `0x1337b33f`).

One environment note: the Kotlin compiler (2.x under Gradle 8.14.3) fails to parse the JetBrains Runtime 25 version string (`IllegalArgumentException: 25.0.2` from the embedded `JavaVersion.parse`); building with a Temurin 21 `JAVA_HOME` works. Irrelevant to CI (JDK 21) but worth knowing for local runs.

## Remaining work

Pin a zao/ooz commit and add a CI step (or checked-in binaries) for libooz; confirm whether the PoE2 *standalone* client uses loose bundles or `Content.ggpk` (Steam confirmed loose above); check whether zao/ooz release *tags* build `bun_extract_file` on Linux (master@2026-07 is missing `unicase.h` — only relevant to the stopgap).
