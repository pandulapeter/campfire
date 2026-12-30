<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/preferences

How the app looks and a song is read, played, clicked, backed, and shown to an audience: six pages, each drawn
identically as a Settings category of its own name and as a page of the Preferences sheet
(`dialogs/songDisplay/PreferencesSheet.kt`, `PreferencesContent`). **Never a second UI for the same setting**: a page is one component wherever it appears (the
Metronome page is `ui/metronome`'s `MetronomePlaybackSection`, also the Metronome screen's second section, and the
Backing page `ui/backing`'s `BackingSection`).

**What the user reads is "Settings" everywhere** (the owner's), the sheet's title and the ways into it too, in every
language: "Preferences" is the code's name for these pages alone, never a second word beside Settings in a string.
**The gear is Settings' alone**: every control named Settings has it, whether it opens the screen or the sheet, and no page
inside them does (General has the sliders, the owner's pick over the palette).

## Layout

- The pages are picked by a connected button group (`PreferencesPageButtons`), as the tools are switched: an icon each,
  the picked one named and wider (six of them, song details' most, are set tighter, to fit a 360 dp phone). Never tabs nor
  chips (read as a setting). A page switched off or on with the sheet open (the
  toolbar's Metronome) narrows away or widens in, never snaps; a picked page leaving hands the pick to the first.
- **The sheet's buttons are pinned at its bottom** (`PreferencesFrame`, over `ui/dialogs/sheet`'s `SheetFooterFrame`):
  the page scrolls above them and fades out at its bottom edge, so another page is picked from anywhere down this one,
  within the thumb's reach. The sheet takes each page's height, its top edge moving; the buttons stay on its bottom edge
  meanwhile (`SheetFooterFrame` places them itself, in the pass the page changes the lag in), and the page snaps to its
  size so the sheet's own height animation is the only one. Settings has no buttons: its own list or pane picks the
  page, as nested navigation read as two.
- Pages: General, Song, Chords, Metronome, Backing, Audience, in the same order everywhere. Every switch that adds to song
  details' dock is in the Song page's Dock section. The Metronome page stays with the metronome off while the backing
  tracks are on, since a backing's click and count-in play in it.
- Pages crossfade; each keeps its own scroll position, as Settings' categories do, and the open page's button pressed again
  scrolls it to the top.
- Nothing is typed into the Preferences, so the pinned buttons never meet the keyboard.

## Contexts (`PreferencesContext`, `preferencesPages`, tested)

- A page that changes nothing on the screen the sheet is opened from is hidden, never disabled: song details has every
  page (Backing for its grids' backing, read only mode too), the Chords and Scales
  tabs, and Songs and Setlists (whose rows write keys), General and Chords, the song editor every page but Chords, the Backing
  screen General, Metronome (it sounds the click, with the click's volume, sound, and subdivision), and Backing. A page
  whose feature is off goes (Song with the songs; Metronome in song details with the metronome or with the song's
  toolbar metronome, the sheet's only click there, but never on the Backing screen, where a backing's click plays with
  the metronome off too, and in the song editor only with the backing tracks; Backing with the backing tracks; Audience
  with the audience screen); General and Chords always stay.
- **The Audience page is one of song details' own**, beside the song's others and never a sheet apart: the audience screen's
  pill opens that same sheet on it. It is there with no screen connected too, to be set up before the show, but not where the
  platform can show none (`isAudienceScreenSupported`).
- **The song editor never gets the Chords page**: its field is in the reader's notation and Save reads it back in it, so
  a notation changed under an open editor would write other chords into the file (`ui/screens/songEditor`).
- The sheet opens on the page its caller names (`DialogType.Preferences.page`): Song from song details' and the song
  editor's menus, General
  from every read only mark, Backing from the Backing screen's top row (`ui/screens/backing`), as its count-in and mix
  are nowhere on that screen, Chords from the Chords
  and Scales tabs, whose way in is a one-button pill floating on the New button's spot (`PreferencesPill`, the list
  screens' `FloatingPill`), staying put while the page scrolls under it; their instrument line keeps its room, and the
  pinned search narrows by it as it arrives.
- Choices the rows open (notation, instrument, tuning) stack over the sheet (`DialogStack`), so a pick comes back.

## Rows

- **A row that changes nothing hides, never disables** (the owner's; `FeatureRows.kt`, tested): a row a switched-off
  Feature or another preference makes irrelevant leaves, fading and folding (`AnimatedSettingsRow`), its value kept, a
  section with no row left going with its heading. Hidden: the accent beside Campfire and System, and the app icon
  switch beside a palette that leaves the icon the app's own (Campfire, System where the device hands out none); Chord
  change lines with the chords off or inline; Show chords inline, Background behind chords, and Chord diagrams with the chords off; the Dock's
  Metronome (Metronome off), Tuner (Tuner off or chords
  off), and Scale suggestions (Scales off, or the chords and the Chords tab), the Dock section once none is left; the
  Audience page's Sections with nothing to sing (Section names off) and Highlight what is played (Backing tracks off); the
  degrees where no diagram they label is drawn; the Names section once nothing shown names a chord; Chord names with a capo with the songs or
  their chords off or on the keyboard; Capo keeps the key with the songs or their chords off. No row of the Preferences
  is ever disabled.
- Accidentals are shown under a numbering (they still spell its key). Examples are written in the picked notation,
  never in the language.
- The Dock section's Tuner (`isDockTunerEnabled`) puts the tuner in the dock's instrument card, else the song's menu;
  kept on with the diagrams off, the card staying one line for it; hidden with the chords off, the menu then holding
  the tuner whatever it says.

## The audience's page

- **No text size, bold, spacing, or alignment**: the page is fitted to the screen, so a scale could only make its words
  smaller, and each of the others trades their size away. Nor an accent of its own: it follows the theme.
- **What the screen shows is set here alone** (the owner's), the chords and the comments too (off by default): the pill's menu
  holds only what is done during a song (the blackout, its window, the way here, and Stop).

## What each song preference takes

Song preferences (the Song and Chords pages), each hidden while another preference takes what it adds. **None of the Song
page's, nor the degrees, reaches the PDF**, which has options of its own on the export screen (`PrintSettings`,
`ui/screens/export`):

- **Chords** (`areChordsEnabled`): a song's chords, key, transposition, and capo.
- **Show chords inline** (`areChordsShownInline`, off by default): hidden while chords are off. Song
  details and the editor's Visual pane.
- **Background behind chords** (`areChordBackgroundsShown`, off by default): hidden while chords are off, there for
  inline ones too, and for every chord of the page (grids, tabs, and sheet music). Song details and the editor's Visual
  pane; not the audience screen, which follows only the Audience page.
- **Chord change lines** (`areChordChangeLinesShown`, off by default): hidden while chords are off or inline; a line at
  the starting edge of each chord sung over words, from the top of its capitals (neither above them nor halfway down) down
  through the words (annotations and marks none), in a softer tint of the chord's color (a neutral gray looked like the
  words'). Song details and the editor's Visual pane, as Line spacing.
- **Chord diagrams** (`areChordDiagramsEnabled`, in the Song page's Dock section with scale suggestions): hidden
  while chords are off; takes a song's diagrams (the dock's and a `{chord}`'s), the dock's
  instrument card staying one line where it holds the tuner (the Dock's Tuner switch), else going with them; chosen
  shapes kept.
- **Chord degrees** (`areChordDegreesEnabled`): off by default, since numerals a reader never asked for look like the
  notation gone wrong; hidden while no diagram it labels is drawn (a song's in no numbering, or a scale sheet's,
  which needs the Scales and Chords tabs); takes the degree over each diagram's name and the scale
  sheet's numerals.
- **Scale suggestions** (`areScaleSuggestionsEnabled`): hidden with the chords and the Chords tab both off (read off
  their chords); takes the dock's scale chips and the chord sheets' scales.
- **Chord names with a capo** (`chordNames`, after the accidentals): shapes fingered above the capo (default) or what
  sounds (`ui/playing`); hidden with their chords off and on the keyboard, which always reads what sounds, as its
  description says. Asked once, over the first song a capo matters on.
- **Capo keeps the key** (`capoKeepsKey`, after it): a capo put on changes only the shapes, the file's `{capo}` alone
  being pitch. Shown on the keyboard too, which then shows no capo; the question's third answer.
- **Layout** (`songLayout`): pages, one column scrolling at the song's pace, or (a new installation's) automatic,
  whichever suits the window (the owner's). The one choice that rearranges rather than hides, and never asked about.
  **Automatic goes by the window's width alone**, one column under 600 dp, where few songs have two: never by its shape
  (many unfolded foldables are taller than wide) nor the text size (a pinch would change the layout). **Turn by**
  (`pageTurn`) goes only where one column is picked, **Lead-in before scrolling** only where pages are.
- **Line spacing** (`lineSpacing`, under the layout): a slider of `LineSpacing`'s steps, a tenth of the lines' height
  each, leaning tighter (to 80 %, about the height of a line's text itself) than looser (to 140 %). Song
  details and the editor's Visual pane; the headers, cards, and gaps between sections keep their room.
- **Chord distance** (`chordDistance`, under Show chords, gone with Chord change lines): only ever further than the
  default, which is as near as descenders and accents allow, and the line grows by it, so a chord never nears the line
  above. Apart from Line spacing, which must not be what sets a chord from its words.
- **Bold lyrics** (`areLyricsBold`, off by default, under Line spacing): the words in bold, for reading from a distance;
  the chords, bold already, stand out by their color and row alone. Song details and the editor's Visual pane, as Line
  spacing.
- **Collapsible sections** (`areFoldButtonsShown`, on by default): off, song details shows every section, tab, and grid whole
  and offers no fold, as read only mode does, the folds saved per song kept (`screens/songDetails`).
- **Links beside the title** (`areTitleLinksShown`, on by default): shown at every window size though a narrow bar has no
  room for them, against the rule for rows that change nothing, since a phone turned on its side has it; its description
  says where the links always are.
- **Setlists** (gone with its heading with the Setlists feature): **Keep scrolling through the setlist** shows only
  while one column is picked, as the lead-in does.
