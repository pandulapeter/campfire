/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.audience

import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class AudienceControllerTest {

    private val scope = TestScope(UnconfinedTestDispatcher())
    private val isEnabled = MutableStateFlow(true)
    private val messageSink = MessageSink(scope.backgroundScope)
    private val controller = AudienceController(scope = scope.backgroundScope, isEnabled = isEnabled, messageSink = messageSink)

    @Test
    fun `a page is shown only while there is a screen to show it on`() {
        controller.publish(owner = this, frame = frame("One"))
        assertNull(controller.frame.value)
        controller.present(PROJECTOR)
        assertEquals("One", controller.frame.value?.title)
        controller.stop()
        assertNull(controller.frame.value)
        assertNull(controller.target.value)
    }

    @Test
    fun `a blackout ends in the page the performer has reached and in the mode it began in`() {
        controller.present(PROJECTOR)
        controller.setMode(AudienceMode.LYRICS_AND_CHORDS)
        controller.publish(owner = this, frame = frame("One"))
        assertTrue(controller.toggleBlackout())
        assertNull(controller.frame.value)
        controller.publish(owner = this, frame = frame("Two"))
        assertNull(controller.frame.value)
        controller.toggleBlackout()
        assertEquals("Two", controller.frame.value?.title)
        assertEquals(AudienceMode.LYRICS_AND_CHORDS, controller.mode.value)
    }

    @Test
    fun `picking a mode or a view ends a blackout`() {
        controller.present(PROJECTOR)
        controller.publish(owner = this, frame = frame("One"))
        listOf({ controller.setMode(AudienceMode.LYRICS) }, { controller.setView(AudienceView.SECTION) }).forEach { pick ->
            controller.toggleBlackout()
            pick()
            assertFalse(controller.isBlackedOut.value)
            assertEquals("One", controller.frame.value?.title)
        }
        assertEquals(AudienceView.SECTION, controller.view.value)
    }

    @Test
    fun `with nothing presented there is nothing to black out`() {
        assertFalse(controller.toggleBlackout())
        controller.present(PROJECTOR)
        controller.toggleBlackout()
        controller.stop()
        controller.present(PROJECTOR)
        assertFalse(controller.isBlackedOut.value)
    }

    @Test
    fun `a window the browser refused ends in a message of its own`() {
        controller.present(AudienceTarget.NewWindow)
        controller.onTargetRefused()
        assertNull(controller.target.value)
        assertEquals<List<Message>>(listOf(Message.AudienceWindowBlocked), messageSink.messageQueue.value.map { it.value })
    }

    @Test
    fun `a window that left its screen is said to be a window and can be sent to that screen again`() {
        controller.publish(owner = this, frame = frame("One"))
        controller.present(PROJECTOR)
        controller.toggleBlackout()
        controller.onTargetMoved(AudienceTarget.NewWindow)
        assertEquals<AudienceTarget?>(AudienceTarget.NewWindow, controller.target.value)
        assertTrue(controller.isBlackedOut.value)
        controller.present(PROJECTOR)
        assertEquals<AudienceTarget?>(PROJECTOR, controller.target.value)
        assertEquals("One", controller.frame.value?.title)
    }

    @Test
    fun `a target picked where it is shown already brings it forward and changes nothing else`() {
        var repeatedPicks = 0
        scope.backgroundScope.launch { controller.repeatedPicks.collect { repeatedPicks++ } }
        controller.present(PROJECTOR)
        controller.toggleBlackout()
        assertEquals(0, repeatedPicks)
        controller.present(PROJECTOR)
        assertEquals(1, repeatedPicks)
        assertTrue(controller.isBlackedOut.value)
    }

    @Test
    fun `a window closed out of its full screen stays closed`() {
        controller.present(PROJECTOR)
        controller.stop()
        controller.onTargetMoved(AudienceTarget.NewWindow)
        assertNull(controller.target.value)
    }

    @Test
    fun `a screen unplugged ends the presentation with one message`() {
        controller.onTargetsChanged(listOf(PROJECTOR, AudienceTarget.NewWindow))
        controller.present(PROJECTOR)
        controller.onTargetsChanged(listOf(AudienceTarget.NewWindow))
        controller.onTargetGone()
        assertNull(controller.target.value)
        assertEquals<List<Message>>(listOf(Message.AudienceScreenGone), messageSink.messageQueue.value.map { it.value })
    }

    @Test
    fun `a screen that changed its size or another one unplugged ends nothing`() {
        controller.onTargetsChanged(listOf(PROJECTOR, PROJECTOR.copy(id = "2")))
        controller.present(PROJECTOR)
        controller.onTargetsChanged(listOf(PROJECTOR.copy(size = 1280 to 720)))
        assertEquals<AudienceTarget?>(PROJECTOR, controller.target.value)
        assertTrue(messageSink.messageQueue.value.isEmpty())
    }

    @Test
    fun `stopping by hand says nothing`() {
        controller.present(PROJECTOR)
        controller.stop()
        assertTrue(messageSink.messageQueue.value.isEmpty())
    }

    @Test
    fun `switching the feature off stops the presentation`() {
        controller.present(AudienceTarget.NewWindow)
        isEnabled.value = false
        assertNull(controller.target.value)
    }

    @Test
    fun `a song closed after the next has opened leaves the next one’s page`() {
        controller.present(PROJECTOR)
        controller.publish(owner = "first", frame = frame("One"))
        controller.publish(owner = "second", frame = frame("Two"))
        controller.clear(owner = "first")
        assertEquals("Two", controller.frame.value?.title)
        controller.clear(owner = "second")
        assertNull(controller.frame.value)
    }

    private companion object {
        val PROJECTOR = AudienceTarget.Screen(id = "1", name = "Projector", size = 1920 to 1080)

        fun frame(title: String) = AudienceFrame(mode = AudienceMode.LYRICS, title = title, accentColor = 0)
    }
}
