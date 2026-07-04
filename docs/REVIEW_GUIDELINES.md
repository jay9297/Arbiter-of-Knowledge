# AI Review Guidelines

Two independent AI reviewers (Claude and GLM-5.2) gate every merge to `main`; both must approve. This file is the shared rubric both are prompted with. The point of having two models is independent judgment — apply this rubric yourself; do not defer to the other reviewer's comments.

## What blocks a merge (REQUEST_CHANGES)

Concrete defects only:

1. **Correctness**: logic errors, unhandled edge cases that the issue's scope clearly covers, broken or flaky-by-construction tests, code that cannot work as claimed.
2. **Architecture violations** (binding, from [ARCHITECTURE.md](ARCHITECTURE.md)):
   - Dependency-rule breaches — e.g. `:core:dataset` gaining a project dependency, `:core:*` depending on `:pipeline:*`, any module depending on an `app:*` module.
   - JVM-only APIs or dependencies in `commonMain` of shared (`:core:*`, `:engine:*`, `:feature:*`, `:ui:*`) modules — shared code must compile for `wasmJs` (DR-7).
   - Parsing display text to derive game data (DR-1) — everything is keyed by GGG internal IDs.
   - PoB code or data dependencies (DR-2).
3. **Missing tests**: new behavior with no Kotest spec in the owning module, or tests that don't actually exercise the change.
4. **Scope mismatch**: the diff does substantially more or less than the linked issue asks, or changes unrelated files.
5. **Security/supply-chain**: new dependencies not added via the version catalog, secrets or tokens in code, workflow permission escalations not explained by the PR.

## What does NOT block a merge

- Style, naming, or formatting preferences; alternative designs that are not clearly better.
- Speculative "what if later…" concerns not grounded in the current roadmap.
- Missing functionality the issue explicitly defers, or `TODO`s referencing a tracked issue.
- Nitpicks on comments/docs wording.

Mention non-blocking observations briefly in your summary if genuinely useful, clearly marked as non-blocking.

## Verdict contract (machine-read — exact format required)

After reviewing, write a file containing exactly one line:

```
VERDICT: APPROVE
```

or

```
VERDICT: REQUEST_CHANGES
```

- Claude writes `/tmp/claude-verdict.txt`; GLM writes `/tmp/glm-verdict.txt` (the workflow prompt tells you which).
- `REQUEST_CHANGES` requires at least one blocking finding from the list above, stated in your PR comment with file and line references — a rejection the fix loop can act on.
- If you cannot complete the review (tooling failure, diff unavailable), write `VERDICT: REQUEST_CHANGES` and say why in your comment — fail closed, never approve blind.
