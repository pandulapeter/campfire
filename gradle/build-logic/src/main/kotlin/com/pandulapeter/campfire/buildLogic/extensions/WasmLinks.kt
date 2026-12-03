/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.buildLogic.extensions

import org.gradle.api.Project
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrLink

/** The Kotlin daemon's memory, as far as linking Kotlin/Wasm programs takes it. */
internal abstract class WasmLinkMemory : BuildService<BuildServiceParameters.None>

/**
 * Links this module's Kotlin/Wasm tests only while at most one other module's are being linked. Each link compiles the
 * whole program, Compose included, and holds it in the one Kotlin daemon every build on the machine shares: one link per
 * Gradle worker runs its heap out. Every other task still runs beside them.
 */
internal fun Project.linkFewWasmProgramsAtATime() {
    val memory = gradle.sharedServices.registerIfAbsent("wasmLinkMemory", WasmLinkMemory::class.java) {
        maxParallelUsages.set(2)
    }
    tasks.withType<KotlinJsIrLink>().configureEach {
        usesService(memory)
    }
}
