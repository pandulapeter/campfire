<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# backing

The backing style format, read and written by `ChordProBacking`. The directive
names, attributes, tokens, and instrument ids are stored values, written into the user's files: never renamed or reused
for something else.

```
{x_campfire_backing: Driving rock}
{x_campfire_groove: name="Driving rock" time="4/4"}
{x_campfire_track: kick:          x . . . x . x .}
{x_campfire_track: bass:          R . . R 5 . R .}
{x_campfire_track: rhythm guitar: . . X . . . X . | . . X . X - X .}
{x_campfire_track: pad:           ~}
```

## Why directives only

ChordPro has every program ignore an `x_` directive but print an unknown environment's lines as lyrics. So a style is
directives alone, kept out of the song and of custom metadata: nothing of it is drawn, transposed, or counted as the
body's start, and it splits no section wherever it stands.

## The lines

- `{x_campfire_backing: <id or name>}` (or `{meta: x_campfire_backing …}`, as any custom item) names the style a song
  plays: `ChordProMetadata.custom`, read by `styleNameOf`. A style of the song's own with that name wins over a built-in
  with that id; resolving the built-ins is the player's, not this module's. A line naming nothing is passed over. A
  style is found by its name as `normalized` writes one, on both sides, so a line typed by hand is found and edited
  too. `withStyleName` finds exactly the lines the reader does (either spelling, written over several lines too),
  rewrites the first, and takes out the rest.
- `x_campfire_backing="<id or name>"` on a `{start_of_grid}` (a stored value too) names the groove that section plays
  (`ChordProGridSections.withGroove`), carried by every section edit; a grid without it plays the song's. A
  `{x_campfire_over}`'s `backing` names a sung section's (`grid/`). Any directive's `x_campfire_backing` attribute and
  any `x_campfire_` directive's `backing` is a reference too (`grooveReferencesIn`, `GridSectionGrooves`), so a later
  version's (a tab's, a tune's) counts as playing its groove and follows its rename and removal. Several style blocks
  may stand in one file.
- `{x_campfire_groove: name="…" time="3/4"}` opens a style: every `{x_campfire_track}` after it, up to the next style
  line or the text's end, is one of its tracks, wherever it stands. A track line before every style line belongs to
  none and is left alone. Its value is attributes as ChordPro writes them, a value quoted or bare (up to whitespace); a
  value that is not all quoted attributes and has no `name` is the name, so `6=8 feel` and `Rock = Pop` stay names.
  `time` is the meter the pattern is written for, as `{time}` writes one (`ChordProTime`), 4/4 where it is absent or
  unreadable. `swing` is how far the off-beat steps are moved later, as a share of a triplet's delay (`swing="0.6"`, a
  decimal from 0 to 1, `BackingStyle.swing` in hundredths), written after `time` only where the style swings; one that
  is no such number is straight. Any other attribute (a later version's), and a bare word among them, is
  `BackingStyle.attributes`, as written: every writer and every copy writes it back. The line is rewritten only for a
  changed meter, swing, or attributes, or a rename; every value the writer writes is quoted.
- A track's value is `<instrument>: <steps>`, or `<name> <instrument>: <steps>` where two tracks share an instrument. A
  value opening with `#`, and one with no header before a colon, is no track. Everything after the first `;` past the
  header is the track's attributes (`bass: R . 5 . ; octave="-1"`, `BackingTrack.attributes`): never steps, kept
  verbatim by every writer and copy, read by none in the first release.
- Instruments (`BackingInstrument`, any case): `kick`, `snare`, `hat`, `openhat`, `rim`, `clap`, `lowtom`, `midtom`,
  `hightom`, `crash`, `ride`, `shaker`, `tambourine`, `cowbell` (drums), `bass`, `guitar`, `ukulele`, `mandolin`,
  `banjo`, `pad`, `keys` (an electric piano), `organ`, `vibraphone`, `marimba`. Any other is kept as written and muted,
  as a version before the toms reads them. An id is one lowercase word, as `openhat`: a header's last word is its
  instrument, and `fill` is never one.
- **A fill** is a track whose header ends in `fill` (`kick fill:`, `rhythm guitar fill:`, `BackingTrack.isFill`): the
  words before it are the header of the track it fills in for (`fills`), the last of them the instrument it plays. Its
  first bar plays in a section's last bar in place of that track's (the arranger's rules, `ui/backing`). The model is
  the reader's as before fills: name `kick`, instrument `fill`, so a reader that does not know fills plays the line as
  a muted track of an unknown instrument and writes it back as it was.

| Token | Step |
|---|---|
| `.` | rest |
| `x` / `X` | a hit / an accented hit: a drum's hit, or the whole chord struck |
| `R` (`r`) `3` `5` `7` `8` | the chord's root, third, fifth, seventh, or the root an octave up |
| `-` | the sound before lasts through this step too (after a rest, a rest) |
| `~` | the whole chord, held until the next step that sounds or the bar's end |
| `u` | an upstroke: the whole chord struck upward, softer, as a strum row's `u` |
| `m` | a muted stroke: a short, soft chuck, as a strum row's `x` |
| `\|` | between the bars of a longer pattern, with or without spaces |
| `strum` | the whole pattern: the grid's own strum row (`\|S`) |

- `u` and `m` are lowercase only: `U` and `M` stay unknown, room for a later version. A reader before them kept them as
  steps it cannot read, which is how a later token reaches this one.
- A known head followed by modifiers, each opening with one of `'` `^` `!` `?` `@` `>` (`x@60`, `X?`, `R'`), is
  `BackingStep.Modified`: the head plays, the whole token is written back. A parenthesised group (`(x x x)`, up to its
  matching `)` or the steps' end) is one step whatever stands inside, kept as `Unknown`. Both lock their track in the
  groovebox (`isEditable`), and `(`, `)`, `;`, and the modifier characters are never a head.
- Reading is total: any other token is kept (`BackingStep.Unknown`): heard as a rest, written back as it was; the
  groovebox locks its track. A bar of no steps is none. A bar's step count is its subdivision (eight steps in 4/4 are
  eighths), each bar and each track its own. `BackingStyle.resolution` is the one step count a style's bars are checked
  against (`ChordProProblems`).

## Writing

- **`BackingStyle.normalized`** is what every writer applies first, and what the groovebox holds its state in: the name
  through `ChordProDirectiveValues.typed`, trimmed, `"` dropped where both quote kinds occur, `[` `]` dropped; a track's
  header without `:`, braces, or a leading `#`, whitespace collapsed, its last word the instrument (a track with no word
  left is dropped); empty bars removed; an unreadable meter 4/4. What `stylesIn` reads back from a write is the
  normalized style, and a second identical write changes nothing.
- `withStyle` writes over the first style of the name. Each track line is matched to the first unused track with the
  same name and instrument, the rest in order to the tracks left; a line still reading as its track is kept as written,
  one that does not is rewritten in its own column, and one left unmatched is dropped. The lines kept keep their places
  as a set, each place taking the line of the track the style's order puts there (an unchanged order moves nothing, a
  comment line among them stays), and a track left over goes in its column right after the line of the track before
  it in the style, else before the first track line, else after the style line. An unchanged style is the text itself,
  byte for byte.
- `withStyleRenamed` rewrites the `name` of every style line of the name, where it stands (a bare-name line becomes
  `name="…"`), so a shadowed one never takes the old name's place, and the `{x_campfire_backing}` line and every
  section's groove naming that style. A new name that is empty or already a
  style's changes nothing, so a rename never hides one style behind another.
- `withoutStyle` takes out every style of the name (style and track lines), so a shadowed one never takes its place,
  and the `{x_campfire_backing}` line and sections' grooves naming it, so nothing falls to a built-in of that id by
  surprise. `withStyleReplaced` puts another style wherever one played, `withStyleReferenced` a built-in's id.
- `refitted` moves a style into another meter by beats, its steps a beat kept (`BackingRefitTest`); `atResolution`
  writes the tracks the groovebox edits at another number of steps a bar, each step kept at its time where the new bar
  has one (`BackingRegridTest`), so the grid's steps per beat is written as steps and needs no attribute.
- A new style is one block (`linesOf`: the style line, then its tracks, steps in one column), directly after the
  `{x_campfire_backing}` line, else at the end of the directives the song opens with
  (`ChordProHeaderLayout.headerEndIndex`), never appended after the lyrics, unless that place would take another
  style's track lines (it then moves before that style's line) or track lines of none (it moves after them).

## Later versions

The first release reads every file a version after it writes, so **an app never rewrites what it cannot fully read**.

- An unknown attribute is kept as written, an unknown step token is kept, and a track of an unknown instrument (a later
  `kick fill:` header) plays muted and is written back as it was, its steps moved by beats on a meter change as any
  track's (a refit fills it with holds, which cost a drum nothing).
- The model carries all of it, so a copy (a groove picked into a song, a song's groove offered in the picker) keeps it,
  a save over a groove file changes only the lines that differ (`withStyle` over the file's text, so a line of a later
  version beside the style stays), and only a style that `isFullyRead` is ever replaced by a built-in's id; an import
  tells grooves apart by it and by `linesBesideStyles`.
- A style line's `requires="<feature>[,…]"` naming a feature this version does not know (`BackingStyle.KNOWN_FEATURES`,
  none in the first release) makes the groove read only (`needsNewerVersion`): its lines are kept as `writtenLines`,
  which every copy writes, `withStyle` never rewrites its block, a refit and a regrid leave it alone, and the player
  plays the automatic style in its place.
- A change that a reader of the first release could not degrade to "plays less, loses nothing" names a `requires`
  feature or takes a new directive name, which that reader ignores; there is no version number. Fills, the strum
  strokes, and swing were added so (`ChordProBackingFeelTest`).
- The pre-release names `x_campfire_style` and `x_campfire_bars` are read as `x_campfire_groove` and `x_campfire_over`
  (`ChordProVocabulary.preReleaseAliases`, applied where every directive name is read), never written: a line rewritten
  takes the released name.
- A style's parts and their chain were dropped (a section picks its groove): a file holding several style lines of one
  name plays the first, the rest kept, renamed, and removed with it.
