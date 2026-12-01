/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
plugins {
    id("campfire-presentation")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                // The view model hands out the shared modules' holders, so their types are part of this module's API.
                api(project(":presentation:song-view"))
                implementation(project(":presentation:feature:song-details"))
                // The platforms hand the app their widget files and launcher shortcuts, the features' own types.
                api(project(":presentation:feature:shortcuts"))
                api(project(":presentation:feature:widget"))
                implementation(project(":presentation:feature:spread-the-word"))
                implementation(project(":presentation:feature:scales"))
                implementation(project(":presentation:feature:chords"))
                implementation(project(":presentation:feature:tuner"))
                implementation(project(":presentation:feature:metronome"))
                implementation(project(":presentation:feature:editor"))
                implementation(project(":presentation:feature:songs"))
                implementation(project(":presentation:feature:setlists"))
                implementation(project(":presentation:feature:onboarding"))
                implementation(project(":presentation:feature:lookup"))
                implementation(project(":presentation:feature:import-report"))
                implementation(project(":presentation:feature:export"))
                implementation(project(":presentation:feature:settings"))
                implementation(project(":domain:api"))
                // The deflater the PDF and the QR code's PNG compress with, the same one the zip writer uses.
                implementation(project(":data:formats"))
                // The composables render the ChordPro model directly; parsing and transposing go through use cases.
                implementation(project(":libs:chordpro"))
                // Text pasted or shared into the app is read as a chord sheet.
                implementation(project(":libs:chord-sheet"))
                // Its page clutter is cropped first by the page model, whose weights are one of this module's resources.
                implementation(project(":libs:page-song"))
                // The click is the app's rather than a screen's, and is handed a complete pattern by the view model.
                // ABC tunes are engraved as staff notation by abc2svg, behind its own module like the click.
                implementation(project(":libs:abc:api"))
                implementation(project(":libs:metronome:api"))
                implementation(project(":libs:tuner:api"))
                implementation(libs.androidx.lifecycle.runtime.compose)
                implementation(libs.androidx.lifecycle.viewmodel.compose)
                implementation(libs.androidx.navigation3.ui)
                // The cover images: decoding, the memory cache and the crossfade. It is given no network artifact, since
                // the bytes come from GetCoverArtUseCase, which is where the offline copy and the one HTTP client are.
                implementation(libs.coil.compose)
                implementation(libs.compose.animation)
                implementation(libs.compose.components.resources)
                implementation(libs.compose.foundation)
                implementation(libs.compose.material3)
                implementation(libs.compose.reorderable)
                implementation(libs.compose.runtime)
                implementation(libs.compose.ui)
                // Only the required-update screen needs one, to stop back navigating the app it is covering.
                implementation(libs.compose.ui.backhandler)
                implementation(libs.koin.compose)
                implementation(libs.koin.compose.viewmodel)
                implementation(libs.koin.core.viewmodel)
                implementation(libs.kotlin.coroutines)
                // The one place the shared UI needs a calendar: the local date and time of the last sync.
                implementation(libs.kotlin.datetime)
                // The back stack, written into the view model's saved state so that it survives the process being killed.
                implementation(libs.kotlin.serialization.json)
            }
        }
        desktopTest {
            // The round-trip tests read the song corpus :libs:chordpro's own round trips run over.
            resources.srcDir(rootProject.file("libs/chordpro/src/desktopTest/resources"))
        }
        desktopTest.dependencies {
            // The print renderer tests draw real pages off screen and therefore need Skia's native runtime.
            implementation(compose.desktop.currentOs)
            // Reads back the QR codes ui/share draws, as a decoder written by somebody else; nothing ships it.
            implementation(libs.zxing.core)
        }
        androidMain.dependencies {
            // Edge-to-edge system bar styling, done by the Android shell in ui/CampfireAndroidApp.kt.
            implementation(libs.androidx.activity.compose)
            // Play's in-app update flow, the one thing only the Android build has, see ui/update/AppUpdate.kt.
            implementation(libs.google.playAppUpdate)
            // The shared link a first launch was installed from, see ui/platform/InstallReferrer.kt.
            implementation(libs.google.playInstallReferrer)
            // Google's newer NavDisplay over the one the multiplatform Navigation 3 wraps, compiled against here as well
            // as run, see ui/platform/Platform.kt's isBackGestureFollowedMidTransition.
            implementation(libs.androidx.navigation3.ui.android)
        }
        wasmJsMain.dependencies {
            // Opening URLs in a new tab, done by the web shell in ui/CampfireWebApp.kt.
            implementation(libs.kotlin.browser)
        }
    }
}

// Several hundred test classes, run one after another in a single JVM, made this the longest step of the pre-commit
// hook after any change here. Three JVMs share them out; the tests touch no file outside a temporary folder of their own
// beyond reading the module's sources, and Gradle's four workers still bound the whole build.
tasks.named<Test>("desktopTest") {
    maxParallelForks = 3
}
