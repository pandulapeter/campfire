/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.importing

/**
 * A document that is engraved sheet music rather than lyrics and chords. Its notes are drawn differently by every
 * notation program and cannot be read, but whoever has it can usually export the same score as MusicXML.
 */
class SheetMusicException : Exception("The document is sheet music")
