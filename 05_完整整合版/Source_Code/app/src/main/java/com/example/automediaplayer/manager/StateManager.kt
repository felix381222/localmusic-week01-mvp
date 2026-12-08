package com.example.automediaplayer.manager

import android.content.Context
import com.example.automediaplayer.model.MyPlaybackState
import com.example.automediaplayer.model.PlayMode

/** 存储端口让实际SharedPreferences和内存测试使用相同的六字段读写规则。 */
interface StateStore {
    fun read(key: String): Any?
    fun write(values: Map<String, Any>)
    fun clear()
}

class PreferencesStateStore(context: Context) : StateStore {
    private val prefs = context.getSharedPreferences("AutoMediaPlayerPrefs", Context.MODE_PRIVATE)
    override fun read(key: String): Any? = prefs.all[key]
    override fun write(values: Map<String, Any>) {
        val editor = prefs.edit()
        values.forEach { (key, value) -> when(value) {
            is Long -> editor.putLong(key, value)
            is Int -> editor.putInt(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is String -> editor.putString(key, value)
        } }
        editor.apply()
    }
    override fun clear() { prefs.edit().clear().apply() }
}

/** 精确按毫秒判断24小时有效期；损坏字段、未来时间戳不会触发错误恢复。 */
class StateManager(private val store: StateStore, private val now: () -> Long = System::currentTimeMillis) {
    fun savePlaybackState(state: MyPlaybackState) = store.write(mapOf(
        "current_music_id" to state.currentMusicId, "current_position" to state.currentPosition,
        "playback_progress" to state.playbackProgress, "play_mode" to state.playMode.name,
        "is_playing" to state.isPlaying, "timestamp" to state.timestamp
    ))
    fun loadPlaybackState(): MyPlaybackState {
        val mode = runCatching { PlayMode.valueOf(store.read("play_mode") as? String ?: "ORDER") }.getOrDefault(PlayMode.ORDER)
        return MyPlaybackState(
            (store.read("current_music_id") as? Number)?.toLong() ?: -1,
            (store.read("current_position") as? Number)?.toInt() ?: 0,
            ((store.read("playback_progress") as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            mode, store.read("is_playing") as? Boolean ?: false,
            (store.read("timestamp") as? Number)?.toLong() ?: 0
        )
    }
    fun isStateExpired(state: MyPlaybackState = loadPlaybackState()): Boolean {
        val age = now() - state.timestamp
        return state.timestamp <= 0 || age < 0 || age >= 24 * 60 * 60 * 1000L
    }
    fun hasValidState() = loadPlaybackState().let { it.isValid() && !isStateExpired(it) }
    fun clearPlaybackState() = store.clear()
}
