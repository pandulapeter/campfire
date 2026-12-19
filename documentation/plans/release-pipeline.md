<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: a release that finishes sooner, with the same safety net

**Status:** under discussion with the owner, nothing implemented. This is a brief to continue that discussion from, not
an approved design: agree on the open questions below before changing a workflow. Written on 2026-12-19, the morning
after 6.1.0 was released (`main` at eb91616dfa). Times are UTC.

**Goal:** publishing a GitHub release stays the only step. If the code is correct, every store gets it in the end, with
nobody watching; only faster, with no work lost or repeated, and no job waiting for one it does not need.

**Read first:** `.github/CLAUDE.md`, then the header comments of `publish-all.yml`, `tests.yml`, `screenshots.yml`,
`find-unacquired.yml`, and `finish-release.yml`, and `release_outcome.py`, `unacquired_jobs.py`, and `passed_tests.py` in
`.github/scripts`.

## What the owner wants

- **Keep the fallbacks and retries.** A simpler pipeline without them (tests only before the release, no retry chain)
  was offered and turned down: that a release finishes by itself is what is liked about it.
- **Optimize only**: fix what is broken, drop redundant steps, avoid lost work, and stop jobs blocking each other
  without need.
- **Every test still runs, and a real failure blocks every store**: a failing iOS test is to stop the web release too.
  **This changes a rule**: today each store waits only for the shared tests and its own platform's (`passed_tests.py`,
  "No store waits for another platform" in `.github/CLAUDE.md`). A job that got no runner is not a real failure.
- **Screenshots are part of a release** that asks for them: an Apple store is not to be submitted with the old ones.
- **Easier to follow**: the graph GitHub draws of a release has become too large to read.

## What happened to 6.1.0

Run 50344979954, started 17:03 from tag 6.1.0 (commit 7e01b31654). Web, Linux, and Windows were done by 18:43. The Apple
stores were submitted by hand, after 00:49 the next day.

| Time | What |
|---|---|
| 17:01 | The push of the same commit starts its own test run (50344568684), which holds macOS runners until 18:46 |
| 17:03 | The release starts: its six macOS jobs compete with that run for the account's five |
| 18:21 | Android fails: "This Edit has been deleted" |
| 18:34 | iOS test leg 1/3 is cancelled, having got no runner in 91 minutes |
| 19:36 | Legs 2/3 and 3/3 end (141 and 149 minutes); only now is leg 1/3 looked at again |
| 19:56 | Second try of leg 1/3, after the 20 minute wait; no runner, cancelled at 20:11 |
| 21:12 | Third try, after the 60 minute wait; passes at 23:08 after 110 minutes |
| 23:08 | The Apple tests count as passed, yet the Apple screenshots, iOS, and macOS are all skipped |
| 23:13 | `finish-release.yml` re-runs the failed jobs, which repeats the leg that had just passed |
| 23:35 | The re-run is cancelled by hand; screenshots and both builds are dispatched on their own, side by side |
| 00:49 | Screenshots and builds are ready; macOS is submitted by 00:56, iOS by 01:11 |

Dispatched by hand, the part after the tests took 1 h 40 min: 57 minutes for the iOS build with its preparation, and
79 for all the screenshots, at the same time.

6.0.0 (run 48975852361, 2026-12-12) needed a second attempt too, and its iOS submission still failed at the end.

## Already fixed

- The live versions check deleted the Play edit a release was filling: ed495572ae, and 201677ab3f for a run GitHub calls
  "queued" while its Android job publishes.
- The App Store refused the iPhone Duo, header, and search results images, whose names an earlier release had used
  (what failed 6.0.0's submission): 8413f8e7ea. Seen working in 6.1.0's submission.

## Open defects

1. **A third try that passes does not release the Apple stores.** `publish-all.yml` reads `needs.test-apple.outputs.*`.
   The job "Name the stores whose tests passed" had named iOS and macOS as passed, and every other condition held, yet
   the jobs needing them were skipped. **Inferred, not proven**: GitHub seems to hand a caller no outputs from a called
   workflow in which a job was abandoned for lack of a runner. It does after an ordinary failure: in 6.0.0's first
   attempt a failed iOS job still gave `ios` as `false` and `macos` as `true`. GitHub keeps no log of a skipped job's
   condition. If so, `screenshots.yml` (`ready`), and `publish-ios.yml` and `publish-macos.yml` (`submitted`) fail the same
   way. Proof would come from a job that always runs and prints `toJSON(needs)` with `test-apple` among them. A way
   around: the called workflow leaves its verdict as an artifact, and a small job in the caller reads it.
2. **A leg without a runner waits for its whole matrix** before it is tried again: an hour lost here.
3. **A re-run repeats a leg whose later try passed**, since "Re-run failed jobs" goes by the first try: 110 minutes.
4. **A re-run takes the workflows and scripts of the tag**, so a fix made on `main` never reaches it. Only a store
   workflow dispatched from `main` with `release_tag` does.

## Ideas to weigh

- **Free the runners for the release**: the push run of the same commit, or of a newer one, competes with it for five
  macOS jobs. Have the release cancel or wait for it, or have pushes leave their macOS jobs out while one is running.
- **Do not test a commit twice**: take the results of a push run that passed on the tag's commit. What would be lost is
  that a release compiles everything without caches and runs the iOS tests from optimized binaries, about 110 to 150
  minutes a leg against 30 from debug ones.
- **Build and render while the tests run, submit after them**: only the submission has to wait. `publish-ios.yml` and
  `publish-macos.yml` can already do it in two steps (`submit` off, then `upload` off with `screenshots_run`), as was done
  by hand for 6.1.0. Against it: more macOS jobs at once, and a build number is used up even where a test then fails.
- **Retry each leg on its own**, as soon as it is cancelled, with shorter waits.
- **One gate for every store**: a single verdict job that tells "failed", "passed", and "no runner yet" apart, and that
  all six stores wait for. It would give the rule above, and shrink the graph.
- **Fewer boxes**: each macOS job appears three times, with two jobs asking in between, and `tests.yml` and
  `screenshots.yml` are called twice and three times, mostly showing skipped jobs. A written summary of what each store
  waits for may do more for reading it than the graph can.

## Questions for the owner

1. Should the web, Android, Windows, and Linux releases wait for the Apple tests to **finish**, or only be stopped when
   one has **already failed**? Waiting is the only full guarantee, but takes about two and a half hours on a good day,
   and as long as macOS runners are short on a bad one. Is there a time after which they should go ahead?
2. May a release rely on a push run that passed on the same commit, or must it always test from scratch?
3. May a build be uploaded to App Store Connect, unsubmitted, before its tests have passed?
4. Would paid macOS runners be acceptable for a release, if the shortage stays the largest delay?

## Constraints

- A release's store jobs have to be safe to run again, since re-runs repeat them.
- At most five macOS jobs run at once on the account; past that they wait, and are cancelled in the end.
- A job without a runner is told to its dependents as `abandoned`, undocumented, while the API says `cancelled`.
- A change here is first proven by a real release: test what can be in the scripts (`test_*.py`), run `actionlint`, and
  keep every store workflow able to be dispatched by hand, which is what saved 6.1.0.
