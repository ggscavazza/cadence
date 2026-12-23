package dev.setlist.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The shape of one record in the bundled catalogue, matching MoveKit's own keys. */
@Serializable
private data class ExerciseRecord(
    val slug: String,
    val name: String,
    val primaryMuscles: List<Muscle>,
    val secondaryMuscles: List<Muscle> = emptyList(),
    val equipment: List<String> = emptyList(),
    val movementPattern: List<Pattern> = emptyList(),
    val difficulty: Difficulty,
    val met: Double,
    val mechanic: Mechanic? = null,
    val forceType: Force = Force.Other,
    val isUnilateral: Boolean = false
)

object Catalog {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): List<Exercise> =
        json.decodeFromString<List<ExerciseRecord>>(text).map { record ->
            Exercise(
                slug = record.slug,
                name = record.name,
                primary = record.primaryMuscles,
                secondary = record.secondaryMuscles,
                equipment = record.equipment,
                patterns = record.movementPattern,
                difficulty = record.difficulty,
                met = record.met,
                mechanic = record.mechanic,
                force = record.forceType,
                unilateral = record.isUnilateral
            )
        }

    /** The catalogue that ships inside the app. */
    fun bundled(): List<Exercise> {
        val stream = Catalog::class.java.getResourceAsStream("/catalog.json")
            ?: error("catalog.json is missing from resources")
        return stream.bufferedReader().use { parse(it.readText()) }
    }
}
