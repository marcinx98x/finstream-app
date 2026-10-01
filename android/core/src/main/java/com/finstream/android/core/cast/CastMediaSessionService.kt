package com.finstream.android.core.cast

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.media.VolumeProviderCompat
import androidx.media.app.NotificationCompat as MediaNotificationCompat
import androidx.media.session.MediaButtonReceiver
import com.finstream.shared.i18n.Strings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class CastMediaSessionService : Service() {
    private val controller: CastSessionController by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectJob: Job? = null

    private var mediaSession: MediaSessionCompat? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val sessionController = controller
        val sessionActivity = packageManager.getLaunchIntentForPackage(packageName)?.let { launch ->
            PendingIntent.getActivity(
                this,
                0,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        mediaSession = MediaSessionCompat(this, MEDIA_SESSION_TAG).apply {
            setFlags(
                MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or
                    MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS,
            )
            setPlaybackToRemote(
                object : VolumeProviderCompat(
                    VOLUME_CONTROL_FIXED,
                    /* maxVolume = */ 100,
                    /* currentVolume = */ 100,
                ) {},
            )
            sessionActivity?.let { setSessionActivity(it) }
            setMediaButtonReceiver(
                PendingIntent.getBroadcast(
                    this@CastMediaSessionService,
                    0,
                    Intent(Intent.ACTION_MEDIA_BUTTON).setClass(
                        this@CastMediaSessionService,
                        MediaButtonReceiver::class.java,
                    ),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            setCallback(
                object : MediaSessionCompat.Callback() {
                    override fun onPlay() {
                        scope.launch {
                            runCatching { sessionController.unpause() }
                                .onFailure { Log.e(TAG, "Cast unpause failed", it) }
                        }
                    }

                    override fun onPause() {
                        scope.launch {
                            runCatching { sessionController.pause() }
                                .onFailure { Log.e(TAG, "Cast pause failed", it) }
                        }
                    }

                    override fun onStop() {
                        scope.launch {
                            runCatching { sessionController.stop() }
                                .onFailure { Log.e(TAG, "Cast stop failed", it) }
                        }
                    }

                    override fun onCustomAction(action: String?, extras: Bundle?) {
                        if (action == CUSTOM_ACTION_STOP) {
                            onStop()
                        }
                    }
                },
            )
            isActive = true
        }
        collectJob = scope.launch {
            controller.active.collectLatest { snap ->
                if (snap == null) {
                    stopForegroundCompat()
                    stopSelf()
                } else {
                    publish(snap)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        MediaButtonReceiver.handleIntent(mediaSession, intent)
        when (intent?.action) {
            ACTION_PLAY -> scope.launch {
                runCatching { controller.unpause() }
                    .onFailure { Log.e(TAG, "Cast unpause failed", it) }
            }
            ACTION_PAUSE -> scope.launch {
                runCatching { controller.pause() }
                    .onFailure { Log.e(TAG, "Cast pause failed", it) }
            }
            ACTION_STOP -> scope.launch {
                runCatching { controller.stop() }
                    .onFailure { Log.e(TAG, "Cast stop failed", it) }
            }
            else -> {
                val snap = controller.active.value
                if (snap != null) {
                    publish(snap)
                } else if (intent?.action == null) {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        collectJob?.cancel()
        collectJob = null
        mediaSession?.apply {
            isActive = false
            release()
        }
        mediaSession = null
        scope.cancel()
        super.onDestroy()
    }

    private fun publish(snap: CastSessionSnapshot) {
        val session = mediaSession ?: return
        val castingText = Strings.get(Strings.StringKey.CASTING_TO).replace("%s", snap.deviceName)
        val stopLabel = Strings.get(Strings.StringKey.CAST_STOP)
        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, snap.title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, castingText)
                .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, castingText)
                .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_TITLE, snap.title)
                .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_SUBTITLE, castingText)
                .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_DESCRIPTION, castingText)
                .build(),
        )
        val state = if (snap.paused) {
            PlaybackStateCompat.STATE_PAUSED
        } else {
            PlaybackStateCompat.STATE_PLAYING
        }
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                        PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or
                        PlaybackStateCompat.ACTION_STOP,
                )
                .addCustomAction(
                    PlaybackStateCompat.CustomAction.Builder(
                        CUSTOM_ACTION_STOP,
                        stopLabel,
                        android.R.drawable.ic_menu_close_clear_cancel,
                    ).build(),
                )
                .setState(state, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build(),
        )
        val notification = buildNotification(snap, castingText, session)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(
        snap: CastSessionSnapshot,
        castingText: String,
        session: MediaSessionCompat,
    ): Notification {
        val contentIntent = packageManager.getLaunchIntentForPackage(packageName)?.let { launch ->
            PendingIntent.getActivity(
                this,
                0,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        val playPauseAction = if (snap.paused) {
            NotificationCompat.Action(
                android.R.drawable.ic_media_play,
                "Play",
                servicePendingIntent(ACTION_PLAY, 1),
            )
        } else {
            NotificationCompat.Action(
                android.R.drawable.ic_media_pause,
                "Pause",
                servicePendingIntent(ACTION_PAUSE, 2),
            )
        }
        val stopAction = NotificationCompat.Action(
            android.R.drawable.ic_menu_close_clear_cancel,
            Strings.get(Strings.StringKey.CAST_STOP),
            servicePendingIntent(ACTION_STOP, 3),
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(snap.title)
            .setContentText(castingText)
            .setSubText(castingText)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(contentIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .addAction(playPauseAction)
            .addAction(stopAction)
            .setDeleteIntent(servicePendingIntent(ACTION_STOP, 4))
            .setStyle(
                MediaNotificationCompat.MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1)
                    .setShowCancelButton(true)
                    .setCancelButtonIntent(servicePendingIntent(ACTION_STOP, 5)),
            )
            .build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, CastMediaSessionService::class.java).setAction(action)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(
                this,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        } else {
            PendingIntent.getService(
                this,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Cast", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Cast playback controls"
                setShowBadge(false)
            },
        )
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    companion object {
        const val ACTION_PLAY = "com.finstream.cast.PLAY"
        const val ACTION_PAUSE = "com.finstream.cast.PAUSE"
        const val ACTION_STOP = "com.finstream.cast.STOP"
        const val CUSTOM_ACTION_STOP = "com.finstream.cast.CUSTOM_STOP"
        private const val CHANNEL_ID = "cast_media"
        private const val NOTIFICATION_ID = 4401
        private const val MEDIA_SESSION_TAG = "FinStreamCast"
        private const val TAG = "CastMediaSession"

        fun start(context: Context) {
            val intent = Intent(context, CastMediaSessionService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CastMediaSessionService::class.java))
        }
    }
}
