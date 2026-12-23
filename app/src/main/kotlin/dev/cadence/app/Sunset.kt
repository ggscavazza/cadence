package dev.cadence.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import dev.cadence.core.Sun
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Today's sunset, worked out once and then remembered.
 *
 * The day only ever needs the minute the sun goes down, so that is all that is kept: the
 * fix itself is used here and thrown away, which is why nothing about where he is exists
 * on the phone to be read or backed up.
 */
object Sunset {

    /** The minute already stored for [date], or one worked out from the phone's last fix. */
    fun forToday(store: Store, context: Context, date: LocalDate): LocalTime? {
        store.sunsetOn(date.toString())?.let { return LocalTime.of(it / 60, it % 60) }
        // Read at launch, not only when he taps the button: without this the second day
        // onwards runs on default light times until he taps again.
        val fix = lastFix(context) ?: return null
        val at = Sun.sunset(date, fix.first, fix.second, ZoneId.systemDefault()) ?: return null
        store.setSunset(date.toString(), at.hour * 60 + at.minute)
        return at
    }

    /** The last fix the phone already has, if he has granted coarse location. */
    private fun lastFix(context: Context): Pair<Double, Double>? {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null
        return runCatching {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val fix = manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: manager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
                ?: manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            fix?.let { it.latitude to it.longitude }
        }.getOrNull()
    }
}
