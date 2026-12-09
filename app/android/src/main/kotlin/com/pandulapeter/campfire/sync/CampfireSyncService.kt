/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.sync

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.pandulapeter.campfire.CampfireMainActivity
import com.pandulapeter.campfire.R
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.domain.api.sync.CancelSynchronizationBySystemUseCase
import com.pandulapeter.campfire.domain.api.sync.CancelSynchronizationUseCase
import com.pandulapeter.campfire.domain.api.sync.GetSyncStateUseCase
import com.pandulapeter.campfire.presentation.ui.platform.BackgroundNotificationScheduler
import com.pandulapeter.campfire.presentation.ui.platform.syncProgressBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps the process alive for as long as a sync run lasts, and shows the run as a notification.
 *
 * Without it, a run would end the moment the user left the app: Android stops a process nobody can see, and a
 * library of a few hundred songs takes longer than the few seconds that buys. The service does no syncing of its
 * own - the run lives in `SyncRepository`, which is a singleton and therefore outlives every screen - it only tells
 * Android that something worth keeping alive is going on, and tells the user the same thing.
 *
 * Every string is handed over in the intent rather than read from resources here, so that the notification follows
 * the language chosen inside the app, which may differ from the system's. They are kept, rather than used once,
 * because the activity is the first thing to go when the user swipes the app away and the run carries on without
 * it: from that point this service is the only thing left that can move the notification along, so it renders the
 * text itself from the words it was given and the state it watches.
 */
class CampfireSyncService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var latestSyncState: SyncState = SyncState.Disconnected
    private var isInForeground = false
    private var words: Words? = null
    private var completed = 0
    private var total = 0
    private var isChecking = false
    private val scheduler = BackgroundNotificationScheduler(
        scope = scope,
        updateInterval = 500.milliseconds,
        handoverGrace = 2.seconds,
        postUpdate = ::updateNotification,
        release = ::stop,
        isRunGoing = { latestSyncState.progress != null },
    )

    /** The translated words of one run, kept for as long as it lasts. See the note on the class. */
    private data class Words(
        val channelName: String,
        val title: String,
        val preparingBody: String,
        val progressBodyFormat: String,
        val checkingBodyFormat: String,
        val stopLabel: String,
    )

    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * The end of the run is watched from here as well as reported by the activity: the activity that started this
     * service is the very thing that may be gone by the time the run ends, and nothing else would take the
     * notification down again. It would say "syncing" for as long as the process lived.
     */
    override fun onCreate() {
        super.onCreate()
        scope.launch {
            KoinPlatform.getKoin().get<GetSyncStateUseCase>().invoke().collect { state ->
                val hadRun = latestSyncState.progress != null
                latestSyncState = state
                val progress = state.progress
                if (progress == null) {
                    scheduleStop()
                    return@collect
                }
                scheduler.cancelRelease()
                // A run chained right behind the one this notification was showing: it starts from preparing rather
                // than from the numbers the last one ended on.
                val isChainedRun = isInForeground && !hadRun
                if (isChainedRun) {
                    completed = 0
                    total = 0
                    isChecking = false
                }
                val wasPreparing = total == 0
                completed = progress.completed
                total = progress.total
                isChecking = progress.isChecking
                // The counts are this service's own business: the activity hands them over only when it starts the
                // service, and once it is gone this is the only thing still talking.
                scheduler.requestUpdate(immediately = isChainedRun || (wasPreparing && total != 0))
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            // Only the notification's own button means "stop the run". The app saying there is nothing left to show
            // means the run is already over, and must never be able to cancel anything - least of all the next run,
            // which is what it did when this arrived just after the user had started one.
            ACTION_STOP -> {
                KoinPlatform.getKoin().get<CancelSynchronizationUseCase>().invoke()
                stop()
            }

            ACTION_DISMISS -> stop()

            else -> {
                words = intent?.toWords() ?: return START_NOT_STICKY
                completed = intent.getIntExtra(EXTRA_COMPLETED, completed)
                total = intent.getIntExtra(EXTRA_TOTAL, total)
                isChecking = intent.getBooleanExtra(EXTRA_IS_CHECKING, isChecking)
                val notification = buildNotification() ?: return START_NOT_STICKY
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
                )
                isInForeground = true
                isRunning = true
                // The run may have ended between the intent being sent and its arrival here.
                if (latestSyncState.progress == null) scheduleStop()
            }
        }
        // Not sticky: a run that the system killed the process of is over, and restarting the service without the
        // app around it would show a notification for something that is not happening.
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        scope.cancel()
        super.onDestroy()
    }

    /**
     * Android allows a data sync service six hours of background time in a day, and takes the app down with a service
     * that is still in the foreground a few seconds after being told they are up. The run is stopped rather than left
     * to carry on without the service: stopped, it writes its index and is taken up again once the app is back in front,
     * while left alone it ends whenever the system freezes a process it no longer has a reason to keep.
     */
    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    override fun onTimeout(startId: Int, fgsType: Int) {
        KoinPlatform.getKoin().get<CancelSynchronizationBySystemUseCase>().invoke()
        stop()
    }

    /**
     * Stops the service once no run has been going for the scheduler's handover grace, for a run chained behind this
     * one to start in (see [BackgroundNotificationScheduler.scheduleRelease]).
     *
     * Only once the service is in the foreground: stopping before then would leave the system waiting for the
     * `startForeground` that `startForegroundService` promised it, which it treats as a crash of the app.
     */
    private fun scheduleStop() {
        if (isInForeground) scheduler.scheduleRelease()
    }

    /**
     * Re-posting under the same id is how a foreground service's notification is updated. Only once it is in the
     * foreground: before that there is nothing to update, and posting anyway would put up a second, ordinary
     * notification that no `stopForeground` would ever take down again.
     */
    private fun updateNotification() {
        if (!isInForeground) return
        val notification = buildNotification() ?: return
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID, notification)
    }

    private fun stop() {
        isInForeground = false
        isRunning = false
        scheduler.cancelRelease()
        scheduler.cancelUpdate()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private val SyncState.progress get() = (this as? SyncState.Connected)?.progress

    private fun Intent.toWords() = Words(
        channelName = getStringExtra(EXTRA_CHANNEL_NAME).orEmpty(),
        title = getStringExtra(EXTRA_TITLE).orEmpty(),
        preparingBody = getStringExtra(EXTRA_PREPARING_BODY).orEmpty(),
        progressBodyFormat = getStringExtra(EXTRA_PROGRESS_BODY_FORMAT).orEmpty(),
        checkingBodyFormat = getStringExtra(EXTRA_CHECKING_BODY_FORMAT).orEmpty(),
        stopLabel = getStringExtra(EXTRA_STOP_LABEL).orEmpty(),
    )

    private fun buildNotification(): Notification? {
        val words = words ?: return null
        // Indeterminate until both sides have been listed, which is also when there is nothing to count yet.
        val body = syncProgressBody(
            progress = SyncProgress(completed = completed, total = total, isChecking = isChecking),
            preparingBody = words.preparingBody,
            progressBodyFormat = words.progressBodyFormat,
            checkingBodyFormat = words.checkingBodyFormat,
        )
        createChannel(words.channelName)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_sync)
            .setContentTitle(words.title)
            .setContentText(body)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, CampfireMainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE,
                )
            )
            .addAction(
                NotificationCompat.Action.Builder(
                    0,
                    words.stopLabel,
                    PendingIntent.getService(
                        this,
                        1,
                        Intent(this, CampfireSyncService::class.java).setAction(ACTION_STOP),
                        PendingIntent.FLAG_IMMUTABLE,
                    ),
                ).build()
            )
            .setProgress(total, completed, total == 0)
            .build()
    }

    /** Low importance: this is something to be able to look at, not something to be interrupted by. */
    private fun createChannel(channelName: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, channelName, NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            }
        )
    }

    companion object {
        /**
         * Whether a started service is in the foreground, for the activity to tell whether a run's progress needs a
         * start at all. Process-wide, like the service.
         */
        @Volatile
        var isRunning = false
            private set

        private const val CHANNEL_ID = "sync"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "com.pandulapeter.campfire.action.STOP_SYNC"
        private const val ACTION_DISMISS = "com.pandulapeter.campfire.action.DISMISS_SYNC"
        private const val EXTRA_CHANNEL_NAME = "channelName"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_PREPARING_BODY = "preparingBody"
        private const val EXTRA_PROGRESS_BODY_FORMAT = "progressBodyFormat"
        private const val EXTRA_CHECKING_BODY_FORMAT = "checkingBodyFormat"
        private const val EXTRA_STOP_LABEL = "stopLabel"
        private const val EXTRA_COMPLETED = "completed"
        private const val EXTRA_TOTAL = "total"
        private const val EXTRA_IS_CHECKING = "isChecking"

        fun intent(
            context: Context,
            channelName: String,
            title: String,
            preparingBody: String,
            progressBodyFormat: String,
            checkingBodyFormat: String,
            stopLabel: String,
            progress: SyncProgress,
        ) = Intent(context, CampfireSyncService::class.java)
            .putExtra(EXTRA_CHANNEL_NAME, channelName)
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_PREPARING_BODY, preparingBody)
            .putExtra(EXTRA_PROGRESS_BODY_FORMAT, progressBodyFormat)
            .putExtra(EXTRA_CHECKING_BODY_FORMAT, checkingBodyFormat)
            .putExtra(EXTRA_STOP_LABEL, stopLabel)
            .putExtra(EXTRA_COMPLETED, progress.completed)
            .putExtra(EXTRA_TOTAL, progress.total)
            .putExtra(EXTRA_IS_CHECKING, progress.isChecking)

        /** Takes the notification down because the run is over. Never cancels anything - see onStartCommand. */
        fun dismissIntent(context: Context) = Intent(context, CampfireSyncService::class.java).setAction(ACTION_DISMISS)

        /**
         * Takes down a notification left behind by a run whose process never came back.
         *
         * The service's own watch on the sync state removes it whenever a run ends while the process is alive, but
         * a process that is killed mid run - swiped away on a device that does not spare it, or shut down under
         * memory pressure - takes that watch with it, and START_NOT_STICKY rightly declines to restart the service
         * just to tidy up. So the next launch does it instead, which is where this is called from. Safe by
         * construction: an application is only ever created once per process, so there is never a live run of this
         * app's own whose notification this could pull out from under it.
         */
        fun clearStaleNotification(context: Context) =
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTIFICATION_ID)
    }
}
