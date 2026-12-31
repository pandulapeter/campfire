/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import com.pandulapeter.campfire.AudienceKeys.Listener
import java.awt.Component
import java.awt.event.KeyEvent
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AudienceKeysTest {

    private val component = object : Component() {}
    private val keys = AudienceKeys()

    @Test
    fun `a key held as the focus moves is heard no more until it is let go of`() {
        assertEquals(Listener.APP, press(at = 0, over = AUDIENCE))
        assertEquals(Listener.APP, press(at = 500, over = AUDIENCE))
        assertNull(press(at = 530, over = APP))
        assertNull(hear(KeyEvent.KEY_TYPED, at = 530, over = APP))
        assertEquals(Listener.APP, release(at = 560, over = APP))
        assertEquals(Listener.APP, press(at = 600, over = APP))
        assertEquals(Listener.APP, hear(KeyEvent.KEY_TYPED, at = 600, over = APP))
    }

    @Test
    fun `a press of the audience's window is never the app's while it is held`() {
        assertEquals(Listener.AUDIENCE, press(at = 0, over = AUDIENCE, listener = Listener.AUDIENCE))
        assertNull(press(at = 500, over = AUDIENCE))
        assertNull(press(at = 530, over = APP))
        assertEquals(Listener.AUDIENCE, release(at = 560, over = APP))
        assertEquals(Listener.APP, press(at = 600, over = APP))
    }

    @Test
    fun `a press whose release was lost gives way to the next`() {
        press(at = 0, over = AUDIENCE, listener = Listener.AUDIENCE)
        assertEquals(Listener.APP, press(at = 2_500, over = AUDIENCE))
    }

    @Test
    fun `another program taking the focus lets go of the app's keys alone`() {
        press(at = 0, over = AUDIENCE, code = KeyEvent.VK_B)
        press(at = 10, over = AUDIENCE, listener = Listener.AUDIENCE)
        assertEquals(setOf(KeyEvent.VK_B), keys.releaseForApp())
        assertEquals(emptySet(), keys.releaseForApp())
    }

    /** The keyboard over two windows, the focus moving between them at any moment, against the same keys pressed over the app alone. */
    @Test
    fun `every press reaches the app once wherever the focus goes meanwhile`() = repeat(5_000) { seed ->
        val random = Random(seed)
        val app = App()
        var focused = random.nextWindow()
        val held = mutableSetOf<Int>()
        val expected = mutableListOf<Int>()
        var now = 0L
        repeat(60) {
            now += random.nextLong(20, 400)
            val code = CODES.random(random)
            when (random.nextInt(4)) {
                0 -> focused = random.nextWindow().also { if (focused == APP && it != APP) app.held.clear() }
                1 -> if (held.add(code)) {
                    val listener = if (code == KeyEvent.VK_ESCAPE && focused == AUDIENCE && random.nextBoolean()) Listener.AUDIENCE else Listener.APP
                    if (listener == Listener.APP) expected += code
                    app.hear(press(now, focused, code, listener), code)
                }
                2 -> if (held.remove(code) && release(now, focused, code) == Listener.APP) app.held -= code
                // Only the last key pressed repeats, but whichever does, it is no other press.
                else -> held.forEach { app.hear(press(now, focused, it), it) }
            }
            // Longer silences than a held key's are another press, which is not what is asked here.
            held.forEach { press(now, focused, it).let { listener -> app.hear(listener, it) } }
        }
        held.forEach { if (release(now, focused, it) == Listener.APP) app.held -= it }
        assertEquals(expected, app.presses, "Seed $seed")
        assertEquals(emptySet<Int>(), app.held, "Seed $seed")
    }

    /** What the app takes for a press: a key it does not hold, forgetting all it holds as its window loses the focus. */
    private class App {
        val held = mutableSetOf<Int>()
        val presses = mutableListOf<Int>()

        fun hear(listener: Listener?, code: Int) {
            if (listener == Listener.APP && held.add(code)) presses += code
        }
    }

    private fun Random.nextWindow() = if (nextBoolean()) APP else AUDIENCE

    private fun press(at: Long, over: String, code: Int = KeyEvent.VK_ESCAPE, listener: Listener = Listener.APP) = hear(KeyEvent.KEY_PRESSED, at, over, code, listener)

    private fun release(at: Long, over: String, code: Int = KeyEvent.VK_ESCAPE) = hear(KeyEvent.KEY_RELEASED, at, over, code)

    private fun hear(id: Int, at: Long, over: String, code: Int = KeyEvent.VK_ESCAPE, listener: Listener = Listener.APP) = keys.hear(
        event = if (id == KeyEvent.KEY_TYPED) KeyEvent(component, id, at, 0, KeyEvent.VK_UNDEFINED, 'a') else KeyEvent(component, id, at, 0, code, KeyEvent.CHAR_UNDEFINED),
        over = over,
        listenerOfPress = { listener },
    )

    private companion object {
        const val APP = "app"
        const val AUDIENCE = "audience"
        val CODES = listOf(KeyEvent.VK_ESCAPE, KeyEvent.VK_PAGE_DOWN, KeyEvent.VK_F)
    }
}
