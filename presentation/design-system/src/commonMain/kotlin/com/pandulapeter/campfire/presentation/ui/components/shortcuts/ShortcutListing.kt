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

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.presentation.ui.platform.AppBuild

/**
 * The shortcuts listed under one [scope]: by the shortcuts sheet, and by the system's own lists (Android's Meta + /,
 * iOS's Command-hold overlay).
 *
 * @param isCommandScrollListed Whether the group ends in Ctrl / Cmd + the scroll wheel, which zooms a song's text and
 *   the print preview's page: no key, so not in the table, and listed only by the sheet.
 */
@Immutable
data class ShortcutGroup(
    val scope: ShortcutScope,
    val rows: List<ShortcutRow>,
    val isCommandScrollListed: Boolean,
)

/** The keys that do one thing, [shortcuts], the first one leading ([rowLeadIn]) and naming the row ([descriptionIn]). */
@Immutable
data class ShortcutRow(val shortcuts: List<KeyShortcut>) {
    val lead get() = shortcuts.first()
}

/**
 * What the features switched on leave of the table, since the sheet lists only keys that do something: no song's keys
 * with the songs off, no click's with the metronome off, no tuner's with the Tuner feature off ([isTunerEnabled]; a song
 * shows a way to it otherwise, in the dock, the app bar, or the menu), no blackout and no way to its window with the audience screen off, no Backing screen's with the Backing tracks off
 * ([areBackingTracksEnabled]), nothing that changes the library, a song's transposition, or
 * the selection in read only mode, which hides their controls, and no Space unless a song is read in one scrolling
 * column ([SongStep.NUDGE]), the only layout auto-scroll plays in, or the song has a backing it plays ([hasSongBacking]).
 *
 * @param songStep What the song's step keys move it by, which their row of the table says.
 * @param hasSongBacking Whether Space has a backing to play on a song: the Backing tracks on and the song read having a
 *   grid that plays (any song's, where none is read), so a song with none is not said to play one.
 */
@Immutable
data class ShortcutFeatures(
    val areSongsEnabled: Boolean,
    val isMetronomeEnabled: Boolean,
    val isTunerEnabled: Boolean,
    val isAudienceScreenEnabled: Boolean,
    val areBackingTracksEnabled: Boolean,
    val isReadOnly: Boolean,
    val songStep: SongStep,
    val hasSongBacking: Boolean,
)

/**
 * Every shortcut that works on [build] with [features], grouped by [KeyShortcut.scopes] in their order and within a
 * group in the table's, the halves of a pair in one row ([rowLeadIn]); one heard in several places is in each group. Ctrl / Cmd + Y is Windows' and Linux's redo, so on an
 * Apple keyboard ([isApple]) it is not listed, though it works there too.
 */
fun shortcutGroups(
    build: AppBuild,
    features: ShortcutFeatures,
    isApple: Boolean,
): List<ShortcutGroup> {
    val listed = KeyShortcut.entries.filter { shortcut ->
        shortcut.platforms.includes(build) &&
            !(!features.isTunerEnabled && shortcut == KeyShortcut.TUNER) &&
            !(!features.isAudienceScreenEnabled && shortcut in AUDIENCE_SCREEN_ONLY) &&
            !(isApple && shortcut == KeyShortcut.REDO_ALTERNATE)
    }
    return ShortcutScope.entries.filter { features.lists(it) }.mapNotNull { scope ->
        val rows = listed.filter { scope in it.scopes && !(features.isReadOnly && it.isHiddenInReadOnly(scope)) }
            // A song read in pages with no backing has nothing for Space to play.
            .filter { !(it == KeyShortcut.PLAY && scope == ShortcutScope.SONG && features.songStep != SongStep.NUDGE && !features.hasSongBacking) }
            .groupBy { it.rowLeadIn(scope) }
            .map { (_, shortcuts) -> ShortcutRow(shortcuts) }
        val isCommandScrollListed = (scope == ShortcutScope.SONG || scope == ShortcutScope.PRINT_PREVIEW) && rows.isNotEmpty()
        if (rows.isEmpty()) null else ShortcutGroup(scope = scope, rows = rows, isCommandScrollListed = isCommandScrollListed)
    }
}

/**
 * The shortcut whose row [this] is listed in under [scope]: Space's for the metronome's key on the Backing screen, where
 * both play the backing, and [rowLead] elsewhere.
 */
fun KeyShortcut.rowLeadIn(scope: ShortcutScope): KeyShortcut =
    if (this == KeyShortcut.METRONOME && scope == ShortcutScope.BACKING) KeyShortcut.PLAY else rowLead

/**
 * The shortcut whose row [this] is listed in wherever it is heard: the first of the keys that do one thing (a pair's halves, a song's and the
 * print preview's arrows beside their Page Up and Page Down), itself otherwise.
 */
val KeyShortcut.rowLead: KeyShortcut
    get() = when (this) {
        KeyShortcut.SHORTCUTS_QUESTION_MARK -> KeyShortcut.SHORTCUTS
        KeyShortcut.ZOOM_OUT -> KeyShortcut.ZOOM_IN
        KeyShortcut.REDO_ALTERNATE -> KeyShortcut.REDO
        KeyShortcut.FIND_PREVIOUS -> KeyShortcut.FIND_NEXT
        KeyShortcut.FIND_PREVIOUS_FROM_QUERY -> KeyShortcut.FIND_NEXT_FROM_QUERY
        KeyShortcut.TRANSPOSE_DOWN -> KeyShortcut.TRANSPOSE_UP
        KeyShortcut.MOVE_LINE_DOWN -> KeyShortcut.MOVE_LINE_UP
        KeyShortcut.SONG_DOWN,
        KeyShortcut.SONG_LEFT,
        KeyShortcut.SONG_RIGHT,
        KeyShortcut.SONG_PAGE_UP,
        KeyShortcut.SONG_PAGE_DOWN -> KeyShortcut.SONG_UP
        KeyShortcut.SONG_SWITCH_DOWN, KeyShortcut.SONG_SWITCH_LEFT, KeyShortcut.SONG_SWITCH_RIGHT -> KeyShortcut.SONG_SWITCH_UP
        KeyShortcut.PREVIEW_PAGE_DOWN -> KeyShortcut.PREVIEW_PAGE_UP
        KeyShortcut.PREVIEW_END -> KeyShortcut.PREVIEW_HOME
        KeyShortcut.PREVIEW_LEFT, KeyShortcut.PREVIEW_RIGHT -> KeyShortcut.PREVIEW_PAGE_UP
        KeyShortcut.ONBOARDING_RIGHT -> KeyShortcut.ONBOARDING_LEFT
        else -> this
    }

private fun ShortcutFeatures.lists(scope: ShortcutScope) = when (scope) {
    ShortcutScope.APP, ShortcutScope.MAIN_SCREENS, ShortcutScope.ONBOARDING -> true
    ShortcutScope.LISTS, ShortcutScope.SONG, ShortcutScope.PRINT_PREVIEW -> areSongsEnabled
    ShortcutScope.METRONOME -> isMetronomeEnabled
    ShortcutScope.BACKING -> areBackingTracksEnabled
    ShortcutScope.EDITOR -> areSongsEnabled && !isReadOnly
}

/**
 * Whether read only mode takes away what this does in [scope]: a setlist's Share or export goes, a song's stays, and the
 * Backing screen's draft can neither be changed nor saved.
 */
private fun KeyShortcut.isHiddenInReadOnly(scope: ShortcutScope) = this in READ_ONLY_HIDDEN ||
    (this == KeyShortcut.SAVE && scope == ShortcutScope.LISTS) ||
    (this in BACKING_READ_ONLY_HIDDEN && scope == ShortcutScope.BACKING)

private val BACKING_READ_ONLY_HIDDEN = setOf(KeyShortcut.SAVE, KeyShortcut.SAVE_AS_NEW, KeyShortcut.UNDO, KeyShortcut.REDO, KeyShortcut.REDO_ALTERNATE)

/** What only an audience screen gives something to do. */
private val AUDIENCE_SCREEN_ONLY = setOf(KeyShortcut.BLACKOUT, KeyShortcut.AUDIENCE_WINDOW)

/**
 * What read only mode takes away the way into, outside the editor, whose whole group goes with it: the library's
 * changes, a song's transposition (its playing controls), and the selection (started from a song's menu).
 */
private val READ_ONLY_HIDDEN = setOf(
    KeyShortcut.EDIT,
    KeyShortcut.NEW,
    KeyShortcut.PASTE,
    KeyShortcut.TRANSPOSE_UP,
    KeyShortcut.TRANSPOSE_DOWN,
    KeyShortcut.SELECT_ALL,
)
