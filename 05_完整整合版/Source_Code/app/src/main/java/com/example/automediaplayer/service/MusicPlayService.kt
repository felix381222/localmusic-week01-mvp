package com.example.automediaplayer.service

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.*
import android.media.browse.MediaBrowser
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.service.media.MediaBrowserService
import android.util.Log
import android.view.KeyEvent
import com.example.automediaplayer.R
import com.example.automediaplayer.manager.*
import com.example.automediaplayer.model.*
import com.example.automediaplayer.ui.MainActivity
import com.example.automediaplayer.ui.USBStorageObserver
import com.example.automediaplayer.util.MusicScanner
import kotlinx.coroutines.*
import java.util.concurrent.Executors

/** 唯一播放所有者。Activity、通知、媒体键和副屏都通过同一个MediaSession控制。 */
class MusicPlayService : MediaBrowserService() {
    companion object {
        const val ROOT = "music_root"
        const val CMD_SCAN = "localmusic.scan"
        const val CMD_MODE = "localmusic.mode"
        const val EVENT_STATUS = "localmusic.status"
        private const val CHANNEL = "local_music"
        private const val NOTIFICATION_ID = 10
        private const val TAG = "LocalMusic"
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private val queue = PlaylistManager()
    private lateinit var session: MediaSession
    private lateinit var states: StateManager
    private lateinit var focus: AudioFocusManager
    private lateinit var usb: USBStorageObserver
    private var player: MediaPlayer? = null
    private var prepared = false
    private var playing = false
    private var wantsPlay = false
    private var resumeAfterFocus = false
    private var foreground = false
    private var restored = false
    private var scanJob: Job? = null
    private var saveJob: Job? = null
    private var reloadJob: Job? = null
    private var lastSave = 0L
    private var cover: Bitmap? = null
    private var status = "正在扫描本地音乐"
    private val playerInitializer = Executors.newSingleThreadExecutor()
    private var generation = 0
    private var initializing = false
    private var destroyed = false
    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) { scheduleScan(600) }
    }

    private val focusListener = object : AudioFocusListener {
        override fun onAudioFocusGained() {
            player?.setVolume(1f, 1f)
            if (resumeAfterFocus && wantsPlay) {
                if (prepared) { player?.start(); playing = true; publish() }
            }
            resumeAfterFocus = false
            Log.i(TAG, "focus GAIN playing=$playing")
        }
        override fun onAudioFocusLostTransient() {
            resumeAfterFocus = wantsPlay
            if (prepared && playing) player?.pause()
            playing = false
            publish(); saveSoon()
            Log.i(TAG, "focus TRANSIENT resume=$resumeAfterFocus")
        }
        override fun onAudioFocusLostTransientCanDuck() {
            player?.setVolume(.3f, .3f)
            Log.i(TAG, "focus CAN_DUCK volume=0.3")
        }
        override fun onAudioFocusLostPermanent() {
            pausePlayback()
            Log.i(TAG, "focus LOSS manual resume required")
        }
    }

    override fun onCreate() {
        super.onCreate()
        states = StateManager(PreferencesStateStore(this))
        focus = AudioFocusManager(AndroidFocusBackend(this))
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, "本地音乐播放", NotificationManager.IMPORTANCE_LOW))
        session = MediaSession(this, "LocalMusic").apply {
            setCallback(callback, handler)
            setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS)
            setSessionActivity(PendingIntent.getActivity(this@MusicPlayService, 0, Intent(this@MusicPlayService, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            isActive = true
        }
        sessionToken = session.sessionToken
        usb = USBStorageObserver(this) { mounted ->
            if (!mounted) {
                pausePlayback(); releasePlayer(); queue.setPlaylist(emptyList()); cover = null
                states.clearPlaybackState(); session.setMetadata(null)
                notifyChildrenChanged(ROOT); publish(); message("存储设备已移除，正在更新音乐库")
            } else message("检测到存储设备，正在扫描")
            // 挂载广播可能早于系统媒体索引，ContentObserver会接收后续更新。
            scheduleScan(if(mounted) 1200 else 400)
        }
        usb.start()
        contentResolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)
        scan()
        handler.post(ticker)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when(intent?.action) {
            "play" -> play()
            "pause" -> pausePlayback()
            "toggle" -> if (wantsPlay) pausePlayback() else play()
            "next" -> skip(true)
            "previous" -> skip(false)
            "keep" -> ensureForeground()
        }
        return START_STICKY
    }

    // 允许本应用、同UID进程和系统/平台媒体客户端浏览。其他客户端只获空根目录。
    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot {
        val allowed = clientUid == applicationInfo.uid || clientUid == 1000 || clientPackageName.startsWith("com.android.") || clientPackageName == "com.google.android.projection.gearhead"
        return BrowserRoot(if(allowed) ROOT else "empty", null)
    }
    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaBrowser.MediaItem>>) {
        val items = if (parentId == ROOT) queue.getPlaylist().map { song ->
            val extras = Bundle().apply { putLong("duration", song.duration); putString("album", song.album) }
            val description = MediaDescription.Builder().setMediaId(song.id.toString()).setTitle(song.title)
                .setSubtitle(song.artist).setDescription(song.album).setMediaUri(Uri.parse(song.uri)).setExtras(extras).build()
            MediaBrowser.MediaItem(description, MediaBrowser.MediaItem.FLAG_PLAYABLE)
        }.toMutableList() else mutableListOf()
        result.sendResult(items)
    }

    private val callback = object : MediaSession.Callback() {
        override fun onPlay() = play()
        override fun onPause() = pausePlayback()
        override fun onStop() {
            pausePlayback(); if(prepared) player?.seekTo(0); saveNow(); publish()
            stopForeground(STOP_FOREGROUND_REMOVE); foreground = false; stopSelf()
        }
        override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
            val index = queue.getPlaylist().indexOfFirst { it.id.toString() == mediaId }
            if (index >= 0) { queue.moveToPosition(index); prepareCurrent(true) }
        }
        override fun onSkipToNext() = skip(true)
        override fun onSkipToPrevious() = skip(false)
        override fun onSeekTo(pos: Long) {
            if (!prepared) return
            player?.seekTo(pos.coerceIn(0, player?.duration?.toLong() ?: 0).toInt())
            publish(); saveSoon()
        }
        override fun onCommand(command: String, extras: Bundle?, cb: ResultReceiver?) {
            when(command) {
                CMD_SCAN -> scan()
                CMD_MODE -> {
                    val mode = extras?.getString("mode")?.let { name -> PlayMode.entries.find { it.name == name } }
                        ?: PlayMode.entries[(queue.getPlayMode().ordinal + 1) % PlayMode.entries.size]
                    queue.setPlayMode(mode); notifyChildrenChanged(ROOT); publish(); saveSoon()
                }
            }
        }
        override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
            @Suppress("DEPRECATION") val key = mediaButtonIntent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
            if (key?.action != KeyEvent.ACTION_DOWN || key.repeatCount > 0) return true
            return when(key.keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY -> { play(); true }
                KeyEvent.KEYCODE_MEDIA_PAUSE -> { pausePlayback(); true }
                KeyEvent.KEYCODE_MEDIA_NEXT -> { skip(true); true }
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { skip(false); true }
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MUTE -> { if(wantsPlay) pausePlayback() else play(); true }
                KeyEvent.KEYCODE_MEDIA_STOP -> { onStop(); true }
                else -> super.onMediaButtonEvent(mediaButtonIntent)
            }
        }
    }

    private fun scan() {
        scanJob?.cancel()
        scanJob = scope.launch {
            val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                message("请授予音乐访问权限后重新扫描"); notifyChildrenChanged(ROOT); return@launch
            }
            message("正在扫描音乐库")
            try {
                val songs = MusicScanner.scanMusicFiles(this@MusicPlayService)
                val oldId = queue.getCurrentMusic()?.id
                val saved = states.loadPlaybackState()
                val recover = !restored && states.hasValidState() && songs.any { it.id == saved.currentMusicId }
                queue.setPlaylist(songs, if(recover) saved.currentMusicId else oldId)
                if (oldId == null && !recover) queue.moveToPosition(0)
                if (oldId != null && queue.getCurrentMusic() == null) {
                    pausePlayback(); releasePlayer(); cover = null; session.setMetadata(null); states.clearPlaybackState()
                    queue.moveToPosition(0)
                }
                notifyChildrenChanged(ROOT)
                if (recover) {
                    restored = true
                    queue.setPlayMode(saved.playMode)
                    notifyChildrenChanged(ROOT)
                    prepareCurrent(saved.isPlaying, saved.playbackProgress)
                    Log.i(TAG, "restored id=${saved.currentMusicId} progress=${saved.playbackProgress} mode=${saved.playMode}")
                } else if (songs.isNotEmpty()) restored = true
                message(if(songs.isEmpty()) "未找到45秒以上的音乐，请导入音乐或插入U盘" else "已找到 ${songs.size} 首本地音乐")
                publish()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                Log.e(TAG, "scan failed", error); message("扫描失败，请检查权限与存储设备")
            }
        }
    }
    private fun scheduleScan(delayMs: Long) {
        reloadJob?.cancel(); reloadJob = scope.launch { delay(delayMs); scan() }
    }

    private fun play() {
        if (queue.getCurrentMusic() == null && queue.getPlaylist().isNotEmpty()) queue.moveToPosition(0)
        if (queue.getCurrentMusic() == null) { message("音乐库为空，请导入音乐"); return }
        ensureForeground()
        if (!focus.requestAudioFocus(focusListener)) { message("暂时无法获得音频焦点"); return }
        wantsPlay = true; resumeAfterFocus = false
        if (prepared) {
            player?.setVolume(1f, 1f); player?.start(); playing = true; publish(); saveSoon()
        } else if (player == null && !initializing) prepareCurrent(true)
    }
    private fun pausePlayback() {
        wantsPlay = false; resumeAfterFocus = false
        if (prepared && playing) player?.pause()
        playing = false; player?.setVolume(1f, 1f); focus.abandonAudioFocus()
        publish(); saveSoon()
    }
    private fun skip(next: Boolean) {
        if (if(next) queue.moveToNext() else queue.moveToPrevious()) prepareCurrent(true)
        else { pausePlayback(); message("顺序播放已到列表末尾") }
    }

    private fun prepareCurrent(autoPlay: Boolean, progress: Int = 0) {
        val song = queue.getCurrentMusic() ?: return
        releasePlayer(); cover = null
        wantsPlay = autoPlay; resumeAfterFocus = false
        ensureForeground()
        if (autoPlay && !focus.requestAudioFocus(focusListener)) { wantsPlay = false; message("暂时无法获得音频焦点") }
        val ticket = generation
        initializing = true
        publish(PlaybackState.STATE_BUFFERING)
        // MediaPlayer构造和setDataSource本身也会同步访问AudioFlinger。
        // 放入独立串行线程，防止车机音频服务繁忙时阻塞界面与生命周期。
        playerInitializer.execute {
            var created: MediaPlayer? = null
            try {
                val fresh = MediaPlayer()
                created = fresh
                fresh.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                fresh.setDataSource(this, Uri.parse(song.uri))
                handler.post {
                    if (destroyed || ticket != generation) { playerInitializerRelease(fresh); return@post }
                    initializing = false; player = fresh
                    attachAndPrepare(fresh, song, progress)
                }
            } catch(error: Exception) {
                created?.release()
                handler.post {
                    if (!destroyed && ticket == generation) {
                        initializing = false; wantsPlay = false; focus.abandonAudioFocus()
                        message("文件不可读取，请重新扫描"); publish(PlaybackState.STATE_ERROR)
                        Log.e(TAG, "player initialization failed", error)
                    }
                }
            }
        }
    }

    private fun playerInitializerRelease(value: MediaPlayer) {
        // 旧初始化任务仍可能晚到；在后台释放，绝不加入当前播放状态。
        Thread { value.release() }.start()
    }

    private fun attachAndPrepare(fresh: MediaPlayer, song: MusicData, progress: Int) {
        fresh.setOnPreparedListener { ready ->
            // 切歌后的旧播放器回调必须丢弃，防止串歌和状态覆盖。
            if (player !== ready) return@setOnPreparedListener
            prepared = true
            if(progress > 0) ready.seekTo(progress.coerceIn(0, ready.duration))
            if (wantsPlay && focus.hasFocus()) { ready.start(); playing = true }
            publish(); saveSoon()
        }
        fresh.setOnCompletionListener {
            if(player === it && !queue.moveToNext()) {
                wantsPlay = false; playing = false; focus.abandonAudioFocus(); publish(); saveSoon()
            } else if(player === it) prepareCurrent(true)
        }
        fresh.setOnSeekCompleteListener { if(player === it) { publish(); saveSoon() } }
        fresh.setOnErrorListener { current, what, extra ->
            if (player === current) {
                releasePlayer(); wantsPlay = false; focus.abandonAudioFocus()
                message("无法播放该文件，请重新扫描或选择其他歌曲")
                publish(PlaybackState.STATE_ERROR)
                Log.e(TAG, "player error what=$what extra=$extra")
            }
            true
        }
        try {
            fresh.prepareAsync()
            publish(PlaybackState.STATE_BUFFERING)
            scope.launch {
                val bitmap = withContext(Dispatchers.IO) { loadCover(song) }
                if(queue.getCurrentMusic()?.id == song.id) { cover = bitmap; publishMetadata(song); updateNotification() }
            }
            publishMetadata(song)
            Log.i(TAG, "prepare id=${song.id} title=${song.title} auto=$wantsPlay")
        } catch (error: Exception) {
            releasePlayer(); wantsPlay = false; focus.abandonAudioFocus(); message("文件不可读取，请重新扫描")
            publish(PlaybackState.STATE_ERROR); Log.e(TAG, "prepare failed", error)
        }
    }

    private fun loadCover(song: MusicData): Bitmap? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(this, Uri.parse(song.uri))
            retriever.embeddedPicture?.let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { Bitmap.createScaledBitmap(it, 384, 384, true) } }
        } finally { retriever.release() }
    }.getOrNull()

    private fun publishMetadata(song: MusicData) {
        session.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_MEDIA_ID, song.id.toString())
            .putString(MediaMetadata.METADATA_KEY_TITLE, song.title).putString(MediaMetadata.METADATA_KEY_ARTIST, song.artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, song.album).putLong(MediaMetadata.METADATA_KEY_DURATION, song.duration)
            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, cover).build())
    }
    private fun currentProgress() = if (prepared) runCatching { player?.currentPosition ?: 0 }.getOrDefault(0) else 0
    private fun publish(overrideState: Int? = null) {
        if (!::session.isInitialized) return
        val state = overrideState ?: if(playing) PlaybackState.STATE_PLAYING else if(initializing || player != null && !prepared) PlaybackState.STATE_BUFFERING else PlaybackState.STATE_PAUSED
        val extras = Bundle().apply { putString("mode", queue.getPlayMode().name); putString("status", status) }
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SEEK_TO or PlaybackState.ACTION_STOP or PlaybackState.ACTION_PLAY_FROM_MEDIA_ID)
            .setState(state, currentProgress().toLong(), if(playing) 1f else 0f, SystemClock.elapsedRealtime()).setExtras(extras).build())
        updateNotification()
    }
    private fun message(value: String) {
        status = value
        session.sendSessionEvent(EVENT_STATUS, Bundle().apply { putString("message", value) })
        Log.i(TAG, value)
    }
    private fun notification(): Notification {
        fun action(label: String, command: String, icon: Int): Notification.Action {
            val intent = Intent(this, MusicPlayService::class.java).setAction(command)
            val pending = PendingIntent.getService(this, command.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            return Notification.Action.Builder(icon, label, pending).build()
        }
        return Notification.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(queue.getCurrentMusic()?.title ?: "座舱本地音乐").setContentText(queue.getCurrentMusic()?.artist ?: status)
            .setContentIntent(session.controller.sessionActivity).setLargeIcon(cover)
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .addAction(action("上一首", "previous", android.R.drawable.ic_media_previous))
            .addAction(action(if(playing) "暂停" else "播放", "toggle", if(playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play))
            .addAction(action("下一首", "next", android.R.drawable.ic_media_next))
            .setOngoing(playing).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC).build()
    }
    private fun ensureForeground() {
        if (foreground) return
        startForegroundService(Intent(this, MusicPlayService::class.java).setAction("keep"))
        foreground = true
        startForeground(NOTIFICATION_ID, notification())
    }
    private fun updateNotification() {
        if (foreground) getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
    }
    private fun saveSoon() { saveJob?.cancel(); saveJob = scope.launch { delay(1000); saveNow() } }
    private fun saveNow() {
        val song = queue.getCurrentMusic() ?: return
        if (!prepared) return
        states.savePlaybackState(MyPlaybackState(song.id, queue.getCurrentPosition(), currentProgress(), queue.getPlayMode(), wantsPlay, System.currentTimeMillis()))
        Log.i(TAG, "saved id=${song.id} progress=${currentProgress()} mode=${queue.getPlayMode()} playing=$wantsPlay")
    }
    private val ticker = object : Runnable {
        override fun run() {
            if(playing) publish()
            if(SystemClock.elapsedRealtime() - lastSave >= 5000) { if(playing) saveNow(); lastSave = SystemClock.elapsedRealtime() }
            handler.postDelayed(this, 1000)
        }
    }
    private fun releasePlayer() { generation++; initializing = false; prepared = false; playing = false; player?.release(); player = null }
    override fun onTaskRemoved(rootIntent: Intent?) { saveNow(); super.onTaskRemoved(rootIntent) }
    override fun onDestroy() {
        destroyed = true
        saveNow(); handler.removeCallbacksAndMessages(null); scope.cancel()
        usb.stop(); contentResolver.unregisterContentObserver(observer); focus.abandonAudioFocus()
        releasePlayer(); session.isActive = false; session.release()
        playerInitializer.shutdown()
        super.onDestroy()
    }
}
