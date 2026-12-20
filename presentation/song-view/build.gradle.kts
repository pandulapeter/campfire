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
            api(project(":presentation:music"))
            // The deflater the PDF compresses with, the same one the zip writer uses.
            implementation(project(":data:formats"))
            // ABC tunes are engraved as staff notation by abc2svg, behind its own module like the click.
            implementation(project(":libs:abc:api"))
            // A paste into the ChordPro field is read as a chord sheet where it is one.
            implementation(project(":libs:chord-sheet"))
            implementation(project(":libs:metronome:api"))
            // ChordDiagrams names the tuning the reader plays in, so every feature that builds one sees its type.
            api(project(":libs:tuner:api"))
            // A song's pictures, drawn from the memory cache the covers share.
            implementation(libs.coil.compose)
            // The chart's sections are reordered by dragging, as a setlist's songs are.
            implementation(libs.compose.reorderable)
        }
        commonTest.dependencies {
            implementation(project(":libs:testing"))
        }
        desktopTest {
            // The round-trip tests and the field's arrow keys' properties read the song corpus :libs:chordpro's own round
            // trips run over.
            resources.srcDir(rootProject.file("libs/chordpro/src/desktopTest/resources"))
        }
        desktopTest.dependencies {
            // The print renderer tests draw real pages off screen and therefore need Skia's native runtime.
            implementation(compose.desktop.currentOs)
            // Reads back the QR codes ui/share draws, as a decoder written by somebody else; nothing ships it.
            implementation(libs.zxing.core)
        }
    }
}

// The print and notation tests draw whole pages; three JVMs share them out, as the shell's do. With CAMPFIRE_PRINT_QA_DIR
// set, PrintRendererTest also writes the pages it draws there to be looked at, so such a run always runs.
tasks.named<Test>("desktopTest") {
    val printQaDirectory = providers.environmentVariable("CAMPFIRE_PRINT_QA_DIR")
    maxParallelForks = 3
    inputs.property("printQaDirectory", printQaDirectory.orElse(""))
    outputs.doNotCacheIf("CAMPFIRE_PRINT_QA_DIR writes the drawn pages outside the build") { printQaDirectory.isPresent }
    outputs.upToDateWhen { !printQaDirectory.isPresent }
}
