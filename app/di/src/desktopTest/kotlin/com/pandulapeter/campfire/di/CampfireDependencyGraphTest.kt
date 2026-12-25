/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.di

import androidx.compose.runtime.snapshots.Snapshot
import com.pandulapeter.campfire.domain.api.library.LoadScreenDataUseCase
import com.pandulapeter.campfire.presentation.localization.AppLocale
import com.pandulapeter.campfire.presentation.localization.currentLanguage
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * In a JVM where nothing else has read a string, since the first to do so is what this is about: the only test of a
 * module without others.
 */
class CampfireDependencyGraphTest {

    @Test
    fun `a composition under way can read the language after another thread did`() {
        startCampfireDependencyGraph { modules(module { single<LoadScreenDataUseCase> { NoScreenData } }) }
        val composition = Snapshot.takeMutableSnapshot()
        try {
            thread { currentLanguage.value }.join()
            assertEquals(expected = AppLocale.DEFAULT, actual = composition.enter { currentLanguage.value })
        } finally {
            composition.dispose()
            stopKoin()
        }
    }

    /** Never the real one, which would read the library of whoever runs the test. */
    private object NoScreenData : LoadScreenDataUseCase {
        override suspend fun invoke(isRescan: Boolean) = Unit
    }
}
