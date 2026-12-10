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

The backing format, read and written by `ChordProBacking`. Its grammar (every directive, attribute, and token, with
defaults, limits, and the rules for writers) is the specification, `documentation/BACKING_FORMAT.md`; these notes hold
what the code does with it. The directive names, attributes, tokens, and instrument ids are stored values, written into
the user's files: never renamed or reused for something else.

## Why directives only

ChordPro has every program ignore an `x_` directive but print an unknown environment's lines as lyrics. So a style is
directives alone, kept out of the song and of custom metadata: nothing of it is drawn, transposed, or counted as the
body's start, and it splits no section wherever it stands.

## The lines

- `{x_campfire_groove: <id or name>}` (`GrooveLines`) names a groove, whose by where it stands
  (`SectionBuilder.readGroove`): inside a section, the section's; after an `{x_campfire_over}` heading a
  paragraph (any lines between, until a section opens), that paragraph's; else the song's (`SongReading.songGrooveLines`, in `ChordProMetadata.custom` from
  `parse` alone, read by `styleNameOf(song)`). The first line naming something counts, per song and per section. A
  style of the song's own with that name wins over a built-in with that id (resolving built-ins is the player's).
  Names are compared as `normalized` writes one, so a line typed by hand is found too. `withStyleName` rewrites the
  song's first line, takes out its others, or writes one at the header's end. A grid's line is written first after its
  start line (`GridSectionGrooves`), a lyric section's after its over line (`ChordProSungSections`). `none`
  (`isReservedName`, the grid's rule) names no groove: a part naming it plays silence; renames refuse it, and a block
  labelled so is marked.
- **Every groove line anywhere is a reference, and nothing else is** (`grooveReferencesIn`, `GrooveLines.withRenamed`),
  so a later version's (in a tab, a tune) counts as playing its groove and follows its rename and removal; a
  selector's line and a `#` line are none. Several style blocks may stand in one file.
- A style is a block: `{x_campfire_start_of_groove: label="…" time="3/4"}`, then every `{x_campfire_track}` and
  `{x_campfire_fill}` line, wherever they stand, up to `{x_campfire_end_of_groove}`. A block left open ends at the next
  start line, a `{new_song}`, or the text's end; an end line with no block open, and a track or fill line outside every block, belong to
  none and are left alone (`ChordProProblems` marks the latter). Inside a closed block, an `x_campfire_` line that is
  none of the groove, over, and hidden lines, and a `#` line, is the block's too (`BackingStyle.otherLines`): moved,
  removed, and copied with it, written after the tracks by a copy; a block left open owns none. The start line's value is attributes as ChordPro
  writes them, a value quoted or bare (up to whitespace); a value that is not all quoted attributes and has no `label`
  is the name, so `6=8 feel` and `Rock = Pop` stay names (`BackingStyleLines.attributesOf`, which
  `{x_campfire_over}` reads its `label` with too).
  `time` is the meter the pattern is written for, as `{time}` writes one (`ChordProTime`), 4/4 where it is absent or
  unreadable. `swing` is how far the off-beat steps are moved later, as a share of a triplet's delay (`swing="0.6"`, a
  decimal from 0 to 1, `BackingStyle.swing` in hundredths), written after `time` only where the style swings; one that
  is no such number is straight. Which steps are the off-beats is the spec's rule, played by the arranger
  (`ui/backing`'s `swungStepsOf` and `BackingSwing`). Any other attribute (a later version's), and a bare word among
  them, is `BackingStyle.attributes`, as written: every writer and every copy writes it back. The line is rewritten only for a
  changed meter, swing, or attributes, or a rename; every value the writer writes is quoted.
- A track's value is `<instrument>: <steps>`, or `<name> <instrument>: <steps>` where two tracks share an instrument. A
  value opening with `#`, and one with no header before a colon, is no track. Everything after the first `;` past the
  header is the track's attributes (`bass: R . 5 . ; octave="-1"`, `BackingTrack.attributes`): never steps, kept
  verbatim by every writer and copy, read by none in the first release.
- Instruments are `BackingInstrument`'s ids, in any case (the specification lists them). Any other is kept as written
  and muted, as a version before the toms reads them. An id is one lowercase word, as `openhat`: a header's last word is
  its instrument (`kick fill:` is a track named `kick` of the unknown instrument `fill`).
- **A fill** is a line of its own, `{x_campfire_fill: kick: x x X X}`, whose value is read as a track's
  (`BackingTrackLines.read` with `isFill`): its header is the track it fills in for (`BackingTrack.isFill`, `fills`).
  Its first bar plays in a section's last bar in place of that track's (the arranger's rules, `ui/backing`). Fill lines
  are matched, kept, and moved among the track lines as tracks are, and share their steps column (the shorter directive
  name padded).
- The pitched steps are `R` (`r`) `2 3 4 5 6 7 8` (`BackingRole`, in a scale's order); `9` `11` `13` and flat or sharp
  forms are no tokens: an octave is a later modifier's, and a step names a role of the chord, whose own third or seventh
  it plays.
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
  it in the style, else before the first track line, else after the start line, so before the end line. A block left
  open is rewritten left open. An unchanged style is the text itself, byte for byte.
- `withStyleRenamed` rewrites the `label` of every start line of the name, where it stands (a bare-name line becomes
  `label="…"`), so a shadowed one never takes the old name's place, and every groove line naming that style. A new name that is empty or already a
  style's changes nothing, so a rename never hides one style behind another.
- `withoutStyle` takes out every style of the name (every line of its block), so a shadowed one never takes its place,
  and every groove line naming it, so nothing falls to a built-in of that id by
  surprise. `withStyleReplaced` puts another style wherever one played, `withStyleReferenced` a built-in's id.
- `refitted` moves a style into another meter by beats, its steps a beat kept (`BackingRefitTest`); `atResolution`
  writes the tracks the groovebox edits at another number of steps a bar, each step kept at its time where the new bar
  has one (`BackingRegridTest`), so the grid's steps per beat is written as steps and needs no attribute.
- **Grooves are defined at the top**: read wherever they stand, but written where the placement is Campfire's after
  the directives the song opens with (its metadata, its groove line, and the grooves already there,
  `ChordProHeaderLayout.headerEndIndex`, which counts the end lines too), before the first section, a comment or a
  hidden grid opening it included. A new style is one block (`linesOf`: the start line, its tracks with their steps in
  one column, the end line) written there, never after the lyrics, unless that place is inside a block (one left open
  reaches to the next start line), when it moves before that block's start line; an edited style stays where it stands,
  so no unrelated edit moves a block. Only the editor's prettify (`ChordProPrettifier`, through `withGroovesAtTop`,
  tested in `GroovePlacementTest`) moves the blocks written further down up there, each to the top of its own song in a
  file of several, in their order, closing one left
  open so that it takes no line at its new place, and sets every block at the top apart by a blank line.

## Later versions

The first release reads every file a version after it writes, so **an app never rewrites what it cannot fully read**.

- An unknown attribute is kept as written, an unknown step token is kept, and a track of an unknown instrument plays
  muted and is written back as it was, its steps moved by beats on a meter change as any track's (a refit fills it with
  holds, which cost a drum nothing).
- The model carries all of it, a line a later version writes inside a block among it (`otherLines`), so a copy (a groove picked into a song, a song's groove offered in the picker) keeps it,
  a save over a groove file changes only the lines that differ (`withStyle` over the file's text, so a line of a later
  version beside the style stays), and only a style that `isFullyRead` is ever replaced by a built-in's id; an import
  tells grooves apart by it and by `linesBesideStyles`.
- A style line's `requires="<feature>[,…]"` naming a feature this version does not know (`BackingStyle.KNOWN_FEATURES`,
  none in the first release) makes the groove read only (`needsNewerVersion`): its lines are kept as `writtenLines`
  (with an end line where the block was left open), which every copy writes, `withStyle` never rewrites its block, a refit and a regrid leave it alone, and the player
  passes its name over, as a name that finds nothing (`GrooveResolver`).
- A change that a reader of the first release could not degrade to "plays less, loses nothing" names a `requires`
  feature or takes a new directive name, which that reader ignores; there is no version number. Fills, the strum
  strokes, and swing were added so (`ChordProBackingFeelTest`).
- A style's parts and their chain were dropped (a section picks its groove): a file holding several style lines of one
  name plays the first, the rest kept, renamed, and removed with it.
