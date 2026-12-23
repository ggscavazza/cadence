package dev.setlist.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A muscle group as MoveKit names it. */
@Serializable
enum class Muscle {
    @SerialName("Quadriceps") Quadriceps,
    @SerialName("Glutes") Glutes,
    @SerialName("Shoulders") Shoulders,
    @SerialName("Back") Back,
    @SerialName("Chest") Chest,
    @SerialName("Core") Core,
    @SerialName("Hamstrings") Hamstrings,
    @SerialName("Trapezius") Trapezius,
    @SerialName("Triceps") Triceps,
    @SerialName("Biceps") Biceps,
    @SerialName("Calves") Calves,
    @SerialName("Forearms") Forearms,
    @SerialName("Lower Back") LowerBack,
    @SerialName("Adductors") Adductors,
    @SerialName("Tibialis") Tibialis,
    @SerialName("Neck") Neck;

    val label: String
        get() = if (this == LowerBack) "Lower back" else name
}

@Serializable
enum class Difficulty {
    @SerialName("beginner") Beginner,
    @SerialName("intermediate") Intermediate,
    @SerialName("advanced") Advanced;

    /** True when this ceiling allows the given difficulty. */
    fun allows(other: Difficulty): Boolean = other.ordinal <= ordinal
}

@Serializable
enum class Pattern {
    @SerialName("Push") Push,
    @SerialName("Pull") Pull,
    @SerialName("Squat") Squat,
    @SerialName("Hinge") Hinge,
    @SerialName("Lunge") Lunge,
    @SerialName("Core") Core,
    @SerialName("Isolation") Isolation,
    @SerialName("Mobility") Mobility,
    @SerialName("Stretch") Stretch,
    @SerialName("Cardio") Cardio,
    @SerialName("Plyometric") Plyometric,
    @SerialName("Rotation") Rotation,
    @SerialName("Hip Abduction") HipAbduction,
    @SerialName("Carry") Carry
}

@Serializable
enum class Force {
    @SerialName("push") Push,
    @SerialName("pull") Pull,
    @SerialName("hinge") Hinge,
    @SerialName("other") Other,
    @SerialName("static") Static
}

@Serializable
enum class Mechanic {
    @SerialName("compound") Compound,
    @SerialName("isolation") Isolation
}

/**
 * One exercise from the MoveKit index.
 *
 * Every field here comes from the published dataset; nothing is inferred or
 * filled in locally.
 */
data class Exercise(
    val slug: String,
    val name: String,
    val primary: List<Muscle>,
    val secondary: List<Muscle>,
    val equipment: List<String>,
    val patterns: List<Pattern>,
    val difficulty: Difficulty,
    val met: Double,
    val mechanic: Mechanic?,
    val force: Force,
    val unilateral: Boolean
) {
    val sourceUrl: String get() = "https://movekit.com/exercises/$slug"

    fun involves(muscle: Muscle): Boolean = muscle in primary || muscle in secondary
}
