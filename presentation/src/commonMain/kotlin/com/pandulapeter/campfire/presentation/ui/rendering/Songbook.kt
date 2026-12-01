/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.rendering

/**
 * The most sections a song may have for its sections to be cut at all, or for its Scales section to be worked out. A
 * file of more than this is a songbook rather than a song, and is read by paging through it; the flow is tried in
 * every number of columns, runs on the main thread, and runs again on every frame of a pinch, and the scale groups,
 * which grow faster than the sections, are worked out on the main thread for the page on screen, while a scale
 * suggested for a whole songbook says nothing anyway. A song under this that plays more chords than
 * `SongScaleGroups.MAX_PLAYED_CHORDS` gets no Scales section either, `:libs:chordpro` gating it.
 */
internal const val MAX_CUT_SECTION_COUNT = 200
