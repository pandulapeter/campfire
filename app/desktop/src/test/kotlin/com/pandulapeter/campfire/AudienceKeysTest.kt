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
    private var keys = AudienceKeys()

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

    @Test
    fun `a press over the other window is heard where the release of the last one was lost`() {
        val code = KeyEvent.VK_PAGE_DOWN
        press(at = 0, over = AUDIENCE, code = code)
        assertEquals(Listener.APP, press(at = 700, over = APP, code = code))
        // Held for a while, it is known by its pace.
        press(at = 1_200, over = APP, code = code)
        press(at = 1_230, over = APP, code = code)
        assertNull(press(at = 1_260, over = AUDIENCE, code = code))
        assertEquals(Listener.APP, press(at = 1_900, over = AUDIENCE, code = code))
    }

    @Test
    fun `an escape held is one press though the focus moves before its first repeat`() = listOf(Listener.APP to APP, Listener.AUDIENCE to AUDIENCE).forEach { (listener, over) ->
        val other = if (over == APP) AUDIENCE else APP
        assertEquals(listener, press(at = 0, over = over, listener = listener))
        assertNull(press(at = 500, over = other))
        assertNull(press(at = 530, over = over))
        assertEquals(listener, release(at = 560, over = other))
        assertEquals(Listener.APP, press(at = 600, over = other))
        release(at = 620, over = other)
    }

    @Test
    fun `a key let go of while no window has the focus can be pressed again at once`() {
        press(at = 0, over = AUDIENCE, listener = Listener.AUDIENCE)
        assertEquals(Listener.AUDIENCE, keys.release(KeyEvent.VK_ESCAPE))
        assertNull(keys.release(KeyEvent.VK_ESCAPE))
        assertEquals(Listener.APP, press(at = 300, over = APP))
    }

    /**
     * The keyboard over two windows, the focus moving between them and to other programs at any moment and releases lost,
     * against the same keys pressed over the app alone. A key repeats after a while, as a keyboard's does.
     */
    @Test
    fun `every press reaches the one it is made for once wherever the focus goes meanwhile`() = repeat(5_000) { seed ->
        val random = Random(seed)
        keys = AudienceKeys()
        val app = App()
        var focused = random.nextWindow()
        val pressedAt = mutableMapOf<Int, Long>()
        var escapeOver = focused
        val expected = mutableListOf<Int>()
        var now = 0L
        repeat(60) {
            val code = CODES.random(random)
            when (random.nextInt(9)) {
                // Not between a press and its first repeat, which over another window is taken for a press, but for Escape. One
                // of the app's may move away then, but not back, as the app has forgotten it and nothing has been heard since.
                0, 1 -> if (pressedAt.all { (key, at) -> now - at > FIRST_REPEAT_MILLIS + REPEAT_MILLIS || key == KeyEvent.VK_ESCAPE && (escapeOver == AUDIENCE || focused == APP) }) {
                    focused = random.nextWindow().also { if (focused == APP && it != APP) app.held.clear() }
                }
                2, 3 -> if (code !in pressedAt) {
                    pressedAt[code] = now
                    if (code == KeyEvent.VK_ESCAPE) escapeOver = focused
                    val listener = listenerOf(code, focused)
                    if (listener == Listener.APP) expected += code
                    assertEquals(listener, press(now, focused, code, listener).also { app.hear(it, code) }, "Seed $seed")
                }
                4, 5 -> if (pressedAt.remove(code) != null && release(now, focused, code) == Listener.APP) app.held -= code
                // Another program takes the focus, and hears whatever is let go of.
                6 -> {
                    app.held -= keys.releaseForApp()
                    if (focused == APP) app.held.clear()
                    pressedAt.clear()
                    now += LONG_SILENCE_MILLIS
                }
                // No window has the focus for a moment, in which every key is let go of.
                7 -> {
                    if (focused == APP) app.held.clear()
                    pressedAt.keys.forEach { if (keys.release(it) == Listener.APP) app.held -= it }
                    pressedAt.clear()
                    now += random.nextLong(SHORT_SILENCE_MILLIS)
                    focused = random.nextWindow()
                }
                // Every release is lost to a full screen's animation, which the app is told of once that is over.
                else -> if (pressedAt.isNotEmpty()) {
                    app.held.clear()
                    pressedAt.clear()
                    now += LONG_SILENCE_MILLIS
                }
            }
            repeat(random.nextInt(1, 30)) {
                now += REPEAT_MILLIS
                pressedAt.filterValues { now - it >= FIRST_REPEAT_MILLIS }.keys.forEach { app.hear(press(now, focused, it, listenerOf(it, focused)), it) }
            }
        }
        pressedAt.keys.forEach { if (release(now, focused, it) == Listener.APP) app.held -= it }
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

    private fun listenerOf(code: Int, over: String) = when {
        over == APP -> Listener.APP
        code == KeyEvent.VK_ESCAPE -> Listener.AUDIENCE
        code == KeyEvent.VK_BACK_QUOTE -> Listener.SYSTEM
        else -> Listener.APP
    }

    private fun press(at: Long, over: String, code: Int = KeyEvent.VK_ESCAPE, listener: Listener = Listener.APP) = hear(KeyEvent.KEY_PRESSED, at, over, code, listener)

    private fun release(at: Long, over: String, code: Int = KeyEvent.VK_ESCAPE) = hear(KeyEvent.KEY_RELEASED, at, over, code)

    private fun hear(id: Int, at: Long, over: String, code: Int = KeyEvent.VK_ESCAPE, listener: Listener = Listener.APP) = keys.hear(
        event = if (id == KeyEvent.KEY_TYPED) KeyEvent(component, id, at, 0, KeyEvent.VK_UNDEFINED, 'a') else KeyEvent(component, id, at, 0, code, KeyEvent.CHAR_UNDEFINED),
        isOverAudience = over == AUDIENCE,
        listenerOfPress = { listener },
    )

    private companion object {
        const val APP = "app"
        const val AUDIENCE = "audience"
        val CODES = listOf(KeyEvent.VK_ESCAPE, KeyEvent.VK_PAGE_DOWN, KeyEvent.VK_F, KeyEvent.VK_BACK_QUOTE)
        const val FIRST_REPEAT_MILLIS = 500L
        const val REPEAT_MILLIS = 30L
        const val SHORT_SILENCE_MILLIS = 1_500L
        const val LONG_SILENCE_MILLIS = 2_500L
    }
}
