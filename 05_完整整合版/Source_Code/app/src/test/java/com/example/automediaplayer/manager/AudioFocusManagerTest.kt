package com.example.automediaplayer.manager

import org.junit.Assert.*
import org.junit.Test

class AudioFocusManagerTest {
    class Backend : FocusBackend {
        var granted=true; var released=0; var requests=0; var callback:((Int)->Unit)?=null
        override fun request(callback:(Int)->Unit):Boolean { requests++; this.callback=callback; return granted }
        override fun abandon() { released++ }
    }
    class Listener : AudioFocusListener {
        val events=mutableListOf<String>()
        override fun onAudioFocusGained() { events.add("gain") }
        override fun onAudioFocusLostTransient() { events.add("transient") }
        override fun onAudioFocusLostTransientCanDuck() { events.add("duck") }
        override fun onAudioFocusLostPermanent() { events.add("loss") }
    }
    @Test fun grantedRequestHasFocus() { val b=Backend(); val m=AudioFocusManager(b); assertTrue(m.requestAudioFocus(Listener())); assertTrue(m.hasFocus()) }
    @Test fun failedRequestDoesNotHaveFocus() { val b=Backend().apply{granted=false}; val m=AudioFocusManager(b); assertFalse(m.requestAudioFocus(Listener())); assertFalse(m.hasFocus()) }
    @Test fun gainUpdatesFocusAndNotifies() { val b=Backend(); val l=Listener(); val m=AudioFocusManager(b); m.requestAudioFocus(l); b.callback!!(-2); b.callback!!(1); assertTrue(m.hasFocus()); assertEquals(listOf("transient","gain"),l.events) }
    @Test fun permanentLossUpdatesFocusAndNotifies() { val b=Backend(); val l=Listener(); val m=AudioFocusManager(b); m.requestAudioFocus(l); b.callback!!(-1); assertFalse(m.hasFocus()); assertEquals(listOf("loss"),l.events) }
    @Test fun transientLossUpdatesFocusAndNotifies() { val b=Backend(); val l=Listener(); val m=AudioFocusManager(b); m.requestAudioFocus(l); b.callback!!(-2); assertFalse(m.hasFocus()); assertEquals(listOf("transient"),l.events) }
    @Test fun duckAllowsPlaybackAndNotifies() { val b=Backend(); val l=Listener(); val m=AudioFocusManager(b); m.requestAudioFocus(l); b.callback!!(-3); assertTrue(m.hasFocus()); assertEquals(listOf("duck"),l.events) }
    @Test fun releaseAfterTransientStillAbandonsSystemRequest() { val b=Backend(); val m=AudioFocusManager(b); m.requestAudioFocus(Listener()); b.callback!!(-2); m.abandonAudioFocus(); assertEquals(1,b.released); assertFalse(m.hasFocus()) }
    @Test fun repeatedReleaseIsIdempotent() { val b=Backend(); val m=AudioFocusManager(b); m.requestAudioFocus(Listener()); m.abandonAudioFocus(); m.abandonAudioFocus(); assertEquals(1,b.released) }
    @Test fun staleGainAfterReleaseCannotResume() { val b=Backend(); val l=Listener(); val m=AudioFocusManager(b); m.requestAudioFocus(l); m.abandonAudioFocus(); b.callback!!(1); assertFalse(m.hasFocus()); assertTrue(l.events.isEmpty()) }
    @Test fun redundantPlayDoesNotRequestFocusAgain() { val b=Backend(); val m=AudioFocusManager(b); m.requestAudioFocus(Listener()); m.requestAudioFocus(Listener()); assertEquals(1,b.requests) }
}
