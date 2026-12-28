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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import com.pandulapeter.campfire.presentation.ui.platform.appBuild

/**
 * Every keyboard shortcut of the app, each declared once: the handlers match keys against this table, and the hints
 * (tooltips, menu entries) are written from it, so that a hint cannot name keys that do not work. Where a shortcut
 * works is its handler's business (a screen, a sheet, the app's root); one entry may serve several screens that mean
 * the same by it, as [FIND] does the list screens' search and the editor's. On which platforms it works is the
 * table's ([platforms]): elsewhere it matches no key and shows no hint. Where it is listed in the shortcuts sheet is
 * [scope], so that a new entry cannot be left out of it, and [alsoIn] for one heard in several of those places, listed
 * in each with what it does there; keys that mean something else on another screen (Page Down turning a print
 * preview's page, stepping through a song) are an entry each.
 */
enum class KeyShortcut(
    val chord: KeyChord,
    val scope: ShortcutScope,
    val platforms: ShortcutPlatforms = ShortcutPlatforms.EVERYWHERE,
    val alsoIn: Set<ShortcutScope> = emptySet(),
) {
    /** Opens the shortcuts sheet from anywhere, a field being typed in included. */
    SHORTCUTS(KeyChord.command(Key.Slash, "/", alternates = setOf(Key.NumPadDivide)), ShortcutScope.APP),

    /** The same outside a field, where `?` is no character typed: Shift + slash, as on a US layout. */
    SHORTCUTS_QUESTION_MARK(KeyChord.plain(Key.Slash, "?", shift = KeyChord.Shift.IN_LABEL), ShortcutScope.APP),

    /** The window's Escape, which goes back or closes what is open; a phone's or a tablet's own back is the system's. */
    BACK(KeyChord.plain(Key.Escape, label = null), ShortcutScope.APP, ShortcutPlatforms.DESKTOP_AND_WEB),

    /**
     * Opens the dropdown a right click opens on what has the focus (`onContextClick`), the keyboard's way to it on every
     * platform with one. The context menu key is not offered: it arrives as no `Key` constant on the desktop or the web.
     */
    CONTEXT_MENU(KeyChord.plain(Key.F10, "F10", shift = KeyChord.Shift.REQUIRED), ShortcutScope.APP, ShortcutPlatforms.DESKTOP_AND_WEB),

    /** The search of the main screen on top, where it has one, and the editor's. */
    FIND(KeyChord.command(Key.F, "F"), ShortcutScope.MAIN_SCREENS, alsoIn = setOf(ShortcutScope.EDITOR)),
    REPLACE(KeyChord.command(Key.R, "R"), ShortcutScope.EDITOR),

    /** Saves a sheet or the editor; on song details and a setlist, Share or export. Without Shift, which is [SAVE_AS_NEW]. */
    SAVE(
        KeyChord.command(Key.S, "S", shift = KeyChord.Shift.ABSENT),
        ShortcutScope.APP,
        alsoIn = setOf(ShortcutScope.LISTS, ShortcutScope.SONG, ShortcutScope.EDITOR, ShortcutScope.BACKING),
    ),

    /**
     * The Backing screen's Save as new…, the key desktop programs save a copy by. Not on the web, where Edge's web capture
     * and Firefox's screenshot take it before the page hears it.
     */
    SAVE_AS_NEW(KeyChord.command(Key.S, "S", shift = KeyChord.Shift.REQUIRED), ShortcutScope.BACKING, ShortcutPlatforms.NOT_WEB),
    EDIT(KeyChord.command(Key.E, "E"), ShortcutScope.SONG),
    PASTE(KeyChord.command(Key.V, "V"), ShortcutScope.LISTS),
    ZOOM_IN(KeyChord.command(Key.Equals, "+", alternates = setOf(Key.Plus, Key.NumPadAdd)), ShortcutScope.SONG),
    ZOOM_OUT(KeyChord.command(Key.Minus, "-", alternates = setOf(Key.NumPadSubtract)), ShortcutScope.SONG),
    ZOOM_RESET(KeyChord.command(Key.Zero, "0", alternates = setOf(Key.NumPad0)), ShortcutScope.SONG),
    BOLD(KeyChord.command(Key.B, "B", shift = KeyChord.Shift.ABSENT), ShortcutScope.EDITOR),
    ITALIC(KeyChord.command(Key.I, "I", shift = KeyChord.Shift.ABSENT), ShortcutScope.EDITOR),
    UNDERLINE(KeyChord.command(Key.U, "U", shift = KeyChord.Shift.ABSENT), ShortcutScope.EDITOR),

    /**
     * The editor's Image button, the key many text editors insert a picture by. Not on the web, where Chrome, Edge, and
     * Firefox open their developer tools on it before the page hears it; Italic leaves Shift out for the same reason.
     */
    INSERT_IMAGE(KeyChord.command(Key.I, "I", shift = KeyChord.Shift.REQUIRED), ShortcutScope.EDITOR, ShortcutPlatforms.NOT_WEB),

    /**
     * Adds a chord at the caret of the line typed into on the editor's Visual pane, as its Chord button does: K, the key
     * text editors add a link by, being the one the editor's letters leave free.
     */
    ADD_CHORD(KeyChord.command(Key.K, "K", shift = KeyChord.Shift.ABSENT), ShortcutScope.EDITOR),

    /**
     * Moves the line typed into on the editor's Visual pane up or down, into the part beside it at its part's edge: the
     * keys code editors move a line by where Alt, which no chord takes ([KeyChord]), is not used.
     */
    MOVE_LINE_UP(KeyChord.command(Key.DirectionUp, "↑", shift = KeyChord.Shift.REQUIRED), ShortcutScope.EDITOR),
    MOVE_LINE_DOWN(KeyChord.command(Key.DirectionDown, "↓", shift = KeyChord.Shift.REQUIRED), ShortcutScope.EDITOR),

    /**
     * Cuts the part of the line typed into on the Visual pane before that line, the rest a section of the part's own
     * kind, as its New section from here does with the kind picked: Enter, which splits the line, held with Ctrl / Cmd.
     */
    NEW_SECTION_HERE(KeyChord.command(Key.Enter, label = null, shift = KeyChord.Shift.ABSENT, alternates = setOf(Key.NumPadEnter)), ShortcutScope.EDITOR),

    /** The New song and New setlist entries of the list screens' New menu. */
    NEW(KeyChord.command(Key.N, "N", shift = KeyChord.Shift.ABSENT), ShortcutScope.LISTS, ShortcutPlatforms.NOT_WEB),

    /** Select all of the songs screen's selection mode; without Shift, which is Chrome's tab search. */
    SELECT_ALL(KeyChord.command(Key.A, "A", shift = KeyChord.Shift.ABSENT), ShortcutScope.LISTS),
    /**
     * The editor's undo, and on the Backing screen the draft's. On a song being drawn on it takes the last stroke back, which
     * the button there says rather than the song's list, whose keys all work while it is read.
     */
    UNDO(KeyChord.command(Key.Z, "Z", shift = KeyChord.Shift.ABSENT), ShortcutScope.EDITOR, alsoIn = setOf(ShortcutScope.BACKING)),
    REDO(KeyChord.command(Key.Z, "Z", shift = KeyChord.Shift.REQUIRED), ShortcutScope.EDITOR, alsoIn = setOf(ShortcutScope.BACKING)),

    /** Redo as Windows and Linux also press it, never named in a hint, since [REDO] is; the sheet lists it beside it. */
    REDO_ALTERNATE(KeyChord.command(Key.Y, "Y", shift = KeyChord.Shift.ABSENT), ShortcutScope.EDITOR, alsoIn = setOf(ShortcutScope.BACKING)),

    /** The editor search's next and previous match, from anywhere in its sheet. */
    FIND_NEXT(KeyChord.plain(Key.F3, "F3", shift = KeyChord.Shift.ABSENT), ShortcutScope.EDITOR),
    FIND_PREVIOUS(KeyChord.plain(Key.F3, "F3", shift = KeyChord.Shift.REQUIRED), ShortcutScope.EDITOR),

    /** The same from the search's query, where Enter is what a search field is finished with. */
    FIND_NEXT_FROM_QUERY(
        KeyChord.plain(Key.Enter, label = null, shift = KeyChord.Shift.ABSENT, alternates = setOf(Key.NumPadEnter)),
        ShortcutScope.EDITOR,
    ),
    FIND_PREVIOUS_FROM_QUERY(
        KeyChord.plain(Key.Enter, label = null, shift = KeyChord.Shift.REQUIRED, alternates = setOf(Key.NumPadEnter)),
        ShortcutScope.EDITOR,
    ),

    /** The transposition stepper of the song being read. With Shift, since Ctrl / Cmd + an arrow moves by words and lines. */
    TRANSPOSE_UP(KeyChord.command(Key.DirectionUp, "↑", shift = KeyChord.Shift.REQUIRED), ShortcutScope.SONG),
    TRANSPOSE_DOWN(KeyChord.command(Key.DirectionDown, "↓", shift = KeyChord.Shift.REQUIRED), ShortcutScope.SONG),

    /**
     * Pauses a song's backing while it plays and resumes one paused; else starts and stops a song scrolling by itself where
     * it is offered, and elsewhere plays the song's backing from its first bar (`spaceActionOf`). On the Backing screen it plays and stops
     * the backing whatever is focused, heard by the app's root before a focused button (`isBackingPlayedBySpace`).
     */
    PLAY(KeyChord.plain(Key.Spacebar, label = null), ShortcutScope.SONG, alsoIn = setOf(ShortcutScope.BACKING)),

    /**
     * The song's previous and next: its step buttons where it has them, a scroll elsewhere (`songKeyboardShortcuts`).
     * What a page turner pedal sends, so Left and Right step as Up and Down do, whichever arrows the pedal is set to;
     * Left goes on where the song reads from the right. Without Shift, which switches songs ([SONG_SWITCH_UP]).
     */
    SONG_UP(KeyChord.plain(Key.DirectionUp, "↑", shift = KeyChord.Shift.ABSENT), ShortcutScope.SONG),
    SONG_DOWN(KeyChord.plain(Key.DirectionDown, "↓", shift = KeyChord.Shift.ABSENT), ShortcutScope.SONG),
    SONG_LEFT(KeyChord.plain(Key.DirectionLeft, "←", shift = KeyChord.Shift.ABSENT), ShortcutScope.SONG),
    SONG_RIGHT(KeyChord.plain(Key.DirectionRight, "→", shift = KeyChord.Shift.ABSENT), ShortcutScope.SONG),

    /** The song's step buttons alone, which the other kind of pedal sends. */
    SONG_PAGE_UP(KeyChord.plain(Key.PageUp, label = null), ShortcutScope.SONG),
    SONG_PAGE_DOWN(KeyChord.plain(Key.PageDown, label = null), ShortcutScope.SONG),

    /** Back to the top of the song, as a long press on its previous step button goes. */
    SONG_HOME(KeyChord.plain(Key.MoveHome, label = null), ShortcutScope.SONG),

    /**
     * The previous and the next song of a setlist, as the pager bar's buttons go to them: Left and Right to the one lying
     * that way in the pager, which in a right-to-left layout is the next one for Left.
     */
    SONG_SWITCH_UP(KeyChord.plain(Key.DirectionUp, "↑", shift = KeyChord.Shift.REQUIRED), ShortcutScope.SONG),
    SONG_SWITCH_DOWN(KeyChord.plain(Key.DirectionDown, "↓", shift = KeyChord.Shift.REQUIRED), ShortcutScope.SONG),
    SONG_SWITCH_LEFT(KeyChord.plain(Key.DirectionLeft, "←", shift = KeyChord.Shift.REQUIRED), ShortcutScope.SONG),
    SONG_SWITCH_RIGHT(KeyChord.plain(Key.DirectionRight, "→", shift = KeyChord.Shift.REQUIRED), ShortcutScope.SONG),

    /**
     * Starts and stops the click, on a song and on the Metronome tab alike, and on the Backing screen the backing. Not
     * Space, which a focused button takes as its press, and a click on the tab leaves a beat, a chip or the navigation
     * rail focused.
     */
    METRONOME(KeyChord.plain(Key.M, "M"), ShortcutScope.METRONOME, alsoIn = setOf(ShortcutScope.BACKING)),

    /** Taps the tempo: the Metronome tab's Tap segment, and on a song wherever its dock's tempo chip is, which [METRONOME] starts. */
    TAP_TEMPO(KeyChord.plain(Key.T, "T"), ShortcutScope.METRONOME),

    /**
     * Opens the tuner sheet over a song wherever it shows a way to the tuner. U, as T is the tempo's and Ctrl / Cmd + T
     * the browser's new tab; without a modifier, as M and T are, so that it is pressed with the instrument in hand.
     */
    TUNER(KeyChord.plain(Key.U, "U"), ShortcutScope.SONG),

    /** Fills the screen with the song read, and leaves the mode again, as in video players. */
    FULLSCREEN(KeyChord.plain(Key.F, "F"), ShortcutScope.SONG),

    /** Blacks out the audience screen while there is one, and shows it again: B, as in presentation software. */
    BLACKOUT(KeyChord.plain(Key.B, "B"), ShortcutScope.SONG),

    /**
     * Switches between the app's window and the audience's, the key macOS switches any app's windows by: here to be named,
     * and matched by no handler of this table, since the system or the desktop app's window hears it first. Windows and
     * Linux list both windows on Alt + Tab.
     */
    AUDIENCE_WINDOW(KeyChord.command(Key.Grave, "`"), ShortcutScope.SONG, ShortcutPlatforms.MACOS),

    /** The print preview's pages: the previous and the next, the first and the last, and the one lying either way. */
    PREVIEW_PAGE_UP(KeyChord.plain(Key.PageUp, label = null), ShortcutScope.PRINT_PREVIEW),
    PREVIEW_PAGE_DOWN(KeyChord.plain(Key.PageDown, label = null), ShortcutScope.PRINT_PREVIEW),
    PREVIEW_HOME(KeyChord.plain(Key.MoveHome, label = null), ShortcutScope.PRINT_PREVIEW),
    PREVIEW_END(KeyChord.plain(Key.MoveEnd, label = null), ShortcutScope.PRINT_PREVIEW),
    PREVIEW_LEFT(KeyChord.plain(Key.DirectionLeft, "←"), ShortcutScope.PRINT_PREVIEW),
    PREVIEW_RIGHT(KeyChord.plain(Key.DirectionRight, "→"), ShortcutScope.PRINT_PREVIEW),

    /** The onboarding's pages: the one lying either way, as Back and Next go to them, but never out of it. */
    ONBOARDING_LEFT(KeyChord.plain(Key.DirectionLeft, "←"), ShortcutScope.ONBOARDING),
    ONBOARDING_RIGHT(KeyChord.plain(Key.DirectionRight, "→"), ShortcutScope.ONBOARDING),

    /** The main screens switched on, in the chrome's order, Settings included. */
    SCREEN_1(KeyChord.command(Key.One, "1", alternates = setOf(Key.NumPad1)), ShortcutScope.MAIN_SCREENS, ShortcutPlatforms.DESKTOP_AND_WEB),
    SCREEN_2(KeyChord.command(Key.Two, "2", alternates = setOf(Key.NumPad2)), ShortcutScope.MAIN_SCREENS, ShortcutPlatforms.DESKTOP_AND_WEB),
    SCREEN_3(KeyChord.command(Key.Three, "3", alternates = setOf(Key.NumPad3)), ShortcutScope.MAIN_SCREENS, ShortcutPlatforms.DESKTOP_AND_WEB),
    SCREEN_4(KeyChord.command(Key.Four, "4", alternates = setOf(Key.NumPad4)), ShortcutScope.MAIN_SCREENS, ShortcutPlatforms.DESKTOP_AND_WEB),
    SCREEN_5(KeyChord.command(Key.Five, "5", alternates = setOf(Key.NumPad5)), ShortcutScope.MAIN_SCREENS, ShortcutPlatforms.DESKTOP_AND_WEB),
    SCREEN_6(KeyChord.command(Key.Six, "6", alternates = setOf(Key.NumPad6)), ShortcutScope.MAIN_SCREENS, ShortcutPlatforms.DESKTOP_AND_WEB),
    SCREEN_7(KeyChord.command(Key.Seven, "7", alternates = setOf(Key.NumPad7)), ShortcutScope.MAIN_SCREENS, ShortcutPlatforms.DESKTOP_AND_WEB),
    SCREEN_8(KeyChord.command(Key.Eight, "8", alternates = setOf(Key.NumPad8)), ShortcutScope.MAIN_SCREENS, ShortcutPlatforms.DESKTOP_AND_WEB),
    ;

    /** Every group of the shortcuts sheet this is listed in, [scope] first. */
    val scopes get() = listOf(scope) + alsoIn

    /** Whether this works on the platform the app runs on. */
    val isAvailable get() = platforms.includes(appBuild)

    fun matches(event: KeyEvent) = isAvailable && chord.matches(event)

    companion object {
        /** [SCREEN_1] to [SCREEN_8], in order. */
        val screens get() = listOf(SCREEN_1, SCREEN_2, SCREEN_3, SCREEN_4, SCREEN_5, SCREEN_6, SCREEN_7, SCREEN_8)
    }
}
