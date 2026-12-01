package com.arsenic.notify

import com.arsenic.notify.core.LockscreenPolicy
import com.arsenic.notify.core.LockscreenPolicy.NO_OVERRIDE
import com.arsenic.notify.core.LockscreenPolicy.PRIVATE
import com.arsenic.notify.core.LockscreenPolicy.PUBLIC
import com.arsenic.notify.core.LockscreenPolicy.SECRET
import org.junit.Assert.assertEquals
import org.junit.Test

class LockscreenPolicyTest {

    @Test
    fun neverMoreVisibleThanDeclaredBySourceApp() {
        // Même si l'utilisateur choisit d'ignorer le réglage, une app SECRET reste SECRET.
        assertEquals(SECRET, LockscreenPolicy.effective(SECRET, PUBLIC, respectOverride = false))
        assertEquals(SECRET, LockscreenPolicy.effective(SECRET, NO_OVERRIDE, respectOverride = true))
    }

    @Test
    fun userOverrideIsRespectedByDefault() {
        assertEquals(SECRET, LockscreenPolicy.effective(PRIVATE, SECRET, respectOverride = true))
        assertEquals(PRIVATE, LockscreenPolicy.effective(PUBLIC, PRIVATE, respectOverride = true))
    }

    @Test
    fun overrideCannotRaiseVisibility() {
        assertEquals(PRIVATE, LockscreenPolicy.effective(PRIVATE, PUBLIC, respectOverride = true))
    }

    @Test
    fun ignoringOverrideKeepsDeclaredVisibility() {
        assertEquals(PRIVATE, LockscreenPolicy.effective(PRIVATE, SECRET, respectOverride = false))
    }

    @Test
    fun outOfRangeValuesAreClamped() {
        assertEquals(PUBLIC, LockscreenPolicy.effective(7, NO_OVERRIDE, respectOverride = true))
        assertEquals(SECRET, LockscreenPolicy.effective(-9, NO_OVERRIDE, respectOverride = true))
    }
}
