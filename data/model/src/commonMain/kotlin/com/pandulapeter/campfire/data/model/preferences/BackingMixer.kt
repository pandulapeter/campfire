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
 * The backing track's mix on this device: how loud each kind of instrument plays, and which are muted, so that a player
 * who plays the bass part themselves takes the bass out. Kept on the device, never in a song's file: the song says what
 * is played, not how loud one room wants it.
 *
 * @param channels By the kind's id, which `:presentation` names (`drums`, `bass`, `guitar`, `pad`); a kind with no entry
 *   plays at full volume, unmuted. An id this version does not know is kept as it is, for the version that does.
 * @param melodyVoice What an ABC tune's melody is played on.
 */
data class BackingMixer(
    val channels: Map<String, BackingChannel> = emptyMap(),
    val melodyVoice: MelodyVoice = MelodyVoice.VIBRAPHONE,
)

/**
 * One kind of instrument in a [BackingMixer].
 *
 * @param volume From 0 to 1 in [MetronomeSettings.VOLUME_STEPS] equal steps, as the click's own volume.
 * @param isMuted Silences the kind while [volume] is kept for when it is unmuted.
 */
data class BackingChannel(
    val volume: Float = 1f,
    val isMuted: Boolean = false,
)
