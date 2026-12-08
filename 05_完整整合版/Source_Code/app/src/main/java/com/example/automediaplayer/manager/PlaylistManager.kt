package com.example.automediaplayer.manager

import com.example.automediaplayer.model.MusicData
import com.example.automediaplayer.model.PlayMode
import kotlin.random.Random

/** 纯业务队列，随机模式按一轮不重复抽取，并用历史栈支持原路回退。 */
class PlaylistManager(private val random: Random = Random.Default) {
    private var original = emptyList<MusicData>()
    private var playlist = emptyList<MusicData>()
    private var position = -1
    private var mode = PlayMode.ORDER
    private val history = mutableListOf<Int>()
    private val visited = mutableSetOf<Int>()

    fun setPlaylist(items: List<MusicData>, musicId: Long? = null) {
        original = items.distinctBy { it.id }.toList()
        playlist = if (mode == PlayMode.SHUFFLE) original.shuffled(random) else original
        position = when { playlist.isEmpty() -> -1; musicId == null -> 0; else -> playlist.indexOfFirst { it.id == musicId } }
        resetHistory()
    }
    fun getPlaylist() = playlist.toList()
    fun getCurrentMusic() = playlist.getOrNull(position)
    fun getCurrentPosition() = position
    fun getPlayMode() = mode
    fun setPlayMode(value: PlayMode) {
        if (value == mode) return
        val id = getCurrentMusic()?.id
        mode = value
        playlist = if (mode == PlayMode.SHUFFLE) original.shuffled(random) else original
        position = if (id == null) { if (playlist.isEmpty()) -1 else 0 } else playlist.indexOfFirst { it.id == id }
        resetHistory()
    }
    fun moveToPosition(value: Int): MusicData? {
        if (value !in playlist.indices) return null
        position = value
        resetHistory()
        return getCurrentMusic()
    }
    fun moveToNext(): Boolean {
        if (playlist.isEmpty()) return false
        val next = when (mode) {
            PlayMode.ORDER -> if (position < playlist.lastIndex) position + 1 else -1
            PlayMode.LOOP -> (position + 1) % playlist.size
            PlayMode.SHUFFLE -> {
                if (playlist.size == 1) 0 else {
                    var candidates = playlist.indices.filter { it != position && it !in visited }
                    if (candidates.isEmpty()) {
                        visited.clear()
                        if (position >= 0) visited.add(position)
                        candidates = playlist.indices.filter { it != position }
                    }
                    candidates.random(random)
                }
            }
        }
        if (next < 0) return false
        if (mode == PlayMode.SHUFFLE && position >= 0) history.add(position)
        position = next
        visited.add(next)
        return true
    }
    fun moveToPrevious(): Boolean {
        if (playlist.isEmpty()) return false
        position = when (mode) {
            PlayMode.ORDER -> (position - 1).coerceAtLeast(0)
            PlayMode.LOOP -> if (position <= 0) playlist.lastIndex else position - 1
            PlayMode.SHUFFLE -> if (history.isNotEmpty()) history.removeAt(history.lastIndex) else position.coerceAtLeast(0)
        }
        return true
    }
    private fun resetHistory() { history.clear(); visited.clear(); if (position >= 0) visited.add(position) }
}
