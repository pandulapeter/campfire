/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
plugins {
    id("campfire-presentation")
}

// The shell: the app's composition root, the view model, the Navigation 3 screens, and the chrome around them, over
// the shared modules and one module per feature (presentation/CLAUDE.md).
kotlin {
    sourceSets {
        commonMain {
            dependencies {
                // The view model hands out the shared modules' holders, so their types are part of this module's API.
                api(project(":presentation:song-view"))
                // The platforms draw the audience's page on a screen of its own.
                api(project(":presentation:feature-audience"))
                // The platforms hand the app their widget files and launcher shortcuts, the features' own types.
                api(project(":presentation:feature-shortcuts"))
                api(project(":presentation:feature-widget"))
                implementation(project(":presentation:feature-backing"))
                implementation(project(":presentation:feature-chords"))
                implementation(project(":presentation:feature-editor"))
                implementation(project(":presentation:feature-export"))
                implementation(project(":presentation:feature-import-report"))
                implementation(project(":presentation:feature-lookup"))
                implementation(project(":presentation:feature-metronome"))
                implementation(project(":presentation:feature-onboarding"))
                implementation(project(":presentation:feature-scales"))
                implementation(project(":presentation:feature-setlists"))
                implementation(project(":presentation:feature-settings"))
                implementation(project(":presentation:feature-song-details"))
                implementation(project(":presentation:feature-songs"))
                implementation(project(":presentation:feature-spread-the-word"))
                implementation(project(":presentation:feature-tuner"))
                // The view model builds the engraver, the click, and the tuner's input the screens share.
                implementation(project(":libs:abc:api"))
                // A share's subject is read as a page title, the chord sheet's own rule.
                implementation(project(":libs:chord-sheet"))
                implementation(project(":libs:metronome:api"))
                implementation(project(":libs:midi:api"))
                implementation(project(":libs:tuner:api"))
                implementation(libs.koin.compose.viewmodel)
                implementation(libs.koin.core.viewmodel)
                // The back stack serializer the desktop's warm-up runs once before the first song is opened, and the
                // screen tour's check that it holds every destination by its serial name.
                implementation(libs.kotlin.serialization.json)
            }
        }
        androidMain.dependencies {
            // Edge-to-edge system bar styling, done by the Android shell in ui/CampfireAndroidApp.kt.
            implementation(libs.androidx.activity.compose)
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
