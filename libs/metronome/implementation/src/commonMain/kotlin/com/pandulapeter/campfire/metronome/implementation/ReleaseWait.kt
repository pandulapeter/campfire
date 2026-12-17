/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.implementation

/** How long the engine waits before it looks for a release again where one is due now, or may be. */
internal const val RELEASE_INTERVAL_MILLIS = 5L

private const val MAX_RELEASE_WAIT_MILLIS = (AudioOutput.CHUNK_SECONDS * 1000).toLong()
private const val NEAR_RELEASE_MILLIS = 50L

/**
 * How long the engine's loop releasing what is heard waits before it looks again, its output being at [heardFrame].
 *
 * @param hasReleased Whether the session has released anything yet.
 * @param remainingMillis The time until the next release known, null where none is.
 */
internal fun releaseWaitMillis(heardFrame: Long, hasReleased: Boolean, remainingMillis: Long?) = when {
    // Nothing heard yet (Android before its first timestamp answers -1), or nothing released yet this session
    // (the silent output hears frame 0 the moment it starts): poll closely.
    heardFrame < 0 || !hasReleased -> RELEASE_INTERVAL_MILLIS
    // A tick is rendered about a queue's depth (AudioOutput.QUEUED_SECONDS) before it is heard, so one chunk's
    // wait never misses one arriving.
    remainingMillis == null -> MAX_RELEASE_WAIT_MILLIS
    // Only Android's position moves continuously; the others move in steps of up to about a chunk, and a wait
    // computed straight to the tick could end just before the step that passes it and then wait a whole
    // chunk more. Near the tick the loop polls closely instead, so it is released within a poll of that step.
    remainingMillis <= NEAR_RELEASE_MILLIS -> RELEASE_INTERVAL_MILLIS
    else -> (remainingMillis - NEAR_RELEASE_MILLIS).coerceIn(1L, MAX_RELEASE_WAIT_MILLIS)
}
