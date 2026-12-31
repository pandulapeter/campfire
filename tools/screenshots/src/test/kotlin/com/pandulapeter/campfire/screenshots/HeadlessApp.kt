/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.pandulapeter.campfire.presentation.ui.CampfireViewModel
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.koin.core.module.Module
import org.koin.core.parameter.parametersOf
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream

/**
 * The whole app but its screens, from the view model down to a library folder on disk, with [main] as its main thread: a
 * few milliseconds to start, for a test that runs hundreds of sequences of presses. The test calls what the screens call.
 */
internal class HeadlessApp(val main: VirtualMain, val dataDirectory: File, private val startHost: () -> CampfireAppHost) {
    private var host = startHost()
    private var savedState = SavedStateHandle()
    val koin get() = host.koin

    /** The running start's: read it again after [endProcess], never through a copy taken before. */
    var viewModel = createViewModel()
        private set

    private fun createViewModel() = host.koin.get<CampfireViewModel> { parametersOf(savedState) }.also { host.owner.viewModelStore.put("viewModel", it) }

    /**
     * Has Android end the app, which was left for another one, and starts it again: what the pause writes is written, and of
     * the start before only the files are left, and what its view model had saved as the app was left where the user
     * [isReturnedTo] it from Recents rather than opened it anew. The files stay what they are where nothing of [whileAway] changes them.
     *
     * @param savesAtOnce Whether the state is saved before what is under way is done, as it is where that takes longer than leaving.
     * @param kept What an app opened anew has of what was saved all the same, by its key, as a web page's session storage does.
     */
    fun endProcess(isReturnedTo: Boolean, savesAtOnce: Boolean = false, kept: Set<String> = emptySet(), saveScreens: () -> Unit = {}, whileAway: () -> Unit = {}) {
        fun save() = SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }).also { saveScreens() }
        val writing = viewModel
        fun work() = writing.viewModelScope.coroutineContext.job.children.toSet()
        // Only what the pause starts is waited for beside the writes under way, so that a pause that stored less would be found out.
        val before = work()
        val _ = writing.appExitController.onAppPaused()
        val pausing = work() - before
        val savedAtOnce = if (savesAtOnce) save() else null
        awaitUntil("what the app owes the disk as it is left is written") { pausing.all { it.isCompleted } && !writing.isWriting() }
        val saved = savedAtOnce ?: save()
        host.stop()
        pass(millis = 0)
        whileAway()
        savedState = if (isReturnedTo) saved else SavedStateHandle(kept.associateWith { saved.get<Any>(it) })
        host = startHost()
        viewModel = createViewModel()
        awaitStarted()
    }

    /** Waits for the library to be listed and the draft on the device to be looked at. */
    fun awaitStarted() {
        awaitUntil("the library was read") {
            viewModel.libraryState.songLookup.value.isLibraryRead && viewModel.userPreferences.value != null &&
                !viewModel.editorSession.isEditorDraftRecoveryPending.value && !viewModel.launchState.isLaunchNavigationPending.value
        }
        // What the launch screen says as it goes.
        viewModel.launchState.hasShownApp = true
    }

    fun stop() = host.stop()

    /** Runs what is queued on the main thread now, and lets virtual time pass by [millis]. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun pass(millis: Long) {
        main.scheduler.advanceTimeBy(millis)
        main.scheduler.runCurrent()
    }

    /**
     * Lets the work of the app's real threads (its files, what it computes) come in until [isDone], the main thread's
     * waits passing quickly meanwhile.
     */
    fun awaitUntil(what: String, longestWaitMillis: Long = LONGEST_WAIT_MILLIS, isDone: () -> Boolean) {
        val deadline = System.nanoTime() + longestWaitMillis * 1_000_000
        while (!isDone()) {
            if (System.nanoTime() >= deadline) throw WaitedInVain(what)
            pass(millis = WAIT_STEP_MILLIS)
            if (!isDone()) Thread.sleep(0, WAIT_NANOS)
        }
    }

    private companion object {
        const val LONGEST_WAIT_MILLIS = 10_000L
        const val WAIT_STEP_MILLIS = 10L
        const val WAIT_NANOS = 200_000
    }
}

/** What [HeadlessApp.awaitUntil] waited for did not come. */
internal class WaitedInVain(what: String) : IllegalStateException("Waited in vain until $what")

/**
 * Starts the app over a library of [songs] (their texts by file name) with nothing left to ask on its first run, hands
 * it to [test], and stops it. What the app logs is kept out of the test's output, and is in the failure's message instead.
 */
internal fun runHeadlessApp(main: VirtualMain, songs: Map<String, String>, extraFakes: List<Module> = emptyList(), test: HeadlessApp.() -> Unit) {
    val log = ByteArrayOutputStream()
    val out = System.out
    System.setOut(PrintStream(log, true, Charsets.UTF_8))
    try {
        // Has what no coroutine of the app catches (the view model's have no handler) kept for the next runTest to throw.
        runTest {}
        withCampfireHome(ImpersonatedPlatform.ANDROID, writeData = { writeHeadlessLibrary(it, songs) }) { dataDirectory ->
            val app = HeadlessApp(main, dataDirectory) {
                startCampfireHost(dataDirectory, chrome = SystemChrome.None, density = 1f, extraFakes = listOf(testFakes, offlineFakes) + extraFakes)
            }
            try {
                app.awaitStarted()
                app.test()
            } finally {
                app.stop()
            }
        }
        runTest {}
        check(UNHANDLED !in log.toString(Charsets.UTF_8)) { "Something in the app was not caught" }
    } catch (throwable: Throwable) {
        val lines = log.toString(Charsets.UTF_8).lines().takeLast(LOG_LINES)
        throw AssertionError("${throwable.message ?: throwable}\nThe end of the log:\n${lines.joinToString("\n") { "    $it" }}", throwable)
    } finally {
        System.setOut(out)
    }
}

private fun writeHeadlessLibrary(dataDirectory: File, songs: Map<String, String>) {
    val folder = File(dataDirectory, "library/songs").apply { mkdirs() }
    songs.forEach { (fileName, text) -> File(folder, fileName).writeText(text) }
    val preferences = buildJsonObject {
        put("language", "en")
        put("isCoverArtEnabled", false)
        put("isPictureLinkDownloadEnabled", false)
        putJsonArray("seenWhatsNewVersions") { add(JsonPrimitive(System.getProperty("campfire.screenshots.versionName"))) }
        put("isChristmasCardDismissed", true)
        put("isBackingOfferDismissed", true)
        put("isChordNamesChosen", true)
    }
    File(dataDirectory, "preferences").mkdirs()
    File(dataDirectory, "preferences/preferences.json").writeText(preferences.toString())
}

private const val UNHANDLED = "exception nothing caught"
private const val LOG_LINES = 40
