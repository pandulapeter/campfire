/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.importing

import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.presentation.ui.messages.Message
import kotlinx.coroutines.CompletableDeferred

/** A file shared as an address, downloaded once and reviewed like any other, previewed where it is one song. */
fun ImportController.importFromAddress(url: String) = enqueueImport(ImportRequest(ImportSource.Address(url), shouldOpenSong = true))

/**
 * A song or setlist shared as a Campfire link, however it arrived: opened from the system, pasted, dropped, or shared
 * as text. It is downloaded and always reviewed, with the names an earlier import of the same link wrote here
 * defaulting to Replace (see [sharedLinkChoices]); a link to one song is previewed rather than listed. A link from a newer
 * version of Campfire is answered with a sentence and queues nothing. One the user follows already is opened instead by
 * [com.pandulapeter.campfire.presentation.ui.state.following.SharedLinkFollowing.open], which every link that arrives goes through.
 *
 * @return Completed once the link has settled, see [ImportController.enqueueImport].
 */
fun ImportController.importSharedLink(link: SharedLink, isHeldBySender: Boolean = false): CompletableDeferred<Unit> = when (link) {
    is SharedLink.Readable -> enqueueImport(
        ImportRequest(ImportSource.SharedLink(link), shouldOpenSong = true, sharedLinkKey = link.importKey, isHeldBySender = isHeldBySender),
    )
    is SharedLink.FromNewerVersion -> {
        messageSink.sendMessage(Message.SharedLinkFromNewerVersion)
        CompletableDeferred(Unit)
    }
}

/** A zip of Campfire's own website the app itself offers (`WhatsNewCard`, `ChristmasCard.kt`), see [ImportRequest.isOffer]. */
fun ImportController.importOffer(file: SharedLink.WebsiteFile) =
    enqueueImport(ImportRequest(ImportSource.SharedLink(file), shouldOpenSong = true, sharedLinkKey = file.importKey, isOffer = true))
