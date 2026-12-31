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

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.scene.ComposeScenePointer
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.InternalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.presentation.localization.AppLocale
import com.pandulapeter.campfire.presentation.localization.LocalizedStrings
import com.pandulapeter.campfire.presentation.localization.pluralTemplate
import com.pandulapeter.campfire.presentation.localization.withTexts
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.key_ctrl
import com.pandulapeter.campfire.presentation.resources.key_end
import com.pandulapeter.campfire.presentation.resources.key_enter
import com.pandulapeter.campfire.presentation.resources.key_escape
import com.pandulapeter.campfire.presentation.resources.key_home
import com.pandulapeter.campfire.presentation.resources.key_page_down
import com.pandulapeter.campfire.presentation.resources.key_page_up
import com.pandulapeter.campfire.presentation.resources.key_scroll
import com.pandulapeter.campfire.presentation.resources.key_shift
import com.pandulapeter.campfire.presentation.resources.key_space
import com.pandulapeter.campfire.presentation.ui.CampfireViewModel
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyChord
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyNames
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.label
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase
import com.pandulapeter.campfire.presentation.ui.platform.isAppleKeyboard
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import java.awt.Canvas
import java.io.File
import java.io.IOException
import java.nio.file.FileSystemException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import kotlin.math.roundToInt

/**
 * What a test drives the app with: the UI test's finders and actions, the data directory the app writes to, its view
 * model (whose holders a test calls inside `runOnIdle`, on the thread its scope runs on, and whose suspending members it
 * calls with `runBlocking` outside it, since they resume there), and the on-screen keyboard, which is up while [keyboardHeight] is more than zero. The keyboard is the test's to raise: the
 * desktop has none, so focusing a text field opens nothing. Back is the test's to send too ([pressBack], [swipeBack]):
 * the scene has no window to turn Escape into one, which the desktop app's window does.
 */
@OptIn(ExperimentalTestApi::class)
internal class AppTestScope(
    private val test: SkikoComposeUiTest,
    private val currentDataDirectory: () -> File,
    private val currentViewModel: () -> CampfireViewModel,
    private val restartApp: (isReturnedTo: Boolean, areScreensSaved: Boolean, beforeStart: () -> Unit) -> Unit,
    private val leaveScreen: (onPaused: () -> Unit) -> Unit,
    private val recreateApp: () -> Unit,
    private val picks: TestPicks,
    locale: AppLocale,
    keyboardHeight: MutableState<Dp>,
    private val windowSizeState: MutableState<IntSize>,
    windowPhase: MutableState<WindowPhase>,
    private val backInput: DirectNavigationEventInput,
    val inputMethod: TestInputMethod,
) : ComposeUiTest by test {

    var keyboardHeight by keyboardHeight

    /** The language [string] and its like read the resources in: the test's own, unless it has the app speak another. */
    var locale = locale

    /** Where the window is in an animation of the system's own, which a test has it be in: it is always at rest otherwise. */
    var windowPhase by windowPhase

    /** The window's size as the app reads it, in dp (the scene's density is one), which [resizeWindow] changes. */
    val windowSize: IntSize get() = windowSizeState.value

    /** What the file picker hands over at its next pick, `runAppTest`'s `pickedFiles` until a test changes it. */
    var pickedFiles: List<ImportedFile>
        get() = picks.files
        set(value) {
            picks.files = value
        }

    /** The bytes of every file the app has saved through the picker, by its name. */
    val savedFiles: Map<String, ByteArray> get() = picks.savedFiles

    /** The running start's view model: read it again after [restart], never through a copy taken before. */
    val viewModel get() = currentViewModel()

    /** Where the running start keeps everything, another directory after [kill]. */
    val dataDirectory get() = currentDataDirectory()

    /**
     * The app quit and started again, with a new Koin graph and a new view model: what was written is read again, and nothing
     * of the last start's memory, screens, or saved state is handed over. The exit settles as a desktop quit does, and what
     * the disk holds as it lets go is all the next start finds ([kill]): the last start lives on in this process, and a write
     * the exit did not wait for would otherwise reach the disk and be missed only by a next start that read it first.
     */
    fun restart() {
        // The editor reports its text through an effect on the test clock: let it run, or the draft stored is stale.
        waitForIdle()
        // Awaited rather than left to the lifecycle's pause, which a quit does not wait for either.
        runBlocking { viewModel.settleSynchronizationBeforeExit() }
        kill()
    }

    private fun work() = viewModel.viewModelScope.coroutineContext.job.children.toSet()

    /** The test's own home, which holds every one made after it, so that all go with it. */
    private val firstHome = File(System.getProperty("user.home"))
    private var copyCount = 0

    /** A copy of [data] as it is on disk at this moment, at the same place in a home of its own, for [kill] to go back to. */
    fun copyData(data: File = dataDirectory): File {
        val copy = File(firstHome, "copy-${++copyCount}/${dataDirectory.relativeTo(File(System.getProperty("user.home"))).path}")
        fun files() = data.walk().filter(File::isFile).associate { it.path to (it.lastModified() to it.length()) }
        // The app goes on writing while its files are copied: a copy is of one moment only where nothing changed meanwhile.
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) {
            copy.deleteRecursively()
            val before = files()
            data.copyRecursively(copy, onError = { _, _ -> OnErrorAction.SKIP }) && files() == before
        }
        return copy
    }

    /**
     * The app gone at once and started again, as a crash or a system ending it without a word leaves it: the next start has a copy
     * of [data], the data directory as it is now unless a test goes back to an earlier one, in a home of its own, where nothing
     * this one still writes as it is taken down reaches it.
     *
     * With [isReturnedTo] it is Android ending the app in the background and the user going back to it from Recents: the next
     * start is handed what the screens and the view model saved, as Android hands it back, and finds what the app wrote as
     * it was left, which the system gives it the time for.
     *
     * @param areScreensSaved Whether a return finds the state the screens saved too, as it does unless Android has lost it,
     *   or only what the view model did (the back stack, the open dialog).
     */
    fun kill(data: File = dataDirectory, isReturnedTo: Boolean = false, areScreensSaved: Boolean = true) {
        if (isReturnedTo) {
            waitForIdle()
            // Only what the pause starts is waited for, so that a pause that stored less would be found out.
            val before = work()
            var pausing = emptySet<Job>()
            runOnIdle { leaveScreen { pausing = work() - before } }
            waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { pausing.all { it.isCompleted } }
        }
        copyData(data)
        keyboardHeight = 0.dp
        restartApp(isReturnedTo, areScreensSaved) { System.setProperty("user.home", File(firstHome, "copy-$copyCount").absolutePath) }
    }

    /**
     * The app's composition gone and put back with its saved state, its process and view model staying, as Android recreates
     * an activity.
     */
    fun recreate() = recreateApp()

    val library get() = File(dataDirectory, "library")

    /** The preferences document as it is on disk. */
    fun storedPreferences() = Json.parseToJsonElement(File(dataDirectory, "preferences/preferences.json").readTextWhileWritten()).jsonObject

    /** The setlist file [fileName] as it is on disk. */
    fun storedSetlist(fileName: String) = Json.parseToJsonElement(File(library, "setlists/$fileName").readTextWhileWritten()).jsonObject

    /**
     * The text of a file the app may be replacing at this moment, which Windows refuses to open for as long as that takes.
     * Opened so that it never refuses the app's replacing it in turn, as [File.readText] would.
     */
    private fun File.readTextWhileWritten(): String {
        repeat(DENIED_READS) {
            try {
                return Files.readString(toPath())
            } catch (exception: FileSystemException) {
                if (exception is NoSuchFileException) throw exception
                Thread.sleep(DENIED_READ_DELAY_MILLIS)
            }
        }
        return Files.readString(toPath())
    }

    /** A back as the desktop's Escape, Android's back button, and the browser's Back send it, at once and whole. */
    fun pressBack() {
        backInput.backCompleted()
        waitForIdle()
    }

    /** A predictive back gesture from the start edge, dragged halfway across and let go of. */
    fun swipeBack() {
        startBackGesture()
        waitForIdle()
        dragBackGesture(0.5f)
        waitForIdle()
        backInput.backCompleted()
        waitForIdle()
    }

    /**
     * A predictive back gesture from the start edge touching down, held until [dragBackGesture], [releaseBackGesture],
     * or [cancelBackGesture], for a test that steps the clock itself through what happens meanwhile.
     */
    fun startBackGesture() = backInput.backStarted(NavigationEvent(swipeEdge = NavigationEvent.EDGE_LEFT))

    /** The gesture [startBackGesture] began, dragged to [progress] of the way across. */
    fun dragBackGesture(progress: Float) = backInput.backProgressed(NavigationEvent(swipeEdge = NavigationEvent.EDGE_LEFT, progress = progress))

    /** The gesture let go of, which goes back. */
    fun releaseBackGesture() = backInput.backCompleted()

    /** The gesture called off, which stays. */
    fun cancelBackGesture() = backInput.backCancelled()

    /** The whole window as it is drawn, dialogs and popups included, which a node's capture leaves out. */
    fun captureWindow() = test.captureToImage()

    /**
     * The window resized to [width] × [height] at once, as a tablet turned or a desktop window maximised; the test steps
     * the clock or waits for what follows.
     */
    @OptIn(InternalTestApi::class, InternalComposeUiApi::class)
    fun resizeWindow(width: Dp, height: Dp) {
        windowSizeState.value = IntSize(width.value.roundToInt(), height.value.roundToInt())
        test.scene.size = windowSizeState.value
    }

    /** The system's text size set to [scale] while the app runs, as from the system's own settings. */
    @OptIn(InternalTestApi::class, InternalComposeUiApi::class)
    fun setTextScale(scale: Float) {
        test.scene.density = Density(density = 1f, fontScale = scale)
    }

    /**
     * A Space pressed and let go of with the character it types on the press itself, as iOS sends every key; `pressKey` and
     * the desktop's own key-down carry none. It goes to the window that has the focus, a dialog's included.
     */
    @OptIn(InternalTestApi::class, InternalComposeUiApi::class)
    fun typeSpace(isCtrlPressed: Boolean = false, isMetaPressed: Boolean = false) {
        val typed = java.awt.event.KeyEvent(Canvas(), java.awt.event.KeyEvent.KEY_TYPED, 0L, 0, java.awt.event.KeyEvent.VK_UNDEFINED, ' ')
        listOf(KeyEventType.KeyDown to typed, KeyEventType.KeyUp to null).forEach { (type, nativeEvent) ->
            runOnIdle {
                test.scene.sendKeyEvent(
                    KeyEvent(
                        key = Key.Spacebar,
                        type = type,
                        codePoint = ' '.code,
                        isCtrlPressed = isCtrlPressed,
                        isMetaPressed = isMetaPressed,
                        nativeEvent = nativeEvent,
                    ),
                )
            }
        }
        waitForIdle()
    }

    /** A key with [character] on it pressed and let go of as [typeSpace]'s is, but at once: no frame is drawn before it, after it, or between, as when one types fast. */
    @OptIn(InternalTestApi::class, InternalComposeUiApi::class)
    fun typeCharacter(character: Char) {
        val typed = java.awt.event.KeyEvent(Canvas(), java.awt.event.KeyEvent.KEY_TYPED, 0L, 0, java.awt.event.KeyEvent.VK_UNDEFINED, character)
        runOnUiThread {
            test.scene.sendKeyEvent(KeyEvent(key = Key.Unknown, type = KeyEventType.KeyDown, codePoint = character.code, nativeEvent = typed))
            test.scene.sendKeyEvent(KeyEvent(key = Key.Unknown, type = KeyEventType.KeyUp, codePoint = character.code))
        }
    }

    /** [key] pressed and let go of at once, as [typeCharacter] types. */
    @OptIn(InternalTestApi::class, InternalComposeUiApi::class)
    fun pressKeyAtOnce(key: Key, isCtrlPressed: Boolean = false, isMetaPressed: Boolean = false, isShiftPressed: Boolean = false) = runOnUiThread {
        listOf(KeyEventType.KeyDown, KeyEventType.KeyUp).forEach { type ->
            test.scene.sendKeyEvent(KeyEvent(key = key, type = type, isCtrlPressed = isCtrlPressed, isMetaPressed = isMetaPressed, isShiftPressed = isShiftPressed))
        }
    }

    /**
     * What each of [pointers] does at once, for what no gesture of the finders says: a pen drawing beside a resting palm. A
     * pointer up is given with `pressed` false.
     */
    @OptIn(InternalTestApi::class, InternalComposeUiApi::class)
    fun sendPointers(type: PointerEventType, vararg pointers: ComposeScenePointer) {
        runOnIdle { test.scene.sendPointerEvent(eventType = type, pointers = pointers.toList()) }
        waitForIdle()
    }

    /**
     * One mouse or finger ([type]) at [position] on the window, sent as a device sends it: to whatever lies there on top, a
     * dialog or a menu included, with [isPressed] and [button] saying what is held. The caller moves the clock on.
     */
    @OptIn(InternalTestApi::class, InternalComposeUiApi::class)
    fun sendPointer(event: PointerEventType, position: Offset, type: PointerType, isPressed: Boolean, button: PointerButton? = null, scrollDelta: Offset = Offset.Zero) {
        runOnUiThread {
            test.scene.sendPointerEvent(
                eventType = event,
                pointers = listOf(ComposeScenePointer(id = PointerId(0), position = position, pressed = isPressed, type = type)),
                buttons = PointerButtons(
                    isPrimaryPressed = isPressed && button != PointerButton.Secondary,
                    isSecondaryPressed = isPressed && button == PointerButton.Secondary,
                ),
                scrollDelta = scrollDelta,
                timeMillis = mainClock.currentTime,
                button = button.takeIf { event == PointerEventType.Press || event == PointerEventType.Release },
            )
        }
    }

    /**
     * A press at [position] held for [millis] as a hand holds one: frames are drawn meanwhile, and the pointer lets go [drift]
     * away. [beforeRelease] sees the app as the pointer is about to be let go of, the clock held still: waiting for the app to
     * be idle would hold a stepper that repeats while it is held until it reached its limit.
     */
    fun hold(position: Offset, millis: Long, type: PointerType, drift: Offset, button: PointerButton = PointerButton.Primary, beforeRelease: () -> Unit = {}) {
        if (type == PointerType.Mouse) sendPointer(PointerEventType.Move, position, type, isPressed = false)
        sendPointer(PointerEventType.Press, position, type, isPressed = true, button = button)
        mainClock.advanceTimeBy(millis)
        sendPointer(PointerEventType.Move, position + drift, type, isPressed = true, button = button)
        mainClock.autoAdvance = false
        beforeRelease()
        mainClock.autoAdvance = true
        sendPointer(PointerEventType.Release, position + drift, type, isPressed = false, button = button)
    }

    /** The keys of [shortcut] pressed and let go of, sent to the window that has the focus as [typeSpace] sends its own. */
    @OptIn(InternalTestApi::class, InternalComposeUiApi::class)
    fun pressShortcut(shortcut: KeyShortcut) {
        val isShiftPressed = shortcut.chord.shift.let { it == KeyChord.Shift.REQUIRED || it == KeyChord.Shift.IN_LABEL }
        listOf(KeyEventType.KeyDown, KeyEventType.KeyUp).forEach { type ->
            runOnIdle {
                test.scene.sendKeyEvent(KeyEvent(key = shortcut.chord.key, type = type, isCtrlPressed = shortcut.chord.isCommand, isShiftPressed = isShiftPressed))
            }
        }
        waitForIdle()
    }

    /** Every press going on cancelled, as Android cancels one it takes for a gesture of its own; a finder's `cancel` tells the scene nothing. */
    @OptIn(InternalTestApi::class, InternalComposeUiApi::class)
    fun cancelPointers() {
        runOnIdle { test.scene.cancelPointerInput() }
        waitForIdle()
    }

    val songsFolder get() = File(library, "songs")

    /** The names of the library's song files, as they are on disk. */
    fun songFileNames() = songsFolder.list().orEmpty().filter { it.endsWith(".cho") }.toSet()

    /** The text of [resource] as the app shows it in the test's language. */
    fun string(resource: StringResource, vararg arguments: Any) = if (arguments.isEmpty()) {
        LocalizedStrings.get(resource, locale)
    } else {
        LocalizedStrings.getFormatted(resource, *arguments, locale = locale)
    }

    /** The text of [resource] with [texts] put in as the app's `textResource` puts them, each isolated. */
    fun text(resource: StringResource, vararg texts: String) = LocalizedStrings.getFormatted(resource, locale = locale).withTexts(*texts)

    /** The text of [resource] for [count] as the app shows it in the test's language, the count filling its first argument. */
    fun pluralString(resource: PluralStringResource, count: Int) = pluralTemplate(resource, count, locale).withTexts(count.toString())

    /** How [shortcut] is written in a hint on the platform the test impersonates (`Ctrl+F`), in the test's language. */
    fun keys(shortcut: KeyShortcut) = shortcut.chord.label(
        isApple = isAppleKeyboard,
        names = KeyNames(
            ctrl = string(Res.string.key_ctrl),
            shift = string(Res.string.key_shift),
            space = string(Res.string.key_space),
            enter = string(Res.string.key_enter),
            escape = string(Res.string.key_escape),
            pageUp = string(Res.string.key_page_up),
            pageDown = string(Res.string.key_page_down),
            home = string(Res.string.key_home),
            end = string(Res.string.key_end),
            scroll = string(Res.string.key_scroll),
        ),
    )

    /** Waits for the app to write [condition] true of the library, which it does off the main thread. */
    fun waitForLibrary(condition: () -> Boolean) = try {
        // Windows refuses to read a file while it is being replaced, so such a look is taken again.
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) {
            try {
                condition()
            } catch (exception: IOException) {
                false
            }
        }
    } catch (exception: ComposeTimeoutException) {
        val files = library.walk().filter { it.isFile }.map { it.relativeTo(library).invariantSeparatorsPath }.sorted().toList()
        throw AssertionError("The library never held what was waited for, only $files.", exception)
    }

    /**
     * Waits for the app to know that the editor's text is saved, where the file alone is there a moment earlier: until then
     * the text still counts as unsaved, and leaving the editor asks about it.
     */
    fun waitForEditorSaved() = waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) {
        !viewModel.editorSession.isSavingSong.value && !viewModel.editorSession.hasUnsavedEditorText()
    }
}

/** Longer in all than replacing a small file takes. */
private const val DENIED_READS = 20
private const val DENIED_READ_DELAY_MILLIS = 10L
