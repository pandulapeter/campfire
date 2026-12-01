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
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The preview engraves ABC tunes as song details does.
            implementation(project(":libs:abc:api"))
            // A paste into the editor is read as a chord sheet where it is one.
            implementation(project(":libs:chord-sheet"))
        }
        desktopTest {
            // The arrow keys' properties are checked over the song corpus :libs:chordpro's own round trips run over.
            resources.srcDir(rootProject.file("libs/chordpro/src/desktopTest/resources"))
        }
    }
}
