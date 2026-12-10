<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :build-logic

Convention plugins in an **included build** (`includeBuild("gradle")`), not `buildSrc`, so editing a plugin does not
invalidate the main build.

- `campfire-library` uses the **new** Android KMP target (`com.android.kotlin.multiplatform.library`, not
  `com.android.library`). On a `:libs:*` module it fails the configuration on any project dependency outside
  `:libs:`, which is what keeps those modules free of the app.
- `campfire-compose-library` passes `gradle/compose-stability.conf`, marking the `:libs:chordpro` model stable: that
  module is not built with the Compose compiler, so otherwise a new parse would recompose every line of a song. Name
  each class individually, never a wildcard, and leave `kotlin.collections` out; `:libs:chordpro`'s
  `ComposeStabilityListTest` checks the names against its public classes.
- `campfire-presentation` is every `:presentation` module's: the Compose library setup, Koin, the libraries nearly
  every screen reads, and the `campfire.presentationResources` system property tests read fonts and files by. On a
  `:presentation:feature-*` module it adds the shared modules and fails the configuration on a dependency on another
  feature or on the shell.
- `campfire-koin` applies in either order with the above (`pluginManager.withPlugin`). The root `build.gradle.kts`
  keeps its `apply false` so the extension type comes from one classloader.
- `campfire-style`: the library plugins apply it; plain `:app:*` modules and `:tools:screenshots` name it in their own
  `plugins {}` — never a root `subprojects {}` (cross-project configuration). It makes every Kotlin compilation's
  warnings errors: with most compilations restored from the build cache, a warning is printed once and never again.
  It also turns on the compiler's extra checks (`extraWarnings`: an unused variable, a `var` or `lateinit` that can be a
  `val`, a redundant modifier or template), which only `:presentation:resources` narrows, for its generated accessors.
  The `var` check is off while Kotlin 2.5.0 flags a `var` written only inside an init block or a property's initializer.
  Fix the warning; a `@Suppress` only where the code cannot avoid it, saying why. ktlint's `no-unused-imports` is
  enabled here: it runs only when named, and the root `.editorconfig` does not reach that check through Spotless.

## Cached tests (`caching/`)

CI takes a test task's result from the build cache when nothing it depends on changed (`.github/CLAUDE.md`), so every
such thing is an input:

- `campfire-style` adds the platform to every test task (`PlatformInputs.kt`): the operating system and runner image
  and the JDK to `Test`; Chrome to `wasmJsBrowserTest`; Xcode and the simulator runtimes to `iosSimulatorArm64Test`;
  Xcode to every Kotlin/Native link. The last two test types are not cacheable by Kotlin's default and are made so here,
  with their whole test bundle or binary folder, the Karma configuration, and `kotlin-js-store` as inputs; a platform
  that cannot be asked keeps its tests out of the cache.
- A file of the checkout a test reads by path reaches it through `PathSystemProperty` (its content the input, by its
  path within the checkout), never `systemProperty(name, file.absolutePath)`, whose absolute path no other checkout
  shares and whose content is no input. A file read by a path relative to the module is declared with
  `withPathSensitivity(RELATIVE)`.
- An environment variable a test reads is an input; one naming something outside the checkout (`PROBE_CORPUS`,
  `CAMPFIRE_PRINT_QA_DIR`) keeps the task out of the cache and never up to date while set.

## Shared configuration (`extensions/KotlinMultiplatform.kt`)

- A new target or platform-wide compiler setting goes here, never in a module's build file.
- Targets: Android, `jvm("desktop")`, `iosArm64`, `iosSimulatorArm64`, and `wasmJs { browser() }` — all five or none.
- `archivesName` and the Android namespace derive from the Gradle path (klibs carry the artifact name, and many modules
  are called `api` or `implementation`).
- Every test source set opts in to `ExperimentalCoroutinesApi` here; no test file or module build file does.
- Every module's `wasmJsBrowserTest` runs in headless Chrome with the Karma configuration in `gradle/karma.config.d`
  (mocha's and Karma's timeouts lifted, Compose resources served, the reporter's output a line per message, which
  Gradle reads a megabyte at most at a time); a module's own `karma.config.d` is not read. `campfire-compose-library`
  declares the wasm executable Compose's browser tests need to load Skiko. Two modules' tests are linked at a time
  (`WasmLinks.kt`): each link holds the whole program, and one per worker ran the Kotlin daemon out of memory.
- `iosSimulatorArm64Test` runs each module's tests from the test binary `campfire.iosTestBuildType` names: `debug`
  (Kotlin's default, a quick link) unless it says `release` (optimized, as the app ships, each module's link several
  times longer), which only `tests.yml`'s runs from scratch set (`.github/CLAUDE.md`). A debug binary runs about five
  times slower, so no test compares a time with a fixed bound (root `CLAUDE.md`'s Tests), and a `runTest` that times
  its work takes a longer timeout than the default minute. `campfire.iosTestShard` (`<shard>/<shards>`)
  switches off the iOS test compilation, link, and run of every module but its share, the modules with tests dealt out
  in the order of their paths.
- The Android target has a device test (`androidDeviceTest`) holding commonTest, run by `connectedAndroidDeviceTest`,
  and no host test (it would only repeat `desktopTest` over `android.jar`'s stubs). DEX takes a space in a name only
  from Android 11, so a build whose tasks name a device test raises the libraries' minSdk to
  `android-deviceTestMinSdk` (AGP dexes the test APK for the library's own); test names keep to what DEX takes
  (`.github/scripts/check_test_names.py`). One module's device tests run at a time (`AndroidDeviceTests.kt`): all at
  once ran the emulator out of memory. A module whose tests hold more than the default heap asks for `largeHeap` in its
  own `src/androidDeviceTest/AndroidManifest.xml`.
- Every version comes from the catalog; nothing here hardcodes one.

## Tasks

`tasks/` holds the task classes `:app:desktop` and `:app:web` register, kept here so packaging decisions are testable;
registration stays in the consuming build file, every project value is a task input set there (so no task action
reaches a script object). The apps see these classes because they apply `campfire-style`.
