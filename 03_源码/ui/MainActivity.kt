package com.example.automediaplayer.ui

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.media.MediaMetadata
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.*
import android.view.*
import android.widget.SeekBar
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.automediaplayer.R
import com.example.automediaplayer.adapter.MusicAdapter
import com.example.automediaplayer.databinding.ActivityMainBinding
import com.example.automediaplayer.model.PlayMode
import com.example.automediaplayer.service.MusicPlayService

/** 主副屏复用相同客户端行为，所有状态均来自服务，避免双屏各自维护播放逻辑。 */
open class MainActivity : Activity() {
    protected open val passengerScreen = false
    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: MusicAdapter
    private lateinit var browser: MediaBrowser
    private var controller: MediaController? = null
    private val handler = Handler(Looper.getMainLooper())
    private var state: PlaybackState? = null
    private var duration = 0L
    private var dragging = false
    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(value: PlaybackState?) { state = value; renderState() }
        override fun onMetadataChanged(metadata: MediaMetadata?) { renderMetadata(metadata) }
        override fun onSessionEvent(event: String, extras: Bundle?) {
            if(event == MusicPlayService.EVENT_STATUS) binding.status.text = extras?.getString("message")
        }
        override fun onSessionDestroyed() {
            controller?.unregisterCallback(this); controller = null
            binding.status.text = "播放服务已断开，请重新打开应用"
        }
    }
    private val subscription = object : MediaBrowser.SubscriptionCallback() {
        override fun onChildrenLoaded(parentId: String, children: MutableList<MediaBrowser.MediaItem>) {
            adapter.submit(children)
            binding.libraryTitle.text = "音乐库 · ${children.size} 首"
            binding.status.text = if(children.isEmpty()) "未找到45秒以上的音乐，请导入后重新扫描" else "本地音源  /  已连接播放服务"
            controller?.metadata?.let { renderMetadata(it) }
        }
        override fun onError(parentId: String) { binding.status.text = "音乐库加载失败，请重新扫描" }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.screenTitle.text = if(passengerScreen) "LOCAL MUSIC  /  副驾屏" else "LOCAL MUSIC  /  主驾屏"
        binding.passenger.visibility = if(passengerScreen) View.GONE else View.VISIBLE
        adapter = MusicAdapter { controller?.transportControls?.playFromMediaId(it, null) }
        binding.list.layoutManager = LinearLayoutManager(this)
        binding.list.adapter = adapter
        // API26+圆形封面，默认矢量封面和实际内嵌封面共享裁切方式。
        binding.cover.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: android.graphics.Outline) { outline.setOval(0, 0, view.width, view.height) }
        }
        binding.cover.clipToOutline = true
        binding.play.setOnClickListener {
            if(state?.state == PlaybackState.STATE_PLAYING || state?.state == PlaybackState.STATE_BUFFERING) controller?.transportControls?.pause() else controller?.transportControls?.play()
        }
        binding.previous.setOnClickListener { controller?.transportControls?.skipToPrevious() }
        binding.next.setOnClickListener { controller?.transportControls?.skipToNext() }
        binding.mode.setOnClickListener { controller?.sendCommand(MusicPlayService.CMD_MODE, null, null) }
        binding.scan.setOnClickListener {
            if(hasAudioPermission()) controller?.sendCommand(MusicPlayService.CMD_SCAN, null, null) else requestAudioPermission()
        }
        binding.passenger.setOnClickListener { launchPassenger() }
        binding.progress.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onStartTrackingTouch(bar: SeekBar) { dragging = true }
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                if(fromUser) binding.time.text = "${MusicAdapter.formatTime(value.toLong())}  /  ${MusicAdapter.formatTime(duration)}"
            }
            override fun onStopTrackingTouch(bar: SeekBar) { controller?.transportControls?.seekTo(bar.progress.toLong()); dragging = false }
        })
        startService(Intent(this, MusicPlayService::class.java))
        browser = MediaBrowser(this, ComponentName(this, MusicPlayService::class.java), object : MediaBrowser.ConnectionCallback() {
            override fun onConnected() {
                controller = MediaController(this@MainActivity, browser.sessionToken).also {
                    it.registerCallback(callback, handler)
                    mediaController = it
                    state = it.playbackState
                    renderMetadata(it.metadata); renderState()
                }
                browser.subscribe(browser.root, subscription)
                if(hasAudioPermission()) controller?.sendCommand(MusicPlayService.CMD_SCAN, null, null)
            }
            override fun onConnectionFailed() { binding.status.text = "连接播放服务失败，请重新打开应用" }
            override fun onConnectionSuspended() { controller = null; binding.status.text = "连接中断，等待系统恢复" }
        }, null)
        browser.connect()
        if(!hasAudioPermission()) requestAudioPermission()
    }

    private fun hasAudioPermission() = checkSelfPermission(if(Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    private fun requestAudioPermission() {
        val permissions = mutableListOf(if(Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE)
        if(Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        requestPermissions(permissions.toTypedArray(), 101)
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if(requestCode == 101) {
            if(hasAudioPermission()) controller?.sendCommand(MusicPlayService.CMD_SCAN, null, null)
            else { binding.status.text = "音乐访问权限被拒绝，点击重新扫描可再次申请"; Toast.makeText(this, "需要音乐权限才能读取本地歌曲", Toast.LENGTH_LONG).show() }
        }
    }
    private fun renderMetadata(value: MediaMetadata?) {
        binding.title.text = value?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "选择一首音乐"
        val artist = value?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        val album = value?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
        binding.artist.text = if(value == null) "本地音源 · 随行相伴" else "$artist · $album"
        duration = value?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0
        binding.progress.max = duration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val cover = value?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
        if(cover != null) binding.cover.setImageBitmap(cover) else binding.cover.setImageResource(R.drawable.ic_music)
        val selected = adapter.highlight(value?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID))
        if(selected >= 0) binding.list.smoothScrollToPosition(selected)
        renderProgress()
    }
    private fun renderState() {
        val playing = state?.state == PlaybackState.STATE_PLAYING
        val buffering = state?.state == PlaybackState.STATE_BUFFERING
        binding.play.setImageResource(if(playing || buffering) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
        binding.play.contentDescription = if(playing || buffering) "暂停" else "播放"
        val mode = state?.extras?.getString("mode")
        binding.mode.text = PlayMode.entries.find { it.name == mode }?.label ?: "顺序播放"
        state?.extras?.getString("status")?.let { binding.status.text = it }
        renderProgress()
    }
    private fun renderProgress() {
        if(dragging) return
        val current = state
        val position = (current?.position ?: 0) + if(current?.state == PlaybackState.STATE_PLAYING) ((SystemClock.elapsedRealtime() - current.lastPositionUpdateTime) * current.playbackSpeed).toLong() else 0
        binding.progress.progress = position.coerceIn(0, duration).toInt()
        binding.time.text = "${MusicAdapter.formatTime(position.coerceIn(0,duration))}  /  ${MusicAdapter.formatTime(duration)}"
    }
    private fun launchPassenger() {
        val manager = getSystemService(DisplayManager::class.java)
        @Suppress("DEPRECATION") val ownDisplayId = windowManager.defaultDisplay.displayId
        val displays = manager.displays.filter { it.displayId != ownDisplayId && it.state != Display.STATE_OFF }
        val intent = Intent(this, PassengerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        val target = displays.firstOrNull { it.flags and Display.FLAG_PRIVATE == 0 }
        try {
            if(target != null && packageManager.hasSystemFeature(PackageManager.FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS)) {
                startActivity(intent, ActivityOptions.makeBasic().setLaunchDisplayId(target.displayId).toBundle())
            } else {
                startActivity(intent)
                Toast.makeText(this, "未检测到可用副屏，已在本屏打开副驾控制器", Toast.LENGTH_LONG).show()
            }
        } catch(error: Exception) { Toast.makeText(this, "当前系统不允许在副屏启动应用", Toast.LENGTH_LONG).show() }
    }
    private val ticker = object : Runnable { override fun run() { renderProgress(); handler.postDelayed(this, 500) } }
    override fun onResume() { super.onResume(); state = controller?.playbackState; renderMetadata(controller?.metadata); renderState(); handler.post(ticker) }
    override fun onPause() { handler.removeCallbacks(ticker); super.onPause() }
    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null); controller?.unregisterCallback(callback)
        if(browser.isConnected) browser.unsubscribe(browser.root)
        browser.disconnect(); super.onDestroy()
    }
}
