/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.data.model.preferences.BackingChannel
import com.pandulapeter.campfire.data.model.preferences.BackingMixer

/**
 * A row of the backing's mixer: the instruments a style's tracks are played on, grouped as a player turns them down, the
 * drums together, the guitar with the ukulele, the mandolin, and the banjo (one plucked strings row, its id still
 * `guitar`), and the keys (the electric piano) with the organ, the vibraphone, and the marimba, as one keyboard
 * player's part, and a tab's own notes ([TAB]), played on its instrument's voice whatever row that voice's band tracks are
 * on, so a player who plays the riff themselves takes it out and keeps the band, and an ABC tune's melody ([MELODY]),
 * which a player who sings or plays it takes out likewise. The [id] is stored in
 * `BackingMixer.channels`: never renamed. A kind never set plays at its [defaultChannel]: the band's volume is
 * under the melody's, so that the tune stands out over it.
 *
 * @param isWrittenInSong Whether it is a part the song itself writes out note for note (its tabs, its tunes' melody),
 *   which the mixer shows apart from the band's instruments a style plays: "Tabs" is no instrument.
 */
enum class BackingMixKind(val id: String, val isWrittenInSong: Boolean = false, defaultVolume: Float = 0.8f) {
    DRUMS("drums"),
    BASS("bass"),
    GUITAR("guitar"),
    PAD("pad"),
    KEYS("keys"),
    TAB("tab", isWrittenInSong = true),
    MELODY("melody", isWrittenInSong = true, defaultVolume = 1f),
    ;

    /** The channel of a kind the mixer has none for. */
    internal val defaultChannel = BackingChannel(volume = defaultVolume)

    companion object {

        /** The row a style's track on [instrument] is mixed on: never [TAB] or [MELODY], which only a tab's or a tune's notes are. */
        fun of(instrument: BackingInstrument) = when (instrument) {
            BackingInstrument.BASS -> BASS
            BackingInstrument.GUITAR, BackingInstrument.UKULELE, BackingInstrument.MANDOLIN, BackingInstrument.BANJO -> GUITAR
            BackingInstrument.PAD -> PAD
            BackingInstrument.KEYS, BackingInstrument.ORGAN, BackingInstrument.VIBRAPHONE, BackingInstrument.MARIMBA -> KEYS
            else -> DRUMS
        }
    }
}

/** How loud [kind] plays, from 0 to 1: its volume, or 0 while it is muted. */
fun BackingMixer.levelOf(kind: BackingMixKind) = if (channelOf(kind).isMuted) 0f else volumeOf(kind)

/** [kind]'s volume, from 0 to 1, whether it is muted or not. */
fun BackingMixer.volumeOf(kind: BackingMixKind) = channelOf(kind).volume.coerceIn(0f, 1f)

/** [kind]'s channel, at its default volume and unmuted where the mixer has none for it. */
fun BackingMixer.channelOf(kind: BackingMixKind) = channels[kind.id] ?: kind.defaultChannel

/** This mixer with [kind]'s channel changed by [change]; a channel back at its defaults leaves the map. */
fun BackingMixer.withChannel(kind: BackingMixKind, change: BackingChannel.() -> BackingChannel) = channelOf(kind).change().let { channel ->
    copy(channels = if (channel == kind.defaultChannel) channels - kind.id else channels + (kind.id to channel))
}
