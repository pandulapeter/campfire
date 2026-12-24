/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.audioSession

import com.pandulapeter.campfire.audioSession.AudioSessionUse.MIXED_PLAYBACK
import com.pandulapeter.campfire.audioSession.AudioSessionUse.PLAYBACK
import com.pandulapeter.campfire.audioSession.AudioSessionUse.RECORDING
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SharedAudioSessionTest {

    private val system = FakeSystemAudioSession()
    private val session = SharedAudioSession(system)

    @Test
    fun `a click ringing out leaves the session to the tuner opened meanwhile`() {
        val click = acquire(PLAYBACK)
        val microphone = acquire(RECORDING)

        session.release(click)
        assertTrue(system.isActive)
        assertEquals(RECORDING, system.use)

        session.release(microphone)
        assertFalse(system.isActive)
        assertEquals(1, system.deactivations)
    }

    @Test
    fun `the session is given back once and by its last holder in every order`() {
        val orders = AudioSessionUse.entries.permutations()
        for (acquired in orders) for (released in orders) {
            val system = FakeSystemAudioSession()
            val session = SharedAudioSession(system)
            val holds = acquired.associateWith { assertNotNull(session.acquire(it)) }
            released.forEachIndexed { index, use ->
                assertTrue(system.isActive, "$acquired released as $released, before $use")
                session.release(holds.getValue(use))
                assertEquals(if (index == released.lastIndex) 1 else 0, system.deactivations, "$acquired released as $released, after $use")
            }
        }
    }

    @Test
    fun `the session is set up for the most any holder needs whoever came first`() {
        for (acquired in AudioSessionUse.entries.permutations()) {
            val system = FakeSystemAudioSession()
            val session = SharedAudioSession(system)
            acquired.forEachIndexed { index, use ->
                session.acquire(use)
                assertEquals(acquired.take(index + 1).max(), system.use, "$acquired, after $use")
            }
        }
    }

    @Test
    fun `a session taken anew carries nothing of the one before`() {
        session.release(acquire(RECORDING))

        acquire(MIXED_PLAYBACK)

        assertEquals(MIXED_PLAYBACK, system.use)
    }

    @Test
    fun `a hold given back twice does not take the session from another`() {
        val click = acquire(PLAYBACK)
        acquire(PLAYBACK)

        session.release(click)
        session.release(click)

        assertTrue(system.isActive)
    }

    @Test
    fun `an activation refused holds nothing`() {
        system.isRefusing = true
        assertNull(session.acquire(RECORDING))
        system.isRefusing = false

        val tone = acquire(PLAYBACK)
        assertEquals(PLAYBACK, system.use)
        session.release(tone)

        assertFalse(system.isActive)
        assertEquals(1, system.deactivations)
    }

    @Test
    fun `an activation refused leaves the session to who held it`() {
        val click = acquire(PLAYBACK)
        system.isRefusing = true
        assertNull(session.acquire(RECORDING))

        assertTrue(system.isActive)
        session.release(click)

        assertEquals(1, system.deactivations)
    }

    @Test
    fun `a session interrupted is activated again for who asks before its holders let go`() {
        val click = acquire(PLAYBACK)
        system.interrupt()

        val microphone = acquire(RECORDING)
        assertTrue(system.isActive)
        session.release(click)
        assertTrue(system.isActive)

        session.release(microphone)
        assertFalse(system.isActive)
    }

    @Test
    fun `a session reset is set up again for who asks before its holders let go`() {
        val microphone = acquire(RECORDING)
        system.resetMediaServices()

        val tone = acquire(PLAYBACK)
        assertTrue(system.isActive)
        assertEquals(RECORDING, system.use)
        session.release(microphone)
        assertTrue(system.isActive)

        session.release(tone)
        assertFalse(system.isActive)
    }

    private fun acquire(use: AudioSessionUse) = assertNotNull(session.acquire(use))

    private fun <T> List<T>.permutations(): List<List<T>> =
        if (size <= 1) listOf(this) else flatMap { first -> (this - first).permutations().map { listOf(first) + it } }
}
