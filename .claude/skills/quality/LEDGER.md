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
| Desktop | size | 2026-12-29, `720b7ebdf6` | none |
| iOS | scripts | 2026-12-29, `9135c75c57` | songs named with й or ά listed twice over one file |
| iOS | typing | 2026-12-29, `6574db3842` | none (the space bar held and a turn while typing are Compose's) |
| Android | presses | 2026-12-29, `02a152848d` | none in 230,000 random events |
| Desktop | presses | 2026-12-29, `6574db3842` | a press under a line being typed was lost; a shortcut sheet with nothing to search crashes |
| Desktop | interruption | 2026-12-29, `6574db3842` | a change made right before quitting was lost; strokes were lost at a crash |
| Android | broken input | 2026-12-30, `cb5fd63ff0` | a line of many chords closed the editor with a screen reader on |
| Desktop | typing | 2026-12-30, `cb5fd63ff0` | none (a crash is Compose's) |
| iOS | size | 2026-12-30, `cb5fd63ff0` | dozens of large pictures in a song took gigabytes |
| Web | space | 2026-12-30, `cb5fd63ff0` | the tuner's reading and the editor's text out of sight on a phone on its side |
| Playing and audio | presses | 2026-12-30, `cb5fd63ff0` | none |
| Storage and sync | scripts | 2026-12-30, `cb5fd63ff0` | none |
| Domain and import | slowness | 2026-12-30, `cb5fd63ff0` | an OnSong import stopped the web page |
| Editor | update | 2026-12-30, `cb5fd63ff0` | none |
| Platform shells | screen readers | 2026-12-30, `cb5fd63ff0` | none (one is Compose's) |
| Android | live sync | 2026-12-31, `b8bb365258` | a text changed back was lost to another device's edit while Drive's listing lagged |
| Song page, lists, and settings | typing | 2026-12-31, `7cb99f8a41` | digits typed fast into the tempo were lost |
| Android | one name in many hands | 2026-12-31, `7cb99f8a41` | none |
| Playing and audio | broken input | 2026-12-31, `7cb99f8a41` | none |
| Web | scripts | 2026-12-31, `940f7b4bfd` | old Windows encodings of Ukrainian, Greek, Hebrew, and Persian read as garbage; songs not found over another form of a Persian letter or an apostrophe |
| Platform shells | size | 2026-12-31, `049ba29be6` | the app closed as it was left with thousands of songs selected |
| Editor | space | 2026-12-31, `7818a340fd` | offers covering the song and their own X; the caret under the keyboard in a tall line |
| iOS | presses | 2026-12-31, `b65a8b6389` | the second press of a double tap answered a question nobody had read |
| chordpro | update | 2026-12-31, `7cb99f8a41` | the editor crashed as a part was removed after one ending in a backslash |
| Domain and import | interruption | 2026-12-31, `7cb99f8a41` | none |
| Desktop | slowness | 2027-01-01, `7c4c5a9f9f` | none, measured against 6.3.0 |
| Editor | presses (the Visual pane, by reading) | 2027-01-01, `79130e831d` | a chord dragged on a continued line left the typing on a line that had moved |
| Android | typing (the Visual pane and drawing) | 2027-01-01, `7ab4d93a0d` | the app closed as the phone was turned while fullscreen mode came or went |
| iOS | typing (the Visual pane and drawing) | 2027-01-01, `7ab4d93a0d` | a phone turned while a flick glided opened the song at its first line |
