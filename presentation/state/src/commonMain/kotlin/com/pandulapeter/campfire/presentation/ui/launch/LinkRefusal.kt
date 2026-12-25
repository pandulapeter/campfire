/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.launch

import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReport

/**
 * Why an app link was not followed, see `LaunchState.navigateToLink`. Over what leaving would lose the reader is asked, and
 * the link followed once they let go of it; over the rest nothing happens.
 */
enum class LinkRefusal {

    /** An editor holds unsaved text, which only its own ways out may take away. */
    UNSAVED_EDITOR_TEXT,

    /** A first run's onboarding is open, which it finishes before anything else (one replayed from Settings is not). */
    ONBOARDING,

    /** An import is being read or reviewed: leaving it throws the import away, and its files may not be readable again. */
    IMPORT,

    /** A sheet holds something typed or picked that is not saved yet (`OverlayState.hasUnsavedForm`). */
    FORM,

    /** The link resolved to no place at all. */
    NOWHERE,
}

/**
 * What leaving for a link would lose besides the editor's text, or null for nothing: the import whose [report] is up, unless
 * it is being written or has ended, and what an open form holds ([hasUnsavedForm]). What the reader has [accepted] losing is no reason.
 */
fun linkLossOf(report: ImportReport?, hasUnsavedForm: Boolean, accepted: Set<LinkRefusal>) = when {
    LinkRefusal.IMPORT !in accepted && (report is ImportReport.Loading || report is ImportReport.Review) -> LinkRefusal.IMPORT
    LinkRefusal.FORM !in accepted && hasUnsavedForm -> LinkRefusal.FORM
    else -> null
}
