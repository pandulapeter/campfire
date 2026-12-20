/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.pandulapeter.campfire.CampfireMainActivity
import com.pandulapeter.campfire.R
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.presentation.ui.platform.MetronomeNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform

/**
 * Keeps the process alive while a click plays, and is the click's face to the system: a media session, which the lock
 * screen, the headset's button and Bluetooth controls talk to, and its media notification with Stop.
 *
 * Like the sync service it plays nothing itself - the engine is the `Metronome` singleton, whose audio output also owns
 * the audio focus and the headphones being pulled - and it follows the engine's own state rather than being told, since
 * the activity that started it may be gone by the time the click ends - from `onStartCommand` on, once it is in the
 * foreground, since stopping before that is a crash. The session's Pause pauses ([Metronome.pause]); a stop ends the
 * session, unless a song's backing holds the pause ([Metronome.isResumable]): the session then shows it paused, its
 * Play resuming it ([Metronome.requestPlay]), out of the foreground with a notification that can be swiped away, as
 * media apps do, since nothing plays. The pause forgotten in the app, or the notification swiped away or stopped, ends
 * the session; a swipe forgets nothing in the app, whose Resume stays.
 *
 * Started by the activity the moment a click starts, which is always a tap with the app in front, so the background
 * start restrictions never apply; the words arrive in the intent so that the notification is in the language chosen
 * in the app. A media session's notification needs no notification permission. Back in the foreground from a pause, it
 * is started by the session's Play or the notification's Resume, both a press the system allows a background start for.
 */
class CampfireMetronomeService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val metronome by lazy { KoinPlatform.getKoin().get<Metronome>() }
    private var session: MediaSession? = null
    private var isInForeground = false
    private var isPaused = false
    private var words: MetronomeNotification? = null
    private var stateJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        session = MediaSession(this, SESSION_TAG).apply {
            setCallback(object : MediaSession.Callback() {
                // A song's backing keeps its place on a pause (`Metronome.pause`), which Play resumes; a stop ends it.
                override fun onPause() = metronome.pause()

                override fun onPlay() = metronome.requestPlay()

                override fun onStop() {
                    metronome.stop()
                    if (isPaused) stop()
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                metronome.stop()
                stop()
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                // A notification outliving the process it was paused in (killed while the pause was held) names nothing.
                if (words == null) stop() else metronome.requestPlay()
                return START_NOT_STICKY
            }
            ACTION_DISMISS -> {
                if (isPaused || words == null) stop()
                return START_NOT_STICKY
            }
        }
        words = MetronomeNotification(
            channelName = intent?.getStringExtra(EXTRA_CHANNEL_NAME).orEmpty(),
            title = intent?.getStringExtra(EXTRA_TITLE).orEmpty(),
            artist = intent?.getStringExtra(EXTRA_ARTIST).orEmpty(),
            stopLabel = intent?.getStringExtra(EXTRA_STOP_LABEL).orEmpty(),
            resumeLabel = intent?.getStringExtra(EXTRA_RESUME_LABEL).orEmpty(),
        )
        // A start always arrives with a click playing, and one through startForegroundService must reach the foreground
        // whatever the engine did meanwhile, so it is shown playing first and corrected by the engine's state below.
        if (isPaused) showPaused() else showPlaying()
        isRunning = true
        // Followed only from here, once the service is in the foreground: stopping before startForeground is a crash, and a
        // collector that saw (and had to ignore) a stop earlier would not be told about the next one, a StateFlow never
        // repeating the value a collector last got. The first value is the state of the moment, so a click that stopped
        // between the intent being sent and its arrival here is ended at once.
        if (stateJob == null) stateJob = scope.launch { followEngine() }
        // Not sticky: a click whose process the system killed is over, and a session for it would be a lie.
        return START_NOT_STICKY
    }

    /**
     * Shows the session as the engine plays it, paused while a pause is held, else ended. A stop is not final for a moment
     * after a pause, either way: the engine stops on its own before the app holds the pause it makes, and a held pause is
     * let go of before the engine plays it again.
     */
    private suspend fun followEngine() = combine(metronome.playback, metronome.isResumable, ::Pair).collectLatest { (playback, isResumable) ->
        when {
            playback is MetronomePlayback.Playing -> showPlaying()
            isResumable -> showPaused()
            else -> {
                if (isPaused || (playback as? MetronomePlayback.Stopped)?.reason in PAUSING_REASONS) delay(PAUSE_GRACE_MILLIS)
                stop()
            }
        }
    }

    /**
     * Swiping the app away is a request for silence, and this is where it arrives: the manifest leaves stopWithTask off,
     * since a service stopped with its task is never told, and the engine would play on in a process nobody can see.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        metronome.stop()
        stop()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        // The system ends a service left out of the foreground once the app has been in the background for a while: a
        // paused notification left behind would offer a Resume nobody answers.
        if (isPaused) notificationManager().cancel(NOTIFICATION_ID)
        isRunning = false
        session?.release()
        session = null
        scope.cancel()
        super.onDestroy()
    }

    private fun showPlaying() {
        val words = words ?: return
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_STOP or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE)
                .setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build()
        )
        session?.setMetadata(metadataOf(words))
        val notification = buildNotification(words, isPaused = false)
        isPaused = false
        try {
            startForeground(notification)
            isInForeground = true
        } catch (exception: Exception) {
            // Refused only coming back from a pause in the background without a press the system counts: the click
            // plays on and stays reachable, only less sure to survive the app being in the background.
            println("Could not bring the metronome service back to the foreground: ${exception.message}")
            notificationManager().notify(NOTIFICATION_ID, notification)
        }
    }

    private fun showPaused() {
        val words = words ?: return
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_STOP or PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PLAY_PAUSE)
                .setState(PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
                .build()
        )
        if (!isPaused) println("Metronome service: paused, a song's backing holding its place")
        isPaused = true
        val notification = buildNotification(words, isPaused = true)
        // Posted as the foreground's own notification and then let go of: a media notification needs no permission only
        // as a foreground service's, so one posted after leaving the foreground is dropped where it was not granted.
        if (isInForeground) {
            startForeground(notification)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            isInForeground = false
        } else {
            notificationManager().notify(NOTIFICATION_ID, notification)
        }
    }

    private fun startForeground(notification: Notification) = ServiceCompat.startForeground(
        this,
        NOTIFICATION_ID,
        notification,
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
    )

    private fun stop() {
        if (isInForeground) ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        // A paused notification is the service's no longer, and one from a process that ended is nobody's.
        notificationManager().cancel(NOTIFICATION_ID)
        isInForeground = false
        isPaused = false
        isRunning = false
        stopSelf()
    }

    private fun metadataOf(words: MetronomeNotification) = MediaMetadata.Builder()
        .putString(MediaMetadata.METADATA_KEY_TITLE, words.title)
        .putString(MediaMetadata.METADATA_KEY_ARTIST, words.artist)
        .build()

    private fun notificationManager() = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun serviceIntent(requestCode: Int, action: String) = PendingIntent.getService(
        this,
        requestCode,
        Intent(this, CampfireMetronomeService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private fun buildNotification(words: MetronomeNotification, isPaused: Boolean): Notification {
        createChannel(words.channelName)
        // Android 9 to 12 draw a media notification's own actions, by their icons alone; later ones draw the session's.
        val stop = action(R.drawable.ic_notification_stop, words.stopLabel, serviceIntent(1, ACTION_STOP))
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_metronome)
            .setContentTitle(words.title)
            .setContentText(words.artist)
            .setOngoing(!isPaused)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            // Brings the task that is there to the front rather than starting the app again, which would not stop the
            // click either way: the engine keeps where it was started (its origin), and a fresh screen reads it.
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, CampfireMainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE,
                )
            )
            .apply {
                if (isPaused) {
                    addAction(action(R.drawable.ic_notification_play, words.resumeLabel, serviceIntent(2, ACTION_RESUME)))
                    addAction(stop)
                    setDeleteIntent(serviceIntent(3, ACTION_DISMISS))
                    setStyle(Notification.MediaStyle().setMediaSession(session?.sessionToken).setShowActionsInCompactView(0, 1))
                } else {
                    addAction(stop)
                    setStyle(Notification.MediaStyle().setMediaSession(session?.sessionToken).setShowActionsInCompactView(0))
                }
            }
            .build()
    }

    private fun action(icon: Int, label: String, intent: PendingIntent) =
        Notification.Action.Builder(Icon.createWithResource(this, icon), label, intent).build()

    /** Low importance: a playing click is something to be able to reach, not something to be interrupted by. */
    private fun createChannel(channelName: String) {
        notificationManager().createNotificationChannel(
            NotificationChannel(CHANNEL_ID, channelName, NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            }
        )
    }

    companion object {
        /**
         * Whether the service runs (playing in the foreground, or paused out of it), for the activity to update its words
         * with a plain start rather than a foreground one: an app with a running service may start it from anywhere,
         * while a foreground start from the background is refused. Process-wide, like the service.
         */
        @Volatile
        var isRunning = false
            private set

        /** The engine's stops that a song's backing may turn into a pause, which the session waits a moment for. */
        private val PAUSING_REASONS = setOf(
            MetronomeStopReason.PAUSED_REMOTELY,
            MetronomeStopReason.AUDIO_INTERRUPTED,
            MetronomeStopReason.OUTPUT_DISCONNECTED,
            MetronomeStopReason.AUDIO_REFUSED,
        )
        private const val PAUSE_GRACE_MILLIS = 500L
        private const val SESSION_TAG = "Metronome"
        private const val CHANNEL_ID = "metronome"
        private const val NOTIFICATION_ID = 2
        private const val ACTION_STOP = "com.pandulapeter.campfire.action.STOP_METRONOME"
        private const val ACTION_RESUME = "com.pandulapeter.campfire.action.RESUME_METRONOME"
        private const val ACTION_DISMISS = "com.pandulapeter.campfire.action.DISMISS_METRONOME"
        private const val EXTRA_CHANNEL_NAME = "channelName"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_ARTIST = "artist"
        private const val EXTRA_STOP_LABEL = "stopLabel"
        private const val EXTRA_RESUME_LABEL = "resumeLabel"

        /**
         * Starts the service as a click starts, which is always a tap with the app in front, and hands it new words as
         * they change.
         */
        fun start(context: Context, notification: MetronomeNotification) {
            val intent = Intent(context, CampfireMetronomeService::class.java)
                .putExtra(EXTRA_CHANNEL_NAME, notification.channelName)
                .putExtra(EXTRA_TITLE, notification.title)
                .putExtra(EXTRA_ARTIST, notification.artist)
                .putExtra(EXTRA_STOP_LABEL, notification.stopLabel)
                .putExtra(EXTRA_RESUME_LABEL, notification.resumeLabel)
            try {
                if (isRunning) context.startService(intent) else ContextCompat.startForegroundService(context, intent)
            } catch (exception: Exception) {
                // A notification that cannot be shown must never take the click down with it: it plays on, and only stops
                // surviving the app being left.
                println("Could not start the metronome service: ${exception.message}")
            }
        }
    }
}
