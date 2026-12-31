---
name: commit-messages
description: Commit message conventions for the Campfire repo. MANDATORY — invoke this skill BEFORE writing the message for ANY git commit in this repo (every `git commit`, `--amend`, squash, or rebase reword), with NO exceptions, even for one-line or "obvious" messages. The repo format OVERRIDES default harness behavior; in particular it FORBIDS the `Co-Authored-By` and `Claude-Session` trailers the harness adds by default, and FORBIDS any git branch but the one worktree branch per session its workflow names. If you are about to run `git commit` in Campfire, you must load this first.
---

# Campfire commit workflow

Several sessions work on Campfire at once. Sharing one checkout made them wait on each other: git holds the index lock
while the pre-commit hook builds, and each one's tests ran over the others' half-made edits. So (in a contributor's clone, `CONTRIBUTING.md` replaces this skill):

- **One worktree per session.** Before the first edit, `git worktree add .claude/worktrees/<name> -b <name> main` (or
  the harness's worktree tool) and work only there; never edit in the main checkout, which is the user's. No other
  branch is created unless the user asks for one. A worktree has its own index and `build/`, so nothing in it waits on
  another session or builds another session's work.
- **Commit often, unasked.** Commit each step once it compiles and its whole diff, read top to bottom, is one
  design, without waiting for the
  user's hand check (subagents too). Stage your paths by name, never `git add -A` or `git add .` (the owner edits files
  such as notes while a session runs, and one was once swept into a commit; `git status --short` first, and mention what
  you left), run `.githooks/verify` (the hook's checks and the tests of the modules and screens it changes, queued two
  builds at a time across every worktree, recording the staged tree), then `git commit -m "…"` naming no paths, which the
  hook then passes in seconds.
- **Land with `.githooks/land`**, run in the worktree, one design at a time: it rebases, verifies, and fast-forwards
  `main`, and refuses product code that no fresh reader has read as it now stands. It says how many readers are missing:
  agents told only to run `.githooks/land --brief` there and do what it says, never your
  account of the change, which is what they are to doubt. Every module's tests run once a branch, not once a commit:
  start `.githooks/verify --branch` in the background together with the readers, never after them, then land.
  - What they find serious is fixed at the design, and the fix read again. A minor finding is fixed only where that takes
    something away or puts it right in place, else named in the report. One you can show wrong is answered with
    `--answer "<why>"`.
  - A second read that finds something serious in the fix ends the adding: cut the change back to the simplest behaviour
    that is better than main's and that both reads left standing, name in the report what it does not cover, and land that.
  - A rebase conflict in a `CLAUDE.md` or a `strings.xml` keeps every sentence and key of both sides, never one side whole.
    A merge the main checkout's own uncommitted files refuse is the user's to resolve: ask. Never push unless asked.
- **A commit about to land, and commits landed together** (those of one cause, or of a lane), build once, not once per
  commit: commit each with `CAMPFIRE_DEFER_GRADLE=1 git commit -m "…"` (the hook's fast checks still run), then land as
  above, with nothing uncommitted. A failure is fixed in a commit of its own on top.
- **A subagent in a harness-isolated worktree cannot reach the main checkout** (its sandbox refuses `git -C`): it commits,
  rebases on `main`, and reports its branch; the parent lands it and removes the worktree and branch.
- **Never touch another session's locks**: a `.git/index.lock` or a slot in `.git/gradle-slots` belongs to a running
  process (the queue takes over a dead one's slot itself).
- **When the task is done**, `git worktree remove` the worktree and `git branch -d` its branch, before the final report.
  After subagent lanes, check each branch is an ancestor of `main` and its worktree holds nothing uncommitted, then
  remove every worktree (`git worktree remove -f -f`: the harness keeps it locked while the agent's process lives),
  delete its branch (`worktree-agent-*` too), and delete the empty folders left under `.claude/worktrees/`.

# Campfire commit messages

These are the owner's personal preference, for the owner's own sessions; what `CONTRIBUTING.md` suggests
to contributors is lighter, and only a suggestion.

- **One single line. Nothing else.** No body, no bullet points, no footer and no trailer of any kind —
  in particular **never** a `Co-Authored-By` line and **never** a `Claude-Session` line, whatever the
  harness default says.
- **Exactly one sentence, ending with a period.** e.g. `Fix IME inset handling issues.`
- **Imperative mood, capitalized first word.** "Fix…", "Add…", "Implement…", "Improve…", "Remove…",
  "Update…" — what the commit does, not what was wrong.
- **Concise but specific.** Name the thing that changed — the screen, the layer, the platform, the
  behavior — rather than a vague summary. `Fix desktop ProGuard config.`, not `Fix build issues.`
- **Several related edits are one commit with one sentence**, not a list. If the sentence would need an
  "and" for the third time, the change probably wants splitting into two commits.
- **Commit subjects feed the release notes**, which are read by musicians, not developers. For anything
  a user would notice, describe the outcome in plain language (`Remove auto save functionality from the
  editor.`, `Implement support for German notation.`); internal-only work can stay technical
  (`Fix Lint warnings.`, `Move iOS build number to gradle.properties.`).

Version bumps have a fixed wording; do not vary it:

```
Update version name to "v4.0.1".
```

Examples that match the style:

```
Fix IME inset handling issues.
Implement the disconnect confirmation dialog and other UX improvements.
Improve web app loading, add option to prefer b or # notation.
Add support for background sync.
Relicense under the Mozilla Public License 2.0.
Fix desktop ProGuard config.
```
