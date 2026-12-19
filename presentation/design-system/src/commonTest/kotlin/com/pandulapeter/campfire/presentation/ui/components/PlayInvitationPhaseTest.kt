/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

class PlayInvitationPhaseTest {

    @Test
    fun `a halo waits while its button is not there yet and does not end`() = assertEquals(
        PlayInvitationPhase.WAITING,
        playInvitationPhaseOf(isOver = false, hasAppeared = false, isStopped = true, isPointing = false),
    )

    @Test
    fun `a halo that waited appears once its button is there`() = assertEquals(
        PlayInvitationPhase.INVITING,
        playInvitationPhaseOf(isOver = false, hasAppeared = false, isStopped = true, isPointing = true),
    )

    @Test
    fun `a halo that has been seen drains once its button leaves`() = assertEquals(
        PlayInvitationPhase.DRAINING,
        playInvitationPhaseOf(isOver = false, hasAppeared = true, isStopped = true, isPointing = false),
    )

    @Test
    fun `a sound started drains the halo whether or not it has appeared`() = listOf(false, true).forEach { hasAppeared ->
        assertEquals(PlayInvitationPhase.DRAINING, playInvitationPhaseOf(isOver = false, hasAppeared = hasAppeared, isStopped = false, isPointing = true))
    }

    @Test
    fun `a drained halo never comes back`() = assertEquals(
        PlayInvitationPhase.DRAINING,
        playInvitationPhaseOf(isOver = true, hasAppeared = true, isStopped = true, isPointing = true),
    )
}
