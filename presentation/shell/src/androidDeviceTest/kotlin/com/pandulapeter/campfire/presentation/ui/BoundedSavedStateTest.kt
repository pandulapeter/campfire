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

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Parcel
import androidx.test.platform.app.InstrumentationRegistry
import com.pandulapeter.campfire.presentation.ui.SavingActivity.Setup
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
    fun `saved state no saver holds back leaves the app in a few bytes where it is large`() {
        val saved = savedStateOf(open(Setup(names(LARGE_LIBRARY)))).size
        assertTrue(saved < 10_000, "$saved bytes")
    }

    @Test
    fun `an activity recreated in the same process has a saved state of any size back`() = listOf(SMALL_LIBRARY, LARGE_LIBRARY).forEach { size ->
        listOf(false, true).forEach { savesOnlyShortNames ->
            val activity = open(Setup(names(size), savesOnlyShortNames))
            val monitor = instrumentation.addMonitor(SavingActivity::class.java.name, null, false)
            SavingActivity.setup = Setup(names = emptyList(), savesOnlyShortNames)
            instrumentation.runOnMainSync(activity::recreate)
            val recreated = checkNotNull(monitor.waitForActivityWithTimeout(TIMEOUT_SECONDS * 1_000)) as SavingActivity
            instrumentation.removeMonitor(monitor)
            opened = recreated
            recreated.awaitDrawn()
            assertEquals(names(size), recreated.onScreen, "$size on the screen")
            assertEquals(names(size), recreated.inDialog, "$size in the dialog")
            close()
        }
    }

    @Test
    fun `an activity of a new process has short names back and starts long ones anew`() = listOf(SMALL_LIBRARY to names(SMALL_LIBRARY), LARGE_LIBRARY to NEW_NAMES).forEach { (size, expected) ->
        val saved = savedStateOf(open(Setup(names(size), savesOnlyShortNames = true)))
        close()
        val returned = open(Setup(NEW_NAMES, savesOnlyShortNames = true, savedState = saved.read()))
        assertEquals(expected, returned.onScreen, "$size on the screen")
        assertEquals(expected, returned.inDialog, "$size in the dialog")
        close()
    }

    @Test
    fun `an activity handed a name another process left starts its screens anew`() {
        val saved = savedStateOf(open(Setup(names(LARGE_LIBRARY))))
        close()
        // What this process keeps is another state from here on, as a new process keeps none.
        savedStateOf(open(Setup(names(LARGE_LIBRARY + 1))))
        close()
        assertEquals(NEW_NAMES, open(Setup(NEW_NAMES, savedState = saved.read())).onScreen)
    }

    @Test
    fun `a place to save picked after the process ended reaches the app however many names were on screen`() {
        val asking = open(Setup(names(LARGE_LIBRARY), savesOnlyShortNames = true))
        instrumentation.runOnMainSync { asking.launcher.launch("songs.zip") }
        val requestCode = checkNotNull(asking.requestCode)
        val saved = savedStateOf(asking)
        close()
        val returned = open(Setup(NEW_NAMES, savesOnlyShortNames = true, savedState = saved.read()))
        val place = Uri.parse("content://documents/songs.zip")
        instrumentation.runOnMainSync { returned.activityResultRegistry.dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(place)) }
        assertEquals(place, returned.savePlace)
    }

    /** What the system is handed as [activity] is left, as the bytes it keeps. */
    private fun savedStateOf(activity: SavingActivity): ByteArray {
        val state = Bundle()
        instrumentation.runOnMainSync { instrumentation.callActivityOnSaveInstanceState(activity, state) }
        val parcel = Parcel.obtain()
        parcel.writeBundle(state)
        return parcel.marshall().also { parcel.recycle() }
    }

    private fun ByteArray.read(): Bundle {
        val parcel = Parcel.obtain()
        parcel.unmarshall(this, 0, size)
        parcel.setDataPosition(0)
        return checkNotNull(parcel.readBundle(SavingActivity::class.java.classLoader)).also {
            // Read in full before the parcel goes, as a bundle is only as it is asked.
            it.keySet()
            parcel.recycle()
        }
    }

    private fun open(setup: Setup): SavingActivity {
        SavingActivity.setup = setup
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
        val NEW_NAMES = listOf("new")
    }
}
