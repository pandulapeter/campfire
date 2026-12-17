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
{x_campfire_style: Driving rock}
{x_campfire_start_of_style: label="Driving rock" time="4/4" swing="0.6"}
{x_campfire_track: kick:          x . . . x . x .}
{x_campfire_track: bass:          R . . R 5 . R . ; octave="-1"}
{x_campfire_track: rhythm guitar: . . X . . . X . | . . X . X - X .}
{x_campfire_fill: kick:           x x X X x x X X}
{x_campfire_track: pad:           ~}
{x_campfire_end_of_style}

{start_of_grid: Chorus}
{x_campfire_style: funk}
{x_campfire_hidden}
| G . . . | C . . . |
{end_of_grid}

{start_of_verse}
{x_campfire_over: label="Chorus" times="2"}
{x_campfire_style: folk}
[G]Words
{end_of_verse}
```

## Directives

Directive and attribute names are read in any case (`{X_Campfire_Style: folk}`, `LABEL="Intro"`), and, as ChordPro
allows, a directive's value may follow its name after whitespace instead of a colon (`{x_campfire_style folk}`).
Writers write them in lower case, with the colon.

### `{x_campfire_style: <name>}`

Names a style to play: a style of the file's own by its name, or a built-in by its id
(`{x_campfire_style: boom-chuck}`). Whose style it names depends on where the line stands:

- **A section's**, inside the section's block: a grid's (`{start_of_grid}` … `{end_of_grid}`) or a lyric section's
  (`{start_of_verse}` … `{end_of_verse}`, or a paragraph's lines), on any line of it, between bars too. A section with
  no block of its own (a paragraph) carries its style line after the `{x_campfire_over}` heading it, any lines between
  them, or among its lines: while an over line heads the next section, a style line read before that section opens is
  that section's too. One after an over line that heads no section names nothing.
  The section plays it instead of the song's style (a grid's), or of its grid's (a lyric section's).
- **A tab's**, inside its `{start_of_tab}` … `{end_of_tab}`, on any line of it: the band plays it under the tab, the
  chords named over its staff, and the song's style there without one; `none` leaves the tab alone, where the band
  would double its notes. A section sung over the tab plays it too, unless it names its own.
- **An ABC tune's**, inside its `{start_of_abc}` … `{end_of_abc}`, on any line of it (a writer writes it as the first
  line after the start line): the band plays it under the tune's chord symbols, the tune's melody over it, where it fits
  the tune's meter, else the song's style, as for a grid. A section sung over the tune plays it too, unless it names its
  own. abc2svg never sees the line: a directive written with a colon is a directive inside such a block.
- **The song's** anywhere else: in the header, or between sections. A section with no style line plays the song's
  style.

The first line naming something counts, for the song and for each section; a line naming nothing is passed over. A
style line is never drawn and never cuts a section, and it is no bar of a grid. A lyric section's style line is no
directive for binding by label: a section writing only a style line is still sung over the hidden grid its label
names. A line inside an environment Campfire plays nothing of (`{start_of_ly}`) is a later version's: it names that
style as in use (see "Where custom data goes"). There is no `{meta: …}` form.

### `{x_campfire_start_of_style: <attributes>}` … `{x_campfire_end_of_style}`

A style block: every `{x_campfire_track}` and `{x_campfire_fill}` line between its start line and its end line,
wherever it stands, is one of its tracks or fills. Every other directive line between them whose name starts with
`x_campfire_` (in any case, a selector suffix included: `{x_campfire_accent-guitar: …}`), but a
`{x_campfire_style}`, `{x_campfire_over}`, or `{x_campfire_hidden}` line, which are read by where they stand, and
every `#` line belong to the block too, unless they stand inside an environment handed to another program
(`{start_of_abc}`, `{start_of_ly}`, `{start_of_svg}`, `{start_of_textblock}`), whose text they are. They are a
later version's, kept as written (a line continued by a backslash whole) and carried with the block wherever it is
moved, copied, or removed. A copy writes them after its tracks, so a later version never relies on their place
among the tracks. Any other line between them (lyrics, a standard directive, `{meta: …}`) is the song's and stays
where it is, and so is a line above the start line. A track or fill line outside every block belongs to none and
plays nothing. A block left open ends at the next start line, the next `{new_song}`, or the end of the file, and holds
its track and fill lines alone; an end line with no block open means nothing. Writers always write the end line.

| Attribute | Value | Default |
|---|---|---|
| `label` | The style's name, which a `{x_campfire_style}` line names it by. | none |
| `time` | The meter the tracks are written for, as `{time}` writes one: `time="6/8"`. | `4/4` |
| `swing` | How far the off-beats are moved later (see **Swing** below), as a share of a triplet's delay: a decimal from 0 to 1, read to hundredths (`swing="0.35"`); written only where it is not 0. | `0` |
| `requires` | The features a reader must know to play the style, comma-separated (`requires="tuplets"`). | none |

A value is quoted (either quote) or bare up to the next whitespace. A writer quotes every value it writes itself, and
keeps an attribute it did not write as it was written (a bare `requires=tuplets` stays bare). A value that is neither
all quoted attributes nor holds a `label` is the name itself: `{x_campfire_start_of_style: Driving rock}`. A value that is no
meter is 4/4, and a `swing` that is no such decimal is 0.

**The style's step** is the finest cell its tracks are drawn on. A beat here is one of the notes the `time`
counts (a quarter in 4/4, an eighth in 6/8). The candidates are the bars cut into quarter notes (only where the
`time`'s note is a quarter or longer, and only where some counted track has a bar of exactly that many steps), eighth
notes, eighth-note triplets, and sixteenth notes, each only where it gives a bar a whole number of steps (in 6/8:
6, 9, and 12), else the beats alone. The counted tracks are the `{x_campfire_track}` and `{x_campfire_fill}` lines of
an instrument the reader plays whose every step it reads (no modifier, group, or unknown token; never the strum row).
The step is the candidate the bars of the most counted tracks divide into (every bar of a track dividing it), the
coarser where several tie.

**Swing** moves the off-beats of the subdivision swung later: counted from the bar's start, the first of every two
such subdivisions is lengthened by `swing` of a third of one and the second shortened by as much, every sound's start
and end inside them moving in proportion (`swing="1"` puts the off-beat where a triplet's last note falls; an
on-beat never moves). Where a beat holds an odd number of the style's steps (triplets) nothing swings. Otherwise the
subdivision swung starts as the style's step and is doubled while a beat still holds an even number of the doubled
one and no step struck (any step that sounds: a hit, a note, a chord, a stroke, a held chord's start) by the
style's own tracks of an instrument the reader plays falls exactly on an off-beat of the current one; so it is never
longer than half a beat, and sixteenths with every note on an eighth swing their eighths. Fills, and tracks of an
instrument the reader does not play, never decide it, and are swung by it as every other track.

### `{x_campfire_track: [<name words> ]<instrument>: <steps>[ ; <attributes>]}`

One track of the style: a header ending in a colon, then its steps, then, after a `;`, the track's own attributes.

- **The instrument** is the header's last word, one word, any case: `kick`, `snare`, `hat`, `openhat`, `rim`, `clap`,
  `lowtom`, `midtom`, `hightom`, `crash`, `ride`, `shaker`, `tambourine`, `cowbell` (drums), `bass`, `guitar`, `ukulele`,
  `mandolin`, `banjo`, `pad`, `keys`, `organ`, `vibraphone`, `marimba`. An instrument a reader does not know plays
  nothing and is kept as written.
- **The name words** before it tell apart two tracks of one instrument: `rhythm guitar:`, `lead guitar:`.
- **The steps** are tokens separated by whitespace, `|` between the bars of a pattern longer than one bar. A bar's step
  count is its subdivision: eight steps in 4/4 are eighths. A `|` inside a group's parentheses does not split bars. The
  word `strum` alone, in any case, is the grid's own strum row.
- **The attributes** after the `;` are the track's own settings in `key="value"` form (`; octave="-1" volume="0.8"`).
  Version 1 reads none of them and keeps them verbatim, through a step edit too; they are never steps. A style holding
  one is never written as the id of a built-in style equal to it, which would drop them.
- A value opening with `#` is a track put aside, and one with no colon, or with no header before its colon (`: x .`),
  is none.
- A header ending in the word `fill` is no fill: `{x_campfire_track: kick fill: …}` is a track named `kick` of the
  instrument `fill`, which no reader plays.

| Step | What it plays |
|---|---|
| `.` | a rest |
| `x` / `X` | a hit / an accented hit: a drum's hit, or the whole chord struck |
| `R` (`r`) `2` `3` `4` `5` `6` `7` `8` | one note of the chord: its root, second, third, fourth, fifth, sixth, seventh, or its root an octave up (see **Which note a step plays**) |
| `-` | the sound before lasts through this step too, from the bar before where a bar opens on it (see **Holds across bar lines**); after a rest, a rest |
| `~` | the whole chord, held until the next step that sounds or the bar's end, and on through the next bar's opening `-` |
| `u` | an upstroke: the whole chord struck upward, softer |
| `m` | a muted stroke: a short, soft chuck |

**Holds across bar lines.** A sound held on, by `-` or a `~`, ends at every chord change of the grid it reaches,
and the new chord is struck there the way the held sound was struck (a bass may play the new chord's root); a
step struck and not held sounds its step whatever changes inside it. A bar opening on `-` holds on the sound
that reaches the end of the bar the same track played just before it (a step struck on that bar's last step,
one held to its end, or a `~` lasting to it), as if the bar line were not there: over the same chord the sound
goes on, over another it is struck again on the bar line, for as long as the opening `-` last. The bar before is
the one heard just before: the pattern's previous bar, the last bar of the section heard before at a section's
first bar, and the last bar heard at the first, the backing playing round; the first time through, and wherever
playing starts, nothing sounded before, so such holds are silent there over the same chord. Nothing is carried,
and the opening `-` are rests, after a bar ending on a rest, from or into a bar the track does not play (a fill
plays instead of it, or the section plays another style; a fill carries nothing in or out either), between two
bars of another meter or tempo, and on a drum, whose hit lasts its own sound. A run of opening `-` through a
whole bar carries the sound on into the next bar the same way. Lengths are the ones swing gives the steps (see
**Swing**), and a bar played shorter than its pattern (the first beats of a bar, cut) ends where it is cut. A
reader may strike a held sound again on a bar line where it cannot hold it that long (Campfire does so for a pad
and an organ held across more than one bar line or for more than 16 seconds), but never sounds a chord over
another. A modified hold (`-@60`) is a hold.

**Which note a step plays.** `R` is the chord's lowest note: a slash chord's bass. Every other step is counted from the
chord's own root, upward within the octave above it, so `R 2 3 4 5 6 7 8` rises; `8` is that root an octave up. The
reader chooses the octave the root is played in for each instrument. A step plays the chord's own note of that degree
(a ninth is its second, an eleventh its fourth, a thirteenth its sixth); where the chord has none:

- `3` and `5` play what `R` plays, and `7` plays the root an octave up (over a slash bass that is none of the chord's
  notes, that bass an octave up);
- `2`, `4`, and `6` play the note the chord's quality makes likeliest, never the root. `2` is the chord's major second,
  else its minor second; with neither, the minor second on a diminished chord (a minor third and a diminished fifth,
  no perfect fifth), else the major second. `4` is the chord's perfect fourth, else its augmented fourth where it has
  one beside a perfect fifth; with neither, the perfect fourth. `6` is the chord's major sixth (a diminished seventh
  chord's seventh included), else its minor sixth where it has one beside a perfect fifth; with neither, the minor
  sixth on a chord with a minor third and no major third, else the major sixth. So on C `2` `4` `6` play D, F, and A;
  on Am B, D, and F; on G7 A, C, and E; on Bdim C, E, and G; on Csus4 D, F, and A; on C9 its ninth, D.

A step never consults the song's key: a style plays the same notes on the same chord in every song. A bass's first
note on a chord change is that chord's root, whatever its step names.

A step token is one of these heads, optionally followed by **modifiers**, each opening with one of `'` `^` `!` `?` `@`
`>`: `x@60`, `X?`, `R'`. Version 1 plays the head and keeps the whole token. **A group** in parentheses, `(x x x)`, is
one step whatever stands inside it (room for a tuplet): version 1 plays it as a rest and keeps it. Any other token is a
step version 1 cannot read: it plays as a rest and is kept as written. Campfire's step grid cannot edit a track holding
a modifier, a group, or an unknown token, the strum row, a track of an instrument it does not play, one whose bars do
not divide into the grid's steps, or any track of a style that `requires` a feature it does not know; such a track is
played and written back as it is. A track's attributes do not keep it from being edited.

### `{x_campfire_fill: [<name words> ]<instrument>: <steps>[ ; <attributes>]}`

A fill of the style, written as a track is: its header is the header of the track it fills in for
(`{x_campfire_fill: kick: x x X X}`, `{x_campfire_fill: rhythm guitar: . . X X}`), then its steps and attributes. Its
first bar plays in place of that track's bar in a section's last bar; a fill of a header no track has plays alone there.

### `{x_campfire_hidden}`

Inside a grid's block, on any line of it: the grid is neither shown nor played at its own place, only where a section
is sung over it. Its presence alone hides the grid, whatever value it is given; a grid without one is shown.

Whatever a section is sung over is heard in the key the section stands in: a `{transpose}` between the grid (or the tab, or
the tune) and the section moves its chords and notes as it moves the section's own.

A lyric section that writes no `{x_campfire_over}` (and holds no grid line) is sung over the first hidden grid whose
label names it: the section's label, else its kind's name (`{start_of_prechorus}` is `prechorus`), compared ignoring
case, spaces, hyphens, and underscores, so `label="Pre-chorus"` binds `{start_of_prechorus}` and `{start_of_verse: Pre
chorus}`. Only a hidden grid binds so, never a shown one, which would play twice. A recalled chorus follows its chorus.
A section writing an `{x_campfire_over}`, even one naming nothing or `none`, is never bound by a label; a hidden grid labelled
`none` binds nothing.

### `{x_campfire_tab: <attributes>}`

Inside a tab's block, on any line of it; one outside a tab, or in a tab holding no line, says nothing.

| Attribute | Value | Default |
|---|---|---|
| `play` | `false` leaves the tab out of the song's order, a demonstration played only alone; any other value, or none, plays it once at its place in the song, after what is written before it, its notes as written on its own instrument and in its own tuning. | played |

A tab is heard bar by bar: a bar whose columns do not say when its notes fall plays no note, keeping its length and
the chords named over it; a tab with no bar that sounds takes no place in the song's order. A tab written for an
instrument (`{start_of_tab-bass}`) plays only for that instrument's players, who alone are shown it. A writer writes
`play` only as `false`, and takes the line out rather than write another value.

### `{x_campfire_tune: <attributes>}`

Inside an ABC tune's block, on any line of it; one outside a tune, or in a tune holding no line, says nothing.

| Attribute | Value | Default |
|---|---|---|
| `instrument` | What plays the tune's melody: an instrument a track can play that is no drum (`bass`, `guitar`, `ukulele`, `mandolin`, `banjo`, `pad`, `keys`, `organ`, `vibraphone`, `marimba`), in any case. | `vibraphone` |

A value that is not attributes is the instrument: `{x_campfire_tune: organ}`. The first line naming one counts. A drum, or
an instrument the reader does not know, is kept as written, and the melody plays on the default. Every voice of the tune
plays on the one instrument, its notes at the pitch written, at the tune's place and under a section sung over it. A
writer writes the line after the block's style line, and takes it out rather than write the default, which never changes.
How loud the melody is against the band is the reader's setting, never the file's. abc2svg never sees the line, and a
reader from before this directive plays the melody on an instrument of its own choosing.

### `{x_campfire_over: <attributes>}`

Inside a lyric section (or heading the paragraph after it), names what the section is sung over, so the backing plays
it at the section's place.

| Attribute | Value | Default |
|---|---|---|
| `label` | The grid it is sung over: its label, or for a grid with none the label of the section it stands in, else that section's kind (`intro` for a grid inside `{start_of_intro}`); any case. | none |
| `times` | How many passes of the grid play: 1 to 16, a smaller number read as 1 and a larger one as 16. A value that is no whole number (`2.0`, or one too large to read) is left out. | as many as the section's chords take |

A value that is not attributes is the label: `{x_campfire_over: Intro}`, which is how a writer writes one that holds only
a plain label. A value of attributes holding no `label` names nothing. A section's first readable one counts, and one in
a section holding grid lines is passed over. The style the section plays is its own `{x_campfire_style}` line, which
writers write directly after this one.

**A tab** is sung over where no grid has the label and a tab's own label is it (`{start_of_tab: Riff}`): the section
plays the tab's notes under its lyrics, `times` times through its bars (automatic: as many as the chords named over its
staff take, matched as a grid's changes), in the section's style, else the tab's own, else none. A label alone binds
only a hidden grid, never a tab, and a tab labelled `none` is never sung over.

**`none`** as the label (any case, trimmed: `{x_campfire_over: none}`, `label="none"`) sings the section over nothing: it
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
  Only the last pass's may: where several passes play, every earlier pass's turnaround is written.
- **Pickups**: where the chords do not match as written, those before the first chord named as the play opens, on that
  chord's line, may be left over (`She [D]was a [G]fast machine` over a grid opening on G). They light over the end of
  the play heard before the section, where that play's last changes, all in its last bar, are their names in order;
  otherwise nowhere.

## How a style name resolves

A play's style is named, in this order, by a lyric section's own style line, the style line of the grid it is sung
over (or of the grid at its own place), and the song's (see `{x_campfire_style}`). A name is compared trimmed,
without `[` `]`, and, where it holds both quote kinds, without its double quotes. It names:

1. `none` (any case, spaces, hyphens, and underscores ignored): no style; the play's bars pass in silence; else
2. the file's own style of that name, the first one where several share it; else
3. a built-in style of that id.

A name that finds none of these, or a style written for another meter than the play's grid, or one that `requires`
a feature the reader does not know, is passed over for the next name in that order; where none is left, the
automatic style of the meter plays. A built-in style never changes once released: an improved one ships under a
new id, and none is ever called `none`.

## Reserved characters and words

- `:` ends a track's header; `|` stands between bars; `;` opens a track's attributes; `(` `)` enclose a group; `'` `^`
  `!` `?` `@` `>` open a modifier. None of them is ever a step's head.
- `#` at the start of a track's value puts the track aside. `{` and `}` belong to the directive, never to a value.
- An instrument is one word.
- A selector (`{x_campfire_track-guitar: …}`, `{x_campfire_style-piano: …}`) is inert: such a line is not part of the
  format, and neither is a `#` comment line holding a directive.
- `none` (any case, spaces, hyphens, and underscores ignored) is never a grid's name nor a style's:
  `{x_campfire_over: none}` means no grid, `{x_campfire_style: none}` no style. Writers never label a grid, a
  section, or a style so.

## Where custom data goes

Always in an `x_campfire_*` directive of its own inside the block it belongs to, never as an attribute on a standard
directive's line: ChordPro drops a section's label where its start line holds an attribute it does not know, and a
standard line is left as its author wrote it. A writer never rewrites a `{start_of_…}` line for a style or for hiding.

Every `{x_campfire_style}` line, wherever it stands (inside an `abc` or a `tab` block too), names its style as in use,
and nothing else does: renaming the style rewrites every such line, and removing it removes them.

## Files

- A song (`*.cho`) may hold any number of styles, wherever they stand; its style lines name the ones it plays. In a
  file of several songs (`{new_song}`) a writer keeps each style in the song whose lines name it, so that splitting the
  file keeps every song's styles with it.
- A style of the library (`library/styles/*.style`) holds exactly one style block: its start line, its track and
  fill lines, any other line a later version writes inside it, and its end line.

## Rules for writers

- **Never drop or reorder what you cannot read.** An unknown attribute, step token, instrument, track attribute, or
  directive is kept as written, through every edit, copy, meter change, and rename. A directive inside a style block
  travels with the block. Only the lines an edit changes are rewritten.
- **A change must degrade to "plays less".** A reader that does not know a new feature plays the style with fewer
  sounds, never wrong ones. A change that cannot degrade so names a `requires` feature, which makes an older reader keep
  the style exactly as written, read only, and pass its name over as one that finds nothing (see "How a style name
  resolves"); or it takes a new directive name,
  which an older reader ignores.
- **Write a style line where its readers look for it**: the song's in the header, before any `{x_campfire_over}`
  there; a grid's and an ABC tune's as the first line after its start line; a lyric section's directly after its
  `{x_campfire_over}`, else as the first line inside its block; `{x_campfire_hidden}` and `{x_campfire_tune}` after the
  start line and the style line. Write one style line per section, and take it out rather than leave one naming nothing.
- **Write `{x_campfire_hidden}` with no value**, and take the line out to show the grid: any value hides it, `false`
  too.
- There is no version number: `requires` and "unknown is kept" replace it.
