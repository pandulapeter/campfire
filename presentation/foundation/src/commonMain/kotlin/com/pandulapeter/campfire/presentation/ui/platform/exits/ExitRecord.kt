/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform.exits

/**
 * What the system kept on the device of a process of the app's that ended or froze: the only trace of an end that was no
 * exception of Kotlin's, which the process log says nothing of.
 *
 * @property id The same every time the system hands the record over, and no other record's.
 * @property isCrash Whether the user lost the app to it, so that sending the log is offered: a crash or a freeze, never an end
 *   the user or an update asked for, nor one that made room while the app was in the background.
 * @property processId Null where the system does not say.
 * @property time When it had happened by, in milliseconds since the epoch.
 * @property mayBeException Whether an exception nobody caught ends a process this way, which the log then has already, see
 *   [ExitNotes.exceptions].
 * @property headline One line, saying what happened.
 * @property details What the system knows of where it happened, over any number of lines. Read only for a record that is
 *   written down, since it can be a file of megabytes.
 */
internal class ExitRecord(
    val id: String,
    val isCrash: Boolean,
    val processId: Long?,
    val time: Long,
    val mayBeException: Boolean,
    val headline: String,
    val details: () -> String,
)
