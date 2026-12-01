package com.arsenic.notify

import com.arsenic.notify.core.MirrorRegistry
import com.arsenic.notify.core.MirrorRegistry.Decision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MirrorRegistryTest {

    @Test
    fun newThenDuplicateThenUpdateKeepsSameId() {
        val r = MirrorRegistry()
        val first = r.decide("k1", 1)
        assertEquals(Decision.NEW, first.decision)
        assertEquals(Decision.DUPLICATE, r.decide("k1", 1).decision)
        val upd = r.decide("k1", 2)
        assertEquals(Decision.UPDATE, upd.decision)
        assertEquals(first.id, upd.id)
    }

    @Test
    fun distinctKeysGetDistinctIds() {
        val r = MirrorRegistry()
        assertNotEquals(r.decide("a", 1).id, r.decide("b", 1).id)
    }

    @Test
    fun forgetReturnsIdOnce() {
        val r = MirrorRegistry()
        val id = r.decide("a", 1).id
        assertEquals(id, r.forget("a"))
        assertNull(r.forget("a"))
        assertFalse(r.contains("a"))
    }

    @Test
    fun dismissedCopyComesBackOnlyWithNewContent() {
        val r = MirrorRegistry()
        val id = r.decide("a", 1).id
        r.markDismissed(id)
        assertEquals(Decision.DUPLICATE, r.decide("a", 1).decision)
        val again = r.decide("a", 2)
        assertEquals(Decision.NEW, again.decision)
        assertEquals(id, again.id)
    }

    @Test
    fun adoptAvoidsIdCollisions() {
        val r = MirrorRegistry(firstId = 10)
        r.adopt("old", 10, 0)
        val fresh = r.decide("new", 5)
        assertNotEquals(10, fresh.id)
        assertTrue(r.contains("old"))
    }

    @Test
    fun capacityIsBounded() {
        val r = MirrorRegistry(maxEntries = 3)
        repeat(10) { r.decide("k$it", it) }
        assertEquals(3, r.size())
        assertTrue(r.contains("k9"))
        assertFalse(r.contains("k0"))
    }
}
