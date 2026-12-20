package dev.al.applock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LockPolicyTest {
    private val self = "dev.al.applock"
    private val bank = "com.bank"
    private val chat = "com.chat"
    private val launcher = "com.launcher"
    private val locked = setOf(bank, chat)

    private fun policy() = LockPolicy(self)

    @Test
    fun locksLockedApp() {
        assertEquals(bank, policy().onForeground(bank, locked))
    }

    @Test
    fun ignoresUnlockedApp() {
        assertNull(policy().onForeground(launcher, locked))
    }

    @Test
    fun doesNotRelockWhileLockScreenPending() {
        val p = policy()
        p.onForeground(bank, locked)
        assertNull(p.onForeground(bank, locked))
    }

    @Test
    fun staysUnlockedWhileInApp() {
        val p = policy()
        p.onForeground(bank, locked)
        p.onUnlocked(bank)
        assertNull(p.onForeground(bank, locked))
    }

    @Test
    fun ownPackageDoesNotCountAsLeaving() {
        val p = policy()
        p.onForeground(bank, locked)
        assertNull(p.onForeground(self, locked))
        p.onUnlocked(bank)
        assertNull(p.onForeground(bank, locked))
    }

    @Test
    fun relocksAfterLeavingApp() {
        val p = policy()
        p.onForeground(bank, locked)
        p.onUnlocked(bank)
        p.onForeground(launcher, locked)
        assertEquals(bank, p.onForeground(bank, locked))
    }

    @Test
    fun linkFromOneLockedAppToAnotherDoesNotLoop() {
        val p = policy()
        p.onForeground(bank, locked)
        p.onUnlocked(bank)
        assertEquals(chat, p.onForeground(chat, locked))
        p.onForeground(self, locked)
        p.onUnlocked(chat)
        // Both windows flicker while the lock screen closes.
        assertNull(p.onForeground(bank, locked))
        assertNull(p.onForeground(chat, locked))
        assertNull(p.onForeground(bank, locked))
    }

    @Test
    fun leavingToOtherAppRelocksAllUnlocked() {
        val p = policy()
        p.onForeground(bank, locked)
        p.onUnlocked(bank)
        p.onForeground(chat, locked)
        p.onUnlocked(chat)
        p.onForeground(launcher, locked)
        assertEquals(bank, p.onForeground(bank, locked))
        p.onUnlocked(bank)
        p.onForeground(launcher, locked)
        assertEquals(chat, p.onForeground(chat, locked))
    }

    @Test
    fun screenOffRelocksAllUnlocked() {
        val p = policy()
        p.onForeground(bank, locked)
        p.onUnlocked(bank)
        p.onForeground(chat, locked)
        p.onUnlocked(chat)
        assertEquals(chat, p.onScreenOff(locked))
        p.onUnlocked(chat)
        assertEquals(bank, p.onForeground(bank, locked))
    }

    @Test
    fun abandonedLockScreenRelocksCurrentApp() {
        val p = policy()
        p.onForeground(bank, locked)
        assertEquals(bank, p.onLockDismissed(bank, locked))
    }

    @Test
    fun abandonedLockScreenOverOtherAppDoesNothing() {
        val p = policy()
        p.onForeground(bank, locked)
        assertNull(p.onLockDismissed(launcher, locked))
        assertEquals(bank, p.onForeground(bank, locked))
    }

    @Test
    fun screenOffRelocksForegroundApp() {
        val p = policy()
        p.onForeground(bank, locked)
        p.onUnlocked(bank)
        assertEquals(bank, p.onScreenOff(locked))
        assertNull(p.onForeground(bank, locked))
    }

    @Test
    fun screenOffWithUnlockedForegroundDoesNothing() {
        val p = policy()
        p.onForeground(launcher, locked)
        assertNull(p.onScreenOff(locked))
    }

    @Test
    fun screenOffDuringPendingLockKeepsLock() {
        val p = policy()
        p.onForeground(bank, locked)
        p.onForeground(self, locked)
        assertNull(p.onScreenOff(locked))
    }

    @Test
    fun switchingBackFromLockScreenToTargetRelocks() {
        val p = policy()
        p.onForeground(bank, locked)
        p.onForeground(self, locked)
        assertEquals(bank, p.onForeground(bank, locked))
    }

    @Test
    fun screenOffWhileInOwnUiAfterLeavingAppDoesNothing() {
        val p = policy()
        p.onForeground(bank, locked)
        p.onUnlocked(bank)
        p.onForeground(self, locked)
        assertNull(p.onScreenOff(locked))
    }

    @Test
    fun removingAppFromListStopsLocking() {
        val p = policy()
        assertNull(p.onForeground(bank, setOf(chat)))
    }
}
