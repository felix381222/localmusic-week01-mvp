package com.example.automediaplayer

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle

/** 使用原生Instrumentation协议，无额外测试框架下载依赖。 */
open class DeviceCase(val instrumentation:Instrumentation) {
    fun assertEquals(expected:Any?,actual:Any?) { check(expected==actual){"expected=$expected actual=$actual"} }
    fun assertEquals(message:String,expected:Any?,actual:Any?) { check(expected==actual){"$message expected=$expected actual=$actual"} }
    fun assertTrue(value:Boolean) { check(value) }
    fun assertTrue(message:String,value:Boolean) { check(value){message} }
}
class DeviceIntegrationRunner : Instrumentation() {
    override fun onCreate(arguments:Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        val tests=listOf(
            "testSixFieldPreferencesRoundTrip" to { PreferencesIntegrationTest(this).testSixFieldPreferencesRoundTrip() },
            "testBrowsePlaybackSeekModesAndQueue" to { MediaBrowserIntegrationTest(this).testBrowsePlaybackSeekModesAndQueue() }
        )
        var failures=0
        tests.forEachIndexed { index,(name,action) ->
            val status=Bundle().apply{putString("class","LocalMusicDeviceIntegration");putString("test",name);putInt("numtests",tests.size);putInt("current",index+1);putString("id","InstrumentationTestRunner")}
            sendStatus(1,status)
            try { action();status.putString("stream",".");sendStatus(0,status) }
            catch(error:Throwable) { failures++;status.putString("stack",error.stackTraceToString());status.putString("stream",error.toString());sendStatus(-2,status) }
        }
        finish(Activity.RESULT_OK,Bundle().apply{putString("stream",if(failures==0)"\nOK (${tests.size} tests)\n" else "\nFAILURES: $failures/${tests.size}\n")})
    }
}
