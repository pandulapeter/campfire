<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Name the desktop's QuickJS library once, in the build, and hand the name to `main` as a system property

**Kind:** maintainability (a drift that broke ABC notation on Windows once)  ·  **Severity:** low  ·  **Platforms:** desktop
**Files:** `app/desktop/build.gradle.kts`,
`app/desktop/src/main/kotlin/com/pandulapeter/campfire/CampfireDesktopApplication.kt`,
`app/desktop/CLAUDE.md`

## Problem

The file name quickjs-kt's loader looks for is written twice. In `app/desktop/build.gradle.kts`, the build uses it to
extract the library into the app resources:

```kotlin
val quickJsLibraryName: String
    get() = when {
        isWindowsHost -> "quickjs.dll"
        isMacHost -> "libquickjs.dylib"
        else -> "libquickjs.so"
    }
```

In `CampfireDesktopApplication.kt` (`main`), the app checks that the file is there before pointing the loader at it:

```kotlin
if (System.getProperty("com.dokar.quickjs.library.path") == null) {
    val quickJsLibrary = if (isWindows) "quickjs.dll" else if (isMacOs) "libquickjs.dylib" else "libquickjs.so"
    System.getProperty("compose.application.resources.dir")
        ?.takeIf { File(it, quickJsLibrary).isFile }
        ?.let { System.setProperty("com.dokar.quickjs.library.path", it) }
}
```

The two copies have already drifted once. Commit `501f57e55` ("Fix ABC notation on Windows, whose QuickJS library
quickjs-kt 1.1.3 renamed") changed one side after 5.8.2 shipped `libquickjs.dll`. The extraction task fails the build
when the jar lacks the name it expects, but nothing checks that `main` asks for the same name. If `main` asks for
another name, it silently leaves the loader to unpack into the temporary folder (outside the signed bundle on the Mac App
Store), or finds nothing at all.

## Fix

Let the build be the only place that knows the name:

1. In `compose.desktop.application`, add
   `jvmArgs("-Dcampfire.quickJsLibraryName=$quickJsLibraryName")`. It goes next to the other host-dependent `jvmArgs`,
   only where `quickJsHostFolder != null`, since a host with no library gets no file. Compose applies the
   application's `jvmArgs` to the packaged launcher and to `run` and `runRelease` alike. If `run` turns out not to get
   them, add the same `systemProperty` in the existing
   `tasks.withType<JavaExec>().matching { it.name == "run" }.configureEach { ... }` block.

   Configuration cache: `quickJsLibraryName` is read at configuration time into a string, which the `jvmArgs` list
   stores. No task action reaches a script value, so the root `CLAUDE.md` rule holds. Do not read it inside a `doFirst`
   or `doLast`.
2. In `main`, read `System.getProperty("campfire.quickJsLibraryName")` in place of the hard-coded `if`. With no property
   (a run from the IDE outside Gradle), leave the loader alone, exactly as when the file is missing today. Keep the
   `isFile` check, since the loader throws when the property names a folder without the file.
3. Update the KDoc of `quickJsLibraryName` (it says "`main` names it too") and the QuickJS bullet in
   `app/desktop/CLAUDE.md`: the name reaches `main` as `campfire.quickJsLibraryName`.

The alternative, having `main` list the resources folder for any `*quickjs*` library, guesses where the build knows, so
it is not recommended.

## Tests

No unit test can see a packaged launcher's arguments. Verify in the fix's own run instead:

- After `./gradlew :app:desktop:createDistributable`, the generated launcher configuration (`build/compose/binaries/
  main/app/Campfire/.../app/Campfire.cfg`, or the `Contents/app/*.cfg` of the macOS bundle) holds
  `-Dcampfire.quickJsLibraryName=libquickjs.dylib`.
- `./gradlew :app:desktop:run`, opening a song with an `abc` block, engraves it. The log shows no QuickJS unpack.
- Run with the configuration cache twice (the second run reuses the cache), and confirm no configuration-cache problem
  is reported.
