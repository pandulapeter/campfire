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

import androidx.lifecycle.viewModelScope
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.presentation.ApplicationScope
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.CrashRecorder
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.SystemChrome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.WRITE_TIMEOUT_MILLIS
import com.pandulapeter.campfire.screenshots.WalkFailure
import com.pandulapeter.campfire.screenshots.WalkProgress
import com.pandulapeter.campfire.screenshots.offlineFakes
import com.pandulapeter.campfire.screenshots.randomWalk
import com.pandulapeter.campfire.screenshots.resourceText
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import org.koin.mp.KoinPlatform
import java.util.Locale
import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * The app walked at random from a seed (`campfire.randomWalk.seed`, `campfire.randomWalk.steps`, passed by Gradle), which
 * must never crash or leave the user on a screen with nothing to press. A failure names the seed, the step, the command
 * that walks the same way again, and the last actions.
 */
class RandomWalkTest {

    @Test
    fun `random presses, typing, keys, drops, backs, resizes, and restarts never crash the app, strand the user, or lose a song`() {
        val progress = WalkProgress(seed = systemProperty("campfire.randomWalk.seed").toLong(), steps = systemProperty("campfire.randomWalk.steps").toInt())
        // A seed is walked with a finger on a phone or with a mouse and a keyboard at a desktop, half of them each.
        val isDesktop = progress.seed % 2 == 0L
        val systemLocale = Locale.getDefault()
        val systemTimeZone = TimeZone.getDefault()
        // A seed takes the same path on any machine as far as the app decides it: System default speaks the pinned locale.
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        try {
            CrashRecorder().use { crashes ->
                runAppTest(
                    window = if (isDesktop) TestWindow.DESKTOP else TestWindow.PHONE,
                    chrome = if (isDesktop) SystemChrome.None else SystemChrome.AndroidPhone,
                    platform = if (isDesktop) ImpersonatedPlatform.WINDOWS else ImpersonatedPlatform.ANDROID,
                    songs = WALK_SONGS,
                    setlists = listOf(DATED_SETLIST),
                    pickedFiles = listOf(ImportedFile(name = PICKED_FILE, bytes = resourceText("songs/$PICKED_FILE").encodeToByteArray())),
                    // The songs list's random picks are drawn from Random.Default once a long walk passes 20 songs.
                    extraPreferences = mapOf("isRandomPicksEnabled" to JsonPrimitive(false), "isRandomPicksQuestionAnswered" to JsonPrimitive(true)),
                    extraFakes = listOf(offlineFakes),
                ) {
                    randomWalk(progress = progress, avoidedNames = setOf(PICKED_FILE.substringBeforeLast('.')), crashes = crashes, isDesktop = isDesktop)
                }
            }
        } catch (failure: WalkFailure) {
            throw failure
        } catch (throwable: Throwable) {
            // A crash in the view model's scope is collected by kotlinx-coroutines-test's runTest and thrown only once the
            // whole test ends, without its step.
            throw progress.failure(throwable.message ?: throwable.toString(), throwable, isAfterwards = true)
        } finally {
            Locale.setDefault(systemLocale)
            TimeZone.setDefault(systemTimeZone)
        }
    }

    @Test
    fun `a crash in a job the app launched fails the walk`() {
        val failure = assertFailsWith<Throwable> {
            CrashRecorder().use { crashes ->
                runAppTest {
                    runOnIdle { KoinPlatform.getKoin().get<ApplicationScope>().launch { error(APPLICATION_CRASH) } }
                    waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { crashes.hasRecords }
                    val recorded = assertFailsWith<IllegalStateException> { crashes.check() }
                    assertTrue(recorded.message.orEmpty().contains(APPLICATION_CRASH), recorded.message)
                    runOnIdle { viewModel.viewModelScope.launch { error(VIEW_MODEL_CRASH) } }
                    waitForIdle()
                }
            }
        }
        val messages = generateSequence(failure) { it.cause }.mapNotNull { it.message }.toList()
        assertTrue(messages.any { it.contains(VIEW_MODEL_CRASH) }, "The test failed with $messages, not with the view model's crash.")
    }

    private fun systemProperty(name: String) = checkNotNull(System.getProperty(name)) { "Run through Gradle, which passes $name." }

    private companion object {
        /** Lines of many chords, ABC notation, Hebrew, tabs, grids, a tempo and a time, and a bridge, beside the demo songs. */
        val WALK_SONGS = listOf(
            "campfire_tests-a_chord_a_word.cho",
            "campfire_tests-a_tune.cho",
            "campfire_tests-shir_aroch.cho",
            "campfire_tests-the_long_road_north.cho",
            "campfire_tests-the_turning_tide.cho",
        )

        /** The one file the picker hands over, to import and to attach; its name is never pressed, so no attachment opens. */
        const val PICKED_FILE = "campfire_tests-a_new_song.cho"

        const val APPLICATION_CRASH = "A crash in the app's own scope."
        const val VIEW_MODEL_CRASH = "A crash in the view model's scope."
    }
}
