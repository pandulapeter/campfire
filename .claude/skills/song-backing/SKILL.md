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

- **Find it** in the desktop app's library, `<data folder>/library/songs/*.cho`: on a Mac
  `~/Library/Application Support/Campfire` (`Campfire Debug` for a debug run; `mdfind -name` finds a song in either, and
  in the Mac App Store build's container), on Windows `%APPDATA%\Campfire`, on Linux `~/.local/share/campfire`. A song
  in both the release and the debug library: ask which. A phone's or the web's library is reached only through a
  desktop synced with it.
- **Copy the file to the scratchpad before the first write**, and name that copy in the reply.
- **Keep every lyric line and its chords byte for byte**, and every directive not about the backing. Write no lyrics,
  from memory or from the web, not even a missing verse: say that it is missing.
- The app reads the file again when the song is reopened; a connected Sync carries the edit as any other.

## What the recording is

Settle these before writing, from the web where it can be found (a published score's metronome marking, a drum or bass
transcription) and from memory otherwise, and keep apart which is which for the report:

- **Tempo and meters**, per section where they change.
- **The order heard, in bars**: every section with its bar count, instrumental ones too (intro, interludes, solo,
  ending). Check the sum against the song's length: bars × beats ÷ tempo should land on the recording's duration. A
  fade-out is a last section repeated until the length fits.
- **What each instrument plays in each kind of section**: the drum pattern, where the bass moves, whether the guitar
  strikes on the changes or strums through, what holds chords under it.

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
its meter, and no problem may be left.

## The reply

What changed (tempo, order, styles, sections), what the reader confirmed, that the result was not listened to, and
each fact taken from memory rather than a source, with the one line to change if the record disagrees.
