<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: one `:libs:testing` module for the cost-in-proportion timing helpers, instead of five hand-kept copies

**Status:** ready to carry out as written; not started. Written in the 86th review (2026-12-19) against `main` and checked
by a second reader, who found it sound; the figures below are from that day. Left out of the release after 6.1.0 on
purpose: it rewrites the imports of 42 test files and moves code between modules (so a clean build of every target),
for no change a user can see. Before starting, count the copies and callers again with the grep below: a copy added
since (for example by `plans/large-library-start.md`'s timing test) joins the move.

**Kind:** duplication (test support)  ·  **Severity:** low  ·  **Platforms:** all (test code only)
**Files:** `settings.gradle.kts`, `libs/testing/build.gradle.kts` (new),
`libs/testing/src/commonMain/kotlin/com/pandulapeter/campfire/testing/TimeInProportion.kt` (new), the five copies (deleted):
`data/formats/src/commonTest/kotlin/com/pandulapeter/campfire/data/formats/document/TimeInProportion.kt`,
`data/source/remote/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/source/remote/implementation/TimeInProportion.kt`,
`libs/chord-sheet/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/convert/TimeInProportion.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/TimeInProportion.kt`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/songView/grid/TimeInProportion.kt`;
the `build.gradle.kts` of `data/formats`, `data/source/remote/implementation`, `libs/chord-sheet`, `libs/chordpro`,
`presentation/song-view`; the 42 test files that call the helpers (imports only); `CLAUDE.md` (root)

## Problem

The repository enforces the rule "a test guarding against quadratic work compares times within its own run" (root
`CLAUDE.md`, Tests) through `TimeInProportion.kt` helpers, and those helpers exist as five copies, because test sources
are not shared between modules. The copies, as of 2026-12-19 (compared with `diff`):

| module | package | declarations |
|---|---|---|
| `:libs:chordpro` | `com.pandulapeter.campfire.chordpro` | `assertTakesTimeInProportion`, `assertTakesLessThan`, `timeOfOneRun` |
| `:libs:chord-sheet` | `…chordpro.convert` | the same three |
| `:data:source:remote:implementation` | `…data.source.remote.implementation` | the same three |
| `:presentation:song-view` | `…presentation.ui.songView.grid` | the same three |
| `:data:formats` | `…data.formats.document` | the same three, plus `assertTakesTimeCapped`, `assertTakesTimeLikeItsTwin`, `TIMED_TEST_TIMEOUT` |

The four small copies differ from `:libs:chordpro`'s only in their `package` line and the KDoc sentence listing the other
copies. That sentence is already wrong in three of them: `:libs:chord-sheet`'s and the remote module's leave out
`:presentation:song-view`, and song-view's says only "A copy of `:libs:chordpro`'s". The code of the three shared
functions is identical in all five, down to

```kotlin
        if (fastestInput < fastestBaseline.coerceAtLeast(1.nanoseconds) * times) return
```

That line is the flake fix of b8d2cba9f3, and it had to be made in each copy. Uses across the repository:
`assertTakesTimeInProportion` 92, `assertTakesLessThan` 16, `assertTakesTimeCapped` 7, `assertTakesTimeLikeItsTwin` 4,
all in 42 test files of those five modules.

What it costs:
- The next flake fix made in one copy stays in the other four, against the "no flaky tests left" rule.
- A module without a copy cannot write the test the root `CLAUDE.md` asks for. In the 86th review, a
  `:data:source:local:implementation` fix and a `:data:sync:implementation` fix each needed a timing test and would have
  had to start a sixth copy.
- One of that review's readers concluded from a grep that `assertTakesTimeInProportion` "does not exist", although the
  root `CLAUDE.md` names it. The line does not say where the helper lives.

## Fix

**Worth the module.** One file of about 90 lines becomes one compilation instead of five, a fix lands once, and any
module can take a timing test with one dependency line. The cost is one entry in `settings.gradle.kts`, a three-line build
file, and one line in the architecture tree. The helper depends on the standard library alone, so the module adds no
dependency anywhere.

### Where it lives: `:libs:testing`

Two `:libs:*` modules use the helper, and `campfire-library` (`gradle/build-logic/.../plugins/LibraryPlugin.kt`,
`requireOnlyLibraryDependencies`) fails the configuration of any `:libs:*` module with a project dependency outside
`:libs:`. That check covers every configuration, test ones included. So the module must be under `:libs:`, and
`:data:*` and `:presentation:*` may depend on a `:libs:*` module. It follows the precedents
`:data:source:remote:testing` and `:presentation:testing`: test support in `commonMain`, never a dependency of main code.

- `settings.gradle.kts`: add `":libs:testing",` after `":libs:page-song",`.
- `libs/testing/build.gradle.kts`: the MPL header, `plugins { id("campfire-library") }`, and this comment: "What the tests
  of modules in every layer share: the comparisons of a run's time against another run in the same test. Never a
  dependency of main code; it depends on the standard library alone." No `kotlin { }` block is needed. Do not add
  `explicitApi()`: this is test support, not a library surface.
- `campfire-library` gives the module every target the users compile for: Android (the KMP library target, whose
  `androidDeviceTest` runs `connectedAndroidDeviceTest`), desktop, the iOS simulator, and wasmJs
  (`configureKotlinMultiplatform`). The module has no `src/commonTest`, so `skipIosTestsOfOtherShards` leaves it out of
  the iOS shard list, and the shards' assignment of the other modules does not move.

### The file: `libs/testing/src/commonMain/kotlin/com/pandulapeter/campfire/testing/TimeInProportion.kt`

Use `package com.pandulapeter.campfire.testing` and copy `:data:formats`' copy, which is the superset, with these
changes:
- Make every declaration public (drop `internal`). They are `inline`, so a public inline function can only call public
  ones, and `timeOfOneRun` and `assertTakesLessThan` become public with it.
- Replace `fail("…")` with `throw AssertionError("…")` and remove `import kotlin.test.fail`. `kotlin.AssertionError` is
  common stdlib and is what `kotlin.test`'s asserter throws on every target. Without the import, `commonMain` needs no
  `kotlin("test")`, which `campfire-library` adds only to `commonTest`.
- For `assertTakesTimeInProportion`, use `:libs:chordpro`'s KDoc (the general one, about any input) without its last
  sentence about copies. Keep `:data:formats`' KDocs of `assertTakesTimeCapped`, `assertTakesTimeLikeItsTwin`,
  `TIMED_TEST_TIMEOUT`, `assertTakesLessThan` and `timeOfOneRun` as they are. The `TIMED_TEST_TIMEOUT` KDoc says
  "a `runTest` that times its own work", which is general already.

### The users

- In each of the five `build.gradle.kts`, add the dependency to `commonTest`. `data/formats`, `libs/chord-sheet`,
  `libs/chordpro` and `presentation/song-view` have a `kotlin { sourceSets { … } }` block, so add
  `commonTest.dependencies { implementation(project(":libs:testing")) }` there.
  `data/source/remote/implementation` already has a `commonTest.dependencies { … }`, so add the line to it. A test-only
  dependency does not change `:libs:chordpro`'s "dependency-free" main code.
- Delete the five copies.
- Fix the imports in the 42 calling files. A file in the copy's own package used the helper without an import and now
  needs one. A file in another package of the module imported it from the copy's package, and that import must be
  changed. Find them with `grep -rlE "assertTakes|timeOfOneRun|TIMED_TEST_TIMEOUT" --include=*.kt data libs presentation`.
  Add or rewrite each import as `import com.pandulapeter.campfire.testing.<name>`, keeping the imports sorted as
  Spotless wants them. Only the imports change, no call.
- Out of scope, and left as they are: `ChordSheetConverterTest`'s hand-written quarters-against-whole comparison (another
  ratio, 2.5 times over four quarter runs, for one songbook's linear growth) and `AbcEndlessTunesTest`'s bound against
  the engine's own time limit. Neither is a copy of the helper.

### Docs

- Root `CLAUDE.md`, Tests: replace "(its input against a sixty-fourth of it, `assertTakesTimeInProportion`)" with "(its
  input against a sixty-fourth of it, `:libs:testing`'s `assertTakesTimeInProportion`, which any module's `commonTest`
  may depend on)".
- Root `CLAUDE.md`, Architecture tree: add under `libs:*`, after `page-song`, the line
  `    testing                           what tests in every layer share: timing a run against another run in the same test`.
- `data/formats/CLAUDE.md` names `assertTakesTimeCapped`, `assertTakesTimeLikeItsTwin` and `TIMED_TEST_TIMEOUT`, which
  keep their names, so it stays true; leave it.

## Tests

This is a move with no behaviour change, and its test is that every existing timing test still compiles and passes on
every target. The code moves between modules, so follow `.claude/working-style.md` ("A clean build after moving code
between modules"): `./gradlew clean`, then `./gradlew desktopTest`, `./gradlew :tools:screenshots:test` (the
working-style asks for it after a move, although no UI test uses the helper),
`./gradlew :libs:chordpro:wasmJsBrowserTest :libs:chord-sheet:wasmJsBrowserTest :data:formats:wasmJsBrowserTest :data:source:remote:implementation:wasmJsBrowserTest :presentation:song-view:wasmJsBrowserTest --continue`,
the Android device tests of the five (`./gradlew connectedAndroidDeviceTest --continue` with the `campfire-review`
emulator running and `ANDROID_SERIAL` set, as the root `CLAUDE.md` gives it), and `.githooks/verify --branch`. The iOS
simulator tests cannot run on a Windows machine. CI's `iosSimulatorArm64Test` runs them on the push. Check with
`grep -rn "TimeInProportion" --include=*.kt .` that only the new file remains.
