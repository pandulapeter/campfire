<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Undo and redo the Backing screen's edits, and mark a built-in style picked only while the draft still plays it

**Kind:** product  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingDraft.kt`,
its `BackingDraftTest.kt`, `presentation/music/.../ui/backing/BackingTrackMix.kt` (and its test),
`presentation/music/.../ui/metronome/MetronomeController.kt`,
`presentation/feature-backing/.../screens/backing/BackingScreen.kt`, `BackingSettingsRow.kt`, `BackingChordLaneHost.kt`,
`presentation/design-system/.../components/shortcuts/KeyShortcut.kt`, `ShortcutDescriptions.kt` (if needed), their
`ShortcutListingTest.kt`, `presentation/shell/.../ui/AppShortcuts.kt`, `presentation/shell/src/wasmJsMain/.../ui/SearchShortcutEffect.kt`,
`presentation/state/.../ui/messages/Message.kt` (and where messages are worded), `values*/strings.xml`,
`BackingFlowTest.kt`, both `CLAUDE.md` files of the screen and `ui/backing/CLAUDE.md`
**Challenged:** amended — the controls row cannot hold two buttons at 360 dp (71 dp free, 84 dp needed even overlapped;
computed below), so the recommendation is now the keyboard plus an Undo snackbar after the edits that throw work away;
one `undoBacking` / `redoBacking` in `MetronomeController` serves the keyboard and the snackbar and keeps the session
mix aligned (a removed track's place given back, not the whole mix cleared); the keys are refused while a value is
typed (the tempo pill's field) and an undo ends a merge; the Backing shortcut group is plan 11's; the picker's marking
is split out as an independent step.

**Decided (owner, 2026-12-07):** Undo and Redo are buttons on the click's pill (`BackingPill` in `BackingControls.kt`,
the `FloatingPill` holding the click and the Preferences), before the click, with the editor's icons and labels, each
disabled while it has nothing to do, plus the keys. No snackbar, so none of its five strings. Where the row cannot
hold the four-button pill beside the whole tempo stepper (a 360 dp phone), the `TempoStepper` gives up its minus and
plus and keeps its value, which is typed or tapped; decide the width at which it does by the row's own arithmetic
(measure the pill and the stepper, no fixed breakpoint guessed), animate the change as a resized window's, and cover
both widths in `BackingFlowTest`. The pill is shared tab chrome (`rememberSharedTabChrome`, `TabChromeContent.CLICK`):
check that a tab swap still morphs it. This replaces the plan's "where the buttons go" options; the stack, the
merging, the session mix, the keys, and the picker's marking stand as written.

## Problem

Nothing on the screen can be undone, and three edits throw work away: a style pick replaces every track with no
confirmation (`onStylePicked` → `BackingDraftText.withStyle`), "1 bar" cuts bar 2 of every track
(`withPatternBars`: `List(bars) { bar -> pattern.bars[bar % pattern.bars.size] }`; a probe showed 2 → 1 → 2 bars
leaves bar 2 a copy of bar 1), and Remove track or bar. The picker also marks an edited style as the built-in:
`isSelected = builtIn.name == style?.name` (`BackingSettingsRow.kt`), so nothing hints that "Rock" was changed.

## Fix

Needs plan 20 (`BackingDraft.update(change)`) and plan 11 (`ShortcutScope.BACKING`); carry it out after 21 and 23.

1. **The stack** in `BackingDraft` (the one writer of the draft, held by `MetronomeController`, which the keyboard path
   and the screen both reach): `update(change, merge: Any? = null)` pushes the text before onto an undo stack when it
   writes, and clears redo. An edit whose non-null `merge` equals the previous edit's makes no new entry: tempo
   (`"tempo"`, steps, a typed tempo, and Tap alike), key steps (`"key"`), and the time signature sheet's picks in one
   opening (a key object made when the sheet opens; plan 21 already keeps one per opening). An undo or redo ends the
   merge, so a tempo step after an undo is an entry of its own. `undo()` / `redo(): String?` move the current text
   between the stacks, write it with `preference.set` (no `withKeyNamed`: the text was already written once), and
   return it; `canUndo` / `canRedo: StateFlow<Boolean>`. **50 entries**, the oldest dropped. **In memory only**: it
   survives switching tabs and leaving the screen, not a restart; the stored draft is what survives that, and an empty
   stack over it is consistent. Mute, solo, and volume are not in it (never written).
2. **One way in, in `MetronomeController`**: `undoBacking()` / `redoBacking(): Boolean`, used by the keys and the
   snackbar alike, so the mix rule lives once: take the text from the draft, align the session mix
   (`backingPlayer.updateTrackMix`), then `backingPlayer.update(text)` (heard from the next beat, the loop keeping its
   place, as every edit). The mix rule, comparing `BackingDraftText.styleOf` before and after: another style name →
   clear the mix (as a style pick does); the same name with one track more or fewer → insert or drop a plain level at
   the first index where the two track lists differ (`BackingTrackMix.withTrackInserted(index)` beside the existing
   `withoutTrack`), so an undone Remove gives the other tracks their mutes back where they were; otherwise keep it.
   Breadcrumbs "Backing edit undone" / "redone" (by key or by the snackbar, never what changed).
3. **The keys**: `UNDO`, `REDO`, and `REDO_ALTERNATE` get `alsoIn = setOf(ShortcutScope.BACKING)` (plan 11's group,
   described by the existing `song_editor_undo` / `song_editor_redo`). `appShortcutOf` maps them to
   `AppShortcut.UndoBacking` / `RedoBacking`, performed only while the top destination is
   `CampfireDestination.Backing`, `isUncovered`, and **no value is typed** (`!overlayState.isValueBeingTyped &&
   !overlayState.isTextBeingTyped`, as the tuner's key checks): the tempo pill's typed entry is a text field, and the
   root's `onKeyEvent` only hears what it leaves, so the guard keeps Ctrl / Cmd + Z for the field's own undo whether it
   consumes it or not. Otherwise not consumed (the editor's fields hear their own first). On the web,
   `SearchShortcutEffect` also prevents the default of Ctrl / Cmd + Y while the Backing screen is on top and no value is
   typed (Cmd + Y opens the history on a Mac); Ctrl / Cmd + Z has no browser default outside a field.
4. **Touch**: see the decision. With the recommended option, a `Message` with the action Undo (calling `undoBacking`)
   is sent after a style pick, the time signature sheet closed with a change, "1 bar", Remove track, and Remove bar, the
   only edits that throw work away; a cell, a tempo, or a key step is undone by the next tap.
5. **The picker** (independent of the stack; may land first, beside plan 24, which edits `StylePicker` too):
   `isSelected = builtIn.normalized() == style` (`styleOf` is normalized, and `BackingDraftTextTest` already proves a
   picked style reads back as `normalized()`). An edited or refitted style marks none, and picking that built-in again
   is the reset.

**Decision: how undo is reached by touch.** Computed from `BackingControls.kt` at 360 dp: the row is padded 16 dp at the
start and `NEW_ITEM_BUTTON_END_INSET` (8 dp) at the end, leaving 336 dp; `TempoStepper` without a reset is two 36 dp
buttons (`STEPPER_BUTTON_LENGTH`), a 44 dp value (`STEPPER_VALUE_MIN_WIDTH`), the 1 dp divider, and Tap's 24 dp padding
and 20 dp icon, 161 dp; the click toggle is an M3 icon button, 40 dp drawn in a 48 dp touch target; 8 dp; play 48 dp.
That leaves **71 dp**, against 96 dp for two icon buttons, or 84 dp overlapped once by `ACTION_BUTTON_OVERLAP` (12 dp),
or 72 dp overlapping the click toggle too, with no gap left before the tempo pill (and less at a larger font, which
widens the tempo's value). The settings row would squeeze the style pill to about 45 dp beside the time signature and
key pills; the footer under the rows already holds Add track and the pattern choice side by side.
- (recommended) **An Undo snackbar** after the five edits above, the full stack (redo included) on Ctrl / Cmd + Z and
  Ctrl / Cmd + Shift + Z / Y. No pinned height, no new control; no redo by touch. Five new strings (e.g.
  `backing_undo_style` "Style replaced", `backing_undo_time_signature` "Time signature changed", `backing_undo_pattern`
  "Pattern cut to one bar", `backing_undo_track` "Track removed", `backing_undo_bar` "Bar removed"), the action label
  `song_editor_undo`, translated into every language in the same change.
- **Undo and Redo buttons in the controls row** only where they fit whole: not at 360 dp, so the smallest phones would
  lack them and a resize would have to move them in and out; not recommended.
- **A pinned row of its own**: costs 48 dp of the grid's height on the smallest phone; not recommended.

**Decision: confirming a style pick** — (recommended) none, the snackbar's Undo covers it; or a dialog when the
draft's style is not a built-in unchanged (which step 5 makes checkable).

Update the screen's `CLAUDE.md` ("Pinned" unchanged with the recommended option; "The style picker": a built-in is
marked only while the draft plays it unchanged; a line on undo), `ui/backing/CLAUDE.md` ("The draft": the stack, its
merging, in memory only; "the source and the mix": an undo keeps the session mix aligned), and the shortcuts listing
test.

## Tests

`BackingDraftTest`: `an undo restores the text before the edit and a redo the one after`,
`a new edit clears what could be redone`, `tempo steps in a row are undone as one`,
`an undo ends a merge so the next tempo step is undone alone`, and `the stack keeps the last fifty edits`.
`BackingTrackMixTest`: `a place inserted moves the later tracks' levels along`. A `MetronomeController`-level test (or
one on a small function extracted for the rule, `mixAfterUndo(before, after, mix)`, pure and in `commonTest`):
`an undone track removal gives the next track back its mute` and `an undone style pick clears the mix`.
`ShortcutListingTest`: the Backing group lists Undo and Redo only with the feature on. `BackingFlowTest`:
`a style picked over an edited one is undone with its tracks and the picker marks the built-in only while it is
unchanged` — pick a built-in and assert it is marked, edit a cell and assert none is, pick another style, press the
snackbar's Undo, assert the cell's state and the stored draft; then Ctrl / Cmd + Shift + Z and Ctrl / Cmd + Z through
the key path (`ImpersonatedPlatform.WINDOWS` in `TestWindow.DESKTOP`, as the keyboard tests do). And
`Ctrl Z in the typed tempo leaves the draft alone`: type into the tempo pill's entry, press Ctrl + Z, and assert the
draft's last edit is still there.
