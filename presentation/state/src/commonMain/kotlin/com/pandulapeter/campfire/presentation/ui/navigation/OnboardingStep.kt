/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.navigation

import kotlinx.serialization.Serializable

/**
 * The pages of the onboarding, in the order they are shown. Each asks one thing, and the answers to the earlier ones
 * decide whether the later ones are asked at all ([onboardingSteps]). Serializable because the page is saved with the
 * back stack, see `Navigator.onboardingStep`.
 */
@Serializable
enum class OnboardingStep {
    WELCOME,
    INSTRUMENT,
    CHORDS,
    NOTATION,
    SYNC,
}

/**
 * The steps worth showing: the chords' two pages only with the chords on, which the instrument's page switches off for
 * whoever only sings, and the cloud folder only where the build can connect one, since a page offering a button that does
 * nothing is worse than no page. What a song card shows under its artist is
 * not asked: the defaults follow the features, and Settings changes it.
 */
fun onboardingSteps(
    canConnectSync: Boolean,
    areChordsEnabled: Boolean,
) = OnboardingStep.entries.filter { step ->
    when (step) {
        OnboardingStep.WELCOME, OnboardingStep.INSTRUMENT -> true
        OnboardingStep.CHORDS, OnboardingStep.NOTATION -> areChordsEnabled
        OnboardingStep.SYNC -> canConnectSync
    }
}

/**
 * The step after [current] among [steps], null where [current] is the last one. Counted by the steps' order rather than
 * by [current]'s place in [steps], which it is not part of where an answer took it away while it was on screen.
 */
fun nextOnboardingStep(current: OnboardingStep, steps: List<OnboardingStep>) = steps.firstOrNull { it > current }

/** The step before [current] among [steps], null on the first one, counted the same way as [nextOnboardingStep]. */
fun previousOnboardingStep(current: OnboardingStep, steps: List<OnboardingStep>) = steps.lastOrNull { it < current }
