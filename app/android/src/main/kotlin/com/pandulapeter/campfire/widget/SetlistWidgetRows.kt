/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.widget

import com.pandulapeter.campfire.presentation.ui.widget.SetlistWidgetContent

/**
 * The most songs a setlist widget lists. A widget's rows travel to its launcher in one binder transaction, about 3 KB
 * each: at 200 the system drops the update and leaves the widget as it was, and at 300 it shows no setlist at all.
 */
internal const val MAX_LISTED_SONGS = 50

internal val SetlistWidgetContent.Shown.listedSongs get() = songs.take(MAX_LISTED_SONGS)

/** Whether the widget lists only the first of the setlist's songs. */
internal val SetlistWidgetContent.Shown.leavesSongsOut get() = songs.size > MAX_LISTED_SONGS
