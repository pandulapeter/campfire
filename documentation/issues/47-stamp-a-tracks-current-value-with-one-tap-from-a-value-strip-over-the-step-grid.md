<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Write a track's current value into a step with one tap, the value picked on a strip of tokens over the step grid

**Kind:** ux  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepStamps.kt` (new),
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepValueStrip.kt` (new),
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepTrackCells.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepTrackHead.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingStepGrid.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingGroovePart.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingEditedGroove.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGrid.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGridMetrics.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/CLAUDE.md`,
`presentation/design-system/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/controls/SegmentedChoice.kt`,
`presentation/design-system/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/controls/CLAUDE.md`,
all 15 `presentation/resources/src/commonMain/composeResources/values*/strings.xml`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepStampsTest.kt` (new),
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGridTest.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingValueStripTest.kt` (new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingFlowTest.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingGroovesTest.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingFeelTest.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingSectionGroovesTest.kt`
**Challenged:** amended — a pick from a cell's list (and a screen reader's action) now sets that one step only and leaves the track's current value alone, so a one-off value no longer turns every later tap into it; the strip's segments get 2 dp side padding, since `m` (0.89 em) does not fit a 29.8 dp segment at 200 % with the inline 6 dp even at 75 %; `describe` is read in composition, not inside `semantics {}` (a `@Composable` call there does not compile); the strip changes kinds in place, without `AnimatedContent`'s fade and resize; option (A)'s cost of a tap on another track writing a value not on screen is stated, with the variant that avoids it.

Apply after plans 20, 21, 22, 41, 42, and 44 (same lane: they change `BackingStepGrid.kt`, `StepGrid.kt`,
`StepTrackCells.kt`, `StepTrackHead.kt`, `StepGridMetrics.kt`, and `StepGridFooter.kt`); plan 48 builds on this one.

## Problem

The owner: "The popup menu currently where people have to search for Whole chord / rest / root / etc for every beat is
too cumbersome."

Every cell of a melodic track opens, on every tap, a dropdown of up to eleven rows (`StepTrackCells.kt`, `StepCell`):

```kotlin
onClick = if (isDrum) ({ onChanged(::drumStepTapped) }) else open,
onLongClick = open.takeIf { isDrum && !isDesktopPlatform },
…
) { select ->
    val current = stepChoiceOf(step, instrument)
    stepChoicesOf(instrument).forEach { choice ->
        RadioListItem(
            modifier = Modifier.width(STEP_MENU_WIDTH),
```

`stepChoicesOf` (`StepGrid.kt`) is Rest, Root, Third, Fifth, Seventh, Octave, Whole chord, Held chord, Hold, and on a
strummed track (`STRUMMED`: guitar, ukulele, mandolin, banjo) Upstroke and Muted stroke after Whole chord. The menu is
240 dp wide and on a 360 × 640 dp phone shows six and a half rows over the grid
(`/private/tmp/claude-501/s/645932374384/scratchpad/ux/b-light-09-step-menu.png`): Whole chord is half under the
menu's edge, and Held chord, Hold, Upstroke, and Muted stroke need a scroll. Every sounding step is two taps, most of a
guitar's three. Only a drum's tap writes at once (`drumStepTapped`), its accent a long press away.

Tap counts, each from New groove (no track, 4/4, one bar, quarters) on a 360 × 640 dp phone, today (scrolls apart):

| Groove | Today | With this plan |
| --- | --- | --- |
| Boom-chuck: bass `R · 5 ·`, guitar `· x · x`, kick on 1 and 3, snare on 2 and 4 | 20 taps, 4 scrolls | 17 taps, 2 scrolls |
| Rock: kick, snare, hats on every eighth, two bars (bar 2's kick one step more), a snare fill | 41 taps (29 doing bar 1 first and lengthening after) | 41 (29): drums already take one tap |
| Strum `D-DU-UDU` twice a bar at sixteenths on a guitar (`x · x u · u x u` ×2) | 28 taps, 13 scrolls | 17 taps, 1 scroll |

(Adding a track is two taps, and Bass and Guitar are the 15th and 16th of the 24 instruments, a scroll each; the
remaining scrolls are those.) The strum's twelve sounding steps cost 24 taps and 12 scrolls today and 13 taps with
the strip: six whole chords as they come, one tap on `u`, six upstrokes.

**Decision needed:** how should a melodic cell be filled quickly?
- **(A) A value strip, recommended (this plan).** A row of the track's tokens over the grid, the current one marked; a
  tap on a cell writes the current value, a tap on a cell already holding it makes it a rest (the one-tap model drums
  have today). One tap per step, one more per change of value; the strip also teaches the tokens. Costs a row of
  48 dp over the grid and a tinted head naming the track it serves. Its one blind spot: the strip shows one track's
  value, so a tap on another track's cell writes that track's own current value before it is on screen (its default,
  unless a value was picked for it earlier in the visit), the strip then switching to it; Undo takes it back. The
  variant **(A′)**, a first tap on another track only selecting it, never writes an unseen value but costs a tap at
  every change of track (Boom-chuck written bass, guitar, kick, snare: three more), and a tap that sometimes writes and
  sometimes does not is its own surprise. (A) as written is recommended: the default is what a first tap on a track
  almost always wants (a hit, a root, a whole chord).
- **(B) A compact keypad popup** of the tokens in two rows beside the cell, in place of the list. No scroll, but still
  two taps per step and a popup covering the rows above or below on every tap; it shortens the search, not the
  repetition, so the strum's twelve steps stay 24 taps (28 in all, no scroll).
- **(C) A tap repeats the track's last value**, no strip. Cheapest to build (no new row), but the value a tap writes is
  hidden until it lands, and every other value stays behind a long press: the strum's six upstrokes are a long press,
  a pick, then five taps, and a first-time user meets a melodic tap that writes something they never chose.
- **(D) Drag to paint** across cells. The rows scroll sideways under a drag (`bounceHorizontalScroll`, one shared
  `ScrollState`); painting needs that drag, so it either ends the sideways scroll on touch or needs a mode switch, and
  it breaks the "no scroll event hijacking" ruling. Not recommended.

## Fix

What changes against the orchestrator's sketch, and why:
- **The strip sits over the rows, not under them.** A rock groove with a fill is seven rows; under them the strip falls
  at about y = 500 dp on a 360 × 640 dp phone, under the floating Backing pill
  (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/b-light-01-first.png`, the pill at y ≈ 510–555), and far
  from the first rows. Over the rows it is always just under the groove's pills, the same distance from the first
  row whatever the groove holds, and it never touches the footer that plan 41 wraps.
- **It is the app's segmented row (`SegmentedChoice`, inline), not loose chips**: the segments share the width, at most
  48 dp each, so a strummed track's eleven tokens fit one row at 360 dp (29.8 dp each) and a drum's three stay 48 dp
  each; no row of it scrolls. A token is one glyph, so its segment takes 2 dp of side padding, not the inline 6 dp:
  measured on the bundled Inter Medium, `m` is 0.89 em, 18.7 dp at `labelLarge` × 200 % shrunk to `SegmentedChoice`'s
  75 %, which the 16.8 dp left by 6 dp padding cuts to an ellipsis; with 2 dp it has 24.8 dp, enough at full size
  (24.9 dp) after a hair of shrinking. The segments are narrower than the grid's 33 dp cells, as both are narrower than
  48 dp; Material's `SegmentedButton` keeps its 48 dp minimum touch target by Compose's touch-bounds expansion, the
  nearest segment taking a touch between two.
- **It mirrors in Hebrew**, as the footer does: it is a choice, not time, so only the rows stay left to right.
- **The head of the track it serves is tinted**, since the strip has no room for the track's name.
- **The strip alone sets what a tap writes.** A pick in a cell's long-press list (or a screen reader's action on a
  cell) writes that one step, as today, and selects its track, but leaves the track's current value as it was: the list
  is the way to a value used once (`R R R R | R R R 3`: three taps, then a long press and Third on step 8, and the next
  bar's taps are roots again), the strip the way to a run. Were the list's pick to become the current value, a one-off
  would turn every later tap on the track into it until the strip was set back.
- **The memory is per track by identity, not by index**: a fill switched on inserts a track and would shift every
  index after it.

### 1. The rule and the memory, pure (`StepStamps.kt`, new, with the KDoc's why)

```kotlin
/** A track as the strip remembers it: by what names it, so a fill inserted or a track removed shifts no memory. */
internal data class StepTrackKey(val written: String, val name: String?, val sameInstrumentBefore: Int, val isFill: Boolean)

internal val StepGridTrack.key get() = StepTrackKey(written, name, sameInstrumentBefore, isFill)

/** What a tap writes before any pick: a hit on a drum, the root on a bass, the whole chord on everything else. */
internal fun defaultStampOf(instrument: BackingInstrument?): BackingStep = when {
    instrument?.isDrum == true -> BackingStep.Hit(isAccent = false)
    instrument == BackingInstrument.BASS -> BackingStep.Note(BackingRole.ROOT)
    else -> BackingStep.Hit(isAccent = false)
}

/**
 * What a tap makes of [old] with [stamp] current: a rest where the cell holds the stamp already, else the stamp (a cell
 * holding another value is written over). A drum's plain hit takes any hit for its own, so a tap on an accent rests it
 * as `drumStepTapped` did.
 */
internal fun stampedStep(old: BackingStep, stamp: BackingStep, instrument: BackingInstrument?): BackingStep {
    val holds = if (instrument?.isDrum == true && stamp == BackingStep.Hit(isAccent = false)) old is BackingStep.Hit else stepChoiceOf(old, instrument) == stamp
    return if (holds) BackingStep.Rest else stamp
}
```

`StepStamps`, a `@Stable` class (snapshot state only, so the plain unit tests can drive it):
- `private val stamps = mutableStateMapOf<StepTrackKey, BackingStep>()`, `private var selected by mutableStateOf<StepTrackKey?>(null)`.
- `fun stampOf(track: StepGridTrack): BackingStep` = the remembered value where it is one of `stepChoicesOf(track.instrument)`,
  else `defaultStampOf(track.instrument)`.
- `fun selectedIn(grid: StepGrid): StepGridTrack?` = the editable track (`bars != null`) whose key is `selected`, else the
  first editable track, else null (no strip, no tint).
- `fun touch(track: StepGridTrack)` sets `selected` (an equal key writes nothing, so nothing recomposes): a cell tapped,
  or a value picked from a cell's list or a screen reader's action.
- `fun pick(track: StepGridTrack, stamp: BackingStep)` remembers the value and selects the track: the strip's pick only.
- Accepted: the key counts tracks of one instrument before it (`sameInstrumentBefore`), so removing the first of two
  guitars hands the second the first one's remembered value (both guitars, so it is still a guitar's value).
- `@Composable internal fun rememberStepStamps(groove: String?) = remember(groove) { StepStamps() }`.

Remembered by the groove's name, for as long as the groove part is composed: per track and per visit, never written into
the file (the format has nothing for it) and not a preference (a value picked for one groove means nothing for the next).
Picking another groove starts from the defaults.

Delete `drumStepTapped` from `StepGrid.kt`; its tests move to `stampedStep` (below).

### 2. The holder's place: `BackingEditedGroove`

All three hosts (the Backing screen and the song editor's Visual pane through `BackingWorkbench`, song details' groove
sheet through `SongGrooveSheet`) build the grid through `BackingEditedGroove`, so the holder lives there:
`val stamps = rememberStepStamps(style?.name)`, passed to `BackingGroovePart(…, stamps = stamps)` and on to
`BackingStepGrid(…, stamps = stamps)` (plan 48 hands it to the track sheet too).

### 3. The strip (`StepValueStrip.kt`, new)

```kotlin
@Composable
internal fun StepValueStrip(
    modifier: Modifier = Modifier,
    track: StepGridTrack,
    stamp: BackingStep,
    onPicked: (BackingStep) -> Unit,
)
```

- `SegmentedChoice(isInline = true, shouldApplyPadding = false, labelSidePadding = 2.dp, options = stepChoicesOf(track.instrument).map { it to stepMarkOf(it) }, selected = stamp, describe = { stepChoiceNameOf(it, isDrum) }, onSelected = onPicked)`.
  The tokens are `stepMarkOf`'s, the cells' own: `·  R  3  5  7  8  x  ~  -` (melodic), with `u  m` after `x` on a
  strummed track, `·  x  X` on a drum.
- Width: `modifier.widthIn(max = STRIP_SEGMENT_MAX_WIDTH * choices.size)` (`StepGridMetrics.kt`: `internal val STRIP_SEGMENT_MAX_WIDTH = 48.dp`),
  at the start edge. At 360 dp the room is 328 dp: melodic 36.4 dp a segment, strummed 29.8 dp, drums 144 dp in all.
  A wide window: 432 dp or 528 dp at most, inside plan 44's 560 dp.
- Semantics: the row is a `selectableGroup()` (Material's row already is), with
  `semantics { contentDescription = textResource(Res.string.backing_step_strip, trackNameOf(track)) }`; each segment says
  "Root (R)" and its selection (the `describe` below).
- Between kinds (a drum's three, a melodic nine, a strum's eleven) the strip changes in place, with no transition of its
  own: the tap that switched it lands in the grid, and the head's tint (animated, step 6) says which track it now
  serves. No `AnimatedContent`: a fade over a resize is the size animation and crossfade the owner's motion rulings
  turn down (`staged-motion-not-crossfade`). A new value within a kind is Material's own selection change. Its first
  appearance (the first track added to New groove) and leaving (the last editable track removed) are an
  `AnimatedVisibility` (fade and expand vertically), the rows under it moving down as a change the user made. Nothing
  else moves.

`SegmentedChoice.kt` gains two parameters, both null by default so that its other callers (the preferences pages, the
metronome's choices, the export options, the editor's bar, the chart sheets, the groove picker, the song filters, the
lookup) are unchanged:
- `describe: (@Composable (T) -> String)? = null` (inline and full rows alike): where given, each segment reads
  `val description = describe(value)` in composition (a `@Composable` call cannot stand inside `semantics {}`), is
  wrapped in `CampfireTooltip(label = description)` (a mouse resting on it, a long press on touch: the word for a
  token), its label `Text` takes `Modifier.clearAndSetSemantics {}`, and the button
  `Modifier.semantics { contentDescription = description }`, so a screen reader hears "Fifth (5), selected" rather than
  "5". Material's `SegmentedButton` puts `weight(1f)` on itself: give the tooltip's box the `weight(1f)` (through the
  row's scope) and the button `fillMaxWidth()`. Material also raises the checked or pressed segment's `zIndex` so its
  border is drawn over its neighbours'; inside a box of its own that no longer orders it among the segments, so give
  the box `Modifier.zIndex(if (value == selected) 1f else 0f)`, and check in a render that the connected borders still
  meet (they overlap by the outline, `Arrangement.spacedBy(-1.dp)`).
- `labelSidePadding: Dp? = null`: where given, the segments' start and end content padding (the vertical padding stays
  Material's, so the row keeps its height); else `INLINE_CONTENT_PADDING`'s 6 dp inline and Material's own otherwise.
  The check-mark arithmetic (`hasRoomForCheckMarks`) takes the padding used.
Note both in `controls/CLAUDE.md`'s `SegmentedChoice` line.

### 4. The grid (`BackingStepGrid.kt`)

Inside the `Column` of the rows, before the first `StepGridRow`:

```kotlin
val selected = stamps.selectedIn(grid)
AnimatedVisibility(visible = selected != null, …) {
    selected?.let { track ->
        StepValueStrip(
            modifier = Modifier.padding(bottom = 8.dp),
            track = track,
            stamp = stamps.stampOf(track),
            onPicked = { stamp ->
                println("Backing step value picked")
                stamps.pick(track, stamp)
            },
        )
    }
}
```

(keep the last shown track while it leaves, as `StepGridFooter`'s `ShownResolutions` does). Each `StepGridRow` gains
`stamp = stamps.stampOf(track)` and `isSelected = track.index == selected?.index`, and its cell callback selects the
track before it edits (a tap, a list's pick, and a screen reader's action alike, none of them changing the current
value):

```kotlin
onCellChanged = { bar, step, change -> stamps.touch(track); onCellChanged(track.index, bar, step, change) },
```

**Plan 20's skipping stays**: `stamp` is a `BackingStep` (data classes and objects, equal while unchanged), `isSelected`
a `Boolean`, the lambdas capture `stamps` (one remembered `@Stable` instance) and `track` (plan 20's `@Immutable`, equal
while unchanged), so a tap re-composes the edited row, the strip only where the selection or value changed, and the
two heads whose tint moved. A stamp never changes the stamp itself, so a run of taps on one row leaves every other row
skipping. Grep that no new `State` is read in a row's composition.

Where the strip sits, at 360 × 640 dp:
- **Backing screen**: under the groove's pills (and the groove chips, where shown), over the first row: with Boom-chuck
  about y = 156–196 dp (Material's 40 dp row and the 8 dp under it), the rows moving 48 dp down, the first at about
  y = 204; nothing is pinned, the strip scrolls with the page. Seven rows (Rock with a fill) then end at about y = 540,
  the last under the floating Backing pill (y ≈ 510–555) until scrolled, as a seven-row grid is today one row higher.
  At 200 % (Hungarian, `/private/tmp/claude-501/s/645932374384/scratchpad/ux/b-hu200-01-first.png`, the pills at
  y ≈ 120–160) the strip takes about 56 dp, plan 41's swing line another 56 at eighths, so the first row starts at
  about y = 290: on screen, with no keyboard involved.
- **Song editor's Visual pane**: the same, inside the groove part, so only while the groove is unfolded (`GrooveFold`).
- **Song details' groove sheet**: the same, in the sheet's scrolling content (its `contentPadding` is `PaddingValues()`,
  so the strip gets the same 328 dp); the sheet's pinned height (header and transport) is unchanged, and the sheet has
  no text field, so no keyboard shares its height. Its scrolling content then reads Starting point (and the swing),
  the groove chips, the strip, the rows: at 100 % the first row about 200 dp under the sheet's pinned part; at 200 %,
  the chips wrapping and the swing on a line of its own, about 300 dp under it, near the window's bottom on a
  360 × 640 dp phone but on screen. Check this one in a render at 200 % while implementing.

```
 Groove · New groove
 ( New groove ) ( 4/4 )
┌───┬───┬───┬───┬───┬───┬━━━┱───┬───┬───┬───┐
│ · │ R │ 3 │ 5 │ 7 │ 8 ┃ x ┃ u │ m │ ~ │ - │   Guitar's values, x current: 11 × 29.8 dp
└───┴───┴───┴───┴───┴───┸━━━┹───┴───┴───┴───┘
  Bass     [ R ][ · ][ 5 ][ · ]
▐Guitar▌   [ · ][ x ][ · ][ x ]                head of the strip's track tinted
  Kick     [ x ][ · ][ x ][ · ]
 (+ Add track)          ( Quarters ) ( 1 bar )
```

A drum selected: `┃·┃ x ┃ X ┃` (3 × 48 dp, at the start edge); in Hebrew the strip starts at the right, the rows still
at the left.

### 5. The cells (`StepTrackCells.kt`)

`StepTrackCells` gains `stamp: BackingStep`, handed to each `StepCell`:
- **Tap** (click, Enter, Space): `val next = stampedStep(step, stamp, instrument); if (next != step) onChanged { old -> stampedStep(old, stamp, instrument) }`
  for every track, drums included (with their default, a hit, behaving exactly as `drumStepTapped` did). The change stays
  a function of the step it lands on, so two quick taps on a cell read each other's edit; a tap changing nothing (a rest
  stamped on a rest) writes nothing and leaves no undo step.
- **Long press** (touch platforms), **right click**, and **Shift + F10 / the Menu key** open the list on every track, not
  only drums: `.onContextClick(open)` and `onLongClick = open.takeIf { !isDesktopPlatform }` without the `isDrum`
  condition. The list is today's (words and tokens, the cell's own value marked); a pick writes that step where it
  differs (`if (choice != current) onChanged { choice }`, which selects the track through the row's callback) and
  logs `println("Backing step picked from the list")`; the track's current value, the strip's, is left as it was.
- **Screen reader**: `onClickLabel = stringResource(Res.string.backing_step_set, stepDescriptionOf(stampedStep(step, stamp, instrument), isDrum))`
  ("Set to Root", "Set to Rest" on a cell already holding it) on the `combinedClickable`; the choices as
  `customActions` on every cell (`rememberDrumChoices` becomes `rememberStepChoices(choices, isDrum)`, the `if (isDrum)`
  around it dropped), each writing that step as the list does. Every value stays reachable without the strip (the list
  and the actions), and the strip's segments are reachable on their own (each a selectable segment, before the rows in
  focus order). The description and state stay (`backing_track_step`, `stepDescriptionOf`).
- **Keys**: no key of its own. A focused cell's Enter or Space writes as a tap does, Shift + F10 or the Menu key opens
  its list, as a drum cell's do today; the screen's M, T, Space, arrow, and undo keys are not touched, and nothing
  binds a letter to a value (it would collide with them and with no keyboard on a phone).
- **Desktop hover**: the cell's hover indication, as today; no tooltip per cell (dozens would flicker past the pointer).
  The strip's segments name themselves on hover.
- The class KDoc and `STEP_MENU_WIDTH`'s stay; update the file's KDoc ("A tap writes the track's current value…").

### 6. The head (`StepTrackHead.kt`)

`isSelected: Boolean`: the head's clipped box draws `MaterialTheme.colorScheme.secondaryContainer` behind it
(`background` before `clickable`, inside the `clip`), the name in `onSecondaryContainer`, the color animated
(`animateColorAsState`, `fastEffectsSpec`), as the user's tap causes it. The silenced fade stays on the text. Its
action and semantics are unchanged (the strip's label names the track for a screen reader).

### 7. What the strip shows

- **Before any track is touched**: the first editable track's values with its default current, its head tinted, so a
  first-time user sees the legend at once (Boom-chuck: the bass, `R`).
- **A track the grid cannot edit** ("not editable here") is never the strip's: it has no cells to tap. With no editable
  track (New groove's empty grid, or only locked ones) there is no strip and no tint.
- **A tap on another track's cell** writes that track's own current value at once (its default, or what was picked for
  it on the strip) and makes the strip that track's: no tap is spent selecting, and undo is one press away. This is
  the one write whose value is not on screen before it lands (the Decision's (A′) avoids it at a tap per change of
  track).
- **A cell holding what the strip cannot show** (a drum's hold, an accent on a melodic track, an upstroke written on a
  bass): `stampedStep` compares the cell's choice (`stepChoiceOf`, null for none of the track's), so the tap writes the
  current value over it, as a list's pick does; a step this version cannot read never has a cell (its track is "not
  editable here").
- **An instrument changed** on the track sheet makes a new key: the default again (bass to guitar too, though a guitar
  could play the remembered `R`: one rule, and the strip shows it).
- **Kept while** the groove part stays composed: a track added, removed, or given a fill, undo and redo. **Forgotten
  when** another groove is edited (another name), the song editor folds the groove, or the groove sheet closes.

### 8. Undo, breadcrumbs, strings

- Each written cell is one undo step, as a cell edit is today (`edits.changeStyle` without `merge`); a strip pick is
  not an edit, so Undo leaves the current value alone.
- Breadcrumbs: `Backing step edited` for every cell written (unchanged, `BackingGroovePart`), `Backing step value
  picked` (strip), `Backing step picked from the list` (long press list): kinds only, never the value, as the workbench
  rule says ("never what a cell holds").
- Strings, translated into all 15 `strings.xml` next to `backing_step_choice`:
  - `backing_step_strip`: "Step value for %1$s" (read with `textResource`: a track's name can be the file's).
  - `backing_step_set`: "Set to %1$s".
  No string names an input device.

### 9. Docs (`ui/workbench/CLAUDE.md`)

Replace the "A cell opens a dropdown" bullet: a tap writes the track's current value, a tap on a cell already holding
it rests it; the value strip (`StepValueStrip`, over the rows, the tokens of the track last touched, the first editable
track's at first, its head tinted, mirrored with the app as the footer is, segments at most 48 dp) sets each track's
current value (`StepStamps`, per track by its key and per groove, never written); a long press, right click, or
Shift + F10 opens the list of words and tokens on every track, a pick there writing that step alone (the current value
is the strip's only); screen readers get every choice as an action and "Set to …" as the click label. In the Hebrew bullet add the strip to what
keeps the app's direction; in Breadcrumbs add the two new lines.

## Tests

**Unit, `StepStampsTest.kt` (new)**, `commonTest`:
- `stampedStep`: on a bass with Root current, a rest becomes Root, Root becomes a rest, a Fifth becomes Root, a hold
  becomes Root; Rest current makes anything a rest and a rest stays a rest (equal, so nothing is written); on a melodic
  track an accent hit counts as the whole chord (Whole chord current rests it); on a drum with a hit current a rest
  becomes a hit, a hit and an accent become rests, a hold becomes a hit (the old `drumStepTapped` cases, moved from
  `StepGridTest`); with Accent current a hit becomes an accent and an accent a rest.
- `defaultStampOf`: kick and hat a hit, bass Root, guitar, keys, and pad the whole chord.
- `StepStamps`: `selectedIn` is the first editable track before any touch and skips a locked one (a track of an unknown
  instrument first); a pick on the guitar is kept while a fill is switched on before it (a grid with the fill inserted,
  same key) and while the bass before it is removed; a value not among the track's choices (an upstroke remembered,
  then the key's instrument read as bass — build the key by hand) falls back to the default; with no editable track
  `selectedIn` is null.

`StepGridTest.kt`: the "two quick taps read each other's edit" test uses `{ stampedStep(it, BackingStep.Hit(isAccent = false), BackingInstrument.KICK) }`
in place of `::drumStepTapped`; the `drumStepTapped` assertions move as above.

**UI, `BackingValueStripTest.kt` (new)**, `runAppTest` on the Backing screen (Boom-chuck):
- The strip offers the bass's nine values with "Root (R)" selected (`hasContentDescription(…) and isSelected()`); a click
  on bass step 3 makes it Root (its state description), a second click a rest; selecting "Fifth (5)" then clicking
  step 3 makes it Fifth; Undo puts the rest back and the strip still has Fifth selected.
- A click on guitar step 1 makes it Whole chord and the strip the guitar's eleven values ("Upstroke (u)" among them,
  "Whole chord (x)" selected).
- The bass step's `OnClick` label is "Set to Fifth" after the pick, "Set to Rest" on a cell holding a Fifth.
- At `TestWindow.PHONE` with `TestAppearance(textScale = 2f)`, a guitar selected: every segment's bounds are inside the
  window and share one top (one row).
- In Hebrew (`TestAppearance(language = AppLanguage.HEBREW)`): the strip's first segment (Rest) is right of its last,
  while bass step 1 is still left of step 2.

**UI, rewritten to the new model** (a tap no longer opens the list):
- `BackingFlowTest`, "a melodic cell picks its role from a dropdown and a drum cell toggles …": rename to "a melodic
  cell takes the strip's value and a drum cell toggles a hit with its accent a long press away"; select "Third (3)" on
  the strip, click bass step 1, assert Third; the kick half stays as it is.
- `BackingFlowTest`, "Shift F10 opens a focused drum cell’s dropdown …": keep, and add the same for a focused bass
  cell (Shift + F10, pick Third, its state Third; the strip still has Root selected, and Enter on bass step 2 then
  writes Root).
- `BackingFlowTest`'s two tests that click a bass cell and pick Third (the built-in pick and undo test, around
  `onNode(bass).performTouchInput { click() }` then `tap(hasText(string(Res.string.backing_step_choice, third, "3")) …)`,
  and "Ctrl Z in the typed tempo leaves the draft alone"): open the list with `longClick()` (the second runs on
  `TestWindow.DESKTOP` impersonating Windows, where there is no long press: focus the cell and press Shift + F10, the
  path the drum test already drives there), then pick Third as before.
- `BackingFlowTest`, "time runs from the left on the Backing screen in Hebrew": `step(2).performTouchInput { longClick() }`
  in place of `click()` before the dropdown's layout check.
- `BackingGroovesTest`: `editFirstBassStep()` and the test clicking bass step 2 then Third: `longClick()` then Third.
- `BackingFeelTest`, "a strummed track’s cell picks an upstroke from its dropdown": `longClick()` on guitar step 2, then
  Upstroke as before (the stored line still `guitar: x u x . x . x .`); add that a click on guitar step 4 then writes
  the whole chord (`guitar: x u x x x . x .`): the list's pick was that step's alone, the strip's value is the
  guitar's default.
- `BackingSectionGroovesTest`: `longClick()` on the first bass step, then Third.

Run `./gradlew desktopTest` for `:presentation:song-view` and `./gradlew :tools:screenshots:test --tests '*.screens.backing.*' --tests '*.screens.songEditor.EditorBacking*' --tests '*.screens.songDetails.SongBacking*'`.
