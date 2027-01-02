/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotMutableState
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.InternalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.savedstate.SavedState
import com.pandulapeter.campfire.data.model.importing.ImportBudget
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.ExportedContent
import com.pandulapeter.campfire.data.model.library.ExportedFile
import com.pandulapeter.campfire.data.model.library.desktopDataDirectory
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.AppLocale
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.ui.CampfireViewModel
import com.pandulapeter.campfire.presentation.ui.ScreenTour
import com.pandulapeter.campfire.presentation.ui.ScreenTourResult
import com.pandulapeter.campfire.presentation.ui.components.LocalIsPlayInvitationShown
import com.pandulapeter.campfire.presentation.ui.components.LocalSettledContentEdges
import com.pandulapeter.campfire.presentation.ui.platform.FilePicker
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.presentation.ui.platform.LocalWindowPhase
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase
import com.pandulapeter.campfire.presentation.ui.platform.archiveReceiver
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.koin.core.module.Module
import java.io.File
import java.io.Serializable
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * A window the app is tested in, drawn at a density of one, so that what is asserted about its size is the dp the app
 * decides by. No system bars are drawn over it.
 */
internal class TestWindow(val width: Dp, val height: Dp) {
    companion object {
        /** The smallest phone the app supports. */
        val PHONE = TestWindow(width = 360.dp, height = 640.dp)

        /** The smallest phone held on its side. */
        val PHONE_ON_ITS_SIDE = TestWindow(width = 640.dp, height = 360.dp)

        /** A tablet held upright. */
        val TABLET = TestWindow(width = 800.dp, height = 1280.dp)

        /** A laptop's window, for a test impersonating [ImpersonatedPlatform.WINDOWS]. */
        val DESKTOP = TestWindow(width = 1024.dp, height = 720.dp)
    }
}

/**
 * How the app is drawn for a test: in [language], laid out in its direction, in the dark theme or the light one, with
 * the system's text size at [textScale].
 */
internal data class TestAppearance(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val isDark: Boolean = false,
    val textScale: Float = 1f,
)

/**
 * Runs [test] against the whole app - its real view model, use cases, repositories and files - started in [window]
 * over a library that holds the demo songs, the [songs] of the test resources' `songs` folder, and the [setlists] of its
 * `setlists` folder, with the launch
 * screen gone and the song details screen's text at [fontScale], its songs laid out as [songLayout] and turned by [pageTurn]. The file picker hands over [pickedFiles] whenever the
 * app asks for files (until the test changes [AppTestScope.pickedFiles]), keeps what the app saves ([AppTestScope.savedFiles]),
 * and [pickedPhotos] whenever it asks the photo library, which it has only where they are given.
 *
 * Only the network is kept out: sync is `Fakes.kt`'s, the cover search finds nothing (`OfflineCoverArtRepository`),
 * covers are switched off unless [isCoverArtEnabled], an import downloads no picture a song names by its address, and
 * nothing else reaches outside unless a test opens a song details lookup. The current version's What's new counts as seen.
 *
 * [libraryFiles] are written into the library by their path in it (`files/<name>.png`, `songs/<name>.cho`), for what a
 * test makes rather than reads from its resources. [preferenceFiles] are written into the data directory's `preferences` folder by name, as a device that has run the
 * app before would hold them (the shared links' mirror). With [isSyncConnected] false, sync shows no account instead of
 * `Fakes.kt`'s. [extraFakes] replace whatever else a test needs held still (a download that never answers).
 *
 * The app is drawn as [platform] draws it: Android's phone by default, which has no keyboard, so its tooltips name no
 * keys and the desktop's shortcuts are not heard; [ImpersonatedPlatform.WINDOWS] is the desktop with a keyboard, whose
 * keys are written as Ctrl+F on whatever machine runs the test.
 *
 * With [isFirstRun] the data directory starts empty instead, as a fresh install's does: no preferences, so the
 * onboarding opens and the demo library is planted, and the language is the system's, which the test pins to
 * [appearance]'s language.
 *
 * A picked archive is received into the staging folder, as the platforms' intake receives one, and unpacked from there.
 *
 * The window has no system bars unless [chrome] has some, reported to the app as its insets and not drawn.
 *
 * With [onScreenTourFinished] the app is composed inside `ScreenTour`, which tours it as soon as it starts and tells
 * this what it came to.
 *
 * With [isPlayInvitationShown] the halo around the Metronome and Backing screens' play button is drawn: it never rests
 * until the screen plays, so a test that opens such a screen stops the clock first and steps it itself.
 *
 * [handedOver] is what the system opens the app with.
 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class, InternalTestApi::class)
internal fun runAppTest(
    window: TestWindow = TestWindow.PHONE,
    songs: List<String> = emptyList(),
    setlists: List<String> = emptyList(),
    fontScale: Float = UserPreferences.DEFAULT_FONT_SCALE,
    songLayout: SongLayout = SongLayout.PAGES,
    pageTurn: PageTurn = PageTurn.PAGE,
    pickedFiles: List<ImportedFile> = emptyList(),
    pickedPhotos: List<ImportedFile>? = null,
    appearance: TestAppearance = TestAppearance(),
    isCoverArtEnabled: Boolean = false,
    isFirstRun: Boolean = false,
    isSyncConnected: Boolean = true,
    preferenceFiles: Map<String, String> = emptyMap(),
    extraPreferences: Map<String, JsonElement> = emptyMap(),
    platform: ImpersonatedPlatform = ImpersonatedPlatform.ANDROID,
    libraryFiles: Map<String, ByteArray> = emptyMap(),
    extraFakes: List<Module> = emptyList(),
    chrome: SystemChrome = SystemChrome.None,
    onScreenTourFinished: ((ScreenTourResult) -> Unit)? = null,
    isPlayInvitationShown: Boolean = false,
    handedOver: HandedOver = HandedOver(),
    test: suspend AppTestScope.() -> Unit,
) {
    if (isFirstRun) {
        require(
            songs.isEmpty() && setlists.isEmpty() && preferenceFiles.isEmpty() && extraPreferences.isEmpty() && !isCoverArtEnabled &&
                fontScale == UserPreferences.DEFAULT_FONT_SCALE && songLayout == SongLayout.PAGES,
        ) {
            "A first run starts from an empty data directory, which has no songs, setlists, or preferences to set."
        }
    }
    // Without a preferences document the app speaks the system's language, which the test JVM leaves to the machine.
    val systemLocale = Locale.getDefault()
    if (isFirstRun) Locale.setDefault(Locale.forLanguageTag(appearance.language.id))
    try {
        runApp(
            window = window,
            platform = platform,
            chrome = chrome,
            pickedFiles = pickedFiles,
            pickedPhotos = pickedPhotos,
            appearance = appearance,
            fakes = (if (isSyncConnected) listOf(testFakes) else listOf(testFakes, disconnectedSyncFakes)) + extraFakes,
            onScreenTourFinished = onScreenTourFinished,
            isPlayInvitationShown = isPlayInvitationShown,
            handedOver = handedOver,
            writeData = { dataDirectory ->
                if (!isFirstRun) writeLibrary(dataDirectory, songs, setlists, fontScale, songLayout, pageTurn, appearance, isCoverArtEnabled, extraPreferences)
                preferenceFiles.forEach { (name, text) -> File(dataDirectory, "preferences/" + name).writeText(text) }
                libraryFiles.forEach { (path, bytes) -> File(dataDirectory, "library/$path").apply { parentFile.mkdirs() }.writeBytes(bytes) }
            },
            test = test,
        )
    } finally {
        Locale.setDefault(systemLocale)
    }
}

@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class, InternalTestApi::class)
private fun runApp(
    window: TestWindow,
    platform: ImpersonatedPlatform,
    chrome: SystemChrome,
    pickedFiles: List<ImportedFile>,
    pickedPhotos: List<ImportedFile>?,
    appearance: TestAppearance,
    fakes: List<Module>,
    onScreenTourFinished: ((ScreenTourResult) -> Unit)?,
    isPlayInvitationShown: Boolean,
    handedOver: HandedOver,
    writeData: (File) -> Unit,
    test: suspend AppTestScope.() -> Unit,
) = withCampfireHome(platform = platform, writeData = writeData) {
    fun start(savedState: SavedState? = null) =
        startCampfireHost(dataDirectory = desktopDataDirectory(), chrome = chrome, density = 1f, extraFakes = fakes, savedState = savedState)
    var host by mutableStateOf(start())
    var savedScreens = SaveableStateRegistry(restoredValues = null, ::fitsBundle)
    val picks = TestPicks(files = pickedFiles)
    try {
        val keyboardHeight = mutableStateOf(0.dp)
        val windowPhase = mutableStateOf(WindowPhase.AT_REST)
        val windowSize = mutableStateOf(IntSize(window.width.value.roundToInt(), window.height.value.roundToInt()))
        // The scene is given the keyboard as well as the app's composition: a dialog, every bottom sheet among them, is a
        // layer of the scene with a root of its own, and Modifier.imePadding reads the insets of that root, which the
        // scene hands it, rather than the ones Content provides.
        // The composition's effects run on a standard test dispatcher: on an unconfined one, an effect coming back from
        // Dispatchers.Default resumes on that worker, and the snapshot notifications it sends then reach layout off the
        // scene's thread, which Compose refuses as multithreaded access to its SnapshotStateObserver.
        SkikoComposeUiTest(
            width = window.width.value.toInt(),
            height = window.height.value.toInt(),
            density = Density(1f, appearance.textScale),
            semanticsOwnerListener = null,
            windowInsets = WindowTestInsets(chrome, keyboardHeight),
            useStandardTestDispatcherForComposition = true,
        ).runTest {
            var isAppReady by mutableStateOf(false)
            var isAppShown by mutableStateOf(true)
            var isAppComposed by mutableStateOf(true)
            var viewModel: CampfireViewModel? = null
            val backInput = DirectNavigationEventInput()
            val inputMethod = TestInputMethod()
            setContent {
                val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
                DisposableEffect(dispatcher) {
                    dispatcher?.addInput(backInput)
                    onDispose { dispatcher?.removeInput(backInput) }
                }
                // The test's own window info holds the size it was made with, so a resize reaches the app through this one.
                val windowInfo = LocalWindowInfo.current
                CompositionLocalProvider(
                    LocalWindowInfo provides remember(windowInfo) { ResizableWindowInfo(windowInfo, windowSize) },
                    LocalWindowPhase provides windowPhase.value,
                ) {
                    // Out of the composition between two starts, so the last start's effects are disposed with it. Not keyed by
                    // the host, which what the screens save would be keyed by too, and never be found again by the next start.
                    if (isAppShown) {
                        CompositionLocalProvider(LocalSaveableStateRegistry provides savedScreens) {
                            host.Content(
                                filePicker = TestFilePicker(picks, pickedPhotos),
                                isPrepared = true,
                                keyboardHeight = keyboardHeight.value,
                                onViewModel = { viewModel = it },
                                onAppReady = { isAppReady = true },
                                handedOver = handedOver,
                                wrapApp = { viewModel, app ->
                                    val saveableStateHolder = rememberSaveableStateHolder()
                                    // As Android has it, whose bars the fullscreen mode takes away; here they stay among the window's insets.
                                    val settledEdges = if (chrome.navigationBar > 0.dp && viewModel.navigator.songFullscreen.isOnTop) WindowInsets(0) else null
                                    CompositionLocalProvider(LocalIsPlayInvitationShown provides isPlayInvitationShown, LocalSettledContentEdges provides settledEdges) {
                                        inputMethod.Content {
                                            if (onScreenTourFinished == null) {
                                                if (isAppComposed) saveableStateHolder.SaveableStateProvider(key = "app", content = app)
                                            } else {
                                                ScreenTour(viewModel = viewModel, onFinished = onScreenTourFinished, app = app)
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            fun awaitLaunch() {
                waitUntil(timeoutMillis = LAUNCH_TIMEOUT_MILLIS) { isAppReady }
                // The first screen still has queued effects once the app is ready, and a test that stops the clock before
                // touching it would otherwise touch a screen that has not taken its place yet.
                waitForIdle()
            }
            awaitLaunch()
            AppTestScope(
                test = this,
                currentDataDirectory = { host.dataDirectory },
                currentViewModel = { checkNotNull(viewModel) { "The app was ready before its view model was made." } },
                restartApp = { isReturnedTo, areScreensSaved, beforeStart ->
                    val savedState = if (isReturnedTo) runOnIdle { host.owner.saveState() } else null
                    savedScreens = SaveableStateRegistry(restoredValues = if (isReturnedTo && areScreensSaved) runOnIdle { savedScreens.performSave() } else null, ::fitsBundle)
                    // The app's composition leaves before its graph does, as a window closes before its process ends.
                    isAppShown = false
                    waitForIdle()
                    // A process ends before anything more is written. This one goes on, and what a field sets as its window goes (a
                    // number typed halfway) would be written while the next start reads the files.
                    runBlocking { viewModel?.settleSynchronizationBeforeExit() }
                    host.stop()
                    beforeStart()
                    isAppReady = false
                    viewModel = null
                    host = start(savedState)
                    isAppShown = true
                    awaitLaunch()
                },
                leaveScreen = { onPaused -> host.owner.leaveScreen(onPaused) },
                recreateApp = {
                    isAppComposed = false
                    waitForIdle()
                    isAppComposed = true
                    waitForIdle()
                },
                picks = picks,
                locale = AppLocale.findByCode(appearance.language.id),
                keyboardHeight = keyboardHeight,
                windowSizeState = windowSize,
                windowPhase = windowPhase,
                backInput = backInput,
                inputMethod = inputMethod,
            ).test()
        }
    } finally {
        host.stop()
    }
}

/** The window's [size] as the app reads it, which [AppTestScope.resizeWindow] changes, and the rest as [source] says. */
private class ResizableWindowInfo(private val source: WindowInfo, private val size: State<IntSize>) : WindowInfo {
    override val isWindowFocused get() = source.isWindowFocused

    @ExperimentalComposeUiApi
    override val keyboardModifiers get() = source.keyboardModifiers

    override val containerSize get() = size.value

    // The scene is drawn at a density of one, so a pixel is a dp.
    override val containerDpSize get() = DpSize(size.value.width.dp, size.value.height.dp)
}

/** The system bars of [chrome] and a keyboard [keyboardHeight] tall, read as it is laid out (a dp is a pixel). */
@OptIn(InternalComposeUiApi::class)
private class WindowTestInsets(chrome: SystemChrome, private val keyboardHeight: State<Dp>) : PlatformWindowInsets {
    override val statusBars = PlatformInsets(top = chrome.statusBar.value.roundToInt())
    override val navigationBars = PlatformInsets(bottom = chrome.navigationBar.value.roundToInt())
    override val systemBars = PlatformInsets(top = statusBars.top, bottom = navigationBars.bottom)
    override val ime get() = PlatformInsets(bottom = keyboardHeight.value.value.roundToInt())
}

/** The text of the test resource at [path]. */
internal fun resourceText(path: String) = checkNotNull(AppTestScope::class.java.getResource("/$path")) { "There is no test resource $path." }.readText()

/** The demo library's song at [name], as the app ships it. */
internal fun demoSongText(name: String) = runBlocking { Res.readBytes("files/demo/$name").decodeToString() }

internal const val HOUSE_OF_THE_RISING_SUN = "traditional_american-house_of_the_rising_sun.cho"
internal const val HOME_ON_THE_RANGE = "traditional_american-home_on_the_range_my_western_home.cho"

/**
 * Fills the data directory of a fresh install with what a test starts from. A preferences document is written, so the
 * start is not a first run (no onboarding, no demo planted on its own), and the demo songs are written as files instead.
 */
private fun writeLibrary(
    dataDirectory: File,
    songs: List<String>,
    setlists: List<String>,
    fontScale: Float,
    songLayout: SongLayout,
    pageTurn: PageTurn,
    appearance: TestAppearance,
    isCoverArtEnabled: Boolean,
    extraPreferences: Map<String, JsonElement>,
) {
    val songsFolder = File(dataDirectory, "library/songs").apply { mkdirs() }
    listOf(HOUSE_OF_THE_RISING_SUN, HOME_ON_THE_RANGE).forEach { File(songsFolder, it).writeText(demoSongText(it)) }
    songs.forEach { File(songsFolder, it).writeText(resourceText("songs/$it")) }
    val setlistsFolder = File(dataDirectory, "library/setlists").apply { mkdirs() }
    setlists.forEach { File(setlistsFolder, it).writeText(resourceText("setlists/$it")) }
    val preferences = buildJsonObject {
        put("language", appearance.language.id)
        put("uiMode", if (appearance.isDark) UiMode.DARK.id else UiMode.LIGHT.id)
        put("isCoverArtEnabled", isCoverArtEnabled)
        put("isPictureLinkDownloadEnabled", false)
        put("fontScale", fontScale)
        putJsonArray("seenWhatsNewVersions") { add(JsonPrimitive(System.getProperty("campfire.screenshots.versionName"))) }
        // Offered in December alone, and a test sees the same songs screen all year.
        put("isChristmasCardDismissed", true)
        // Closed, as for a returning player: it would stand at the head of every song with chords and no backing, and only
        // its own test is about it.
        put("isBackingOfferDismissed", true)
        put("songLayout", songLayout.id)
        put("pageTurn", pageTurn.id)
        put("isChordNamesChosen", true)
        // A returning player who last picked Text, as most of the editor's tests type into the field from its first frame.
        put("isEditorVisualShown", false)
        extraPreferences.forEach { (key, value) -> put(key, value) }
    }
    File(dataDirectory, "preferences").mkdirs()
    File(dataDirectory, "preferences/preferences.json").writeText(preferences.toString())
}

/**
 * What the test's file picker hands over and keeps: [files], read at each pick so that a test can change them, and the
 * bytes of every file the app saves, by name. Both outlive a restart, as the picker is the test's rather than the app's.
 */
internal class TestPicks(@Volatile var files: List<ImportedFile>) {
    val savedFiles: MutableMap<String, ByteArray> = ConcurrentHashMap()
}

/**
 * A file picker that picks [picks]' files every time it is asked, and [photos] from a photo library where they are
 * given; it saves into [picks] as a platform would, reading a temporary file and then deleting it, and never shares.
 */
private class TestFilePicker(private val picks: TestPicks, private val photos: List<ImportedFile>?) : FilePicker {
    override val canShare = false

    override val canPickPhotos = photos != null

    /** Read as a platform's intake reads them: an archive received rather than handed over whole. */
    override suspend fun pickFiles(): List<ImportedFile> {
        val receiver = archiveReceiver()
        val budget = ImportBudget()
        return picks.files.map { file ->
            val bytes = file.bytes
            budget.take(
                name = file.name,
                size = bytes.size.toLong(),
                head = bytes.copyOf(minOf(bytes.size, ImportLimits.SNIFF_LENGTH)),
                readBytes = { bytes },
                stage = { receiver.receive(name = file.name, announcedSize = bytes.size.toLong()) { archive -> archive.write(bytes, 0, bytes.size) } },
            ) ?: file
        }
    }

    override suspend fun pickAttachment() = picks.files.firstOrNull()

    override suspend fun pickPhotos(isMultiple: Boolean) = checkNotNull(photos).let { if (isMultiple) it else it.take(1) }

    override suspend fun saveFile(file: ExportedFile): Boolean {
        picks.savedFiles[file.name] = when (val content = file.content) {
            is ExportedContent.Bytes -> content.bytes
            is ExportedContent.TemporaryFile -> File(content.path).let { temporary -> temporary.readBytes().also { temporary.delete() } }
        }
        return true
    }

    override suspend fun shareFile(file: ExportedFile) = false
}

private const val LAUNCH_TIMEOUT_MILLIS = 30_000L
internal const val WRITE_TIMEOUT_MILLIS = 10_000L

/** Whether a Bundle would take [value], as Android asks of everything a screen saves (Compose's `DisposableSaveableStateRegistry`). */
private fun fitsBundle(value: Any): Boolean = when (value) {
    is SnapshotMutableState<*> -> value.policy in listOf(neverEqualPolicy<Any?>(), structuralEqualityPolicy(), referentialEqualityPolicy()) &&
        value.value?.let(::fitsBundle) != false
    is Function<*> -> false
    // The key of a lazy list's item without one of its own, which is a Parcelable on Android and a plain class here.
    else -> value is Serializable || value is SavedState || value::class.simpleName == "DefaultLazyKey"
}
