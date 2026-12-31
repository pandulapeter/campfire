<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->


# :presentation — ui/playing

The values a song is played with and where each is kept.

- **The transposition wraps around the octave** (−5 to +6), when stepped and when read, so its buttons are never
  disabled.
- **How a song is played changes in the order it was asked for**: a step, a reset, or a key picked takes its turn behind
  every save, Undo, and rename under way (`saveMutex`, then the song file's), a tempo or a capo as a transposition does,
  and reads the song and its other overrides only then.
- **What is made of a song once waits for its steps** (`awaitTranspositions`, the export; Move to song file) and reads the
  overrides where they are stored (`OverrideStores.overrides`), never the screens' copy: a slow store or a write of the
  song's file can hold a step. The page only follows the stores, and never shows a transposition ahead of them: one that
  fails would leave it wrong.

### Tempo and capo overrides

- **Tempo and capo overrides mirror the transposition** (one `SongOverrides`): a song opened from a setlist reads that
  setlist's entry (left out of the file where null, so it travels through export, import, and sync), one opened from the
  library `UserPreferences` (never exported, but synced). **Neither reads the other.** A song put into a setlist starts
  from the library's three overrides, copied once into its new entry, so it keeps its key, capo, and speed; with none
  the entry stays null and follows the file. The file's values change only in the editor, Song defaults, and Move to song file.
- Effective value: entry, then override, then the file, then 120 (tempo) or none (capo, within `Song.CAPO_RANGE`). An
  override equal to the song's own counts as none. The tempo counts the bar's clicks (6/8 at 120 is six clicks a bar at
  120 a minute).
- The first `{tempo}` and `{time}` are the song's own (later ones are changes, `ui/metronome/`); for `{capo}` the first
  readable one counts, a later one flagged as a contradiction in the editor.
- A capo is per setlist entry because one set plays a song capoed and the next in another key without. **Zero is a
  value, not nothing**: a capo this setlist takes off a song whose file asks for one.
- A stepped tempo or capo is held pending and written once the stepper has held still for half a second: a setlist write
  is a sync run, and a held stepper steps every few frames. A pending value is dropped once its write landed and the
  store agrees; a reset removes the override at once and cancels a waiting write. A song file renamed ("Update file
  name") takes its pending values to the new name, written there at once, since the rename has moved the store's; a song
  deleted has them written first, for its Undo.
- Writes still waiting are made in `onCleared` on a scope of their own, awaited before the desktop process ends (a
  macOS Quit never clears the view model), and made as the app goes to the background (`onAppPaused`), as are the
  metronome settings, the text size, and the export options (`PendingWrites`).

### What sounds and what is fingered

- **Every capo keeps the shapes and raises the pitch** (unless the reader keeps the key, below), the file's `{capo}` and
  one a setlist or the device puts on alike: the file's chords are the shapes fingered above the capo played, so the
  shapes are the written chords moved by the transposition alone, and a capo change never moves a shape, a `{define}`,
  or a tab's fret.
- **What sounds** (`soundingTransposition`) is the file's chords moved by the transposition and the effective capo: the
  header's key, the cards and rows, the scales, and the diagrams' notes and degrees read it. A `{capo: 2}` file
  in Em sounds in F#m, at capo 3 in Gm; a setlist's capo 0 plays it open, two semitones lower.
- **A song's chords are named by the reader's choice** (`UserPreferences.chordNames`): `SHAPES` (default) names the
  shapes fingered above the capo, `SOUNDING` what sounds; the keyboard always sounds. `namingTransposition` moves every
  name on the page (lyrics, comments, key-change lines, the Transposition control's key, the diagrams, the chords
  the scale suggestions name, a staff's chord symbols, the chord sheet's title, the PDF); under `SHAPES` a capo renames
  none of them. The page, the PDF, and the chord shape sheet read the song twice in one function (`songReadingOf`,
  once sounding, for the diagrams and the scales), and the PDF's capo names the shapes' key after it ("Capo 2 (Em
  shapes)", which the importer still reads); the key chip names its chords' key, the subtitle the sounding one.
- **The diagrams are the shapes**: the sounding chords moved down by the effective capo; on the keyboard what sounds.
  Since a capo raises the pitch for everybody, the keyboard has the capo stepper, the key chip's capo half, the
  PDF, and Song defaults, so a pianist sees why the key moved and can set the band's capo. Where the reader keeps the
  key, all but Song defaults (the file's `{capo}`, still pitch) leave it out for the keyboard, the overrides card's
  reset included.
- **Capo keeps the key** (`capoKeepsKey`): the reverse reading, a capo changing only the fingering. The pitch counts the
  file's `{capo}` alone, so a capo a setlist or the device puts on keeps what sounds, and the shapes, `{define}`s (held
  only where a hand can), and tabs' frets move down by it instead. A reading, not a write: switching it rereads every
  song at once, the transposition stepper keeps showing only the reader's own transposition, and one setlist capo sounds
  differently on two devices that read capos differently.
- **Tabs move with the shapes**: counted from the capo they are played above, they move by the transposition alone.
- The scales read the song with the file's capo line, which says how its `{key}` is meant; the page's capo line is the
  effective one, on every instrument.

### Where the values show

- Of the overridden values, **only the time signature is written into the file** (`{time}`), and the click counts by it.
  The **Song defaults sheet** (only from About the song) edits the file's four values; empty means the default.
- **Move to song file** (the Tempo and Playing sheets, only while an override differs; never in read only mode or an import
  preview) writes what is played into the file through `SongAsPlayed.applyTo`, the export's one rewriter: the Tempo
  sheet the tempo alone (its later changes scaled), the Playing sheet the chords moved and the capo, never the tempo.
  It writes the lines the player's instrument reads (`{capo-guitar}` for a guitarist), and nothing where the file
  would not then say what played (`writtenInto`). It takes back the overrides it wrote, where the song was opened (a
  setlist's entry or the device), on the frame the text reaches the screens, with nothing timed: `SaveHolds` holds the
  transpositions and the song's own key, capo, and tempo as the file now says them until the stores and the listing
  catch up, so no frame plays the song moved twice or back. Saves and transposition steps take turns (one mutex). A
  song opened from a setlist saves too: the file is the song everywhere. A transposition of n saved is taken off every
  other place's (the library's and every setlist's, archived too, each store in one step), so each plays as it did;
  tempos and capos are absolute and stay. **A move is not atomic across devices, accepted**: one that syncs the file
  before the preferences or setlists plays those places n off until both arrive (sync has no transactions), as the
  editor's transpose-and-save always did. On the device itself it is: from the first store moved to the file written
  nothing is cancelled, and a write that fails or is refused moves every store back (a process killed in between is
  accepted, no journal). A held transposition follows the store as soon as it holds anything the save did not expect.
  No tempo is moved where a change of tempo in the body is read differently by some instrument, would leave the
  metronome's range, or would land on the new tempo: its ratio would be lost for good. The message after a save offers
  Undo, no dialog: it writes the old text back only over the text the save wrote (else it says it can no longer be
  undone) and puts back every override the save changed, a tempo or capo set since excepted.
  The dock's metronome panel has no Save: its stepper is set mid-song, and a write stays a sheet's deliberate act.
- Chords off removes key and capo, but a setlist's song keeps its key and transposition; metronome off removes tempo and time.
- Card details after the artist are fixed per list (`SongCardOptions`): key and tempo on Songs, plus the duration on
  Setlists; the key goes with the chords switch and the tempo with the metronome's, nothing written.
