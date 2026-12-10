<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# The backing format

Campfire plays a backing band along with a song's chord grids. What it plays is written into the song's own ChordPro
file, as custom `x_campfire_*` directives, which every other ChordPro program ignores. This is version 1 of that format,
the first released. Its files are frozen as test fixtures (`libs/chordpro/src/commonTest/…/backing/format/`), which every
later version must read and write back unchanged.

```
{x_campfire_backing: Driving rock}
{x_campfire_groove: name="Driving rock" time="4/4" swing="0.6"}
{x_campfire_track: kick:          x . . . x . x .}
{x_campfire_track: bass:          R . . R 5 . R . ; octave="-1"}
{x_campfire_track: rhythm guitar: . . X . . . X . | . . X . X - X .}
{x_campfire_track: kick fill:     x x X X x x X X}
{x_campfire_track: pad:           ~}

{start_of_grid: label="Chorus" x_campfire_backing="funk"}
| G . . . | C . . . |
{end_of_grid}

{start_of_verse}
{x_campfire_over: name="Chorus" backing="folk" times="2"}
[G]Words
{end_of_verse}
```

## Directives

### `{x_campfire_backing: <name>}`

Names the groove the whole song plays: a groove of the file's own by its name, or a built-in by its id
(`{x_campfire_backing: boom-chuck}`). It may also be written as `{meta: x_campfire_backing <name>}`. The first line naming
something counts; a line naming nothing is passed over.

### `{x_campfire_groove: <attributes>}`

Opens a groove: every `{x_campfire_track}` line after it, up to the next groove line or the end of the file, wherever it
stands, is one of its tracks. A track line before every groove line belongs to none and plays nothing.

| Attribute | Value | Default |
|---|---|---|
| `name` | The groove's name, which `x_campfire_backing` and `backing` name it by. | none |
| `time` | The meter the tracks are written for, as `{time}` writes one: `time="6/8"`. | `4/4` |
| `swing` | How far every second step of a beat is moved later, as a share of a triplet's delay: a decimal from 0 to 1, read to hundredths (`swing="0.35"`); written only where it is not 0. | `0` |
| `requires` | The features a reader must know to play the groove, comma-separated (`requires="tuplets"`). | none |

A value is quoted (either quote) or bare up to the next whitespace. A writer quotes every value it writes itself, and
keeps an attribute it did not write as it was written (a bare `requires=tuplets` stays bare). A value that is neither
all quoted attributes nor holds a `name` is the name itself: `{x_campfire_groove: Driving rock}`. A value that is no
meter is 4/4, and a `swing` that is no such decimal is 0.

### `{x_campfire_track: [<name words> ]<instrument>: <steps>[ ; <attributes>]}`

One track of the groove: a header ending in a colon, then its steps, then, after a `;`, the track's own attributes.

- **The instrument** is the header's last word, one word, any case: `kick`, `snare`, `hat`, `openhat`, `rim`, `clap`,
  `lowtom`, `midtom`, `hightom`, `crash`, `ride`, `shaker`, `tambourine`, `cowbell` (drums), `bass`, `guitar`, `ukulele`,
  `mandolin`, `banjo`, `pad`, `keys`, `organ`, `vibraphone`, `marimba`. An instrument a reader does not know plays
  nothing and is kept as written.
- **The name words** before it tell apart two tracks of one instrument: `rhythm guitar:`, `lead guitar:`.
- **A fill** is a track whose header ends in the word `fill` (`kick fill:`, `rhythm guitar fill:`): the words before
  `fill` are the header of the track it fills in for. Its first bar plays in place of that track's bar in a section's
  last bar. `fill` is never an instrument.
- **The steps** are tokens separated by whitespace, `|` between the bars of a pattern longer than one bar. A bar's step
  count is its subdivision: eight steps in 4/4 are eighths. A `|` inside a group's parentheses does not split bars. The
  word `strum` alone, in any case, is the grid's own strum row.
- **The attributes** after the `;` are the track's own settings in `key="value"` form (`; octave="-1" volume="0.8"`).
  Version 1 reads none of them and keeps them verbatim, through a step edit too; they are never steps. A groove holding
  one is never written as the id of a built-in groove equal to it, which would drop them.
- A value opening with `#` is a track put aside, and one with no colon is none.

| Step | What it plays |
|---|---|
| `.` | a rest |
| `x` / `X` | a hit / an accented hit: a drum's hit, or the whole chord struck |
| `R` (`r`) `3` `5` `7` `8` | the chord's root, third, fifth, seventh, or the root an octave up |
| `-` | the sound before lasts through this step too (after a rest, a rest) |
| `~` | the whole chord, held until the next step that sounds or the bar's end |
| `u` | an upstroke: the whole chord struck upward, softer |
| `m` | a muted stroke: a short, soft chuck |

A step token is one of these heads, optionally followed by **modifiers**, each opening with one of `'` `^` `!` `?` `@`
`>`: `x@60`, `X?`, `R'`. Version 1 plays the head and keeps the whole token. **A group** in parentheses, `(x x x)`, is
one step whatever stands inside it (room for a tuplet): version 1 plays it as a rest and keeps it. Any other token is a
step version 1 cannot read: it plays as a rest and is kept as written. Campfire's step grid cannot edit a track holding
a modifier, a group, or an unknown token, the strum row, a track of an instrument it does not play, one whose bars do
not divide into the grid's steps, or any track of a groove that `requires` a feature it does not know; such a track is
played and written back as it is. A track's attributes do not keep it from being edited.

### `x_campfire_backing="<name>"` on `{start_of_grid}`

The groove one grid section plays instead of the song's: `{start_of_grid: label="Chorus" x_campfire_backing="funk"}`.

### `x_campfire_hidden="true"` on `{start_of_grid}`

The grid is neither shown nor played at its own place, only where a section is sung over it. Any other value is
shown.

### `{x_campfire_over: <attributes>}`

Inside a lyric section (or heading the paragraph after it), names what the section is sung over, so the backing plays
it at the section's place.

| Attribute | Value | Default |
|---|---|---|
| `name` | The grid it is sung over: its label, or for a grid with none the label of the section it stands in (any case). | none |
| `backing` | The groove it plays, as `x_campfire_backing` names one. | the grid's groove |
| `times` | How many times the grid plays: 1 to 16. | `1` |

A value that is not attributes is the name: `{x_campfire_over: Intro}`, which is how a writer writes one that holds only
a plain name. A section's first readable one counts, and one in
a section holding grid lines is passed over.

## How a groove name resolves

A name (in `{x_campfire_backing}`, an `x_campfire_backing` attribute, or a `backing` attribute) is compared trimmed,
without `[` `]`, and, where it holds both quote kinds, without its double quotes. It names:

1. the file's own groove of that name, the first one where several share it; else
2. a built-in groove of that id; else
3. nothing: the automatic groove of the meter plays.

The automatic groove also plays where the named groove is written for another meter than the grid's, or `requires` a
feature the reader does not know. A built-in groove never changes once released: an improved one ships under a new id.

## Reserved characters and words

- `:` ends a track's header; `|` stands between bars; `;` opens a track's attributes; `(` `)` enclose a group; `'` `^`
  `!` `?` `@` `>` open a modifier. None of them is ever a step's head.
- `#` at the start of a track's value puts the track aside. `{` and `}` belong to the directive, never to a value.
- `fill` is never an instrument, and an instrument is one word.
- A selector (`{x_campfire_track-guitar: …}`) is inert: such a line is not part of the format.

## Where custom data goes

ChordPro drops a section's label when its start line holds an attribute it does not know, on every section but a grid.
So custom data goes on a `{start_of_grid}` line only; for any other environment it goes in an `x_campfire_*` directive
inside the block, as `{x_campfire_over}` does. Readers count an `x_campfire_backing` attribute on any directive, and a
`backing` attribute in any `x_campfire_*` directive, as naming that groove: such a groove is in use, and renaming or
removing it renames or removes the reference.

## Files

- A song (`*.cho`) may hold any number of grooves, wherever they stand; the song names the one it plays.
- A groove of the library (`library/grooves/*.groove`) holds exactly one groove block: its groove line and its track
  lines.

## Rules for writers

- **Never drop or reorder what you cannot read.** An unknown attribute, step token, instrument, track attribute, or
  directive is kept as written, through every edit, copy, meter change, and rename. Only the lines an edit changes are
  rewritten.
- **A change must degrade to "plays less".** A reader that does not know a new feature plays the groove with fewer
  sounds, never wrong ones. A change that cannot degrade so names a `requires` feature, which makes an older reader keep
  the groove exactly as written, read only, and play the automatic groove in its place; or it takes a new directive name,
  which an older reader ignores.
- There is no version number: `requires` and "unknown is kept" replace it.

## Pre-release names

Files written in the week before the first release may hold `{x_campfire_style}` for `{x_campfire_groove}` and
`{x_campfire_bars}` for `{x_campfire_over}`. Readers read them as the released names; writers never write them, so a
rewritten line takes the released name.
