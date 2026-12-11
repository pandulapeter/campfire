<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/screens/songDetails

The song details screen. The song is drawn by `ui/songView/`, starting at its first line; how it is played is the app bar's
key chip (key, transposition, capo) and the dock under it, or beside it in a wide window (its chords, its scale
suggestions, its tempo chip), `dock/`; pedal stepping is in `stepping/`, the
self-scrolling column in `autoScroll/`. Read only mode is in `presentation/CLAUDE.md`.

The guarantee most of this file serves: **every line of a song can be reached with Up and Down alone** (a page turner
pedal), at any text size on any screen. `LayoutBudget` is its only exception.

## The songs it pages through

- Before the library is read, only a destination whose songs are all present resolves, so a restored setlist pager
  never restores its page index onto the wrong song over a partial batch. Once every song it names is gone from a read
  library, the screen closes itself.
- The pager bar runs as wide as the screen under the dock's rows and its side panel alike (`SetlistPagerBar`), on their
  surface and read with them, rounding the surface's top where nothing stands above it, and holding the dock's controls
  where the dock hands them over (`dock/CLAUDE.md`); it numbers by place in the setlist, missing entries included; pages
  are only the songs that exist.
- **In a setlist a step leaves a song's end only on the next press** (`NextSongConfirmation`), unless the Preferences'
  Confirm the next song is off (`ui/preferences`): the first turns the pager
  bar to name the next song (selecting it goes on too); going back, scrolling up, or another song forgets it. A press
  while the step reaching the end still moves is not that first one. The bar's buttons, swipes, and Shift + an arrow do
  not ask. A song scrolling by itself plays on into the next one, unless Keep scrolling through the setlist is off
  (`autoScroll/`).
- The first page's text and its neighbours' are read ahead as the screen is pushed, so a song read before opens with its
  lyrics in the first frame and its model is built before the transition moves, not during it; a song opened before
  takes its model from the view model's `songLyricsModels` instead. A neighbour's model, and the open page's searched shapes,
  wait for the push and the pager to settle before they are laid out.

## The import preview

- **Nothing from outside is written before Import.** Entries are drawn from their text under page names no library file
  can have, one set per review, whose inferred keys are forgotten once the review is over. Read only as performance
  mode is, with no song actions, About the song, cover, metronome, or tuner; folds kept in memory (none in performance
  mode); no override written. Chord diagrams open their sheets, whose pick is a device preference. Never restored,
  addressed as `/import`. Without the review it was opened over the screen closes itself, except while the report is
  `Importing`. Its pages show the pictures the review's songs bring (in memory, or read whole from the staging folder for a
  staged one) ahead of the library's (`ImportPreviewState.images`), and never offer Add image.
- **Marked plainly**: a card floating over the dock's rows under the song, on no surface of the dock's, beside the side panel too, never
  in it (at most 720dp wide, `dock/`), says the song is not
  in the library yet and, for a taken name, that it is. Its buttons sit beside the message where that keeps 140dp, else under it; the pages'
  bottom padding clears a card under them (pedal rule), measured in the same pass as the pages so the lyrics are never flowed
  twice as the screen opens. **Import**, or for a taken name **Import as a copy** and **Replace** (confirmed), Replace
  first for a shared link imported here before; side by side where they fit. Ctrl / Cmd + S presses the primary one
  unless it is Replace.
- **In a short window** the card is one line and its buttons; over the review the page's tick and Keep both / Replace go
  into a dropdown behind a choices button, and the line names them.
- **One song** stands in for the import screen. Once written, it waits for the text and the lookup, then is rewritten
  in place into the song's screen (same `id`, page kept), with a message. A failed write puts it back. A batch joining
  it turns it into the import screen's review.
- **Over the review** each page shows its own tick and Keep both / Replace, bound to the row's choices, an unticked one's
  title saying it is left out (both titles laid out, so a tick moves no box); the button is the review's **Import N
  files**, which returns to the import screen, as a joining batch does; one opened while that batch is read appends its
  pages.

## The app bar

- Steppers are shorter than Material buttons and lower `LocalMinimumInteractiveComponentSize` to match (touch still
  gets 48dp).
- **The subtitle names the sounding key** (transposition and capo played applied), whatever the chords are named by,
  in the key chip's words ("Key of F#m", since it shows only beside a chip naming another key), with the semitones the
  song is moved by after it ("Key of F#m (+1)": they move what sounds, so they follow the sounding key and leave the
  chip while it names the shapes, `KeyChipText.transpositionInSubtitle`), after a 16dp dot (the cards' 24dp would grow the bar and shrink the lyrics' room). Worked out for the song its
  crossfaded content was composed for, since a page change draws two. Chords off, a song without chords, and a file
  naming no key whose chords make none clear drop the key, as does the key chip naming the same one (never where they
  differ: the chip names the transposition stepper's key, with a capo the shapes', the subtitle the sounding one). No tempo (the dock
  says it) and no duration.
- **A file with no `{key}` is named by the key its chords are in** (`inferredKeyOf`), shown and moved as a written key
  is everywhere (bar, key chip, Transposition control, numbering, the dock's chords and scales, chord shape
  sheet, editor preview, PDF). It is worked out off the main thread as the text is read, before handing it on, and kept by
  file name for the view model's life: a song reopened names it on its first frame; one never read gets it with its
  lyrics, crossfading in. The list cards never parse a file, so they name only a written key.
- **The title opens the About the song sheet on every tap**, a chevron after it wherever the sheet is offered (never in
  an import preview), a warning in its place while an attachment is missing (not in read only mode). The touch target is all the bar's free space but reports only the title's room. No ripple: a
  press dims the title, cover, and chevron (`appBarTitleTouchTarget`, `ui/components/appBar`, the editor's too). **Back to the top** is Home's and a long press on the step back button's
  wherever there is song above (no tooltip on that press), never a menu entry; each leaves a `Back to the top:`
  breadcrumb naming it.
- **The key chip is always the bar's** (`AppBarKeyChip`, `KeyChip`, `keyChipTextOf`) wherever the chords are on, an
  import preview's too, first among the actions, before the setlists' star or the read only mark and the overflow
  button. Small muted words name the key, before or after it as the language orders them (`song_details_dock_key_short`, "Key
  of %1$s", "Ton. %1$s" where a language's word is long, read by `keyLabelOf`; a key alone read as a letter in a box; a
  song with no key whose chip opens the sheet reads the full word alone where it has no capo, else the capo alone, and one named by its semitones the full word
  before them, "Key +2", never "Key of +2", `KeyChipText.keyLine`), **the shapes' words
  where the key names the shapes above a capo** ("Em shapes", "Em-Griffe", `KeyChipText.namesShapes`,
  `song_details_dock_shapes_short`: the subtitle then names the sounding key, and two keys both called the key left the
  reader guessing; each word crossfades on its own as a capo comes or goes), then what the transposition stepper names in the chords' colour (the shapes' under `SHAPES`,
  the inferred key for a file naming none), a moved song's semitones muted, smaller, and in parentheses after the words
  where it names the key, never the shapes ("Key of G# (+1)": bare, "+1" read as one up from G#; not in read only mode), the label and the semitones centred on the key
  rather than on its baseline (there the small label read as its subscript), and **a capo other than zero always**, on a
  smaller second line in a short form, over the shapes' line (read first, as a chord chart's heading), under a key's
  (`song_details_capo_short`, "Kapo 2" where a language's word is long); a screen reader hears all of it in full, as one
  description. Outlined with no fill (`DockControlPill`,
  `ControlPillFrame.OUTLINED`: filled, it read as a section header), a rounded rectangle (12 dp corners) so the round
  ends of a pill never cut its second line, as tall as a stepper. It opens the Playing sheet (nothing in read only mode,
  whose overrides it would write, so there its outline fades away and it reads as text beside the title), is left out
  with neither key nor capo, follows the page the pager is on or heading for, crossfading and resizing as the subtitle
  does (a setlist's songs, a key change), and comes and goes fading and growing with the chords switch. Its room is
  taken first and by a constant (`KEY_CHIP_ROOM`, 80 dp and a 4 dp gap from the title), since the bar decides for every
  page at once: as much as leaves a 360 dp bar the title's 132 dp beside the star, which "Key of Am" fits
  (`AppBarKeyChipTest`); a wider chip (a moved key, a language's long word for "Key") takes the rest from the title.
  `App bar: key chip` breadcrumb.
- **The text size stepper is always the menu's**, its last row (the menu staying open while pressed; a pinch and the
  zoom keys reach it too). **The tuner is the dock's instrument card's** with the Dock's Tuner switch on (`dock/`), else
  a menu entry (`tunerAction`, `Menu: tuner`), the menu's too wherever the card is not shown (the diagrams
  and the Dock's Tuner both off, chords off), so it is offered once (`SongDetailsTools.isTunerInMenu`); with the Tuner feature on only, never
  an import preview's. The Playing and Tempo sheets have no tuner (U still opens it over them). As the bar narrows Choose
  setlists goes into the menu, then the cover, each while the title keeps 132dp. Performance mode: the read only mark
  (`ReadOnlyMark`, a lock opening the Preferences, so a mode switched on by accident is noticed and undone here) always
  before the overflow button, no Choose setlists. An import preview has read only mode's menu and never the mark, the
  mode or not: only Import makes it editable, and the mark comes with its song's screen. **The overflow button is always
  the bar's last.**
- Both menus (read only mode's too) hold About the song (never in a preview), and Preferences (the sheet with every page,
  opening on Song, the read only mark's on General; written at once, so the song changes behind it), never let out as
  buttons. Their head is in one order (`songMenuItems`): Choose setlists where the bar has no room for its star, then
  Preferences, the tuner where the menu has it, and About the song. Edit song file is the one way into the editor from
  it, opening on Text or Visual, whichever was last picked (`ui/screens/songEditor`); no entry of its own for the backing
  (the Tempo sheet's offer is the one way in for a song with no chart, `dialogs/playing`).

## The questions asked once over a song

- First the layout (`autoScroll/`), then the chord names: the first time a song with chords is opened or paged to with a
  capo on, or its capo stepped while read (to none included; asked once the stepper has rested 1.5 s, so a capo stepped
  through to the third fret is not asked about at the first). Not where the answer changes nothing (chords off, the
  keyboard) or the reader is playing (read only mode's performance mode; an archived setlist's song still asks), never
  in an import preview or the editor. It waits for the layout question, the song's text, and nothing over the screen.
- Of its three cards (shapes, sounding, keeping the key), the first two end in the song's first four chords named their
  way, as the page would; a capo just stepped to none is exemplified by the one it was stepped from, so the two never
  read alike.
- Both are a `ConfirmedQuestionSheet`: a pick written at once, the title wrapped rather than cut, the Preferences hint
  under the choices, Confirm pinned under them, and no close button, swipe, or scrim, so a stray tap never puts them
  away. Only Confirm (or a pick in Preferences) marks them answered; one put away without it asks again the next time
  it matters (the layout over the next song screen, the chord names over the next song: once per song, or uncovering
  the screen would ask again at once).

## A song's backing

With Backing tracks on, never in an import preview (`RememberSongBackingControls.kt`, over `:presentation:song-view`'s
`ui/songBacking`, which the song editor's Preview and Visual pane share): each page's grids, and its lyric sections
sung over one, play the song's backing and pick their sections' grooves (`ui/songView`, `ui/backing`); the pager resting on another song stops it. A
section's groove chip opens the song's grooves, below; read only mode only plays.

- **A section's play chip plays the song from there** (`SongBackingSection`, its first bar `firstBarOf`/`firstBarOfSung`):
  the count-in, then that section and the rest of the song, played once: after its last bar the backing stops by itself,
  as a stop on that bar line would (chips back to play, the page left where it was, scrolling by itself given back),
  never round to its start. Pressed while
  the song plays, another section's chip moves it there at the next bar line, with no count-in (the player is in time);
  only the chip of the section heard shows stop, the one pressed the wait until its first bar is heard
  (`songSectionPlayStateOf`, tested).
- **The page follows the line heard** (`BackingFollowEffect`; a grid line or a sung one, found by `SongRows.pieceOf`;
  a sung section whose chords do not match its grid's is followed from its first line): only once
  it is out of view, as `backingFollowTargetOf` decides (tested): in pages the page turns to the stop holding it (or, in
  a stop taller than the screen, to the line under the top fade), in one column the line is kept between the top fade and
  three quarters down, brought a third of the way down when it leaves; each move animated as a pedal's step is.
  A new layout under the line still heard (another text size) is followed the same way, once the reader's place is kept.
- **The reader always wins** (`BackingFollow`, tested): a drag, a fling, a wheel, a pedal or a key's step while a section
  is heard suspends following, so the next section can be read ahead or a fold opened, until the backing is heard in
  another section, which it goes back to. Scroll events are only observed (`isScrollInProgress`), never taken; the
  following's own move and a new layout being followed do not count, nor a move before any bar is heard (the count-in).
  Breadcrumbs: `Backing follow: suspended by the reader`, `… resumed in another section`.
- **No scrolling by itself while a backing plays** (`autoScroll/`): following is the backing's.

### The song's grooves

The song's file is where its grooves live, and the sheets say so by what they offer, not by a line of text. **In a song's
context a groove is the song's own and what the picker's tabs list are starting points**: no sheet here calls one a
style or a groove of the library. The sheets are `ui/songBacking`'s (`SongGrooveSheets`), written into the file here
(`SongDetailsGrooveSheets`) and into the field in the song editor, which opens the same ones.

- **A groove chip opens this song's grooves** (`SongGroovesHost`, rows by `songGrooveRowsOf`, tested): "Song's groove"
  first (what it plays beneath), or for a lyric section "Groove of its bars" (its grid's, `SongGroovePick.gridGroove`: the
  grid's own, else the song's), which takes the section's own away, then the file's other grooves of the section's meter
  by name (`songGroovesOf`; a built-in named by id under its copy's name, `builtInCopiesOf`), the one played marked. A
  row picked is named on the section, written at once (`SongSectionGrooves.pick` / `pickSung`), nothing copied. Each
  row's Edit groove opens the groove sheet on it; on the automatic style, which has nothing to edit, the song's row
  offers Choose in its place (`SongsGrooveChoice`, a dropdown of the grooves the file holds of the song's meter, a
  built-in its sections name by id by its name, `SongGrooveRows.songChoices`): the one picked is written as the song's
  own groove line (`SongSectionGrooves.pickSongs`, breadcrumb `Song's groove picked`). New groove, always last, the
  Starting point picker (`SongGrooveStartHost`, `GrooveStartSheet`: From scratch first on every tab, then the starting
  points, none marked, browsed with no caret in the search); a start picked opens the groove sheet on a copy that is the
  song's own (below). Both are disabled, not left out, until the built-ins are read. Every one of these sheets names the
  song under its title (`songLabel`). Opening the groove sheet over the song's playing backing hands it over
  (`SongBackingPlayback.handOver`): the sheet's loop takes over from the next bar line at its first bar, and the page
  lights nothing; anything else playing (a click alone, a backing still being arranged) stops. Breadcrumbs: `Song grooves
  sheet opened` (grid or lyric section), `Song groove sheet opened` (`… on a new groove`), `Song backing handed to the
  groove sheet`.

### The groove sheet

- **Only the song's groove(s), over its own grids**, titled by the groove's name alone (no `*`, no starting point named;
  "Song's groove" on the automatic style), its pencil renaming it (`rename_groove`, a refused name saying it is taken):
  pinned, the workbench's transport (play and stop with the wait and the count-in, the click, Undo, and Redo of a history
  of its own); scrolling, the groove part alone, with no heading of its own: the Reset pill (a starting point, from the Starting
  point picker, poured into the groove, From scratch emptying it, its name kept, one undo step, `BackingSession.pour`, tested; on the
  automatic style it gives the song a groove) beside the swing, the chips of every groove the song holds of its meter,
  played or not (always shown), ending in New groove, the step grid, a track's sheet. A groove no section plays loops
  over the section the sheet was opened for. Remove, in the header (`SheetRemoveButton`, the sheet left open, as the
  removal is one undo step of its own; none on the automatic style), takes the groove edited out of the song: nothing
  else does, since the song keeps every groove it holds (`ui/backing`). No meter, tempo, key, chart, or saves to the library: those are the song editor's and the
  Backing screen's.
- **A new groove is made in the sheet's draft** (`SongGrooveEditing.create`, tested), as its history's first step: a
  copy of the start, made the groove of the section it was started for, or the song's where the song plays the automatic
  style and the section with it, and named for the section as the song labels it ("Chorus groove", `groove_of_section`;
  a section with no label, and a groove that becomes the song's, take the starting point's name, "New groove" from
  scratch), apart from the song's grooves (`numberedGrooveName`: "Chorus groove 2"). The name sheet then opens over the
  groove sheet (`naming`, `named`), that name offered selected so a key typed replaces it, Done or a dismissal keeping
  it; the creation and that first name are one undo step. A pour names nothing. Undo takes it back, and only the close
  writes it.
- **The title renames the groove** (a press on it, an edit mark beside it, `CampfireBottomSheet`'s `titleEdit`; none
  for the automatic style): Rename groove (`GrooveNameSheet`, counted as an overlay), whose Done is disabled and field in
  its error state while the name is blank or another groove's of the song (`isGrooveNameFree`). Done renames it wherever
  the song names it (`SongGrooveEditing.rename`, `withGrooveRenamed`, tested; a built-in named by id becomes a block of
  the song's own), one undo step, still the groove edited, its loop, mix, and origin following it. Breadcrumb:
  `Backing groove renamed`.
- **It loops only the plays of the groove edited** (`SongGrooveEditing`, `ui/backing`; opened over the song's backing,
  it plays on without a stop), in song order, at the song's
  pitch and per-device tempo, the session's track mix heard; another groove picked on its chips moves the loop there
  from the next beat, and every edit is heard from the next beat. The page behind lights nothing (it lights only for
  `SongBackingPlayback.song`), and Space plays and stops the sheet's loop, never the song's backing under it (the screen
  counts as covered while the sheet is open).
- **Nothing is written while it is open.** However it closes (its close button, a swipe, Escape, back, the screen
  leaving) its loop stops and, only where the grooves changed, the song's file is written once, as the editor saves it
  (`SongSectionGrooves.writeEdited`); where the file no longer holds the text the sheet opened on (sync, another
  write), nothing is written and a message says so. The page then draws the file as after a groove picked.

## Keeping the display on

`Modifier.keepScreenOn()` on the root: a song is read with both hands on the instrument. On the web a Screen Wake Lock
(retaken when the tab is shown, secure contexts only); nothing on the desktop.

## Keyboard

- **Down and Right go on, Up and Left go back** (a pedal sends either pair, as it is set): where the step buttons are,
  the arrows, Page Up, and Page Down press them (a nudge leaves the player mid-verse); elsewhere the arrows scroll a
  tenth of the viewport, linearly over the key repeat interval, and the page keys are unconsumed. Left goes on in a
  strip read from the right, as its buttons and taps do; a song read down the screen mirrors with the layout.
- **Shift + an arrow switches the setlist's song** without the question above: Up and Down, and Left and Right
  physically, as the pager lays songs out (in RTL Left is the next song) and the print preview's arrows turn pages.
  Counted from the page the pager is heading to, so two quick presses go two songs. Taken at the setlist's ends and
  for a single song too, doing nothing, so a held Shift never turns a page instead.
- The screen takes focus as it opens, and the handler is in the preview pass, so it sees keys wherever focus has moved
  and the scroll container never handles an arrow.
- The arrows with Alt, Meta, or Ctrl are unconsumed (Alt + Left is the web's Back, Cmd + Left / Right a Mac's Back and
  Forward).
- Ctrl/Cmd + E opens the editor, not in performance mode, which has no Edit.
- Where the song has its playing controls (not read only), Ctrl / Cmd + Shift + Up and Down step its transposition
  (chords on, a song with chords) wherever the key chip is, the Playing sheet shut, and T taps its tempo (metronome on)
  wherever the tempo chip is.
- In one column (`autoScroll/`) the step buttons and step keys nudge it, and Space plays and stops it.
- **Space and a song's backing** (`spaceActionOf`, tested): while the song's backing plays (counting in or waiting
  included) Space stops it; else it plays and stops the song scrolling by itself where that runs or is offered; else,
  where the song has a backing, it plays it from the loop's first bar (`SongBackingControls.starts`), that section's chip
  waiting as if pressed. Where it can do none of these (pages, no backing) the key is left alone. The chip Space would
  press names it. Read only mode keeps it; breadcrumbs are `SongBackingPlayback`'s.
- Home goes back to the song's top, as a long press on the step back button does.
- M starts and stops the click and T taps the tempo wherever the dock's tempo chip is (the metronome on, not an import
  preview; T not in read only mode, where it would write an override).
- U opens the tuner sheet wherever the Tuner feature is on (the card's button or the menu's entry names the key; not an
  import preview), leaving a `Keyboard: tuner` breadcrumb, and U again closes it (`closeShortcut`, after a field or a stepper's typed value has had its letter).
  Over the Playing and Tempo sheets, which hold the focus so the root hears nothing, the sheet hears U itself
  (`keyShortcut`, `tunerKeyShortcut`) and opens the tuner over it; the tuner opening stops a playing click
  (`SoundLifetime`), which its closing does not restart.
