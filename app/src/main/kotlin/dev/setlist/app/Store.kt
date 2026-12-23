package dev.setlist.app

import android.content.Context
import dev.setlist.core.ActiveProgram
import dev.setlist.core.CustomPlan
import dev.setlist.core.CustomPlans
import dev.setlist.core.Difficulty
import dev.setlist.core.Equipment
import dev.setlist.core.LoggedSession
import dev.setlist.core.Profile
import dev.setlist.core.SessionLog
import dev.setlist.core.TrainingState

/**
 * Everything the app keeps on the phone: the profile, the log, the program he is
 * running and the plans he built. No account, no server, nothing leaves the device.
 */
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

    // ---------------------------------------------------------------- the log

    fun sessions(): List<LoggedSession> = SessionLog.decode(prefs.getString("log", "") ?: "")

    /** One session per day: logging again replaces that day. */
    fun log(session: LoggedSession) {
        val kept = sessions().filter { it.date != session.date } + session
        prefs.edit().putString("log", SessionLog.encode(kept.sortedBy { it.date })).apply()
    }

    // ---------------------------------------------------------------- programs and plans

    var active: ActiveProgram?
        get() = prefs.getString("active", null)?.let { raw ->
            runCatching {
                val parts = raw.split("|")
                ActiveProgram(
                    programId = parts[0],
                    startedOn = parts[1],
                    weekdays = parts[2].split(",").filter { it.isNotBlank() }.map { it.toInt() },
                    sessionsDone = parts.getOrNull(3)?.toIntOrNull() ?: 0
                )
            }.getOrNull()
        }
        set(value) {
            prefs.edit().putString(
                "active",
                value?.let { "${it.programId}|${it.startedOn}|${it.weekdays.joinToString(",")}|${it.sessionsDone}" }
            ).apply()
        }

    fun startProgram(programId: String, startedOn: String, weekdays: List<Int>) {
        active = ActiveProgram(programId = programId, startedOn = startedOn, weekdays = weekdays, sessionsDone = 0)
    }

    fun leaveProgram() {
        active = null
    }

    /** Called when a program session is logged, which moves the program on by a day. */
    fun advanceProgram(programId: String) {
        val current = active ?: return
        if (current.programId != programId) return
        active = current.copy(sessionsDone = current.sessionsDone + 1)
    }

    var savedPlans: List<CustomPlan>
        get() = CustomPlans.decode(prefs.getString("plans", "") ?: "")
        set(value) {
            prefs.edit().putString("plans", CustomPlans.encode(value)).apply()
        }

    fun plans(): List<CustomPlan> = savedPlans

    var selectedPlanId: String?
        get() = prefs.getString("selectedPlan", null)
        set(value) {
            prefs.edit().putString("selectedPlan", value).apply()
        }

    fun savePlan(plan: CustomPlan) {
        savedPlans = savedPlans.filter { it.id != plan.id } + plan
    }

    fun deletePlan(planId: String) {
        savedPlans = savedPlans.filter { it.id != planId }
        if (selectedPlanId == planId) selectedPlanId = null
    }

    val training: TrainingState
        get() = TrainingState(
            active = active,
            plans = savedPlans,
            selectedPlanId = selectedPlanId,
            sessions = sessions()
        )

    companion object {
        val DEFAULT_KIT = setOf(Equipment.Bodyweight, Equipment.Dumbbell, Equipment.Band, Equipment.Other)

        /** The kit options the setup screen offers, in the order a person thinks of them. */
        val KIT_OPTIONS = listOf(
            Equipment.Dumbbell,
            Equipment.Band,
            Equipment.Kettlebell,
            Equipment.Barbell,
            Equipment.ExerciseBall,
            Equipment.MedicineBall,
            Equipment.EzBar,
            Equipment.Cable,
            Equipment.Machine,
            Equipment.FoamRoll,
            Equipment.Other
        )
    }
}
