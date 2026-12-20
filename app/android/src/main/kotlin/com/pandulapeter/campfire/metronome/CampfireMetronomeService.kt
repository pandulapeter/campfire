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
import com.pandulapeter.campfire.presentation.ui.platform.MetronomeNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform

/**
 * Keeps the process alive while a click plays, and is the click's face to the system: a media session, which the lock
 * screen, the headset's button and Bluetooth controls talk to, and its media notification with Stop.
 *
 * Like the sync service it plays nothing itself - the engine is the `Metronome` singleton, whose audio output also owns
 * the audio focus and the headphones being pulled - and it follows the engine's own state for stopping rather than
 * being told, since the activity that started it may be gone by the time the click ends - from `onStartCommand` on,
 * once it is in the foreground, since stopping before that is a crash. There is no paused state: the session's pause,
 * stop and the headset's button all stop the click, which is what ends the session too.
 *
 * Started by the activity the moment a click starts, which is always a tap with the app in front, so the background
 * start restrictions never apply; the words arrive in the intent so that the notification is in the language chosen
 * in the app. A media session's notification needs no notification permission.
 */
class CampfireMetronomeService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val metronome by lazy { KoinPlatform.getKoin().get<Metronome>() }
    private var session: MediaSession? = null
    private var isInForeground = false
    private var playbackJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        session = MediaSession(this, SESSION_TAG).apply {
            setCallback(object : MediaSession.Callback() {
                // A song's backing keeps its place on a pause (`Metronome.pause`); a stop ends it.
                override fun onPause() = metronome.pause()

                override fun onStop() = metronome.stop()
            })
            setPlaybackState(
                PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_STOP or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE)
                    .setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                    .build()
            )
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            metronome.stop()
            stop()
            return START_NOT_STICKY
        }
        val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty()
        val artist = intent?.getStringExtra(EXTRA_ARTIST).orEmpty()
        val notification = buildNotification(
            channelName = intent?.getStringExtra(EXTRA_CHANNEL_NAME).orEmpty(),
            title = title,
            artist = artist,
            stopLabel = intent?.getStringExtra(EXTRA_STOP_LABEL).orEmpty(),
        )
        session?.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .build()
        )
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
        )
        isInForeground = true
        isRunning = true
        // Followed only from here, once the service is in the foreground: stopping before startForeground is a crash, and a
        // collector that saw (and had to ignore) a stop earlier would not be told about the next one, a StateFlow never
        // repeating the value a collector last got. The first value is the state of the moment, so a click that stopped
        // between the intent being sent and its arrival here is stopped at once.
        if (playbackJob == null) {
            playbackJob = scope.launch { metronome.playback.collect { if (it !is MetronomePlayback.Playing) stop() } }
        }
        // Not sticky: a click whose process the system killed is over, and a session for it would be a lie.
        return START_NOT_STICKY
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
        isRunning = false
        session?.release()
        session = null
        scope.cancel()
        super.onDestroy()
    }

    private fun stop() {
        if (isInForeground) ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        isInForeground = false
        isRunning = false
        stopSelf()
    }

    private fun buildNotification(channelName: String, title: String, artist: String, stopLabel: String): Notification {
        createChannel(channelName)
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, CampfireMetronomeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_metronome)
            .setContentTitle(title)
            .setContentText(artist)
            .setOngoing(true)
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
            .addAction(Notification.Action.Builder(null, stopLabel, stopIntent).build())
            .setStyle(Notification.MediaStyle().setMediaSession(session?.sessionToken).setShowActionsInCompactView(0))
            .build()
    }

    /** Low importance: a playing click is something to be able to reach, not something to be interrupted by. */
    private fun createChannel(channelName: String) {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, channelName, NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            }
        )
    }

    companion object {
        /**
         * Whether the service is in the foreground, for the activity to update its words with a plain start rather than
         * a foreground one: an app with a foreground service may start it from anywhere, while a foreground start from
         * the background is refused. Process-wide, like the service.
         */
        @Volatile
        var isRunning = false
            private set

        private const val SESSION_TAG = "Metronome"
        private const val CHANNEL_ID = "metronome"
        private const val NOTIFICATION_ID = 2
        private const val ACTION_STOP = "com.pandulapeter.campfire.action.STOP_METRONOME"
        private const val EXTRA_CHANNEL_NAME = "channelName"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_ARTIST = "artist"
        private const val EXTRA_STOP_LABEL = "stopLabel"

        /**
         * Starts the service as a click starts, which is always a tap with the app in front, and hands it new words as
         * they change.
         */
        fun start(context: Context, notification: MetronomeNotification) {
            val intent = intent(
                context = context,
                channelName = notification.channelName,
                title = notification.title,
                artist = notification.artist,
                stopLabel = notification.stopLabel,
            )
            try {
                if (isRunning) context.startService(intent) else ContextCompat.startForegroundService(context, intent)
            } catch (exception: Exception) {
                // A notification that cannot be shown must never take the click down with it: it plays on, and only stops
                // surviving the app being left.
                println("Could not start the metronome service: ${exception.message}")
            }
        }

        private fun intent(
            context: Context,
            channelName: String,
            title: String,
            artist: String,
            stopLabel: String,
        ) = Intent(context, CampfireMetronomeService::class.java)
            .putExtra(EXTRA_CHANNEL_NAME, channelName)
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_ARTIST, artist)
            .putExtra(EXTRA_STOP_LABEL, stopLabel)
    }
}
