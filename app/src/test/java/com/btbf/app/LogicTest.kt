package com.btbf.app

import org.junit.Assert.*
import org.junit.Test

class LogicTest {
    @Test fun addresses() {
        assertEquals("https://example.com", Address.toUrl(" example.com "))
        assertEquals("https://example.com/a?b=c", Address.toUrl("example.com/a?b=c"))
        assertEquals("http://x.de", Address.toUrl("http://x.de"))
        assertEquals("https://duckduckgo.com/?q=wetter+k%C3%B6ln", Address.toUrl("wetter köln"))
        assertEquals("https://duckduckgo.com/?q=wetter", Address.toUrl("wetter"))
        assertNull(Address.toUrl("  "))
    }

    @Test fun adHostsIncludeSubdomainsButNotLookalikes() {
        assertTrue(AdBlocker.isAd("ad.g.doubleclick.net"))
        assertFalse(AdBlocker.isAd("notdoubleclick.net"))
        assertFalse(AdBlocker.isAd(null))
    }

    @Test fun zoomStaysInRange() {
        assertEquals(110, Zoom.larger(100))
        assertEquals(90, Zoom.smaller(100))
        assertEquals(200, Zoom.larger(200))
        assertEquals(50, Zoom.smaller(50))
    }

    @Test fun cursorAcceleratesAndScrollsAtEdge() {
        val m = CursorMotion(1f).apply { resize(1000f, 500f) }
        assertEquals(500f, m.x); assertEquals(250f, m.y)
        m.press(0, 1)
        assertEquals("Antippen bewegt sofort", 258f, m.y)
        val before = m.y; m.advance(0.016f); val first = m.y - before
        repeat(30) { m.advance(0.016f) }
        val mid = m.y; m.advance(0.016f)
        assertTrue(m.y == 499f || m.y - mid > first)
        repeat(60) { m.advance(0.016f) }
        assertEquals(499f, m.y)
        assertTrue(m.advance(0.016f).second > 0)
        m.release(0, 1)
        assertEquals(0f to 0f, m.advance(0.016f))
    }
}
