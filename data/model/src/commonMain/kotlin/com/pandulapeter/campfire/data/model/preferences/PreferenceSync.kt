/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/**
 * Whether and which of this device's preferences are shared through the cloud folder. It is each device's own, and never
 * synced itself.
 *
 * A category is taken part in only once this device and the folder have been brought to one value ([joined]): until then
 * the folder's may be another device's choice this one never saw, and is neither applied nor written over.
 *
 * @param categories The ones picked, null until the user or the first run has: that run takes the ones the other devices
 *   share, or [PreferenceCategory.DEFAULTS] where none does.
 * @param undecided The ones whose values here and in the folder differ, waiting for the user's [answer].
 * @param answer What the user answered about [undecided], until the next run has carried it out.
 */
data class PreferenceSync(
    val isEnabled: Boolean = false,
    val categories: Set<PreferenceCategory>? = null,
    val joined: Set<PreferenceCategory> = emptySet(),
    val undecided: Set<PreferenceCategory> = emptySet(),
    val answer: Answer? = null,
) {

    /** The categories on show as picked, whether or not anything is shared yet. */
    val selected get() = categories ?: PreferenceCategory.DEFAULTS

    /** Whether the question about [undecided] is still to be answered. */
    val isQuestionPending get() = isEnabled && undecided.isNotEmpty() && answer == null

    /** Switched off, the next time on joins anew, since the other devices go on changing the folder's values meanwhile. */
    fun withEnabled(isEnabled: Boolean) =
        if (isEnabled == this.isEnabled) this else PreferenceSync(isEnabled = isEnabled, categories = categories)

    /** [category] switched on or off, which, like [withEnabled], forgets that it was ever joined. */
    fun withCategory(category: PreferenceCategory, isSelected: Boolean) = copy(
        categories = if (isSelected) selected + category else selected - category,
        joined = joined - category,
        undecided = undecided - category,
        // An answer is about the categories it was given for, never about one that joins later.
        answer = answer.takeIf { (undecided - category).isNotEmpty() },
    )

    enum class Answer(val id: String) {
        /** The folder's values replace this device's. */
        USE_SHARED("shared"),

        /** This device's values replace the folder's, and with them the other devices'. */
        USE_THIS_DEVICE("thisDevice"),
    }
}
