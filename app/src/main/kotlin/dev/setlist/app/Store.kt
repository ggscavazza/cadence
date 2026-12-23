package dev.setlist.app

import android.content.Context
import dev.setlist.core.Difficulty
import dev.setlist.core.LoggedSession
import dev.setlist.core.Profile
import dev.setlist.core.SessionLog

/** Everything the app keeps on the phone: the profile and the session log. */
class Store(context: Context) {

    private val prefs = context.getSharedPreferences("setlist", Context.MODE_PRIVATE)

    var weightKg: Double
        get() = prefs.getFloat("weight", 72f).toDouble()
        set(value) {
            prefs.edit().putFloat("weight", value.toFloat()).apply()
        }

    var minutes: Int
        get() = prefs.getInt("minutes", 20)
        set(value) {
            prefs.edit().putInt("minutes", value).apply()
        }

    var difficulty: Difficulty
        get() = runCatching {
            Difficulty.valueOf(prefs.getString("difficulty", Difficulty.Intermediate.name)!!)
        }.getOrDefault(Difficulty.Intermediate)
        set(value) {
            prefs.edit().putString("difficulty", value.name).apply()
        }

    var kit: Set<String>
        get() = prefs.getStringSet("kit", null)?.toSet() ?: DEFAULT_KIT
        set(value) {
            prefs.edit().putStringSet("kit", value.toMutableSet()).apply()
        }

    val profile: Profile
        get() = Profile(weightKg = weightKg, minutes = minutes, maxDifficulty = difficulty, equipment = kit)

    fun sessions(): List<LoggedSession> = SessionLog.decode(prefs.getString("log", "") ?: "")

    /** One session per day: logging again replaces that day. */
    fun log(session: LoggedSession) {
        val kept = sessions().filter { it.date != session.date } + session
        prefs.edit().putString("log", SessionLog.encode(kept.sortedBy { it.date })).apply()
    }

    companion object {
        val DEFAULT_KIT = setOf("Bodyweight", "Dumbbell", "Chair", "Wall")
    }
}
