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
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.pandulapeter.campfire.CampfireMainActivity
import com.pandulapeter.campfire.R
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.HeldPauseState
import com.pandulapeter.campfire.metronome.api.model.MediaSessionState
import com.pandulapeter.campfire.metronome.api.model.mediaSessionStateOf
import com.pandulapeter.campfire.metronome.api.model.mediaSessionStates
import com.pandulapeter.campfire.metronome.api.pauseFromSession
import com.pandulapeter.campfire.metronome.api.playFromSession
import com.pandulapeter.campfire.metronome.api.stopFromSession
import com.pandulapeter.campfire.presentation.ui.platform.MetronomeNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.mp.KoinPlatform
import kotlin.time.Duration.Companion.minutes

/**
 * Keeps the process alive while a click plays, and is the click's face to the system: a media session, which the lock
 * screen, the headset's button and Bluetooth controls talk to, and its media notification with Stop.
 *
 * Like the sync service it plays nothing itself - the engine is the `Metronome` singleton, whose audio output also owns
 * the audio focus and the headphones being pulled - and it follows the engine's own state rather than being told, since
 * the activity that started it may be gone by the time the click ends - from `onStartCommand` on, once it is in the
 * foreground, since stopping before that is a crash. What it shows is [mediaSessionStateOf] the engine's playback and
 * where the holder of a song's pause stands ([Metronome.pauseState]), never a timer. The session's Pause pauses
 * ([Metronome.pause]); a held pause shows as paused, its Play resuming it ([playFromSession]), and stays in the
 * foreground for [PAUSED_FOREGROUND], as media apps do: out of it Android ends the service, and the card with it, a minute
 * after the app is left. A resume is in the foreground from the press, whatever its loop takes to arrange, and audible playback never goes without it: one the system refuses
 * the foreground is paused rather than left playing unseen. The pause forgotten in the app, or the notification swiped
 * away or stopped, ends the session; a swipe forgets nothing in the app, whose Resume stays.
 *
 * Started by the activity the moment a click or a song's backing is pressed, which is always a tap with the app in front,
 * so the background start restrictions never apply; the words arrive in the intent so that the notification is in the
 * language chosen in the app. A media session's notification needs no notification permission. Back in the foreground
 * from a pause, it is brought by the session's Play or the notification's Resume, both a press the system allows a
 * background start for.
 */
class CampfireMetronomeService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val metronome by lazy { KoinPlatform.getKoin().get<Metronome>() }
    private var session: MediaSession? = null
    private var isInForeground = false
    private var hasBeenInForeground = false
    private var isPaused = false
    private var words: MetronomeNotification? = null
    private var stateJob: Job? = null

    /** The picture on show ([MetronomeNotification.artwork]), null until it is decoded, and the bytes it is of. */
    private var artwork: Bitmap? = null
    private var artworkBytes: ByteArray? = null
    private var artworkJob: Job? = null

    /** Lets a pause held for [PAUSED_FOREGROUND] go out of the foreground. */
    private var pausedJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        session = MediaSession(this, SESSION_TAG).apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPause() = metronome.pauseFromSession()

                override fun onPlay() = metronome.playFromSession()

                override fun onStop() = stopEverything()

                override fun onCustomAction(action: String, extras: Bundle?) = stopEverything()
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopEverything()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                if (words == null) stop() else metronome.pauseFromSession()
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                // A notification outliving the process it was paused in (killed while the pause was held) names nothing.
                if (words == null) stop() else metronome.playFromSession()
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
            pauseLabel = intent?.getStringExtra(EXTRA_PAUSE_LABEL).orEmpty(),
            resumeLabel = intent?.getStringExtra(EXTRA_RESUME_LABEL).orEmpty(),
            artwork = intent?.getByteArrayExtra(EXTRA_ARTWORK),
            isBacking = intent?.getBooleanExtra(EXTRA_IS_BACKING, false) == true,
        )
        followArtwork(words?.artwork)
        // A start through startForegroundService must reach the foreground whatever the engine did meanwhile, so it is shown
        // as the state of the moment has it, a pause too through the foreground, and corrected by the state followed below.
        if (sessionStateNow() == MediaSessionState.PAUSED) showPaused() else showPlaying()
        isRunning = true
        // Followed only from here, once the service is in the foreground: stopping before startForeground is a crash, and a
        // collector that saw (and had to ignore) a stop earlier would not be told about the next one, a StateFlow never
        // repeating the value a collector last got. The first value is the state of the moment, so a click that stopped
        // between the intent being sent and its arrival here is ended at once.
        if (stateJob == null) stateJob = scope.launch { followEngine() }
        // Not sticky: a click whose process the system killed is over, and a session for it would be a lie.
        return START_NOT_STICKY
    }

    /** Shows the session as [mediaSessionStates] has it: what waits for the holder of a pause keeps what it shows. */
    private suspend fun followEngine() = mediaSessionStates(metronome.playback, metronome.pauseState).collect { state ->
        when (state) {
            MediaSessionState.PLAYING -> showPlaying()
            MediaSessionState.PAUSED -> showPaused()
            MediaSessionState.WAITING -> Unit
            MediaSessionState.ENDED -> stop()
        }
    }

    /** Stops everything, see [stopFromSession]. */
    private fun stopEverything() {
        metronome.stopFromSession()
        stop()
    }

    /**
     * Has the picture [bytes] hold shown once it is decoded, away from the main thread; the one before is let go of at once,
     * so that a song never shows another's, and one already on show is not decoded again.
     */
    private fun followArtwork(bytes: ByteArray?) {
        if (bytes.contentEquals(artworkBytes)) return
        artworkJob?.cancel()
        artworkBytes = bytes
        artwork = null
        if (bytes == null) return
        artworkJob = scope.launch {
            artwork = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
            if (isRunning) if (isPaused) showPaused() else showPlaying()
        }
    }

    private fun sessionStateNow() = mediaSessionStateOf(metronome.playback.value, metronome.pauseState.value)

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
        // The system ends a service out of the foreground once the app has been in the background for a while: a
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
                .addCustomAction(stopAction(words))
                .setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build()
        )
        session?.setMetadata(metadataOf(words))
        val notification = buildNotification(words, isPaused = false)
        isPaused = false
        pausedJob?.cancel()
        try {
            startForeground(notification)
            isInForeground = true
        } catch (exception: Exception) {
            // Refused only coming back from a pause in the background without a press the system counts: paused rather
            // than heard with nothing on the screen to stop it, its notification showing it paused once the engine has.
            println("Could not bring the metronome service back to the foreground: ${exception.message}")
            metronome.pauseFromSession()
        }
    }

    private fun showPaused() {
        val words = words ?: return
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_STOP or PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PLAY_PAUSE)
                .addCustomAction(stopAction(words))
                .setState(PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
                .build()
        )
        if (!isPaused) {
            println("Metronome service: paused, a song's backing holding its place")
            pausedJob = scope.launch {
                delay(PAUSED_FOREGROUND)
                println("Metronome service: paused for long, out of the foreground")
                ServiceCompat.stopForeground(this@CampfireMetronomeService, ServiceCompat.STOP_FOREGROUND_DETACH)
                isInForeground = false
            }
        }
        isPaused = true
        val notification = buildNotification(words, isPaused = true)
        // A media notification needs no permission only as a foreground service's: one posted after leaving the foreground is
        // dropped where it was not granted, which leaves the one there as it was. A start through startForegroundService
        // that finds a pause still has to reach the foreground once.
        if (isInForeground || !hasBeenInForeground) {
            startForeground(notification)
            isInForeground = true
        } else {
            notificationManager().notify(NOTIFICATION_ID, notification)
        }
    }

    private fun startForeground(notification: Notification) {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
        )
        hasBeenInForeground = true
    }

    private fun stop() {
        if (isInForeground) ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        // A paused notification is the service's no longer, and one from a process that ended is nobody's.
        notificationManager().cancel(NOTIFICATION_ID)
        pausedJob?.cancel()
        isInForeground = false
        isPaused = false
        isRunning = false
        stopSelf()
    }

    /** Stop as a custom action too: Android 13's media card draws the session's actions, but not its standard Stop. */
    private fun stopAction(words: MetronomeNotification) =
        PlaybackState.CustomAction.Builder(ACTION_STOP, words.stopLabel, R.drawable.ic_notification_stop).build()

    private fun metadataOf(words: MetronomeNotification) = MediaMetadata.Builder()
        .putString(MediaMetadata.METADATA_KEY_TITLE, words.title)
        .putString(MediaMetadata.METADATA_KEY_ARTIST, words.artist)
        .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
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
            .setSmallIcon(if (words.isBacking) R.drawable.ic_notification_backing else R.drawable.ic_notification_metronome)
            .setContentTitle(words.title)
            .setContentText(words.artist)
            .setLargeIcon(artwork)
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
                } else if (metronome.pauseState.value != HeldPauseState.NONE) {
                    addAction(action(R.drawable.ic_notification_pause, words.pauseLabel, serviceIntent(4, ACTION_PAUSE)))
                    addAction(stop)
                    setStyle(Notification.MediaStyle().setMediaSession(session?.sessionToken).setShowActionsInCompactView(0, 1))
                } else {
                    // A plain click, or a loop of the Backing screen, holds no place to come back to: only Stop.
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

        /** Media3's own default: a break between songs is no reason to lose the card, a pause forgotten is. */
        private val PAUSED_FOREGROUND = 10.minutes

        private const val SESSION_TAG = "Metronome"
        private const val CHANNEL_ID = "metronome"
        private const val NOTIFICATION_ID = 2
        private const val ACTION_STOP = "com.pandulapeter.campfire.action.STOP_METRONOME"
        private const val ACTION_PAUSE = "com.pandulapeter.campfire.action.PAUSE_METRONOME"
        private const val ACTION_RESUME = "com.pandulapeter.campfire.action.RESUME_METRONOME"
        private const val ACTION_DISMISS = "com.pandulapeter.campfire.action.DISMISS_METRONOME"
        private const val EXTRA_CHANNEL_NAME = "channelName"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_ARTIST = "artist"
        private const val EXTRA_STOP_LABEL = "stopLabel"
        private const val EXTRA_PAUSE_LABEL = "pauseLabel"
        private const val EXTRA_RESUME_LABEL = "resumeLabel"
        private const val EXTRA_ARTWORK = "artwork"
        private const val EXTRA_IS_BACKING = "isBacking"

        /**
         * Takes down the paused notification of a process that was killed while it held a pause (the playing one is the
         * foreground's, which goes with its process): a pause lives in the process, so a new one holds none, and the
         * application is created once per process, before this service can be (see `CampfireSyncService.clearStaleNotification`).
         */
        fun clearStaleNotification(context: Context) =
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTIFICATION_ID)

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
                .putExtra(EXTRA_PAUSE_LABEL, notification.pauseLabel)
                .putExtra(EXTRA_RESUME_LABEL, notification.resumeLabel)
                .putExtra(EXTRA_ARTWORK, notification.artwork)
                .putExtra(EXTRA_IS_BACKING, notification.isBacking)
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
