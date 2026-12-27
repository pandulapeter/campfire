/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.print.PrintSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class PrintSourceEffectTest {

    private val unanalysed = PrintSource(title = "Songs", kind = PrintSource.Kind.SONGS, songs = emptyList(), isAnalysed = false)
    private val printed = unanalysed.copy(isAnalysed = true)
    private var analysis = CompletableDeferred<PrintSource>()
    private var analysisCount = 0

    @Test
    fun `the songs are analysed once the PDF is picked and stay so`() = runTest {
        val state = reading(PrintSettings.Format.FILES)
        advanceTimeBy(10.seconds)
        assertEquals(unanalysed, state.source)
        assertEquals(0, analysisCount)

        state.pick(PrintSettings.Format.PDF)
        runCurrent()
        assertEquals(unanalysed, state.source)
        analysis.complete(printed)
        runCurrent()
        assertEquals(printed, state.source)

        state.pick(PrintSettings.Format.FILES)
        state.pick(PrintSettings.Format.PDF)
        runCurrent()
        assertEquals(printed, state.source)
        assertEquals(1, analysisCount)
    }

    @Test
    fun `a PDF whose songs take long to analyse shows its options meanwhile`() = runTest {
        val state = reading(PrintSettings.Format.PDF)
        advanceTimeBy(1.seconds)
        assertEquals(unanalysed, state.source)
        analysis.complete(printed)
        runCurrent()
        assertEquals(printed, state.source)
    }

    @Test
    fun `a PDF whose songs are analysed at once shows its options whole`() = runTest {
        val state = reading(PrintSettings.Format.PDF)
        runCurrent()
        assertNull(state.source)
        analysis.complete(printed)
        runCurrent()
        assertEquals(printed, state.source)
        advanceTimeBy(1.seconds)
        assertEquals(printed, state.source)
    }

    @Test
    fun `another player has the songs analysed again and the last ones stay shown until they are`() = runTest {
        val state = reading(PrintSettings.Format.PDF)
        analysis.complete(printed)
        runCurrent()
        val ukulele = PrintPlayer(instrument = UserPreferences.Instrument.UKULELE)
        analysis = CompletableDeferred()
        state.player = ukulele
        Snapshot.sendApplyNotifications()
        advanceTimeBy(10.seconds)
        assertEquals(printed to PrintPlayer(), state.source to state.analysedPlayer)

        val forUkulele = printed.copy(instrument = UserPreferences.Instrument.UKULELE)
        analysis.complete(forUkulele)
        runCurrent()
        assertEquals(forUkulele to ukulele, state.source to state.analysedPlayer)
        assertEquals(2, analysisCount)
    }

    private fun TestScope.reading(format: PrintSettings.Format) = ExportState(
        settings = mutableStateOf(PrintSettings(format = format)),
        pickedFormat = mutableStateOf(null),
        source = mutableStateOf(null),
        failed = mutableStateOf(false),
        attempt = mutableIntStateOf(0),
        page = mutableIntStateOf(0),
        pageView = mutableStateOf(PageView()),
        layoutFailed = mutableStateOf(false),
        leftOut = mutableStateOf(emptySet()),
        player = mutableStateOf(PrintPlayer()),
        analysedPlayer = mutableStateOf(PrintPlayer()),
    ).also { state ->
        backgroundScope.launch {
            state.readSource(
                read = { unanalysed },
                analysed = { _, _ ->
                    analysisCount++
                    analysis.await()
                },
            )
        }
    }

    private fun ExportState.pick(format: PrintSettings.Format) {
        settings = settings.copy(format = format)
        Snapshot.sendApplyNotifications()
    }
}
