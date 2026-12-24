package com.aincrad.launcher.media

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import com.aincrad.launcher.R

class MediaHudController(
    context: Context,
    private val cardView: View,
    private val ivArt: ImageView,
    private val tvTitle: TextView,
    private val tvArtist: TextView,
    private val btnPlayPause: ImageButton,
    private val btnNext: ImageButton,
    private val progressBar: ProgressBar
) {
    private val appContext = context.applicationContext
    private val listenerComponent = MediaNotificationListenerService.componentName(appContext)
    private val sessionManager = appContext.getSystemService(MediaSessionManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activeController: MediaController? = null
    private var currentArtBitmap: Bitmap? = null
    private var lastArtSourceId: Int = 0
    private var isStarted = false
    private var enabled = true

    private val progressTicker = object : Runnable {
        override fun run() {
            updateProgressOnly()
            if (isStarted && isPlayingState(activeController?.playbackState?.state)) {
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            renderActiveSession()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            renderActiveSession()
        }

        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindBestController(controllers.orEmpty())
    }

    init {
        cardView.setOnClickListener {
            val ctrl = activeController ?: return@setOnClickListener
            openMediaApp(ctrl)
        }
        btnPlayPause.setOnClickListener {
            val ctrl = activeController ?: return@setOnClickListener
            val state = ctrl.playbackState?.state
            if (isPlayingState(state)) {
                ctrl.transportControls.pause()
            } else {
                ctrl.transportControls.play()
            }
        }
        btnNext.setOnClickListener {
            activeController?.transportControls?.skipToNext()
        }
    }

    private fun openMediaApp(ctrl: MediaController) {
        val sessionActivity = ctrl.sessionActivity
        if (sessionActivity != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val options = ActivityOptions.makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                        )
                    sessionActivity.send(appContext, 0, null, null, null, null, options.toBundle())
                } else {
                    sessionActivity.send()
                }
                return
            } catch (_: Throwable) {
            }
        }

        val pkg = ctrl.packageName ?: return
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(pkg) ?: return
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            appContext.startActivity(launchIntent)
        } catch (_: Throwable) {
        }
    }

    fun setEnabled(isEnabled: Boolean) {
        if (enabled == isEnabled) return
        enabled = isEnabled
        if (!isEnabled) {
            stop()
            hideCard()
        } else if (isStarted) {
            refreshSessions()
        }
    }

    fun applyThemeColors(primaryText: Int, secondaryText: Int, accent: Int) {
        tvTitle.setTextColor(primaryText)
        tvArtist.setTextColor(secondaryText)
        btnPlayPause.setColorFilter(primaryText)
        btnNext.setColorFilter(secondaryText)
        progressBar.progressDrawable?.setTint(accent)
    }

    fun start() {
        if (isStarted) return
        isStarted = true
        if (!enabled || !MediaNotificationListenerService.isEnabled(appContext)) {
            hideCard()
            return
        }
        try {
            sessionManager?.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent)
            refreshSessions()
        } catch (_: SecurityException) {
            hideCard()
        } catch (_: Throwable) {
            hideCard()
        }
    }

    fun stop() {
        isStarted = false
        mainHandler.removeCallbacks(progressTicker)
        try {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Throwable) {
        }
        detachController()
    }

    private fun refreshSessions() {
        if (!enabled || !MediaNotificationListenerService.isEnabled(appContext)) {
            detachController()
            hideCard()
            return
        }
        val list = try {
            sessionManager?.getActiveSessions(listenerComponent).orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
        bindBestController(list)
    }

    private fun bindBestController(controllers: List<MediaController>) {
        val chosen = controllers.firstOrNull { isPlayingState(it.playbackState?.state) }
            ?: controllers.firstOrNull { isActiveVisibleState(it.playbackState?.state) }

        if (chosen?.sessionToken != activeController?.sessionToken) {
            detachController()
            activeController = chosen
            if (chosen != null) {
                try {
                    chosen.registerCallback(controllerCallback, mainHandler)
                } catch (_: Throwable) {
                }
            }
        }
        renderActiveSession()
    }

    private fun detachController() {
        activeController?.let {
            try {
                it.unregisterCallback(controllerCallback)
            } catch (_: Throwable) {
            }
        }
        activeController = null
        mainHandler.removeCallbacks(progressTicker)
    }

    private fun renderActiveSession() {
        val ctrl = activeController
        val state = ctrl?.playbackState?.state ?: PlaybackState.STATE_NONE
        if (ctrl == null || !enabled || !isActiveVisibleState(state)) {
            hideCard()
            return
        }

        val meta = ctrl.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.trim().orEmpty().ifEmpty { "Mídia em reprodução" }
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""

        tvTitle.text = title
        tvArtist.text = artist.ifBlank { ctrl.packageName }

        val playing = isPlayingState(state)
        btnPlayPause.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)

        val rawArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        updateAlbumArt(rawArt)

        updateProgressOnly()
        mainHandler.removeCallbacks(progressTicker)
        if (playing && isStarted) {
            mainHandler.postDelayed(progressTicker, 1000L)
        }

        cardView.visibility = View.VISIBLE
    }

    private fun updateAlbumArt(rawArt: Bitmap?) {
        if (rawArt == null || rawArt.isRecycled) {
            lastArtSourceId = 0
            ivArt.setImageResource(R.drawable.ic_music_note)
            currentArtBitmap?.recycle()
            currentArtBitmap = null
            return
        }
        val sourceId = System.identityHashCode(rawArt)
        if (sourceId == lastArtSourceId && currentArtBitmap != null) return
        lastArtSourceId = sourceId

        val maxDim = 96
        val w = rawArt.width
        val h = rawArt.height
        val scaled = if (w > maxDim || h > maxDim) {
            val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
            val tw = (w * ratio).toInt().coerceAtLeast(1)
            val th = (h * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rawArt, tw, th, true)
        } else {
            rawArt.copy(Bitmap.Config.RGB_565, false)
        }

        ivArt.setImageBitmap(scaled)
        if (currentArtBitmap !== scaled) {
            currentArtBitmap?.recycle()
            currentArtBitmap = scaled
        }
    }

    private fun updateProgressOnly() {
        val ctrl = activeController ?: return
        val pb = ctrl.playbackState
        val duration = ctrl.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        if (pb == null || duration <= 0L) {
            progressBar.progress = 0
            return
        }
        var pos = pb.position
        if (isPlayingState(pb.state) && pb.lastPositionUpdateTime > 0L) {
            val elapsed = SystemClock.elapsedRealtime() - pb.lastPositionUpdateTime
            pos += (elapsed * pb.playbackSpeed).toLong()
        }
        val fraction = ((pos.coerceIn(0L, duration).toFloat() / duration.toFloat()) * 1000f).toInt()
        progressBar.progress = fraction.coerceIn(0, 1000)
    }

    private fun hideCard() {
        cardView.visibility = View.GONE
        mainHandler.removeCallbacks(progressTicker)
        lastArtSourceId = 0
        ivArt.setImageResource(R.drawable.ic_music_note)
        currentArtBitmap?.recycle()
        currentArtBitmap = null
    }

    private fun isPlayingState(state: Int?): Boolean =
        state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING

    private fun isActiveVisibleState(state: Int?): Boolean =
        state != null && state != PlaybackState.STATE_NONE && state != PlaybackState.STATE_STOPPED
}
