<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/metronome

The metronome's pure helpers and shared controls; the click is `:libs:metronome:api`'s, injected into the view model,
which hands it complete patterns. Where a tempo is stored: `ui/playing/`.

### The click belongs to the screen it is played from

Only the Metronome tab, song details, the Backing screen, and the editor's Visual pane play one. **A click never
outlives the screen it was started on**, a backing with it (it is a layer of the same engine), so nothing ever plays
with no way on screen to stop it. Four rules stop it, and they are the whole lifecycle (the first two are
`SoundLifetime`'s):

- `updateBackStack`: whenever the top is none of those, or another screen (the editor over a song, a song closed or
  deleted, a tab selected, a song opened over the tab or another song).
- `setVisibleDialog`: as the export screen or the tuner sheet is dealt over the song (dialogs to the view model, never
  on the back stack; the tuner also listens through the audio the click plays in).
- `isSongClickRemoved`: the song's toolbar metronome (or the feature) switched off while the song is on top, which
  takes its play / stop away; a backing playing there keeps its own button, so only its clicks are silenced
  (`BackingPlayer.silenceClick`, decided in `ClickDecisions`), a click it was about to join stopped.
- `onCleared`: the app being left (a finished Activity, not a paused one; one destroyed without finishing, as "Don't
  keep activities" does, keeps its click), where a singleton metronome would otherwise click on, notification and all.

**A call chosen by what the engine plays** (the click's play or stop, a backing joining a click or starting from
silence, a backing ending with an engine seen stopped) **is chosen in `ClickDecisions`**, once the engine has settled:
the engine takes calls on a thread of its own, so its playback read at once answers for the state before the last press.
Not the clicks' update after a backing played to its end (`endIfPlayedOut`): an update reaching an engine that has
stopped meanwhile does nothing.

**Every one of them stops through `Metronome.stop`, which never pops**: the engine has the backing and its
room ring out for a moment before it lets the output go (`libs/metronome/implementation`'s "No stop is a pop"), so no
stop needs a fade of its own here, and nothing may stop the sound another way. The first three reach it through
`MetronomeController.stopSound`, which also ends a backing still being arranged: the engine does not carry it yet, so
its stop alone would let it start over whatever is shown by then.

**The first step back stops it before a second one leaves the screen**, on the Metronome tab, the Backing screen
(`StopSoundOnBack`), song details (with the song scrolling by itself, its `autoScroll` notes), and the song editor
(its backing, before the question about unsaved changes, `FollowFieldAndStopWithEditor`): the back gesture,
claimed by the screen so a predictive one never previews it leaving, the desktop's Escape, and the web's Back
(`ui/navigation`'s `ScreenPlayback`). It stops the engine whole, a click a backing joined included. While the gesture is
dragged the play buttons already show stopped, their marks turned as far as it has come (`ScreenPlayback.stopProgress`),
and playing again if it is cancelled. Not from the app bar's arrow or a tab, which leave at once.

**Every play button's mark is `PlayStopMark`**, play and pause included: it turns a quarter clockwise both to playing and
to stopped, never back; only a cancelled back gesture winds it back, having changed nothing.

Besides, a click that cannot sound (volume zero or every beat muted) is stopped three seconds after the app goes out of
sight (the grace covers an Android activity recreation), and says so, so no background playback runs for silence; except
on Android with Vibrate on and a click felt (`canBeFelt`; iOS has no background haptics). Only sounding clicks are felt
(`beatTapOf`, tested): a backing with its clicks off vibrates only in its count-in.

### The backing (`ui/backing/BackingPlayer.kt`, tested)

A layer of the click's engine beside the clicks (`MetronomePattern.accompaniment`, `isClickSounding`), on its clock:

- Started from silence its clicks are silent unless the Backing screen's toggle sounded them for this backing (every
  backing ends with them silent, nothing remembered); started under a playing click it comes in from the next bar, no
  count-in whatever the setting says. **The song editor never sounds a
  click** (`BackingSession`'s `isClickHeard`, its transports showing none): its backing's clicks stay silent but for the
  count-in, a click it joins included. An edit or a mixer change reaches
  the engine from the next beat, the loop keeping its place.
- Under a backing, one still being arranged included, `toggleMetronome` only sounds or silences the clicks, but a click
  playing while the backing is arranged is stopped, and the backing comes in from silence; stopping a backing whose
  clicks sound and are a click of their own (one it joined, or any under a song's backing played on its screen,
  whichever came first: `isClickOfItsOwn`) takes the loop away and leaves them playing; any other stop of the backing
  stops the engine, a style sheet's or the editor's among them, whose clicks nothing but the backing's controls could
  stop. The engine stopped any other way (its screen left, the media session's Stop) ends the backing with it; one
  stopped on its own by a call, another app, or the output going away (`AUDIO_INTERRUPTED`, `OUTPUT_DISCONNECTED`), or
  by the media session's Pause (`PAUSED_REMOTELY`, never a snackbar), is a song's pause on song details
  (`BackingPlayer.interruption`).
- A song's backing, played once, ends at its last bar line as that stop would (the engine's: the clicks of their own
  that sound play on, back at the song's click, else it stops); the player tells the end from a stop by
  `Metronome.accompanimentEnds`, which the engine counts before it shows anything of the end.
- While a backing plays the click counts the loop's tempo and meter map; the click's own changes reach it from the next
  beat, never the next bar (which would start the loop over).

### What a click plays for (`MetronomeContext.kt`, tested)

- The song on top, at the page its pager is heading for (paging retargets while the page slides in), at the stretch of
  that page (a step's or fling's target, never a finger still dragging; a song paged back to reports its last stretch);
  or the tab's own pattern. A song's pattern: its tempo and `{time}` (4/4 where none), accents for that signature, the
  rest from the settings.
- **A new song or stretch takes effect from beat one of the next bar** (from the next beat where the tab's Tempo change
  says so, `MetronomeSettings.isChangeOnNextBar`), anything else from the next beat; a rebuilt view model does not stop
  a playing click, but stops a backing, which it cannot take over.
- Only the tab's or a song's taps, with the feature on (a song's also with its toolbar's metronome, or with the backing
  tracks on, whose button it shows whatever the metronome switches say), the Backing screen's and the editor's with the
  backing tracks on, and those of the scale and chord sheets, which play through the engine (`ui/phrase`), may open the
  web's audio device (`Metronome.setStartable`).
- A click that stops on its own is a snackbar naming why.
- M and T act under no dialog or menu and with no field typed into, only on a held key's first press. Never Space,
  which a focused button takes as its press, but on the Backing screen, where the app's root takes Space in the preview
  pass so it plays and stops the backing whatever is focused.

### The panel and the song's tempo chip

- **The tab's header is the panel**: play / stop at the end because the phone is held there. A lit beat also swells,
  since in the light theme an accent at rest is already half the lit color.
- **A song's click is in its dock** (`screens/songDetails/dock`). Nothing about it is a preference. Performance mode
  keeps play / stop; its number opens nothing.
- **The navigation's Metronome icon swings for the tab's own click only** (`isMetronomeTabClickOf`, tested; one a
  backing joined too), never a song's or the Backing screen's. It tints from 32 cached filters keyed on its two colors,
  never a second draw at the pulse's alpha (sRGB, not `lerp`'s Oklab).

### Accents

- Tapped on the beat row for whatever the click plays for: on the tab, the signature's; on a song, that song's own, by
  signature (`UserPreferences.beatLevels`, tested), so a song whose 8/8 is 3+3+2 changes no other song.
- A song's own win, apply wherever it is opened from (the bar is the song's, not a set's reading), are renamed, deleted,
  and synced with it, and **are removed once tapped back to the signature's**, so the song follows the tab again.
- Each beat's whole column takes the press, not the block (a sliver at a muted beat).

### Tempo and time changes inside a song

- **A later `{tempo}` or `{time}` is a change from where it stands**, a read-only line of the page forcing no page or
  column (layout: `songView/model/CLAUDE.md`). In pages a playing click plays what the
  screen's first played line is under, from beat one of the next bar (`timingIndexOf`, tested): a page is read from its
  top, so the click is right on arrival and never ahead of the band. Never a vote of the screen's lines, which opened a
  song with a 5/4 intro in its verses' 4/4; a change further down the screen is one press of its line's button away.
- **A metronome button after every timing line sets the click to it**; it neither starts nor stops the click. The pick
  holds for its screen only: in pages until the song settles anywhere else, in one column until the reading line comes
  under another change. The line the click follows is marked, picked or not: the
  others and their buttons fade to 60 %. None in an import's preview, which has no click.
- **While the song's backing is heard, the bar heard decides**, over the screen and a pick alike, and nothing can be
  picked: the backing plays the file's own tempo and time at every bar.
- **In one column no page says where the reader is**, so the click follows the line being played, a third down what can
  be read (`timingIndexAtReadingLine`, tested): it changes as the change's line comes to it, by hand or scrolling by
  itself, never only once that line leaves the top. The song's end is under its last change, which the reading line
  never reaches; a song that fits the screen stays in its opening. Auto scroll paces each stretch by its own bars
  (`autoScroll/CLAUDE.md`).
- **Until that bar ends the screen shows what is heard**: the beat row draws the playing bar, with its own accents where
  its signature differs, and ignores taps, since the accents would be written for the wrong song.
- Stepper, setlist entry, and library override still hold one number, the opening tempo; a later tempo keeps its ratio
  to the file's opening one (120 → 60 played at 110 is 55), so nothing new is stored.
- **With the Metronome feature off none of it is on the page**: no line; only auto scroll's pace still
  follows the changes (`autoScroll/CLAUDE.md`). A later `{key}` is only read past.
