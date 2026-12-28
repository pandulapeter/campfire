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

import androidx.compose.ui.input.key.Key
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class AppShortcutsTest {

    @Test
    fun `Ctrl or Cmd and F opens the search never with Alt and F alone the fullscreen mode`() {
        assertEquals(AppShortcut.OpenSearch, shortcut(Key.F, isCtrlOrMeta = true))
        assertEquals(AppShortcut.OpenSearch, shortcut(Key.F, isCtrlOrMeta = true, isShift = true))
        assertNull(shortcut(Key.F, isCtrlOrMeta = true, isAlt = true))
        assertEquals(AppShortcut.ToggleFullscreen, shortcut(Key.F))
        assertNull(shortcut(Key.F, isAlt = true))
    }

    @Test
    fun `Ctrl or Cmd and plus - minus or zero zoom the song text never with Alt or alone`() {
        listOf(Key.Equals, Key.Plus, Key.NumPadAdd).forEach { key -> assertEquals(AppShortcut.ZoomSongText(1), shortcut(key, isCtrlOrMeta = true)) }
        // The plus of a US layout is Shift and equals.
        assertEquals(AppShortcut.ZoomSongText(1), shortcut(Key.Equals, isCtrlOrMeta = true, isShift = true))
        assertEquals(AppShortcut.ZoomSongText(-1), shortcut(Key.Minus, isCtrlOrMeta = true))
        assertEquals(AppShortcut.ZoomSongText(null), shortcut(Key.Zero, isCtrlOrMeta = true))
        listOf(Key.Equals, Key.Minus, Key.Zero).forEach { key ->
            assertNull(shortcut(key, isCtrlOrMeta = true, isAlt = true))
            assertNull(shortcut(key))
        }
    }

    @Test
    fun `M toggles the metronome only without Ctrl and Cmd or Alt and Space is no app-wide shortcut`() {
        assertEquals(AppShortcut.ToggleMetronome, shortcut(Key.M))
        assertNull(shortcut(Key.M, isCtrlOrMeta = true))
        assertNull(shortcut(Key.M, isAlt = true))
        assertNull(shortcut(Key.Spacebar))
    }

    @Test
    fun `Ctrl or Cmd and V pastes a song and the shortcuts of the screens are none of the app’s`() {
        assertEquals(AppShortcut.PasteSong, shortcut(Key.V, isCtrlOrMeta = true))
        listOf(Key.E, Key.R, Key.B).forEach { key -> assertNull(shortcut(key, isCtrlOrMeta = true)) }
        assertNull(shortcut(Key.DirectionUp, isCtrlOrMeta = true, isShift = true))
        assertNull(shortcut(Key.F3))
    }

    @Test
    fun `Ctrl or Cmd and Z undoes the Backing screen’s draft and with Shift or Y redoes it`() {
        assertEquals(AppShortcut.UndoBacking, shortcut(Key.Z, isCtrlOrMeta = true))
        assertEquals(AppShortcut.RedoBacking(KeyShortcut.REDO), shortcut(Key.Z, isCtrlOrMeta = true, isShift = true))
        assertEquals(AppShortcut.RedoBacking(KeyShortcut.REDO_ALTERNATE), shortcut(Key.Y, isCtrlOrMeta = true))
        assertNull(shortcut(Key.Z))
    }

    @Test
    fun `T taps the tempo like M and Ctrl or Cmd with N and A or S are the list screens’ New and Select all and Share or export`() {
        assertEquals(AppShortcut.TapTempo, shortcut(Key.T))
        assertNull(shortcut(Key.T, isCtrlOrMeta = true))
        // The browser keeps Ctrl or Cmd and N for a new window, so the web has no New key.
        assertEquals(AppShortcut.NewItem.takeIf { KeyShortcut.NEW.isAvailable }, shortcut(Key.N, isCtrlOrMeta = true))
        assertNull(shortcut(Key.N, isCtrlOrMeta = true, isShift = true))
        assertEquals(AppShortcut.SelectAllSongs, shortcut(Key.A, isCtrlOrMeta = true))
        assertNull(shortcut(Key.A, isCtrlOrMeta = true, isShift = true))
        assertEquals(AppShortcut.Save, shortcut(Key.S, isCtrlOrMeta = true))
    }

    @Test
    fun `Ctrl or Cmd with Shift and S is Save as new and never Save`() {
        // The browsers keep Ctrl or Cmd with Shift and S (Edge's web capture, Firefox's screenshot), so the web has none.
        assertEquals(AppShortcut.SaveBackingAsNew.takeIf { KeyShortcut.SAVE_AS_NEW.isAvailable }, shortcut(Key.S, isCtrlOrMeta = true, isShift = true))
        assertNull(shortcut(Key.S, isShift = true))
    }

    @Test
    fun `Ctrl or Cmd and a digit from 1 to 8 select a main screen - from either row of digits - where the system leaves them to the app`() {
        // A phone's or a tablet's system keeps these keys (ShortcutPlatforms.DESKTOP_AND_WEB), and the tests run on iOS too.
        val isAvailable = KeyShortcut.SCREEN_1.isAvailable
        assertEquals(AppShortcut.SelectScreen(KeyShortcut.SCREEN_1).takeIf { isAvailable }, shortcut(Key.One, isCtrlOrMeta = true))
        assertEquals(AppShortcut.SelectScreen(KeyShortcut.SCREEN_8).takeIf { isAvailable }, shortcut(Key.NumPad8, isCtrlOrMeta = true))
        assertNull(shortcut(Key.Comma, isCtrlOrMeta = true))
        assertNull(shortcut(Key.Nine, isCtrlOrMeta = true))
        assertNull(shortcut(Key.One))
    }

    @Test
    fun `Ctrl or Cmd and slash and a question mark and open the shortcuts sheet while a screen’s own keys are no app-wide shortcut`() {
        assertEquals(AppShortcut.ShowKeyboardShortcuts(KeyShortcut.SHORTCUTS), shortcut(Key.Slash, isCtrlOrMeta = true))
        assertEquals(AppShortcut.ShowKeyboardShortcuts(KeyShortcut.SHORTCUTS_QUESTION_MARK), shortcut(Key.Slash, isShift = true))
        assertNull(shortcut(Key.Slash))
        assertNull(shortcut(Key.PageDown))
        assertNull(shortcut(Key.DirectionLeft))
        assertNull(shortcut(Key.Escape))
    }

    private fun shortcut(key: Key, isCtrlOrMeta: Boolean = false, isShift: Boolean = false, isAlt: Boolean = false) =
        appShortcutOf(key, isCtrlOrMeta = isCtrlOrMeta, isShift = isShift, isAlt = isAlt)

    @Test
    fun `no two shortcuts heard in one place share their keys - Shift telling apart only the ones that look at it`() {
        KeyShortcut.entries.forEach { first ->
            KeyShortcut.entries.filter { second ->
                second.ordinal > first.ordinal &&
                    (second.scopes.any { it in first.scopes } || appShortcutOf(first) != null || appShortcutOf(second) != null)
            }.forEach { second ->
                val sharedKeys = (first.chord.alternates + first.chord.key).intersect(second.chord.alternates + second.chord.key)
                val isShiftShared = listOf(true, false).any { isShift ->
                    sharedKeys.any { key ->
                        first.chord.matches(key, isCtrlOrMeta = first.chord.isCommand, isShift = isShift, isAlt = false) &&
                            second.chord.matches(key, isCtrlOrMeta = first.chord.isCommand, isShift = isShift, isAlt = false)
                    }
                }
                assertFalse(isShiftShared, "${first.name} and ${second.name}")
            }
        }
    }
}
