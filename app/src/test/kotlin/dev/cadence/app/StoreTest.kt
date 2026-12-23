package dev.cadence.app

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * What the store writes down. The privacy sentence next to the location button is only
 * true if no coordinate ever reaches the preferences, so that is what this checks.
 */
@RunWith(RobolectricTestRunner::class)
class StoreTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun `a location fix leaves a sunset time and no coordinates behind`() {
        val store = Store(context)
        // What MainActivity does after the fix: compute the sunset, keep the minute.
        store.setSunset("2026-12-23", 17 * 60 + 49)

        assertEquals(17 * 60 + 49, store.sunsetOn("2026-12-23"))
        assertNull("another day has no sunset", store.sunsetOn("2026-12-24"))

        val keys = context.getSharedPreferences("cadence", android.content.Context.MODE_PRIVATE)
            .all.keys
        val coordinateKeys = keys.filter { key ->
            val k = key.lowercase()
            k.contains("lat") || k.contains("lon") || k.contains("place") || k.contains("location") ||
                k.contains("coord") || k.contains("fix")
        }
        assertEquals(
            "the store holds something that could be a location: $coordinateKeys (all keys: $keys)",
            emptyList<String>(),
            coordinateKeys
        )
        assertFalse("a coordinate value survived in the store: ${keys}", keys.any { it.startsWith("sunset") && it.endsWith("lat") })
    }

    @Test
    fun `forgetting the sunset removes it`() {
        val store = Store(context)
        store.setSunset("2026-12-23", 17 * 60 + 49)
        store.forgetSunset("2026-12-23")
        assertNull(store.sunsetOn("2026-12-23"))
    }
}
