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
| Android | interruption | 2026-12-30, `cb5fd63ff0` | the app closed itself at every start on a full disk |
| Android | broken input | 2026-12-30, `cb5fd63ff0` | a line of many chords closed the editor with a screen reader on |
| Desktop | typing | 2026-12-30, `cb5fd63ff0` | none (a crash is Compose's) |
| iOS | size | 2026-12-30, `cb5fd63ff0` | dozens of large pictures in a song took gigabytes |
| Web | space | 2026-12-30, `cb5fd63ff0` | the tuner's reading and the editor's text out of sight on a phone on its side |
| Playing and audio | presses | 2026-12-30, `cb5fd63ff0` | none |
| Storage and sync | scripts | 2026-12-30, `cb5fd63ff0` | none |
| Domain and import | slowness | 2026-12-30, `cb5fd63ff0` | an OnSong import stopped the web page |
| Editor | update | 2026-12-30, `cb5fd63ff0` | none |
| Platform shells | screen readers | 2026-12-30, `cb5fd63ff0` | none (one is Compose's) |
| Song page, lists, and settings | one name in many hands | 2026-12-31, `35eebb2ee2` | typed text lost or written over another song in a rename, an import, or a second editor; a synced song lost under an untouched editor; the wrong key after a synced setlist rename, and in a setlist restored after Move to song file |
