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

- **One path for every source**: a `BackingSource` is a ChordPro text (the Backing screen's draft, or a song's text with
  its `BackingPitch`), read by `backingLoopOf`: the text's plays (`ChordProPlays`: each shown grid, and each lyric
  section sung over a grid that grid at its place, `times` passes of it) one after another (one where no chord sounds
  with the drums alone; nothing where no chord sounds anywhere, which a start says in the snackbar, `onNothingToPlay`,
  `Message.BackingNothingToPlay`, and a loop an edit leaves without a chord stops silently, the edit showing why), then
  round, each in its grid's `{time}` and the `{tempo}` in force where it is heard (`SongPlay.tempo`; 120 and 4/4 where
  none), reaching the engine as a span at its first bar where either changes (`BackingSectionTiming`,
  `Accompaniment.spans`), in the style the song's style line names (the text's own before a built-in of that id; else
  the automatic one, as for a style of the text's own that `needsNewerVersion`, which never falls to a built-in; `none`
  names silence, no style, the bars still passing).
- A sung play takes its section's style line, else its grid's; a grid its own, else the song's, each only where it fits
  the play's meter, else the automatic one of it (`BackingLoop.styles`, and per play `spans`, with `sung`). Guitar
  shapes as `selectShape` picks them for the standard guitar.
- A source limited to one style (`BackingSource.onlyStyle`, `OnlyStyle`: a style's name, or the automatic style's
  plays where null) plays only the plays heard in it, in song order, then round (`playsKeptFor`, tested), the whole song
  where none of them sounds a chord; a style no section plays is heard over the plays of the section its sheet was
  opened for (`OnlyStyle.over`, `StyleOver`, tested), in place of theirs. `BackingPlayer.update(text)` keeps the
  playing source's pitch, tempo, and limit. Such a loop names the whole song's bar each of its bars plays
  (`BackingLoop.songBars`, `songBarOf`, tested), which a page of the whole song lights. The song editor's Visual pane
  limits its own session only on request (`BackingSession.loopEdited`, `isEditedLooped`, tested: never written, ended by
  Remove), the loop following the style edited.
- **A tab played at its place** (every one that sounds, unless its file says `play="false"`; `BackingSource.tabs`, the page's `TabReading.player`; null plays none), or a section sung
  over, is a play like a grid's, its meter and tempo a span (`BackingLoopSpan.isTab`, `SongHeardBar.isTab`: a tab's
  environment counts apart from the grids', so every key names the kind; `isGridAtPlace` lights a grid). Its notes are
  one track after the styles' (`arrangeTabs`, round its bars when sung over, `BackingLoop.tabTrack`, the mixer's Tabs
  row): each at its moment, ringing to the next note on its string or the bar's end, legato softer, swung with the
  style under it, on its system's instrument (`tabVoiceOf`). The band plays its named chords in its own style where
  that fits, else the song's, as under a tune; a style line naming `none` leaves the tab alone. `songBackingPlaysOf` reads the tabs from the parsed
  file, as the loop does, never the page's moved ones: both are handed the same reader, the song editor's too
  (`BackingSession.tabs`, for its loop, lane, text playhead, and style sheet). A tab alone loops
  (`BackingSource.onlyTab`, `SongBackingPlayback.playTab`, `BackingSession.playTab`; its bars `heardOfTab`), lighting
  nothing of the song; a song with nothing else to play keeps a backing of no heard bars for it, which the dock offers
  no play for. Breadcrumbs: a tab started, alone or in the song, with its readable and unreadable bar counts.
- **An ABC tune played at its place** (`BackingSource.tunes`, `playableTuneOf` over abc2svg's performance) is a play like
  a grid's in its own meter (`BackingLoopSpan.isTune`), its pickup and short last bar named (`GridPlayedBar.beats`,
  `Accompaniment.pickupBars`), its melody one track on `TONE` after the tabs' (`arrangeTunes`, `BackingLoop.melodyTrack`),
  on the mixer's Melody row at `MELODY_LEVEL`. Song details hears a page's tunes once (`rememberPlayableTunes`, at their
  key change; the loop moves notes and chords to the song's pitch) and hands the one map to its plays and its loop; the
  song editor's session hears its settled draft's the same way (`BackingSession.tunes`, for its loop, lane, text
  playhead, and style sheet), a tune's style picked there written into its block (`BackingSession.pickForTune`,
  `SongStyleTarget.tune`). A tune's heading plays the song from it (`BackingPlace.Tune`, named by its
  text or any piece the page draws, offsets moved by the piece's start, `SongGridBacking.tuneWritten`). A tune plays its own style (its block's style line, `ChordProTunes.stylesOf`,
  `SongBackingPlays.tuneStyles`) as a grid does: where it fits its meter, else the song's, else the automatic one. A
  lyric section sung over a tune (`grid/`'s rule) plays its bars and melody again in the section's style, else the
  tune's, its chords lit as over a grid (`SungStyle.isTune`, `SungPlayKey.isTune`).
- **The mixer is per device** (`UserPreferences.backingMixer`, never synced or in a file): a volume and a mute per
  `BackingMixKind`, whose ids are stored; the plucked strings are on the row whose id is still `guitar`, a tab's notes on
  `tab`. A fader sets track levels only, arranging nothing again. Drawn by `BackingSection` on the Preferences' Backing
  page, its own Settings tab and the sheet page the Backing screen opens on, never on the Metronome tab, which plays no
  backing: the count-in (`UserPreferences.backingCountInBars`, per device: Off, 1 bar, or 2 bars), the reference pitch
  (the tuner's own, written through `TunerController` so it never races a tuner's pending write; no play-A toggle, a
  tuner's tone living only with a tuner), then a switch per kind over its volume, folding away while the kind is off.
  The breadcrumbs name the style's kind, never its name.
- **The groovebox's track mix is the session's** (`BackingTrackMixes`, a `BackingTrackMix` per style name, in
  `BackingPlayer`), never written: the format has no per-track level. It multiplies the mixer's, spares the automatic
  style; a song on its screen is heard without it (`BackingPlayer.start`'s `isTrackMixed`), whatever the screen muted.
  An undo or a redo keeps it in step with the tracks the draft then has (`BackingTrackMixes.alignedTo`, through
  `MetronomeController.undoBacking`, or the song editor's field followed, `BackingSession.follow`): another style clears
  it, a track put back or taken out moves the places after it.

- **A song's backing on its screen** (`SongBackingPlayback`, the controller's): one song at a time by file name, its
  text at the song's pitch and per-device tempo (`sourceOf`, `BackingSource.tempo`: every later tempo scaled by the same
  ratio, `ui/playing`'s `withTempo`, as the click's), updated from the next beat, let go of however the player stops.
  **A song is played once** (`BackingPlayer.start`'s `isPlayedOnce`, kept on every pattern as `startBar` is): the engine
  ends it after its last bar and the player ends with it (`Backing ended by itself`), as a stop on that bar line; the
  groovebox's draft and the editor's Backing pane loop.
- A section plays the song from its first bar (`BackingPlayer.start`'s `startBar`, the engine's
  `Accompaniment.startBar`), or moves a playing one there at the next bar line (`moveTo`, an update from the next bar
  with no count-in); the player keeps that bar on every pattern it hands the engine, since an update from the next beat
  made while a move waits for its bar line replaces it. The section pressed is `pending` until its first bar is heard.
- `songGridBackingOf` names each grid's and sung section's style (`styleOfSung`) and finds the loop's bar among the
  drawn ones (`SongHeardBar.sung`: a grid lights only where `sung` is null; `firstBarOf` counts a grid's own place,
  `firstBarOfSung` a sung section's); a section's style picked on the song editor's Visual pane, among the song's own
  (`songStylesOf`, `songsStyleOf`), is named on it and written at once, nothing copied (`withSectionStyle`,
  `withSungStyle`, tested). A chip names a grid's `environments` or a sung section (`SongBackingSection.sung`,
  `songSectionPlayStateOf`), and its pill how far it has played (`songSectionProgressOf`: a grid section's bars at their
  own places, a sung section's of its own play, `SongHeardBar.occurrence`, a chorus and each recall apart).
- What is heard in a sung section (`SongSungLines.heardAt`: its line, its chord by the beat, which play of it, and the
  words sung to the chord, `SungWords`: from it to the next chord heard, a line's words before its first chord the
  chord's before) is matched once per song (`SongGridBacking.sungLines`, `ChordProSungBars`), with the rest the
  built-ins have no say in (`SongBackingPlays`), which song details builds with the song's model, off the main thread
  and kept with it; only the styles' names are resolved where the page is drawn. A section's pickups are heard over the
  end of the play before it (`SungPickupsHeard`, keyed by that play's `SungPlayKey`): `heardAt` names the next section
  there, so the page moves on as they are sung. The words a section opens with before its first chord (`Oh, [G]give`)
  are heard there too (`SungLeadInHeard`, `leadInWordsOf`; no chord lit): over that play's turnaround, a chord struck
  after its last bar's downbeat, else the second half of that bar. The play mark (`BackingPlayMark`, `backingPlayStateOf`) shows the wait
  for the first beat and the count-in, on both screens.

- **A song's style sheet** (the song editor's, `SongStyleEditing`; opening it stops whatever plays): a
  `BackingSession` of its own over the song's file as the editor opens it (`openedTextOf`, built-ins named by id read as
  copies, `builtInCopiesOf`: named apart where the song holds a style of the built-in's name), with a history of its
  own (no field, nothing stored; each step keeps the style edited at it, `BackingDraft.editedStyle`, so an undo or a
  redo edits that style again, a renamed one's mix following it, `BackingTrackMixes.followingRename`), built in
  composition and opened by an effect (`start`) editing the style of the section it was opened for. The session builds
  its sources (`sourceOf`): the song's pitch and per-device tempo (`SongBackingPlayback.sourceOf`), looping, with a
  track mix of its own (the player's is held as it opens and put back as it closes, so that nothing muted in the sheet
  reaches the Backing screen's or the editor's styles of the same name), limited to the style edited (`OnlyStyle`, by
  the name `styleNamed` gives it), so `BackingSession.edit` moves a playing loop to another style's plays from the
  next beat, and a pick renames the style edited before the text is heard.
- A style created in the sheet (`create`, from a `StyleStart`) is a copy named apart (`numberedStyleName`, tested),
  given the section it was opened for (`SongStyleTarget`), or the song where it plays the automatic style, or, made for
  a song that has one, held by it and played nowhere (`BackingSession.pickHeld`); a starting point poured in
  (`BackingSession.pour`, shared with the song editor's style pill; From scratch a blank one) keeps the style's name
  ("Main style" where the song played the automatic style). A
  rename (`rename`, `BackingSession.rename`, `BackingDraft.renamed`) is one undo step naming the style anew wherever
  the song names it (`withStyleRenamed`, refused where `isStyleNameFree` says no, also to a built-in's title a row is
  shown under, tested), its origin, session mix, and loop limit moved with it.
- Closing the sheet stops its loop and writes once (`SongStyleWriter.writeEdited`, the editor's field,
  `songStyleWriteOf`, tested), launched where it outlives the sheet (`SongStyleWriter.launch`): nothing where the
  draft is as it opened or saves back as the file was (`savedTextOf`: in full, but the built-ins the file named by id,
  unchanged, by their id again), nothing (`songStyleOutcomeOf`, tested) where the text changed meanwhile in or next to
  a line the sheet changed (`linesMerged`, tested), or so that the merge would name a style it does not hold or hold
  one twice (`isMergeSound`), or is gone; a change elsewhere is kept, the sheet's written over it.

## The draft

- **The Backing screen's state is one ChordPro text** (`BackingDraftText`): `{key}`, `{tempo}`, `{time}`, its sections
  (labelled grids, played one after another by `backingLoopOf`, each in its own tempo and meter), and a style of its own
  (its style line naming its block), every write through `:libs:chordpro` (`withStyle`, `withStyleName`,
  `withoutStyle`, `ChordProMetadataFields`), so the style it holds is normalized as read back. Picking a style is a
  copy: the style edited (the song's, or a section's, `BackingSession.editedStyle`) is replaced by the picked one
  wherever it plays (`withStyleReplaced`; one name is one style), every other line kept. A section's style is a copy
  written beside the song's (`withSectionStyle`, a sung one's `withSungSectionStyle`). On the Backing screen a block
  nothing plays any longer goes (`withoutUnusedStyle`, `withoutStylesLeft` after a chart edit; every style line
  counts as played, a later version's too, `BackingDraftReading.referencedStyles`). **A song's file keeps every style
  it holds** (`keepsStyles`: the song editor's session and lanes, its style sheet and at-once picks,
  `SongBackingText.withSectionStyle`): a section given another style never takes the one it played out; only Remove
  does (`BackingSession.remove`, `withStyleRemoved`, tested: the block goes, every section naming it plays the song's
  style, the song's own leaves the song on the automatic style). Its styles are read with `heldStyles`, played or
  not.
- **The song editor's Backing pane edits a song's whole file the same way**, a `BackingSession` and a draft of its own
  (no `{key}` written) whose every edit goes into the editor's field (`BackingDraftField`): the field's history is the
  only one, its Save the only write, its draft what a second start keeps, and the draft follows the field
  (`BackingDraft.follow`). A built-in a song or section names alone is read as a copy and named alone again while
  unchanged (`SongBackingText.savedTextOf`, given the copies the file opened with, `builtInCopiesOf`), so a file is not
  rewritten until its styles are edited; **a style made in a song is always written in full**, a starting point copied
  included, never as a built-in's id (the song editor's Save and its style sheet alike; the Backing screen's Save as
  song still names a built-in it plays unchanged by its id, `asSong`). Its tempo is the song's `{tempo}`, written like
  any other edit.
- A time signature rewrites `{time}` and refits the draft's style to it (`BackingStyle.refitted`); the grid is kept. A
  refit cuts what a shorter bar has no room for, so `withTimeSignature` takes the styles to refit (`from`, every style
  of the draft): the screen passes those its sheet opened on, and a style in its own meter is written as it is.
- **The key moves the progression**: a new `{key}` transposes the text as the editor's stepper does, grid and key
  together, the style untouched. A draft naming none is in the key of its grid's first chord, written as `{key}` on its
  next edit (`withKeyNamed`); `?` only where the grid plays no chord.
- **The style's origin** (`BackingDraft.origin`, a `StyleOrigin`: a built-in's id, or a library style's file name and
  the text its file held) is kept beside the text, written with it, and one per section's style (`styleOrigins`,
  `originOf`, let go of with the style): set by a style picked (`pick`) or started over (`starting`), cleared by a new
  style (`BackingDraftText.withNewStyle`, a style of no track in the grid's meter, which plays silence), and set by a
  save (`saved`, no undo step); an undo or a redo puts back the origin its text had.
- **The styles** (`BackingStyles`, the view model's): the picker's choices (`styleChoicesOf`, pure and tested), the
  `*` (`isStyleEdited`), where Save writes (`saveTargetOf`), and every save, each a library write through
  `launchLibraryChange` whose question waits in `saving` (`StyleSaving`) for the screen to answer; and a library
  style's rename and delete (`rename`, `delete`, `isLibraryNameFree`); `isLibraryReadOnly`, read only mode in effect,
  hides every one of these writes wherever it is offered. A rename of the style the draft's song or a section plays,
  from that file and still of its old name, renames it in the draft too (`BackingSession.rename`, one undo step, its
  tracks and their unsaved edits untouched, the origin moved to the renamed file), unless another style of the draft
  has the new name; otherwise, and after a delete, the draft keeps its style, whose Save is Save as new….
- `BackingDraft` keeps it in a file of its own (`preferences/backing-draft.cho`, `SaveBackingDraftUseCase`), not in the
  preferences document, which every write would rewrite and publish whole: written once it holds still and on the way
  out (`PendingWrites.write`), never synced, backed up, or in the library; with none stored it is the first readable
  built-in of 4/4 over `STARTING_GRID` at 120, written nowhere.
- **An edit is a function of the current text** (`BackingDraft.update`), read from the draft's latest, never from what a
  screen last drew: two edits in one frame would otherwise both start from one text, the second dropping the first. An
  edit that changes nothing writes nothing.
- **One reading per text** (`BackingDraftReading`: one parse, the style, tempo, meter, and key worked out from it as
  first asked): `BackingDraft.readingOf` keeps the last text's, which every write leaves, so the screen drawing a text
  and the next edit's reading of it parse nothing. Only the last text's is kept, and composition may call it.
- **Undo and redo** (`BackingDraft.undo` / `redo`): the last 50 texts before an edit, in memory only (they survive the
  tabs, not a restart). An edit naming the previous one's `merge` is one step with it: the tempo's steps, taps, and
  typed values, the key's steps, and the picks of one opening of the time signature sheet. An undo or a redo ends a
  merge; a new edit clears what could be redone.
- **Typing** (`BackingDraft.type`, the Text side): the draft and its file at once, but `settled`, the text the readers
  and the player take, only once typing rests (`TYPING_REST_MILLIS`), so a chord half typed is never heard. A run of
  typing up to its rest is one undo step; any other edit, an undo, or a redo settles the draft at once.
- **The Text view's two areas** (`BackingDraftAreas`, tested): `split` puts every style and track line (and the blank
  lines between two of them) in the style's, every other line in the chart's, with a line mapping for the playhead and
  the problems (`rangeIn`) and back for the Shortcuts rows' caret (`offsetInDraft`); `join` writes the style's lines
  into the chart where `:libs:chordpro` writes a new style (`newStyleLineIndexIn`). A draft the app writes splits and
  joins back unchanged; one whose styles a hand scattered comes back with them at the top on its next typing.
- **A chart taken** (`withChart`, `BackingStyles.takeChart`, offered by `chartPresets` and `chartSongs`,
  `chartSongsOf`, cut by `chartWithSectionsOf`, tested): the sections picked of the chart (a song's as the scan copied
  it, `Song.backingChart`, `ChordProChartCopy`; every other taken out by `withSectionRemoved`, from the last back, each
  kept one at the timing it had) in place of the draft's, its key, tempo, and meter with them, under the draft's song
  style and its blocks, through `withoutStylesLeft`; a section's style edited that went leaves the song's edited.
- **The progressions** (`BuiltInCharts`, `files/charts/<id>.cho`, tested): a `{title}` (shown as written, as a built-in
  style's label), a `{key}` of C or Am, a `{tempo}`, a `{time}`, and one unlabelled grid; nothing stores an id, so a
  file may change or go. Taken in the draft's tonic (`chartSongInKeyOf`).

## The built-in styles

- `BuiltInBackingStyles` lists the shipped styles in the picker's order, each a `files/backing/<id>.cho` read like a
  song's own style. The id is the file name and what a `{x_campfire_style}` line stores: never renamed or reused.
- **A built-in is permanent once released**: a song that names it by its id alone (one written so before, or saved as a
  song from the Backing screen) sounds as the app's copy does. Its content never changes (only the shown `label` may);
  an improved one is a new id. `BuiltInBackingStylesTest` pins the released ids and a checksum of each file.
- Adding a built-in means a file plus an entry in `ids` (and in the test's released lists once it ships);
  `BuiltInBackingStylesTest` refuses either alone.

## Pitch

- **The grid names the shapes fingered**: the caller moves the song by `BackingPitch.shapeTransposition` before
  `ChordProPlays.playsOf` (a tab's frets left as written, moved by the whole pitch as arranged), so a guitar track's
  shape is the one `ui/chords` picks for that name (`{define}`, the player's pick, the app's first, for the standard
  guitar whatever the player's own instrument), and every note sounds `capo` higher. `backingPitchOf` is
  `ui/playing`'s rule: a capo raises the pitch, unless Capo keeps the key, when a capo put on moves the shapes down
  instead and only the file's `{capo}` counts.
- A name only a shape explains (`G*`) is the chord of that shape's notes; one with neither is silence.
- **Roles**: `R` is the chord's lowest note, a slash chord's bass; `3 5 7` are the chord's own, over its root; `8` is
  the chord's root an octave above the one `3 5 7` are counted from, which over a slash chord is not `R`. A role the
  chord lacks is `R`, a missing seventh `8`, but over a slash bass that is none of the chord's tones (`G/F`) that bass's
  octave, the seventh heard. `2 4 6` are the chord's own where it has one (a `9`'s ninth, a `sus4`'s fourth, a `6`'s
  sixth), else a default by its quality (`roleNoteOf`, tested, the specification's table): the major second, the perfect
  fourth, and the major sixth, but a minor chord's sixth is the minor one and a diminished chord's second and sixth the
  minor ones; never the root, and never the song's key. A bass plays one note, so its whole chord (`x`, `~`, `strum`) is
  `R`. Registers: a bass's root from E1, a guitar's roles from E2, a banjo's from D3, a mandolin's from G3, a ukulele's
  from C4, a pad's, the keys', an organ's, a vibraphone's, and a marimba's from C3.
- **Voice leading**: a pad's, the keys', an organ's, a vibraphone's, a marimba's, a ukulele's, a mandolin's, and a
  banjo's chord, and a guitar's with no shape, is the close inversion nearest the track's last one (the root position
  first), the three plucked ones from their own lowest notes and never from a guitar shape; a guitar shape is played as
  fingered. Every plucked instrument strikes an upstroke from its highest string, and a mandolin each note on a unison
  pair (`partners`).

## Time

- Every position is a fraction of the bar scaled by the signature's (`beats` × `TICKS_PER_BEAT`): a step's share of its
  pattern bar, `chordSpans`, `strokeSpans`, each bar in its section's meter and tempo (`BackingTiming`). A style plays
  only over its own meter; `arrangeBacking` returns null where a section playing it is in another, and `playedStyleOf`
  gives the automatic one: a waltz in 3/4 and 6/8, else a guitar on `strum`, which is the grid's strum row and a plain
  strum (down on every beat) in a bar without one. The automatic style is built in code, not read from the built-in
  files, so the fallback needs no resource read and never fails.
- **A short bar** (`shortBarsOf`): where most of a song's bars hold as many cells as their meter has beats (a chart
  counted a cell to the beat), a bar of fewer cells holding a beat on (`| G . |` in 4/4) lasts that many beats, the
  pattern laid over a whole bar and cut at its end, and the engine's bar line comes with it (`Accompaniment.shortBars`);
  `| C G |` and `| G |` stay whole bars. Each bar is counted against its own section's meter; a tab's never counts.
- **Changes inside a bar**: a struck step takes the chord at its start and rings its step uncut; a step held on (`-`,
  from the bar before too) and a held chord (`~`, over rests to the next sounding step) end at each change they reach,
  the new chord struck on the change. A bass's first note on or after a chord change, inside a bar or at its bar line
  (the bar opening on another chord than the loop's bar before it ends on), is the new chord's root. A muted stroke is a
  soft 40 ms chuck, an upstroke softer than a downstroke, whether the strum row's or a step's (`u`, `m`); an accent
  louder (a step's `X`, a stroke's `+`). A strum row's arpeggio (`da`, `ua`) rolls its strings one by one, a hit each,
  60 ms apart or closer to fit half the stroke (`BackingTiming.hitsOf`); a staccato stroke (`ds`) is damped at half its
  length, by 120 ms at most; a muted one keeps no direction, which a chuck does not let be heard.
- **Fills** (`fillBarsOf`, `isHeardIn`): the last bar of each play heard (before another section or style, or the
  loop's wrap) plays its style's fills, each its first bar, in place of the track it fills; the other tracks play on. A
  play of one bar plays none. A song played once ends on its last play's fill, as a drummer's ending. The UI reads which
  loop bars play them from `BackingLoop.fillBars`, so that the playhead lights a fill where it is heard.
- **Swing** (`BackingSwing`, `canSwing`): where a beat of the style's resolution holds an even number of steps, every
  off-beat (a sound's start and its end) is moved later by the swing's share of a third of the subdivision swung, the
  triplet's; an on-beat never moves. The subdivision is the finest the style's own played tracks strike
  (`swungStepsOf`, tested: fills and tracks of an unknown instrument do not count): the step, or the eighths of a
  sixteenth grid whose every note is on an eighth, which would otherwise swing nothing. Each pair of it is warped
  (`BackingSwing`), so a finer note moves in proportion. Humanizing is applied after it.
- **A held chord over the bar line** (`heldOverBarLines`): on a held voice (a pad, an organ), a `~` reaching its bar's
  end goes on through the next bar's `~` of the same chord, across one bar line only, so an edit or a mute reaches it at
  most two bars late (the engine leaves a ringing hit to finish); never across the loop's end, nor past the engine's
  longest held sound (16 s), nor into a section of another meter or tempo, the next bar then striking it again. A
  guitar's, a bass's, the keys', or a mallet's `~` is struck every bar.
- **A hold over the bar line** (`tiedOverBarLines`, `stepSoundsOf`'s `tie`): a step track's bar opening on `-` holds on
  the sound reaching the end of the bar the track played before (the loop's last before its first), longer over the same
  chord, struck again on the bar line over another (a bass's root, the change then answered); after a rest, across a
  change of meter or tempo, into or out of a fill or another style, and on the drums, a rest. A held voice keeps
  `heldOverBarLines`' limits (one bar line, 16 s), the next bar then striking it again. A loop with no bar opening on
  `-` is read bar by bar.
- **The loop** is the chart's heard bars, every play's `SongPlay.bars` in order (its first 4,096 at most, as
  `songGridBackingOf`'s `heard`). A pattern restarts where each play starts and runs on through its passes; a section of
  fewer heard bars than the pattern plays its first bars, the loop's wrap (the groovebox's) being a section's start like
  any other. So the loop's bar is the chart's, which an edit from the next beat keeps (an edit before the bar heard
  moves it by as many bars). Each style track is one engine track in its order; an unknown instrument is an empty one at
  level 0.
- **Humanizing** is seeded by track and tick, so the same input gives the same hits and an edit leaves the other hits as
  they were. A hit is only moved later (drums at most 4 ms, the rest 10 ms, never past a quarter of its length or the
  loop's end) and shortened by as much, so a held chord still ends on its change.
