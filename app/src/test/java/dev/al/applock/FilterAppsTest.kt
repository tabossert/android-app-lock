package dev.al.applock

import org.junit.Assert.assertEquals
import org.junit.Test

class FilterAppsTest {
    private val apps = listOf(
        App("com.chase.sig.android", "Chase"),
        App("com.google.android.gm", "Gmail"),
        App("org.thoughtcrime.securesms", "Signal"),
    )

    @Test
    fun blankQueryReturnsAll() {
        assertEquals(apps, filterApps(apps, "  "))
    }

    @Test
    fun matchesLabelIgnoringCase() {
        assertEquals(listOf(apps[1]), filterApps(apps, "GMA"))
    }

    @Test
    fun matchesPackageName() {
        assertEquals(listOf(apps[2]), filterApps(apps, "securesms"))
    }

    @Test
    fun trimsQuery() {
        assertEquals(listOf(apps[0]), filterApps(apps, " chase "))
    }

    @Test
    fun noMatchReturnsEmpty() {
        assertEquals(emptyList<App>(), filterApps(apps, "zzz"))
    }
}
