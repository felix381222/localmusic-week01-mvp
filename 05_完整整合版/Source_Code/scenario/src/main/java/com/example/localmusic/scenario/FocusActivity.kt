package com.example.localmusic.scenario

import android.app.Activity
import android.content.Intent
import android.media.*
import android.os.Bundle
import android.util.Log
import android.widget.TextView

/** 独立UID的测试音源，使用真实系统焦点请求验证播放器回调。 */
class FocusActivity : Activity() {
    private var request: AudioFocusRequest? = null
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    override fun onCreate(state: Bundle?) { super.onCreate(state); handle(intent) }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handle(intent) }
    private fun handle(intent: Intent) {
        request?.let { audio.abandonAudioFocusRequest(it) }; request=null
        if(intent.getBooleanExtra("release",false)) { finish(); return }
        val gain=intent.getIntExtra("gain",AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        request=AudioFocusRequest.Builder(gain)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(if(gain==3) AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE else AudioAttributes.USAGE_MEDIA).setContentType(if(gain==3) AudioAttributes.CONTENT_TYPE_SPEECH else AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setOnAudioFocusChangeListener { Log.i("FocusScenario","change=$it") }.build()
        val result=audio.requestAudioFocus(request!!)
        setContentView(TextView(this).apply { text="音频焦点场景测试\n请求类型 $gain\n系统结果 $result\n通过adb发送release恢复播放器"; textSize=30f; setPadding(40,60,40,40) })
        Log.i("FocusScenario","request=$gain result=$result")
    }
    override fun onDestroy() { request?.let{audio.abandonAudioFocusRequest(it)}; super.onDestroy() }
}
