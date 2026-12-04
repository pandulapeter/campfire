<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# The 69th review's plans

Reviewed at `b01e5a94a` on `main`, 2026-12-04. Angle: a pre-release check of 5.8.1, everything since the 5.8.0 tag, mostly what
no earlier sweep had read: the reworked release pipeline and the sync fixes of the 68th as landed. Lean: two reviewers, the
remaining small commits and the `CLAUDE.md` check by the orchestrator, and two challengers; no live run.

## Headlines

- Sync can get stuck between two deletion questions that take turns and whose answers are never carried out. Nothing is lost (01).
- A store still reviewing the previous version does not get the new one; the App Store is then reported as done (03). It cannot
  happen to 5.8.1: the user says 5.8.0 is published everywhere.

## Fixed during the review

| Commit | Message |
|---|---|
| `e027686cf` | Keep a release's screenshot renders for a week, so that a later run can still finish the Apple stores. |

## Index

| Plan | Title | Severity | Lane |
|---|---|---|---|
| 01 | Carry out an answered deletion question before asking the other one | medium | S |
| 02 | Do not submit a published version to the Microsoft Store again when a release is run again | medium | R |
| 03 | Keep trying a store that is still reviewing the previous version, and do not call it done | high (next quick release) | R |

## Lanes

| Lane | Area | Plans in order | Owns |
|---|---|---|---|
| S | sync | 01 | `data/` |
| R | release pipeline | 02, 03 | `.github/` |

Merge order S, R; they share no file. A release takes its workflows and scripts from its tag, so R helps 5.8.1 only if it
lands before the tag.

## The challenge

Run on all three plans; each was amended and none dropped. 01: the first fix let later runs delete files nobody was asked about
(proved), and missed a second cause. 02: the published version is checked before a pending submission. 03: the store is asked
in a step of its own, so that Windows does not build its package on every try.

## Decisions

None open.

## Checked and found solid

Library and sync formats between 5.8.0 and 5.8.1 on one Dropbox folder; the 68th's sync fixes otherwise; demo songs on a first
launch; loose-file imports; the scrolling, button corner, and character-grid page changes; Greek's store locales and text limits;
job conditions, reruns of Play, Apple uploads, Linux, and the web; `finish-release.yml`'s chain; secrets.

## Dropped after verification

- **The iOS and Mac jobs colliding on the Greek app info** (`create_app_info_localizations` without `conflict_ok`): Apple also
  answers 409 for a taken name, which must stop the run, and the automatic rerun repairs a collision.
