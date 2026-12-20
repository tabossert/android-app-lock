package dev.al.applock

import android.content.Context

class LockedApps(context: Context) {
    private val prefs = context.getSharedPreferences("locked_apps", Context.MODE_PRIVATE)

    fun get(): Set<String> = prefs.getStringSet(KEY, emptySet())!!.toSet()

    fun set(packages: Collection<String>, locked: Boolean) {
        val next = if (locked) get() + packages else get() - packages.toSet()
        prefs.edit().putStringSet(KEY, next).apply()
    }

    companion object {
        private const val KEY = "packages"

        /** Locking these stops someone force-stopping, disabling or uninstalling App Lock. */
        val GUARD = setOf("com.android.settings", "com.google.android.packageinstaller")
    }
}
