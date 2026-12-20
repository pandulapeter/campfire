/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
import org.jetbrains.kotlin.gradle.targets.js.npm.tasks.KotlinNpmInstallTask
import org.jetbrains.kotlin.gradle.targets.js.npm.tasks.KotlinToolingSetupTask

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.multiplatformLibrary) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.androidx.baselineprofile) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.hyperether.localization) apply false
    alias(libs.plugins.koin.compiler) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// yarn 1 can exit with success having installed nothing, which Gradle takes for an install: webpack is then the one to
// fail, half an hour later, on the first package it cannot resolve. yarn writes its integrity file last, so a folder
// without one was not installed, and the build fails here, in words gradlew_retrying.sh retries. In every CI run it
// happened in, the tooling's yarn was running beside this one, so the two run one after the other, which costs nothing:
// they take one lock, which lets only one of them work anyway.
tasks.withType<KotlinNpmInstallTask>().configureEach {
    mustRunAfter(tasks.withType<KotlinToolingSetupTask>())
    val integrity = nodeModules.file(".yarn-integrity")
    doLast {
        check(integrity.get().asFile.exists()) { "yarn ended without installing: ${integrity.get().asFile} is missing." }
    }
}
