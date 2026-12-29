<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/state

The holders `CampfireViewModel` (`:presentation:shell`) builds, and the rules they share with it.

- State lives in plain holders it builds (not Koin definitions) and exposes as `internal val`s, each taking `viewModelScope`, its use cases,
  and narrow lambdas for the holders it calls, so no cycles. Holders start their own collectors in one `init` at the end
  of their class body and are built so that nothing they start reaches a holder built later; a listener that only calls
  its own holder is registered by it. The cross-holder lifetime rules are policies registered in the view model in one
  place, in the dialog host's and the navigator's `apply`: `SoundLifetime` (sound and listening end with their screen)
  and `ModeEndings` (a mode ends with its screen). The starts still in the view model's `init` need a holder built after
  theirs, wait on its arguments, or are what its tests start by hand (`EditorSession.startRecovery`).
- A value saved once it holds still exists only through `PendingWrites` (`preference`, `write` for a file of its own,
  or `register` for the tempo and capo overrides), which the exit, `onCleared`, and the app going to the background
  (`onAppPaused`) all write: a process iOS ends in the background does not wait for a debounce.
- **Every state is `stateIn(viewModelScope, Eagerly)`**, never started by its first collector, which would show its
  initial value for a frame and animate the real one in. Several (`syncState`, `userPreferences`, `setlists`,
  `hasUnsavedEditorChanges`, `isSyncing`) are also acted on and must not go stale.
- Theme and language come from `GetUserPreferencesUseCase`, not `ScreenData`, so they don't wait for the library scan.
- `setVisibleDialog` drops work parked behind a dialog (the exit behind the unsaved changes or the stop the import
  question, `PendingExit.question`) once it leaves; a dropped exit is reported to `requestExit`'s `onCancelled`, because
  the macOS quit request must be answered. The song picker after a new setlist and What's new show only over no dialog
  (`DialogHost.showIfNoneIsShown`).
- Intent handlers are non-suspend; library writes go through `launchLibraryChange`, which turns a failure into a
  snackbar, not a crash, and is never cancelled with the view model: the exit waits for it (`awaitWrites`), a few seconds
  at most, so a block waits for neither the user nor the network; a write refused for space says so
  (`MessageSink.sendFailure`, `Message.StorageFull`). An import's writes and the selection's tag/language writes run `NonCancellable` once started (no half-imported archive,
  no tag on half the songs); planning stays cancellable.
- **Search** runs over `indexedSongs`, normalized once per library change, not per keystroke. It also holds the
  *unfiltered* library by file name (`songLookup`), since a setlist names its songs whatever the filters hide. A query
  that folds to nothing (punctuation, emoji) is no search. Each list screen's `SearchState` lives here so the desktop's
  Escape handler, outside the composition, can close it (field rules: `screens/CLAUDE.md`).
- **Renames** (`state/songs/SongFilesController.kt`; metronome and navigator follow themselves): back stack entries on
  the old name are rewritten, not popped (each song once, or two pages would share a key). The library drops the old
  name before the screens follow and may list the new one only after, so `songsBeingRenamed` carries the song under both
  until it does; the metronome
  holds a playing click's changes until its context names the new file (`metronomeRenames`). A state, not a wait: no
  emission says it is the last.
- The tag/language *filter* (`songFilter`) is neither a file nor a preference: view model and saved state only.
  `isSongFilterActive` is asked of the chips shown, not the raw selection (which may hold a tag the library lost).
