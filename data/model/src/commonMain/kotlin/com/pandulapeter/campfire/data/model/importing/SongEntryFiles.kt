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
 * This entry also bringing the pictures and attachments that [repeat], an entry of the same text that is not written
 * itself, brings and this one lacks: the same song can arrive once on its own and once in an archive beside its files.
 * The texts being the same, what [repeat] brings is what this entry's text names too, so a file this one lists as not
 * brought gives way to it. This entry itself where there is nothing to take over.
 */
fun ImportPlan.SongEntry.withFilesOf(repeat: ImportPlan.SongEntry): ImportPlan.SongEntry {
    fun ImportPlan.SongImage.isOf(brought: ImportPlan.SongImage) = isAttachment == brought.isAttachment && (name ?: source) == brought.name
    val missing = repeat.images.filter { brought -> brought.name != null && images.none { it.name != null && it.isOf(brought) } }
    if (missing.isEmpty()) return this
    return copy(images = images.filterNot { image -> missing.any(image::isOf) } + missing)
}
