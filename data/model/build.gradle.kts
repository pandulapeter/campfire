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
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.kotlin.datetime)
            implementation(libs.kotlin.coroutines)
        }
        commonTest.dependencies {
            implementation(project(":libs:testing"))
        }
    }
}

// LibraryCodePageJvmTest reads words of every language the app speaks from its strings.
tasks.named<Test>("desktopTest") {
    jvmArgumentProviders.add(PathSystemProperty("appStrings", rootProject.file("presentation/resources/src/commonMain/composeResources")))
}
