package com.tk.myapp.feature.phoneintegration

import org.junit.Assert.*
import org.junit.Test

class BridgeSessionTest {
    @Test
    fun expectsEachFrameOnceInOrderAndInTheRightDirection() {
        val frames = BridgeSession()
        assertEquals("phone:0", frames.outgoing())
        frames.receive("mac:0")
        for (bad in listOf("phone:1", "mac:0", "mac:2", "")) {
            assertTrue(runCatching { frames.receive(bad) }.isFailure)
        }
        frames.receive("mac:1")
        assertEquals("phone:1", frames.outgoing())
    }

    @Test
    fun peerIdAndKeyMustStayTogether() {
        val id = java.util.UUID.randomUUID().toString()
        assertTrue(BridgeSession.validId(id))
        assertFalse(BridgeSession.validId("unknown"))
        val trusted = listOf(TrustedPhonePeer(id, "Mac", "first", 0, 0))
        assertTrue(BridgeSession.matchesIdentity(id, "first", trusted))
        assertFalse(BridgeSession.matchesIdentity(id, "second", trusted))
        assertFalse(BridgeSession.matchesIdentity("different", "first", trusted))
        assertTrue(BridgeSession.matchesIdentity("different", "new", trusted))
    }
}
