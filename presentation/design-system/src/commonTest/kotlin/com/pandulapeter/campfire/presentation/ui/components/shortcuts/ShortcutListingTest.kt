/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.shortcuts

import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.shortcut_backing_play
import com.pandulapeter.campfire.presentation.resources.shortcut_backing_save_as_new
import com.pandulapeter.campfire.presentation.resources.shortcut_metronome
import com.pandulapeter.campfire.presentation.resources.shortcut_play
import com.pandulapeter.campfire.presentation.resources.shortcut_play_or_backing
import com.pandulapeter.campfire.presentation.ui.platform.AppBuild
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ShortcutListingTest {

    private val everything = ShortcutFeatures(
        areSongsEnabled = true,
        isMetronomeEnabled = true,
        isTunerEnabled = true,
        isAudienceScreenEnabled = true,
        areBackingTracksEnabled = true,
        isReadOnly = false,
        songStep = SongStep.NUDGE,
        hasSongBacking = true,
    )

    private fun listed(build: AppBuild, features: ShortcutFeatures = everything, isApple: Boolean = false) =
        shortcutGroups(build = build, features = features, isApple = isApple)

    @Test
    fun `a computer lists every shortcut of its own once in each of its groups - in the scopes’ order - each row led by a described one`() {
        val groups = listed(AppBuild.WINDOWS)
        assertEquals(ShortcutScope.entries, groups.map { it.scope })
        val shortcuts = groups.flatMap { group -> group.rows.flatMap { it.shortcuts } }
        assertEquals(KeyShortcut.entries.filter { it.platforms.includes(AppBuild.WINDOWS) }.flatMap { shortcut -> shortcut.scopes.map { shortcut } }.sorted(), shortcuts.sorted())
        groups.forEach { group ->
            group.rows.forEach { row ->
                assertNotNull(row.lead.descriptionIn(group.scope, everything), row.lead.name)
                row.shortcuts.forEach { assertTrue(group.scope in it.scopes, it.name) }
                row.shortcuts.drop(1).forEach { assertEquals(null, it.descriptionIn(group.scope, everything), it.name) }
            }
        }
    }

    @Test
    fun `Find and Save are listed wherever they are heard - saying what they do there`() {
        val groups = listed(AppBuild.WINDOWS)
        fun scopesOf(shortcut: KeyShortcut) = groups.filter { group -> group.rows.any { shortcut in it.shortcuts } }.map { it.scope }
        assertEquals(listOf(ShortcutScope.MAIN_SCREENS, ShortcutScope.EDITOR), scopesOf(KeyShortcut.FIND))
        assertEquals(listOf(ShortcutScope.APP, ShortcutScope.LISTS, ShortcutScope.SONG, ShortcutScope.BACKING, ShortcutScope.EDITOR), scopesOf(KeyShortcut.SAVE))
        assertEquals(5, ShortcutScope.entries.mapNotNull { KeyShortcut.SAVE.descriptionIn(it, everything) }.toSet().size)
        val readOnly = listed(AppBuild.WINDOWS, everything.copy(isReadOnly = true))
        assertTrue(readOnly.single { it.scope == ShortcutScope.SONG }.rows.any { KeyShortcut.SAVE in it.shortcuts })
        assertTrue(readOnly.filter { it.scope == ShortcutScope.LISTS }.none { group -> group.rows.any { KeyShortcut.SAVE in it.shortcuts } })
    }

    @Test
    fun `a pair is one row - Ctrl Y beside redo except on an Apple keyboard`() {
        val editor = listed(AppBuild.LINUX).single { it.scope == ShortcutScope.EDITOR }
        assertEquals(listOf(KeyShortcut.REDO, KeyShortcut.REDO_ALTERNATE), editor.rows.single { it.lead == KeyShortcut.REDO }.shortcuts)
        assertEquals(listOf(KeyShortcut.FIND_NEXT, KeyShortcut.FIND_PREVIOUS), editor.rows.single { it.lead == KeyShortcut.FIND_NEXT }.shortcuts)
        val appleEditor = listed(AppBuild.MACOS, isApple = true).single { it.scope == ShortcutScope.EDITOR }
        assertEquals(listOf(KeyShortcut.REDO), appleEditor.rows.single { it.lead == KeyShortcut.REDO }.shortcuts)
        val preview = listed(AppBuild.WINDOWS).single { it.scope == ShortcutScope.PRINT_PREVIEW }
        assertEquals(
            listOf(KeyShortcut.PREVIEW_PAGE_UP, KeyShortcut.PREVIEW_PAGE_DOWN, KeyShortcut.PREVIEW_LEFT, KeyShortcut.PREVIEW_RIGHT),
            preview.rows.first().shortcuts,
        )
    }

    @Test
    fun `Shift F10 is a row of its own under the app group on the desktop and the web only`() {
        listOf(AppBuild.WINDOWS, AppBuild.MACOS, AppBuild.LINUX, AppBuild.WEB).forEach { build ->
            val app = listed(build).single { it.scope == ShortcutScope.APP }
            assertEquals(listOf(KeyShortcut.CONTEXT_MENU), app.rows.single { KeyShortcut.CONTEXT_MENU in it.shortcuts }.shortcuts, build.name)
        }
        listOf(AppBuild.ANDROID, AppBuild.IOS).forEach { build ->
            assertTrue(listed(build).none { group -> group.rows.any { KeyShortcut.CONTEXT_MENU in it.shortcuts } }, build.name)
        }
    }

    @Test
    fun `a phone or a tablet lists no screen numbers and no Escape and the web no Ctrl N`() {
        listOf(AppBuild.ANDROID, AppBuild.IOS).forEach { build ->
            val shortcuts = listed(build).flatMap { group -> group.rows.flatMap { it.shortcuts } }
            assertTrue(shortcuts.none { it in KeyShortcut.screens || it == KeyShortcut.BACK }, build.name)
            assertTrue(KeyShortcut.SHORTCUTS in shortcuts && KeyShortcut.SONG_PAGE_DOWN in shortcuts && KeyShortcut.NEW in shortcuts, build.name)
        }
        assertFalse(KeyShortcut.NEW in listed(AppBuild.WEB).flatMap { group -> group.rows.flatMap { it.shortcuts } })
    }

    @Test
    fun `the scroll wheel is listed on a song and in the print preview everywhere`() {
        assertTrue(listed(AppBuild.ANDROID).single { it.scope == ShortcutScope.SONG }.isCommandScrollListed)
        assertTrue(listed(AppBuild.WEB).single { it.scope == ShortcutScope.PRINT_PREVIEW }.isCommandScrollListed)
        assertTrue(listed(AppBuild.MACOS).single { it.scope == ShortcutScope.PRINT_PREVIEW }.isCommandScrollListed)
    }

    @Test
    fun `a feature switched off takes its keys and read only mode every key whose control it hides`() {
        val withoutSongs = listed(AppBuild.WINDOWS, everything.copy(areSongsEnabled = false))
        assertEquals(listOf(ShortcutScope.APP, ShortcutScope.MAIN_SCREENS, ShortcutScope.METRONOME, ShortcutScope.BACKING, ShortcutScope.ONBOARDING), withoutSongs.map { it.scope })
        assertFalse(ShortcutScope.METRONOME in listed(AppBuild.WINDOWS, everything.copy(isMetronomeEnabled = false)).map { it.scope })
        val tunerOff = listed(AppBuild.WINDOWS, everything.copy(isTunerEnabled = false)).flatMap { group -> group.rows.flatMap { it.shortcuts } }
        assertFalse(KeyShortcut.TUNER in tunerOff)
        assertTrue(KeyShortcut.BLACKOUT in tunerOff)
        val audienceScreenOff = listed(AppBuild.WINDOWS, everything.copy(isAudienceScreenEnabled = false)).flatMap { group -> group.rows.flatMap { it.shortcuts } }
        assertFalse(KeyShortcut.BLACKOUT in audienceScreenOff)
        fun isAudienceWindowListed(build: AppBuild, features: ShortcutFeatures = everything) = listed(build, features).any { group -> group.rows.any { KeyShortcut.AUDIENCE_WINDOW in it.shortcuts } }
        assertEquals(listOf(AppBuild.MACOS), AppBuild.entries.filter { isAudienceWindowListed(it) })
        assertNotNull(KeyShortcut.AUDIENCE_WINDOW.descriptionIn(ShortcutScope.SONG, everything))
        assertFalse(isAudienceWindowListed(AppBuild.MACOS, everything.copy(isAudienceScreenEnabled = false)))
        assertTrue(KeyShortcut.TUNER in listed(AppBuild.WINDOWS).single { it.scope == ShortcutScope.SONG }.rows.flatMap { it.shortcuts })
        val readOnly = listed(AppBuild.WINDOWS, everything.copy(isReadOnly = true))
        assertFalse(ShortcutScope.EDITOR in readOnly.map { it.scope })
        val readOnlyShortcuts = readOnly.flatMap { group -> group.rows.flatMap { it.shortcuts } }
        val hidden = listOf(KeyShortcut.EDIT, KeyShortcut.NEW, KeyShortcut.PASTE, KeyShortcut.TRANSPOSE_UP, KeyShortcut.TRANSPOSE_DOWN, KeyShortcut.SELECT_ALL)
        assertTrue(readOnlyShortcuts.none { it in hidden })
        assertTrue(KeyShortcut.SONG_DOWN in readOnlyShortcuts)
        val backingShortcuts = readOnly.single { it.scope == ShortcutScope.BACKING }.rows.flatMap { it.shortcuts }
        assertTrue(KeyShortcut.PLAY in backingShortcuts)
        val locked = listOf(KeyShortcut.SAVE, KeyShortcut.SAVE_AS_NEW, KeyShortcut.UNDO, KeyShortcut.REDO, KeyShortcut.REDO_ALTERNATE)
        assertTrue(backingShortcuts.none { it in locked })
    }

    @Test
    fun `Space is listed in one scrolling column or with the backing tracks on - saying what it plays there`() {
        fun songShortcuts(features: ShortcutFeatures) = listed(AppBuild.WINDOWS, features).single { it.scope == ShortcutScope.SONG }.rows.flatMap { it.shortcuts }
        fun description(features: ShortcutFeatures) = KeyShortcut.PLAY.descriptionIn(ShortcutScope.SONG, features)
        val withoutBacking = everything.copy(areBackingTracksEnabled = false, hasSongBacking = false)
        assertTrue(KeyShortcut.PLAY in songShortcuts(withoutBacking))
        assertEquals(Res.string.shortcut_play, description(withoutBacking))
        val paged = withoutBacking.copy(songStep = SongStep.PAGE)
        assertFalse(KeyShortcut.PLAY in songShortcuts(paged))
        assertFalse(KeyShortcut.PLAY in systemShortcutGroups(build = AppBuild.ANDROID, features = paged, isApple = false).flatMap { it.second })
        assertTrue(KeyShortcut.PLAY in songShortcuts(everything))
        assertEquals(Res.string.shortcut_play_or_backing, description(everything))
        listOf(SongStep.PAGE, SongStep.COLUMN).forEach { step ->
            val pagedWithBacking = everything.copy(songStep = step, isReadOnly = true)
            assertTrue(KeyShortcut.PLAY in songShortcuts(pagedWithBacking), step.name)
            assertEquals(Res.string.shortcut_backing_play, description(pagedWithBacking), step.name)
        }
    }

    @Test
    fun `a song with no backing is not said to play one - with the Backing tracks on`() {
        fun songShortcuts(features: ShortcutFeatures) = listed(AppBuild.WINDOWS, features).single { it.scope == ShortcutScope.SONG }.rows.flatMap { it.shortcuts }
        val noGrid = everything.copy(hasSongBacking = false)
        assertEquals(Res.string.shortcut_play, KeyShortcut.PLAY.descriptionIn(ShortcutScope.SONG, noGrid))
        assertFalse(KeyShortcut.PLAY in songShortcuts(noGrid.copy(songStep = SongStep.PAGE)))
        assertTrue(ShortcutScope.BACKING in listed(AppBuild.WINDOWS, noGrid).map { it.scope }, "The Backing screen's keys went with the song's backing.")
    }

    @Test
    fun `the system lists name each chord apart - without the screen numbers or the scroll wheel`() {
        val android = systemShortcutGroups(build = AppBuild.ANDROID, features = everything, isApple = false)
        val song = android.single { it.first == ShortcutScope.SONG }.second
        assertTrue(KeyShortcut.SONG_UP in song && KeyShortcut.SONG_DOWN in song && KeyShortcut.TRANSPOSE_DOWN in song)
        assertTrue(android.single { it.first == ShortcutScope.APP }.second.containsAll(listOf(KeyShortcut.SHORTCUTS, KeyShortcut.SHORTCUTS_QUESTION_MARK)))
        val ios = systemShortcutGroups(build = AppBuild.IOS, features = everything, isApple = true).flatMap { it.second }
        assertFalse(KeyShortcut.REDO_ALTERNATE in ios)
        val desktop = systemShortcutGroups(build = AppBuild.WINDOWS, features = everything, isApple = false).flatMap { it.second }
        assertTrue(desktop.none { it in KeyShortcut.screens })
        assertTrue(KeyShortcut.BACK in desktop)
    }

    @Test
    fun `the four arrows of a song share one row with Page Up and Page Down and with Shift another`() {
        val rows = listed(AppBuild.WINDOWS).single { it.scope == ShortcutScope.SONG }.rows.map { it.shortcuts.toSet() }
        val steps = setOf(KeyShortcut.SONG_UP, KeyShortcut.SONG_DOWN, KeyShortcut.SONG_LEFT, KeyShortcut.SONG_RIGHT, KeyShortcut.SONG_PAGE_UP, KeyShortcut.SONG_PAGE_DOWN)
        assertTrue(steps in rows)
        assertTrue(setOf(KeyShortcut.SONG_SWITCH_UP, KeyShortcut.SONG_SWITCH_DOWN, KeyShortcut.SONG_SWITCH_LEFT, KeyShortcut.SONG_SWITCH_RIGHT) in rows)
    }

    @Test
    fun `a song’s step keys say what they move it by in each layout`() {
        val descriptions = SongStep.entries.map { KeyShortcut.SONG_UP.descriptionIn(ShortcutScope.SONG, everything.copy(songStep = it)) }
        assertEquals(SongStep.entries.size, descriptions.toSet().size)
    }

    @Test
    fun `the backing group lists M only with the backing tracks on`() {
        val backing = listed(AppBuild.WINDOWS).single { it.scope == ShortcutScope.BACKING }
        assertTrue(backing.rows.any { KeyShortcut.METRONOME in it.shortcuts })
        assertFalse(ShortcutScope.BACKING in listed(AppBuild.WINDOWS, everything.copy(areBackingTracksEnabled = false)).map { it.scope })
        val withoutMetronome = listed(AppBuild.WINDOWS, everything.copy(isMetronomeEnabled = false)).map { it.scope }
        assertFalse(ShortcutScope.METRONOME in withoutMetronome)
        assertTrue(ShortcutScope.BACKING in withoutMetronome)
    }

    @Test
    fun `M says what it does in the backing group and in the metronome group`() {
        assertEquals(Res.string.shortcut_backing_play, KeyShortcut.METRONOME.rowLeadIn(ShortcutScope.BACKING).descriptionIn(ShortcutScope.BACKING, everything))
        assertEquals(Res.string.shortcut_metronome, KeyShortcut.METRONOME.descriptionIn(ShortcutScope.METRONOME, everything))
    }

    @Test
    fun `the backing group lists Undo and Redo only with the backing tracks on`() {
        val backing = listed(AppBuild.WINDOWS).single { it.scope == ShortcutScope.BACKING }
        val listed = backing.rows.flatMap { it.shortcuts }
        assertTrue(listOf(KeyShortcut.UNDO, KeyShortcut.REDO, KeyShortcut.REDO_ALTERNATE).all { it in listed })
        assertFalse(ShortcutScope.BACKING in listed(AppBuild.WINDOWS, everything.copy(areBackingTracksEnabled = false)).map { it.scope })
    }

    @Test
    fun `the backing group lists Save as new beside Save but not on the web`() {
        val backing = listed(AppBuild.WINDOWS).single { it.scope == ShortcutScope.BACKING }.rows.flatMap { it.shortcuts }
        assertTrue(KeyShortcut.SAVE in backing && KeyShortcut.SAVE_AS_NEW in backing)
        val web = listed(AppBuild.WEB).single { it.scope == ShortcutScope.BACKING }.rows.flatMap { it.shortcuts }
        assertFalse(KeyShortcut.SAVE_AS_NEW in web)
        assertEquals(Res.string.shortcut_backing_save_as_new, KeyShortcut.SAVE_AS_NEW.descriptionIn(ShortcutScope.BACKING, everything))
    }

    @Test
    fun `Space and M share one row on the Backing screen where both play it and nowhere else`() {
        val groups = listed(AppBuild.WINDOWS).associate { group -> group.scope to group.rows.map { it.shortcuts } }
        assertTrue(listOf(KeyShortcut.PLAY, KeyShortcut.METRONOME) in groups.getValue(ShortcutScope.BACKING))
        assertTrue(listOf(KeyShortcut.METRONOME) in groups.getValue(ShortcutScope.METRONOME))
        assertTrue(listOf(KeyShortcut.PLAY) in groups.getValue(ShortcutScope.SONG))
    }
}
