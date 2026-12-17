<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Handover: the review before 6.1.0

For a session that knows nothing of it. Written 2026-12-17, while work was still landing: **trust `git` over this page**
(`git log origin/main`, `git worktree list`, `git branch`). Delete this page and its roadmap entry once all of it is done.

## What this is

An `app-review` (the skill holds the process) of the whole app, old code as suspect as new. **6.1.0 is postponed until
nothing known is left in it**; the owner then runs another review with fresh context. Their standard: scalable, well
thought-out, SOLID, resilient, well tested, corner cases handled, not over-engineered, no hacks. When fixes pile up
complexity, find a more elegant design that still holds what was fixed.

Their rules for the work: merge to `main` often and **push `main` after every merge**; at most 4 to 6 agents, 2 builds,
and 1 iOS simulator at a time (the Mac was overloaded twice); post nothing on GitHub issues.

Beside this page, `~/Desktop/Campfire Review Handover` on the first Mac holds what is not for the repository. The owner copies
it to the computer that goes on; the paths in its three scripts need changing there. Without it, only the full reports and
the test files are missed:
`agent-reports.md` (every agent's report in full: search it before redoing anything), `QUEUE.md` (the running log),
`lanes/` (a note per unfinished lane), `fixtures/` (a 3,000-song library, long songs, broken files), `live/` (scripts that
drive each platform), `84th-review.md` (the memory note), and three scripts: `gq.sh <tasks>` (a queued Gradle build that
leaves no daemon), `hold.sh <command>` (anything else heavy), and `land-check.sh` (what a batch passes before it lands).

## Landing a batch

In the batch's worktree, rebased on `origin/main`: `land-check.sh`, which ends in `LAND CHECK PASSED <hash>`. Then
`git merge --ff-only` in the main checkout and `git push origin main`. CI commits UI tests to `main` by itself, so fetch
first. Every push cancels the GitHub run before it: let the last push's run finish, and read it. A build failing with
"FqNames can't be derived from DirtyData" is a stale compiler cache: `-Pkotlin.incremental=false`.

## Landed so far

Batches 1 to 3 and the "No tags" filter (issue #32) are on `main`, among them the Backing caret crash, the very long line
crash, "Add backing" rebuilt on `BackingPlan`, and the editor's unsaved text stored while typing.

Batch 4 is on `main` too (`c8150596bd`): page import (an Android crash, Windows bot checks), SongbookPro capos, two PDF fixes, sync after a failed
reconnect, the Mac app's exit, and six iOS fixes. **Read the GitHub run of it first**: its Windows job is the first to
compile the new WebView helper, and its Android job the first to run `WebViewBrowserTest`.

## Unfinished lanes

A commit starting with "WIP" is unfinished: finish
it and squash it. Several start from hashes that `main` has since rewritten: use `git rebase --onto main <old base>`.

All agents stopped with everything committed. **Each branch is on GitHub as `review/<branch>`**, and each lane's note in the
branch `review/notes`, so any computer can go on: `git fetch`, then
`git worktree add .claude/worktrees/lane-save -b lane-save origin/review/lane-save`. Delete a `review/` branch once its work is
on `main`. The worktree folders named below exist only on the first Mac. In the order to finish them:

| Branch (worktree) | Goal and what was decided | State |
|---|---|---|
| `lane-save` (`lane-rest-app`) | Save over a song changed outside the editor keeps both versions (the owner agreed): the user's text under the song's name, the other beside it as a numbered copy, one snackbar, no dialog | `84eaf6b236`, written, its own tests pass. Owed: the whole `desktopTest`, the UI tests, every platform's compile |
| `lane-visual` | Typing on the Visual pane in a 2,000-line song (2 to 3.5 s a letter on Android, with an ANR); a line typed back above a leading comment drawn below it | Desktop went from about 500 to 58 ms a letter. Four commits and one WIP. The new cost test last failed and was not run again; no UI test since the rebase |
| `lane-untagged` | The count of ticked items stays while anything is ticked: "12 selected · 5 hidden", on the Songs screen also in a search and above a placeholder, and the same in every checklist sheet; a filter unticks nothing | WIP `6e2910cfb8` on top of the "No tags" commits, never compiled. **Open:** a header in an open search fights the code that keeps the top card in place; perhaps the count belongs beside the selection menu in the bar there. Decide that first |
| `lane-abc` | An ABC tune with a zero-length note behind a typing slip never ends in abc2svg: the web tab freezes at each opening of the song. The design must refuse when in doubt, not imitate abc2svg's tokenizer | WIP `36502d343d`: a guard on `new_note` in the host script refuses all nine reported tunes, but 43 of 20,000 hostile generated ones still hang, one shape being an inline `[K:G]` followed by `%%transpose`. No Gradle test run yet |
| `lane-abc`, not started | "Link copied" shown when the clipboard was busy (desktop); Apple's releases waiting for other platforms' images in `publish-all.yml`, which matters for 6.1.0; a race in `app_store_submission.py` | Places and proposed fixes are in the lane's note; none is proved yet |
| `lane-web` | Letters arrive scrambled when typing in long songs (500+ lines on slow computers); a lost graphics context leaves the page blank | **Do not land.** `61c673cabc` stops the scrambling in its tests, but in the real build `[G]T` comes out as `[G]]T`, cause unknown. `8fd633802e` (the blank page) only compiles. The upstream comment is drafted in the lane's note, for the owner to post |

## Not started

- **Web start with 3,000 songs**: 3.5 s, and 15 to 23 s on slow computers. Measure reading, parsing, and list building first;
  then publish only the first batch and the finished list. An index of parsed songs kept on the device is a new stored
  file: ask the owner, with the numbers.
- Whether Compose desktop's `ComposeAccessible` has a `TODO()` that a Windows screen reader reaches, and whether the app
  can guard it.
- The `app-review` and `platform-verification` skills say one simulator or emulator at a time, with no build beside it.
  Relax it: never two iOS simulators; a build may run beside an app unless something is being timed.
- A 200,000-character word took 20 s in Android's editor before batch 1: measure again.

## Still to check on real builds

One device at a time, launches marked so that they are not counted (`ui/update`). The full lists are at the end of each
live agent's report. Above all:

- **Every platform**: end the app in front 3 s after typing, and the text returns; on Android also after a trip to the
  background, where a newer draft now beats the saved screen. The three crashes' triggers again.
- **Android** (about 80 min): importing a file it may not read and an offline cloud file; a picture picked across a
  rotation and a process death.
- **Web** (about 80 min): whether storing the draft is felt in a 2,000-line song; an import cut off by closing the tab; a PDF
  whose Japanese font arrives late.
- **iOS** (about 1 h 45 min, the iPad barely begun): an offline iCloud file; a share left in the inbox when the app is ended;
  the Cmd + / overlay, which never showed on the simulator, in the old build either. Afterwards delete the simulators
  `live-ios-phone` and `live-ios-pad`.
- **Desktop**: the random walk's seeds 404040 and 31337, and a setlist with `formatVersion` 999.

## Before calling it done

1. Fresh agents told to break the redesigns: the Mac app's exit, `BackingPlan`, the import marks, `EditorRequests`, the web's
   text input, the Visual pane, storing drafts, and Save keeping both versions.
2. One read of the whole range since `9d560fb44a` for regressions and one for code quality.
3. Every suite on every platform, every build, and the last GitHub run read to its end.
4. Remove the worktrees and branches of this review (not `page-model-persian`, which is other work), and finish the note
   `84th-review.md`.
5. The report to the owner: each finding and whether it was in 6.0.0, what the review's own fixes broke, what was not fixed
   and why, and what nobody read (`tests.yml`, `fix-issues.yml`, `roadmap-item.yml`, `ui-test-gaps.yml`, `prune-caches.yml`,
   the `check_*.py` scripts, build-logic's tests, the static palettes' contrast).

## Settled on the way

- On the Mac, the user's last request wins over a logout (`app/desktop/CLAUDE.md`). A file sent in the last 50 ms or so of the
  process can be lost; accepted.
- A SongbookPro set's capo is imported for the default setting; with "Capo keeps the key" on, such songs sound off.
- A sung section whose key changes inside it, with no section of its own to play, is played in its opening key.
- `PageSnapshotScriptTest`'s "two elements each" failed once on GitHub and passed unchanged on the next run. The code is
  linear, measured; if it fails again, change the test's sizes.
