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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReport
import kotlin.random.Random

/**
 * Where a walk is, kept outside it so that a failure surfacing only after the walk (a crash in the view model's scope,
 * which kotlinx-coroutines-test's `runTest` throws once the test ends) can still name the seed, the step, and the trail.
 */
internal class WalkProgress(val seed: Long, val steps: Int) {
    @Volatile
    var step = 0

    @Volatile
    var stepStartedAt = System.nanoTime()

    val trail = ArrayDeque<String>()

    /** A failure at [step] (or at or before it, where [isAfterwards]) as a message that says how to see it again. */
    fun failure(reason: String, cause: Throwable?, isAfterwards: Boolean = false): WalkFailure {
        val where = if (isAfterwards) "at or before step $step" else "at step $step"
        val message = buildString {
            appendLine("The random walk from seed $seed failed $where of $steps: $reason")
            appendLine("Reproduce it with ./gradlew :tools:screenshots:test --tests '$TEST_NAME' -Pcampfire.randomWalk.seed=$seed -Pcampfire.randomWalk.steps=$steps")
            appendLine("The last ${trail.size} actions:")
            synchronized(trail) { trail.toList() }.forEach { appendLine("  $it") }
        }
        return WalkFailure(message, cause)
    }

    fun record(line: String) = synchronized(trail) {
        trail.addLast(line)
        if (trail.size > TRAIL_LENGTH) trail.removeFirst()
    }
}

/** A walk's failure, already worded with its seed and trail, so that it is never wrapped twice. */
internal class WalkFailure(message: String, cause: Throwable?) : AssertionError(message, cause)

/**
 * Walks the app at random for [progress]' steps from its seed, one `Random` deciding everything: taps, long presses,
 * typing, scrolls, backs, resizes, language changes, and restarts, each settled before the next is picked. Fails on any
 * exception, on a crash [crashes] recorded, on a screen with nothing to press, and on what [WalkedLibrary] finds wrong.
 * [avoidedNames] are texts never pressed (an attachment's file name), beside [avoidedLabels].
 */
internal fun AppTestScope.randomWalk(progress: WalkProgress, avoidedNames: Set<String>, crashes: CrashRecorder) {
    val random = Random(progress.seed)
    val avoided = avoidedLabels()
    val library = WalkedLibrary(this)
    val trailHash = Watchdog(progress).use {
        for (step in 1..progress.steps) {
            progress.step = step
            progress.stepStartedAt = System.nanoTime()
            try {
                settle()
                ensureSomethingToPress(progress, avoided, avoidedNames)
                val action = pickAction(random)
                val description = act(action, random, avoided, avoidedNames)
                val language = viewModel.userPreferences.value?.language?.id
                progress.record("$step: $description at ${windowSize.width}×${windowSize.height}, $language")
                settle()
                crashes.check()
                ensureLibraryIsWhole(progress, library)
            } catch (failure: WalkFailure) {
                throw failure
            } catch (throwable: Throwable) {
                throw progress.failure(throwable.message ?: throwable.toString(), throwable)
            }
        }
        synchronized(progress.trail) { progress.trail.joinToString("\n") }.hashCode()
    }
    println("The random walk from seed ${progress.seed} took ${progress.steps} steps; its trail's hash is $trailHash.")
}

private enum class WalkAction(val weight: Int) {
    TAP(50),
    LONG_PRESS(5),
    TYPE(10),
    SCROLL(10),
    BACK(12),
    RESIZE(4),
    LANGUAGE(4),
    RESTART(5),
}

private fun pickAction(random: Random): WalkAction {
    var roll = random.nextInt(WalkAction.entries.sumOf { it.weight })
    return WalkAction.entries.first { action -> (roll < action.weight).also { roll -= action.weight } }
}

/** Does [action] and says what it did, as the trail reads it. */
private fun AppTestScope.act(action: WalkAction, random: Random, avoided: Set<String>, avoidedNames: Set<String>): String = when (action) {
    WalkAction.TAP, WalkAction.LONG_PRESS, WalkAction.TYPE -> press(action, random, avoided, avoidedNames)
    WalkAction.SCROLL -> scroll(random)
    WalkAction.BACK -> back(random)
    WalkAction.RESIZE -> WINDOW_SIZES.random(random).let { (width, height) ->
        resizeWindow(width.dp, height.dp)
        waitForIdle()
        "resize to $width×$height"
    }
    WalkAction.LANGUAGE -> AppLanguage.entries.filter { it != AppLanguage.SYSTEM_DEFAULT }.random(random).let { language ->
        runOnIdle { viewModel.preferencesController.setLanguage(language) }
        "language ${language.id}"
    }
    WalkAction.RESTART -> {
        restart()
        "restart"
    }
}

/**
 * Presses a random target for [action]: a tap, a long press on one that takes it, or typing into a field. Where no
 * target takes a long press or text, a tap. A target gone by the time it is pressed (an answer arrived meanwhile) is
 * picked again with the same `Random`, so a slow runner cannot fail the walk.
 */
private fun AppTestScope.press(action: WalkAction, random: Random, avoided: Set<String>, avoidedNames: Set<String>): String {
    val kind = when (action) {
        WalkAction.LONG_PRESS -> SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick)
        WalkAction.TYPE -> hasSetTextAction()
        else -> null
    }
    var note = ""
    repeat(MAX_PICKS) {
        val ofKind = if (kind == null) emptyList() else walkTargets(avoided, avoidedNames, kind)
        val targets = ofKind.ifEmpty { walkTargets(avoided, avoidedNames) }
        if (targets.isEmpty()) return "nothing to press$note"
        val target = targets[random.nextInt(targets.size)]
        val matcher = nodeWithId(target.id)
        if (onAllNodes(matcher).fetchSemanticsNodes().isEmpty()) {
            note = " (re-picked)"
            return@repeat
        }
        val isLongPress = action == WalkAction.LONG_PRESS && ofKind.isNotEmpty()
        val isField = SemanticsActions.SetText in target.config
        onNode(matcher).performTouchInput { if (isLongPress) longClick() else click() }
        waitForIdle()
        if (isField && minOf(windowSize.width, windowSize.height) < PHONE_MAX_WIDTH) keyboardHeight = KEYBOARD_HEIGHT
        val isTyped = action == WalkAction.TYPE && ofKind.isNotEmpty() && onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        val verb = when {
            isTyped -> "type ${type(matcher, random)} into"
            isLongPress -> "long press"
            else -> "tap"
        }
        return "$verb ${target.walkName()}$note"
    }
    return "nothing stayed to press after $MAX_PICKS picks"
}

/** Types one of [TYPED_TEXTS] into the field [matcher] finds, or now and then clears it, and says which. */
private fun AppTestScope.type(matcher: SemanticsMatcher, random: Random): String {
    if (random.nextInt(CLEAR_ONE_IN) == 0) {
        onNode(matcher).performTextClearance()
        return "nothing (cleared)"
    }
    val index = random.nextInt(TYPED_TEXTS.size)
    onNode(matcher).performTextInput(TYPED_TEXTS[index])
    return "text $index"
}

private fun AppTestScope.scroll(random: Random): String {
    val targets = scrollTargets()
    if (targets.isEmpty()) return "nothing to scroll"
    val target: SemanticsNode = targets[random.nextInt(targets.size)]
    val direction = random.nextInt(4)
    onNode(nodeWithId(target.id)).performTouchInput {
        when (direction) {
            0 -> swipeUp()
            1 -> swipeDown()
            2 -> swipeLeft()
            else -> swipeRight()
        }
    }
    waitForIdle()
    return "swipe ${listOf("up", "down", "left", "right")[direction]} on ${target.walkName()}"
}

/** Back as Android sends it: with the keyboard up, it lowers the keyboard first. */
private fun AppTestScope.back(random: Random) = when {
    keyboardHeight > 0.dp -> {
        keyboardHeight = 0.dp
        waitForIdle()
        "back, lowering the keyboard"
    }

    random.nextInt(SWIPE_BACK_ONE_IN) == 0 -> {
        swipeBack()
        "swipe back"
    }

    else -> {
        pressBack()
        "back"
    }
}

/**
 * Lets the app's own work finish before a target is picked, so that the tree a seed picks from does not depend on how
 * fast the IO threads were: `waitForIdle` waits for Compose only. An import has finished its work once nothing is
 * queued, or once its screen waits for the user (a review, a failure, a summary), which keeps its batch counted until
 * the user ends it. A field no longer focused takes the keyboard down, as a platform's would.
 */
private fun AppTestScope.settle() {
    waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) {
        val importController = viewModel.importController
        val report = viewModel.importReportState.report
        val isWaitingForUser = report is ImportReport.Review || report is ImportReport.Failed || report is ImportReport.Finished
        (importController.queuedImportCount.value == 0 || isWaitingForUser) && !importController.isImporting.value
    }
    waitForIdle()
    if (keyboardHeight > 0.dp && onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().isEmpty()) {
        keyboardHeight = 0.dp
        waitForIdle()
    }
}

/** Fails the walk where [library] has a problem that is still there once the app has had time to finish what it writes. */
private fun AppTestScope.ensureLibraryIsWhole(progress: WalkProgress, library: WalkedLibrary) {
    if (library.problem() == null) return
    try {
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { library.problem() == null }
    } catch (_: ComposeTimeoutException) {
        library.problem()?.let { throw progress.failure(it, null) }
    }
}

/**
 * Fails the walk where the user would be stranded: nothing to press, still after a screen has had time to load, and
 * still after the keyboard is lowered and back is pressed. Each wait ends as soon as a target is there.
 */
private fun AppTestScope.ensureSomethingToPress(progress: WalkProgress, avoided: Set<String>, avoidedNames: Set<String>) {
    fun awaitTarget() = try {
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { walkTargets(avoided, avoidedNames).isNotEmpty() }
        true
    } catch (_: ComposeTimeoutException) {
        false
    }
    if (awaitTarget()) return
    keyboardHeight = 0.dp
    pressBack()
    if (awaitTarget()) return
    val shown = onAllNodes(SemanticsMatcher("anything") { true }).fetchSemanticsNodes()
        .mapNotNull { node -> node.labels().firstOrNull { it.isNotBlank() } }.distinct().take(MAX_SHOWN_LABELS)
    throw progress.failure("a screen with nothing to press, even after back; it shows $shown", null)
}

/**
 * Names a step that never becomes idle: `waitForIdle` has no bound in this harness, so a screen that animates forever
 * would otherwise hold the test until Gradle's timeout ends the JVM, with no report. Written once to standard error,
 * which the test task shows as it happens.
 */
private class Watchdog(private val progress: WalkProgress) : AutoCloseable {
    private val output = System.err
    private val thread = Thread {
        var reportedStep = 0
        try {
            while (true) {
                Thread.sleep(WATCHDOG_PERIOD_MILLIS)
                val step = progress.step
                val elapsedMillis = (System.nanoTime() - progress.stepStartedAt) / 1_000_000
                if (step != reportedStep && elapsedMillis > STUCK_STEP_MILLIS) {
                    reportedStep = step
                    output.println(progress.failure("the step never became idle after ${STUCK_STEP_MILLIS / 1000} seconds", null).message)
                }
            }
        } catch (_: InterruptedException) {
        }
    }.apply {
        isDaemon = true
        name = "Random walk watchdog"
        start()
    }

    override fun close() = thread.interrupt()
}

private val WINDOW_SIZES = listOf(360 to 640, 640 to 360, 800 to 1280, 1024 to 720)

/**
 * What the walk types: the kinds of text the importer and the editor have tripped over (a chord, a directive, Hebrew,
 * accents, a tab block, a long line, a blank), and never an address, which the app could act on.
 */
private val TYPED_TEXTS = listOf(
    "[Am]la la [C]la",
    "{title: Walked}",
    "שיר ארוך",
    "Árvíztűrő tükörfúrógép, ça été",
    "e|-0-2-3-|\nB|-1-3-0-|\nG|-2-2-0-|",
    "la ".repeat(100),
    " ",
)

private const val TEST_NAME = "com.pandulapeter.campfire.presentation.ui.RandomWalkTest"
private const val TRAIL_LENGTH = 30
private const val MAX_PICKS = 5
private const val CLEAR_ONE_IN = 8
private const val SWIPE_BACK_ONE_IN = 4
private const val PHONE_MAX_WIDTH = 600
private const val MAX_SHOWN_LABELS = 20
private const val WATCHDOG_PERIOD_MILLIS = 5_000L
private const val STUCK_STEP_MILLIS = 60_000L
