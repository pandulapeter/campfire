/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.mediaSessionStates
import com.pandulapeter.campfire.metronome.api.pauseFromSession
import com.pandulapeter.campfire.metronome.api.playFromSession
import com.pandulapeter.campfire.metronome.api.stopFromSession
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.navigation.BrowserHistoryEffect
import com.pandulapeter.campfire.presentation.ui.navigation.navigateToBrowserAddress
import com.pandulapeter.campfire.presentation.ui.platform.findAppCanvas
import com.pandulapeter.campfire.presentation.ui.platform.refreshMicrophoneStatus
import com.pandulapeter.campfire.presentation.ui.platform.LocalFilePicker
import com.pandulapeter.campfire.presentation.ui.platform.LocalMetronomeNotifier
import com.pandulapeter.campfire.presentation.ui.platform.ProvideKeyboardInsets
import com.pandulapeter.campfire.presentation.ui.platform.WebFilePicker
import com.pandulapeter.campfire.presentation.ui.platform.WebMetronomeNotifier
import com.pandulapeter.campfire.presentation.ui.platform.droppedFiles
import com.pandulapeter.campfire.presentation.ui.platform.droppedTexts
import com.pandulapeter.campfire.presentation.ui.platform.sharedLinks
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportWork
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportWorkState
import com.pandulapeter.campfire.tuner.api.Tuner
import com.pandulapeter.campfire.tuner.api.model.TunerListening
import kotlinx.browser.window
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.takeWhile
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Web shell of the shared UI. Links open in a new browser tab, a shared song or setlist link the page was opened with
 * (or another tab handed over, see index.html) is imported ([sharedLinks]), files dropped on the page are imported,
 * text dropped or pasted (Ctrl / Cmd + V, [PasteShortcutEffect]) on the song list is a new song, and the browser asks before the page is
 * left with unsaved text in the editor. Escape reaches Compose from a focused text field too ([startForwardingEscapeKey]),
 * Ctrl / Cmd + S is kept from the browser's own "Save page as" ([startSuppressingBrowserSave]), and Ctrl / Cmd + F opens
 * the search of a list screen in place of the browser's find bar ([SearchShortcutEffect]). The browser's zoom shortcuts change the text size of the song details screen
 * instead of zooming the page ([BrowserZoomEffect]). Every screen has an address of its own, and the browser's
 * history follows the app's back stack ([BrowserHistoryEffect]). The browser's own toolbar is painted in the palette
 * the user chose ([BrowserThemeColorEffect]), the favicon is the icon of that palette ([FaviconEffect]), and the page is
 * in the language the user chose ([PageLanguageEffect]). A page the browser takes the graphics from starts again
 * ([GraphicsLossEffect]). The on-screen keyboard is laid over the page and reported as an inset where the browser can say where it is
 * ([ProvideKeyboardInsets]), rather than shortening the page under the app.
 */
@Composable
fun CampfireWebApp(
    viewModel: CampfireViewModel = koinViewModel(),
) = CompositionLocalProvider(
    LocalFilePicker provides WebFilePicker,
    LocalMetronomeNotifier provides WebMetronomeNotifier,
) {
    // Asked as the app starts rather than as the tuner opens, so that the tab's first frame already knows the answer.
    LaunchedEffect(Unit) { refreshMicrophoneStatus() }
    LaunchedEffect(Unit) { startScalingAccessibilityMirror() }
    // The loading page offers Retry after 30 seconds without progress, and the first read of a large library on a slow
    // phone takes longer than that with nothing else to report: each part of the library the read hands on counts as
    // progress until the app is on screen, so only a start that has really stopped is offered the Retry.
    LaunchedEffect(viewModel) {
        combine(viewModel.libraryState.screenData, viewModel.launchState.isAppOnScreen) { _, isAppOnScreen -> isAppOnScreen }
            .takeWhile { isAppOnScreen -> !isAppOnScreen }
            .collect { noteLoadingProgress() }
    }
    GraphicsLossEffect(viewModel = viewModel, onRestarting = ::stopWarningBeforeUnload)
    DisposableEffect(Unit) {
        startNamingLettersByLayout()
        startForwardingEscapeKey(::findAppCanvas)
        startSuppressingBrowserSave()
        onDispose {
            stopNamingLettersByLayout()
            stopForwardingEscapeKey()
            stopSuppressingBrowserSave()
        }
    }
    // Collected in an effect rather than read as lifecycle-aware state: a tab that is closed from the tab strip
    // while another one is in front is a hidden page, and that is no moment to have stopped listening.
    // In the composition rather than in an effect, which is what navigateOnLaunch asks of its caller: the launch
    // screen has to know it is waiting for the address before the library it waits for can have been read.
    remember(viewModel) { navigateToBrowserAddress(launchState = viewModel.launchState, navigator = viewModel.navigator) }
    BrowserHistoryEffect(
        launchState = viewModel.launchState,
        navigator = viewModel.navigator,
        songListState = viewModel.songListState,
        setlistsController = viewModel.setlistsController,
        songSelection = viewModel.songSelection,
        dialogHost = viewModel.dialogHost,
        libraryState = viewModel.libraryState,
        preferencesController = viewModel.preferencesController,
        importReportState = viewModel.importReportState,
    )
    SearchShortcutEffect(viewModel)
    EditShortcutEffect(viewModel)
    ScreenShortcutEffect(viewModel)
    PasteShortcutEffect(viewModel)
    // Dropped anywhere else, or over a dialog, the text is dropped: the drop has no meaning there.
    LaunchedEffect(viewModel) {
        droppedTexts().collect { text ->
            if (viewModel.pastedSongController.isNewSongDropAvailable) viewModel.pastedSongController.newSongFromText(text)
        }
    }
    PlainKeyShortcutsEffect(viewModel)
    val tuner = koinInject<Tuner>()
    val metronome = koinInject<Metronome>()
    LaunchedEffect(viewModel, metronome) {
        WebMetronomeNotifier.forEachRequest(
            onPlay = metronome::playFromSession,
            onPause = {
                if (metronome.playback.value is MetronomePlayback.Playing) viewModel.metronomeController.pauseMetronome() else metronome.pauseFromSession()
            },
            onStop = {
                viewModel.metronomeController.stopMetronome()
                metronome.stopFromSession()
            },
        )
    }
    // The composition stops collecting while the tab is hidden (Compose moves the lifecycle to CREATED), and a hidden tab
    // is when the browser's media controls are used: the session follows the engine itself, as Android's service does.
    LaunchedEffect(metronome) {
        mediaSessionStates(metronome.playback, metronome.pauseState).collect(WebMetronomeNotifier::onSessionStateChanged)
    }
    AudienceWindowEffect(
        controller = viewModel.audienceController,
        language = viewModel.preferencesController.userPreferences.collectAsState().value?.language,
    )
    BrowserZoomEffect(viewModel)
    BrowserThemeColorEffect(viewModel)
    FaviconEffect(viewModel)
    PageLanguageEffect()
    val importWork = koinInject<ImportWork>()
    LaunchedEffect(viewModel, importWork) {
        combine(
            viewModel.editorSession.hasUnsavedEditorChanges,
            importWork.state,
            snapshotFlow { viewModel.pendingWrites.isHoldingUnwritten },
        ) { hasUnsavedChanges, workState, isHoldingUnwritten ->
            hasUnsavedChanges || isHoldingUnwritten || workState != ImportWorkState.IDLE
        }.distinctUntilChanged().collect { isLosingWork ->
            if (isLosingWork) startWarningBeforeUnload() else stopWarningBeforeUnload()
        }
    }
    DisposableEffect(Unit) {
        onDispose { stopWarningBeforeUnload() }
    }
    // A browser acts on these keys before Compose hears them, so the shell's own listeners answer them and keep the
    // browser from its find bar, its page zoom where the song's text is zoomed instead, its tabs and settings where a main
    // screen is selected, and from reading a paste, which arrives as an event of its own; the letters' (M, T, and U)
    // listen on the whole page, which has the keys before the canvas has the focus.
    ProvideBrowserFullscreen(viewModel.navigator.songFullscreen, isMicrophoneAskedFor = { tuner.state.value.listening is TunerListening.Starting }) {
        ProvideKeyboardInsets {
            CompositionLocalProvider(LocalKeysLeftToShell provides KEYS_LEFT_TO_BROWSER) {
                CampfireApp(
                    viewModel = viewModel,
                    urlOpener = ::openInNewTab,
                    filesToImport = remember(viewModel) { droppedFiles() },
                    shareLinks = remember { sharedLinks() },
                    onAppReady = ::showApp,
                )
            }
        }
    }
}

/**
 * Opens [url] in a new tab that holds no reference back to this one. A song's links come from files other people wrote,
 * and unlike a link with `target="_blank"`, `window.open` hands the opened page a live `window.opener` unless it is
 * told not to, which would let that page replace the Campfire tab with a look-alike of it. `noreferrer` also keeps the
 * app's address, which names the song file, out of the linked site's `Referer`.
 */
private fun openInNewTab(url: String) {
    window.open(url, "_blank", "noopener,noreferrer")
}

/**
 * Makes the browser ask before the page is left - reloaded, closed, or navigated away from. The browser's Back does
 * not leave it while there is an editor to leave, since the editor has a history entry of its own and going back from
 * it asks the app's own question instead (see BrowserHistoryEffect). The editor only writes when it is told to, so
 * at that moment the page holds the only copy of what was typed. An import's work goes with the page too: one being
 * received, downloaded, or unpacked would have to start over, and one being written would stop halfway (its songs so
 * far in the library, its setlists not), so the browser asks while either is going. So does what was drawn on a song since it
 * was last written: the page is gone before the write that leaving starts is done.
 *
 * The listener exists only while there is such work ([stopWarningBeforeUnload] otherwise): a page
 * with a `beforeunload` listener is one the browser cannot keep in its back/forward cache, and one that always asks is
 * one the browser stops listening to. What the prompt says is the browser's own business - the text a page supplies
 * has not been shown by any of them for years - so there is nothing here to translate. The browser also only asks once
 * the user has interacted with the page, which typing, or picking or dropping what is imported, has taken care of.
 */
private fun startWarningBeforeUnload() {
    js(
        """(function () {
            if (window.campfireUnloadWarning) return;
            window.campfireUnloadWarning = function (event) {
                event.preventDefault();
                // What asks the question in the browsers that predate preventDefault doing so.
                event.returnValue = true;
            };
            window.addEventListener('beforeunload', window.campfireUnloadWarning);
        })()"""
    )
}

/** Undoes [startWarningBeforeUnload]. */
private fun stopWarningBeforeUnload() {
    js(
        """(function () {
            if (!window.campfireUnloadWarning) return;
            window.removeEventListener('beforeunload', window.campfireUnloadWarning);
            window.campfireUnloadWarning = null;
        })()"""
    )
}

/** Hands the page over to the app, its keys too, once its first frames are drawn. */
private fun showApp() {
    dismissLoadingScreen()
    focusAppCanvas(findAppCanvas())
}

/**
 * Tells index.html that the app is on the canvas, which is what fades its loading screen out and finishes its
 * progress bar. The page is the only one of the four startup screens that is not the platform's own, and it is the
 * only one that can be held for as long as it takes without asking anything of the system.
 */
internal fun dismissLoadingScreen() {
    js("window.campfireReady && window.campfireReady()")
}

/** Tells index.html that the start is still moving, which puts off its offer to load the page again (`SLOW_TIMEOUT`). */
private fun noteLoadingProgress() {
    js("window.campfireProgress && window.campfireProgress()")
}

/**
 * Hands Compose an Escape the browser gave to somebody else.
 *
 * Compose listens for keys on its canvas, but a text field with the caret in it is a hidden `<input>` placed beside
 * that canvas rather than inside it, so a key pressed there travels up the page without ever passing the canvas and
 * Compose never hears of it - and every dialog in the app that holds a field opens with that field focused, which is
 * most of them. Such a press is dispatched on the canvas instead, so that it takes the path it would have taken had
 * the canvas been focused: Compose turns an Escape into a back event, and the innermost back handler answers it, so
 * a dialog standing on a bottom sheet closes on its own rather than taking the sheet with it. Deciding here what an
 * Escape means - the way the desktop window's key handler does - could not tell those two apart.
 *
 * Only a press Compose has not already seen is forwarded: the canvas' own listener runs first and calls
 * `preventDefault` on everything it processes, an Escape always among them. The forwarded event does not bubble, so
 * it cannot come back here either.
 *
 * Repeats of a held Escape are stopped in the capture phase, before the canvas or the forwarder sees them: every one
 * would be another back, so holding the key a moment too long emptied the back stack and flickered the editor's
 * unsaved changes question. Being `preventDefault`ed, a stopped repeat is not forwarded either.
 */
internal fun startForwardingEscapeKey(findCanvas: () -> JsAny?) {
    js(
        """(function () {
            var canvas = null;
            window.campfireEscapeForwarder = function (event) {
                if (event.key !== 'Escape' || event.defaultPrevented) return;
                if (!canvas || !canvas.isConnected) canvas = findCanvas();
                if (!canvas) return;
                canvas.dispatchEvent(new KeyboardEvent(event.type, {
                    key: event.key,
                    code: event.code,
                    keyCode: event.keyCode,
                    bubbles: false,
                    cancelable: true
                }));
            };
            window.campfireEscapeRepeatFilter = function (event) {
                if (event.key === 'Escape' && event.repeat) {
                    event.preventDefault();
                    event.stopImmediatePropagation();
                }
            };
            window.addEventListener('keydown', window.campfireEscapeRepeatFilter, true);
            window.addEventListener('keydown', window.campfireEscapeForwarder);
            window.addEventListener('keyup', window.campfireEscapeForwarder);
        })()"""
    )
}

/**
 * Keeps Ctrl / Cmd + S from the browser, whose "Save page as" would otherwise open over the app every time something
 * is saved with it: the editor, the sheets and the export screen handle the key themselves (`saveShortcut`), but a key
 * pressed in the hidden `<input>` that holds the caret is handed to Compose only after the browser has already acted on
 * it, so Compose consuming it cannot stop the browser. Only the default is prevented, in the capture phase: the event
 * still reaches that input, and through it Compose. A page of this app saved as HTML is a copy of nothing.
 */
private fun startSuppressingBrowserSave() {
    js(
        """(function () {
            if (window.campfireSaveSuppressor) return;
            window.campfireSaveSuppressor = function (event) {
                // code, as Compose goes by it (startNamingLettersByLayout); key for a virtual keyboard, which has none.
                var isS = event.code === 'KeyS' || event.key === 's' || event.key === 'S';
                if ((event.ctrlKey || event.metaKey) && !event.altKey && isS) {
                    event.preventDefault();
                }
            };
            window.addEventListener('keydown', window.campfireSaveSuppressor, true);
        })()"""
    )
}

/** Undoes [startSuppressingBrowserSave]. */
private fun stopSuppressingBrowserSave() {
    js(
        """(function () {
            if (!window.campfireSaveSuppressor) return;
            window.removeEventListener('keydown', window.campfireSaveSuppressor, true);
            window.campfireSaveSuppressor = null;
        })()"""
    )
}

/** Undoes [startForwardingEscapeKey]. */
internal fun stopForwardingEscapeKey() {
    js(
        """(function () {
            if (window.campfireEscapeRepeatFilter) {
                window.removeEventListener('keydown', window.campfireEscapeRepeatFilter, true);
                window.campfireEscapeRepeatFilter = null;
            }
            if (!window.campfireEscapeForwarder) return;
            window.removeEventListener('keydown', window.campfireEscapeForwarder);
            window.removeEventListener('keyup', window.campfireEscapeForwarder);
            window.campfireEscapeForwarder = null;
        })()"""
    )
}

/**
 * Presses an Escape the browser acted on and kept from the page. Pressed on the page rather than on the canvas, it takes the
 * way of one typed in a text field ([startForwardingEscapeKey]).
 */
internal fun pressUnheardEscape() {
    js(
        """(function () {
            ['keydown', 'keyup'].forEach(function (type) {
                document.body.dispatchEvent(new KeyboardEvent(type, { key: 'Escape', code: 'Escape', keyCode: 27, bubbles: true, cancelable: true }));
            });
        })()"""
    )
}

private val KEYS_LEFT_TO_BROWSER = setOf(
    KeyShortcut.FIND,
    KeyShortcut.PASTE,
    KeyShortcut.METRONOME,
    KeyShortcut.TAP_TEMPO,
    KeyShortcut.TUNER,
    KeyShortcut.BLACKOUT,
    KeyShortcut.FULLSCREEN,
    KeyShortcut.ZOOM_IN,
    KeyShortcut.ZOOM_OUT,
    KeyShortcut.ZOOM_RESET,
) + SHELL_SCREEN_SHORTCUTS
