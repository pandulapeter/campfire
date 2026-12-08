/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sections

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.stringResource

/** Every [SectionKind]'s name in the reader's language, in the order a song runs through them. */
@Composable
fun sectionKindNames(): Map<SectionKind, String> = SectionKind.entries.associateWith { kind -> stringResource(kind.title) }
