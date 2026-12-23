package dev.setlist.core

import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * One line of a program day: what the slot is for, what it should preferably be
 * filled with, and what it falls back to when the library has no such name.
 *
 * Programs reference exercises by name preferences plus a criteria fallback
 * rather than by id, so a library rebuild that renames or drops an exercise
 * leaves the plan standing instead of breaking it.
 */
@Serializable
data class Slot(
    val role: String,
    /** Exercise names to prefer, best first. Matched loosely, case and punctuation ignored. */
    val names: List<String> = emptyList(),
    /** Fallback: any of these movement patterns. */
    val patterns: List<Pattern> = emptyList(),
    /** Fallback: any of these muscles, as the primary mover. */
    val muscles: List<Muscle> = emptyList(),
    /** Fallback: any of these equipment strings. Empty means any. */
    val equipment: List<String> = emptyList(),
    val timed: Boolean = false,
    val sets: Int = 3,
    val reps: Int = 0,
    val seconds: Int = 0,
    val restSeconds: Int = 60,
    /** Reps or seconds added per week. */
    val step: Int = 0,
    /** Ceiling for reps or seconds. 0 means no ceiling. */
    val cap: Int = 0,
    /** True when the same exercise may appear more than once in one day, as intervals do. */
    val repeatable: Boolean = false
) {
    /** The prescription for a given week of the program. */
    fun setsIn(week: Int): Int = sets

    fun repsIn(week: Int): Int = if (reps <= 0) 0 else grow(reps, week)

    fun secondsIn(week: Int): Int = if (seconds <= 0) 0 else grow(seconds, week)

    private fun grow(base: Int, week: Int): Int {
        val raw = base + step * (week - 1).coerceAtLeast(0)
        return if (cap > 0) min(cap, raw) else raw
    }
}

@Serializable
data class ProgramDay(val label: String, val slots: List<Slot>) {
    val roleSummary: String get() = slots.map { it.role }.distinct().joinToString(" · ")
}

@Serializable
data class ProgramWeek(val number: Int, val label: String = "", val days: List<ProgramDay>)

@Serializable
data class Program(
    val id: String,
    val name: String,
    val subtitle: String,
    val description: String,
    val level: Difficulty,
    val focus: Category,
    val equipment: List<String> = listOf(Equipment.Bodyweight),
    val weeks: List<ProgramWeek>,
    /** How the weeks get harder, in the program's own words. */
    val progression: String,
    /** True when the week's days differ from each other by design (intervals, for instance). */
    val dayVariation: Boolean = true
) {
    val weekCount: Int get() = weeks.size

    val daysPerWeek: Int get() = weeks.firstOrNull()?.days?.size ?: 0

    fun week(number: Int): ProgramWeek = weeks[(number - 1).coerceIn(0, weeks.lastIndex)]

    /** Total sessions in the program, which is what adherence is measured against. */
    val sessionCount: Int get() = weeks.sumOf { it.days.size }
}

/** What a program day resolves to, and anything the resolver had to leave out. */
data class ResolvedDay(
    val session: Session,
    val unresolved: List<Slot>
)

object ProgramResolver {

    /** The library as this program's level and the person's kit allow. */
    fun pool(program: Program, library: List<Exercise>, profile: Profile): List<Exercise> =
        library.filter { ex ->
            profile.maxDifficulty.allows(ex.difficulty) &&
                ex.difficulty.ordinal <= program.level.ordinal &&
                profile.equipment.containsAll(ex.equipment)
        }

    /**
     * Turn one day of a program into a session.
     *
     * [week] is 1-based. Slots that cannot be filled from the library are
     * reported in [ResolvedDay.unresolved] rather than quietly dropped, so the
     * UI can say what is missing.
     */
    fun resolve(
        program: Program,
        week: Int,
        dayIndex: Int,
        library: List<Exercise>,
        profile: Profile,
        day: LocalDate
    ): ResolvedDay {
        val programWeek = program.week(week)
        val programDay = programWeek.days.getOrNull(dayIndex % programWeek.days.size.coerceAtLeast(1))
            ?: return ResolvedDay(Session(day, emptyList(), 0, 0, 0.0), emptyList())
        val pool = pool(program, library, profile)
        val used = mutableSetOf<String>()
        val blocks = mutableListOf<PlannedBlock>()
        val missing = mutableListOf<Slot>()

        programDay.slots.forEach { slot ->
            val exercise = pick(slot, pool, used)
            if (exercise == null) {
                missing += slot
                return@forEach
            }
            used += exercise.slug
            blocks += PlannedBlock(
                exercise = exercise,
                sets = slot.setsIn(week),
                reps = slot.repsIn(week),
                restSeconds = slot.restSeconds,
                seconds = slot.secondsIn(week),
                role = slot.role
            )
        }

        val work = blocks.sumOf { it.workSeconds }
        val clock = blocks.sumOf { it.clockSeconds }
        val kcal = blocks.sumOf {
            Energy.kcal(it.exercise.met, profile.weightKg, it.workSeconds, it.clockSeconds - it.workSeconds)
        }
        return ResolvedDay(
            session = Session(
                day = day,
                blocks = blocks,
                workSeconds = work,
                clockSeconds = clock,
                kcal = kcal,
                source = SessionSource.Program,
                title = "${program.name} · ${programDay.label}",
                programId = program.id,
                week = week
            ),
            unresolved = missing
        )
    }

    /** Name preferences first, then the slot's criteria. Deterministic. */
    fun pick(slot: Slot, pool: List<Exercise>, used: Set<String>): Exercise? {
        val open = if (slot.repeatable) pool else pool.filter { it.slug !in used }
        if (open.isEmpty()) return null

        slot.names.forEach { wanted ->
            val key = normalize(wanted)
            open.firstOrNull { normalize(it.name) == key }?.let { return it }
        }
        slot.names.forEach { wanted ->
            open.firstOrNull { containsPhrase(it.name, wanted) }?.let { return it }
        }

        val byCriteria = open.filter { ex ->
            val patternHit = slot.patterns.isEmpty() || ex.patterns.any { it in slot.patterns }
            val muscleHit = slot.muscles.isEmpty() || ex.primary.any { it in slot.muscles }
            val timedHit = !slot.timed || ex.timed || slot.seconds > 0 && ex.timed
            val equipmentHit = slot.equipment.isEmpty() || ex.equipment.any { it in slot.equipment }
            patternHit && muscleHit && timedHit && equipmentHit
        }
        if (byCriteria.isEmpty()) return null

        // Prefer the exercise whose own muscles best match the slot, then the simpler one.
        return byCriteria.maxWithOrNull(
            compareBy<Exercise> { ex -> slot.muscles.count { it in ex.primary } }
                .thenBy { ex -> if (ex.category == Category.Calisthenics) 1 else 0 }
                .thenByDescending { it.difficulty.ordinal }
                .thenByDescending { it.name }
        )
    }

    private fun normalize(text: String): String =
        text.lowercase().filter { it.isLetterOrDigit() }

    /** True when [phrase] appears in [name] as whole words, not as a fragment of one. */
    private fun containsPhrase(name: String, phrase: String): Boolean {
        val nameTokens = name.lowercase().split(' ', '-', '/', ',').filter { it.isNotBlank() }
        val phraseTokens = phrase.lowercase().split(' ', '-', '/', ',').filter { it.isNotBlank() }
        if (phraseTokens.isEmpty() || phraseTokens.size > nameTokens.size) return false
        return (0..nameTokens.size - phraseTokens.size).any { start ->
            phraseTokens.indices.all { offset -> nameTokens[start + offset] == phraseTokens[offset] }
        }
    }
}

/** Weeks of a program, built from one day set plus a progression rule. */
internal object ProgramBuild {

    /**
     * Repeat [days] for [weeks] weeks, adding [step] reps per week and taking a
     * lighter week every [deloadEvery] weeks. The deload is a real one: one set
     * fewer per exercise and the reps of the week before, not a rest week.
     */
    fun linear(
        days: List<ProgramDay>,
        weeks: Int,
        deloadEvery: Int = 0
    ): List<ProgramWeek> = (1..weeks).map { week ->
        val deload = deloadEvery > 0 && week % deloadEvery == 0 && week != weeks
        ProgramWeek(
            number = week,
            label = if (deload) "Deload" else "",
            days = days.map { day ->
                day.copy(slots = day.slots.map { slot ->
                    if (!deload) slot
                    else slot.copy(
                        // The deload keeps the reps of the week before and adds none,
                        // so the week after it resumes from where week three left off.
                        reps = if (slot.reps > 0) slot.reps + slot.step * (week - 2) else slot.reps,
                        seconds = if (slot.seconds > 0) slot.seconds + slot.step * (week - 2) else slot.seconds,
                        sets = (slot.sets - 1).coerceAtLeast(1),
                        step = 0
                    )
                })
            }
        )
    }

    /** Explicit weeks, for a program whose weeks are not a straight line. */
    fun explicit(weeks: List<List<ProgramDay>>): List<ProgramWeek> = weeks.mapIndexed { index, days ->
        ProgramWeek(number = index + 1, days = days)
    }

    fun slot(
        role: String,
        names: List<String> = emptyList(),
        patterns: List<Pattern> = emptyList(),
        muscles: List<Muscle> = emptyList(),
        equipment: List<String> = emptyList(),
        timed: Boolean = false,
        sets: Int = 3,
        reps: Int = 0,
        seconds: Int = 0,
        restSeconds: Int = 60,
        step: Int = 0,
        cap: Int = 0
    ) = Slot(role, names, patterns, muscles, equipment, timed, sets, reps, seconds, restSeconds, step, cap)

    /** Minutes a resolved day is expected to take, for the program card. */
    fun estimate(day: ProgramDay): Int {
        val seconds = day.slots.sumOf { slot ->
            val work = if (slot.seconds > 0) slot.sets * slot.seconds else slot.sets * slot.reps * 3
            work + (slot.sets - 1) * slot.restSeconds
        }
        return (seconds / 60.0).roundToInt()
    }
}
