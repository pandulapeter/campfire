/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field

/**
 * A line about a song taken out of it before the song is converted, [text] as the page has it, and the [values] it names
 * for the song's fields. It [isNote] where it says more than those values, and so stays as a comment whatever they fill.
 */
internal class ChordSheetDetail(val text: String, val values: Map<Field, String> = emptyMap(), val isNote: Boolean = values.isEmpty())
