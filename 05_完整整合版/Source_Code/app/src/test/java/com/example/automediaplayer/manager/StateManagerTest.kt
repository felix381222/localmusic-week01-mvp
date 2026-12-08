package com.example.automediaplayer.manager

import com.example.automediaplayer.model.*
import org.junit.Assert.*
import org.junit.Test

class StateManagerTest {
    class MemoryStore : StateStore {
        val values=mutableMapOf<String,Any>(); var writes=0
        override fun read(key:String)=values[key]
        override fun write(values:Map<String,Any>) { writes++; this.values.putAll(values) }
        override fun clear() { values.clear() }
    }
    private val now=1800000000000L
    @Test fun writesExactlySixFieldsInSingleTransaction() { val s=MemoryStore(); val m=StateManager(s){now}; m.savePlaybackState(MyPlaybackState(5,2,12345,PlayMode.LOOP,true,now)); assertEquals(6,s.values.size); assertEquals(1,s.writes); assertEquals(5L,s.values["current_music_id"]); assertEquals(2,s.values["current_position"]); assertEquals(12345,s.values["playback_progress"]); assertEquals("LOOP",s.values["play_mode"]); assertEquals(true,s.values["is_playing"]); assertEquals(now,s.values["timestamp"]) }
    @Test fun normalStateRoundTrips() { val s=MemoryStore(); val m=StateManager(s){now}; val state=MyPlaybackState(5,2,12345,PlayMode.SHUFFLE,true,now); m.savePlaybackState(state); assertEquals(state,m.loadPlaybackState()); assertTrue(m.hasValidState()) }
    @Test fun invalidModeFallsBackToOrder() { val s=MemoryStore(); s.values["play_mode"]="broken"; assertEquals(PlayMode.ORDER,StateManager(s){now}.loadPlaybackState().playMode) }
    @Test fun nullModeFallsBackToOrder() { assertEquals(PlayMode.ORDER,StateManager(MemoryStore()){now}.loadPlaybackState().playMode) }
    @Test fun emptyStateIsInvalid() { assertFalse(StateManager(MemoryStore()){now}.hasValidState()) }
    @Test fun expiresExactlyAtTwentyFourHours() { val s=MemoryStore(); val m=StateManager(s){now}; m.savePlaybackState(MyPlaybackState(1,timestamp=now-86400000)); assertFalse(m.hasValidState()) }
    @Test fun justBeforeExpiryIsValid() { val s=MemoryStore(); val m=StateManager(s){now}; m.savePlaybackState(MyPlaybackState(1,timestamp=now-86399999)); assertTrue(m.hasValidState()) }
    @Test fun futureTimestampDoesNotRecover() { val s=MemoryStore(); val m=StateManager(s){now}; m.savePlaybackState(MyPlaybackState(1,timestamp=now+1000)); assertFalse(m.hasValidState()) }
    @Test fun clearRemovesState() { val s=MemoryStore(); val m=StateManager(s){now}; m.savePlaybackState(MyPlaybackState(1,timestamp=now)); m.clearPlaybackState(); assertFalse(m.hasValidState()); assertTrue(s.values.isEmpty()) }
    @Test fun malformedTypesAndNegativeProgressAreSafe() { val s=MemoryStore(); s.values["current_music_id"]="oops"; s.values["playback_progress"]=-20; val state=StateManager(s){now}.loadPlaybackState(); assertEquals(-1L,state.currentMusicId); assertEquals(0,state.playbackProgress) }
}
