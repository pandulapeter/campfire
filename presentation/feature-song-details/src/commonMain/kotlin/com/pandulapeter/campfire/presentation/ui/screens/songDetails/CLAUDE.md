<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/screens/songDetails

The song details screen. The song is drawn by `ui/songView/`, starting at its first line; how it is played is the app
bar's key chip and the dock (`dock/`); pedal stepping is in `stepping/`, the self-scrolling column in `autoScroll/`.
Read only mode is in `presentation/CLAUDE.md`.

The guarantee most of this file serves: **every line of a song can be reached with Up and Down alone** (a page turner
pedal), at any text size on any screen. `LayoutBudget` is its only exception.

## The songs it pages through

- Before the library is read, only a destination whose songs are all present resolves, so a restored setlist pager never
  restores its page index onto the wrong song over a partial batch. Once every song it names is gone from a read
  library, the screen closes itself.
- The pager bar numbers by place in the setlist, missing entries included; pages are only the songs that exist.
- **The note on a song's place in the setlist is over the bar's place** from the moment the song arrives, and in the
  fullscreen strip's name, never on the page, whose lines it would move. The next song's prompt names the breaks before it.
- **The bar's place opens the setlist's songs, and a song picked there is faded to**, never paged through: gliding would
  lay out every song on the way. Where the bar rests (drawing) or is hidden (fullscreen) nothing else opens them.
- **In a setlist a step leaves a song's end only on the next press**, unless Confirm the next song is off: the first
  turns the pager bar to name the next song; going back, scrolling up, or another song forgets it. A press while the
  step reaching the end still moves is not that first one. The bar's buttons, swipes, and Shift + an arrow do not ask.
- The first page and its neighbours are read ahead as the screen is pushed, so a song read before opens with its lyrics
  in the first frame and its model is built before the transition moves, not during it. A neighbour's model, and the
  open page's searched shapes, wait for the push and the pager to settle before they are laid out.

## The import preview

- **Nothing from outside is written before Import.** Entries are drawn under page names no library file can have, one
  set per review, whose inferred keys are forgotten once the review is over. Read only as performance mode is; folds
  kept in memory; no override written (chord diagrams' picks are a device preference). Never restored. Without the
  review it was opened over the screen closes itself, except while the report is `Importing`. Its pages never offer Add
  image.
- **Marked plainly** by a card over the dock (`dock/`), measured in the same pass as the pages so the lyrics are never
  flowed twice as the screen opens. For a taken name **Import as a copy** and **Replace** (confirmed). Ctrl / Cmd + S
  presses the primary button unless it is Replace.
- **One song** stands in for the import screen. Once written it is rewritten in place into the song's screen (same `id`,
  page kept); a failed write puts it back. A batch joining it turns it into the import screen's review.
- **Over the review** each page's tick and Keep both / Replace are bound to the row's choices; both titles are laid out,
  so a tick moves no box.

## The fullscreen mode (`fullscreen/`)

- It hides the app bar, the dock, and the setlist's pager bar, **and gives the song the room of its step controls**: a tap,
  a pedal, and the keys step it, so the arrows would only cost it lines. A slim strip says what those alone
  did: the song, its sounding key and capo, its place in the setlist, the next song waiting for its confirmation, the
  audience screen, the dots of its stops (whose actions step it for a screen reader), and its backing's play and stop. **A
  song scrolling by itself keeps its controls beside it**: its speed has no place in the strip.
- **The bars, the dock, and the song set off together, on one spring**: the song is laid out once, in the toggle's first
  frame, for the room it will rest in (`PagesRoom`), never for what the bars leave on their way. Where the window is about
  to change size too, that waits for the window (`LocalWindowPhase`). An iPad moves its status bar only a frame or two
  later, which turns the glide as it sets off: that is not worth holding the glide back for. **Each slides out whole over
  the edge it stands at and back in over it** (the owner's), never covered by the growing song nor faded in place.
- **Back and Escape stop what plays, then leave the mode, then the song.** It belongs to the one screen it was entered
  on (`SongFullscreen`), kept through its setlist's songs and under a sheet, and is never a preference. **Another screen over
  the song (the editor, Export, an import) ends it for good** (`ModeEndings`): closing that never returns to it.
- Not offered in an import preview nor while drawing, and drawing not in it: the tools stand where the strip would.

## The app bar

- **The subtitle names the sounding key** (transposition and capo applied), whatever the chords are named by, with the
  semitones after it only while the chip names the shapes (they move what sounds), after a 16 dp dot (the cards' 24 dp
  would grow the bar and shrink the lyrics' room). Worked out for the song its crossfaded content was composed for,
  since a page change draws two. It drops the key where the chip names the same one (never where they differ). No tempo
  (the dock says it) and no duration.
- **A file with no `{key}` is named by the key its chords are in**, shown and moved as a written key is everywhere. It
  is worked out off the main thread as the text is read and kept by file name for the view model's life, so a song
  reopened names it on its first frame. The list cards never parse a file, so they name only a written key.
- **The title opens the About the song sheet on every tap** (never in an import preview); its touch target is all the
  bar's free space but reports only the title's room. No ripple: a press dims the title. **Back to the top** is Home's
  and a long press on the step back button's, never a menu entry.
- **The song's links and attachments stand beside the title only where the bar has the room** (`AppBarLinks`), decided
  for every page at once and last of the bar's controls: a shortcut to the sheet the title opens, so a narrow bar goes
  without and nothing takes their place, no second row or dock row either, which would cost the song lines. They end at
  the key chip, never following the title, or they would start elsewhere on every page of a setlist. Read only mode keeps
  them; an import preview has none.
- **The key chip is always the bar's** wherever the chords are on, and in a setlist with them off too (the sounding key
  alone, no capo: a singer agrees a key for the gig), first among the actions. **The shapes' words where
  the key names the shapes above a capo** ("Em shapes"): the subtitle then names the sounding key, and two keys both
  called the key left the reader guessing. A moved song's semitones follow the key in parentheses, never the shapes
  ("Key of G# (+1)": bare, "+1" read as one up from G#); the label and the semitones centred on the key rather than on
  its baseline (there the small label read as its subscript). A song with no key reads "Key +2", never "Key of +2".
- What the chip draws and says is `ui/components/controls/key`'s, the song editor's stepper showing the same; only its
  outline and what it opens are this screen's.
- **A capo other than zero is always on the key chip**, on a second line; a screen reader hears the chip as one
  description.
- The key chip is outlined with no fill (filled, it read as a section header), a rounded rectangle so the round ends of
  a pill never cut its second line. In read only mode, whose overrides it would write, it opens nothing and its outline
  fades away. Its room is taken first and by a constant (`KEY_CHIP_ROOM`), since the bar decides for every page at once:
  as much as leaves a 360 dp bar the title's 132 dp beside the star (`AppBarKeyChipTest`).
- **The text size stepper is always the menu's**, its last row. **The tuner is offered once**: the dock's instrument
  card's, else a menu entry. **The Tempo sheet is the dock's alone**: its tempo chip's, else (the metronome panel,
  which has a stepper and no chip) the panel's file pill's, there only while the tempo is not the file's; never a menu
  entry. As the bar narrows Choose setlists goes into the menu, then the cover, each while the title
  keeps 132 dp. Performance mode's read only mark always stands before the overflow button, so a mode switched on by
  accident is noticed and undone here. An import preview never has the mark: only Import makes it editable. **The
  overflow button is always the bar's last.**
- About the song and Preferences stay in the menu, never let out as buttons. Edit song file is the menu's one way into
  the editor; no entry of its own for the backing, which a song with none is offered at its head (below).

## The question asked once over a song

- The chord names: the first time a song with chords is opened with a capo on, or its
  capo stepped while read, never as a setlist is stepped on to one, which is being played (asked once the stepper has rested 1.5 s, so a capo stepped through to the
  third fret is not asked about at the first). Not where the answer changes nothing (chords off, the keyboard) or the
  reader is playing (read only mode's performance mode; an archived setlist's song still asks), never in an import
  preview or the editor.
- **It never comes up before the screen and the pager are quiet** (tested): making a sheet's window takes longer than a
  frame, which would be dropped from the slide of the first song a new reader ever opens.
- A capo just stepped to none is exemplified by the one it was stepped from, so the two cards never read alike.
- It has no close button, swipe, or scrim, so a stray tap never puts it away. Only Confirm (or a pick in
  Preferences) marks it answered; one put away without it asks again the next time it matters (once per song, or
  uncovering the screen would ask again at once).

## A song's backing

With Backing tracks on, never in an import preview; the pager resting on another song stops it. Song details only plays
a song's styles: they are picked and edited on the song editor's Visual pane alone (`ui/songBacking`).

- **Its play and pause is the last of the step buttons, never the dock's** (the owner's; in the strip while fullscreen),
  whatever the dock's switches:
  round and in the primary color as the Backing screen's, set apart from the steps. Only on a song with a backing (one
  that leaves sections out keeps it, since it plays), there from the screen's first frame, then grown and shrunk as the
  pager turns. **Nothing takes a step button's place as the song changes** (tested): in a setlist holding a backing its
  room is kept beside every song, or the press after the one that steps on would start it on stage. It plays from the start, a section's chip from its section; it pauses, and
  plays again from the start of the bar heard after the count-in (`SongBackingPlayback.pause`, tested: a player comes
  back in on beat one, and no stopped engine session is kept), never from the sample it stopped on. A call, another
  app's audio, or the output going away pauses it the same way (`SongBackingPlayback`, tested). Paused, the page
  keeps its dimming and the bar it comes in at lit (`ui/songView`), and a scroll by hand forgets nothing. **Stop is a
  button of its own**, smaller, while the backing plays or is paused, beyond the step button beside it, which its coming
  and going would else move, and right beside the play where there is no step button, never across an empty room (the
  owner's; a tab looping alone stops from its own button and has none): a plain stop, the page back at
  the song's start; restarting is the first chip's. **Stopped within its first four bars, however, the page goes back
  to where the reader was** (`BackingStart`, tested): a start by mistake on stage never costs the place. The pause
  is forgotten by another song shown, a stop, a section played, a new text, and the screen left.
  A screen reader hears the part heard in a polite live region only as the backing starts, never per part.
- **A song with a section waiting for a backing opens with a card saying the editor adds one** (`RenderSection.BackingOffer`,
  tested): its one purpose is to teach where backings are made, so its sentence and its button name the editor, never
  "Add backing". It is for a lyric section holding chords that plays nothing, in a song with no backing or with one that
  leaves sections out, which the card then says (a player seeing half a backing wants the rest more than one seeing
  none). Open in the editor opens it on Visual with backing added to every such section (`SongEditor.addsBacking`), one
  undo step; the editor's Save is the only write. **Got it puts it away for good and for every song**, on this device
  (`isBackingOfferDismissed`): the lesson is one fact, learned once, which a worded button says and a close icon would
  not (it reads as "not for this song"); opening the editor does not put it away. **The card is a section of the song**,
  its first unit, so every way of reading it has it (pages, columns turned, one column) and it is laid out, stepped past,
  and turned like any other, on the keylines of a section on a card; never a slot over the layout. The model decides it
  from the song's text, the screen only whether it may show (`isBackingOffered`): never with the Backing tracks or the
  chords off, in read only mode, or in an import preview, and never in the PDF or the editor. Put away, it fades before
  the song moves up (`SongLook.offersBacking`). A song with nothing to add gets no card or row saying where its backing
  is changed: Edit song file is the way.
- **The Metronome and Backing screens' halo** points at it until it is first pressed on the device
  (`isSongBackingPlayed`; a chip or Space playing only drains it for now), and only on a song whose backing plays every
  section (`SongBackingPlays.isWhole`), as its page says, never a guess, draining as the pager reaches one that does not.
  It waits for the button to stand whole on the screen (its own visibility says so), then grows out of it; the wait
  never ends it.
- **A section's play chip plays the song from there, once**: after its last bar the backing stops by itself, never round
  to its start. Pressed while the song plays, another section's chip moves it there at the next bar line, with no
  count-in (the player is in time); only the chip of the section heard shows stop.
- **The page follows the line heard only once it is out of view** (`backingFollowTargetOf`, tested), each move animated
  as a pedal's step is.
- **The reader always wins** (`BackingFollow`, tested): a drag, a fling, a wheel, a pedal or a key's step suspends
  following until the backing is heard in another section. Scroll events are only observed, never taken; the
  following's own move, a new layout, and a move during the count-in do not count.
- **No scrolling by itself while a backing plays** (`autoScroll/`): following is the backing's.

## Keeping the display on

`Modifier.keepScreenOn()` on the root: a song is read with both hands on the instrument. On the web a Screen Wake Lock
(retaken when the tab is shown, secure contexts only); nothing on the desktop.

## Keyboard

- **Down and Right go on, Up and Left go back** (a pedal sends either pair): where the step buttons are, the arrows and
  the page keys press them (a nudge leaves the player mid-verse); elsewhere the arrows scroll a tenth of the viewport
  and the page keys do nothing. Left goes on in a strip read from the right.
- **Shift + an arrow switches the setlist's song** without the question above, physically as the pager lays songs out
  (in RTL Left is the next song). Counted from the page the pager is heading to, so two quick presses go two songs.
  Taken at the setlist's ends and for a single song too, so a held Shift never turns a page instead.
- The screen takes focus as it opens, and the handler is in the preview pass, so it sees keys wherever focus has moved
  and the scroll container never handles an arrow.
- The arrows with Alt, Meta, or Ctrl are unconsumed (Alt + Left is the web's Back, Cmd + Left / Right a Mac's Back and
  Forward).
- Ctrl / Cmd + E opens the editor, not in performance mode.
- **Space** (`spaceActionOf`, tested): pauses a backing that plays and resumes one paused, as the backing button does,
  else plays and stops a self-scrolling column where that runs or is offered, else plays the song's backing; where it
  can do none, the key is left alone.
- T is not in read only mode, where it would write an override. The tuner opening stops a playing click, which its
  closing does not restart; over the Playing and Tempo sheets, which hold the focus, the sheet hears U itself.

## The way to the editor and back

Edit opens the editor on the written line of the first piece on screen; leaving it after a Save lands on the line its
caret was on, once the page shows the text saved (a layout of the text before shows other lyrics there and is waited
past). Lines match in the text as the reader reads it (`SongTextLines`, tested).
