<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/backing

The backing track's arranger: a grid's heard bars played in a style, as the engine's `Accompaniment`, and the styles
Campfire ships. The arranger is pure: the caller hands it all. `BackingPlayer` plays it as a layer of the click's engine
(its rules are `ui/metronome/CLAUDE.md`'s).

- **Synthesized, never MIDI or samples**: no platform-neutral MIDI synthesizer exists (the web has none; iOS would need
  a SoundFont), and samples bring a download, a license, and a size. Every voice is pure Kotlin, seeded and
  deterministic, and what synthesis does badly (acoustic piano, bowed strings, brass, distorted guitar, a played drum
  kit) is never offered.

## The source and the mix

- **One path for every source**: a `BackingSource` is a ChordPro text, read by `backingLoopOf`: the text's plays one
  after another, then round, each in the `{time}` and the `{tempo}` in force where it is heard (a grid's at its own
  line, a sung section's at the section; 120 and 4/4 where none). Where no chord sounds anywhere a start says so; a
  loop an edit leaves without a chord stops silently, the edit showing why. A style line names the text's own style before a built-in of that id; a style of the text's own that
  `needsNewerVersion` plays the automatic one, never falling to a built-in; `none` names silence, the bars still
  passing.
- A sung play takes its section's style line, else its grid's; a grid its own, else the song's, each only where it fits
  the play's meter, else the automatic one. Guitar shapes are picked for the standard guitar.
- A source limited to one style plays only the plays heard in it, in song order (tested), the whole song where none of
  them sounds a chord; a style no section plays is heard over the plays of the section its sheet was opened for. Such a
  loop names the whole song's bar each of its bars plays, which a page of the whole song lights. The Visual pane limits
  its own session only on request, never written.
- **A tab played at its place** (every one that sounds, unless its file says `play="false"`) is a play like a grid's.
  Its notes are one track after the styles', each ringing to the next note on its string or the bar's end, swung with
  the style under it. A style line naming `none` leaves the tab alone. **Plays are read from the parsed file, never the
  page's moved tabs**: the loop and the page are handed the same reader. A tab alone loops, lighting nothing of the
  song, heard at the Tabs row's volume even with that row off, since its own play was asked for (tested).
- **An ABC tune played at its place** is a play like a grid's in its own meter, its pickup and short last bar named, its
  melody one track after the tabs'. A tempo inside it keeps its ratio to the opening one. A bar of fewer of the same beats
  is a short bar of the opening meter, so one bar of 2/4 does not change the band; any other meter plays a style of its
  own, as a section would. A bar whose tempo changes inside it plays
  at the one it lasts as long at. A tune plays its own style as a grid does; a lyric section sung over a tune plays
  its bars and melody again in the section's style, else the tune's. What plays the melody is the tune's
  (`ChordProTunes.instrumentsOf`), never a preference: it belongs to the song. The default is struck, not held: a held
  voice is lost under a band's own held chords.
- **The mixer is per device** (`UserPreferences.backingMixer`, never synced or in a file): its ids are stored, so the
  plucked strings stay on the row whose id is `guitar`. Its rows are in two sections (the owner's): the band, a style's
  instruments, and what the song writes out (Tabs, Melody: `BackingMixKind.isWrittenInSong`, tested), "Tabs" being no
  instrument; the second is left out over the Backing screen, whose draft holds neither
  (`PreferencesContext.playsSongParts`). A fader sets track levels only, arranging nothing again. Never
  on the Metronome tab, which plays no backing. The reference pitch is written through `TunerController` so it never
  races a tuner's pending write; no play-A toggle, a tuner's tone living only with a tuner. Breadcrumbs name a style's
  kind, never its name.
- **The groovebox's track mix is never in the text**: the format has no per-track level. The volumes are kept on the
  device beside the draft (`BackingDraft.keepTrackVolumes`), as its styles were left sounding; mutes and solos are for
  listening and end with the session, as a song's sheets' whole mix does. A song on its screen
  is heard without it, whatever the screen muted. An undo or a redo keeps it in step with the tracks the draft then has.

## A song's backing

- **A song is played once**: the engine ends it after its last bar, as a stop on that bar line; the groovebox's draft
  and the editor's Visual pane loop. The song plays at its pitch and overridden tempo, every later tempo scaled by the
  same ratio, as the click's.
- A section plays the song from its first bar, or moves a playing one there at the next bar line with no count-in; the
  player keeps that bar on every pattern it hands the engine, since an update from the next beat made while a move
  waits for its bar line replaces it.
- A section's style picked on the Visual pane is written at once, nothing copied (tested).
- What is heard in a sung section is matched once per song, off the main thread and kept with the song's model; only
  the styles' names are resolved where the page is drawn. A section's pickups, and the words it opens with before its
  first chord, are heard over the end of the play before it, so the page moves on as they are sung.

## A song's style sheet

- A session of its own over the song's file as the editor opens it, with a history of its own (no field, nothing
  stored; each step keeps the style edited at it, so an undo edits that style again). Opening it stops whatever plays.
  Its track mix is its own (the player's is put back as it closes), so nothing muted in the sheet reaches the Backing
  screen's or the editor's styles of the same name.
- A style created in the sheet is a copy named apart (tested). A starting point poured in keeps the style's name. A
  rename is one undo step naming the style anew wherever the song names it, refused where the name is taken, also by a
  built-in's title (tested).
- **Closing the sheet writes once** (`SongStyleWriter`, tested), launched where it outlives the sheet: nothing where the
  draft saves back as the file was, nothing where the text changed meanwhile in or next to a line the sheet changed, or
  so that the merge would name a style it does not hold or hold one twice; a change elsewhere is kept, the sheet's
  written over it.

## The draft

- **The Backing screen's state is one ChordPro text**, every write through `:libs:chordpro`, so the style it holds is
  normalized as read back. Picking a style is a copy: the style edited is replaced by the picked one wherever it plays
  (one name is one style), every other line kept. On the Backing screen a block nothing plays any longer goes (every
  style line counts as played, a later version's too).
- **A song's file keeps every style it holds** (`keepsStyles`): a section given another style never takes the one it
  played out; only Remove does (tested: every section naming it plays the song's style, the song's own leaves the song
  on the automatic style).
- **The song editor's Visual pane edits a song's whole file the same way**, every edit going into the editor's field:
  the field's history is the only one, its Save the only write. A built-in a song names alone is read as a copy and
  named alone again while unchanged, so a file is not rewritten until its styles are edited; **a style made in a song is
  always written in full**, a starting point copied included, never as a built-in's id (the Backing screen's Save as
  song still names a built-in it plays unchanged by its id).
- A time signature refits the draft's style to it and keeps the grid. A refit cuts what a shorter bar has no room for,
  so only the styles the sheet opened on are refitted; a style in its own meter is written as it is.
- **The key moves the progression**: a new `{key}` transposes grid and key together, the style untouched. The draft's key
  follows the chords edited on the Backing screen (`withKeyFollowed`, tested) unless it was named against them, as a
  song's chart may name its; a song's never does. A draft naming
  none is in the key of its grid's first chord, written on its next edit; `?` only where the grid plays no chord.
- **The style's origin** (a built-in's id, or a library style's file and the text it held) is kept beside the text, one
  per section's style; an undo or a redo puts back the origin its text had.
- **Library writes** each wait for the screen to answer their question; read only mode in effect hides every one of
  them. A rename of the style the draft plays, from that file and still of its old name, renames it in the draft too
  (one undo step), unless another style of the draft has the new name; otherwise, and after a delete, the draft keeps
  its style, whose Save is Save as new….
- **The draft is a file of its own** (`preferences/backing-draft.cho`), not in the preferences document, which every
  write would rewrite and publish whole: written once it holds still, every 10 s while it does not, and on the way out, never synced, backed up, or in
  the library; with none stored it is a built-in over `STARTING_GRID`, written nowhere. One stored that cannot be read
  is set aside (`backing-draft.cho.bad`, the last such one) and starts it the same way, saved as usual; where it cannot
  be set aside either, nothing is written for the rest of the run, so a later start may still read it.
- **An edit is a function of the current text**, never of what a screen last drew: two edits in one frame would
  otherwise both start from one text, the second dropping the first. An edit that changes nothing writes nothing.
- **One reading per text**: only the last text's is kept, which every write leaves, so drawing a text and the next
  edit's reading of it parse nothing.
- **Undo and redo**: the last 50 texts, in memory only. An edit naming the previous one's `merge` is one step with it;
  an undo or a redo ends a merge; a new edit clears what could be redone.
- **A chart taken** replaces the draft's sections, key, tempo, and meter, under the draft's song style, its styles
  kept by their lines (`BackingDraftAreas`, tested): a draft the app writes splits and joins back unchanged; one whose
  styles a hand scattered comes back with them at the top.
- **The progressions** (`files/charts/<id>.cho`, tested): nothing stores an id, so a file may change or go.

## The built-in styles

- Each is a `files/backing/<id>.cho` read like a song's own style. The id is the file name and what a
  `{x_campfire_style}` line stores: never renamed or reused.
- **A built-in is permanent once released**: a song that names it by its id alone sounds as the app's copy does. Its
  content never changes (only the shown `label` may); an improved one is a new id. `BuiltInBackingStylesTest` pins the
  released ids and a checksum of each file, and refuses a file or an `ids` entry alone.

## Pitch

- **The grid names the shapes fingered**: the caller moves the song by `BackingPitch.shapeTransposition` (a tab's frets
  left as written, moved by the whole pitch), so a guitar track's shape is the one `ui/chords` picks for that name, for
  the standard guitar whatever the player's own instrument, and every note sounds `capo` higher. `backingPitchOf` is
  `ui/playing`'s rule.
- A name only a shape explains (`G*`) is the chord of that shape's notes; one with neither is silence.
- **Roles**: `R` is the chord's lowest note, a slash chord's bass; `3 5 7` are the chord's own, over its root; `8` is
  the chord's root an octave above the one `3 5 7` are counted from, which over a slash chord is not `R`. A role the
  chord lacks is `R`, a missing seventh `8`, but over a slash bass that is none of the chord's tones (`G/F`) that bass's
  octave, the seventh heard. `2 4 6` are the chord's own where it has one, else a default by its quality (`roleNoteOf`,
  tested, the specification's table); never the root, and never the song's key. A bass plays one note, so its whole
  chord is `R`.
- **Voice leading**: every chord voice but a guitar with a shape plays the close inversion nearest the track's last one,
  the plucked ones never from a guitar shape; a guitar shape is played as fingered. Every plucked instrument strikes an
  upstroke from its highest string.

## Time

- Every position is a fraction of the bar scaled by the signature's. A style plays only over its own meter; elsewhere
  the automatic one plays, **built in code, not read from the built-in files**, so the fallback needs no resource read
  and never fails.
- **A short bar**: where most of a song's bars hold a cell to the beat, a bar of fewer cells holding a beat on
  (`| G . |` in 4/4) lasts that many beats, the engine's bar line coming with it; `| C G |` and `| G |` stay whole bars.
  Each bar is counted against its own section's meter; a tab's never counts.
- **Changes inside a bar**: a struck step takes the chord at its start and rings uncut; a held step or chord ends at
  each change it reaches, the new chord struck on the change. A bass's first note after a chord change is the new
  chord's root. A muted stroke keeps no direction, which a chuck does not let be heard.
- **Fills**: the last bar of each play heard plays its style's fills in place of the track they fill; a play of one bar
  plays none. A song played once ends on its last play's fill, as a drummer's ending.
- **Swing**: every off-beat is moved later by the swing's share of a third of the subdivision swung; an on-beat never
  moves. The subdivision is the finest the style's own played tracks strike (tested: fills and unknown instruments do
  not count), so a sixteenth grid whose every note is on an eighth still swings. Humanizing is applied after it.
- **A held chord over the bar line**: on a held voice a `~` goes on through the next bar's `~` of the same chord, across
  one bar line only, so an edit or a mute reaches it at most two bars late; never across the loop's end, past the
  engine's longest held sound (16 s), or into a section of another meter or tempo. Other voices strike every bar.
- **A hold over the bar line**: a bar opening on `-` holds on the sound reaching the end of the bar before, under the
  same limits; after a rest, across a change of meter or tempo, into or out of a fill or another style, and on the
  drums, a rest.
- **The loop** is the chart's heard bars (at most 4,096). A pattern restarts where each play starts, so the loop's bar
  is the chart's, which an edit from the next beat keeps. An unknown instrument is an empty track at level 0.
- **Humanizing** is seeded by track and tick, so the same input gives the same hits and an edit leaves the other hits as
  they were. A hit is only moved later and shortened by as much, so a held chord still ends on its change.
