package dev.setlist.core

import java.time.LocalDate
import kotlin.math.roundToInt

/** What the app knows about the person training. */
data class Profile(
    val weightKg: Double = 70.0,
    val minutes: Int = 20,
    val maxDifficulty: Difficulty = Difficulty.Intermediate,
    val equipment: Set<String> = setOf("Bodyweight")
)

/** One exercise in a session, with the prescription for today. */
data class PlannedBlock(
    val exercise: Exercise,
    val sets: Int,
    val reps: Int,
    val restSeconds: Int
) {
    val sides: Int get() = if (exercise.unilateral) 2 else 1

    /** Working time only: reps at [tempo], both sides for a unilateral move. */
    val workSeconds: Int get() = (sets * reps * sides * tempo).roundToInt()

    /** Working time plus the rest between sets; the last set needs no rest after it. */
    val clockSeconds: Int get() = workSeconds + (sets - 1) * restSeconds

    /** Seconds of work per rep: a controlled rep, faster for a jump. */
    val tempo: Double
        get() = if (exercise.patterns.any { it == Pattern.Plyometric }) Planner.FAST_TEMPO else Planner.TEMPO
}

data class Session(
    val day: LocalDate,
    val blocks: List<PlannedBlock>,
    val workSeconds: Int,
    val clockSeconds: Int,
    val kcal: Double
) {
    val minutes: Int get() = (clockSeconds + 30) / 60
    val muscles: List<Muscle> get() = blocks.flatMap { it.exercise.primary }.distinct()
    val isEmpty: Boolean get() = blocks.isEmpty()
}

/**
 * Energy from the dataset's MET values.
 *
 * kcal per minute = MET * 3.5 * kg / 200, the standard MET definition. Only
 * working time counts, so a session's number is a floor, not an estimate of the
 * whole hour spent in the room.
 */
object Energy {
    fun kcalPerMinute(met: Double, weightKg: Double): Double = met * 3.5 * weightKg / 200.0

    fun kcal(met: Double, weightKg: Double, workSeconds: Int): Double =
        kcalPerMinute(met, weightKg) * (workSeconds / 60.0)
}

object Planner {
    /** A controlled repetition: down and up, about three seconds. */
    const val TEMPO = 3.0

    /** Plyometric work is quicker than a controlled strength rep. */
    const val FAST_TEMPO = 2.0

    const val REST_SECONDS = 45
    private const val MAX_BLOCKS = 8

    private val skippedPatterns = setOf(Pattern.Mobility, Pattern.Stretch, Pattern.Cardio, Pattern.Carry)

    /** Exercises this profile can actually do today. */
    fun eligible(catalog: List<Exercise>, profile: Profile): List<Exercise> = catalog.filter { ex ->
        profile.maxDifficulty.allows(ex.difficulty) &&
            profile.equipment.containsAll(ex.equipment) &&
            ex.patterns.none { it in skippedPatterns }
    }

    /**
     * Build today's session.
     *
     * [shortOn] is the weekly gap per muscle from [Balance]; the session leans on
     * whatever the week is missing. The result is deterministic for a given day,
     * profile and gap, so the same session comes back all day without storing it.
     */
    fun plan(
        catalog: List<Exercise>,
        profile: Profile,
        day: LocalDate,
        shortOn: Map<Muscle, Double> = emptyMap(),
        recent: Set<String> = emptySet()
    ): Session {
        val pool = eligible(catalog, profile)
        if (pool.isEmpty()) return Session(day, emptyList(), 0, 0, 0.0)

        val targetSeconds = profile.minutes * 60
        val queue = Muscle.entries
            .sortedWith(
                compareByDescending<Muscle> { shortOn[it] ?: 0.0 }
                    .thenBy { rotationKey(day, it.name) }
            )
            .toMutableList()

        val used = mutableSetOf<String>()
        val usedPatterns = mutableSetOf<Pattern>()
        val usedForces = mutableSetOf<Force>()
        val load = mutableMapOf<Muscle, Double>()
        val picks = mutableListOf<PlannedBlock>()
        var clock = 0

        while (queue.isNotEmpty() && picks.size < MAX_BLOCKS && clock < targetSeconds) {
            val muscle = queue.removeAt(0)
            val candidates = pool.filter { it.slug !in used && it.involves(muscle) }
            if (candidates.isEmpty()) continue

            val best = candidates.maxWith(
                compareBy<Exercise> { score(it, muscle, usedPatterns, usedForces, recent) }
                    .thenBy { rotationKey(day, it.slug) }
            )

            val block = prescribe(best)
            picks += block
            used += best.slug
            usedPatterns += best.patterns
            usedForces += best.force
            clock += block.clockSeconds
            load[muscle] = (load[muscle] ?: 0.0) + block.sets

            if ((shortOn[muscle] ?: 0.0) > (load[muscle] ?: 0.0)) queue += muscle
        }

        // A session that overshoots the requested time by more than a quarter is
        // worse than one that lands a little under it.
        while (picks.size > 1 && clock > targetSeconds * 1.25) {
            val dropped = picks.removeAt(picks.lastIndex)
            clock -= dropped.clockSeconds
        }

        val work = picks.sumOf { it.workSeconds }
        val kcal = picks.sumOf { Energy.kcal(it.exercise.met, profile.weightKg, it.workSeconds) }
        return Session(day, picks, work, clock, kcal)
    }

    private fun score(
        ex: Exercise,
        muscle: Muscle,
        patterns: Set<Pattern>,
        forces: Set<Force>,
        recent: Set<String>
    ): Double {
        var s = if (muscle in ex.primary) 3.0 else 1.0
        if (ex.patterns.none { it in patterns }) s += 1.0
        if (ex.force !in forces) s += 0.5
        if (ex.mechanic == Mechanic.Compound) s += 0.5
        if (ex.slug in recent) s -= 2.0
        s -= 0.4 * ex.difficulty.ordinal
        return s
    }

    /**
     * Sets and reps for one exercise. Reps follow the movement pattern, which is a
     * coaching default rather than data from the dataset; the working time that
     * comes out of it is built from MoveKit's own clip length.
     */
    private fun prescribe(ex: Exercise): PlannedBlock {
        val reps = when {
            ex.patterns.any { it == Pattern.Plyometric } -> 6
            ex.patterns.any { it == Pattern.Core } -> 12
            ex.patterns.any { it == Pattern.Pull } -> 8
            ex.mechanic == Mechanic.Isolation -> 12
            else -> 10
        }
        val sets = if (ex.difficulty == Difficulty.Advanced) 2 else 3
        return PlannedBlock(ex, sets, reps, REST_SECONDS)
    }

    /** Stable pseudo-random key: same day and name always give the same number. */
    internal fun rotationKey(day: LocalDate, name: String): Long {
        var h = day.toEpochDay() * 1_000_003L
        for (c in name) h = h * 31 + c.code
        h = h xor (h ushr 33)
        h *= -0xae502812aa7333L
        h = h xor (h ushr 29)
        return h and 0x7fffffffL
    }
}
