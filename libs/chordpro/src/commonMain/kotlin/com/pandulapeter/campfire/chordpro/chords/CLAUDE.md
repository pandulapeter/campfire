<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# chordpro/chords

- **Every file and the model are in `STANDARD`** (`C D E F G A B`, `#`, `b`); German and Latin are ways of showing and
  typing, Nashville, Roman, and Sargam of showing only. Conversion happens only at two boundaries: `toNotation` (last
  rendering step) and `convertText` (the editor's field). An import writes standard; a file arriving otherwise is
  normalized the next time the editor saves it. `convertText` keeps every bracket of a placed row of chords (`isPlacedChordLine`) in its
  column, moving the spaces after it; a row a longer name does not fit in comes back with its later chords moved, still
  placed. **Every rewrite of chord names** (an import, a transposition, a notation change) keeps a chord's first
  character over its syllable or a tab chord row's column: spacing may change, alignment never, not even for an exact
  round trip. An import calls `convertText` too (standard to standard), so check every caller before changing it.
- **A text is read in the notation it is declared in**, except that `H`/`h` makes a standard text German, but for a
  tab's row of bare `H`s and `B`s (hammer-ons and bends), which never votes and is never renamed, in any notation or
  direction (so a row of only B flat and B chords, shown in German, becomes one); Latin needs no declaring (no Latin
  name is a standard chord). `ChordProNotation.read` is the one reading path. A
  lowercase root is minor, a lowercase bass a note. A Latin root in lowercase (`[fa]`, `[sibm]`) is read only where the
  place says chord (a bracket, a grid cell, a key, `isLowercaseRead`), never by a reader guessing which words of a row
  are chords.
- **Shown chords draw `♯` and `♭`** (`withAccidentalSigns`, after `toNotation`); anything typed, stored, copied, or
  exported keeps `#` and `b`, and every reader takes both.
- Tab string names follow the notation; a system that could not come back exactly is left as written.
- **Numberings are display only**: counted from the song's key per modulated stretch, else from the key its chords
  suggest (never written into the song), and nothing is ever read from numbers (`[1]` is as often an ending).
  Definitions follow the chords but do not vote on notation.
- **Sargam** (`ChordProSargam`) is a numbering in syllables: `Sa` is the key's note, a minor key's too, as a singer tunes
  Sa to the song. Komal swaras are small letters (`Sa re Re ga Ga Ma Ma# Pa dha Dha ni Ni`), the typed form of the
  Bhatkhande underline most Hindustani material online uses; tivra Ma is `Ma#` (drawn `Ma♯`), since the apostrophe some
  write reads as the upper octave. No combining mark (the underline, the tick), which would share a column. Quality and
  extensions follow as written, as in Latin (`Rem7`), and a bass is a swara whatever its case in the file (`Pa/Ni`).
- `ChordProTransposer`: **a bracket moves only if `ChordProChordNames.isChordName` accepts all of it** (`[Chorus 2x]`
  stays). The text transposition leaves `{transpose}` alone, since each is relative to the song as written, and moves
  each `abc` tune by a `%%transpose` line of its own (removed at 0). A move's `capo` moves every chord name but no tab
  fret, tabs being counted from the capo.
- **A `{key}`'s note moves with the chords whatever is written after it, which stays as it is** (`ChordProKeyNames`); a
  key left behind names the wrong one. A note the key says in any notation (`a-moll`, `Esz-dúr`, `B flat major`) is
  rewritten by a move alone, never by a change of notation, B natural as `h` before `moll` or `dur`. Only a `b-moll` or
  `b-dur` stays: it is B flat to its German writer and B in the standard notation. A key saying more than a chord name
  never votes on the notation, files holding an `H-moll` over standard chords.
  A Latin key (`Re mayor`, `Mi bemol mayor`) that reaches a move as written, as a key change does, is moved in Latin, its
  syllable accented and its accidental word kept in its language (`Ré majeur`, `Dó maior`); a file brought into the
  standard notation brings its key with its chords.
- `ChordProChords.parse` reads a name through the same walk as `isChordName`. **`Chord.id` (`C#:0.3.7.10`) is what
  player shape choices are stored under**, inside a `voicingKey` (the instrument id where it `drawsDefinitions`, else
  the tuning id); both are synced and stored, so never change either format.
- **A hidden grid's chords come last** in the song's chords (`ChordProChords.forEachName`, behind the Chords section,
  the dock's strip, numberings, and keys): drawn nowhere and played under the sections sung over it, whose chords
  already name its own, it adds only a chord they do not name and never decides the order or a spelling. The
  rewriter's walk still reads it where it stands.
