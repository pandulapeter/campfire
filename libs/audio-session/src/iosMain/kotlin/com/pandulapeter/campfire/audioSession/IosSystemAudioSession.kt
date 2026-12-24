/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalForeignApi::class)

package com.pandulapeter.campfire.audioSession

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionDefaultToSpeaker
import platform.AVFAudio.AVAudioSessionCategoryOptionMixWithOthers
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionModeDefault
import platform.AVFAudio.AVAudioSessionModeMeasurement
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.setActive
import platform.Foundation.NSError

/**
 * `AVAudioSession`. Recording is `playAndRecord` in `measurement` mode, which turns the voice processing off, playing
 * through the speaker rather than the earpiece and with no Bluetooth option, so that a headset never becomes the input.
 * Playing alone is `playback`, which the built-in speaker plays markedly louder than `measurement`, and which is never a
 * recording category without the permission, whose touching is what makes the system ask on its own.
 */
internal class IosSystemAudioSession : SystemAudioSession {

    override fun activate(use: AudioSessionUse): Boolean = memScoped {
        val session = AVAudioSession.sharedInstance()
        val error = alloc<ObjCObjectVar<NSError?>>()
        val isSet = when (use) {
            AudioSessionUse.MIXED_PLAYBACK ->
                session.setCategory(AVAudioSessionCategoryPlayback, AVAudioSessionModeDefault, AVAudioSessionCategoryOptionMixWithOthers, error.ptr)
            AudioSessionUse.PLAYBACK ->
                session.setCategory(AVAudioSessionCategoryPlayback, AVAudioSessionModeDefault, 0u, error.ptr)
            AudioSessionUse.RECORDING ->
                session.setCategory(AVAudioSessionCategoryPlayAndRecord, AVAudioSessionModeMeasurement, AVAudioSessionCategoryOptionDefaultToSpeaker, error.ptr)
        }
        isSet && session.setActive(true, error.ptr)
    }

    override fun deactivate() = memScoped {
        val error = alloc<ObjCObjectVar<NSError?>>()
        AVAudioSession.sharedInstance().setActive(false, AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, error.ptr)
        Unit
    }
}
