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

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.domain.api.library.SongSection
import com.pandulapeter.campfire.presentation.localization.StringsCs
import com.pandulapeter.campfire.presentation.localization.StringsDe
import com.pandulapeter.campfire.presentation.localization.StringsDefault
import com.pandulapeter.campfire.presentation.localization.StringsEl
import com.pandulapeter.campfire.presentation.localization.StringsEs
import com.pandulapeter.campfire.presentation.localization.StringsFa
import com.pandulapeter.campfire.presentation.localization.StringsFr
import com.pandulapeter.campfire.presentation.localization.StringsHe
import com.pandulapeter.campfire.presentation.localization.StringsHu
import com.pandulapeter.campfire.presentation.localization.StringsIt
import com.pandulapeter.campfire.presentation.localization.StringsNl
import com.pandulapeter.campfire.presentation.localization.StringsPl
import com.pandulapeter.campfire.presentation.localization.StringsPt
import com.pandulapeter.campfire.presentation.localization.StringsRo
import com.pandulapeter.campfire.presentation.localization.StringsSk
import com.pandulapeter.campfire.presentation.localization.StringsUk
import com.pandulapeter.campfire.presentation.ui.CampfireViewModel
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroupHeader
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroups
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File

/**
 * One screen of the app, taken the same way on every [Device]. The rules each one follows are kept with it, so that a
 * retake is the same picture.
 *
 * @property id The file name the shot is written under in each device's folder.
 * @property preferences Stored preferences the shot needs on a device whatever the library's own say, by their key in
 *   `preferences.json`; the theme and the language are written from [uiMode] and [language].
 * @property overlay A data folder copied over the library's own, for the songs, pictures, and covers only this shot shows.
 * @property files Files written into the app's data folder before it starts, by their path in it, for what the library does
 *   not hold (the Backing screen's draft); null deletes the library's own, for songs a shot has the app meet as new.
 * @property prepare Runs once the library has been read and before the app is composed, which is where a state that a
 *   screen only reads as it is first composed has to be set (a list's scroll position), so that the screen opens on it
 *   rather than being moved there.
 * @property drive Brings the app to the state the shot shows. The app is on the Songs screen, with every animation
 *   settled, when it starts; it is given time to settle again after it returns.
 * @property beat The beat of the bar a playing click is caught on, which is heard a couple of frames before the shot
 *   is taken, so that it is drawn lit at its brightest; null where no click plays.
 * @property day The day an iPad's status bar shows.
 */
internal class Shot(
    val id: String,
    val uiMode: UiMode,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val preferences: (Device) -> Map<String, JsonElement> = { emptyMap() },
    val overlay: File? = null,
    val files: (Device) -> Map<String, String?> = { emptyMap() },
    val prepare: suspend PrepareScope.() -> Unit = {},
    val drive: suspend ShotScope.() -> Unit = {},
    val beat: Int? = null,
    val day: String = STORE_DAY,
) {

    /**
     * The same shot in [uiMode] and [language] instead, for a place that needs it in the other theme (the README's
     * banners) or in every language (the website).
     */
    fun inTheme(uiMode: UiMode, language: AppLanguage = this.language) = Shot(
        id = id,
        uiMode = uiMode,
        language = language,
        preferences = preferences,
        overlay = overlay,
        files = files,
        prepare = prepare,
        drive = drive,
        beat = beat,
        day = day,
    )

    companion object {

        /** The day the store images show, which their library is set on. */
        const val STORE_DAY = "Wed Oct 7"
    }
}

/** What a [Shot] prepares the app with: the view model, with the library read, before any screen is composed. */
internal open class PrepareScope(
    val viewModel: CampfireViewModel,
    val device: Device,
    val language: AppLanguage,
    private val wait: suspend (milliseconds: Long) -> Unit,
    private val awaitSettled: suspend () -> Unit,
) {

    /** Lets the app run until what was asked of it has arrived and finished animating ([SettleDetector]). */
    suspend fun settle() = awaitSettled()

    /** Lets the app run for exactly [milliseconds] of frames, for a shot that times something on purpose. */
    suspend fun settle(milliseconds: Long) = wait(milliseconds)

    /** The text of the string resource called [key] in the shot's language, for finding what a screen shows. */
    fun string(key: String) = checkNotNull(
        when (language) {
            AppLanguage.HUNGARIAN -> StringsHu.strings[key]
            AppLanguage.ROMANIAN -> StringsRo.strings[key]
            AppLanguage.GERMAN -> StringsDe.strings[key]
            AppLanguage.SPANISH -> StringsEs.strings[key]
            AppLanguage.FRENCH -> StringsFr.strings[key]
            AppLanguage.ITALIAN -> StringsIt.strings[key]
            AppLanguage.HEBREW -> StringsHe.strings[key]
            AppLanguage.PORTUGUESE -> StringsPt.strings[key]
            AppLanguage.POLISH -> StringsPl.strings[key]
            AppLanguage.CZECH -> StringsCs.strings[key]
            AppLanguage.SLOVAK -> StringsSk.strings[key]
            AppLanguage.UKRAINIAN -> StringsUk.strings[key]
            AppLanguage.DUTCH -> StringsNl.strings[key]
            AppLanguage.GREEK -> StringsEl.strings[key]
            AppLanguage.PERSIAN -> StringsFa.strings[key]
            AppLanguage.ENGLISH, AppLanguage.SYSTEM_DEFAULT -> StringsDefault.strings[key]
        } ?: StringsDefault.strings[key],
    ) { "There is no string resource called $key." }

    /** The song whose file is called [fileName], as the library lists it. */
    suspend fun song(fileName: String) = awaitSongGroups { it.groups.isNotEmpty() }.groups.flatMap { it.songs }.firstOrNull { it.fileName == fileName }
        ?: error("The library has no song called $fileName.")

    /** Opens the song whose file is called [fileName] from the library, as a tap on its row does. */
    suspend fun openSong(fileName: String) {
        viewModel.navigator.openSong(song(fileName))
        settle()
    }

    /** Has the Songs screen open with the section of [artist] at its top, its header pinned under the app bar. */
    suspend fun scrollSongsTo(artist: String) {
        val groups = awaitSongGroups { it.groups.isNotEmpty() }.groups
        val section = groups.indexOfFirst { ((it.header as? SongGroupHeader.Section)?.header as? SongSection.Header.Artist)?.name == artist }
        check(section >= 0) { "The song list has no section for $artist." }
        // Every group is its header's item followed by one item per song.
        viewModel.songListState.songsScrollPosition.index = groups.take(section).sumOf { (if (it.header == null) 0 else 1) + it.songs.size }
        viewModel.songListState.songsScrollPosition.offset = 0
    }

    /** Waits until the song list the Songs screen would show answers [predicate], which the view model works out off the main thread. */
    suspend fun awaitSongGroups(predicate: (SongGroups) -> Boolean): SongGroups {
        withTimeoutOrNull(WAIT_TIMEOUT_MILLIS) {
            while (!predicate(viewModel.songListState.songGroups.value)) settle(FRAME_MILLIS)
        } ?: error("The song list never became what the shot waits for.")
        return viewModel.songListState.songGroups.value
    }
}

/**
 * What a [Shot] drives the app with once it is on screen: the view model, touches on what the screen shows, and the
 * [keyboard] a clip raises and types on. Positions are in the screen's pixels; [scene] is the app's window, [windowTop]
 * pixels down the screen.
 */
internal class ShotScope(
    viewModel: CampfireViewModel,
    device: Device,
    language: AppLanguage,
    wait: suspend (milliseconds: Long) -> Unit,
    awaitSettled: suspend () -> Unit,
    private val scene: ImageComposeScene,
    private val windowTop: Float,
    private val captureFrame: suspend () -> Unit,
    val keyboard: OnScreenKeyboard,
) : PrepareScope(viewModel, device, language, wait, awaitSettled) {

    /**
     * Records [frames] frames of the app as a clip, a sixtieth of a second of the scene's clock apart whatever the time
     * each takes to draw, so that an animation plays at its own speed in the clip. [onFrame] runs before each frame is
     * drawn, with its index, for what the clip shows to happen at that moment.
     */
    suspend fun record(frames: Int, onFrame: suspend (Int) -> Unit = {}) = repeat(frames) { index ->
        onFrame(index)
        captureFrame()
    }

    /** Sends a touch of [type] at [position], in the screen's pixels, for a gesture a recording draws frame by frame. */
    fun touch(type: PointerEventType, position: Offset) = scene.sendPointerEvent(type, position - Offset(0f, windowTop), type = PointerType.Touch)

    /**
     * Taps the middle of whatever on screen is labelled [label] - its text, or what a screen reader calls an icon - with
     * a finger rather than a pointer, so that nothing in the shot is drawn hovered.
     */
    suspend fun tap(label: String) {
        if (!tapIfPresent(label)) error("Nothing on screen is labelled \"$label\".")
    }

    /** Taps what is labelled [label] the way [tap] does, where the screen shows it, and says whether it did. */
    suspend fun tapIfPresent(label: String): Boolean {
        tapAt(centerOf(label) ?: return false)
        return true
    }

    /** Taps the control whose press a screen reader says as [action], for one named by what it shows (a song's key). */
    @OptIn(ExperimentalComposeUiApi::class)
    suspend fun tapAction(action: String) {
        val control = scene.semanticsOwners.firstNotNullOfOrNull { owner ->
            owner.unmergedRootSemanticsNode.find { it.config.getOrNull(SemanticsActions.OnClick)?.label == action }
        }
        tapAt(checkNotNull(control) { "Nothing on screen is pressed to \"$action\"." }.boundsInRoot.center.onScreen())
    }

    /** Taps [position], in the screen's pixels. */
    suspend fun tapAt(position: Offset) {
        touch(PointerEventType.Press, position)
        settle(FRAME_MILLIS * 4)
        touch(PointerEventType.Release, position)
        settle()
    }

    /**
     * Drags whatever is labelled [label] with a finger to [y] of the screen's height, a frame at a time, and lets go only
     * once the finger has stopped, so that the list under it ends exactly there and no fling carries it on. The finger
     * moves from its first frame, since one that starts slowly is held long enough to be a long press.
     */
    suspend fun scrollTo(label: String, y: Float) {
        val from = checkNotNull(centerOf(label)) { "Nothing on screen is labelled \"$label\"." }
        drag(from, Offset(from.x, device.heightPx * y))
    }

    /** Drags the list under the middle of the screen up by [fraction] of the screen's height, the way [scrollTo] does. */
    suspend fun scrollUp(fraction: Float) {
        val from = Offset(device.widthPx * 0.5f, device.heightPx * 0.75f)
        drag(from, Offset(from.x, from.y - device.heightPx * fraction))
    }

    /** Moves a finger from [from] to [to], in the screen's pixels, the way [scrollTo] does. */
    suspend fun drag(from: Offset, to: Offset) {
        touch(PointerEventType.Press, from)
        repeat(SCROLL_FRAMES) { frame ->
            settle(FRAME_MILLIS)
            touch(PointerEventType.Move, lerp(from, to, (frame + 1) / SCROLL_FRAMES.toFloat()))
        }
        settle(FRAME_MILLIS * 12)
        touch(PointerEventType.Release, to)
        settle()
    }

    /**
     * The middle of whatever on screen is labelled [label], in the screen's pixels, for a recording to [touch] it on the
     * frames it chooses: [tap] settles between its press and its release, which a clip would skip as a jump.
     */
    @OptIn(ExperimentalComposeUiApi::class)
    fun centerOf(label: String): Offset? = scene.semanticsOwners
        .firstNotNullOfOrNull { owner -> owner.unmergedRootSemanticsNode.find { it.isLabelled(label) } }
        ?.boundsInRoot
        ?.center
        ?.onScreen()

    /**
     * The middles of everything on screen whose label starts with [prefix], from the top of the screen down, for a label
     * several things share (every row's drag handle) or one that goes on past what a shot knows (a chord's name before
     * its shape is read out).
     */
    @OptIn(ExperimentalComposeUiApi::class)
    fun centersOf(prefix: String): List<Offset> = scene.semanticsOwners
        .flatMap { owner -> owner.unmergedRootSemanticsNode.findAll { node -> node.labels().any { it.startsWith(prefix) } } }
        // A node that takes no room (one a screen reader announces) is nothing a finger could touch.
        .filterNot { it.boundsInRoot.isEmpty }
        .map { it.boundsInRoot.center.onScreen() }
        .sortedWith(compareBy({ it.y }, { it.x }))

    /** Where what is labelled with a text holding [words] starts on screen, for touching a place within it, or null while none of it shows. */
    @OptIn(ExperimentalComposeUiApi::class)
    fun topLeftOf(words: String): Offset? = scene.semanticsOwners
        .firstNotNullOfOrNull { owner -> owner.unmergedRootSemanticsNode.find { node -> node.labels().any { words in it } } }
        ?.boundsInRoot
        // What is scrolled out of the window has empty bounds in the window's corner.
        ?.takeUnless { it.isEmpty }
        ?.topLeft
        ?.onScreen()

    private fun Offset.onScreen() = this + Offset(0f, windowTop)

    private fun SemanticsNode.find(predicate: (SemanticsNode) -> Boolean): SemanticsNode? =
        if (predicate(this)) this else children.firstNotNullOfOrNull { it.find(predicate) }

    private fun SemanticsNode.findAll(predicate: (SemanticsNode) -> Boolean): List<SemanticsNode> =
        (if (predicate(this)) listOf(this) else emptyList()) + children.flatMap { it.findAll(predicate) }

    private fun SemanticsNode.labels() =
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun SemanticsNode.isLabelled(label: String) =
        config.getOrNull(SemanticsProperties.ContentDescription)?.contains(label) == true ||
            config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true
}

/** Every export option on, in the PDF format: A4, two columns, in portrait or [isLandscape]. */
internal fun printSettings(isLandscape: Boolean) = buildJsonObject {
    put("format", "pdf")
    put("paper", "a4")
    put("isLandscape", isLandscape)
    put("columns", 2)
    listOf(
        "showChords",
        "showTabs",
        "showSheetMusic",
        "showChordDiagrams",
        "showKey",
        "showTempo",
        "showComments",
        "showDrawings",
        "showMetadata",
        "showPageNumbers",
        "startSongsOnNewPage",
        "includeSetlistOverview",
        "includeSongSheets",
    ).forEach { put(it, true) }
}

internal const val HOUSE_OF_THE_RISING_SUN = "traditional_american-house_of_the_rising_sun.cho"

internal const val FRAME_MILLIS = 16L
private const val SCROLL_FRAMES = 24
private const val WAIT_TIMEOUT_MILLIS = 30_000L
