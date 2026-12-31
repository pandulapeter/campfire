/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.audience_blackout
import com.pandulapeter.campfire.presentation.resources.audience_bring_to_front
import com.pandulapeter.campfire.presentation.resources.audience_screen
import com.pandulapeter.campfire.presentation.resources.audience_screen_new_window
import com.pandulapeter.campfire.presentation.resources.audience_screen_none
import com.pandulapeter.campfire.presentation.resources.audience_screen_none_hint
import com.pandulapeter.campfire.presentation.resources.audience_screen_none_hint_android
import com.pandulapeter.campfire.presentation.resources.audience_screen_none_hint_ios
import com.pandulapeter.campfire.presentation.resources.audience_screen_none_hint_mac
import com.pandulapeter.campfire.presentation.resources.audience_screen_unlisted_browser
import com.pandulapeter.campfire.presentation.resources.audience_screen_unlisted_permission
import com.pandulapeter.campfire.presentation.resources.audience_screen_unlisted_system
import com.pandulapeter.campfire.presentation.resources.audience_stop
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.import_files
import com.pandulapeter.campfire.presentation.resources.import_preview_import
import com.pandulapeter.campfire.presentation.resources.import_preview_title
import com.pandulapeter.campfire.presentation.resources.preferences_page_audience
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_audience_background
import com.pandulapeter.campfire.presentation.resources.settings_audience_background_light
import com.pandulapeter.campfire.presentation.resources.settings_audience_section_names
import com.pandulapeter.campfire.presentation.resources.settings_audience_wordless_sections
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.audience.AudienceScreenListing
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.flipSwitch
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The audience screen driven from song details: chosen in the menu's sheet, changed from the bar's pill, its Preferences, and B. */
@OptIn(ExperimentalTestApi::class)
internal class AudienceScreenTest {

    @Test
    fun `the page read is on the audience's screen and follows its turns`() = runAppTest(window = TestWindow.DESKTOP) {
        openSong()
        offerScreens(PROJECTOR)
        present(PROJECTOR.name)
        waitUntil { audienceController.frame.value?.isFirstPage == true }
        val first = assertNotNull(audienceController.frame.value)
        assertEquals(RISING_SUN_TITLE, first.title)
        assertFalse(first.areChordsShown)
        assertTrue(first.sections.flatMap { it.lines }.all { it.chords.isEmpty() })
        repeat(MOST_PAGES) {
            onRoot().performKeyInput { pressKey(Key.PageDown) }
            waitForIdle()
        }
        waitUntil { audienceController.frame.value?.isFirstPage == false }
        val last = assertNotNull(audienceController.frame.value)
        assertNotEquals(first.sections, last.sections)
        assertEquals("To that house of the Rising Sun", last.sections.last { it.lines.isNotEmpty() }.lines.last().text)
    }

    @Test
    fun `the pill blacks the screen out and ends it, on a phone too`() = listOf(TestWindow.PHONE, TestWindow.DESKTOP).forEach { window ->
        runAppTest(window = window) {
            openSong()
            offerScreens(PROJECTOR)
            present(PROJECTOR.name)
            waitUntil { audienceController.frame.value != null }
            choose(entry = Res.string.audience_blackout)
            waitUntil { audienceController.frame.value == null }
            choose(entry = Res.string.audience_stop, state = Res.string.audience_blackout)
            waitUntil { audienceController.target.value == null }
            waitForIdle()
            onNode(pill()).assertDoesNotExist()
        }
    }

    @Test
    fun `the pill opens the audience's preferences, which change the page behind them at once`() = listOf(TestWindow.PHONE, TestWindow.DESKTOP).forEach { window ->
        runAppTest(window = window) {
            openSong()
            offerScreens(PROJECTOR)
            present(PROJECTOR.name)
            waitUntil { audienceController.frame.value != null }
            val words = audienceController.frame.value?.sections?.flatMap { it.lines }
            choose(entry = Res.string.settings)
            tap(hasText(string(Res.string.settings_audience_background_light)) and hasClickAction())
            waitUntil { audienceController.frame.value?.isLight == true }
            flipSwitch(Res.string.settings_audience_section_names)
            waitUntil { audienceController.frame.value?.sections?.all { it.heading == null } == true }
            assertEquals(words, audienceController.frame.value?.sections?.flatMap { it.lines })
            flipSwitch(Res.string.chords)
            waitUntil { audienceController.frame.value?.areChordsShown == true }
            waitForIdle()
            onNode(hasText(string(Res.string.settings_audience_wordless_sections))).assertDoesNotExist()
        }
    }

    /** On the desktop Escape over the audience's screen is the song's, so this is the keyboard's way out of its full screen. */
    @Test
    fun `the audience's screen is moved to a window and ended by the keyboard alone`() = runAppTest(window = TestWindow.DESKTOP) {
        openSong()
        offerScreens(PROJECTOR)
        present(PROJECTOR.name)
        tabTo(hasContentDescription(string(Res.string.songs_actions)))
        pressEnter()
        arrowTo(hasText(string(Res.string.audience_screen)))
        pressEnter()
        tabTo(hasText(string(Res.string.audience_screen_new_window)))
        pressEnter()
        waitUntil { audienceController.target.value == AudienceTarget.NewWindow }
        waitForIdle()
        tabTo(pill())
        pressEnter()
        arrowTo(hasText(string(Res.string.audience_stop)))
        pressEnter()
        waitUntil { audienceController.target.value == null }
    }

    @Test
    fun `the song's preferences have the audience's page only where the platform can show one`() = listOf(true, false).forEach { isSupported ->
        runAppTest(window = TestWindow.PHONE) {
            openSong()
            if (isSupported) offerScreens()
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.settings)) and hasClickAction() and hasAnyAncestor(isPopup()))
            waitForIdle()
            val page = hasContentDescription(string(Res.string.preferences_page_audience)) and hasClickAction()
            if (isSupported) {
                tap(page)
                waitForIdle()
                onNode(hasText(string(Res.string.settings_audience_background))).assertExists()
            } else {
                onNode(page).assertDoesNotExist()
            }
        }
    }

    @Test
    fun `B blacks the audience's screen out and shows it again, and does nothing without one`() = runAppTest {
        openSong()
        offerScreens(PROJECTOR)
        onRoot().performKeyInput { pressKey(Key.B) }
        waitForIdle()
        assertTrue(!audienceController.isBlackedOut.value)
        present(PROJECTOR.name)
        waitUntil { audienceController.frame.value != null }
        onRoot().performKeyInput { pressKey(Key.B) }
        waitUntil { audienceController.frame.value == null }
        onRoot().performKeyInput { pressKey(Key.B) }
        waitUntil { audienceController.frame.value != null }
    }

    @Test
    fun `a screen unplugged leaves the song as it is with a word about it`() = runAppTest {
        openSong()
        offerScreens(PROJECTOR)
        present(PROJECTOR.name)
        waitUntil { audienceController.frame.value != null }
        offerScreens()
        waitUntil { audienceController.target.value == null }
        waitUntil { viewModel.messageSink.messageQueue.value.isNotEmpty() }
        onNode(hasContentDescription(string(Res.string.songs_actions))).assertExists()
    }

    @Test
    fun `leaving the song leaves the audience's screen black until the next one`() = runAppTest {
        openSong()
        offerScreens(PROJECTOR)
        present(PROJECTOR.name)
        waitUntil { audienceController.frame.value != null }
        pressBack()
        waitUntil { audienceController.frame.value == null }
        assertEquals<AudienceTarget?>(PROJECTOR, audienceController.target.value)
        waitForIdle()
        openSong()
        waitUntil { audienceController.frame.value != null }
    }

    @Test
    fun `a song an import has not written yet is not shown to the audience before it is imported`() = runAppTest(
        pickedFiles = listOf(ImportedFile(name = "stranger.cho", bytes = "{title: A Stranger}\nNobody has read this yet\n".encodeToByteArray())),
    ) {
        openSong()
        offerScreens(PROJECTOR)
        present(PROJECTOR.name)
        waitUntil { audienceController.frame.value != null }
        pressBack()
        waitUntil { audienceController.frame.value == null }
        tap(hasContentDescription(string(Res.string.songs_new_song)))
        tap(hasText(string(Res.string.import_files)) and hasAnyAncestor(isPopup()))
        waitUntil { onAllNodesWithText(string(Res.string.import_preview_title)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(listOf<AudienceFrame?>(null), framesUntilSettled())
        tap(hasText(string(Res.string.import_preview_import)))
        waitUntil { audienceController.frame.value?.title == "A Stranger" }
    }

    @Test
    fun `the pill's menu brings a window forward on a computer alone and names the key only a Mac has for it`() = listOf(
        ImpersonatedPlatform.MACOS to (true to true),
        ImpersonatedPlatform.WINDOWS to (true to false),
        ImpersonatedPlatform.ANDROID to (false to false),
    ).forEach { (platform, expected) ->
        val (isOffered, isKeyNamed) = expected
        runAppTest(platform = platform) {
            var picks = 0
            openSong()
            offerScreens(PROJECTOR)
            present(string(Res.string.audience_screen_new_window))
            tap(pill())
            val entry = hasText(string(Res.string.audience_bring_to_front)) and hasAnyAncestor(isPopup())
            assertEquals(isOffered, onAllNodes(entry).fetchSemanticsNodes().isNotEmpty(), platform.name)
            assertEquals(isKeyNamed, onAllNodes(hasText("⌘`", substring = true)).fetchSemanticsNodes().isNotEmpty(), platform.name)
            if (isOffered) {
                val collecting = CoroutineScope(Dispatchers.Unconfined).launch { audienceController.repeatedPicks.collect { picks++ } }
                tap(entry)
                waitUntil { picks == 1 }
                collecting.cancel()
            }
        }
    }

    @Test
    fun `the pill's menu offers no bringing forward of a screen that is filled`() = runAppTest(platform = ImpersonatedPlatform.MACOS) {
        openSong()
        offerScreens(PROJECTOR)
        present(PROJECTOR.name)
        tap(pill())
        onNode(hasText(string(Res.string.audience_stop)) and hasAnyAncestor(isPopup())).assertExists()
        onNode(hasText(string(Res.string.audience_bring_to_front)) and hasAnyAncestor(isPopup())).assertDoesNotExist()
    }

    @Test
    fun `with no screen connected the sheet says what to connect beside the window it offers`() = runAppTest {
        openSong()
        offerScreens()
        openPicker()
        onNode(hasText(string(Res.string.audience_screen_none))).assertExists()
        tap(hasText(string(Res.string.audience_screen_new_window)) and hasClickAction())
        waitUntil { audienceController.target.value == AudienceTarget.NewWindow }
    }

    @Test
    fun `with no screen connected each platform says what to do about it there`() = listOf(
        ImpersonatedPlatform.IOS to Res.string.audience_screen_none_hint_ios,
        ImpersonatedPlatform.MACOS to Res.string.audience_screen_none_hint_mac,
        ImpersonatedPlatform.WINDOWS to Res.string.audience_screen_none_hint,
        ImpersonatedPlatform.ANDROID to Res.string.audience_screen_none_hint_android,
    ).forEach { (platform, hint) ->
        runAppTest(platform = platform) {
            openSong()
            offerScreens()
            openPicker()
            onNode(hasText(string(hint))).assertExists()
        }
    }

    @Test
    fun `where the screens cannot be told the sheet says why until one is offered`() = runAppTest {
        openSong()
        offerScreens()
        openPicker()
        listOf(
            AudienceScreenListing.UNSUPPORTED_BY_BROWSER to Res.string.audience_screen_unlisted_browser,
            AudienceScreenListing.NOT_PERMITTED to Res.string.audience_screen_unlisted_permission,
            AudienceScreenListing.UNSUPPORTED_BY_SYSTEM to Res.string.audience_screen_unlisted_system,
        ).forEach { (listing, hint) ->
            audienceController.onTargetsChanged(targets = listOf(AudienceTarget.NewWindow), screenListing = listing)
            waitUntil { onAllNodes(hasText(string(hint))).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasText(string(Res.string.audience_screen_none))).assertDoesNotExist()
            audienceController.onTargetsChanged(targets = listOf(PROJECTOR, AudienceTarget.NewWindow), screenListing = listing)
            waitUntil { onAllNodes(hasText(string(hint))).fetchSemanticsNodes().isEmpty() }
        }
    }

    @Test
    fun `read only mode offers it and the switch takes it away`() {
        runAppTest(extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true))) {
            openSong()
            offerScreens(PROJECTOR)
            present(PROJECTOR.name)
            waitUntil { audienceController.frame.value != null }
        }
        runAppTest(extraPreferences = mapOf("isAudienceScreenEnabled" to JsonPrimitive(false))) {
            openSong()
            offerScreens(PROJECTOR)
            tap(hasContentDescription(string(Res.string.songs_actions)))
            onNode(hasText(string(Res.string.audience_screen)) and hasAnyAncestor(isPopup())).assertDoesNotExist()
        }
    }

    @Test
    fun `Settings has a switch and a page for it only where the platform can show one`() = runAppTest {
        openSettingsCategory(string(Res.string.settings_features))
        waitForIdle()
        onNode(hasText(string(Res.string.audience_screen))).assertDoesNotExist()
        offerScreens()
        onNode(hasText(string(Res.string.audience_screen))).assertExists()
        openSettingsCategory(string(Res.string.preferences_page_audience))
        onNode(hasText(string(Res.string.settings_audience_background))).assertExists()
    }

    @Test
    fun `a song with nothing to read on the page is its title and never the song before it`() = runAppTest(
        window = TestWindow.DESKTOP,
        extraPreferences = mapOf("isLyricsOnlyModeEnabled" to JsonPrimitive(true)),
        libraryFiles = mapOf(
            "songs/words.cho" to "{title: Words}\n{start_of_verse}\nSome words\n{end_of_verse}".encodeToByteArray(),
            "songs/riff.cho" to "{title: Riff}\n[Am]  [G]".encodeToByteArray(),
            "setlists/set.setlist.json" to """{"title": "Set", "songs": [{"file": "words.cho"}, {"file": "riff.cho"}]}""".encodeToByteArray(),
        ),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasText("Words") and hasClickAction())
        offerScreens(PROJECTOR)
        present(PROJECTOR.name)
        waitUntil { audienceController.frame.value?.title == "Words" }
        repeat(3) {
            onRoot().performKeyInput { pressKey(Key.PageDown) }
            waitForIdle()
        }
        waitUntil { audienceController.frame.value?.title == "Riff" }
        choose(entry = Res.string.settings)
        flipSwitch(Res.string.chords)
        waitUntil { audienceController.frame.value?.sections?.flatMap { it.lines }?.map { it.text } == listOf("Am   G") }
    }

    @Test
    fun `an intro of nothing but a grid is named over the first words whether or not the performer reads the chords`() = listOf(true, false).forEach { hasChords ->
        runAppTest(
            window = TestWindow.DESKTOP,
            extraPreferences = mapOf("isLyricsOnlyModeEnabled" to JsonPrimitive(!hasChords)),
            libraryFiles = mapOf(
                "songs/intro.cho" to "{title: With an intro}\n{start_of_intro}\n{start_of_grid}\n| A . | Bm . |\n{end_of_grid}\n{end_of_intro}\n\n{start_of_verse}\n[A]Some words\n{end_of_verse}".encodeToByteArray(),
            ),
        ) {
            tap(hasText("With an intro") and hasClickAction())
            offerScreens(PROJECTOR)
            present(PROJECTOR.name)
            waitUntil { audienceController.frame.value?.sections.orEmpty().any { it.lines.isNotEmpty() } }
            assertEquals(listOf("Intro", "Verse"), audienceController.frame.value?.sections?.map { it.heading })
        }
    }

    @Test
    fun `the systems of a tab longer than the page have their chords on the page they are on`() = runAppTest(
        window = TestWindow.PHONE,
        libraryFiles = mapOf(
            // The first system is wider than the phone, without which the tab would be one piece.
            "songs/riffs.cho" to TAB_CHORDS.joinToString("\n", prefix = "{title: Riffs}\n{start_of_tab}\n", postfix = "\n{end_of_tab}") { name ->
                "  $name\n" + listOf("e", "B", "G", "D", "A", "E").joinToString("\n") { "$it|-0---0---|" + if (name == TAB_CHORDS.first()) "-0---0---0---0---|".repeat(5) else "" }
            }.encodeToByteArray(),
        ),
    ) {
        tap(hasText("Riffs") and hasClickAction())
        offerScreens(PROJECTOR)
        present(PROJECTOR.name)
        choose(entry = Res.string.settings)
        flipSwitch(Res.string.chords)
        pressBack()
        waitUntil { audienceController.frame.value?.sections?.any { it.lines.isNotEmpty() } == true }
        fun page() = audienceController.frame.value?.sections.orEmpty().flatMap { it.lines }.map { line -> line.text.split(' ').first { it in TAB_CHORDS } }
        val pages = mutableListOf(page())
        while (TAB_CHORDS.last() !in pages.last()) {
            onRoot().performKeyInput { pressKey(Key.PageDown) }
            waitUntil { page() != pages.last() }
            pages += page()
        }
        assertTrue(pages.size > 1, pages.toString())
        assertEquals(TAB_CHORDS, pages.flatten())
    }

    @Test
    fun `a window resized turns the audience's page once at the most and never through the places in between`() =
        runAppTest(window = TestWindow.DESKTOP, songs = listOf("campfire_tests-the_long_road_north.cho")) {
            tap(hasText("The Long Road North") and hasClickAction())
            offerScreens(PROJECTOR)
            present(PROJECTOR.name)
            waitUntil { audienceController.frame.value != null }
            repeat(3) {
                onRoot().performKeyInput { pressKey(Key.PageDown) }
                waitForIdle()
            }
            mainClock.autoAdvance = false
            listOf(500.dp to 600.dp, 1200.dp to 700.dp, 700.dp to 400.dp).forEach { (width, height) ->
                resizeWindow(width, height)
                val shown = framesUntilSettled()
                assertTrue(shown.size <= 2, "The audience saw ${shown.size - 1} pages: $shown")
            }
        }

    @Test
    fun `a fling back through a song in one column turns the audience's page once at the most`() =
        runAppTest(window = TestWindow.DESKTOP, songs = listOf("campfire_tests-the_long_road_north.cho"), songLayout = SongLayout.CONTINUOUS) {
            tap(hasText("The Long Road North") and hasClickAction())
            offerScreens(PROJECTOR)
            present(PROJECTOR.name)
            waitUntil { audienceController.frame.value != null }
            mainClock.autoAdvance = false
            repeat(6) {
                onRoot().performKeyInput { pressKey(Key.PageDown) }
                framesUntilSettled()
            }
            onRoot().performTouchInput { swipe(start = Offset(centerX, height * 0.3f), end = Offset(centerX, height * 0.75f), durationMillis = 200) }
            val shown = framesUntilSettled()
            assertTrue(shown.size <= 2, "The audience saw ${shown.size - 1} pages: $shown")
        }

    @Test
    fun `a column flicked in is on the audience's screen before it has come to rest`() =
        runAppTest(window = TestWindow.DESKTOP, songs = listOf("campfire_tests-the_long_road_north.cho"), pageTurn = PageTurn.COLUMN) {
            tap(hasText("The Long Road North") and hasClickAction())
            offerScreens(PROJECTOR)
            present(PROJECTOR.name)
            waitUntil { audienceController.frame.value != null }
            val first = audienceController.frame.value
            mainClock.autoAdvance = false
            onRoot().performTouchInput { swipe(start = Offset(width * 0.7f, centerY), end = Offset(width * 0.4f, centerY), durationMillis = 80) }
            val shown = List(FRAMES_TO_SETTLE) {
                mainClock.advanceTimeByFrame()
                Thread.sleep(2)
                audienceController.frame.value to columnScroll()
            }
            assertNotEquals(first, shown.last().first, "The audience's page did not turn.")
            assertTrue(shown.any { (frame, scroll) -> frame != first && scroll != shown.last().second }, "The audience's page waited for the column to come to rest.")
        }

    /** How far the song turned by column is scrolled. */
    private fun AppTestScope.columnScroll() = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)).fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.HorizontalScrollAxisRange].value() }

    /** The page shown now and every other one there is until the performer's page has settled, the clock driven by hand. */
    private fun AppTestScope.framesUntilSettled(): List<AudienceFrame?> {
        val shown = mutableListOf(audienceController.frame.value)
        repeat(FRAMES_TO_SETTLE) {
            mainClock.advanceTimeByFrame()
            // The page is made on another thread, on the time of the real clock.
            Thread.sleep(2)
            audienceController.frame.value.let { if (it != shown.last()) shown += it }
        }
        return shown
    }

    private val AppTestScope.audienceController get() = viewModel.audienceController

    private fun AppTestScope.offerScreens(vararg screens: AudienceTarget.Screen) {
        waitForIdle()
        runOnIdle { audienceController.onTargetsChanged(screens.toList() + AudienceTarget.NewWindow) }
        waitForIdle()
    }

    private fun AppTestScope.openPicker() {
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.audience_screen)) and hasAnyAncestor(isPopup()))
        waitForIdle()
    }

    private fun AppTestScope.present(name: String) {
        openPicker()
        tap(hasText(name) and hasClickAction())
        waitForIdle()
    }

    private fun AppTestScope.tabTo(matcher: SemanticsMatcher) = pressUntilFocused(Key.Tab, matcher)

    private fun AppTestScope.arrowTo(matcher: SemanticsMatcher) = pressUntilFocused(Key.DirectionDown, matcher)

    private fun AppTestScope.pressUntilFocused(key: Key, matcher: SemanticsMatcher) {
        waitForIdle()
        repeat(MOST_STOPS) {
            if (onAllNodes(matcher and isFocused()).fetchSemanticsNodes().isNotEmpty()) return
            onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
            waitForIdle()
        }
        error("The keyboard never reached ${matcher.description}")
    }

    private fun AppTestScope.pressEnter() {
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
    }

    private fun AppTestScope.pill(state: StringResource? = null) =
        hasContentDescription(string(Res.string.audience_screen) + state?.let { ": ${string(it)}" }.orEmpty())

    private fun AppTestScope.choose(entry: StringResource, state: StringResource? = null) {
        tap(pill(state))
        tap(hasText(string(entry)) and hasAnyAncestor(isPopup()))
        waitForIdle()
    }

    private companion object {
        val PROJECTOR = AudienceTarget.Screen(id = "1", name = "Projector", size = 1920 to 1080)

        /** More than the song has in a window of the test's size. */
        const val MOST_PAGES = 12
        const val FRAMES_TO_SETTLE = 200

        /** More than the screen has controls. */
        const val MOST_STOPS = 60

        val TAB_CHORDS = listOf("", "m", "7").flatMap { kind -> "CDEFGA".map { "$it$kind" } }
    }
}
