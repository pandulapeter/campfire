<!--
 This file is part of Campfire.
 Copyright (c) Pandula Péter 2017-2026.
 https://github.com/pandulapeter/campfire

 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 If a copy of the MPL was not distributed with this file, You can obtain one at
 https://mozilla.org/MPL/2.0/.
-->
# Ground covered

One line a cell (section 3 of the skill): covering a cell again replaces its line, and a cell without a line was never
covered. **A serious find made later on a cell's ground, by anyone, deletes its line: it was not covered.** Finds are the
serious ones; how each was fixed is in git.

| Platform or area | Axis | Day, commit | Serious finds of ours |
|---|---|---|---|
| Android | space | 2026-12-29, `720b7ebdf6` | none |
| Android | update | 2026-12-29, `720b7ebdf6` | none |
| Web | typing | 2026-12-29, `720b7ebdf6` | none (a composed word doubled is Compose's) |
| Desktop | size | 2026-12-29, `720b7ebdf6` | none |
| iOS | scripts | 2026-12-29, `9135c75c57` | songs named with й or ά listed twice over one file |
| iOS | typing | 2026-12-29, `6574db3842` | none (the space bar held and a turn while typing are Compose's) |
| Android | presses | 2026-12-29, `02a152848d` | none in 230,000 random events |
| Desktop | presses | 2026-12-29, `6574db3842` | a press under a line being typed was lost; a shortcut sheet with nothing to search crashes |
| Desktop | interruption | 2026-12-29, `6574db3842` | a change made right before quitting was lost; strokes were lost at a crash |
| Storage and sync | one name in many hands | 2026-12-29, `6574db3842` | a text changed back during a sync was lost; a deletion was cut in two by the app closing |
| Domain and import | scripts | 2026-12-29, `6574db3842` | the app's own exports refused; names over 255 bytes; chords misplaced behind Hindi |
| Song page, lists, and settings | space | 2026-12-29, `6574db3842` | lists that resize their cards for ever |
