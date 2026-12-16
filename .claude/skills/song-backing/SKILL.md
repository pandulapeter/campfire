---
name: song-backing
description: Give a song of a Campfire library a backing that approximates its original recording — the right tempo and meters, its sections in the order they are heard, and styles of the song's own (drums, bass, guitar, keys) written into its ChordPro file, so that playing the backing from the first section sounds like the record without its vocals. Invoke this skill WHENEVER the user asks to add, write, fix, or improve the backing, styles, grids, tempo, or playing order of a song (or several) in their library to match the original. Not for changing the backing format, the built-in styles, or the player (that is code, under `chordpro/backing` and `ui/backing`), and never for writing a song's lyrics.
---

<!--
 This file is part of Campfire.
 Copyright (c) Pandula Péter 2017-2026.
 https://github.com/pandulapeter/campfire

 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 If a copy of the MPL was not distributed with this file, You can obtain one at
 https://mozilla.org/MPL/2.0/.
-->

# A song's backing, after its recording

A song file is edited where it lies, in the user's library; nothing in the repository changes. The format is
`documentation/BACKING_FORMAT.md`: read it whole first, then the `CLAUDE.md` of `chordpro/grid` for how grids are heard.

## The file

- **Find it** in a desktop app's library, `<data folder>/library/songs/*.cho`. Look in every data folder the machine
  can have, the stores' builds included, since they keep a library of their own:
  - Mac: `~/Library/Application Support/Campfire` (the website's build), the same path under
    `~/Library/Containers/com.pandulapeter.campfire/Data` (the Mac App Store's), and `Campfire Debug` beside the first
    (a debug run). `mdfind -name` finds a song in all three; `find` and `grep` reach the container only when given its
    path.
  - Windows: `%APPDATA%\Campfire` (the installer's) and
    `%LOCALAPPDATA%\Packages\53015PandulaPter.Campfire-SongbookChords_*\LocalState` (the Microsoft Store's).
  - Linux: `$XDG_DATA_HOME/campfire`, else `~/.local/share/campfire` (the AppImage and the packages alike).

  Where several libraries hold the song, compare the copies: edit the one holding the backing the user describes
  (identical copies are one library synced, so one edit reaches both) and say which; ask only where that does not
  settle it. A phone's or the web's library is reached only through a desktop synced with it.
- **Copy the file to the scratchpad before the first write**, and name that copy in the reply.
- **Keep every lyric line and its chords byte for byte**, and every directive not about the backing. Write no lyrics,
  from memory or from the web, not even a missing verse: say that it is missing.
- **A running app does not see the edit**: it reads the library once and watches no file, so a save made in it from
  what it read before would write the old text back. Say in the reply to restart that app (or ask to have it closed
  before a long run); a connected Sync then carries the edit as any other.

## What the recording is

Settle these before writing, from the web where it can be found (a published score's metronome marking, a drum or bass
transcription) and from memory otherwise, and keep apart which is which for the report:

- **Tempo and meters**, per section where they change.
- **The order heard, in bars**: every section with its bar count, instrumental ones too (intro, interludes, solo,
  ending). Check the sum against the song's length: bars × beats ÷ tempo should land on the recording's duration. A
  fade-out is a last section repeated until the length fits.
- **What each instrument plays in each kind of section**: the drum pattern, where the bass moves, whether the guitar
  strikes on the changes or strums through, what holds chords under it.

## A backing that is already there

A song with a backing the user finds wrong in places is repaired, never rewritten: the styles, grids, and sections they
are happy with stay byte for byte. Run the check below on the file as it is first, and read where it parts from the
recording, which is seldom where a style sounds wrong and mostly one of these:

- **A sung section with no play**: no grid is named for it and none binds by its label (an outro left bare ends the
  song early).
- **A sung section playing too few passes**: its chords stop short of its grid's (`isMatched` false in
  `ChordProSungSections.sectionsOf`, which the check prints too), so one pass plays where the record has two. It gets a
  `times`.
- **A grid at its place with no style line** plays the song's style, written for another part: a solo in the verse's.
- **A grid a bar short or long**, or a made-up one where the record goes round a part again: a section the band plays
  as one more round of the chorus is sung over the chorus's grid with a `times`, and its own grid goes once nothing
  names it.
- **Pickups never heard**: the play before must end on the bar whose chords they name.

A grid may be rewritten where the record says otherwise; the chords inside it keep the spelling the file uses for that
progression elsewhere. A new style copies the one its part played and changes only what must differ (an ending's last
bars).

- **An instrumental section is read from a transcription, never guessed**: under a solo the bars and the accents are
  the rhythm guitar's and the bass's lines in a full tab (the staff under the lead's), and a solo often changes feel
  halfway (a tight half of stabs and rests, then the chorus's all out): one grid a part, each naming its style. Where
  the user says a section's bars are right, only its style changes. A site refusing automated reading (Songsterr says
  so) is left alone; plain-text tab archives and Ultimate Guitar mirrors can be read.

## Writing it

- **The header**: `{tempo}`, `{time}` (the meter most of the song is in), and the song's `{x_campfire_style}` line.
- **Styles** in blocks after the header, one per kind of section that sounds different (seldom more than five), named
  for their part (`Verse style`). Only the instruments the format lists: a timpani is a `lowtom`, strings a `pad`.
  A pattern is as many bars as the riff, a fill for the bar leading into the next part. A play of one bar plays no fill:
  a one-bar break is a style whose tracks are the fill.
- **Sung sections** play over hidden grids (`{x_campfire_hidden}`, each naming its style), written before the first
  section, and name them by `{x_campfire_over}` unless their label already binds them. Write no `times` the chords
  imply. A riff is a `|: … :|` of its bars, the verse going round it.
- **Instrumental sections** are shown grids at their place, each naming its style.
- **An ABC tune** plays at its place with its melody on the instrument its `{x_campfire_tune: instrument="…"}` names,
  the vibraphone without one: name the record's lead, or the nearest the format lists.
- **A section in another meter or tempo** has its `{time}` or `{tempo}` line directly before its start line, and the
  line putting it back before the next. Such a line before the body's first section is read as the header's: the
  hidden grids standing first keep an intro's away from there.
- **A count on a repeat counts passes**: `|: A | B :| x12` is 24 bars. A count is capped at 16.

## Checking it

Never hand it over unread by the app's own reader. A temporary test in `libs/chordpro/src/commonTest` (deleted before
the reply, never committed) reads the file and prints, for each `ChordProPlays.playsOf(ChordProParser.parse(text),
player = null)`, its grid's label, `sung`, `times`, `bars.size`, `source.time`, and `tempo`, then every
`ChordProProblems.of(text, <the names of ChordProBacking.stylesIn(text)>)`:

```
./gradlew :libs:chordpro:desktopTest --tests '*<the test>*' --rerun -i | grep '<its prefix>'
```

`--rerun`, since Gradle does not see the song change. The plays must be the order and bar counts settled above, each in
its meter, and no problem may be left but `SUNG_CHORDS_UNMATCHED` on a section whose lyric lines leave chords of
its bars unwritten: those lines stay as they are, the section's `times` says how often its grid plays, and the reply
names each such section (the editor marks it, and its chords do not light while heard).

## The reply

What changed (tempo, order, styles, sections), what the reader confirmed, that the result was not listened to, and
each fact taken from memory rather than a source, with the one line to change if the record disagrees.
