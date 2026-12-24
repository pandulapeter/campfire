/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.audience

import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The audience screen between the three that share it: the song on the performer's screen writes the page ([publish]), the
 * controls choose where it is shown and how, and the platform's shell says which screens there are ([onTargetsChanged])
 * and keeps the [frame] on the one chosen ([target]). None of them waits for another: with nothing presented the song
 * writes nothing, and a screen that goes away ([onTargetGone]) changes nothing of the song.
 *
 * All of it lasts as long as the app runs and no longer, the mode and the view too: the next evening begins with the words
 * alone, a page of them, on no screen, rather than with whatever a rehearsal ended in. Called from the main thread only.
 *
 * @param isEnabled Whether the feature is switched on, which stops the presentation as it turns false.
 */
class AudienceController(
    scope: CoroutineScope,
    isEnabled: Flow<Boolean>,
    private val messageSink: MessageSink,
) {
    private val _targets = MutableStateFlow<List<AudienceTarget>?>(null)

    /** What the picker offers, or null on a platform that has no way to show an audience screen, which offers no picker. */
    val targets: StateFlow<List<AudienceTarget>?> = _targets.asStateFlow()

    private val _screenListing = MutableStateFlow(AudienceScreenListing.LISTED)

    /** Whether a screen connected would be among [targets], and if not, why. */
    val screenListing: StateFlow<AudienceScreenListing> = _screenListing.asStateFlow()

    private val _target = MutableStateFlow<AudienceTarget?>(null)

    /** Where the audience screen is shown, null while it is not. */
    val target: StateFlow<AudienceTarget?> = _target.asStateFlow()

    private val _repeatedPicks = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** The [target] picked again: whoever does that is looking for its window, which may be behind others. */
    val repeatedPicks: SharedFlow<Unit> = _repeatedPicks.asSharedFlow()

    private val _mode = MutableStateFlow(AudienceMode.LYRICS)
    val mode: StateFlow<AudienceMode> = _mode.asStateFlow()

    private val _view = MutableStateFlow(AudienceView.PAGE)
    val view: StateFlow<AudienceView> = _view.asStateFlow()

    private val _isBlackedOut = MutableStateFlow(false)
    val isBlackedOut: StateFlow<Boolean> = _isBlackedOut.asStateFlow()

    private val _frame = MutableStateFlow<AudienceFrame?>(null)

    /** What the audience sees now, null for a black screen: a blackout, or no song on the performer's screen. */
    val frame: StateFlow<AudienceFrame?> = _frame.asStateFlow()

    private val _isPickerOpen = MutableStateFlow(false)

    /** Whether the picker is up: a platform that is not told of screens coming and going looks for them only then. */
    val isPickerOpen: StateFlow<Boolean> = _isPickerOpen.asStateFlow()

    /** The page on the performer's screen, with the song details screen that wrote it. */
    private var published: Pair<Any, AudienceFrame>? = null

    init {
        scope.launch { isEnabled.collect { if (!it) stop() } }
    }

    fun onTargetsChanged(targets: List<AudienceTarget>?, screenListing: AudienceScreenListing = AudienceScreenListing.LISTED) {
        _screenListing.value = screenListing
        if (_targets.value == targets) return
        println("Audience screen: ${targets?.count { it is AudienceTarget.Screen } ?: "no"} screens to choose from")
        _targets.value = targets
        val shownOn = target.value
        if (shownOn is AudienceTarget.Screen && targets.orEmpty().none { it is AudienceTarget.Screen && it.id == shownOn.id }) onTargetGone()
    }

    fun onPickerShown(isShown: Boolean) {
        _isPickerOpen.value = isShown
    }

    /**
     * Shows the audience screen on [target], with the page there at once: a blackout never outlives the screen it was for.
     * Picked where it is already, it only comes forward ([repeatedPicks]).
     */
    fun present(target: AudienceTarget) {
        if (_target.value == target) {
            println("Audience screen: picked again")
            _repeatedPicks.tryEmit(Unit)
            return
        }
        val size = (target as? AudienceTarget.Screen)?.size?.let { (width, height) -> " of $width x $height" }.orEmpty()
        println("Audience screen: shown ${if (target is AudienceTarget.Screen) "on a screen$size" else "in a new window"}")
        _isBlackedOut.value = false
        _target.value = target
        refresh()
    }

    /**
     * The audience's window went to [target] by itself, as the user left its full screen or filled a screen with it. What it
     * shows stays as it is, a blackout too, and the screen it left can be picked again.
     */
    fun onTargetMoved(target: AudienceTarget) {
        if (_target.value == null || _target.value == target) return
        println("Audience screen: ${if (target is AudienceTarget.Screen) "fills a screen" else "in a window"} now")
        _target.value = target
    }

    /** Ends the presentation where the user asked for it: from the app, or by closing the window it is in. */
    fun stop() {
        if (_target.value == null) return
        println("Audience screen: stopped")
        end()
    }

    /** Ends the presentation because its screen is no longer there, which the performer is told in one line and no more. */
    fun onTargetGone() {
        if (_target.value == null) return
        println("Audience screen: its screen is gone")
        end()
        messageSink.sendMessage(Message.AudienceScreenGone)
    }

    /** Ends a presentation that never began, the browser having refused the window it was to be in, and says why. */
    fun onTargetRefused() {
        println("Audience screen: the browser blocked its window")
        end()
        messageSink.sendMessage(Message.AudienceWindowBlocked)
    }

    /** Picks what is shown, which ends a blackout: whoever picks a mode wants to see it. */
    fun setMode(mode: AudienceMode) {
        println("Audience screen: ${mode.name}")
        _mode.value = mode
        _isBlackedOut.value = false
        refresh()
    }

    /** Picks how much is shown at a time, which ends a blackout as [setMode] does. */
    fun setView(view: AudienceView) {
        println("Audience screen: by the ${view.name}")
        _view.value = view
        _isBlackedOut.value = false
        refresh()
    }

    /** Blackout on and off. Answers whether there was a screen to do it to, which is when a key asking for it is taken. */
    fun toggleBlackout(): Boolean {
        if (_target.value == null) return false
        _isBlackedOut.value = !_isBlackedOut.value
        println("Audience screen: blackout ${if (_isBlackedOut.value) "on" else "off"}")
        refresh()
        return true
    }

    /** Puts [frame] on the audience screen for [owner], the song details screen it was made from. */
    fun publish(owner: Any, frame: AudienceFrame) {
        published = owner to frame
        refresh()
    }

    /**
     * Takes [owner]'s page off, as its screen closes or the presentation ends. Another screen's page stays: one song
     * details screen giving way to the next is only disposed of after the next has written its own.
     */
    fun clear(owner: Any) {
        if (published?.first !== owner) return
        published = null
        refresh()
    }

    private fun end() {
        _target.value = null
        _isBlackedOut.value = false
        refresh()
    }

    private fun refresh() {
        _frame.value = published?.second?.takeIf { _target.value != null && !_isBlackedOut.value }
    }
}
