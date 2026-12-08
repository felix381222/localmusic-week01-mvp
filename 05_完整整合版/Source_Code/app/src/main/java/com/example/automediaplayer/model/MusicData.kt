package com.example.automediaplayer.model

/** 媒体库记录。以字符串保存内容URI，模型及队列测试不依赖Android运行时。 */
data class MusicData(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val uri: String,
    val albumId: Long = -1,
    val volume: String = "external"
)

enum class PlayMode(val label: String) { ORDER("顺序播放"), LOOP("列表循环"), SHUFFLE("随机播放") }

/** 仅持久化恢复所需的六个字段，不序列化歌单和封面。 */
data class MyPlaybackState(
    val currentMusicId: Long = -1,
    val currentPosition: Int = 0,
    val playbackProgress: Int = 0,
    val playMode: PlayMode = PlayMode.ORDER,
    val isPlaying: Boolean = false,
    val timestamp: Long = 0
) { fun isValid() = currentMusicId >= 0 && playbackProgress >= 0 }
