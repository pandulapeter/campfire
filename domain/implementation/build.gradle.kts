/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
import com.pandulapeter.campfire.buildLogic.caching.PathSystemProperty

plugins {
    id("campfire-library")
    id("campfire-koin")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":domain:api"))
            implementation(project(":data:repository:api"))
            implementation(project(":data:formats"))
            implementation(project(":libs:chord-sheet"))
            implementation(libs.kotlin.coroutines)
        }
        commonTest.dependencies {
            implementation(project(":libs:testing"))
        }
        // PageCorpusTest reads the page corpus's labelled pages.
        named("desktopTest").dependencies {
            implementation(libs.kotlin.serialization.json)
        }
    }
}

tasks.named<Test>("desktopTest") {
    val pageCorpus = project.property("campfire.pageCorpus").toString()
    systemProperty("campfire.pageCorpus", pageCorpus)
    inputs.property("pageCorpus", pageCorpus)
    if (pageCorpus.isNotBlank()) inputs.files(fileTree(pageCorpus) { include("pages/**", "labels/**") }).withPropertyName("pageCorpusPages")
    // The two models :presentation ships, which PageCorpusTest runs over the corpus's labelled pages as the app chooses them.
    val files = "presentation/resources/src/commonMain/composeResources/files"
    jvmArgumentProviders.add(PathSystemProperty("pageModelWeights", rootProject.file("$files/page-model.bin")))
    jvmArgumentProviders.add(PathSystemProperty("pageModelMarkedWeights", rootProject.file("$files/page-model-marked.bin")))
}
