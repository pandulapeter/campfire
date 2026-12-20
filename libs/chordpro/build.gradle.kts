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
    id("campfire-library")
}

kotlin {
    // The public surface of a module every other one sees is written on purpose: a declaration says it is public.
    explicitApi()
    sourceSets {
        commonTest.dependencies {
            implementation(project(":libs:testing"))
        }
        desktopTest.dependencies {
            // Reads the model's Kotlin visibility for ComposeStabilityListTest; nothing ships it.
            implementation(libs.kotlin.reflect)
        }
    }
}

// The stability list is read by ComposeStabilityListTest, so an edit of the list alone runs the tests again. ProbeSongsTest
// reads the songs a PROBE_CORPUS file holds, outside the checkout, so a run with it set always runs.
tasks.named<Test>("desktopTest") {
    val probeCorpus = providers.environmentVariable("PROBE_CORPUS")
    inputs.file(rootProject.file("gradle/compose-stability.conf")).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("composeStability")
    inputs.property("probeCorpus", probeCorpus.orElse(""))
    outputs.doNotCacheIf("PROBE_CORPUS names songs outside the checkout") { probeCorpus.isPresent }
    outputs.upToDateWhen { !probeCorpus.isPresent }
}
