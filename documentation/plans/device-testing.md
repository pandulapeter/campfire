<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: the real Android and iOS apps, driven

**Status:** in progress. The new flows are written and the real devices walked through; the emulator, the simulators, and live
sync are left. Written against the code on 2026-12-24 (1dce076d49).

The UI tests, the random walk, and the combinations of settings (`tools/screenshots`) all run on the desktop JVM. On
Android and iOS the unit tests run, but the app itself is driven only by the start checks and four Maestro flows
(`.github/flows`: `first_launch`, `open_first`, `open_second`, `editor`). The clipboard, UIKit's typing, Android's
bitmaps, rotation, and the share extension are therefore seen by nobody until a review drives a device by hand, and the
93rd and 94th reviews found their most serious bugs there.

## Before starting

Read the `platform-verification` skill (`android.md`, `ios.md`, `sync.md`), `.github/CLAUDE.md` on the flows, and the
notes of the 93rd and 94th reviews in Claude's memory: what they accepted is not to be raised again.

- **One heavy thing at a time**: the Mac has 24 GB of memory and had 41 GB of disk free. Never a build beside an emulator
  or a simulator, nor both devices at once; delete the session's own build outputs when space runs short.
- **Release builds**, as the existing flows use, with the update check off as they pass it.
- **iOS typing with the on-screen keyboard**: a hardware keyboard hides the faults looked for here.

## Steps

Each lands on its own, in this order, so that a session cut short leaves something finished.

1. **Flows for what has broken.** Shared Maestro flows where both platforms can take the same one, run by
   `run_android_flows.sh` and `run_ios_flows.sh`. Each is proved by seeing it fail, for its own assertion, on a build with
   the fix reverted in a scratch worktree:

   | Flow | Platform | Fix to revert |
   |---|---|---|
   | Selecting and copying words on the Visual pane | Android | `077bc60490` |
   | Backspace at a line's start on the Visual pane | iOS | `604d129229` |
   | Backspace in an empty pair of brackets | iOS | `5a002b977c` |
   | Turning the phone while typing on the Visual pane | Android | `b17e94240f` |
   | Saving a song with a picture as a PDF | Android | `a341e1176e` |
   | Sharing to the app while it is in the background | iOS | `a0e96eb969` |

   Then drawing on a song, saving, and starting again, on both. What Maestro cannot do (a selection handle, a stroke, a
   system sheet) is driven by `adb` or the simulator helpers `ios.md` describes, or left out and named in the report;
   no hook for tests goes into the app.
2. **A random walk on the devices.** Actions picked from a logged seed out of what the accessibility tree offers, never
   leaving the app, connecting an account, or following a link out. It fails on a crash, an ANR, a hang, or a screen with
   nothing to press, and samples memory, so that growth over a long run shows. A script of the session's own, in the
   scratchpad: it is committed only if it proves worth keeping, as a short run in CI.
3. **Live sync on Android and iOS**, which no review has reached: connecting, a first run, edits crossing between the
   two and a desktop home, a conflict, a deletion, the app sent to the background during a run, and reconnecting, with
   Dropbox and Google Drive. On the dedicated test accounts only (`sync.md`); if a consent page needs the owner, go on
   with the rest and say so.

## Findings

- Fixed at the cause, with a unit test or a flow, a commit each. What only a redesign solves gets a plan and a roadmap
  entry.
- A fault of Compose's is never worked around: its ticket is found, or prepared with a reproduction, and goes under
  Blocked on the roadmap. No flow is added that fails because of one.
- After the fixes, a fresh reader looks for what they broke, and the flows run again on the final builds.

## Limits

- **CI**: the flows run on every push, and macOS runners are scarce (five at once), so the additions stay within a few
  minutes a platform. A flow that cannot be made steady is dropped, not retried.
- **Not here**: sound, haptics, pens, and performance figures, which need real devices; more desktop tests; refactoring
  beyond what a fix needs.

Finished when the three steps have landed: the roadmap entry and this file then go in the last commit.
