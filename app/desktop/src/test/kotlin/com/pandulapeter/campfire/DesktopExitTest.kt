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

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class DesktopExitTest {

    /** What happened, in its order. */
    private val events = mutableListOf<String>()

    /** The answers the exits asked for still wait for, a question's or a running save's, in their order. */
    private val confirmations = ArrayDeque<CompletableDeferred<Boolean>>()

    /** The settling of the exit under way. */
    private lateinit var settling: CompletableDeferred<Unit>

    private val exit = DesktopExit(
        comeForward = { events += "forward" },
        confirm = { CompletableDeferred<Boolean>().also { confirmations += it }.await() },
        settle = { isCalledOff ->
            settling = CompletableDeferred()
            settling.await()
            events += "settled"
            !isCalledOff()
        },
    )

    /** The ways the app is asked for, each as the code that hears of it passes it on, and what each does to a running app. */
    private enum class Request(val opened: List<String>) {
        FILE(opened = listOf("file")),
        LINK(opened = listOf("link")),
        DOCK(opened = emptyList()),
        INSTANCE_WITH_FILE(opened = listOf("handed over", "shown")),
        INSTANCE(opened = listOf("shown")),
        ;

        /** Whether there is something to open, which an exit's question does not make the app forget. */
        val isHeldByQuestion get() = this != DOCK && this != INSTANCE
    }

    private fun ask(request: Request): Boolean = when (request) {
        Request.FILE -> exit.open { events += "file" }
        Request.LINK -> exit.open { events += "link" }
        Request.DOCK -> exit.show { }
        Request.INSTANCE_WITH_FILE -> exit.open { events += "handed over" } && exit.show { events += "shown" }
        Request.INSTANCE -> exit.show { events += "shown" }
    }

    /** Asks for an exit, which then waits for [answer]. */
    private fun TestScope.requestExit(name: String = "quit") {
        launch { exit.leave(end = { events += "$name ends" }, stay = { events += "$name cancelled" }) }
        runCurrent()
    }

    /** Answers the oldest exit still waiting: its save has finished or its question is answered. */
    private fun TestScope.answer(isLeaving: Boolean) {
        confirmations.removeFirst().complete(isLeaving)
        runCurrent()
    }

    private fun TestScope.leave(name: String = "quit") {
        requestExit(name)
        answer(isLeaving = true)
    }

    private fun TestScope.settle() {
        settling.complete(Unit)
        runCurrent()
    }

    /** Runs [test] for each way of asking, on an exit and events of its own. */
    private fun forEachRequest(test: suspend TestScope.(test: DesktopExitTest, request: Request) -> Unit) =
        Request.entries.forEach { request -> runTest { test(DesktopExitTest(), request) } }

    @Test
    fun `a running app does what it is asked at once`() = forEachRequest { test, request ->
        assertTrue(test.ask(request))
        assertEquals(request.opened, test.events)
    }

    @Test
    fun `an exit nothing interrupts ends the process once everything has settled, and takes nothing more`() = forEachRequest { test, request ->
        with(test) {
            leave()
            assertTrue(exit.isLeaving)
            assertEquals(emptyList(), events)
            settle()
            assertEquals(listOf("settled", "quit ends"), events)
            assertTrue(exit.isLeaving)
            assertFalse(ask(request))
            assertEquals(listOf("settled", "quit ends"), events)
        }
    }

    @Test
    fun `whatever asks for a leaving app brings it back once everything has settled`() = forEachRequest { test, request ->
        with(test) {
            leave()
            assertTrue(ask(request))
            assertTrue(exit.isLeaving)
            assertEquals(emptyList(), events)
            settle()
            assertEquals(listOf("settled", "quit cancelled", "forward") + request.opened, events)
            assertFalse(exit.isLeaving)
        }
    }

    @Test
    fun `what there is to open while the exit saves or asks is opened after it, where being looked for changes nothing`() =
        forEachRequest { test, request ->
            with(test) {
                requestExit()
                assertTrue(ask(request))
                assertFalse(exit.isLeaving)
                val shown = request.opened.filter { it == "shown" }
                assertEquals(shown, events)
                events.clear()
                answer(isLeaving = true)
                settle()
                val afterwards = if (request.isHeldByQuestion) listOf("quit cancelled", "forward") + (request.opened - "shown") else listOf("quit ends")
                assertEquals(listOf("settled") + afterwards, events)
            }
        }

    @Test
    fun `what there is to open while the exit asks is opened once the user stays, and at once from then on`() = forEachRequest { test, request ->
        with(test) {
            requestExit()
            ask(request)
            events.clear()
            answer(isLeaving = false)
            assertEquals(listOf("quit cancelled") + if (request.isHeldByQuestion) request.opened - "shown" else emptyList(), events)
            assertFalse(exit.isLeaving)
            events.clear()
            assertTrue(ask(request))
            assertEquals(request.opened, events)
        }
    }

    @Test
    fun `several requests are opened in their order`() = runTest {
        requestExit()
        ask(Request.LINK)
        answer(isLeaving = true)
        ask(Request.INSTANCE_WITH_FILE)
        ask(Request.DOCK)
        ask(Request.FILE)
        settle()
        assertEquals(listOf("settled", "quit cancelled", "forward", "link", "handed over", "shown", "file"), events)
    }

    @Test
    fun `an app that came back leaves again, and what brought it back does not keep it a second time`() = runTest {
        leave(name = "first")
        ask(Request.FILE)
        settle()
        events.clear()
        leave(name = "second")
        assertTrue(exit.isLeaving)
        settle()
        assertEquals(listOf("settled", "second ends"), events)
    }

    @Test
    fun `a logout during a closing window’s question takes over from it, and what was asked for waits for the logout`() = runTest {
        requestExit(name = "close")
        ask(Request.FILE)
        requestExit(name = "logout")
        answer(isLeaving = false)
        assertEquals(listOf("close cancelled"), events)
        answer(isLeaving = true)
        settle()
        assertEquals(listOf("close cancelled", "settled", "logout cancelled", "forward", "file"), events)
    }

    @Test
    fun `a logout during a closing window’s save leaves with it`() = runTest {
        requestExit(name = "close")
        requestExit(name = "logout")
        answer(isLeaving = true)
        answer(isLeaving = true)
        settle()
        assertEquals(listOf("settled", "close ends"), events)
    }

    @Test
    fun `a logout while the app leaves goes with it, or is answered too where the app comes back`() = forEachRequest { test, request ->
        listOf(false, true).forEach { isAsked ->
            with(if (isAsked) test else DesktopExitTest()) {
                leave(name = "close")
                leave(name = "logout")
                if (isAsked) ask(request)
                settle()
                val afterwards = if (isAsked) listOf("close cancelled", "logout cancelled", "forward") + request.opened else listOf("close ends")
                assertEquals(listOf("settled") + afterwards, events)
            }
        }
    }

    @Test
    fun `a logout after a cancelled quit goes on where nothing is asked for meanwhile`() = runTest {
        requestExit(name = "quit")
        answer(isLeaving = false)
        ask(Request.FILE)
        leave(name = "logout")
        settle()
        assertEquals(listOf("quit cancelled", "file", "settled", "logout ends"), events)
    }

    @Test
    fun `a logout still saving when the app comes back leaves again, and what brought it back is opened after that`() = runTest {
        leave(name = "close")
        requestExit(name = "logout")
        ask(Request.FILE)
        settle()
        assertEquals(listOf("settled", "close cancelled", "forward"), events)
        answer(isLeaving = true)
        settle()
        assertEquals(listOf("settled", "close cancelled", "forward", "settled", "logout cancelled", "forward", "file"), events)
    }

    @Test
    fun `another process is told its files are taken by an app that is leaving, and nothing by one that is ending`() = runTest {
        val dataDirectory = Files.createTempDirectory("campfire-exit").toFile()
        try {
            startListeningForOtherInstances(dataDirectory) { arguments -> exit.open { events += arguments } }
            leave()
            assertTrue(sendArguments(dataDirectory, listOf("first.cho")))
            settle()
            assertEquals("first.cho", events.last())
            leave()
            settle()
            assertFalse(sendArguments(dataDirectory, listOf("second.cho")))
        } finally {
            dataDirectory.deleteRecursively()
        }
    }
}
