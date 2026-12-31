/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import android.content.Intent
import android.os.Bundle
import android.os.Parcel
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class BoundedSavedStateTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var opened: SavingActivity? = null

    @AfterTest
    fun close() = instrumentation.runOnMainSync { opened?.finish() }

    @Test
    fun `the names of a large library held by a screen and by a dialog leave the app in a few bytes`() {
        val saved = savedBytesOf(names(LARGE_LIBRARY))
        assertTrue(saved < 10_000, "$saved bytes")
    }

    @Test
    fun `a small saved state leaves the app whole`() {
        val saved = savedBytesOf(names(SMALL_LIBRARY))
        assertTrue(saved > 2 * SMALL_LIBRARY * NAME_LENGTH * Char.SIZE_BYTES, "$saved bytes")
    }

    @Test
    fun `an activity recreated in the same process has a saved state of any size back`() = listOf(SMALL_LIBRARY, LARGE_LIBRARY).forEach { size ->
        val activity = open(names(size))
        val monitor = instrumentation.addMonitor(SavingActivity::class.java.name, null, false)
        SavingActivity.names = emptyList()
        instrumentation.runOnMainSync(activity::recreate)
        val recreated = checkNotNull(monitor.waitForActivityWithTimeout(TIMEOUT_SECONDS * 1_000)) as SavingActivity
        instrumentation.removeMonitor(monitor)
        opened = recreated
        recreated.awaitDrawn()
        assertEquals(names(size), recreated.onScreen, "$size on the screen")
        assertEquals(names(size), recreated.inDialog, "$size in the dialog")
        close()
    }

    /** How much the system is handed as an activity holding [names] is left. */
    private fun savedBytesOf(names: List<String>): Int {
        val activity = open(names)
        val state = Bundle()
        instrumentation.runOnMainSync { instrumentation.callActivityOnSaveInstanceState(activity, state) }
        val parcel = Parcel.obtain()
        parcel.writeBundle(state)
        return parcel.dataSize().also { parcel.recycle() }
    }

    private fun open(names: List<String>): SavingActivity {
        SavingActivity.names = names
        val intent = Intent(instrumentation.targetContext, SavingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return (instrumentation.startActivitySync(intent) as SavingActivity).also {
            opened = it
            it.awaitDrawn()
        }
    }

    private fun SavingActivity.awaitDrawn() = assertTrue(drawn.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), "nothing was drawn")

    private fun names(size: Int) = List(size) { "$it".padStart(NAME_LENGTH, 'a') }

    private companion object {
        const val LARGE_LIBRARY = 3_000
        const val SMALL_LIBRARY = 100
        const val NAME_LENGTH = 36
        const val TIMEOUT_SECONDS = 30L
    }
}
