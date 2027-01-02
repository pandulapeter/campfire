/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.implementation

import com.pandulapeter.campfire.midi.api.MidiPorts
import org.koin.core.annotation.Single

/** The outputs of the system in a build that has the helper, and none in any other. */
@Single
internal class DesktopMidiPorts : MidiPorts by if (NativeMidi.isPresent) NativeMidiPorts(hasOneNameForAlike = System.getProperty("os.name") == "Linux") else UnsupportedMidiPorts
