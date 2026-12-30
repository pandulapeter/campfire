<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui

The view model facade and the composition root. The view model's holders are `:presentation:state`'s `ui/state`.

## `CampfireApp`

- **App-wide shortcuts** (`AppKeyboardShortcuts.kt`, `AppShortcuts.kt`): Ctrl / Cmd + F, V, plus, minus, zero, N, A, S,
  Shift + S, 1 to 8, and slash, and M, T, U, B, F, and `?`, are heard at the root after everything under it, on every platform
  with a keyboard that has them (`KeyShortcut.platforms`); the root takes the focus whenever nothing under it holds it
  (not under a dialog or menu), since keys travel only along the focus path. A held key acts once; the keys held are
  forgotten as a dialog, a sheet, or a menu comes or goes, since their release reaches its window instead. Each asks the
  view model whether the screen on top offers what it presses (New only outside read only mode and the selection, S and
  Shift + S on the Backing screen only outside read only mode, Ctrl / Cmd + 1 to 8 only over a main screen, the
  shortcuts sheet over no dialog, U only over song details, or its Playing or Tempo sheet, with the Tuner feature on),
  and is left unconsumed where it does not. `?` and U are left alone while a field is being typed in (an open text input
  session, counted by `InterceptPlatformTextInput` in `CampfireApp`): the desktop and iOS type a character from an event
  after its key-down, which reaches the root. Space on the Backing screen is the one key the root takes before what is
  under it (`isBackingPlayedBySpace`): it plays and stops the backing whatever is focused, but a field being typed in.
- Snackbars are queued with a running number: two identical messages are the same object.
- **Rescans** only on `ON_START` (not `ON_RESUME`, which iOS sends after Control Center), on desktop window focus if the
  last is ten seconds old (`refreshIfStale`), on launch, and on retry after a failed load — and only where the library
  can change outside the app (`isLibraryEditableOutsideApp`: iOS, desktop). **No pull to refresh or refresh button
  anywhere.** `isLibraryRead` latches on after the first completed read.
- **Nothing is composed until preferences are read** (`arePreferencesLoaded`; read, not read successfully; only ever
  turns on), else the first frame shows the wrong palette and language.

## `ScreenTour`

- **Every screen, dialog, and menu, opened by the app itself** (`ScreenTourDriver`), for `ScreenTourTest` and for
  every release build's start check (the scripts in `.github/scripts`, each through its platform's `ScreenTourStart.kt`,
  an early branch only those scripts' argument takes; offline through `:app:di`'s `loadOfflineDefinitions`). Its stops
  (`ScreenTourStops.kt`) are one of every top-level screen and every `DialogType`, each with what it needs; the tour
  fails before it starts on a `CampfireDestination` the sealed class's descriptor names and no stop holds.
- Each stop is opened, covered and uncovered (a screen), and recreated: the app leaves the composition and comes back
  under one `SaveableStateHolder`, as an activity's recreation runs every saver. Every menu composed at the stop is then
  opened through `LocalMenuTour` and waited for until its popup has been drawn.
- It writes nothing: the import reviewed under its import stops is dropped as the tour leaves.
- Its lines are `Screen tour started.`, `Screen tour passed: …`, and `Screen tour failed at <stop>: <reason>`, which the
  scripts wait for; every wait is a number of settled frames within a bound, never a fixed time.
