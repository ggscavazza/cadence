package dev.setlist.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.max

@Serializable
data class LoggedBlock(
    val slug: String,
    val name: String,
    val primary: List<Muscle>,
    val secondary: List<Muscle> = emptyList(),
    val sets: Int,
    val workSeconds: Int,
    val restSeconds: Int = 0,
    val kcal: Double = 0.0
)

@Serializable
data class LoggedSession(
    val date: String,
    val blocks: List<LoggedBlock>
) {
    val day: LocalDate get() = LocalDate.parse(date)
    val kcal: Double get() = blocks.sumOf { it.kcal }
    val workSeconds: Int get() = blocks.sumOf { it.workSeconds }

    companion object {
        fun of(day: LocalDate, blocks: List<LoggedBlock>) = LoggedSession(day.toString(), blocks)
    }
}

enum class BalanceStatus { Short, OnTrack, High }

/**
 * Weekly training volume per muscle.
 *
 * A muscle counts its working sets when it is the primary mover and half of them
 * when it assists, so a push-up adds to chest and a little to triceps. The bands
 * are ordinary training-volume guidance, not numbers from the dataset.
 */
object Balance {
    val targets: Map<Muscle, IntRange> = mapOf(
        Muscle.Chest to 10..20,
        Muscle.Back to 10..20,
        Muscle.Quadriceps to 10..20,
        Muscle.Glutes to 10..20,
        Muscle.Hamstrings to 8..16,
        Muscle.Shoulders to 8..18,
        Muscle.Core to 6..16,
        Muscle.Biceps to 6..14,
        Muscle.Triceps to 6..14,
        Muscle.Calves to 6..14,
        Muscle.Trapezius to 6..14,
        Muscle.Adductors to 4..12,
        Muscle.LowerBack to 4..12,
        Muscle.Forearms to 3..10,
        Muscle.Tibialis to 3..10,
        Muscle.Neck to 3..8
    )

    fun weekStart(day: LocalDate): LocalDate = day.with(DayOfWeek.MONDAY)

    fun credits(block: LoggedBlock): Map<Muscle, Double> {
        val out = mutableMapOf<Muscle, Double>()
        block.primary.forEach { out[it] = (out[it] ?: 0.0) + block.sets }
        block.secondary.filter { it !in block.primary }
            .forEach { out[it] = (out[it] ?: 0.0) + block.sets * 0.5 }
        return out
    }

    /** Sets per muscle inside the week that contains [weekOf]. */
    fun weekly(sessions: List<LoggedSession>, weekOf: LocalDate): Map<Muscle, Double> {
        val start = weekStart(weekOf)
        val end = start.plusDays(7)
        val totals = mutableMapOf<Muscle, Double>()
        sessions
            .filter { !it.day.isBefore(start) && it.day.isBefore(end) }
            .flatMap { it.blocks }
            .forEach { block ->
                credits(block).forEach { (muscle, sets) ->
                    totals[muscle] = (totals[muscle] ?: 0.0) + sets
                }
            }
        return totals
    }

    /** How far each muscle still is from the bottom of its band. */
    fun deficits(weekly: Map<Muscle, Double>): Map<Muscle, Double> = Muscle.entries.associateWith { muscle ->
        val floor = targets.getValue(muscle).first
        max(0.0, floor - (weekly[muscle] ?: 0.0))
    }

    fun status(muscle: Muscle, sets: Double): BalanceStatus {
        val band = targets.getValue(muscle)
        return when {
            sets < band.first -> BalanceStatus.Short
            sets > band.last -> BalanceStatus.High
            else -> BalanceStatus.OnTrack
        }
    }

    /** Muscles worth leading today's session with, biggest gap first. */
    fun shortlist(weekly: Map<Muscle, Double>, limit: Int = 3): List<Pair<Muscle, Double>> =
        deficits(weekly)
            .filterValues { it > 0.0 }
            .entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key to it.value }
}

object SessionLog {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(sessions: List<LoggedSession>): String =
        json.encodeToString(ListSerializer(LoggedSession.serializer()), sessions)

    fun decode(text: String): List<LoggedSession> =
        if (text.isBlank()) emptyList()
        else runCatching { json.decodeFromString<List<LoggedSession>>(text) }.getOrDefault(emptyList())

    fun from(session: Session, weightKg: Double): LoggedSession = LoggedSession.of(
        session.day,
        session.blocks.map { block ->
            LoggedBlock(
                slug = block.exercise.slug,
                name = block.exercise.name,
                primary = block.exercise.primary,
                secondary = block.exercise.secondary,
                sets = block.sets,
                workSeconds = block.workSeconds,
                restSeconds = block.clockSeconds - block.workSeconds,
                kcal = Energy.kcal(
                    block.exercise.met,
                    weightKg,
                    block.workSeconds,
                    block.clockSeconds - block.workSeconds
                )
            )
        }
    )
}
