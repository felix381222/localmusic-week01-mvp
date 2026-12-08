package com.example.automediaplayer.manager

import com.example.automediaplayer.model.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class PlaylistManagerTest {
    private val songs = (1..5).map { MusicData(it.toLong(), "歌曲$it", "歌手", "专辑", 65000, "content://audio/$it") }
    private fun queue() = PlaylistManager(Random(42)).apply { setPlaylist(songs) }
    @Test fun initializesFirstSongWithoutId() { assertEquals(1L, queue().getCurrentMusic()?.id) }
    @Test fun initializesValidId() { val q=queue(); q.setPlaylist(songs,3); assertEquals(3L,q.getCurrentMusic()?.id) }
    @Test fun invalidIdHasNoSelection() { val q=queue(); q.setPlaylist(songs,99); assertNull(q.getCurrentMusic()); assertTrue(q.moveToNext()); assertEquals(1L,q.getCurrentMusic()?.id) }
    @Test fun defaultModeIsOrder() { assertEquals(PlayMode.ORDER,queue().getPlayMode()) }
    @Test fun modeCycleChangesAllThreeModes() { val q=queue(); PlayMode.entries.forEach { q.setPlayMode(it); assertEquals(it,q.getPlayMode()) } }
    @Test fun shufflePreservesSongAndContents() { val q=queue(); q.moveToPosition(2); q.setPlayMode(PlayMode.SHUFFLE); assertEquals(3L,q.getCurrentMusic()?.id); assertEquals(songs.map{it.id}.toSet(),q.getPlaylist().map{it.id}.toSet()) }
    @Test fun orderStopsAtEnd() { val q=queue(); q.moveToPosition(4); assertFalse(q.moveToNext()); assertEquals(5L,q.getCurrentMusic()?.id) }
    @Test fun orderPreviousClampsAtStart() { val q=queue(); assertTrue(q.moveToPrevious()); assertEquals(0,q.getCurrentPosition()) }
    @Test fun loopWrapsForward() { val q=queue(); q.setPlayMode(PlayMode.LOOP); q.moveToPosition(4); assertTrue(q.moveToNext()); assertEquals(1L,q.getCurrentMusic()?.id) }
    @Test fun loopWrapsBackward() { val q=queue(); q.setPlayMode(PlayMode.LOOP); assertTrue(q.moveToPrevious()); assertEquals(5L,q.getCurrentMusic()?.id) }
    @Test fun emptyListIsSafeInAllModes() { val q=PlaylistManager(); PlayMode.entries.forEach { q.setPlaylist(emptyList()); q.setPlayMode(it); assertFalse(q.moveToNext()); assertFalse(q.moveToPrevious()); assertNull(q.moveToPosition(0)); assertNull(q.getCurrentMusic()) } }
    @Test fun moveToPositionRejectsInvalidWithoutMutation() { val q=queue(); assertNull(q.moveToPosition(-1)); assertNull(q.moveToPosition(10)); assertEquals(0,q.getCurrentPosition()) }
    @Test fun moveToPositionSelectsValid() { val q=queue(); assertEquals(4L,q.moveToPosition(3)?.id) }
    @Test fun shuffleDoesNotRepeatWithinOneRound() { val q=queue(); q.setPlayMode(PlayMode.SHUFFLE); val ids=mutableSetOf(q.getCurrentMusic()!!.id); repeat(4) { assertTrue(q.moveToNext()); assertTrue(ids.add(q.getCurrentMusic()!!.id)) }; assertEquals(5,ids.size) }
    @Test fun shuffleContinuesAfterRound() { val q=queue(); q.setPlayMode(PlayMode.SHUFFLE); repeat(20) { val id=q.getCurrentMusic()?.id; assertTrue(q.moveToNext()); assertNotEquals(id,q.getCurrentMusic()?.id) } }
    @Test fun shufflePreviousReturnsActualHistory() { val q=queue(); q.setPlayMode(PlayMode.SHUFFLE); val first=q.getCurrentMusic()?.id; q.moveToNext(); val second=q.getCurrentMusic()?.id; q.moveToNext(); q.moveToPrevious(); assertEquals(second,q.getCurrentMusic()?.id); q.moveToPrevious(); assertEquals(first,q.getCurrentMusic()?.id) }
    @Test fun singleSongShuffleIsSafe() { val q=PlaylistManager(); q.setPlaylist(songs.take(1)); q.setPlayMode(PlayMode.SHUFFLE); repeat(3) { assertTrue(q.moveToNext()); assertEquals(1L,q.getCurrentMusic()?.id) } }
    @Test fun switchingBackToOrderRestoresOrdering() { val q=queue(); q.moveToPosition(3); q.setPlayMode(PlayMode.SHUFFLE); q.setPlayMode(PlayMode.ORDER); assertEquals(songs,q.getPlaylist()); assertEquals(4L,q.getCurrentMusic()?.id) }
    @Test fun defensiveCopyPreventsExternalMutation() { val list=songs.toMutableList(); val q=PlaylistManager(); q.setPlaylist(list); list.clear(); assertEquals(5,q.getPlaylist().size) }
}
