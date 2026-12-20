package dev.al.applock

/**
 * Decides when a locked app needs the lock screen. Each method returns the package
 * to lock now, or null. Unlock state is memory only, so a restart relocks everything.
 */
class LockPolicy(private val selfPackage: String) {
    private var foreground: String? = null
    // Every locked app unlocked since the user last left to an unlocked app or the screen went off.
    private val unlocked = mutableSetOf<String>()
    private var pending: String? = null
    private var lockShown = false

    fun onForeground(pkg: String, locked: Set<String>): String? {
        foreground = pkg
        // Our own lock screen and settings UI sit on top without counting as leaving.
        if (pkg == selfPackage) {
            if (pending != null) lockShown = true
            return null
        }
        if (pkg in unlocked) return null
        // Before the lock screen appears the target is still in front; after, coming back to it means a switch past the lock.
        if (pkg == pending && !lockShown) return null
        if (pkg !in locked) unlocked.clear()
        pending = null
        return lockIfNeeded(pkg, locked)
    }

    fun onUnlocked(pkg: String) {
        unlocked += pkg
        pending = null
        lockShown = false
    }

    /** Lock screen went away without a successful scan. */
    fun onLockDismissed(currentForeground: String?, locked: Set<String>): String? {
        pending = null
        lockShown = false
        if (currentForeground == null || currentForeground == selfPackage) return null
        foreground = currentForeground
        return lockIfNeeded(currentForeground, locked)
    }

    fun onScreenOff(locked: Set<String>): String? {
        unlocked.clear()
        if (pending != null) return null
        return foreground?.let { lockIfNeeded(it, locked) }
    }

    private fun lockIfNeeded(pkg: String, locked: Set<String>): String? {
        if (pkg !in locked) return null
        pending = pkg
        lockShown = false
        return pkg
    }
}
