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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.ui.CampfireViewModel
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What every render of a run shares: where the library and the system chrome's fonts are, and the version the app reports. */
internal class RenderEnvironment(
    val library: File,
    val fonts: Fonts,
    val appIcon: ImageBitmap?,
    val versionName: String,
)

/**
 * Takes [shot] on [device] into [output], and the clip its drive records, if it does, into [frames] as numbered JPEGs,
 * and with [hasSemantics] the app's semantics at that moment into a text file beside it ([semanticsSnapshot]):
 * the library copied into a home of its own, the app started on it as the
 * device's platform, driven to the shot and drawn with the platform's chrome around it.
 *
 * Runs on the Swing thread, the desktop's main dispatcher, which the view model's work is dispatched to as well.
 */
internal suspend fun render(
    device: Device,
    shot: Shot,
    environment: RenderEnvironment,
    output: File,
    frames: File? = null,
    hasSemantics: Boolean = false,
) = withCampfireApp(
    platform = device.platform,
    chrome = device.chrome,
    density = device.density,
    writeData = { dataDirectory ->
        prepareLibrary(
            source = environment.library,
            target = dataDirectory,
            preferences = shot.preferences(device),
            overlay = shot.overlay,
            files = shot.files(device),
            shot = shot,
            versionName = environment.versionName,
        )
    },
) { host ->
    val appearance = ChromeAppearance(
        isDark = shot.uiMode == UserPreferences.UiMode.DARK,
        fontFamily = environment.fonts.chromeFamily(device.platform),
        appIcon = environment.appIcon,
        day = shot.day,
    )
    var viewModel: CampfireViewModel? = null
    var isPrepared by mutableStateOf(false)
    var isAppReady = false
    val keyboard = OnScreenKeyboard()
    val screen = DeviceScreen(
        device = device,
        app = {
            host.Content(
                filePicker = ScreenshotFilePicker(canShare = device.platform.canShare),
                isPrepared = isPrepared,
                keyboardHeight = keyboard.height,
                onViewModel = { viewModel = it },
                onAppReady = { isAppReady = true },
            )
        },
        chrome = {
            OnScreenKeyboardView(keyboard = keyboard, appearance = appearance)
            device.chrome.Overlay(appearance)
        },
    )
    var time = 0L
    val detector = SettleDetector(widthPx = device.widthPx, heightPx = device.heightPx, density = device.density) { milliseconds ->
        time += milliseconds * 1_000_000
        screen.render(time).also { delay(milliseconds) }
    }
    // A wait of a set length, for a shot that times something. Drawing a frame of a device's whole screen is most of what
    // a render costs, so a long one draws a frame every SETTLE_STEP_MILLIS rather than every frame: animations follow the
    // scene's clock, not how many frames it drew, so they end where they would have, and the real pause, which the app's
    // own coroutines need to land, is as long. A short one, a metronome beat's pulse caught a few frames in, which starts
    // on the first frame drawn after it, keeps every frame.
    suspend fun settle(milliseconds: Long) {
        val stepSize = if (milliseconds < LONG_WAIT_MILLIS) FRAME_MILLIS else SETTLE_STEP_MILLIS
        var left = milliseconds.coerceAtLeast(FRAME_MILLIS)
        while (left > 0) {
            val step = minOf(left, stepSize)
            time += step * 1_000_000
            screen.advance(time)
            delay(step)
            left -= step
        }
    }
    var frameCount = 0
    suspend fun captureFrame() {
        time += RECORDING_FRAME_NANOS
        screen.render(time).use { image ->
            if (frames != null) {
                frames.mkdirs()
                File(frames, "%05d.jpg".format(frameCount++)).writeBytes(checkNotNull(image.encodeToData(EncodedImageFormat.JPEG, JPEG_QUALITY)).bytes)
            }
        }
        // The scene's clock is what animations follow; the real pause is for the app's own coroutines (a beat
        // collected, a state arriving from another thread) to run before the next frame is drawn.
        delay(FRAME_MILLIS)
    }
    try {
        // The view model is created before the app is composed, and reads the library on its own, so the shot is
        // prepared against the whole library rather than against whatever the first frames had of it.
        withTimeoutOrNull(LAUNCH_TIMEOUT_MILLIS) {
            while (viewModel?.libraryState?.isLoading?.value != false) settle(FRAME_MILLIS)
        } ?: error("The library was not read within ${LAUNCH_TIMEOUT_MILLIS / 1000} seconds.")
        val currentViewModel = checkNotNull(viewModel)
        PrepareScope(viewModel = currentViewModel, device = device, language = shot.language, wait = ::settle, awaitSettled = { detector.awaitSettled() }).apply { shot.prepare(this) }
        isPrepared = true
        withTimeoutOrNull(LAUNCH_TIMEOUT_MILLIS) {
            while (!isAppReady) settle(FRAME_MILLIS)
        } ?: error("The app did not finish starting within ${LAUNCH_TIMEOUT_MILLIS / 1000} seconds.")
        // Covers and the first screen's own reads land from other threads, so the first change is given longer here.
        detector.awaitSettled(EXPECT_START_MILLIS)
        ShotScope(viewModel = currentViewModel, device = device, language = shot.language, wait = ::settle, awaitSettled = { detector.awaitSettled() }, scene = screen.window, windowTop = screen.windowTop.toFloat(), captureFrame = ::captureFrame, keyboard = keyboard)
            .apply { shot.drive(this) }
        detector.awaitSettled()
        shot.beat?.let { beat ->
            val metronome = host.koin.get<Metronome>() as SilentMetronome
            val isBacking = (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null
            metronome.beat(beatIndex = beat, accompanimentBar = if (isBacking) 0 else null)
            settle(FRAME_MILLIS * 3)
        }
        output.parentFile.mkdirs()
        output.writeBytes(screen.render(time).use { checkNotNull(it.encodeToData(EncodedImageFormat.PNG)).bytes })
        if (hasSemantics) output.resolveSibling("${output.nameWithoutExtension}.txt").writeText(screen.window.semanticsSnapshot())
    } finally {
        detector.close()
        screen.close()
    }
}

/**
 * Copies the library, its covers and its preferences into [target], the data directory of a desktop install, with the
 * preferences changed to what [shot] asks for, and its [overlay] and then its own [files] written over them. The current version is marked as introduced, so that its What's new
 * dialog does not open over the shot.
 */
private fun prepareLibrary(
    source: File,
    target: File,
    preferences: Map<String, JsonElement>,
    overlay: File?,
    files: Map<String, String?>,
    shot: Shot,
    versionName: String,
) {
    listOf("library", "covers").forEach { name -> File(source, name).takeIf { it.isDirectory }?.copyRecursively(File(target, name)) }
    // The library is set on the day the system bars show, so every setlist's day is moved by however many days have
    // passed since, and a countdown reads the same on every run ("Tomorrow" stays tomorrow).
    val daysSinceLibraryDate = ChronoUnit.DAYS.between(LIBRARY_DATE, LocalDate.now())
    File(target, "library/setlists").listFiles { file -> file.name.endsWith(".setlist.json") }?.forEach { file ->
        val setlist = Json.parseToJsonElement(file.readText()).jsonObject
        val date = setlist["date"]?.jsonPrimitive?.content?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@forEach
        file.writeText(JsonObject(setlist + ("date" to JsonPrimitive(date.plusDays(daysSinceLibraryDate).toString()))).toString())
    }
    val preferencesFile = File(source, "preferences/preferences.json")
    val stored = if (preferencesFile.isFile) Json.parseToJsonElement(preferencesFile.readText()).jsonObject else JsonObject(emptyMap())
    val seenVersions = (stored["seenWhatsNewVersions"] as? JsonArray)?.map { it.jsonPrimitive.content }.orEmpty()
    val patched = JsonObject(
        stored.mergedWith(JsonObject(preferences)) + mapOf(
            "uiMode" to JsonPrimitive(shot.uiMode.id),
            "language" to JsonPrimitive(shot.language.id),
            "seenWhatsNewVersions" to JsonArray((seenVersions + versionName).distinct().map(::JsonPrimitive)),
            "isSongLayoutChosen" to JsonPrimitive(true),
            "isChordNamesChosen" to JsonPrimitive(true),
            "isBackingOfferDismissed" to JsonPrimitive(true),
        ),
    )
    File(target, "preferences").mkdirs()
    File(target, "preferences/preferences.json").writeText(patched.toString())
    overlay?.copyRecursively(target, overwrite = true)
    files.forEach { (path, text) -> if (text == null) File(target, path).delete() else File(target, path).writeText(text) }
}

/**
 * This document with [changes] written into it. A member that is a document of its own in both (the metronome's
 * settings, and the accents of each time signature in them) is changed member by member, so that a shot keeps whatever
 * of it the library has and the shot does not mention.
 */
private fun JsonObject.mergedWith(changes: JsonObject): JsonObject = JsonObject(
    this + changes.mapValues { (key, value) ->
        val current = this[key]
        if (value is JsonObject && current is JsonObject) current.mergedWith(value) else value
    },
)

/** The day the shots are taken on, as far as the library and the system bars are concerned: Wednesday, October 7, 2026. */
private val LIBRARY_DATE: LocalDate = LocalDate.of(2026, 10, 7)

private val ImpersonatedPlatform.canShare
    get() = when (this) {
        ImpersonatedPlatform.ANDROID, ImpersonatedPlatform.IOS -> true
        ImpersonatedPlatform.MACOS, ImpersonatedPlatform.WINDOWS -> false
    }

private const val SETTLE_STEP_MILLIS = 100L
private const val LONG_WAIT_MILLIS = 500L
private const val LAUNCH_TIMEOUT_MILLIS = 30_000L
private const val RECORDING_FRAME_NANOS = 1_000_000_000L / 60
private const val JPEG_QUALITY = 95
