<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :app:di

The Koin application (`CampfireDependencyGraph.kt`), called by the four entry points and `:tools:screenshots`: the one
shared module allowed to depend on `implementation` modules, so their list is written once.

- Adding a Koin module means naming it in `CampfireDependencyGraph`; the compiler plugin validates the whole graph
  here (so this module recompiles every build). What a parameter resolves to shows in the generated `…ModuleKt.class`
  (`javap -c -p` under `build/classes/kotlin/desktop/main`): a `Scope.getAll` is the root's `List<T>` pitfall, which
  passes the check. The plugin's options are in its Gradle plugin's sources jar when its site fails.
- `startCampfireDependencyGraph` starts Koin globally (not the `KoinApplication` composable: the graph belongs to the
  process, and `koinViewModel()` finds the global instance). It declares the `SyncRedirectScheme` it is given (Android's
  build type picks it; null is `campfire`), and Android passes `androidContext`, the other `@Provided` dependency.
- `loadOfflineDefinitions` (`OfflineDefinitions.kt`) replaces whatever reaches the network (cover art, song details,
  pages, downloads, shared links, sync, the update check) with definitions that answer nothing: for the screen tour
  every entry point takes only when its start script asks (`ScreenTour`), and as the UI tests' `offlineFakes`.
- It also starts the first `LoadScreenDataUseCase` read, overlapping the platform's window setup; the view model's
  read joins it (repositories hold their lock for the whole read) and re-reads only what failed.
- It creates the app language's state first (`createLanguageState`): made by whichever thread read a string first, that
  could be a background one, and a first composition under way crashes reading it.
