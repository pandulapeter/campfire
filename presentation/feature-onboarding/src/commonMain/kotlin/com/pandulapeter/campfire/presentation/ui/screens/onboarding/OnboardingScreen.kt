/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.onboarding

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.navigation.OnboardingStep
import com.pandulapeter.campfire.presentation.ui.navigation.nextOnboardingStep
import com.pandulapeter.campfire.presentation.ui.navigation.onboardingSteps
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.instrument.model.chordTuning
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentTuning
import com.pandulapeter.campfire.presentation.ui.components.contentEdges
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.state.importing.waitingName
import com.pandulapeter.campfire.presentation.ui.state.singerTools
import com.pandulapeter.campfire.presentation.ui.components.withMinTopEdge
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull

/**
 * The onboarding: a pager of the steps worth asking ([onboardingSteps], worked out from the preferences as they are now,
 * so an answer takes the pages it makes pointless off at once), one [OnboardingBottomBar] under all of them, and the way
 * out in the window's corner over them ([OnboardingSkipButton]). The page shown is
 * `Navigator.onboardingStep`, which the bar's buttons and every way back move - a back steps through the pages
 * before it leaves the screen, see `Navigator.navigateBack` - and the pager follows it. It also takes swipes, a mouse
 * drag, and a trackpad's sideways scroll, and the page they settle on becomes the step, so that the pages turn under the
 * finger as a pager's do, and a predictive back gesture moves them the same way.
 */
@Composable
fun OnboardingScreen(
    holders: OnboardingHolders,
    destination: CampfireDestination.Onboarding,
) {
    val userPreferences by holders.userPreferences.collectAsStateWithLifecycle()
    val importReport by holders.importReportState.importReport.collectAsStateWithLifecycle()
    val steps = holders.onboardingSteps(userPreferences)
    val currentStep = holders.navigator.onboardingStep
    val currentSteps by rememberUpdatedState(steps)
    val pagerState = rememberPagerState(initialPage = steps.indexOf(currentStep).coerceAtLeast(0)) { currentSteps.size }
    PagerFollowingSteps(navigator = holders.navigator, pagerState = pagerState, steps = steps)
    BoxWithConstraints(
        modifier = Modifier
            .onboardingKeyboardShortcuts(navigator = holders.navigator, dialogHost = holders.dialogHost, steps = steps)
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.contentEdges.withMinTopEdge),
    ) {
        // The way out stands beside the pages where the window has the room, and on a strip of its own above them elsewhere.
        val isSkipBesidePages = isOnboardingSkipBesidePages(maxWidth)
        val skipRoom = if (isSkipBesidePages) 0.dp else onboardingSkipRoom()
        val topMargin by animateDpAsState(skipRoom, tween(ONBOARDING_MARK_RESIZE_MILLIS))
        val isCompact = maxHeight - skipRoom < ONBOARDING_MARK_MIN_HEIGHT
        val sideMargin = onboardingSideMargin(maxWidth)
        val bottomMargin = onboardingBottomMargin(width = maxWidth, height = maxHeight)
        val isLast = nextOnboardingStep(currentStep, steps) == null
        val lastPageFooter = rememberOnboardingClipboardLinkFooter(holders.firstRunController)
        Column(
            modifier = Modifier.fillMaxSize().padding(top = topMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Where each page keeps the mark's place, in the window's coordinates, and where the pager itself is in them,
            // since the pages report while they slide and the mark is drawn over all of them.
            val markTops = remember { mutableStateMapOf<OnboardingStep, Float>() }
            val previewTops = remember { mutableStateMapOf<OnboardingStep, Float>() }
            val scrollStates = remember { mutableStateMapOf<OnboardingStep, ScrollState>() }
            var pagerTop by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clipToBounds()
                    .onGloballyPositioned { pagerTop = it.positionInRoot().y },
            ) {
                HorizontalPager(
                    modifier = Modifier.fillMaxSize(),
                    state = pagerState,
                    // The pages next to the one shown are laid out as well, so that the mark knows where it is going
                    // before the first frame of a turn.
                    beyondViewportPageCount = 1,
                    key = { steps.getOrNull(it) ?: it },
                ) { page ->
                    steps.getOrNull(page)?.let { step ->
                        OnboardingPagerPage(
                            holders = holders,
                            pagerState = pagerState,
                            page = page,
                            step = step,
                            waitingImportName = importReport?.waitingName?.takeUnless { destination.isOpenedFromSettings },
                            footer = if (step == steps.last()) lastPageFooter else NO_FOOTER,
                            markTops = markTops,
                            previewTops = previewTops,
                            isPreviewShared = { pagerState.onboardingFrame(currentSteps)?.let(::isOnboardingPreviewShared) == true },
                            scrollStates = scrollStates,
                            isCompact = isCompact,
                        )
                    }
                }
                OnboardingPreviewLayer(
                    pagerState = pagerState,
                    steps = steps,
                    previewTops = previewTops,
                    scrollStates = scrollStates,
                    pagerTop = pagerTop,
                    sideMargin = sideMargin,
                    look = userPreferences.onboardingChordLook(),
                )
                OnboardingMarkLayer(
                    pagerState = pagerState,
                    steps = steps,
                    markTops = markTops,
                    scrollStates = scrollStates,
                    pagerTop = pagerTop,
                    isCompact = isCompact,
                )
            }
            OnboardingBottomBar(
                modifier = Modifier.padding(bottom = bottomMargin),
                steps = steps,
                currentStep = currentStep,
                pagerPosition = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                isLast = isLast,
                isOpenedFromSettings = destination.isOpenedFromSettings,
                isImportWaiting = importReport != null,
                sideMargin = sideMargin,
                onBack = holders.navigator::navigateBack,
                onNext = { holders.navigator.showNextOnboardingStep(screenAfter = holders.importReportState.screenAfterOnboarding()) },
            )
        }
        OnboardingSkipButton(
            modifier = Modifier.align(Alignment.TopEnd),
            isVisible = !isLast,
            isOpenedFromSettings = destination.isOpenedFromSettings,
            isBesidePages = isSkipBesidePages,
            onClose = holders.navigator::closeOnboarding,
        )
    }
}

/** Keeps the pager on `Navigator.onboardingStep` and the step on the page a swipe settles on, among [steps]. */
@Composable
private fun PagerFollowingSteps(
    navigator: Navigator,
    pagerState: PagerState,
    steps: List<OnboardingStep>,
) {
    val currentSteps by rememberUpdatedState(steps)
    val backProgress = rememberBackGestureProgress(navigator)
    // The pager follows the step, and a back gesture moves it with the finger towards the page before, inside one scroll
    // that lasts the gesture (as the settings screen's pages do); letting go animates on from wherever it left the pages,
    // to the page before, which the handler has just made the step, or back where it was for a cancelled gesture.
    val pagerFollowingStep = remember { PagerFollowingStep() }
    LaunchedEffect(pagerState) {
        snapshotFlow { navigator.onboardingStep to (backProgress() != null) }.collectLatest { (step, isGestureInProgress) ->
            pagerFollowingStep.isMoving = true
            try {
                pagerState.followStep(page = currentSteps.indexOf(step).coerceAtLeast(0), isGestureInProgress = isGestureInProgress, backProgress = backProgress)
            } finally {
                pagerFollowingStep.isMoving = false
            }
        }
    }
    // A page settled on by a swipe becomes the step. Not one settled on while the pager is following the step, which can
    // pass through a page on its way when a second Next or Back takes over from the first.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val step = currentSteps.getOrNull(page)
            if (!pagerFollowingStep.isMoving && step != null && step != navigator.onboardingStep) navigator.showOnboardingStepIfOpen(step)
        }
    }
}

/**
 * How far a back gesture to the page before has got, null while there is none.
 *
 * Claims the back gesture while there is a page to go back to, rather than leaving it to the back stack's handler, which
 * would preview the screen under the onboarding while the finger is down and then only change the page once it lifts.
 * Registered whether or not it is enabled, since a handler that comes and goes changes the order the dispatcher picks
 * between handlers in.
 */
@Composable
private fun rememberBackGestureProgress(navigator: Navigator): () -> Float? {
    val backGesture = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = backGesture,
        isBackEnabled = navigator.isOnboardingBackToPreviousStep,
        onBackCompleted = navigator::navigateBack,
    )
    return remember(backGesture) {
        {
            (backGesture.transitionState as? NavigationEventTransitionState.InProgress)
                ?.takeIf { it.direction == NavigationEventTransitionState.TRANSITIONING_BACK }
                ?.latestEvent
                ?.progress
        }
    }
}

/**
 * Moves the pager to [page]: with the finger, inside one scroll that lasts a back gesture ([isGestureInProgress],
 * [backProgress]), or animated there otherwise, from wherever a gesture, a swipe, or a turn left it.
 */
private suspend fun PagerState.followStep(page: Int, isGestureInProgress: Boolean, backProgress: () -> Float?) {
    if (isGestureInProgress && page > 0) {
        scroll {
            snapshotFlow { backProgress() }.filterNotNull().collect { progress ->
                val pageWidth = layoutInfo.pageSize + layoutInfo.pageSpacing
                val position = currentPage + currentPageOffsetFraction
                scrollBy((page - progress - position) * pageWidth)
            }
        }
    } else if (currentPage != page || currentPageOffsetFraction != 0f) {
        animateScrollToPage(page)
    }
}

private val NO_FOOTER: @Composable () -> Unit = {}

/** Whether the pager is on its way to the step rather than being moved by the user. Not a state: nothing draws it. */
private class PagerFollowingStep(var isMoving: Boolean = false)

/**
 * The page of [step] in the pager, telling the screen where it keeps the mark's place ([markTops]) and its preview
 * ([previewTops]), and what it scrolls by ([scrollStates]), since what is drawn over the pages follows them. Its own
 * preview is hidden while the one over the pages stands for it ([isPreviewShared]).
 */
@Composable
private fun OnboardingPagerPage(
    holders: OnboardingHolders,
    pagerState: PagerState,
    page: Int,
    step: OnboardingStep,
    waitingImportName: String?,
    footer: @Composable () -> Unit,
    markTops: MutableMap<OnboardingStep, Float>,
    previewTops: MutableMap<OnboardingStep, Float>,
    isPreviewShared: () -> Boolean,
    scrollStates: MutableMap<OnboardingStep, ScrollState>,
    isCompact: Boolean,
) {
    val pageOffset = remember(pagerState, page) { { (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction } }
    val scrollState = rememberScrollState()
    DisposableEffect(step, scrollState) {
        scrollStates[step] = scrollState
        onDispose { scrollStates.remove(step) }
    }
    CompositionLocalProvider(
        LocalOnboardingPageOffset provides pageOffset,
        LocalOnboardingPageFooter provides footer,
        LocalOnboardingPageScrollState provides scrollState,
    ) {
        OnboardingStepPage(
            holders = holders,
            step = step,
            waitingImportName = waitingImportName,
            markModifier = Modifier.onGloballyPositioned { markTops[step] = it.positionInRoot().y },
            previewModifier = Modifier
                .onGloballyPositioned { previewTops[step] = it.positionInRoot().y }
                .graphicsLayer { alpha = if (isPreviewShared()) 0f else 1f },
            isCompact = isCompact,
        )
    }
}

/**
 * The mark over the pages, at the pager's position as it is in this frame. A composable of its own, so that a turn
 * recomposes the mark on every frame rather than the screen.
 */
@Composable
private fun BoxScope.OnboardingMarkLayer(
    pagerState: PagerState,
    steps: List<OnboardingStep>,
    markTops: Map<OnboardingStep, Float>,
    scrollStates: Map<OnboardingStep, ScrollState>,
    pagerTop: Float,
    isCompact: Boolean,
) {
    // Shrinks into the top of its place as the place collapses in a window too short for it, fading as it goes, and
    // grows back out of it the other way; a window that starts short starts without it rather than watching it leave.
    val presence by animateFloatAsState(if (isCompact) 0f else 1f, animationSpec = tween(ONBOARDING_MARK_RESIZE_MILLIS))
    if (presence == 0f) return
    val frame = pagerState.onboardingFrame(steps) ?: return
    val top = onboardingMarkTop(frame, markTops) ?: return
    // A page that scrolls takes the mark up under the bar with it, so the mark fades into the top edge as the page does;
    // left out of that fade, it would be cut off in one line at the edge of the inset the page stays clear of.
    Box(
        modifier = Modifier
            .matchParentSize()
            .fadingTopEdge { onboardingMarkScrolled(frame) { step -> scrollStates[step]?.value ?: 0 } },
    ) {
        OnboardingMark(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(x = 0, y = (top - pagerTop).roundToInt()) }
                .graphicsLayer {
                    // Faster than it shrinks, so that the fade reads as one with the shrink rather than as a smaller mark.
                    alpha = presence * presence
                    scaleX = presence
                    scaleY = presence
                    transformOrigin = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 0f)
                },
            frame = frame,
        )
    }
}

/** The page of one step, with the settings it reads and the setters it writes through. */
@Composable
private fun OnboardingStepPage(
    holders: OnboardingHolders,
    step: OnboardingStep,
    waitingImportName: String?,
    markModifier: Modifier,
    previewModifier: Modifier,
    isCompact: Boolean,
) {
    val userPreferences by holders.userPreferences.collectAsStateWithLifecycle()
    val notation = userPreferences?.chordSpelling?.notation
    when (step) {
        OnboardingStep.WELCOME -> WelcomeStep(
            markModifier = markModifier,
            language = userPreferences?.language,
            waitingImportName = waitingImportName,
            isCompact = isCompact,
            uiMode = userPreferences?.uiMode,
            themeColor = userPreferences?.themeColor,
            onLanguageClicked = { holders.dialogHost.showDialog(DialogType.AppLanguage) },
            onUiModeSelected = holders.preferencesController::setUiMode,
            onThemeColorSelected = holders.preferencesController::setThemeColor,
        )

        OnboardingStep.INSTRUMENT -> InstrumentStep(
            markModifier = markModifier,
            instrument = userPreferences?.instrument ?: UserPreferences.Instrument.GUITAR,
            tuning = userPreferences?.instrumentTuning,
            chordTuning = userPreferences?.chordTuning(),
            notation = (notation ?: UserPreferences.Notation.STANDARD).toChordNotation(),
            isOnlySinging = userPreferences?.areChordsEnabled == false,
            singerTools = userPreferences.singerTools,
            isCompact = isCompact,
            onInstrumentClicked = { holders.dialogHost.showDialog(DialogType.Instrument) },
            onTuningClicked = { holders.dialogHost.showDialog(DialogType.Tuning) },
            onOnlySingingChanged = rememberOnlySingingChange(userPreferences.singerTools, holders.preferencesController::setOnlySinging),
            onMetronomeChanged = holders.preferencesController::setMetronomeEnabled,
            onTunerChanged = holders.preferencesController::setTunerEnabled,
            onScalesChanged = holders.preferencesController::setScalesEnabled,
        )

        OnboardingStep.CHORDS -> ChordsStep(
            markModifier = markModifier,
            previewModifier = previewModifier,
            look = userPreferences.onboardingChordLook(),
            isCompact = isCompact,
            onChordsInlineChanged = holders.preferencesController::setChordsShownInline,
            onChordBackgroundsChanged = holders.preferencesController::setChordBackgroundsShown,
            uiMode = userPreferences?.uiMode,
            themeColor = userPreferences?.themeColor,
            accentColor = userPreferences?.accentColor,
            onAccentColorSelected = holders.preferencesController::setAccentColor,
        )

        OnboardingStep.NOTATION -> NotationStep(
            markModifier = markModifier,
            previewModifier = previewModifier,
            look = userPreferences.onboardingChordLook(),
            isCompact = isCompact,
            onNotationSelected = holders.preferencesController::setNotation,
        )

        OnboardingStep.SYNC -> {
            val syncState by holders.syncController.syncState.collectAsStateWithLifecycle()
            SyncStep(
                markModifier = markModifier,
                syncState = syncState,
                isCompact = isCompact,
                syncProviders = holders.syncController.syncProviders,
                onConnect = holders.connectSyncProvider,
                onCancel = holders.syncController::cancelSyncConnection,
            )
        }
    }
}
