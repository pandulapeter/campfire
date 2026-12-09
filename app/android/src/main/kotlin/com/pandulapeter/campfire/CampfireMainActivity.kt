/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import android.app.ActivityManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.KeyboardShortcutGroup
import android.view.Menu
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.source.remote.implementation.auth.isAwaitingSyncRedirect
import com.pandulapeter.campfire.data.source.remote.implementation.auth.onSyncConsentResult
import com.pandulapeter.campfire.data.source.remote.implementation.auth.onSyncRedirectReceived
import com.pandulapeter.campfire.data.source.remote.implementation.auth.syncConsentRequests
import com.pandulapeter.campfire.data.source.remote.implementation.SyncRedirectScheme
import com.pandulapeter.campfire.data.source.remote.implementation.isSyncRedirect
import com.pandulapeter.campfire.importing.ImportServiceStarter
import com.pandulapeter.campfire.presentation.ui.CampfireAndroidApp
import com.pandulapeter.campfire.presentation.ui.platform.SetlistWidgetPinner
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportWork
import com.pandulapeter.campfire.metronome.CampfireMetronomeService
import com.pandulapeter.campfire.shortcuts.LauncherShortcutPublisher
import com.pandulapeter.campfire.shortcuts.appLinksToOpen
import com.pandulapeter.campfire.shortcuts.isAppLink
import com.pandulapeter.campfire.shortcuts.openAppLink
import com.pandulapeter.campfire.sync.SyncServiceStarter
import com.pandulapeter.campfire.widget.SetlistWidgetPinning
import com.pandulapeter.campfire.widget.WidgetFilesImpl
import com.pandulapeter.campfire.widget.WidgetPlacementImpl
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform

class CampfireMainActivity : ComponentActivity() {

    private var isAppReady = false

    private val syncServiceStarter = SyncServiceStarter(this)

    private val importWork by lazy { KoinPlatform.getKoin().get<ImportWork>() }
    private val importServiceStarter by lazy { ImportServiceStarter(activity = this, workState = importWork.state) }

    /** The theme color the launcher icon is to be in, known once the preferences have been read. */
    private var appIconColor: UserPreferences.ThemeColor? = null

    /** Where the launcher lets the app ask to add a widget, the setlists' Add to home screen; null where it cannot. */
    private val setlistWidgetPinner by lazy {
        if (SetlistWidgetPinning.isSupported(this)) SetlistWidgetPinner { SetlistWidgetPinning.request(context = applicationContext, setlistFileName = it) } else null
    }

    private val widgetFiles by lazy { WidgetFilesImpl(context = applicationContext) }
    private val widgetPlacement by lazy { WidgetPlacementImpl(context = applicationContext) }

    /**
     * Google Drive's sign-in consent, a screen of Play services' own: registered with the activity, so a result that
     * arrives after a rotation still reaches the sign-in waiting for it.
     */
    private val syncConsent = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        onSyncConsentResult(result.resultCode, result.data)
    }

    /** The app's shortcuts as the composition last wrote them, in its language, for the system's list. */
    private var keyboardShortcuts = emptyList<KeyboardShortcutGroup>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isScreenTourRequested()) return startScreenTour()
        // Never the default automatic styles: on Android 10 and later they ask the system to keep the navigation bar
        // readable, which draws a scrim under a three-button bar, and this first call's styles are the ones replayed on
        // every configuration change. The system's theme decides until the app's own is known (CampfireAndroidApp).
        val barStyle = if (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        keepStartupScreenUntilAppIsReady()
        // An intent is acted on once. A recreated activity is handed the intent of the instance before it - on a
        // rotation, and when the system brings the app back after killing it - and one reopened from Recents the
        // intent it was first started with, marked as history. Neither is something the user has just asked for,
        // and importing the same file again would put the import screen up over whatever they did to the
        // song since. An intent that arrives while no instance exists is not lost to this: the system delivers it
        // to onNewIntent once there is one.
        // Ahead of the content on purpose: a redirect that started this process answers an authorization the previous
        // one was killed in the middle of, and it has to be waiting by the time the first composition creates the view
        // model, whose start up asks for it exactly once.
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
            handle(intent)
        }
        // The import's work belongs to the process, and is watched for as long as this activity exists, so that work
        // starting after the app was left still gets its service (see ImportServiceStarter.onImportWorkChanged).
        lifecycleScope.launch { importWork.state.collect { importServiceStarter.onImportWorkChanged() } }
        lifecycleScope.launch { syncConsentRequests.collect { syncConsent.launch(IntentSenderRequest.Builder(it).build()) } }
        setContent {
            CampfireAndroidApp(
                urlOpener = this::openUrl,
                filesToImport = filesToImport,
                sharedTexts = sharedTextsToImport,
                shareLinks = shareLinksToImport,
                appLinks = appLinksToOpen,
                syncNotifier = syncServiceStarter::onSyncNotificationChanged,
                importNotifier = importServiceStarter::onImportNotificationChanged,
                metronomeNotifier = { notification ->
                    // Nothing is done for a click that ended: the service follows the engine itself, since this activity
                    // may be gone by then.
                    if (notification != null) CampfireMetronomeService.start(context = this, notification = notification)
                },
                onAppReady = { isAppReady = true },
                onAppIconChanged = { themeColor ->
                    appIconColor = themeColor
                    AppIconSwitcher.apply(context = this, themeColor = themeColor, isLeaving = false)
                },
                onKeyboardShortcutsChanged = { keyboardShortcuts = it },
                onLauncherShortcutsChanged = { LauncherShortcutPublisher.publish(context = this, shortcuts = it) },
                widgetFiles = widgetFiles,
                widgetPlacement = widgetPlacement,
                setlistWidgetPinner = setlistWidgetPinner,
            )
        }
    }

    /** The list Meta + / shows under this app, the system's own shortcuts above it. */
    override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup>?, menu: Menu?, deviceId: Int) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        data?.addAll(keyboardShortcuts)
    }

    /**
     * Holds whatever the system is showing while the app starts - the splash screen on Android 12 and above, the
     * launch screen's mark on the window background below it - until there is an app behind it to uncover.
     *
     * The system takes it away as soon as the first frame is drawn, and that frame is not the app: the preferences
     * that decide the palette and the language have not been read yet, so it is Campfire's own launch screen. Left
     * alone, the splash would hand over to that and the user would watch two startup screens in a row. Refusing to
     * draw is what postpones the first frame, and with it the handover.
     */
    private fun keepStartupScreenUntilAppIsReady() {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!isAppReady) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                // The starting window shows the mark below Android 12, and the window background stays behind the app for
                // as long as it runs: a resize or the keyboard uncovering a strip of it must show the color alone.
                window.setBackgroundDrawableResource(R.color.campfire_window_background)
                return true
            }
        })
    }

    /**
     * Where the first switch of the launcher icon is made (see [AppIconSwitcher]), the one that closes the task: as the
     * user leaves. A stop that only recreates the activity is not leaving, and neither is one caused by another app's
     * screen coming up inside this task - the document picker, the share sheet, Google Drive's consent - which the
     * switch would close along with it, nor is a stop with a click playing, which is the screen being locked over a song
     * on a music stand: closing the task would silence it. Dropbox's consent page opens in the browser's own task, so
     * nothing covers this one, but the user is still coming back to it: closing it there would bring the redirect to a
     * new task, on the start screen (a first run's onboarding on its first page), with the authorization given up.
     * Every later switch is made as the color is picked. Whether to switch is decided here; the package manager's work
     * runs on the switcher's own thread a moment after this returns.
     */
    override fun onStop() {
        super.onStop()
        val appIconColor = appIconColor
        if (appIconColor != null && !isChangingConfigurations && !isCoveredWithinTask() && !isAwaitingSyncRedirect && !CampfireMetronomeService.isRunning) {
            AppIconSwitcher.apply(context = this, themeColor = appIconColor, isLeaving = true)
        }
    }

    private fun isCoveredWithinTask() = getSystemService(ActivityManager::class.java).appTasks.any { task ->
        task.taskInfo?.topActivity?.packageName.let { it != null && it != packageName }
    }

    /**
     * The activity is singleTask, so a file opened while Campfire is running arrives here rather than at a new
     * instance - as does one that arrives while the instance is gone, which the system holds until it is back.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /**
     * The four things the system can hand this activity: a file to open, a shared song or setlist's link, the answer to a
     * sync authorization the app sent the user to the browser for, and one of the app's own links, which the launcher
     * shortcuts are.
     *
     * An address in a link's form that does not read as one (the landing page without a payload, a link cut short by a
     * messenger) only brings the app to the front: it is no file, and handing it to the file import would report an
     * unreadable one.
     */
    private fun handle(intent: Intent?) {
        val address = intent?.data?.takeIf { intent.action == Intent.ACTION_VIEW }
        when {
            address == null -> importFrom(intent)
            isSyncRedirect(address.toString(), SyncRedirectScheme(BuildConfig.SYNC_REDIRECT_SCHEME)) -> onSyncRedirectReceived(address.toString())
            ShareLinks.isLinkAddress(address.toString()) -> ShareLinks.parse(address.toString())?.let(::importShareLink)
            isAppLink(address) -> intent.openAppLink(address) { id -> LauncherShortcutPublisher.reportUsed(context = this, id = id) }
            else -> importFrom(intent)
        }
    }

    /**
     * The last moment the service may be started - Android 12 refuses a foreground service started from the
     * background, and the activity is still visible here. A run that leaving the app has just started is already in
     * [syncServiceStarter]: the composition hands it over from its own ON_PAUSE observer, which is told before this.
     * A pause on the way to a rotation is not leaving, and the activity that follows takes over.
     */
    override fun onPause() {
        super.onPause()
        if (isChangingConfigurations) return
        syncServiceStarter.onLeaving()
        importServiceStarter.onLeaving()
    }

    /**
     * Back in front, a run that is still going shows on the settings screen, and its notification goes; the service is
     * started again should the user leave before it ends.
     */
    override fun onResume() {
        super.onResume()
        syncServiceStarter.onReturned()
        importServiceStarter.onReturned()
    }

    /**
     * What an "open with" or a share carries, whichever of the three shapes the intent uses. A share is a file or
     * a piece of text, and the file wins where an intent has both: the text next to a stream is a caption for it
     * - the file's name, a "sent from" line - and not a second thing to import.
     */
    private fun importFrom(intent: Intent?) {
        val uris = when (intent?.action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            Intent.ACTION_SEND -> listOfNotNull(intent.parcelableExtra(Intent.EXTRA_STREAM))
            Intent.ACTION_SEND_MULTIPLE -> intent.parcelableArrayListExtra(Intent.EXTRA_STREAM).orEmpty()
            else -> emptyList()
        }
        when {
            uris.isNotEmpty() -> importFiles(uris)
            intent?.action == Intent.ACTION_SEND || intent?.action == Intent.ACTION_SEND_MULTIPLE ->
                importSharedTexts(texts = intent.sharedTexts(), subject = intent.getStringExtra(Intent.EXTRA_SUBJECT))
        }
    }
}
