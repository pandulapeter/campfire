/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import android.graphics.Color
import android.view.KeyboardShortcutGroup
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.presentation.ui.platform.LocalFilePicker
import com.pandulapeter.campfire.presentation.ui.platform.LocalMetronomeNotifier
import com.pandulapeter.campfire.presentation.ui.platform.LocalSetlistWidgetPinner
import com.pandulapeter.campfire.presentation.ui.platform.LocalSyncNotifier
import com.pandulapeter.campfire.presentation.ui.platform.ImportNotifier
import com.pandulapeter.campfire.presentation.ui.platform.LocalImportNotifier
import com.pandulapeter.campfire.presentation.ui.platform.MetronomeNotifier
import com.pandulapeter.campfire.presentation.ui.platform.SetlistWidgetPinner
import com.pandulapeter.campfire.presentation.ui.platform.SharedTextPayload
import com.pandulapeter.campfire.presentation.ui.platform.SyncNotificationPermissionEffect
import com.pandulapeter.campfire.presentation.ui.platform.SyncNotifier
import com.pandulapeter.campfire.presentation.ui.platform.readInstallReferrer
import com.pandulapeter.campfire.presentation.ui.theme.appIconThemeColor
import com.pandulapeter.campfire.presentation.ui.platform.rememberAndroidFilePicker
import com.pandulapeter.campfire.presentation.ui.shortcuts.LauncherShortcuts
import com.pandulapeter.campfire.presentation.ui.shortcuts.LauncherShortcutsEffect
import com.pandulapeter.campfire.presentation.ui.widget.WidgetFiles
import com.pandulapeter.campfire.presentation.ui.widget.WidgetPlacement
import com.pandulapeter.campfire.presentation.ui.widget.WidgetSnapshotEffect
import com.pandulapeter.campfire.presentation.ui.theme.isDarkTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Android shell of the shared UI: keeps the system bar icons in sync with the selected theme (which can differ from
 * the system theme), lets the URL opener follow it too, and takes what is dragged onto it from another app
 * ([libraryDropTarget]).
 *
 * @param urlOpener Opens the given URL, styled for the given theme, and says whether anything could open it.
 * @param filesToImport Files from an "open with" or a share, read by the activity that received the intent; the files
 *   of a pick that outlived its process join them here.
 * @param sharedTexts Texts shared to Campfire, read from the intent by the same activity.
 * @param shareLinks Campfire links the app was opened with (the App Link, `campfire://s/`), read by the same activity.
 * @param appLinks The app's own `campfire://` links the app was opened with, a launcher shortcut's among them
 *   ([AppLinksEffect]), read by the same activity.
 * @param syncNotifier Starts and stops the foreground service a running sync needs, which lives in the application
 *   module because that is where the manifest is.
 * @param importNotifier Hands the words of the foreground service an import needs once the app is left to the shell,
 *   which starts and stops that service itself.
 * @param metronomeNotifier Starts the media playback service a playing metronome is kept alive and controlled by, for
 *   the same reason.
 * @param onAppReady Released when the app itself is on screen, which is what the activity holds the system splash
 *   screen until: the frame that would otherwise take it away is the launch screen rather than the app.
 * @param onAppIconChanged Told the theme color the launcher icon is to be in (`appIconThemeColor`), once the
 *   preferences have been read and whenever it changes, for the activity to switch the launcher entry to.
 * @param onKeyboardShortcutsChanged Told the shortcuts for the system's list (Meta + /), whenever they change, for the
 *   activity to answer `onProvideKeyboardShortcuts` with ([SystemKeyboardShortcutsEffect]).
 * @param onLauncherShortcutsChanged Told the launcher shortcuts, in the app's language, whenever they change, for the
 *   activity to hand the launcher ([LauncherShortcutsEffect]).
 * @param widgetFiles Where the home screen widgets read their snapshot and its covers, which the app writes whenever
 *   what they show changes ([WidgetSnapshotEffect]); none writes nothing.
 * @param widgetPlacement Which widgets are on the home screen, which decides the covers made for them.
 */
@Composable
fun BoundedSavedStateScope.CampfireAndroidApp(
    viewModel: CampfireViewModel = koinViewModel(),
    urlOpener: (url: String, isDarkTheme: Boolean) -> Boolean,
    filesToImport: Flow<List<ImportedFile>> = emptyFlow(),
    sharedTexts: Flow<SharedTextPayload> = emptyFlow(),
    shareLinks: Flow<SharedLink> = emptyFlow(),
    appLinks: Flow<String> = emptyFlow(),
    syncNotifier: SyncNotifier = SyncNotifier { },
    importNotifier: ImportNotifier = ImportNotifier { },
    metronomeNotifier: MetronomeNotifier = MetronomeNotifier { },
    onAppReady: () -> Unit = {},
    onAppIconChanged: (UserPreferences.ThemeColor) -> Unit = {},
    onKeyboardShortcutsChanged: (List<KeyboardShortcutGroup>) -> Unit = {},
    onLauncherShortcutsChanged: (LauncherShortcuts) -> Unit = {},
    widgetFiles: WidgetFiles? = null,
    widgetPlacement: WidgetPlacement? = null,
    setlistWidgetPinner: SetlistWidgetPinner? = null,
) {
    val userPreferences by viewModel.userPreferences.collectAsStateWithLifecycle()
    val isDarkTheme = userPreferences?.uiMode.isDarkTheme()
    val appIconThemeColor = userPreferences?.appIconThemeColor
    LaunchedEffect(appIconThemeColor) { appIconThemeColor?.let(onAppIconChanged) }
    // The permission the foreground service's notification needs, asked for here because the shell is what knows
    // that this platform has one to ask for at all. Only whether sync is connected is collected, since the state
    // changes with every file a run moves and the shell's root would otherwise recompose with it; it starts from the
    // state of the moment, so that a composition starting in the middle of a run does not ask a frame late.
    val isSyncConnected by remember(viewModel) {
        viewModel.syncController.syncState.map { it is SyncState.Connected }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(viewModel.syncController.syncState.value is SyncState.Connected)
    SyncNotificationPermissionEffect(isSyncConnected = isSyncConnected)
    SystemKeyboardShortcutsEffect(viewModel = viewModel, onChanged = onKeyboardShortcutsChanged)
    LauncherShortcutsEffect(preferencesController = viewModel.preferencesController, onChanged = onLauncherShortcutsChanged)
    if (widgetFiles != null && widgetPlacement != null) {
        WidgetSnapshotEffect(
            screenData = viewModel.libraryState.screenData,
            preferencesController = viewModel.preferencesController,
            isSyncing = viewModel.syncController.isSyncing,
            files = widgetFiles,
            placement = widgetPlacement,
            getCoverArt = koinInject(),
        )
    }
    AppLinksEffect(viewModel = viewModel, appLinks = appLinks, widgetFiles = widgetFiles)
    AudiencePresentationEffect(controller = viewModel.audienceController)
    val activity = LocalActivity.current as? ComponentActivity
    // Android clears the view model with every activity that is destroyed outside a configuration change, finishing
    // or not ("Don't keep activities" destroys it on every trip to the background), and only a finishing one is the
    // app being left. Registered after ComponentActivity's own observer, so it hears ON_DESTROY first: the lifecycle
    // tells observers of a downward move newest first, and the view model is cleared by that older observer.
    DisposableEffect(activity, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            // Not for a configuration change, which keeps the view model: a flag set then would outlive it and answer a
            // later clear that this observer did not hear (an activity destroyed before its first composition).
            if (event == Lifecycle.Event.ON_DESTROY && activity != null && !activity.isChangingConfigurations) {
                viewModel.appExitController.onHostDestroyed(isFinishing = activity.isFinishing)
            }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }
    // enableEdgeToEdge replays the styles of its first call (the activity's, made before the theme is known) on every
    // configuration change, so the app's own are applied again after each one, or a rotation would bring back the
    // system's contrast scrim under a three-button navigation bar and the icon colors of the system's theme.
    val configuration = LocalConfiguration.current
    LaunchedEffect(activity, isDarkTheme, configuration) {
        activity?.enableEdgeToEdge(
            statusBarStyle = if (isDarkTheme) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = if (isDarkTheme) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
    }
    // The view model asks only once, however many compositions it outlives, and reads in its own scope rather than this
    // effect's, so the application context is what the read may hold on to, never the activity.
    val applicationContext = LocalContext.current.applicationContext
    LaunchedEffect(viewModel) { viewModel.firstRunController.importInstallReferrerLink { readInstallReferrer(applicationContext) } }
    val filePicker = rememberAndroidFilePicker()
    LaunchedEffect(filePicker, viewModel) {
        filePicker.orphanedExportResults.collect { isWritten -> if (!isWritten) viewModel.exportController.onExportFailed() }
    }
    OrphanedPicturesEffect(filePicker = filePicker, viewModel = viewModel)
    OrphanedAttachmentsEffect(filePicker = filePicker, viewModel = viewModel)
    val allFilesToImport = remember(filesToImport, filePicker) { merge(filesToImport, filePicker.orphanedFiles) }
    CompositionLocalProvider(
        LocalFilePicker provides filePicker,
        LocalSyncNotifier provides syncNotifier,
        LocalImportNotifier provides importNotifier,
        LocalMetronomeNotifier provides metronomeNotifier,
        LocalSetlistWidgetPinner provides setlistWidgetPinner,
    ) {
        ProvideSystemBars(activity = activity, fullscreen = viewModel.navigator.songFullscreen) {
            Box(modifier = Modifier.fillMaxSize().libraryDropTarget(viewModel)) {
                CampfireApp(
                    viewModel = viewModel,
                    urlOpener = { url -> if (!urlOpener(url, isDarkTheme)) viewModel.exportController.onLinkNotOpened(url) },
                    filesToImport = allFilesToImport,
                    sharedTexts = sharedTexts,
                    shareLinks = shareLinks,
                    onAppReady = onAppReady,
                )
            }
        }
    }
}
