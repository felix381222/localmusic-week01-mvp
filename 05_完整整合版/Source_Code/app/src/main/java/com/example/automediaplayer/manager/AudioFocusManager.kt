package com.example.automediaplayer.manager

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

interface AudioFocusListener {
    fun onAudioFocusGained()
    fun onAudioFocusLostTransient()
    fun onAudioFocusLostTransientCanDuck()
    fun onAudioFocusLostPermanent()
}
interface FocusBackend { fun request(callback: (Int) -> Unit): Boolean; fun abandon() }

/** 系统适配层只负责申请/释放；四态业务转换在可测试的管理类中。 */
class AndroidFocusBackend(context: Context) : FocusBackend {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var request: AudioFocusRequest? = null
    override fun request(callback: (Int) -> Unit): Boolean {
        if (request == null) request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            // 允许导航降音共存；声明宁可暂停会被车载焦点策略转换为TRANSIENT。
            .setWillPauseWhenDucked(false).setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener({ callback(it) }, Handler(Looper.getMainLooper())).build()
        return audio.requestAudioFocus(request!!) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }
    override fun abandon() { request?.let { audio.abandonAudioFocusRequest(it) }; request = null }
}

/** 临时丢失期间仍保留请求，用户暂停/永久丢失时也能正确释放。 */
class AudioFocusManager(private val backend: FocusBackend) {
    private var listener: AudioFocusListener? = null
    private var requested = false
    private var focus = false
    fun requestAudioFocus(value: AudioFocusListener): Boolean {
        listener = value
        if (focus) return true
        requested = true
        focus = backend.request(::onFocusChanged)
        return focus
    }
    fun abandonAudioFocus() {
        if (requested) backend.abandon()
        requested = false; focus = false; listener = null
    }
    fun hasFocus() = focus
    private fun onFocusChanged(change: Int) {
        // 已释放的旧系统回调不得使播放器再次自动播放。
        if (!requested) return
        when(change) {
            AudioManager.AUDIOFOCUS_GAIN -> { focus = true; listener?.onAudioFocusGained() }
            AudioManager.AUDIOFOCUS_LOSS -> { focus = false; listener?.onAudioFocusLostPermanent() }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> { focus = false; listener?.onAudioFocusLostTransient() }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> { focus = true; listener?.onAudioFocusLostTransientCanDuck() }
        }
    }
}
