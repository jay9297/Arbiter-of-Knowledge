# Autonomous AI Workflow

How issues in this repo get implemented, reviewed, and merged with (almost) no human in the loop during the pre-community phases. The human's job shrinks to: writing/labeling issues, watching the queue, and rescuing anything labeled `ai:stuck`.

## The loop

```
issue (ai:ready)
   │  AI Orchestrator (cron, every 2h; ≤3 AI PRs in flight)
   ▼
Claude implements → branch ai/issue-N → PR (ai:generated, auto-merge armed)
   │
   ├─► CI: Build & test          ─┐
   ├─► claude-review (Claude)     ├─ required status checks on main
   └─► glm-review (GLM-5.2)      ─┘
   │
   ├─ all green ──► auto-merge → issue closed
   └─ a reviewer rejects ──► fix loop: Claude addresses feedback, pushes,
                             reviews re-run (max 3 rounds → ai:stuck)
```

### Components

| Piece | File | What it does |
|---|---|---|
| Dual review gate | `.github/workflows/ai-review.yml` | Two independent reviewers on every PR: Claude (`anthropics/claude-code-action`) and GLM-5.2 (`anomalyco/opencode/github`, model `opencode-go/glm-5.2`). Each job fails unless its agent writes `VERDICT: APPROVE` (rubric: [REVIEW_GUIDELINES.md](REVIEW_GUIDELINES.md)), which is what makes "both AIs must approve" enforceable as required status checks. Also contains the fix loop. |
| Orchestrator | `.github/workflows/ai-orchestrator.yml` | Cron (gated on repo variable `AI_ORCHESTRATOR_ENABLED`) + manual dispatch. Deterministically picks the next open `ai:ready` issue — capacity ≤3 open AI PRs, phase order, `Blocked by: #N` refs all closed, author must be owner/collaborator — labels it `ai:in-progress`, then Claude implements it and opens an auto-merging PR. |
| Label bootstrap | `.github/workflows/ai-labels.yml` | One-shot `workflow_dispatch` that creates all `ai:*` labels. |
| Agent guidance | `CLAUDE.md`, `AGENTS.md` | Conventions the implementer/fixer follow. |

### Why status checks instead of PR approvals

Bot reviews all come from the same identity (`github-actions[bot]`), so "2 required approvals" can't distinguish the two models — and approvals from the token that created the PR don't count anyway. Verdict-gated jobs as required status checks give the same guarantee with none of that fragility.

### Token identity (the big gotcha)

Events created with the default `GITHUB_TOKEN` do **not** trigger other workflows (GitHub's loop prevention). So the implementer and fixer run under the Claude GitHub App token (provided automatically by `claude-code-action`): its PRs trigger CI + reviews, its pushes re-trigger reviews, and auto-merge armed by it produces a merge that triggers the `main` CI run. Reviewer comments and labels deliberately use `GITHUB_TOKEN` — they *shouldn't* trigger anything.

## One-time setup (repo owner)

1. **Merge the automation PR**, then run the **Bootstrap AI labels** workflow (Actions tab → run manually).
2. **Secrets** (Settings → Secrets and variables → Actions):
   - `CLAUDE_CODE_OAUTH_TOKEN` — run `claude setup-token` locally (bills Claude subscription, not API credits).
   - `OPENCODE_API_KEY` — OpenCode Zen dashboard key (Go plan covers `opencode-go/glm-5.2`).
3. **Claude GitHub App** installed on the repo (already true if Claude Code sessions work here).
4. **Smoke-test the reviewers** before creating the ruleset: open any small test PR (one that does **not** touch `.github/workflows/ai-review.yml` — see limitation below) and confirm both `claude-review` and `glm-review` post comments and produce verdicts. Failure signatures to know:
   - `Model not found: opencode-go/glm-5.2` → the `OPENCODE_API_KEY` secret is missing/empty; the provider only registers when its key is present. If the key is set and it *still* fails, switch models without editing the workflow by creating repo variable `GLM_REVIEW_MODEL` (try `opencode/glm-5.2` for Zen pay-per-use, or add a `ZAI_API_KEY` secret and set `zai/glm-5.2`).
   - `Workflow validation failed … identical content to the default branch` from claude-review → see limitation below; expected on PRs that modify the review workflow itself.
5. **Repo settings**: General → enable **Allow auto-merge** (squash).
6. **Ruleset** (Settings → Rules → Rulesets → New branch ruleset):
   - Target: `main` (include default branch). Enforcement: Active.
   - ✅ Require a pull request before merging — **0 required approvals** (the AI gate replaces them).
   - ✅ Require status checks to pass: `Build & test`, `claude-review`, `glm-review` (they appear in the picker after step 4's run).
   - ✅ Block force pushes.
   - Bypass list: repository admin (you), for emergencies only.
7. **Dry-run the orchestrator**: label one small issue `ai:ready`, run **AI Orchestrator** via workflow_dispatch, watch a full issue → PR → review → (fix) → auto-merge cycle.
8. **Go autonomous**: Settings → Secrets and variables → Actions → Variables → create `AI_ORCHESTRATOR_ENABLED` = `true`. The cron (every 2 hours) takes over. Delete or flip the variable to pause.

## Runbook

- **Pause everything**: set `AI_ORCHESTRATOR_ENABLED` to `false` (stops new work); optionally disable the *AI Review* workflow (stops merges, since required checks then never pass).
- **`ai:stuck`** (on a PR: fix loop hit 3 rounds; on an issue: implementer gave up): read the trail, fix or close it yourself, remove the label. Remove any `ai:iteration-*` labels to reset the fix-loop counter before re-running reviews.
- **Prioritize**: the orchestrator takes `ai:ready` issues in phase → issue-number order; control it by choosing what carries `ai:ready`. A specific issue can be force-dispatched via workflow_dispatch input.
- **Back to human-gated merges**: ruleset → set required approvals to 1. Everything else keeps working; you become the merge button again.
- **Costs**: every review round is 2 agent runs; every fix round adds an implementer run. The 3-round cap bounds worst-case per-PR spend at 1 implement + 4×2 reviews + 3 fixes. The ≤3-in-flight capacity bounds concurrency.

## Known limitations

- **PRs that edit `ai-review.yml` fail their own review gate**: `claude-code-action` refuses to run unless the workflow file content is identical to the default branch (anti-tamper — otherwise a PR could rewrite the reviewer's prompt/permissions and approve itself). Any PR modifying `.github/workflows/ai-review.yml` will therefore have a red `claude-review` check and needs an admin-bypass merge. This also means the bootstrap PR that introduces the workflow shows red reviews — expected; it works from the first PR after merge.
- **Fork PRs**: review jobs skip fork PRs (no secrets there), and GitHub treats skipped required checks as passing — so a fork PR is gated only by CI and by the fact that nobody armed auto-merge for it. Fine while there are no external contributors; revisit before opening to the community (e.g. require a maintainer to push the branch in-repo).
- **Reviewer independence is prompt-level**: both reviewers read the same rubric; there is no mechanism preventing one from being influenced by the other's already-posted comments beyond the instruction not to.
- **`@latest` pin on the opencode action**: floats with upstream releases; pin a tag if it ever breaks.
