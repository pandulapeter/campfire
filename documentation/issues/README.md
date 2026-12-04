<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# The bug bounty review's plans

The owner is about to pay for bugs people find in Campfire, so the goal is that nobody finds an easy one. The review of
2026-12-04 landed 55 commits (`git log 9d6279c5e..b71ecc660`), found by live runs on Android, iOS, the web, and the desktop, and by
reading. These plans are what it did not get to. Run by `fix-issues.yml`; [EXECUTION.md](EXECUTION.md) says how.

| Plan | Title | Kind |
|---|---|---|
| 01 | Read the review's fixes for regressions | regression read |
| 02 | Hunt for bugs in sync and shared links | hunt |
| 03 | Hunt for data loss in the editor and the library's files | hunt |
| 04 | Keep a picture cut from one song and pasted into another | fix |
| 05 | Hunt for bugs in importing, exporting, and the music | hunt |
| 06 | Show the labels still cut short on phones | fix |
| 07 | Put the web's screen reader boxes over what they name | fix |

The merge order is the numeric one: the most valuable first, since the budget may end the run.

## Known and left

- Clicking elsewhere while a Japanese, Chinese, or Korean word is being composed on the web leaves the cursor behind: Compose's own.
- A restored backup can add a third copy of a song that is in a setlist twice, if its first copy was edited: left on purpose.
- Emoji and Chinese, Japanese, and Korean fonts on the web come from Google: the owner decides.
