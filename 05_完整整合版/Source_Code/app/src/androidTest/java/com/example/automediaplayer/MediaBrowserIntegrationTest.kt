package com.example.automediaplayer

import android.content.ComponentName
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.Bundle
import android.app.Instrumentation
import com.example.automediaplayer.service.MusicPlayService
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** 在AAOS设备上真实连接服务并验证控制通道，不直接调用Service内部实现。 */
@Suppress("DEPRECATION")
class MediaBrowserIntegrationTest(instrumentation: Instrumentation) : DeviceCase(instrumentation) {
    fun testBrowsePlaybackSeekModesAndQueue() {
        lateinit var browser:MediaBrowser
        lateinit var controller:MediaController
        var songs:List<MediaBrowser.MediaItem> = emptyList()
        val connected=CountDownLatch(1)
        instrumentation.runOnMainSync {
            browser=MediaBrowser(instrumentation.targetContext,
                ComponentName(instrumentation.targetContext,MusicPlayService::class.java),
                object:MediaBrowser.ConnectionCallback() {
                    override fun onConnected() {
                        controller=MediaController(instrumentation.targetContext,browser.sessionToken)
                        browser.subscribe(browser.root,object:MediaBrowser.SubscriptionCallback() {
                            override fun onChildrenLoaded(parentId:String,children:MutableList<MediaBrowser.MediaItem>) {
                                songs=children.toList(); if(children.isNotEmpty())connected.countDown()
                            }
                        })
                    }
                },null)
            browser.connect()
        }
        try {
            assertTrue("MediaBrowser列表须在8秒内就绪",connected.await(8,TimeUnit.SECONDS))
            assertTrue("过滤45秒以下音频",songs.none{it.description.title.toString().contains("Short_Filter")})
            assertEquals("测试音乐应为三首",3,songs.size)
            fun main(action:()->Unit)=instrumentation.runOnMainSync(action)
            fun await(message:String,predicate:()->Boolean) {
                val end=System.currentTimeMillis()+15000
                while(System.currentTimeMillis()<end&&!predicate())Thread.sleep(80)
                assertTrue(message,predicate())
            }
            val first=songs[0].mediaId
            main{controller.transportControls.playFromMediaId(first,null)}
            await("可播放指定歌曲"){controller.playbackState?.state==PlaybackState.STATE_PLAYING}
            main{controller.transportControls.pause()}
            await("暂停状态同步"){controller.playbackState?.state==PlaybackState.STATE_PAUSED}
            main{controller.transportControls.seekTo(23000)}
            await("拖动进度同步"){(controller.playbackState?.position?:0) in 22500..23500}
            main{controller.sendCommand(MusicPlayService.CMD_MODE,Bundle().apply{putString("mode","LOOP")},null)}
            await("循环模式同步"){controller.playbackState?.extras?.getString("mode")=="LOOP"}
            main{controller.transportControls.playFromMediaId(songs.last().mediaId,null)}
            await("末尾歌曲播放"){controller.metadata?.description?.mediaId==songs.last().mediaId}
            main{controller.transportControls.skipToNext()}
            await("循环末尾回到首曲"){controller.metadata?.description?.mediaId==first}
            main{controller.transportControls.skipToPrevious()}
            await("循环首曲回到末曲"){controller.metadata?.description?.mediaId==songs.last().mediaId}
            main{controller.sendCommand(MusicPlayService.CMD_MODE,Bundle().apply{putString("mode","SHUFFLE")},null)}
            await("随机模式同步"){controller.playbackState?.extras?.getString("mode")=="SHUFFLE"}
            val before=controller.metadata?.description?.mediaId
            main{controller.transportControls.skipToNext()}
            await("随机切换不同歌曲"){controller.metadata?.description?.mediaId!=before}
            main{controller.transportControls.skipToPrevious()}
            await("随机上一首返回历史"){controller.metadata?.description?.mediaId==before}
            main{controller.transportControls.pause()}
        } finally {
            instrumentation.runOnMainSync { if(browser.isConnected)browser.unsubscribe(browser.root);browser.disconnect() }
        }
    }
}
