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
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.navigation.screenOf
import com.pandulapeter.campfire.presentation.ui.platform.ClipboardTextReader

/** What an app-wide shortcut asks of the view model, see [appShortcutOf]. */
internal sealed interface AppShortcut {

    /** The shortcut of the table this is. */
    val keyShortcut: KeyShortcut

    /** Ctrl / Cmd + F, see `ScreenSearches.openCurrentSearch`. */
    data object OpenSearch : AppShortcut {
        override val keyShortcut = KeyShortcut.FIND
    }

    /** Ctrl / Cmd + plus, minus or zero, see `FontScaleController.zoomSongText`; null [steps] resets. */
    data class ZoomSongText(val steps: Int?) : AppShortcut {
        override val keyShortcut = when {
            steps == null -> KeyShortcut.ZOOM_RESET
            steps > 0 -> KeyShortcut.ZOOM_IN
            else -> KeyShortcut.ZOOM_OUT
        }
    }

    /** M, see `MetronomeController.toggleMetronomeByKey`. */
    data object ToggleMetronome : AppShortcut {
        override val keyShortcut = KeyShortcut.METRONOME
    }

    /** T on the Metronome tab, see `MetronomeController.tapTempoByKey`; song details hears its own. */
    data object TapTempo : AppShortcut {
        override val keyShortcut = KeyShortcut.TAP_TEMPO
    }

    /** Ctrl / Cmd + Z on the Backing screen, see [undoBackingByKey]. */
    data object UndoBacking : AppShortcut {
        override val keyShortcut = KeyShortcut.UNDO
    }

    /** Ctrl / Cmd + Shift + Z or Y on the Backing screen, see [undoBackingByKey]. */
    data class RedoBacking(override val keyShortcut: KeyShortcut) : AppShortcut

    /** U on song details, see [openTunerByKey]. */
    data object OpenTuner : AppShortcut {
        override val keyShortcut = KeyShortcut.TUNER
    }

    /** B while the song is on an audience screen, see [toggleBlackoutByKey]. */
    data object ToggleBlackout : AppShortcut {
        override val keyShortcut = KeyShortcut.BLACKOUT
    }

    /** F on song details, see [toggleSongFullscreenByKey]. */
    data object ToggleFullscreen : AppShortcut {
        override val keyShortcut = KeyShortcut.FULLSCREEN
    }

    /** Ctrl / Cmd + V on the song list, see `PastedSongController.newSongFromClipboard`. */
    data object PasteSong : AppShortcut {
        override val keyShortcut = KeyShortcut.PASTE
    }

    /** Ctrl / Cmd + N, the New menu's first entry on the songs and the setlists screen, see [newItemByKey]. */
    data object NewItem : AppShortcut {
        override val keyShortcut = KeyShortcut.NEW
    }

    /** Ctrl / Cmd + A in the songs screen's selection mode, see [selectAllSongsByKey]. */
    data object SelectAllSongs : AppShortcut {
        override val keyShortcut = KeyShortcut.SELECT_ALL
    }

    /** Ctrl / Cmd + S on the setlists screen ([exportSetlistByKey]) and the Backing screen ([saveBackingByKey]). */
    data object Save : AppShortcut {
        override val keyShortcut = KeyShortcut.SAVE
    }

    /** Ctrl / Cmd + Shift + S on the Backing screen and the editor's Visual pane, see [saveBackingAsNewByKey]. */
    data object SaveBackingAsNew : AppShortcut {
        override val keyShortcut = KeyShortcut.SAVE_AS_NEW
    }

    /** Ctrl / Cmd + 1 to 8, see [selectScreenByKey]. */
    data class SelectScreen(override val keyShortcut: KeyShortcut) : AppShortcut

    /** Ctrl / Cmd + slash, and `?` outside a field, see [showKeyboardShortcutsByKey]. */
    data class ShowKeyboardShortcuts(override val keyShortcut: KeyShortcut) : AppShortcut
}

/**
 * The app-wide shortcut a key-down of [key] is, or null: one of [KeyShortcut]'s, working here, that no screen, sheet or
 * field took first. The rest of the table (Edit, the editor's, the song's arrows) belongs to the surfaces that hear them.
 */
internal fun appShortcutOf(key: Key, isCtrlOrMeta: Boolean, isShift: Boolean, isAlt: Boolean): AppShortcut? = KeyShortcut.entries.firstNotNullOfOrNull { shortcut ->
    // Several entries share a key (Page Down is the song's and the print preview's), so only the app-wide ones are asked.
    appShortcutOf(shortcut)?.takeIf { shortcut.isAvailable && shortcut.chord.matches(key, isCtrlOrMeta = isCtrlOrMeta, isShift = isShift, isAlt = isAlt) }
}

/** The app-wide shortcut [shortcut] is, or null for one a surface hears itself. */
internal fun appShortcutOf(shortcut: KeyShortcut): AppShortcut? = when (shortcut) {
    KeyShortcut.FIND -> AppShortcut.OpenSearch
    KeyShortcut.ZOOM_IN -> AppShortcut.ZoomSongText(1)
    KeyShortcut.ZOOM_OUT -> AppShortcut.ZoomSongText(-1)
    KeyShortcut.ZOOM_RESET -> AppShortcut.ZoomSongText(null)
    KeyShortcut.METRONOME -> AppShortcut.ToggleMetronome
    KeyShortcut.TAP_TEMPO -> AppShortcut.TapTempo
    KeyShortcut.TUNER -> AppShortcut.OpenTuner
    KeyShortcut.BLACKOUT -> AppShortcut.ToggleBlackout
    KeyShortcut.FULLSCREEN -> AppShortcut.ToggleFullscreen
    KeyShortcut.UNDO -> AppShortcut.UndoBacking
    KeyShortcut.REDO, KeyShortcut.REDO_ALTERNATE -> AppShortcut.RedoBacking(shortcut)
    KeyShortcut.PASTE -> AppShortcut.PasteSong
    KeyShortcut.NEW -> AppShortcut.NewItem
    KeyShortcut.SELECT_ALL -> AppShortcut.SelectAllSongs
    KeyShortcut.SAVE -> AppShortcut.Save
    KeyShortcut.SAVE_AS_NEW -> AppShortcut.SaveBackingAsNew
    KeyShortcut.SHORTCUTS, KeyShortcut.SHORTCUTS_QUESTION_MARK -> AppShortcut.ShowKeyboardShortcuts(shortcut)
    else -> if (shortcut in KeyShortcut.screens) AppShortcut.SelectScreen(shortcut) else null
}

/**
 * Carries [shortcut] out, and answers whether it did anything, which is when the key is consumed. A paste reads the
 * clipboard with [clipboard].
 */
internal fun CampfireViewModel.perform(shortcut: AppShortcut, clipboard: ClipboardTextReader): Boolean = when (shortcut) {
    AppShortcut.OpenSearch -> navigator.searches.openCurrentSearch()
    is AppShortcut.ZoomSongText -> fontScaleController.zoomSongText(shortcut.steps)
    AppShortcut.ToggleMetronome -> metronomeController.toggleMetronomeByKey()
    AppShortcut.TapTempo -> metronomeController.tapTempoByKey()
    AppShortcut.OpenTuner -> openTunerByKey()
    AppShortcut.ToggleBlackout -> toggleBlackoutByKey()
    AppShortcut.ToggleFullscreen -> toggleSongFullscreenByKey()
    AppShortcut.UndoBacking -> undoBackingByKey(isRedo = false)
    is AppShortcut.RedoBacking -> undoBackingByKey(isRedo = true)
    AppShortcut.PasteSong -> pastedSongController.isNewSongPasteKeyAvailable.also { isAvailable ->
        if (isAvailable) pastedSongController.newSongFromClipboard(clipboard)
    }
    AppShortcut.NewItem -> newItemByKey()
    AppShortcut.SelectAllSongs -> selectAllSongsByKey()
    AppShortcut.Save -> when (top) {
        CampfireDestination.Backing -> saveBackingByKey()
        else -> exportSetlistByKey()
    }
    AppShortcut.SaveBackingAsNew -> when (top) {
        CampfireDestination.Backing -> !preferencesController.isPerformanceModeEnabled.value && saveBackingAsNewByKey(metronomeController.backingSession)
        is CampfireDestination.SongEditor -> metronomeController.editorBackingSession?.let(::saveBackingAsNewByKey) == true
        else -> false
    }
    is AppShortcut.SelectScreen -> selectScreenByKey(shortcut.keyShortcut)
    // A field types the `?` from an event after its key-down on the desktop and on iOS, so the key-down reaches here.
    is AppShortcut.ShowKeyboardShortcuts -> if (shortcut.keyShortcut == KeyShortcut.SHORTCUTS_QUESTION_MARK && dialogHost.overlayState.isTextBeingTyped) false else showKeyboardShortcutsByKey()
}

/** Whether nothing is drawn over the screen on top, which the keys are otherwise meant for. */
private val CampfireViewModel.isUncovered get() = dialogHost.visibleDialog.value == null && !dialogHost.overlayState.isAnyMenuOpen

private val CampfireViewModel.top get() = navigator.backStack.lastOrNull()

/**
 * The tuner sheet over song details, which shows a way to the tuner wherever the Tuner feature is on (the dock's
 * instrument card's, or the menu's), never in an import preview, which has no tuner; under the same rules as M
 * (`MetronomeController.toggleMetronomeByKey`), while a song is drawn on among them, and left alone while a field is typed in, which the desktop and iOS type
 * the `u` of after its key-down reached here.
 */
internal fun CampfireViewModel.openTunerByKey(): Boolean {
    val overlayState = dialogHost.overlayState
    if (!isUncovered || overlayState.isSongDrawnOn.value || overlayState.isValueBeingTyped || overlayState.isTextBeingTyped) return false
    val song = top as? CampfireDestination.SongDetails ?: return false
    val userPreferences = preferencesController.userPreferences.value
    if (song.importPreview != null || userPreferences?.isTunerEnabled == false) return false
    println("Keyboard: tuner")
    openTunerSheet()
    return true
}

/**
 * Blackout of the audience screen and back, over a song: over any other screen the audience's is black already. Under the
 * rules of U ([openTunerByKey]), but while a song is drawn on too, when no button could end one; with no audience
 * screen it does nothing.
 */
internal fun CampfireViewModel.toggleBlackoutByKey(): Boolean {
    val overlayState = dialogHost.overlayState
    if (!isUncovered || top !is CampfireDestination.SongDetails || overlayState.isValueBeingTyped || overlayState.isTextBeingTyped) return false
    return audienceController.toggleBlackout()
}

/** A song's fullscreen mode on or off ([Navigator.songFullscreen]), under the rules of U ([openTunerByKey]). */
internal fun CampfireViewModel.toggleSongFullscreenByKey(): Boolean {
    val overlayState = dialogHost.overlayState
    if (!isUncovered || overlayState.isValueBeingTyped || overlayState.isTextBeingTyped) return false
    return navigator.songFullscreen.toggle()
}

/**
 * Whether Space is the Backing screen's play and stop (`KeyShortcut.PLAY`): the screen on top with nothing over it, and
 * no field typed into, whose space it is.
 */
internal fun CampfireViewModel.isBackingPlayedBySpace(): Boolean {
    val overlayState = dialogHost.overlayState
    return top == CampfireDestination.Backing && isUncovered && !overlayState.isValueBeingTyped && !overlayState.isTextBeingTyped
}

/** Plays or stops the Backing screen's backing from Space ([isBackingPlayedBySpace]). */
internal fun CampfireViewModel.playBackingByKey() {
    println("Keyboard: backing")
    metronomeController.backingSession.toggle()
}

/**
 * The Backing screen's undo or redo ([isRedo]) of its text, while the screen is on top with nothing over it and no
 * value typed: its tempo is typed into a field, which the root hears only what it leaves of, so Ctrl / Cmd + Z there is
 * the field's own undo whether it takes the key or not. The editor's fields hear their own keys first. Not in read only
 * mode, which locks the draft.
 */
internal fun CampfireViewModel.undoBackingByKey(isRedo: Boolean): Boolean {
    val overlayState = dialogHost.overlayState
    if (top != CampfireDestination.Backing || preferencesController.isPerformanceModeEnabled.value) return false
    if (!isUncovered || overlayState.isValueBeingTyped || overlayState.isTextBeingTyped) return false
    println(if (isRedo) "Keyboard: backing redo" else "Keyboard: backing undo")
    return if (isRedo) metronomeController.redoBacking() else metronomeController.undoBacking()
}

/**
 * The Backing screen's Save of its style ([BackingStyles.save]), under the rules of its undo ([undoBackingByKey]); a
 * sheet over it hears its own Ctrl / Cmd + S first. Not in read only mode, which hides every write to the library, the
 * Backing screen's Save as new… key with it.
 */
private fun CampfireViewModel.saveBackingByKey(): Boolean {
    val overlayState = dialogHost.overlayState
    if (preferencesController.isPerformanceModeEnabled.value || !isUncovered || overlayState.isValueBeingTyped || overlayState.isTextBeingTyped) return false
    println("Keyboard: backing save")
    backingStyles.save()
    return true
}

/**
 * Save as new… of the style of [draft] ([BackingStyles.saveAsNew]), the Backing screen's or the editor's Visual pane's, under the
 * rules of the Backing screen's Save ([saveBackingByKey]).
 */
private fun CampfireViewModel.saveBackingAsNewByKey(session: BackingSession): Boolean {
    val overlayState = dialogHost.overlayState
    if (!isUncovered || overlayState.isValueBeingTyped || overlayState.isTextBeingTyped) return false
    println("Keyboard: backing save as new")
    backingStyles.saveAsNew(from = session)
    return true
}

/**
 * The New menu's New song or New setlist, wherever the menu is offered: not in read only mode, nor in the selection
 * mode, which the songs screen's menu gives way to, nor while a setlist is reordered, which disables the setlists' one.
 */
private fun CampfireViewModel.newItemByKey(): Boolean {
    if (!isUncovered || preferencesController.isPerformanceModeEnabled.value) return false
    val dialog = when (top) {
        CampfireDestination.Songs -> DialogType.NewSong.takeUnless { songSelection.isSongSelecting }
        CampfireDestination.Setlists -> DialogType.NewSetlist.takeUnless { setlistsController.isSetlistReordering }
        else -> null
    } ?: return false
    dialogHost.showDialog(dialog)
    return true
}

/**
 * The selection menu's Select all, which ticks what the songs screen lists; the key is the mode's even with nothing left to
 * tick, but the search's while it is typed into, whose Cmd + A reaches here too on iOS.
 */
internal fun CampfireViewModel.selectAllSongsByKey(): Boolean {
    if (!isUncovered || !songSelection.isSongSelecting || dialogHost.overlayState.isTextBeingTyped) return false
    val listed = songListState.songGroups.value.selectableFileNames
    if (listed.any { it !in songSelection.selectedSongFileNames.orEmpty() }) songSelection.select(listed)
    return true
}

/** Share or export of the setlist the screen is about ([ListedSetlists.shortcutSetlist]), where its menu is offered. */
private fun CampfireViewModel.exportSetlistByKey(): Boolean {
    if (top != CampfireDestination.Setlists || !isUncovered || preferencesController.isPerformanceModeEnabled.value) return false
    val reordering = setlistsController.reorderingSetlistFileName?.takeIf { setlistsController.isSetlistReordering }
    val setlist = setlistsController.setlistsWithSongs.value.shortcutSetlist(setlistsController.setlistExpansion, reordering) ?: return false
    dialogHost.showDialog(DialogType.Export(setlist = setlist))
    return true
}

/**
 * The navigation item [shortcut] names ([screenOf]), pressed, only while a main screen is on top, where the chrome is.
 * Answers whether that screen is on top now.
 */
internal fun CampfireViewModel.selectScreenByKey(shortcut: KeyShortcut): Boolean {
    if (top !is CampfireDestination.TopLevel || !isUncovered) return false
    val destination = screenOf(shortcut, preferencesController.topLevelDestinations.value) ?: return false
    selectTopLevelDestination(destination)
    return navigator.backStack.lastOrNull() == destination
}

/**
 * The shortcuts sheet, over whatever screen is on top, though not over a dialog, a sheet or a menu, which it would
 * replace: those hold the focus, so the root never hears the key over them, and the web's shell, which does, then
 * leaves it to the browser.
 */
internal fun CampfireViewModel.showKeyboardShortcutsByKey(): Boolean {
    if (!isUncovered) return false
    dialogHost.showDialog(DialogType.KeyboardShortcuts)
    return true
}
