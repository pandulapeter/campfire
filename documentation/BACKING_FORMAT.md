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
{x_campfire_start_of_groove: label="Driving rock" time="4/4" swing="0.6"}
{x_campfire_track: kick:          x . . . x . x .}
{x_campfire_track: bass:          R . . R 5 . R . ; octave="-1"}
{x_campfire_track: rhythm guitar: . . X . . . X . | . . X . X - X .}
{x_campfire_fill: kick:           x x X X x x X X}
{x_campfire_track: pad:           ~}
{x_campfire_end_of_groove}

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

### `{x_campfire_start_of_groove: <attributes>}` … `{x_campfire_end_of_groove}`

A groove block: every `{x_campfire_track}` and `{x_campfire_fill}` line between its start line and its end line,
wherever it stands, is one of its tracks or fills. A track or fill line outside every block belongs to none and plays
nothing. A block left open ends at the next start line or the end of the file; an end line with no block open means
nothing. Writers always write the end line.

| Attribute | Value | Default |
|---|---|---|
| `label` | The groove's name, which `x_campfire_backing` and `backing` name it by. | none |
| `time` | The meter the tracks are written for, as `{time}` writes one: `time="6/8"`. | `4/4` |
| `swing` | How far every second step of a beat is moved later, as a share of a triplet's delay: a decimal from 0 to 1, read to hundredths (`swing="0.35"`); written only where it is not 0. | `0` |
| `requires` | The features a reader must know to play the groove, comma-separated (`requires="tuplets"`). | none |

A value is quoted (either quote) or bare up to the next whitespace. A writer quotes every value it writes itself, and
keeps an attribute it did not write as it was written (a bare `requires=tuplets` stays bare). A value that is neither
all quoted attributes nor holds a `label` is the name itself: `{x_campfire_start_of_groove: Driving rock}`. A value that is no
meter is 4/4, and a `swing` that is no such decimal is 0.

### `{x_campfire_track: [<name words> ]<instrument>: <steps>[ ; <attributes>]}`

One track of the groove: a header ending in a colon, then its steps, then, after a `;`, the track's own attributes.

- **The instrument** is the header's last word, one word, any case: `kick`, `snare`, `hat`, `openhat`, `rim`, `clap`,
  `lowtom`, `midtom`, `hightom`, `crash`, `ride`, `shaker`, `tambourine`, `cowbell` (drums), `bass`, `guitar`, `ukulele`,
  `mandolin`, `banjo`, `pad`, `keys`, `organ`, `vibraphone`, `marimba`. An instrument a reader does not know plays
  nothing and is kept as written.
- **The name words** before it tell apart two tracks of one instrument: `rhythm guitar:`, `lead guitar:`.
- **The steps** are tokens separated by whitespace, `|` between the bars of a pattern longer than one bar. A bar's step
  count is its subdivision: eight steps in 4/4 are eighths. A `|` inside a group's parentheses does not split bars. The
  word `strum` alone, in any case, is the grid's own strum row.
- **The attributes** after the `;` are the track's own settings in `key="value"` form (`; octave="-1" volume="0.8"`).
  Version 1 reads none of them and keeps them verbatim, through a step edit too; they are never steps. A groove holding
  one is never written as the id of a built-in groove equal to it, which would drop them.
- A value opening with `#` is a track put aside, and one with no colon is none.
- A header ending in the word `fill` is no fill: `{x_campfire_track: kick fill: …}` is a track named `kick` of the
  instrument `fill`, which no reader plays.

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

### `{x_campfire_fill: [<name words> ]<instrument>: <steps>[ ; <attributes>]}`

A fill of the groove, written as a track is: its header is the header of the track it fills in for
(`{x_campfire_fill: kick: x x X X}`, `{x_campfire_fill: rhythm guitar: . . X X}`), then its steps and attributes. Its
first bar plays in place of that track's bar in a section's last bar; a fill of a header no track has plays alone there.

### `x_campfire_backing="<name>"` on `{start_of_grid}`

The groove one grid section plays instead of the song's: `{start_of_grid: label="Chorus" x_campfire_backing="funk"}`.

### `x_campfire_hidden="true"` on `{start_of_grid}`

The grid is neither shown nor played at its own place, only where a section is sung over it. Any other value is
shown.

A lyric section that writes no `{x_campfire_over}` (and holds no grid line) is sung over the first hidden grid whose
label names it: the section's label, else its kind's name (`{start_of_prechorus}` is `prechorus`), compared ignoring
case, spaces, hyphens, and underscores, so `label="Pre-chorus"` binds `{start_of_prechorus}` and `{start_of_verse: Pre
chorus}`. Only a hidden grid binds so, never a shown one, which would play twice. A recalled chorus follows its chorus.
A section writing a directive, even one naming nothing or `none`, is never bound by a label; a hidden grid labelled
`none` binds nothing.

### `{x_campfire_over: <attributes>}`

Inside a lyric section (or heading the paragraph after it), names what the section is sung over, so the backing plays
it at the section's place.

| Attribute | Value | Default |
|---|---|---|
| `name` | The grid it is sung over: its label, or for a grid with none the label of the section it stands in (any case). | none |
| `backing` | The groove it plays, as `x_campfire_backing` names one. | the grid's groove |
| `times` | How many passes of the grid play: 1 to 16. | as many as the section's chords take |

A value that is not attributes is the name: `{x_campfire_over: Intro}`, which is how a writer writes one that holds only
a plain name. A section's first readable one counts, and one in
a section holding grid lines is passed over.

**`none`** as the name (any case, trimmed: `{x_campfire_over: none}`, `name="none"`) sings the section over nothing: it
plays nothing at the section's place, and, being a directive, keeps a hidden grid's label from binding it. So no grid is
ever found by the name `none`, whatever its label: a grid labelled so still plays at its own place. A writer writes
`none` only where a label would bind the section otherwise, and removes the directive where nothing would.

**A pass** is one round of the grid's outer repeat: a grid written `|: … :|` is two passes, `|: … :| x3` (or a one-line
grid with a count and no signs) three, each pass its bars once. A grid writing its repeats otherwise (one inside it, a
volta, a count on another line) is one pass as written. At its own place a grid plays as written, every pass; sung over,
it plays `times` passes. Where `times` is left out (or unreadable) the section plays the fewest passes, 1 to 8, whose
chord changes the chords over its lyrics match, else 1, so a writer writes `times` only to play otherwise than the
chords say.

**The chords over the lyrics** are matched to the passes' chord changes in order, neighbours of one name merged on both
sides: they light while heard, and play nothing. Two leniencies keep a part written as it is sung:

- The grid's last change struck after its last bar's downbeat may go unwritten: a turnaround into the next section.
- **Pickups**: where the chords do not match as written, those before the first chord named as the play opens, on that
  chord's line, may be left over (`She [D]was a [G]fast machine` over a grid opening on G). They light over the end of
  the play heard before the section, where that play's last changes, all in its last bar, are their names in order;
  otherwise nowhere.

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
- An instrument is one word.
- A selector (`{x_campfire_track-guitar: …}`) is inert: such a line is not part of the format.
- `none` (any case, spaces, hyphens, and underscores ignored) is never a grid's name: `{x_campfire_over: none}` means
  no grid. Writers never label a grid or a section so.

## Where custom data goes

ChordPro drops a section's label when its start line holds an attribute it does not know, on every section but a grid.
So custom data goes on a `{start_of_grid}` line only; for any other environment it goes in an `x_campfire_*` directive
inside the block, as `{x_campfire_over}` does. Readers count an `x_campfire_backing` attribute on any directive, and a
`backing` attribute in any `x_campfire_*` directive, as naming that groove: such a groove is in use, and renaming or
removing it renames or removes the reference.

## Files

- A song (`*.cho`) may hold any number of grooves, wherever they stand; the song names the one it plays.
- A groove of the library (`library/grooves/*.groove`) holds exactly one groove block: its start line, its track and
  fill lines, and its end line.

## Rules for writers

- **Never drop or reorder what you cannot read.** An unknown attribute, step token, instrument, track attribute, or
  directive is kept as written, through every edit, copy, meter change, and rename. Only the lines an edit changes are
  rewritten.
- **A change must degrade to "plays less".** A reader that does not know a new feature plays the groove with fewer
  sounds, never wrong ones. A change that cannot degrade so names a `requires` feature, which makes an older reader keep
  the groove exactly as written, read only, and play the automatic groove in its place; or it takes a new directive name,
  which an older reader ignores.
- There is no version number: `requires` and "unknown is kept" replace it.
