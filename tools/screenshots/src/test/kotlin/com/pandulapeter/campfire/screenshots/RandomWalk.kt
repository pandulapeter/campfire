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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_dock_open_playing
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.platform.readAsImportedFiles
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReport
import com.pandulapeter.campfire.testing.HardName
import com.pandulapeter.campfire.testing.HardText
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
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
 * Walks the app at random for [progress]' steps from its seed, one `Random` deciding everything: what [WalkAction] names,
 * with a mouse where [isDesktop] and with a finger elsewhere, each settled before the next is picked. Fails on any
 * exception, on a crash [crashes] recorded, on a screen with nothing to press, on a control that leaves the pointer
 * holding it, and on what [WalkedLibrary] finds wrong.
 * [avoidedNames] are texts never pressed (an attachment's file name), beside [avoidedLabels].
 */
internal fun AppTestScope.randomWalk(progress: WalkProgress, avoidedNames: Set<String>, crashes: CrashRecorder, isDesktop: Boolean) {
    val random = Random(progress.seed)
    OwnClipboard.install()
    OwnClipboard.text = TYPED_TEXTS.first()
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
                val description = act(action, random, avoided, avoidedNames, isDesktop)
                val language = viewModel.userPreferences.value?.language?.id
                progress.record("$step: $description at ${windowSize.width}×${windowSize.height}, $language")
                settle()
                crashes.check()
                ensureActionsFit()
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

/** Compose has 32 ids for them on Android, and throws at an element using them all. */
private const val ANDROID_ACTION_IDS = 32

private enum class WalkAction(val weight: Int) {
    TAP(48),
    DOUBLE_TAP(3),

    /** With a mouse, a right click. */
    LONG_PRESS(5),
    TYPE(12),
    SCROLL(10),
    BACK(10),
    SHORTCUT(5),

    /** The Playing sheet's key chips, few of a walk's presses finding the way to them. */
    PICK_KEY(2),
    DROP(3),
    RESIZE(3),
    APPEARANCE(4),
    RESTART(3),
    KILL(2),
}

private fun pickAction(random: Random): WalkAction {
    var roll = random.nextInt(WalkAction.entries.sumOf { it.weight })
    return WalkAction.entries.first { action -> (roll < action.weight).also { roll -= action.weight } }
}

/** Does [action] and says what it did, as the trail reads it. */
private fun AppTestScope.act(action: WalkAction, random: Random, avoided: Set<String>, avoidedNames: Set<String>, isDesktop: Boolean): String = when (action) {
    WalkAction.TAP, WalkAction.DOUBLE_TAP, WalkAction.LONG_PRESS -> press(action, random, avoided, avoidedNames, isDesktop)
    WalkAction.TYPE -> type(random) ?: press(action, random, avoided, avoidedNames, isDesktop)
    WalkAction.SCROLL -> if (isDesktop) wheel(random) else scroll(random)
    WalkAction.BACK -> back(random)
    WalkAction.SHORTCUT -> shortcut(random, avoided)
    WalkAction.PICK_KEY -> pickKey(random) ?: press(WalkAction.TAP, random, avoided, avoidedNames, isDesktop)
    WalkAction.DROP -> drop(random)
    WalkAction.RESIZE -> WINDOW_SIZES.random(random).let { (width, height) ->
        resizeWindow(width.dp, height.dp)
        waitForIdle()
        "resize to $width×$height"
    }
    WalkAction.APPEARANCE -> changeAppearance(random)
    WalkAction.RESTART -> {
        restart()
        "restart"
    }
    WalkAction.KILL -> if (random.nextBoolean()) {
        // Android loses what they save now and then, and the app leaves it behind itself where it is too large.
        val areScreensSaved = random.nextBoolean()
        returnFromRecents(areScreensSaved)
        "kill, returned to from Recents" + if (areScreensSaved) "" else " without what the screens saved"
    } else {
        kill()
        "kill"
    }
}

private fun AppTestScope.changeAppearance(random: Random): String = when (random.nextInt(4)) {
    0 -> TEXT_SCALES.random(random).let { scale ->
        setTextScale(scale)
        "text size $scale"
    }
    1 -> UiMode.entries.random(random).let { mode ->
        runOnIdle { viewModel.preferencesController.setUiMode(mode) }
        "theme ${mode.id}"
    }
    else -> AppLanguage.entries.filter { it != AppLanguage.SYSTEM_DEFAULT }.random(random).let { language ->
        runOnIdle { viewModel.preferencesController.setLanguage(language) }
        "language ${language.id}"
    }
}

/**
 * Presses a random target for [action], as long as a hand does: a tap, two, a long press (a right click with a mouse) on one
 * that takes it, or a tap on a field to type into next. Where no target is of the action's kind, a tap. A target gone by
 * the time it is pressed (an answer arrived meanwhile) is picked again with the same `Random`, so a slow runner cannot
 * fail the walk.
 */
private fun AppTestScope.press(action: WalkAction, random: Random, avoided: Set<String>, avoidedNames: Set<String>, isDesktop: Boolean): String {
    val kind = when (action) {
        WalkAction.LONG_PRESS -> SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick).takeUnless { isDesktop }
        WalkAction.TYPE -> hasSetTextAction()
        else -> null
    }
    var note = ""
    repeat(MAX_PICKS) {
        val ofKind = if (kind == null) emptyList() else walkTargets(avoided, avoidedNames, kind)
        val targets = ofKind.ifEmpty { walkTargets(avoided, avoidedNames) }
        if (targets.isEmpty()) return "nothing to press$note"
        val target = targets[random.nextInt(targets.size)]
        if (onAllNodes(nodeWithId(target.id)).fetchSemanticsNodes().isEmpty()) {
            note = " (re-picked)"
            return@repeat
        }
        val isField = SemanticsActions.SetText in target.config
        val isRightClick = action == WalkAction.LONG_PRESS && isDesktop
        val isLongPress = action == WalkAction.LONG_PRESS && ofKind.isNotEmpty()
        val holds = when {
            isLongPress -> listOf(LONG_PRESS_MILLIS)
            action == WalkAction.DOUBLE_TAP -> listOf(HOLDS_MILLIS.first(), HOLDS_MILLIS.first())
            else -> listOf(HOLDS_MILLIS.random(random))
        }
        holds.forEachIndexed { index, hold ->
            pressTarget(target, hold, random, isDesktop, if (isRightClick) PointerButton.Secondary else PointerButton.Primary, isFirst = index == 0)
        }
        waitForIdle()
        if (isField && !isDesktop && minOf(windowSize.width, windowSize.height) < PHONE_MAX_WIDTH) keyboardHeight = KEYBOARD_HEIGHT
        val verb = when {
            isRightClick -> "right click"
            isLongPress -> "long press"
            action == WalkAction.DOUBLE_TAP -> "double tap"
            else -> "tap (${holds.first()} ms)"
        }
        return "$verb ${target.walkName()}$note"
    }
    return "nothing stayed to press after $MAX_PICKS picks"
}

/**
 * Presses [target] for [millis], frames drawn meanwhile and the pointer moving a pixel or two, as every hand's does, and lets
 * go. A target that has moved from under the pointer by then, since the press ended the typing in a field, hears no click,
 * which the user takes for a button that does not work. Only the first press of a double tap is held to it: the second comes
 * as what the first did still moves the screen.
 */
private fun AppTestScope.pressTarget(target: SemanticsNode, millis: Long, random: Random, isDesktop: Boolean, button: PointerButton, isFirst: Boolean) {
    // Read as the press starts: a node says where it is now.
    val start = target.boundsInWindow
    val scrolled = scrollPositions()
    var end: Rect? = null
    val wasTyping = isTyping()
    var hasEndedTyping = false
    var hasScrolled = false
    hold(
        position = start.center,
        millis = millis,
        type = if (isDesktop) PointerType.Mouse else PointerType.Touch,
        drift = Offset(random.nextInt(-2, 3).toFloat(), random.nextInt(-2, 3).toFloat()),
        button = button,
    ) {
        end = onAllNodes(nodeWithId(target.id)).fetchSemanticsNodes().firstOrNull()?.pressedArea(isDesktop)
        hasEndedTyping = wasTyping && !isTyping()
        hasScrolled = scrollPositions() != scrolled
    }
    // Only where the press ended the typing, which is the press's own doing: what arrives from the disk moves things too. And
    // only where nothing scrolled: Compose scrolls a control cut off, or under a pinned title, into view as it takes the focus.
    // Of a control mostly cut off, the few pixels a sheet settles by as the typing ends take the rest.
    val isMostlyShown = start.height >= target.size.height / 2f && start.width >= target.size.width / 2f
    if (isFirst && hasEndedTyping && !hasScrolled && isMostlyShown && end?.contains(start.center) == false) error("${target.walkName()} moved from $start to $end as the press on it ended the typing, so it heard no click")
}

/**
 * Where Compose still takes a press on this node for one: all of it, cut off or not, and for a finger the touch target around it.
 * Not by the node's `positionInWindow`, which answers from offsets Compose keeps and can miss a move: a control under a text
 * that crossfaded into a shorter one is drawn and pressed at its new place, and said to be at the old one until it is next moved.
 */
private fun SemanticsNode.pressedArea(isDesktop: Boolean): Rect {
    val area = (layoutInfo.getModifierInfo().map { it.coordinates } + layoutInfo.coordinates).first { it.size == size }.boundsInWindow(clipBounds = false)
    if (isDesktop) return area
    val across = (TOUCH_TARGET - size.width).coerceAtLeast(0f) / 2
    val down = (TOUCH_TARGET - size.height).coerceAtLeast(0f) / 2
    return Rect(left = area.left - across, top = area.top - down, right = area.right + across, bottom = area.bottom + down)
}

private fun AppTestScope.scrollPositions() = onAllNodes(hasScrollAction()).fetchSemanticsNodes().map { node ->
    node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke()
}

private fun AppTestScope.isTyping() = onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().isNotEmpty()

/**
 * Types at the caret of the field that has the focus, or selects, cuts, copies, pastes, undoes, or redoes there, and says
 * which; null where no field has it in the window on top ([typedField]).
 */
private fun AppTestScope.type(random: Random): String? {
    val field = typedField() ?: return null
    val node = onNode(nodeWithId(field.id))
    val name = field.walkName()
    fun text() = onAllNodes(nodeWithId(field.id)).fetchSemanticsNodes().firstOrNull()?.config?.getOrNull(SemanticsProperties.EditableText)?.text
    fun select() {
        val length = text().orEmpty().length
        val ends = listOf(random.nextInt(length + 1), random.nextInt(length + 1))
        node.performTextInputSelection(if (random.nextInt(3) == 0) TextRange(0, length) else TextRange(ends.min(), ends.max()))
    }
    // Copying and pasting happen on other threads, which being idle says nothing of, and end with the field where it goes first.
    // The next step waits for them, and the trail says where they never came: that alone fails no walk.
    fun awaitClipboard(isDone: () -> Boolean) = try {
        waitUntil(timeoutMillis = CLIPBOARD_TIMEOUT_MILLIS) { isDone() || onAllNodes(nodeWithId(field.id)).fetchSemanticsNodes().isEmpty() }
        ""
    } catch (_: ComposeTimeoutException) {
        " (the clipboard never heard of it)"
    }
    fun isOffered(action: SemanticsPropertyKey<*>) = onAllNodes(nodeWithId(field.id)).fetchSemanticsNodes().firstOrNull()?.config?.contains(action) == true
    return when (random.nextInt(8)) {
        0 -> {
            select()
            "select in $name"
        }
        1 -> {
            select()
            val action = if (random.nextBoolean()) SemanticsActions.CutText else SemanticsActions.CopyText
            if (!isOffered(action)) return "nothing to cut or copy in $name"
            OwnClipboard.text = null
            node.performSemanticsAction(action)
            val note = awaitClipboard { OwnClipboard.text != null }
            "${if (action == SemanticsActions.CutText) "cut" else "copy"} in $name$note"
        }
        2 -> {
            if (!isOffered(SemanticsActions.PasteText)) return "nothing to paste in $name"
            val index = random.nextInt(TYPED_TEXTS.size + 1)
            // Else what was last cut or copied, or pasted.
            TYPED_TEXTS.getOrNull(index)?.let { OwnClipboard.text = it }
            val readCount = OwnClipboard.readCount
            node.performSemanticsAction(SemanticsActions.PasteText)
            val note = awaitClipboard { OwnClipboard.readCount > readCount }
            "paste text $index into $name$note"
        }
        3 -> listOf(KeyShortcut.UNDO, KeyShortcut.REDO).random(random).let { shortcut ->
            pressShortcut(shortcut)
            // Typing on where it left the caret, in whatever field has it now: the Visual pane's lines are drawn anew by it.
            val isTypedAfter = random.nextBoolean() && typedField() != null
            if (isTypedAfter) typeIntoField(TYPED_TEXTS[random.nextInt(TYPED_TEXTS.size)])
            "$shortcut in $name" + if (isTypedAfter) ", then typing" else ""
        }
        else -> {
            val index = random.nextInt(TYPED_TEXTS.size)
            typeIntoField(TYPED_TEXTS[index])
            "type text $index into $name"
        }
    }
}

/** Picks a key of the song on screen by its name, in the Playing sheet its key chip opens, null where there is no chip or no key. */
private fun AppTestScope.pickKey(random: Random): String? {
    val open = SemanticsMatcher("opens the Playing sheet") { it.config.getOrNull(SemanticsActions.OnClick)?.label in OPEN_PLAYING_LABELS }
    if (viewModel.dialogHost.visibleDialog.value !is DialogType.Playing) {
        val chip = walkTargets(emptySet(), emptySet(), open).firstOrNull() ?: return null
        onNode(nodeWithId(chip.id)).performTouchInput { click() }
        waitForIdle()
        // The chip may be the song's under another sheet, which then has the press.
        if (viewModel.dialogHost.visibleDialog.value !is DialogType.Playing) return null
    }
    val keys = onAllNodes(isSelectable() and hasAnyAncestor(isDialog())).fetchSemanticsNodes().ifEmpty { return null }
    val key = keys.random(random)
    tap(nodeWithId(key.id))
    waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { onNode(nodeWithId(key.id)).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true }
    return "pick the key ${key.walkName()}"
}

/** Presses the keys of one of the app's shortcuts, but for those that read the clipboard, or that scroll the song by themselves. */
private fun AppTestScope.shortcut(random: Random, avoided: Set<String>): String {
    val shortcuts = KeyShortcut.entries.filter { it.isAvailable && it !in UNPRESSED_SHORTCUTS }
    val shortcut = shortcuts.random(random)
    if (shortcut == KeyShortcut.PLAY && onAllNodes(SemanticsMatcher("avoided") { node -> node.labels().any { it in avoided } }).fetchSemanticsNodes().isNotEmpty()) return "no play"
    pressShortcut(shortcut)
    return "keys of $shortcut"
}

/**
 * Drops one to three files on the window, or opens them with the app, which it takes in the same way ([readAsImportedFiles]):
 * [walkedFiles] and what the app itself saved, each whole, cut off in the middle, empty, or under another kind's name.
 */
private fun AppTestScope.drop(random: Random): String {
    val files = walkedFiles + savedFiles.toSortedMap().toList()
    val folder = File(dataDirectory.parentFile, "dropped").apply { deleteRecursively() }
    val names = List(random.nextInt(1, 4)) { index ->
        val (name, bytes) = files.random(random)
        val (note, dropped) = when (random.nextInt(6)) {
            0 -> "cut off" to (name to bytes.copyOf(random.nextInt(bytes.size + 1)))
            1 -> "empty" to (name to ByteArray(0))
            2 -> "misnamed" to ("${name.substringBeforeLast('.')}.${FILE_KINDS.random(random)}" to bytes)
            else -> "whole" to (name to bytes)
        }
        // A folder each, since two may have one name.
        File(folder, "$index/${dropped.first}").apply { parentFile.mkdirs() }.also { it.writeBytes(dropped.second) } to note
    }
    val imported = names.map { it.first.absolutePath }.readAsImportedFiles()
    runOnIdle { viewModel.importController.importFiles(imported) }
    return "drop ${names.map { (file, note) -> "${file.name} ($note)" }}"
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

/** Rests the mouse on what scrolls and turns its wheel, now and then with Shift, which turns it sideways. */
private fun AppTestScope.wheel(random: Random): String {
    val target = scrollTargets().ifEmpty { return "nothing to scroll" }.random(random)
    val at = target.boundsInWindow.center
    val delta = listOf(Offset(0f, 3f), Offset(0f, -3f), Offset(3f, 0f), Offset(-3f, 0f), Offset(0f, 30f)).random(random)
    sendPointer(PointerEventType.Move, at, PointerType.Mouse, isPressed = false)
    sendPointer(PointerEventType.Scroll, at, PointerType.Mouse, isPressed = false, scrollDelta = delta)
    waitForIdle()
    return "wheel by $delta on ${target.walkName()}"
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

/** Fails where an element offers a screen reader more actions of its own than Android takes, which ends the app there alone. */
internal fun AppTestScope.ensureActionsFit() {
    val most = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions), useUnmergedTree = true).fetchSemanticsNodes()
        .map { it.config[SemanticsActions.CustomActions] }.maxByOrNull { it.size } ?: return
    check(most.size < ANDROID_ACTION_IDS) { "An element offers ${most.size} actions, from \"${most.first().label}\" on." }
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

private val OPEN_PLAYING_LABELS = labelsOf(listOf(Res.string.song_details_dock_open_playing))

private val WINDOW_SIZES = listOf(360 to 640, 640 to 360, 800 to 1280, 1024 to 720)

private val TEXT_SCALES = listOf(0.85f, 1f, 1.3f, 2f)

/** How long a finger or a button stays down for a tap, short of what a long press takes. */
private val HOLDS_MILLIS = listOf(50L, 100L, 200L, 390L)

/**
 * What the walk types and pastes: a chord, a directive, a tab block, a line, and every [HardName] and [HardText]; never an
 * address, which the app could act on.
 */
/** Whole characters alone, as a keyboard types: a file holds something else than half of one, which the app then has not saved as typed. */
private val TYPED_TEXTS = listOf(
    "[Am]la la [C]la",
    "{title: Walked}",
    "e|-0-2-3-|\nB|-1-3-0-|\nG|-2-2-0-|",
    "la ".repeat(100),
) + (HardName.entries.map { it.text } + HardText.entries.map { it.text }).filter { it.encodeToByteArray().decodeToString() == it }

/** Read the clipboard off the test's clock, are the window's to hear, or are another act's. */
private val UNPRESSED_SHORTCUTS = setOf(KeyShortcut.PASTE, KeyShortcut.BACK, KeyShortcut.AUDIENCE_WINDOW)

private val FILE_KINDS = listOf("cho", "txt", "pdf", "docx", "zip", "musicxml", "mxl", "abc", "json", "html", "png")

/** The files the walk drops: songs, a setlist, plain text, a score, a tune, and an archive, by name. */
private val walkedFiles: List<Pair<String, ByteArray>> by lazy {
    val songs = listOf("campfire_tests-a_change_of_time.cho", "campfire_tests-a_song_with_a_backing.cho", "campfire_tests-shir_hamusika.cho")
        .map { it to resourceText("songs/$it").encodeToByteArray() }
    val setlist = DATED_SETLIST to resourceText("setlists/$DATED_SETLIST").encodeToByteArray()
    val texts = HardText.entries.map { "walked-${it.name.lowercase()}.txt" to "Walked song\n\nAm      C\n${it.text}\n".encodeToByteArray() }
    val named = HardName.entries.map { "walked-${it.name.lowercase()}.cho" to "{title: ${it.text}}\n{artist: ${it.text}}\n[Am]${it.text}\n".encodeToByteArray() }
    val archive = ByteArrayOutputStream().also { output ->
        ZipOutputStream(output).use { zip ->
            (songs.map { (name, bytes) -> "songs/$name" to bytes } + ("setlists/${setlist.first}" to setlist.second)).forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
            }
        }
    }.toByteArray()
    val tune = "walked.abc" to "X:1\nT:Walked tune\nM:4/4\nK:G\nGABc dedB|\n".encodeToByteArray()
    songs + setlist + tune + ("walked.musicxml" to SCORE.encodeToByteArray()) + ("walked.zip" to archive) + (texts + named)
}

private const val SCORE = """<?xml version="1.0"?>
<score-partwise version="4.0"><work><work-title>Walked score</work-title></work>
<part-list><score-part id="P1"><part-name>Voice</part-name></score-part></part-list>
<part id="P1"><measure number="1"><attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>
<note><pitch><step>C</step><octave>5</octave></pitch><duration>4</duration><type>whole</type><lyric><text>la</text></lyric></note>
</measure></part></score-partwise>"""

private const val TEST_NAME = "com.pandulapeter.campfire.presentation.ui.RandomWalkTest"
private const val TRAIL_LENGTH = 30
private const val MAX_PICKS = 5
private const val LONG_PRESS_MILLIS = 700L
private const val SWIPE_BACK_ONE_IN = 4
private const val PHONE_MAX_WIDTH = 600
private const val TOUCH_TARGET = 48f
private const val CLIPBOARD_TIMEOUT_MILLIS = 5_000L
private const val MAX_SHOWN_LABELS = 20
private const val WATCHDOG_PERIOD_MILLIS = 5_000L
private const val STUCK_STEP_MILLIS = 60_000L
