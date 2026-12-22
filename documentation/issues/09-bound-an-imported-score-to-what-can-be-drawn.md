<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Bound an imported score to what can be drawn

**Challenged:** amended — the reader is bounded too, writing stops at the limit, an unsung score with no tune is refused rather than imported empty, the limits stay in `:data:formats` held by a test, and the missing import note is named as extra work.

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `data/formats/.../musicxml/MusicXmlReader.kt`, `MusicXmlToAbc.kt`, `AbcVoice.kt`, `AbcLyrics.kt`, `data/source/local/implementation/.../backup/MusicXmlFile.kt`, their tests, `MusicXmlPerformanceTest`, `musicxml/CLAUDE.md`; for step 8 `ImportedFile.kt`, the import's use case and plan entry, `presentation/feature-import-report`, the song preview's bar, every `strings.xml`
**Decision:** taken, see the README: keep the parts that fit and say so in the review; refuse an unsung score too long to draw.

## Problem

1. `AbcRendererImpl` refuses a tune over `MAX_TUNE_LENGTH` (50,000 characters) or `MAX_TUNE_VOICES` (32). The import
   knows neither, so an orchestral score imports as a success and its page shows the ABC text
   instead of the music.
2. `AbcVoice.of` makes a list of events for every voice in every bar, a silent bar included, so the work is voices ×
   bars whatever the file holds: a file well inside the archive limits with some thousand voices over some thousand bars
   exhausts memory. `AbcLyrics.lines` is verses × notes in the same way,
   and `MusicXmlReader` itself fills every part up to the longest one's bars, parts × bars before anything is written.

## Fix

Every voice writes at least two characters for every bar (a space and a bar line, even around a bar too short to hold
anything), so a tune of more than `MAX_TUNE_LENGTH / 2` = 25,000 voice-bars can never be drawn.

1. **Reader:** null where parts × bars is over 300,000, checked before a part is read and before a timewise score is
   turned around. A score whose every part has every measure cannot reach it, a measure being two of the XML reader's
   600,000 events.
2. **Counting before building:** `AbcVoice.of` is cut in two, the notes sorted into voices (which costs what the file
   holds) and their events (voices × bars). The first half says how many voices a part has; a part with chord symbols
   counts one more, for the silent voice it may need. Parts are taken in rank while the total stays within 32 voices and
   25,000 voice-bars.
3. **Rank:** those that sing first, then those with chord symbols, then the score's order; written in the score's order.
   The first part's marks (rehearsal marks, jumps) go to the first voice written, whichever part that is.
4. **Writing:** `MusicXmlToAbc.write` stops as soon as the tune passes 50,000 characters, header included, then leaves
   out the last part in rank and writes again, with new `AbcVoiceWriter`s (they hold state) over the voices built. It
   answers null where not even one part fits.
5. **`AbcLyrics.lines`** takes at most `25,000 / notes` verses of a line, a syllable being two characters.
6. **No tune:** a sung score keeps its verses and chords without the ABC block. One that is not sung would be a song of a
   title alone, its grid being read from the tune, so `MusicXmlFile.read` answers null and the import names the file as
   one it could not read, as it does today for a malformed one.
7. **The two limits are constants of `MusicXmlToAbc`.** Neither module sees `:libs:abc`, and a dependency for two numbers
   is worse than a test that holds them together: `MusicXmlPerformanceTest` already renders through the real engine.
8. **Saying that parts were left out:** `MusicXmlToAbc.write` answers how many parts it left out beside the tune,
   `MusicXmlFile` puts it on the `ImportedFile` (0 for every other format), and it goes with the song's plan entry to the
   import review, which shows it as one more line of that entry; a single song's preview shows it too. Reuse the review's
   own way of saying something about an entry. One `<plurals>` in every language of `composeResources` ("%1$s part is
   left out: the score has more than can be shown"), read with `pluralTextResource`, and a breadcrumb with the count.
   The song file itself says nothing of it. Update the import's `CLAUDE.md` files only where a ruling changes.

## Tests

- `MusicXmlToAbcTest`: a score of 40 parts of a few bars writes at most 32 voices, the singing one among them, although it
  is last, and the first part's rehearsal mark is still there; a tune just past the length loses its last part in rank.
- `MusicXmlFileTest`: a one-part sung score of too many bars keeps its verses and has no ABC block; one not sung is null.
- `MusicXmlReaderTest`: one part of 1,000 measures beside 400 of one measure is null.
- `MusicXmlPerformanceTest` (desktop): what is written for a score past each limit is engraved, not refused.
- One part of many voices over many bars takes time in proportion to its text (`assertTakesTimeInProportion`, small data).
- The count of parts left out reaches the review: the import's plan in `:domain:implementation`'s tests, and a UI test of
  the import review (`tools/screenshots`) showing the line for a score of 40 parts.
