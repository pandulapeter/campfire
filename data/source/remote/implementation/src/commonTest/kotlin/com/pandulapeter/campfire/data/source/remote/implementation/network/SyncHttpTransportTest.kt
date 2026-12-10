/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.network

import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.implementation.auth.OAuthTokenResponse
import io.ktor.client.engine.mock.respond
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * How a call reaches a sync service whatever the provider: the waits it is asked for, the retries of a call that got
 * no answer, and the one renewal a refusal gets. The waiting happens in virtual time.
 */
class SyncHttpTransportTest {

    @Test
    fun `a plain refusal renews the token once and then is a refusal`() = runTest {
        var tokenRequestCount = 0
        val service = TestSyncService { request ->
            if (request.url.toString() == TEST_TOKEN_URL) {
                tokenRequestCount++
                respondTokens("""{"access_token":"renewed","expires_in":14400}""")
            } else {
                respond(content = "invalid", status = HttpStatusCode.Unauthorized)
            }
        }
        assertFailsWith<SyncAuthorizationException> { service.call() }
        assertEquals(expected = 1, actual = tokenRequestCount)
    }

    @Test
    fun `a refusal no renewal cures is thrown at once without renewing the token`() = runTest {
        var tokenRequestCount = 0
        val service = TestSyncService { request ->
            if (request.url.toString() == TEST_TOKEN_URL) {
                tokenRequestCount++
                respondTokens("""{"access_token":"renewed","expires_in":14400}""")
            } else {
                respond(content = "beyond_renewal", status = HttpStatusCode.Unauthorized)
            }
        }
        assertFailsWith<BeyondRenewalException> { service.request() }
        assertEquals(expected = 0, actual = tokenRequestCount)
    }

    @Test
    fun `a rate limited call waits as long as Retry-After asks`() = runTest {
        var requestCount = 0
        val service = TestSyncService {
            if (++requestCount == 1) {
                respond(content = "", status = HttpStatusCode.TooManyRequests, headers = headersOf(HttpHeaders.RetryAfter, "60"))
            } else {
                respondTokens("done")
            }
        }
        assertEquals(expected = "done", actual = service.call())
        assertTrue(currentTime in 60_000L..<60_500L, "Waited $currentTime ms rather than the 60 s that were asked for.")
    }

    @Test
    fun `a wait the body asks for is taken over Retry-After`() = runTest {
        var requestCount = 0
        val service = TestSyncService {
            if (++requestCount == 1) {
                respond(content = "wait=10", status = HttpStatusCode.TooManyRequests, headers = headersOf(HttpHeaders.RetryAfter, "60"))
            } else {
                respondTokens("done")
            }
        }
        service.call()
        assertTrue(currentTime in 10_000L..<10_500L, "Waited $currentTime ms rather than the 10 s the body asked for.")
    }

    @Test
    fun `an answer the service marks as asking to slow down is sent again`() = runTest {
        var requestCount = 0
        val service = TestSyncService {
            if (++requestCount <= 3) respond(content = "slow_down", status = HttpStatusCode.Conflict) else respondTokens("done")
        }
        assertEquals(expected = "done", actual = service.call())
        assertEquals(expected = 4, actual = requestCount)
    }

    @Test
    fun `any other answer is handed back at once`() = runTest {
        var requestCount = 0
        val service = TestSyncService {
            requestCount++
            respond(content = "conflict", status = HttpStatusCode.Conflict)
        }
        assertEquals(expected = HttpStatusCode.Conflict, actual = service.request().status)
        assertEquals(expected = 1, actual = requestCount)
        assertEquals(expected = 0L, actual = currentTime)
    }

    /** The other transfers of a run going on sending while one waits would keep the service's limit hit. */
    @Test
    fun `a wait one call is asked for holds back every other call of the transport`() = runTest {
        val sentAt = mutableListOf<Long>()
        val service = TestSyncService(engineDispatcher = StandardTestDispatcher(testScheduler)) {
            sentAt += currentTime
            if (sentAt.size == 1) respond(content = "", status = HttpStatusCode.TooManyRequests, headers = headersOf(HttpHeaders.RetryAfter, "2")) else respondTokens("done")
        }
        launch { service.call() }
        runCurrent()
        assertEquals(expected = 1, actual = sentAt.size)
        repeat(5) { launch { service.call() } }
        advanceTimeBy(1_999)
        assertEquals(expected = 1, actual = sentAt.size)
        advanceUntilIdle()
        assertEquals(expected = 7, actual = sentAt.size)
        assertTrue(sentAt.drop(1).all { it >= 2_000L }, "Sent at $sentAt.")
    }

    /** Dropbox asks for a second at a time, so a count of waits would give up on a first upload within seconds. */
    @Test
    fun `a call rate limited a second at a time is waited out for minutes`() = runTest {
        var requestCount = 0
        val service = TestSyncService {
            if (++requestCount <= 150) {
                respond(content = "", status = HttpStatusCode.TooManyRequests, headers = headersOf(HttpHeaders.RetryAfter, "1"))
            } else {
                respondTokens("done")
            }
        }
        assertEquals(expected = "done", actual = service.call())
        assertTrue(currentTime >= 150_000L, "Waited $currentTime ms.")
    }

    @Test
    fun `a call rate limited for longer than its patience is handed back`() = runTest {
        val service = TestSyncService {
            respond(content = "", status = HttpStatusCode.TooManyRequests, headers = headersOf(HttpHeaders.RetryAfter, "1"))
        }
        assertEquals(expected = HttpStatusCode.TooManyRequests, actual = service.request().status)
        assertTrue(currentTime in 300_000L..<302_000L, "Gave up after $currentTime ms rather than about five minutes.")
    }

    /**
     * A service taking four calls at once, sent twelve at a time as the engine sends its transfers: released together
     * after every wait, the held calls would be limited again together and give up within a few rounds.
     */
    @Test
    fun `the calls held back by a rate limit go out at the pace the service takes`() = runTest {
        var inFlight = 0
        var rateLimited = 0
        val service = TestSyncService(engineDispatcher = StandardTestDispatcher(testScheduler)) {
            try {
                if (++inFlight > 4) {
                    rateLimited++
                    respond(content = "", status = HttpStatusCode.TooManyRequests, headers = headersOf(HttpHeaders.RetryAfter, "1"))
                } else {
                    delay(100)
                    respondTokens("done")
                }
            } finally {
                inFlight--
            }
        }
        val answers = (1..12).map { async { List(10) { service.call() } } }.awaitAll().flatten()
        assertEquals(expected = List(120) { "done" }, actual = answers)
        assertTrue(rateLimited < 30, "Rate limited $rateLimited times in 120 calls.")
    }

    @Test
    fun `nothing is held back before a rate limit`() = runTest {
        var inFlight = 0
        var mostInFlight = 0
        val service = TestSyncService(engineDispatcher = StandardTestDispatcher(testScheduler)) {
            mostInFlight = maxOf(mostInFlight, ++inFlight)
            delay(100)
            inFlight--
            respondTokens("done")
        }
        (1..12).map { async { service.call() } }.awaitAll()
        assertEquals(expected = 12, actual = mostInFlight)
    }

    @Test
    fun `a call cancelled in flight gives its place back`() = runTest {
        var requestCount = 0
        val hasStarted = CompletableDeferred<Unit>()
        val service = TestSyncService(engineDispatcher = StandardTestDispatcher(testScheduler)) {
            when (++requestCount) {
                // One call alone rate limited leaves room for one call at a time.
                1 -> respond(content = "", status = HttpStatusCode.TooManyRequests, headers = headersOf(HttpHeaders.RetryAfter, "1"))
                3 -> {
                    hasStarted.complete(Unit)
                    awaitCancellation()
                }

                else -> respondTokens("done")
            }
        }
        service.call()
        val stuck = launch { val _ = runCatching { service.request() } }
        hasStarted.await()
        stuck.cancelAndJoin()
        assertEquals(expected = "done", actual = service.call())
    }

    @Test
    fun `a wait for the service’s own trouble holds back no other call`() = runTest {
        val sentAt = mutableListOf<Long>()
        val service = TestSyncService(engineDispatcher = StandardTestDispatcher(testScheduler)) {
            sentAt += currentTime
            if (sentAt.size == 1) respond(content = "", status = HttpStatusCode.ServiceUnavailable) else respondTokens("done")
        }
        launch { service.call() }
        runCurrent()
        launch { service.call() }
        runCurrent()
        assertEquals(expected = listOf(0L, 0L), actual = sentAt)
        advanceUntilIdle()
    }

    /** A service having trouble of its own says nothing about when it will be over, so the wait grows instead. */
    @Test
    fun `an unavailable service is waited for longer every time and handed back after six waits`() = runTest {
        var requestCount = 0
        val service = TestSyncService {
            requestCount++
            respond(content = "", status = HttpStatusCode.ServiceUnavailable)
        }
        assertEquals(expected = HttpStatusCode.ServiceUnavailable, actual = service.request().status)
        assertEquals(expected = 7, actual = requestCount)
        // 2 + 4 + 8 + 16 + 32 + 32 seconds, and less than a second of jitter on each.
        assertTrue(currentTime in 94_000L..<97_000L, "Waited $currentTime ms rather than about 94 s.")
    }

    @Test
    fun `a request a proxy gave up on is sent again`() = runTest {
        var requestCount = 0
        val service = TestSyncService {
            if (++requestCount == 1) respond(content = "", status = HttpStatusCode.RequestTimeout) else respondTokens("done")
        }
        assertEquals(expected = "done", actual = service.call())
    }

    /** Anything far past a service's own rate limits comes from something in between, and "syncing" must not sit for a day. */
    @Test
    fun `a wait longer than the cap ends the run instead of being waited`() = runTest {
        val service = TestSyncService {
            respond(content = "", status = HttpStatusCode.ServiceUnavailable, headers = headersOf(HttpHeaders.RetryAfter, "121"))
        }
        val exception = assertFailsWith<SyncNetworkException> { service.request() }
        assertEquals(expected = "Test service asked to wait 121 s.", actual = exception.message)
        assertTrue(currentTime < 1_000L, "Waited $currentTime ms before giving up.")
    }

    @Test
    fun `a wait at the cap is waited`() = runTest {
        var requestCount = 0
        val service = TestSyncService {
            if (++requestCount == 1) {
                respond(content = "wait=120", status = HttpStatusCode.ServiceUnavailable)
            } else {
                respondTokens("done")
            }
        }
        service.call()
        assertTrue(currentTime >= 120_000L, "Waited $currentTime ms rather than the 120 s that were asked for.")
    }

    @Test
    fun `a timeout on every attempt is tried seven times and is then the service not being reached`() = runTest {
        var attempts = 0
        val service = TestSyncService {
            attempts++
            throw SocketTimeoutException("Stalled")
        }
        assertIs<SocketTimeoutException>(assertFailsWith<SyncNetworkException> { service.request() }.cause)
        assertEquals(expected = 7, actual = attempts)
    }

    /** A device that is plainly offline hears so within seconds, not after the minute and a half a timeout is given. */
    @Test
    fun `a failure that is not a timeout is given up on after a few attempts`() = runTest {
        var attempts = 0
        val service = TestSyncService {
            attempts++
            throw IOException("Connection reset")
        }
        assertFailsWith<SyncNetworkException> { service.request() }
        assertEquals(expected = 4, actual = attempts)
        assertTrue(currentTime < 20_000L, "Waited $currentTime ms before giving up.")
    }

    /** A first sync is expected to be rate limited, and that must not use up the retries of a cell handover. */
    @Test
    fun `the waits asked for and the failures without an answer are counted apart`() = runTest {
        var requests = 0
        val service = TestSyncService {
            when (++requests) {
                in 1..3 -> throw IOException("Connection reset")
                in 4..9 -> respond(content = "", status = HttpStatusCode.TooManyRequests)
                else -> respondTokens("done")
            }
        }
        assertEquals(expected = "done", actual = service.call())
        assertEquals(expected = 10, actual = requests)
    }

    /** What the browser engine throws for a `fetch` that failed: a `kotlin.Error`, not an `Exception`. */
    @Test
    fun `a request the browser could not send is the service not being reached`() = runTest {
        val service = TestSyncService { throw Error("Fail to fetch") }
        assertFailsWith<SyncNetworkException> { service.request() }
    }

    @Test
    fun `a cancellation nobody asked for is the service not being reached`() = runTest {
        val service = TestSyncService { throw CancellationException("The engine gave up.") }
        assertFailsWith<SyncNetworkException> { service.request() }
    }

    @Test
    fun `a request that is cancelled stays a cancellation`() = runTest {
        val hasStarted = CompletableDeferred<Unit>()
        val service = TestSyncService {
            hasStarted.complete(Unit)
            awaitCancellation()
        }
        var failure: Throwable? = null
        val job = launch { failure = runCatching { service.request() }.exceptionOrNull() }
        hasStarted.await()
        job.cancelAndJoin()
        assertIs<CancellationException>(failure)
    }

    @Test
    fun `an answer that cannot be decoded is the network failing`() {
        val exception = assertFailsWith<SyncNetworkException> {
            decodeSyncAnswer("Test service", OAuthTokenResponse.serializer(), "<html>Portal</html>")
        }
        assertEquals(expected = "Test service's answer could not be read.", actual = exception.message)
    }

    @Test
    fun `an answer of the service’s passes through the transport as it is`() = runTest {
        assertFailsWith<SyncApiException> { syncTransport("Test service") { throw SyncApiException("Refused") } }
    }
}
