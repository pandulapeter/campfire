<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/navigation

## Destinations

- **The editor always opens over its song's details screen** (`songEditorEntries`), so leaving it lands on the song, as
  `song/{song}/edit` does. Not a pasted or shared song with no file yet (`SongEditor.NEW_SONG_FILE_NAME`): its editor
  goes alone, so a discard lands where it was opened, and its first Save puts the details screen under it
  (`Navigator.followNewSongCreated`); no address (a reload reopens the draft). `SongEditor.startLine` is never addressed
  (`EditorReturn` is the way back).
- Songs and setlists are addressed by **file name** everywhere.
- `SongDetails` is keyed by an `id` generated once per push, so a rename rewrites the entry without Navigation 3 taking
  it for a new one. `SongEditor`'s `contentKey` excludes `shouldStartInsideFirstSection` (how it opens, not which
  editor); a new song's editor is keyed by its `entryKey`, and one whose file is renamed under it takes its old name for
  one, so that neither is a new editor sliding in, without what was typed. **The stack holds one editor at most**
  (`openAsOnlyEditor`): one covered by a song opened from outside goes as another is opened, its song's details screen
  staying, since the unsaved text, its draft, and its field are each kept once and found by the file's name.
- `ImportReport` carries nothing (one import at a time) and is never restored; `Message.ImportInterrupted` says so at
  the next start (`UnfinishedImportMark`, a preference, not saved state: every platform's process can end mid-import). A
  `SongDetails` with an `importPreview` is dropped on restore the same way.
- Top level selection resets the stack to `[home, tab?]`, so Back always returns there. **The bottom of every stack is
  the home screen** (`TopLevel.home`: the first top level screen switched on, so Settings once everything is off);
  `Navigator.followFeatureSwitches` swaps it whenever the switches change (`keepingOpenSongs`), so code asking whether
  nothing has been built on the stack asks for one entry, never for `[Songs]`. A switch never navigates: an old root
  that is the tab on screen stays on top of the new one, and an open song, its editor, and an import's preview stay
  whatever the switches say: they may arrive through sync, over unsaved text or a song being played. Only an address is
  cut at them.
- A disabled tab leaves the chrome (animated by `chrome/NavigationItemPresence.kt`); an opened address is cut at the
  first screen of a disabled feature (`NavigationState.withoutDisabledFeatures`), so `/metronome` with the metronome off
  opens the home screen and rewrites the address.
- **Interrupted transitions**: every entry reports `transition.isRunning` (`ReportNavigationTransition`); a back stack
  change during a running transition bumps `navigationGeneration` into the entry metadata so the new scene never equals
  the one it started from. Without it, Navigation 3 takes its "predictive back cancelled" path and gets stuck halfway.
  Not on the pop that completes a predictive back gesture (`isPredictiveBackCompleted`): Nav3 finishes a gesture only
  onto the scene it seeked to, and a bumped one starts a second animation that freezes children's `animateFloat`s.
- Top level screens but the Tuner, which opens at its reading, keep their scroll in the view model (`ScrollPosition`,
  `rememberRetainedLazyGridState` / `rememberRetainedScrollState`): Navigation 3 drops an entry's remembered state and
  tab selection rebuilds the stack.

## Saved state and process death

- `CampfireViewModel` writes the whole stack into its `SavedStateHandle` as JSON on every change and restores it,
  because Navigation 3's per-entry saved state (keyed by `contentKey`, editor text included) is only claimed by an entry
  with the same key.
- Saved state is one Binder transaction, so: the editor saves only text and caret, up to 50,000 characters
  (`EditorFieldSaver`; the field's own saver stores undo history with the document twice per transposition); the back
  stack only up to 100,000 characters of JSON (`MAX_SAVED_BACK_STACK_LENGTH`), so a huge setlist restores one screen
  short; search fields cap at 100 characters (`MAX_SEARCH_QUERY_LENGTH`, pickers included).
- A `rememberSaveable` as long as the library or a setlist takes `savedWhereShort`, and holds only what the library gives
  back. Past 200 KB together Android's stay in the process (`setContentWithBoundedSavedState`), and one that was ended has
  lost them all, the keys another app's answer (a file picked, the place to save an export) is delivered by among them.
- The editor field (undo included) survives configuration changes via the view model (`EditorFields`). A long
  document from a killed process takes its text from the draft, as any does whose draft was written after the state
  was saved (`storedDraftMark`); only if that is missing too does it open on the file, with a snackbar. A short one
  opens on the file only where the draft it was saved beside, of that very text, is gone from the device; anywhere less
  certain the saved text is kept.
- **Editor draft**, for when no process is restored (iOS, desktop, web, a swiped-away Android task, a crash): written
  half a second after the last change, every second while typing goes on, and on every pause (`onAppPaused`), removed
  once nothing is unsaved. Every write takes what is unsaved as it begins (`EditorDraftStore`), never a text handed to it, so none
  brings back a saved or discarded one. A write that fails is silent. On desktop quit it is settled before the process ends
  (`settleSynchronizationBeforeExit`). A start that finds it reopens the editor on it behind the launch screen with a
  snackbar, or hands it to a restored editor (`EditorFields.recovered`); kept while it holds unsaved text.
  After an uncaught error seen in an editor reopened so, whether the app ended by it or went on, the next start opens the
  songs and asks (`EditorReopening`), so that a text the editor fails on never traps anybody. Any other ending reopens it
  however soon it came, an editor a stack is restored with always keeps its text, and while a text waits for its answer no
  address opens an editor and its own song's editor asks instead.
- **The song on screen** (`ui/launch/SongReopening.kt`) is opened again by a start within three hours that has nothing else
  to open on, after a deliberate quit too: in its setlist, from its first line, without a sound. It is noted on the
  device as its address, in a file of its own whose writes fail in silence, and no longer once it is left. The note is off
  the device before the song is opened, and only a drawn song gets another, the one opened again after a minute or once
  the app is left from it, so one that ends or hangs the app comes back once at most. No switch, and nothing says so.
- Confirmations, the export screen, and the tuner are never reopened.
- `NavigationState` is where the user is beyond the stack (searches, settings category, each details screen's page);
  `restoreNavigationState` applies it in one step and refuses while the editor holds unsaved text.

## `BrowserRoutes.kt`

- Every top level screen has an address, the songs too (`songs`); the bare address opens the home screen and is
  rewritten to its address, so `/` and the old `search` keep working whichever screen the app opens on.
- Song = file name without `.cho` (other extensions kept), setlist without `.setlist.json`, percent-encoded as
  `encodeURIComponent` with `~` escaped too, since the site's 404 page carries `&` as `~and~`.
- **App links** (`AppLinks`): `campfire://` + an address, which Android, iOS, and the desktop open (the launcher
  shortcuts, `ui/shortcuts`, and the home screen widgets, `ui/widget`; on the desktop any link the system hands over);
  `s/` and `oauth` are the shells' own. `campfire-debug://` is read alike (iOS hands the debug app every address of the
  scheme it declares for its sign-in), never written. A song or setlist the library no longer holds opens the nearest
  place left (`fallbackPathsOf`); `setlist/{setlist}`, never written, is the setlists screen with that setlist
  brought into sight (`setlistToRevealOf`), a widget's setlist. `new` and `paste`
  (`BrowserRoutes.LinkAction`) are never written: the web reads them as the home screen, a link opens the home screen
  and then New song or the clipboard paste (the shell's `ui/AppLinkOpening.kt`, only where the songs screen offers it).
  A link that starts the app is the launch's navigation (`LaunchState.navigateToLink`, launch screen held); any replaces
  the stack (a restored one too) and closes the dialogs open (`DialogHost.closeAll`), New song's over its own open sheet
  aside. **It asks first over what that would lose** (`LinkRefusal`): unsaved editor text, an import not written yet, and a
  form with something unsaved in it (`CountAsUnsavedForm`, which a new form calls), though a Back or a drag drops the last two unasked, since those are aimed at the very thing
  they drop and a tap outside the app is not. Strokes being drawn are saved instead, and a first run's onboarding refuses
  every link.
