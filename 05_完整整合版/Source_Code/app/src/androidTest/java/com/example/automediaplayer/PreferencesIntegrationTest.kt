package com.example.automediaplayer

import android.app.Instrumentation
import com.example.automediaplayer.manager.*
import com.example.automediaplayer.model.*

/** 真正Android进程下验证SharedPreferences.apply的六字段写入和恢复。 */
@Suppress("DEPRECATION")
class PreferencesIntegrationTest(instrumentation: Instrumentation) : DeviceCase(instrumentation) {
    fun testSixFieldPreferencesRoundTrip() {
        val context=instrumentation.targetContext
        // 独立测试命名空间，避免覆盖演示播放器的播放状态。
        val testContext=object:android.content.ContextWrapper(context) {
            override fun getSharedPreferences(name:String,mode:Int)=super.getSharedPreferences("integration_"+name,mode)
        }
        val store=PreferencesStateStore(testContext)
        val manager=StateManager(store)
        try {
            val expected=MyPlaybackState(42,2,23100,PlayMode.SHUFFLE,false,System.currentTimeMillis())
            manager.savePlaybackState(expected)
            assertEquals(expected,manager.loadPlaybackState())
            assertTrue(manager.hasValidState())
            assertEquals(6,testContext.getSharedPreferences("AutoMediaPlayerPrefs",0).all.size)
        } finally { manager.clearPlaybackState() }
    }
}
