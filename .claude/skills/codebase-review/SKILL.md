---
name: codebase-review
description: The Campfire review sweep — an audit, by read-only area reviewers, of code that has already landed, which measures what got past the reads every landing gets, fixes the serious findings once per cause, and puts what let them through into a generated test or a check. Invoke this skill WHENEVER the user asks to review, audit, or sweep the code of a feature, an area, a refactor, or the codebase. Not for a bug hunt of the whole app before a release (that is app-review), nor for a single diff or PR (that is /code-review).
---

# Codebase review sweeps

Every change is read before it lands (`.githooks/land`, the `commit-messages` skill). A sweep audits that: it reads code
already on `main` from an angle no landing had, and its result is first of all a measure. **Its report leads with the
serious defects that got past the landing reads**, each with the landing that let it through and the generated test or
check that now holds it. Many of them mean that the landings are at fault, and that is what to mend, not the sweep.

**When to run:** only when the owner asks, usually after a large feature or refactor built over several landings; never as
a release's check, which is `app-review`'s.

## 1. Prepare

- Read the memory notes of earlier reviews (`MEMORY.md` lists them): decisions taken, findings disproven, and limits
  accepted are not raised again.
- Choose the **angle**. The yield comes from a new one (a platform's source sets barely read, failure paths, concurrency,
  cost at scale, a store's rules), not from looking harder at the same code. A cap on time or tokens means fewer reviewers.
- Models: area reviewers and fixers on the most capable one; matching text against code (the docs check) on `sonnet` or
  `haiku`. A small mechanical job is done by yourself.

## 2. Find

- **Area reviewers in parallel**, one agent an area, all in one message, each told the commit, the angle, its files, what
  is settled, and to edit nothing. A finding is a scenario: an input or a sequence, the path through the code, and the
  wrong outcome. Areas that worked: `:libs:chordpro`; storage and sync; `:domain` and import; `:presentation`; the platform
  shells and CI.
- **Verify each against HEAD** before anything is fixed: read the code again, and prove it with a failing test where a
  test can. What does not hold is dropped, with a sentence why in the memory note.
- **Serious or minor**: serious is someone losing work, reading something wrong, or being stuck. Everything else is minor.

## 3. Fix

- **Group the findings by cause before writing any fix.** Several in one class are one question about its design, and a
  design that invites them (two owners of one state, each caller deciding a rule for itself) is what is changed.
- **Every serious one is fixed in the session**, with no plan of leftovers. What only the owner can decide (a stored or
  synced format, a product choice, something destructive) is asked, with a recommendation.
- **A minor one is fixed where the fix takes something away or puts it right in place.** One whose fix would add a branch,
  a flag, or a heuristic is accepted instead and noted: of 129 fixes of four sweeps in December 2026, 74 had little or no
  effect for a user, and 25 repaired another fix of the same sweep.
- The input that showed a defect enters the generated test of its area (`code-style`, Tests).
- Lanes that share no files may run in worktrees of their own, one agent each, with a scratch folder of its own, every
  command starting `cd <worktree> &&`, and `git show --stat HEAD` after each commit: a lane once ran another's scripts and
  committed into its worktree. At most two builds run at once, which a direct `./gradlew` does not heed; `gradle_queued` in
  `.githooks/lib.sh` does.
- One finding, one commit. **Each cause lands by itself through `.githooks/land`**: its readers are the check on the fixes,
  and the sweep has none of its own.

## 4. Refactoring sweeps

- No observable behaviour changes; a bug found on the way is a commit of its own. A public contract is a decision.
- A move carries its tests, annotations, script flags, and every reference in docs and skills: search the whole repository
  for the old name. Compare the declarations before and after mechanically (`git diff --color-moved=dimmed-zebra`).
- It leaves the Android Baseline Profile stale; `prepare-release` regenerates it.

## 5. The CLAUDE.md files

One agent on a cheaper model checks only the `CLAUDE.md` files of the directories changed since the last sweep, and only
for false claims: `python3 .github/scripts/check_doc_names.py [paths…]` first, then a grep for each class, setting, or
behaviour named. What is false is fixed or dropped. No trimming, no reading of every file, unless the owner asks.

## 6. Finish

- The memory note `<ordinal>-review.md`: date, range, angle; the serious defects with the landing each got past and what
  holds it now (the commit's hash is in `$(git rev-parse --git-common-dir)/landing-reads` if it was read; what landed before
  2026-12-29 never was, and is counted apart); what was accepted, disproven, and decided; what was not run or read.
- The report, in a few lines: that same measure first, then the fixes, then what was not reached. Do not push.

Platform compile checks, where the hooks' desktop build is not enough: `androidMain` `:app:android:compileDebugKotlin`;
`iosMain` `:app:ios:linkDebugFrameworkIosSimulatorArm64`; `wasmJsMain` `:app:web:compileKotlinWasmJs`; the packaged desktop
runtime `:app:desktop:createReleaseDistributable`. A corrupt incremental cache is a known false alarm: retry with
`-Pkotlin.incremental=false`.
