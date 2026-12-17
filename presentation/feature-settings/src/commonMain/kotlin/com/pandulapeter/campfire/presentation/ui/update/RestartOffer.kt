/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.update

/**
 * Whether the Restart that installs a downloaded update may be offered, which ends the process: not over anything that
 * would go with it. An import holds it from the moment its files arrive until it is over ([queuedImportCount]), the
 * review waiting for an answer included, which is never restored; [isImporting] is the one that came through no queue.
 */
internal fun isRestartOffered(
    hasUnsavedEditorChanges: Boolean,
    isSyncing: Boolean,
    isImporting: Boolean,
    queuedImportCount: Int,
    isMetronomePlaying: Boolean,
) = !hasUnsavedEditorChanges && !isSyncing && !isImporting && queuedImportCount == 0 && !isMetronomePlaying
