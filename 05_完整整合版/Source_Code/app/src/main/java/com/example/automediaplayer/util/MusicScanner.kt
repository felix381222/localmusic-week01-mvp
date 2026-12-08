package com.example.automediaplayer.util

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.example.automediaplayer.model.MusicData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 在IO协程中查询聚合外部媒体库，涵盖已经被系统索引的USB卷。 */
object MusicScanner {
    suspend fun scanMusicFiles(context: Context): List<MusicData> = withContext(Dispatchers.IO) {
        val base = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val columns = mutableListOf("_id", "title", "artist", "album", "duration", "album_id")
        if (Build.VERSION.SDK_INT >= 29) columns.add("volume_name")
        val songs = mutableListOf<MusicData>()
        context.contentResolver.query(base, columns.toTypedArray(), "is_music != 0 AND duration >= ?", arrayOf("45000"), "title COLLATE NOCASE ASC")?.use { cursor ->
            while(cursor.moveToNext()) {
                fun str(name: String) = cursor.getString(cursor.getColumnIndexOrThrow(name)).orEmpty()
                fun long(name: String) = cursor.getLong(cursor.getColumnIndexOrThrow(name))
                val id = long("_id")
                val volume = if (Build.VERSION.SDK_INT >= 29) str("volume_name") else "external"
                val collection = if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.getContentUri(volume) else base
                songs.add(MusicData(id, str("title").ifBlank { "未命名音频" }, str("artist").replace("<unknown>", "未知歌手"), str("album").replace("<unknown>", "未知专辑"), long("duration"), ContentUris.withAppendedId(collection, id).toString(), long("album_id"), volume))
            }
        }
        songs
    }
}
