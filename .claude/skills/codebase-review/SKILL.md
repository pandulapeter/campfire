---
name: codebase-review
description: The Campfire review-sweep process — read-only area reviewers plus a scoped check of the CLAUDE.md files under the paths changed since the last sweep; verified findings that are simple are fixed on the spot during the review, one commit each; complex ones become one plan file each, indexed by a README.md into parallel lanes with an EXECUTION.md orchestrator brief; and later the execution of those plans (one worktree per lane, one one-line commit per fix, merged in a fixed lane order). Invoke this skill WHENEVER the user asks to review, audit, or sweep the code of a feature, an area, a refactor, or the codebase, OR asks to execute, carry out or land the plans in documentation/issues/ (or "follow EXECUTION.md"). Not for a bug hunt of the whole app before a release (that is app-review), nor for a single diff or PR (that is /code-review).
---

# Codebase review sweeps

A sweep has two halves. The **review** finds and verifies issues, **fixes the simple ones on the spot**, one commit
each, and writes a plan for each complex one. The **execution** lands those plans, in a later turn, and only starts
when the user says so — never roll from the review into it.

**When to run:** after a large feature or a refactor lands, or when the owner asks; never after every batch of commits,
whose quality the checks in the loop (the edit hook, the pre-commit hook) keep, and never as a release's check, which is
the `app-review` skill's: it runs the whole app instead of reading what changed.

## 0. Before anything

- Read the memory notes of earlier reviews (`MEMORY.md` lists them). Do not re-review an area the last sweep found
  solid, re-raise a finding that was rejected or disproven, or re-ask a decision the user already took — the notes
  record all three.
- Look at the plans folder (see the last section). If plans from an earlier sweep are still there, ask whether to
  keep them, fold them in or clear them before writing new ones. Never delete them on your own.
- Note `git rev-parse --short HEAD` and the branch; every document names that commit, and it is the start of the range
  the review's own fixes land in. If the working tree has uncommitted work, say so: fixes stage only their own paths,
  and a finding in a file with pending changes is planned rather than fixed.
- Agree on the **angle** and the **budget** if the request leaves them open. The yield comes from a new angle on the
  code (a platform's source sets barely read, failure paths, concurrency, work repeated at scale, a store's rules), not
  from looking harder at the same code; running the app is `app-review`'s. If the user caps tokens or time ("an hour is
  enough"), size the fan-out to it: fewer reviewers.
- **Pick each agent's model for its job, without being asked.** Judgement — area reviewers, plan writers, challengers,
  lane agents — runs on the most capable model. Matching text against the code — the docs check, a regression read of
  docs-only commits, applying already-written doc fixes, mechanical moves — runs on a cheaper one (`sonnet`; `haiku`
  for plain grep-and-compare). Prefer doing a small mechanical job yourself over spawning anything.

## 1. Review

1. **Area reviewers in parallel** — one `Agent` per area, all spawned in one message, each told: the commit, the
   angle, its area's files, what earlier sweeps settled (so it skips them), and that it must not edit anything. Each
   returns findings with file:line, the quoted code, a concrete failure scenario, severity, platforms, and a proposed
   fix. Every sweep also has the docs check of section 6.
2. **Verify every finding against HEAD** — a second pass (you, or writer agents per area) re-reads the code, and where
   a pure function is involved, proves it with a throwaway test in the scratchpad or an untracked probe test that is
   deleted afterwards. A finding that does not hold goes to "Dropped after verification" with one sentence why; it is
   never silently discarded. This proves the finding, not the fix.
3. **Triage each verified finding as simple or complex.**
   - **Simple**: local, its fix is obvious and has one reasonable form, it needs no decision from the user, and it
     changes no threading, timing, lifecycle, persistence or sync format, public API or cross-module contract. A stale
     or wrong doc line, a missing translation, a wrong constant, a missing bounds or null check, dead code, an
     off-by-one pinned by a test, a mechanical refactor (split a file by its declarations, extract a private function
     or Composable, rename a private or internal name). Every docs-only finding and most low-severity ones are simple.
   - **Complex**: anything else — it crosses modules, touches what the list above excludes, has several reasonable
     fixes, needs a decision, or its diff would run past about a screen. When in doubt it is complex.
4. **Fix the simple ones now**, one at a time in the session's own worktree (the `commit-messages` skill; never in
   parallel: they share one tree), in the order that keeps fixes to one file together:
   1. Load `code-style` before the first edit.
   2. Make the fix, with the test it needs where the logic is testable, and the `CLAUDE.md` lines and strings it makes
      stale.
   3. Verify with the commands in the last section — the tests of the touched modules and a compile of every platform
      the change touches.
   4. Stage only the fix's paths, load `commit-messages`, and commit with a single `-m` sentence — one finding, one
      commit, never two folded or one split — as a run of small fixes (`CAMPFIRE_DEFER_GRADLE=1`), then run the commit
      checks of section 4, step 6.
   5. A fix that turns out bigger, riskier or different than the finding said is reverted from the tree and becomes
      a plan instead.

   When the last one is in, one fresh read-only agent reads `git diff <review start>..HEAD` against the findings and
   looks for a fix that breaks a caller, a documented usage or another fix; what it finds is fixed by one more commit,
   never by rewriting the landed ones. Then land the run as `commit-messages` says (`git rebase main`,
   `.githooks/verify --branch`, `merge --ff-only`). **Do not push.**
5. **Group the complex findings into lanes**: sets of plans whose files do not overlap, so each lane can run in its own
   worktree. Name files shared between lanes (module `CLAUDE.md` files, `strings.xml`) and how each lane may touch
   them. A plan that moves, splits or renames a file owns that file: every other plan that edits the same code goes in
   its lane, after it, since rebasing one lane onto another does not carry an edit into code the other moved. Pick a **merge
   order**: the lane others build on first, the lane that touches the most shared UI files last.
6. **Write the plans** (section 2). With no complex finding there is no plans folder: report and write the memory.
7. **Challenge every plan before reporting** — verification proves a finding is real, not that its fix is right, and a
   plan's own tests share its blind spots, so they pass with the flaw in place. Fresh read-only agents that did not
   write the plans (one per group of lanes, spawned in one message) try to break each fix:
   - trace it through every usage pattern the project documents (guides, `CLAUDE.md`, KDoc examples) and every
     in-repo caller — a fix that is right for the reported scenario can break a documented one;
   - check it against every other plan, in any lane, that changes the same behaviour or relies on it;
   - check the threading, ordering and lifecycle the fix itself introduces, not only the ones it removes;
   - for a published API, check how the known consumers call it.

   Plans that change timing, threading, lifecycle or a public contract get the closest look. Each plan comes back
   **sound**, **amended** (the challenger rewrites the plan and adds `**Challenged:** amended — <what changed>` under
   its header) or **dropped** (moved to "Dropped after verification" with why). The README records that the
   challenge ran and what it changed.
8. **Commit the plans**, always and unasked: the whole plans folder in one commit of its own
   (`Add the <nth> review plans.`), landed as `commit-messages` says. Only then report to the user.

## 2. The documents

All in the plans folder, committed once challenged (section 1, step 8), and only for complex findings.

**One plan per complex finding**, `NN-what-the-fix-does.md` (two-digit number, kebab-case title phrased as the fix):

```
# <The fix, as one sentence>

**Kind:** bug | performance | docs | …  ·  **Severity:** high | medium | low  ·  **Platforms:** all | …
**Files:** every file the fix may touch, tests and CLAUDE.md files included

## Problem        what goes wrong, for whom, with the quoted code and file:line at the reviewed commit
## Fix            exactly what to change; where there is a choice, the options and the recommended one
## Tests          the unit test to add, or the UI test (`tools/screenshots`) for what only the running app shows,
                 or why none can be written
## Manual check   only when the fix can't be verified without a device, account or network and a mistake would
                 hurt (data loss, a crash, a store rejection); otherwise leave the section out
```

No test is ever `@Ignore`d. A plan whose new test fails on a real defect fixes that defect too, in its own commit
before the test's; a defect that cannot be fixed stops the plan and goes to the user.

A plan is self-contained: an agent that reads only it and the files it names can carry it out. Quote code rather
than relying on line numbers alone, since the review's own fixes and earlier lanes move lines. A plan may say "drop
this plan if …" when its premise needs checking at execution time.

**`README.md`** — the index and the record of decisions: the reviewed commit and the angle; **Headlines** (the few
that matter, data loss first); **Fixed during the review** (hash and message of each commit); the **Index** table
(number, title, severity, lane); the **Lanes** table (lane, area, plans in execution order when that is not numeric,
files owned) and the **merge order** with the reason; the shared-file rules; **Decisions** — each open question with
the recommended default, marked as awaiting the user; **Checked and found solid**; **Dropped after verification**;
any **measurements**. No list of manual checks owed: the user does not track them.

**`EXECUTION.md`** — the brief for the orchestrating agent, which the user starts with *"Follow
`<plans folder>/EXECUTION.md`."* It restates section 4 below concretely for this sweep: preconditions, the lane
list with each lane's plan order, the subagent prompt with its placeholders filled in except the worktree path, the
verification commands, the merge order, and the finish.

Then report to the user in a few lines: what was fixed during the review (the count, and the headline fixes), the
number of plans per lane, what the challenge amended or dropped, and the open decisions — asked with
`AskUserQuestion`, recommendation first. Record the answers in the README, committed and landed
like the plans, and in memory.

## 3. Memory

Write (or update) one project memory per sweep, `<ordinal>-review.md`: date, commit, angle, the commit range of the
fixes made during the review, number of plans, lanes and merge order, decisions taken, what is still open. Update it
again when the plans land: the commit range, and what was skipped and why. Point the next sweep at it.

## 4. Execution (only when the user says so)

**Preconditions** — stop and tell the user if any fails: the tree is clean, the plans committed; the challenge
(section 1, step 7) has run on every plan; every open decision has an answer; the unit tests pass. Then note `START=$(git rev-parse HEAD)`.

**Lanes** — one worktree and one branch per lane, as `commit-messages` has for a session:
`git worktree add .claude/worktrees/lane-<x> -b lane-<x> START`. Spawn one `general-purpose` subagent per lane in a
single message, each confined to its worktree; their hook and `verify` builds queue by themselves, a direct `./gradlew`
does not (see the last section). A lane that
builds on another lane's results is cut from `main` after that lane landed, not from `START`.

Every lane prompt keeps the lanes apart — subagents share the session scratchpad, and one lane once ran another's
same-named helper scripts and committed into the wrong worktree:
- scratch files go to `<scratchpad>/lane-<x>/` only, and no lane runs a script from another lane's folder (the repository's own scripts are fine);
- every command starts with `cd <absolute worktree> &&` or uses `git -C <absolute worktree>`;
- after every commit, `git show --stat HEAD` confirms the commit touched only that plan's files;
- never `git stash` — the worktree is the isolation.

**Per plan, in the lane's order** (the subagent's procedure):

1. Read the plan and the files it names. Load `code-style` before the first edit.
2. Implement exactly the plan, taking the recommended option. Re-locate moved code by the quoted snippet. If the plan
   is wrong, impossible, or its own "drop this plan if" condition holds, **do not improvise another fix**: revert the
   working tree, leave the plan file, note why, move on.
3. Add the tests it asks for; a test that pins a defect is run once without the fix and seen failing, which only the
   lane report mentions (never a commit, comment, or doc). Update the `CLAUDE.md` files and strings it names. A file, function or constructor
   already past its size limit may not end a commit longer than it began, nor may one be pushed past it (code-style).
4. Verify with the commands in the last section — the tests, and a compile of every platform the change touches.
   A check that needs a device, an account, a store or a network condition is skipped, and named in the lane
   report only if a mistake there would hurt.
5. `git rm` the plan file in the same commit as its fix.
6. Load `commit-messages`; commit with a single `-m` sentence — one fix, one commit, never two fixes folded or one
   split — as a run of small fixes (`CAMPFIRE_DEFER_GRADLE=1 git commit -m "…"`). Then check the raw commit object
   and amend on the spot if it fails:

   ```
   test "$(git cat-file commit HEAD | sed '1,/^$/d' | wc -l | tr -d ' ')" = "1" || echo "MORE THAN ONE LINE"
   git log -1 --format=%B | grep -qiE 'co-authored|generated with|claude code|anthropic\.com' && echo "ATTRIBUTION"
   ```

   Never create another branch, merge, push, bump the version, or dispatch a workflow from a lane; landing is the
   orchestrator's. No `/code-review` of each plan's commits, nor a step adding one: there are many, and the tokens
   add up.
7. After the last plan, with nothing uncommitted: `git rebase main` and `.githooks/verify --branch`; a failure is
   fixed in a commit of its own on top. Lane report: `NN: <hash> "<message>" — verified: <commands>; skipped manual:
   <what, why>`, then `Not done: NN — <why>`, then the `verify --branch` result.

**Landing**, in the README's order, as lanes report: first list the paths each lane commit touched
(`git -C <worktree> log --stat --format=%s main..lane-<x>`) and stop on any outside the lane's files; then, in the
lane's worktree, `git rebase main`. Resolve conflicts keeping both sides' intent — `CLAUDE.md` paragraphs and
`strings.xml` as a word-level three-way merge, every sentence and key from both sides kept, never one side's version
whole. If the rebase replayed onto anything new, run `.githooks/verify --branch` again; then
`git -C <main checkout> merge --ff-only lane-<x>`. Run the full build after the last lane; a break is fixed by one more
commit (`Fix the iOS build after the storage changes.`), never by rewriting landed commits. Then
`git worktree remove .claude/worktrees/lane-<x>` and `git branch -d lane-<x>`.

**Finish**: plan files still present are the skipped ones — leave them, with the README trimmed to them, or ask the
user whether to delete the folder. Final checks: `git log --format=%B START..HEAD | grep -ciE
'co-authored|generated with|claude code|anthropic\.com'` prints 0, `git log --oneline START..HEAD` is one line per
plan, `git status` is clean, and `git worktree list` and `git branch` show no lane left. Report the commit count and the skipped plans
with reasons; name a hand check only where a mistake would hurt (data loss, a crash, a store rejection). Update the
memory.

**Last step**: when no plan file is left (only `README.md` and `EXECUTION.md`), delete the plans folder and commit it
as `Remove the review plans.` without asking. If skipped plans remain, the folder stays until the user decides.
**Do not push.**

## 5. Structure and refactoring sweeps

An angle of readability, SOLID, testability or file structure produces mostly refactors, most of them simple and
fixed during the review. Everything above still holds, with these additions.

- **Behaviour is preserved.** A refactor changes no observable behaviour; a bug found on the way is its own finding
  and its own commit, never folded into a move. A refactor that would change a public contract is a decision, as
  always.
- **A move carries everything with it.** Tests of the moved code, file-level annotations, flags and options of
  moved scripts, and every reference in docs, `CLAUDE.md` files and skills. After a move or rename, grep the whole
  repository for the old name and path. A refactor sweep once lost a lock test when code moved modules, a shell
  script's `-e`, and nine references in the notes, and none of it failed a build.
- **Check moves mechanically.** For a split or a move, compare the declarations before and after
  (`git diff --color-moved=dimmed-zebra`, or the sorted declaration lists) rather than re-reading by eye.
- **Plans written after the review's fixes** re-check every quoted snippet and file path against the new `HEAD`,
  since the refactors moved code.
- **The review after the program lands** (a milestone) takes the angle "did these refactors preserve behaviour",
  area by area against the commit before them.

## 6. The CLAUDE.md files, in every sweep

The `CLAUDE.md` files exist to save tokens, so checking them must stay cheap. In every sweep, one agent on a cheaper
model (section 0) checks **only** the `CLAUDE.md` files of the directories the last sweep's range touched
(`git diff --name-only <previous review commit>..HEAD`, each changed path's nearest `CLAUDE.md` and its parents), plus
those of the sweep's own area, and **only for false claims**: a class, function, file, setting, or behaviour named that
the code contradicts (grep it). What is false is fixed or dropped, one commit per file; a rule the code no longer follows
is either the code's bug (a finding) or the doc's (fixed). Run the stale-name script of the repository section first
and hand the agent its output, so it reads the flagged lines rather than every file.

Not in a sweep, unless the user asks for a docs audit:
- **No trimming for budget, relevance, or placement.** The one cut of the files past their budget to rulings,
  invariants, and constraints is done (2026-12); `check_sizes.py` notes any edit that leaves one longer, so they no
  longer grow by narration. Cutting across many files again costs more tokens than the files save.
- No full read of every file, and no regression read of docs-only commits beyond the fix agent's own diff check.

What a `CLAUDE.md` holds (code-style skill): only rulings, invariants across files, and constraints a reader changing
code there would get wrong without it; never a description of what a change built, which its KDoc says. A sentence that
says no to something stays; each rule in one file, at the level it applies to.

## This repository: Campfire

- **Plans folder:** `documentation/issues/` (`README.md`, `EXECUTION.md`, `NN-*.md`). Branch: `main`.
- **Areas that have worked as reviewer splits:** `:libs:chordpro`; storage and sync (`:data:*`, `SyncPlanner`,
  `SyncEngine`, Dropbox); `:domain`; `:presentation`; the platform shells, docs and CI (`app/*`, `.github/`).
- **Unit tests**: what may be tested and the command are in the root `CLAUDE.md`'s Tests section.
- **Budgets** are the code-style skill's (`check_sizes.py`, which leaves the license header out of the count, so it
  reads about 45 words under `wc -w`): a `.github` or source-set `CLAUDE.md` counts as a module's.
- **Stale names in docs:** `python3 .github/scripts/check_doc_names.py [paths…]` lists backticked names and paths in
  `CLAUDE.md` files that occur nowhere in the code; the pre-commit hook runs it on staged `CLAUDE.md` files.
- **Per-platform compile checks:** desktop `:<module>:compileKotlinDesktop` (`:app:desktop:compileKotlin` for
  `:presentation` and the apps); `androidMain` → `:app:android:compileDebugKotlin`; `iosMain` →
  `:app:ios:linkDebugFrameworkIosSimulatorArm64`; `wasmJsMain` → `:app:web:compileKotlinWasmJs`; the packaged
  desktop runtime → `:app:desktop:createReleaseDistributable`. Full build after the last lane:
  `./gradlew :app:android:assembleDebug :app:ios:linkDebugFrameworkIosSimulatorArm64 :app:web:wasmJsBrowserDistribution :app:desktop:packageDistributionForCurrentOS`.
- **At most two concurrent Gradle builds**, enforced: `.githooks/lib.sh` (`GRADLE_SLOTS=2`) queues every hook and
  `verify` build across the clone's worktrees, since six lanes at once hit Kotlin daemon OOMs on the 24 GB Mac. A
  direct `./gradlew` is not queued: with more than two lanes running, start the rest as earlier ones finish.
- Known false alarm: a corrupt incremental cache, retried with `-Pkotlin.incremental=false`.
- `local.properties` is not in a worktree; copy it in only for lanes whose manual check needs the Dropbox key.
- Strings and the `CLAUDE.md` file a changed behaviour updates follow the `code-style` skill.
- A refactor that renames or moves classes leaves the Android Baseline Profile stale; prepare-release regenerates
  it before the next release.
- Commit examples in this repo's voice: `Stop a sync run that would empty the cloud folder, and ask which way to
  settle it.` · `Leave a bracket unchanged unless it is a whole chord name.` · `Add the <nth> review plans.` ·
  `Remove the review plans.`
