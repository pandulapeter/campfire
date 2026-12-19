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

How the app looks and a song is read, played, clicked, and backed: five pages, each drawn identically as a Settings tab
of its own name and as a page of the Preferences sheet (`dialogs/songDisplay/PreferencesSheet.kt`,
`PreferencesContent`). **Never a second UI for the same setting**: a page is one component wherever it appears (the
Metronome page is `ui/metronome`'s `MetronomePlaybackSection`, also the Metronome screen's second section, and the
Backing page `ui/backing`'s `BackingSection`).

## Layout

- The pages are picked by a connected button group (`PreferencesPageButtons`), as the tools are switched: an icon each,
  the picked one named and wider. Never a second tab row (tabs nested in Settings') nor chips (read as a setting). A
  page switched off or on with the sheet open (the toolbar's Metronome) narrows away or widens in, never snaps; a
  picked page leaving hands the pick to the first.
- **The sheet's buttons are pinned at its bottom** (`PreferencesFrame`, over `ui/dialogs/sheet`'s `SheetFooterFrame`):
  the page scrolls above them and fades out at its bottom edge, so another page is picked from anywhere down this one,
  within the thumb's reach. The sheet takes each page's height, its top edge moving; the buttons stay on its bottom edge
  meanwhile (`SheetFooterFrame` places them itself, in the pass the page changes the lag in), and the page snaps to its
  size so the sheet's own height animation is the only one. Settings has no buttons: its own tab row picks the page, as
  nested navigation (tabs over buttons) read as two.
- Pages: General, Song, Chords, Metronome, Backing, in the same order everywhere. Every switch that adds to song
  details' dock is in the Song page's Dock section. The Metronome page stays with the metronome off while the backing
  tracks are on, since a backing's click and count-in play in it.
- Pages crossfade; each keeps its own scroll position, as Settings' tabs do, and the open page's button pressed again
  scrolls it to the top.
- Nothing is typed into the Preferences, so the pinned buttons never meet the keyboard.

## Contexts (`PreferencesContext`, `preferencesPages`, tested)

- A page that changes nothing on the screen the sheet is opened from is hidden, never disabled: song details has every
  page (Backing for its grids' backing, read only mode too), the Chords and Scales tabs General and Chords, the song
  editor every page but Chords, the Backing
  screen General, Metronome (it sounds the click, with the click's volume, sound, and subdivision), and Backing. A page
  whose feature is off goes (Song with the songs; Metronome in song details with the metronome or with the song's
  toolbar metronome, the sheet's only click there, but never on the Backing screen, where a backing's click plays with
  the metronome off too, and in the song editor only with the backing tracks; Backing with the backing tracks); General and Chords always stay.
- **The song editor never gets the Chords page**: its field is in the reader's notation and Save reads it back in it, so
  a notation changed under an open editor would write other chords into the file (`ui/screens/songEditor`).
- The sheet opens on the page its caller names (`DialogType.Preferences.page`): Song from song details' and the song
  editor's menus, General
  from the read only mark, Backing from the Backing screen's top row (`ui/screens/backing`), as its count-in and mix
  are nowhere on that screen, Chords from the Chords
  and Scales tabs, whose way in is a one-button pill floating on the New button's spot (`PreferencesPill`, the list
  screens' `FloatingPill`), staying put while the page scrolls under it; their instrument line keeps its room, and the
  pinned search narrows by it as it arrives.
- Choices the rows open (notation, instrument, tuning) stack over the sheet (`DialogStack`), so a pick comes back.

## Rows

- **A Feature off hides, a preference disables** (`FeatureRows.kt`, tested): a row that only changes what a switched off
  Feature would show leaves, fading and folding (`AnimatedSettingsRow`), a section with no row left going with its
  heading; a row waiting for another preference stays, disabled, since what it is set to is what that preference brings
  back. Hidden: the Dock's Metronome (Metronome off), Tuner (Tuner off), and Scale suggestions (Scales off); the
  degrees once neither the songs nor the Chords and Scales tabs together are on; chord names with a capo and capo keeps
  the key with the songs off; the notation and the accidentals, and with them the Names section, once neither the songs
  nor the Chords or Scales tab is on.
- **The General page hides, never disables** (the owner's): a row the theme color makes irrelevant leaves as above, its
  value kept, the accent beside Campfire and System, the app icon switch beside a palette that leaves the icon the app's
  own (Campfire, System where the device hands out none).
- The chord-writing rows are disabled while nothing shown names a chord (songs' chords off and neither tab on).
  Accidentals stay enabled under a numbering (they still spell its key). Examples are written in the picked notation,
  never in the language. Diagrams and degrees are disabled with the chords off. Degrees disabled by the Song page's
  diagrams switch alone say so in place of their description, as that switch is on another page.
- The Dock section's Tuner (`isDockTunerEnabled`) puts the tuner in the dock's instrument card, else the song's menu;
  kept on with the diagrams off, the card staying one line for it; disabled with the chords off
  (`isDockTunerSwitchEnabled`), the menu then
  holding the tuner whatever it says.

## What each song preference takes

Song preferences (the Song and Chords pages), each disabled rather than hidden while
another preference takes what it adds:

- **Chords** (`areChordsEnabled`): a song's chords, key, transposition, and capo.
- **Chord change lines** (`areChordChangeLinesShown`, off by default): disabled while chords are off; a line at the
  starting edge of each chord sung over words, from the top of its capitals (neither above them nor halfway down) down
  through the words (annotations and marks none), in a softer tint of the chord's color (a neutral gray looked like the
  words'). Song details and the editor's Visual pane, as Line spacing: the PDF has a box of its own (`PrintSettings.showChordChangeLines`).
- **Chord diagrams** (`areChordDiagramsEnabled`, in the Song page's Dock section with scale suggestions): disabled
  while chords are off; takes a song's diagrams (the dock's, the PDF's, and a `{chord}`'s), the dock's
  instrument card staying one line where it holds the tuner (the Dock's Tuner switch), else going with them; chosen
  shapes kept.
- **Chord degrees** (`areChordDegreesEnabled`): off by default, since numerals a reader never asked for look like the
  notation gone wrong; disabled while no diagram it labels is drawn (a song's in no numbering, or a scale sheet's,
  which needs the Scales and Chords tabs); takes the degree over each diagram's name, in the PDF too, and the scale
  sheet's numerals.
- **Scale suggestions** (`areScaleSuggestionsEnabled`): disabled with the chords off (read off them); takes the dock's
  scale chips and the chord sheets' scales.
- **Chord names with a capo** (`chordNames`, after the accidentals): shapes fingered above the capo (default) or what
  sounds (`ui/playing`); disabled with their chords off and on the keyboard, which always reads what sounds, as its
  description says. Asked once, over the first song a capo matters on, never with the layout question.
- **Capo keeps the key** (`capoKeepsKey`, after it): a capo put on changes only the shapes, the file's `{capo}` alone
  being pitch. Enabled on the keyboard too, which then shows no capo; the question's third answer.
- **Layout** (`songLayout`): pages, or one column scrolling at the song's pace, asked once over the first song. The one
  choice that rearranges rather than hides. **Turn by** (`pageTurn`) shows only while pages are picked, **Lead-in before
  scrolling** only while one column is.
- **Line spacing** (`lineSpacing`, under the layout): a slider of `LineSpacing`'s steps, a tenth of the lines' height
  each, leaning tighter (to 80 %, about the height of a line's text itself) than looser (to 140 %). Song
  details and the editor's Visual pane (the PDF has a slider of its own on the export screen,
  `PrintSettings.lineSpacing`); the
  headers, cards, and gaps between sections keep their room.
- **Bold lyrics** (`areLyricsBold`, off by default, under Line spacing): the words in bold, for reading from a distance;
  the chords, bold already, stand out by their color and row alone. Song details and the editor's Visual pane, as Line
  spacing; not the PDF.
- **Collapsible sections** (`areFoldButtonsShown`, on by default): off, song details shows every section, tab, and grid whole
  and offers no fold, as read only mode does, the folds saved per song kept (`screens/songDetails`).
- **Setlists** (gone with its heading with the Setlists feature): **Keep scrolling through the setlist** shows only
  while one column is picked, as the lead-in does.
