package dev.setlist.core

/**
 * Movements the app always has, whatever the shipped library covers.
 *
 * The cardio plans need running and walking, and a library of strength exercises
 * cannot supply them. These four are the only records in the app whose MET does
 * not come from the exercise dataset: they are the published values from the
 * 2011 Compendium of Physical Activities, which is what a MET is measured
 * against in the first place.
 */
object Builtin {

    val all: List<Exercise> = listOf(
        Exercise(
            slug = "builtin-run",
            name = "Run",
            primary = listOf(Muscle.Quadriceps, Muscle.Calves),
            secondary = listOf(Muscle.Glutes, Muscle.Hamstrings, Muscle.Core),
            equipment = listOf(Equipment.Bodyweight),
            patterns = listOf(Pattern.Cardio),
            difficulty = Difficulty.Intermediate,
            met = 8.3, // running at 8 km/h, Compendium 2011 code 12050
            mechanic = Mechanic.Compound,
            force = Force.Other,
            unilateral = false,
            category = Category.Cardio,
            timed = true,
            metSource = MetSource.Compendium,
            sourceCategory = "cardio"
        ),
        Exercise(
            slug = "builtin-jog",
            name = "Jog",
            primary = listOf(Muscle.Quadriceps, Muscle.Calves),
            secondary = listOf(Muscle.Glutes, Muscle.Hamstrings),
            equipment = listOf(Equipment.Bodyweight),
            patterns = listOf(Pattern.Cardio),
            difficulty = Difficulty.Beginner,
            met = 7.0, // jogging at 7 km/h, Compendium 2011 code 12030
            mechanic = Mechanic.Compound,
            force = Force.Other,
            unilateral = false,
            category = Category.Cardio,
            timed = true,
            metSource = MetSource.Compendium,
            sourceCategory = "cardio"
        ),
        Exercise(
            slug = "builtin-walk",
            name = "Brisk Walk",
            primary = listOf(Muscle.Quadriceps, Muscle.Glutes),
            secondary = listOf(Muscle.Calves, Muscle.Hamstrings),
            equipment = listOf(Equipment.Bodyweight),
            patterns = listOf(Pattern.Cardio),
            difficulty = Difficulty.Beginner,
            met = 3.5, // walking at 5 km/h on level ground, Compendium 2011 code 17190
            mechanic = Mechanic.Compound,
            force = Force.Other,
            unilateral = false,
            category = Category.Cardio,
            timed = true,
            metSource = MetSource.Compendium,
            sourceCategory = "cardio"
        ),
        Exercise(
            slug = "builtin-jump-rope",
            name = "Jump Rope",
            primary = listOf(Muscle.Calves),
            secondary = listOf(Muscle.Quadriceps, Muscle.Shoulders, Muscle.Forearms),
            equipment = listOf(Equipment.Other),
            patterns = listOf(Pattern.Cardio, Pattern.Plyometric),
            difficulty = Difficulty.Intermediate,
            met = 11.8, // rope skipping, moderate pace, Compendium 2011 code 15551
            mechanic = Mechanic.Compound,
            force = Force.Other,
            unilateral = false,
            category = Category.Cardio,
            timed = true,
            metSource = MetSource.Compendium,
            sourceCategory = "cardio"
        )
    )

    val bySlug: Map<String, Exercise> = all.associateBy { it.slug }

    /** The library as the app uses it: the shipped records plus the built-in movements. */
    fun merge(library: List<Exercise>): List<Exercise> {
        val shipped = library.map { it.slug }.toSet()
        return library + all.filter { it.slug !in shipped }
    }
}
