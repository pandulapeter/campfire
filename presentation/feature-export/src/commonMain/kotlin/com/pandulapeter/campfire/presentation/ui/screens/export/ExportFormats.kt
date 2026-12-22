/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.share.shareTargetOf

/**
 * The formats offered for [dialog], in the order they are recommended in: a link first, then the library's own files,
 * then a PDF, from what keeps the most for whoever receives it to what keeps the least. A link only for one song or
 * setlist, and only where the build can connect an account to make it from ([isSyncAvailable]), or for what [followedLink]
 * brought, whose link is there already.
 */
internal fun exportFormatsOf(dialog: DialogType.Export, isSyncAvailable: Boolean, followedLink: SharedLink.CloudCopy?) = listOf(
    PrintSettings.Format.LINK,
    PrintSettings.Format.FILES,
    PrintSettings.Format.PDF,
).filter { it != PrintSettings.Format.LINK || followedLink != null || isSyncAvailable && shareTargetOf(dialog) != null }

/**
 * The link among [followedLinks] that brought exactly what [dialog] exports: a followed setlist, or a song followed alone.
 * A song of a followed setlist has no link of its own.
 */
internal fun followedLinkOf(dialog: DialogType.Export, followedLinks: List<FollowedLink>): SharedLink.CloudCopy? {
    val name = (dialog.setlist?.fileName ?: dialog.song?.fileName)?.let(FollowedName::parse) ?: return null
    val kind = if (dialog.setlist != null) SharedLinkKind.SETLIST else SharedLinkKind.SONG
    return followedLinks.firstOrNull { it.key == name.key }?.link?.takeIf { it.kind == kind }
}

/** These settings in a format among [formats]: one left for an export that does not offer it is a PDF there. */
internal fun PrintSettings.withFormatIn(formats: List<PrintSettings.Format>) = if (format in formats) this else copy(format = PrintSettings.Format.PDF)

/**
 * The settings an export screen opens with: the user's [stored] ones, in the format they picked on this very screen
 * before it was composed again ([pickedFormat]), else in the one this opening asks for ([DialogType.Export.format]),
 * else in their own, and in any case in one of [formats].
 */
internal fun openingSettingsOf(
    stored: PrintSettings,
    dialog: DialogType.Export,
    pickedFormat: PrintSettings.Format?,
    formats: List<PrintSettings.Format>,
) = ((pickedFormat ?: dialog.format)?.let { stored.copy(format = it) } ?: stored).withFormatIn(formats)
