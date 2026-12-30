/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.menu

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether any [OverflowMenu] is open, for the platform shells that have to know that before they act on a key, and for
 * the web build's history, which gives an open menu an entry of its own (which is why it is a snapshot state). A
 * [androidx.compose.material3.DropdownMenu] keeps that next to the button that opened it, inside the composition, where
 * the desktop window's key handler cannot see it, so every menu counts itself in here for as long as it is up.
 *
 * The view model owns the one the app reads and [LocalOverlayState] hands it to the menus, so that nothing about it is
 * shared between two compositions of the app in one process - the screenshot tool's renders, or a test.
 *
 * A bottom sheet or a dialog a screen hosts itself rather than through the view model's dialogs (the editor's search,
 * the picture viewer) counts itself in here too, for the same reason: it is something on top that Escape and the
 * browser's back button have to close before they go back from the screen under it.
 *
 * A stepper's value being typed into ([StepperField][com.pandulapeter.campfire.presentation.ui.components.controls.StepperField])
 * is counted apart from those: its keys are the field's - the arrows, Space and M, which the song details screen and the
 * metronome otherwise take before anything focused sees them - but it is no overlay to the back stack or the browser's
 * history, and Escape is answered by the field itself. A press anywhere outside its stepper ends the typing
 * ([onPointerPressed], from the app's root): nothing else on the screen takes the focus from it, and a field left
 * focused once the user has moved on keeps its caret, and its keyboard. A line of the editor's Visual pane is typed into
 * as such a value, and a press on another line goes on typing there ([takePress]) rather than ending it.
 *
 * Any text field being typed into is counted too, by the platform text input sessions the fields open while they are
 * focused (`CampfireApp` intercepts them at the root): on the desktop and on iOS a field types its characters from an
 * event after the key-down, so the key-down of a `?` reaches the root's shortcuts unconsumed. Only key handlers read it,
 * so it is no snapshot state.
 */
@Stable
class OverlayState {

    private var openMenuCount by mutableIntStateOf(0)

    val isAnyMenuOpen: Boolean get() = openMenuCount > 0

    fun onMenuOpened() {
        openMenuCount++
    }

    fun onMenuClosed() {
        openMenuCount--
    }

    private var unsavedFormCount = 0

    /**
     * Whether a sheet holds something typed or picked that closing it would lose ([CountAsUnsavedForm]). Only what is about to
     * close it reads this, so it is no snapshot state.
     */
    val hasUnsavedForm: Boolean get() = unsavedFormCount > 0

    fun onFormChanged() {
        unsavedFormCount++
    }

    fun onFormSettled() {
        unsavedFormCount--
    }

    /** How to close each open menu that takes no focus, the last opened last. Only key and press handlers read it. */
    private val unfocusedMenus = mutableListOf<() -> Unit>()

    /**
     * A menu that takes no focus ([OverflowMenu]'s `isFocusable`, one over a field being typed into) is up, which [dismiss]
     * closes. Such a menu hears no key of its own and lets a press outside it through to what is under it, so the app's
     * root closes it on Escape ([closeUnfocusedMenu]) and a press outside a typed value only closes it ([onPointerPressed]).
     */
    fun onUnfocusedMenuOpened(dismiss: () -> Unit) {
        unfocusedMenus += dismiss
    }

    fun onUnfocusedMenuClosed(dismiss: () -> Unit) {
        unfocusedMenus -= dismiss
    }

    /**
     * Closes the menu that takes no focus opened last, answering whether there was one: an Escape the field under it
     * passes on would otherwise take the focus out of that field (Android moves it out on an Escape nobody consumes)
     * rather than close the menu.
     */
    fun closeUnfocusedMenu(): Boolean {
        val dismiss = unfocusedMenus.lastOrNull() ?: return false
        dismiss()
        return true
    }

    /**
     * Zooms the picture open over the app by a touchpad's pinch, which the shells hear instead of it, as how much farther
     * apart the fingers are than at the last report; null while none is open.
     */
    var onPictureMagnified: ((Float) -> Unit)? = null

    private val _isSongDrawnOn = MutableStateFlow(false)

    /**
     * Whether the song on top is drawn on. What else it offers rests meanwhile, so whatever would act on it from outside its
     * screen reads this: the app's keys, and the media session's Play.
     */
    val isSongDrawnOn = _isSongDrawnOn.asStateFlow()

    fun onDrawingStarted() {
        _isSongDrawnOn.value = true
    }

    fun onDrawingEnded() {
        _isSongDrawnOn.value = false
    }

    private var textInputSessionCount = 0

    val isTextBeingTyped: Boolean get() = textInputSessionCount > 0

    fun onTextInputStarted() {
        textInputSessionCount++
    }

    fun onTextInputEnded() {
        textInputSessionCount--
    }

    private var typedValue by mutableStateOf<TypedValue?>(null)

    val isValueBeingTyped: Boolean get() = typedValue != null

    /**
     * @param bounds Where the stepper being typed into is, in the coordinates of the app's root, read at each press
     *   since a scrolled page moves it.
     * @param onEnd Ends the typing and sets the number typed, as a press outside [bounds] or [endValueTyping] asks.
     * @param isHandedOn Whether what is under a press outside may take the typing over ([takePress]): a line of the Visual
     *   pane, never a stepper, which nothing goes on typing for.
     */
    fun onValueTypingStarted(bounds: () -> Rect, isHandedOn: Boolean = false, onEnd: () -> Unit) {
        typedValue = TypedValue(bounds = bounds, isHandedOn = isHandedOn, onEnd = onEnd)
    }

    fun onValueTypingEnded() {
        typedValue = null
    }

    /** Ends the typing into a stepper, the number typed set by the time this returns, for a key that saves what it sets. */
    fun endValueTyping() {
        typedValue?.onEnd?.invoke()
    }

    /** The typed value a press outside it is about to end, unless what is under the press takes the typing over. */
    private var pressedOutside: TypedValue? = null

    /**
     * A pointer pressed at [position] in the app's root, seen before anything under it handles the press. With a menu up
     * that takes no focus it is the press that closes that menu, which reaches the app as well, and the typing goes on.
     * A press outside the value typed into ends its typing once everything under it has seen the press
     * ([onPointerPressHandled]), still before its release.
     */
    fun onPointerPressed(position: Offset) {
        pressedOutside = null
        if (unfocusedMenus.isNotEmpty()) return
        val typed = typedValue ?: return
        if (!typed.bounds().contains(position)) pressedOutside = typed
    }

    /**
     * The press [onPointerPressed] last heard is to go on the typing elsewhere (another line of the Visual pane, which
     * starts its own as the press is released), so it ends none. Ended at the press, the typing would take its keyboard
     * and the row under its line along, moving the page under the finger before its release, which then makes no tap.
     */
    fun takePress() {
        if (pressedOutside?.isHandedOn == true) pressedOutside = null
    }

    /** Everything under the press [onPointerPressed] last heard has seen it: a press outside a typed value ends it. */
    fun onPointerPressHandled() {
        val typed = pressedOutside ?: return
        pressedOutside = null
        if (typed === typedValue) typed.onEnd()
    }

    private class TypedValue(
        val bounds: () -> Rect,
        val isHandedOn: Boolean,
        val onEnd: () -> Unit,
    )
}

/**
 * The [OverlayState] the menus count themselves into, provided by `CampfireApp`. The default keeps a menu composed
 * outside the app working.
 */
val LocalOverlayState = staticCompositionLocalOf { OverlayState() }
