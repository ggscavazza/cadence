package dev.cadence.core

/**
 * The programs the app ships with.
 *
 * Five plans, each a real week-by-week prescription rather than a list of
 * exercises: a beginner calisthenics progression, a push/pull/legs split, a
 * three-day full body, a couch-to-5k running plan and a ten-minute mobility
 * routine. Weeks are generated from one day set plus a progression rule, except
 * the running plan, whose weeks differ by design.
 *
 * Every slot names its preferred exercises and falls back to criteria, so the
 * plans survive a library rebuild. [ProgramTest] checks that every slot resolves
 * to a real exercise at the program's own kit and level.
 */
object Programs {

    private fun day(label: String, vararg slots: Slot) = ProgramDay(label, slots.toList())

    private fun s(
        role: String,
        names: List<String> = emptyList(),
        patterns: List<Pattern> = emptyList(),
        muscles: List<Muscle> = emptyList(),
        sets: Int = 3,
        reps: Int = 0,
        seconds: Int = 0,
        rest: Int = 60,
        step: Int = 0,
        cap: Int = 0,
        timed: Boolean = seconds > 0,
        equipment: List<String> = emptyList(),
        repeatable: Boolean = false
    ) = Slot(
        role = role,
        names = names,
        patterns = patterns,
        muscles = muscles,
        equipment = equipment,
        timed = timed,
        sets = sets,
        reps = reps,
        seconds = seconds,
        restSeconds = rest,
        step = step,
        cap = cap,
        repeatable = repeatable
    )

    // ---------------------------------------------------------------- calisthenics

    private val firstPullUpDays = listOf(
        day(
            "Push and core",
            s(
                "Main push", names = listOf("Pushups", "Push-Up", "Incline Push-Up"),
                patterns = listOf(Pattern.Push), muscles = listOf(Muscle.Chest),
                sets = 3, reps = 5, rest = 90, step = 1, cap = 12
            ),
            s(
                "Pull prep", names = listOf("Scapular Pull-Up", "Dead Hang", "Hanging"),
                patterns = listOf(Pattern.Pull), muscles = listOf(Muscle.Back),
                sets = 2, reps = 6, rest = 60, step = 1, cap = 12
            ),
            s(
                // No beginner bodyweight push exists with the shoulders as the primary
                // mover, so the beginner overhead progression is the feet-elevated
                // push-up; the pike push-up arrives with the intermediate plans.
                "Push, upper chest", names = listOf("Decline Push-Up", "Push-Ups With Feet Elevated", "Pushups"),
                patterns = listOf(Pattern.Push), muscles = listOf(Muscle.Chest),
                sets = 2, reps = 6, rest = 75, step = 1, cap = 12
            ),
            s(
                "Core", names = listOf("Plank"), patterns = listOf(Pattern.Core),
                muscles = listOf(Muscle.Core), sets = 3, seconds = 20, rest = 45, step = 5, cap = 60
            )
        ),
        day(
            "Legs and hinge",
            s(
                "Squat", names = listOf("Bodyweight Squat", "Squat"),
                patterns = listOf(Pattern.Squat), muscles = listOf(Muscle.Quadriceps),
                sets = 3, reps = 10, rest = 60, step = 2, cap = 25
            ),
            s(
                "Hinge", names = listOf("Glute Bridge", "Hip Thrust", "Bridge"),
                patterns = listOf(Pattern.Hinge), muscles = listOf(Muscle.Glutes),
                sets = 3, reps = 10, rest = 60, step = 2, cap = 25
            ),
            s(
                "Single leg", names = listOf("Reverse Lunge", "Walking Lunge", "Lunge"),
                patterns = listOf(Pattern.Lunge), muscles = listOf(Muscle.Quadriceps),
                sets = 2, reps = 8, rest = 60, step = 1, cap = 15
            ),
            s(
                // The library has no bodyweight calf strength movement: every bodyweight
                // calf record is a stretch or a mobility drill. Calves get their work from
                // the squats and lunges here rather than from a fake calf raise.
                "Core, anti-rotation", names = listOf("Dead Bug", "Bird Dog", "Plank"),
                patterns = listOf(Pattern.Core), muscles = listOf(Muscle.Core),
                sets = 2, reps = 10, rest = 45, step = 1, cap = 20
            )
        ),
        day(
            "Pull and skill",
            s(
                "Main pull", names = listOf("Inverted Row", "Bodyweight Row", "Australian Pull-Up", "Doorway Row"),
                patterns = listOf(Pattern.Pull), muscles = listOf(Muscle.Back),
                sets = 3, reps = 4, rest = 90, step = 1, cap = 12
            ),
            s(
                "Push volume", names = listOf("Pushups", "Push-Up"),
                patterns = listOf(Pattern.Push), muscles = listOf(Muscle.Chest),
                sets = 3, reps = 6, rest = 75, step = 1, cap = 15
            ),
            s(
                "Hinge, one leg", names = listOf("Single Leg Glute Bridge", "Split Squat", "Bulgarian Split Squat"),
                patterns = listOf(Pattern.Lunge, Pattern.Hinge), muscles = listOf(Muscle.Glutes),
                sets = 2, reps = 8, rest = 60, step = 1, cap = 15
            ),
            s(
                "Core, anti-extension", names = listOf("Dead Bug", "Hollow Body Hold", "Plank"),
                patterns = listOf(Pattern.Core), muscles = listOf(Muscle.Core),
                sets = 3, seconds = 20, rest = 45, step = 5, cap = 60
            )
        )
    )

    val firstPullUp = Program(
        id = "first-pull-up",
        name = "First Pull-Up",
        subtitle = "8 weeks · 3 days · calisthenics",
        description = "A beginner bodyweight progression that ends with a pull-up. " +
            "Push, pull and legs each week, one rep more than last week, and a lighter " +
            "fourth week so the joints keep up with the muscles.",
        level = Difficulty.Beginner,
        focus = Category.Calisthenics,
        equipment = listOf(Equipment.Bodyweight),
        weeks = ProgramBuild.linear(firstPullUpDays, weeks = 8, deloadEvery = 4),
        progression = "One rep a week on the main lifts and five seconds a week on the holds. " +
            "Week 4 is lighter: one set fewer, the reps of the week before."
    )

    // ---------------------------------------------------------------- push pull legs

    private val pplDays = listOf(
        day(
            "Push A",
            s("Chest", listOf("Pushups", "Push-Up", "Dumbbell Bench Press"), listOf(Pattern.Push), listOf(Muscle.Chest), sets = 4, reps = 8, rest = 90, step = 1, cap = 15),
            s("Shoulders", listOf("Pike Push-Up", "Dumbbell Shoulder Press", "Overhead Press"), listOf(Pattern.Push), listOf(Muscle.Shoulders), sets = 3, reps = 8, rest = 75, step = 1, cap = 12),
            s("Triceps", listOf("Bench Dips", "Triceps Dip", "Diamond Push-Up"), listOf(Pattern.Push), listOf(Muscle.Triceps), sets = 3, reps = 10, rest = 60, step = 1, cap = 15),
            s("Chest accessory", listOf("Wide Push-Up", "Dumbbell Fly"), listOf(Pattern.Push), listOf(Muscle.Chest), sets = 2, reps = 12, rest = 60, step = 2, cap = 20),
            s("Core", listOf("Plank"), listOf(Pattern.Core), listOf(Muscle.Core), sets = 3, seconds = 30, rest = 45, step = 5, cap = 90)
        ),
        day(
            "Pull A",
            s("Back", listOf("Inverted Row", "Pullups", "Pull-Up"), listOf(Pattern.Pull), listOf(Muscle.Back), sets = 4, reps = 6, rest = 90, step = 1, cap = 12),
            s("Back, width", listOf("Chin-Up", "Lat Pulldown"), listOf(Pattern.Pull), listOf(Muscle.Back), sets = 3, reps = 6, rest = 90, step = 1, cap = 12),
            s("Biceps", listOf("Dumbbell Bicep Curl", "Bicep Curl", "Chin-Up"), listOf(Pattern.Pull), listOf(Muscle.Biceps), sets = 3, reps = 10, rest = 60, step = 1, cap = 15),
            s("Rear shoulders", listOf("Face Pull", "Reverse Fly"), listOf(Pattern.Pull), listOf(Muscle.Shoulders), sets = 2, reps = 12, rest = 60, step = 2, cap = 20),
            s("Biceps, volume", listOf("Hammer Curl", "Dumbbell Bicep Curl", "Chin-Up"), listOf(Pattern.Pull), listOf(Muscle.Biceps), sets = 2, reps = 12, rest = 60, step = 2, cap = 20)
        ),
        day(
            "Legs A",
            s("Squat", listOf("Bodyweight Squat", "Barbell Squat", "Goblet Squat"), listOf(Pattern.Squat), listOf(Muscle.Quadriceps), sets = 4, reps = 10, rest = 90, step = 2, cap = 20),
            s("Hinge", listOf("Glute Bridge", "Romanian Deadlift", "Hip Thrust"), listOf(Pattern.Hinge), listOf(Muscle.Glutes, Muscle.Hamstrings), sets = 3, reps = 10, rest = 90, step = 2, cap = 20),
            s("Single leg", listOf("Reverse Lunge", "Split Squat"), listOf(Pattern.Lunge), listOf(Muscle.Quadriceps), sets = 3, reps = 8, rest = 75, step = 1, cap = 15),
            s("Calves", listOf("Standing Calf Raises"), listOf(Pattern.Isolation), listOf(Muscle.Calves), sets = 3, reps = 15, rest = 45, step = 2, cap = 30),
            s("Core", listOf("Hanging Knee Raise", "Leg Raise", "Dead Bug"), listOf(Pattern.Core), listOf(Muscle.Core), sets = 3, reps = 12, rest = 45, step = 1, cap = 20)
        ),
        day(
            "Push B",
            s("Shoulders", listOf("Pike Push-Up", "Dumbbell Shoulder Press"), listOf(Pattern.Push), listOf(Muscle.Shoulders), sets = 4, reps = 6, rest = 90, step = 1, cap = 12),
            s("Chest", listOf("Decline Push-Up", "Dumbbell Bench Press", "Pushups"), listOf(Pattern.Push), listOf(Muscle.Chest), sets = 3, reps = 10, rest = 75, step = 1, cap = 18),
            s("Triceps", listOf("Bench Dips", "Triceps Extension"), listOf(Pattern.Push), listOf(Muscle.Triceps), sets = 3, reps = 12, rest = 60, step = 2, cap = 20),
            s("Side delts", listOf("Lateral Raise", "Dumbbell Lateral Raise"), listOf(Pattern.Isolation), listOf(Muscle.Shoulders), sets = 2, reps = 15, rest = 45, step = 2, cap = 25),
            s("Core", listOf("Side Plank"), listOf(Pattern.Core), listOf(Muscle.Core), sets = 2, seconds = 30, rest = 45, step = 5, cap = 90)
        ),
        day(
            "Pull B",
            s("Back, thickness", listOf("Inverted Row", "Barbell Row", "Dumbbell Row"), listOf(Pattern.Pull), listOf(Muscle.Back), sets = 4, reps = 8, rest = 90, step = 1, cap = 15),
            s("Back, width", listOf("Chin-Up", "Pullups"), listOf(Pattern.Pull), listOf(Muscle.Back), sets = 3, reps = 5, rest = 90, step = 1, cap = 12),
            s("Biceps", listOf("Dumbbell Bicep Curl", "Hammer Curl"), listOf(Pattern.Pull), listOf(Muscle.Biceps), sets = 3, reps = 12, rest = 60, step = 2, cap = 18),
            s("Traps", listOf("Shrug", "Dumbbell Shrug"), listOf(Pattern.Pull), listOf(Muscle.Trapezius), sets = 2, reps = 12, rest = 60, step = 2, cap = 20),
            s("Back, one arm", listOf("One Arm Lat Pulldown", "Dumbbell Row", "Inverted Row"), listOf(Pattern.Pull), listOf(Muscle.Back), sets = 2, reps = 10, rest = 60, step = 2, cap = 20)
        ),
        day(
            "Legs B",
            s("Hinge, heavy", listOf("Glute Bridge", "Romanian Deadlift", "Deadlift"), listOf(Pattern.Hinge), listOf(Muscle.Hamstrings, Muscle.Glutes), sets = 4, reps = 8, rest = 90, step = 2, cap = 18),
            s("Squat volume", listOf("Bodyweight Squat", "Goblet Squat"), listOf(Pattern.Squat), listOf(Muscle.Quadriceps), sets = 3, reps = 15, rest = 75, step = 2, cap = 25),
            s("Lunge", listOf("Walking Lunge", "Reverse Lunge"), listOf(Pattern.Lunge), listOf(Muscle.Glutes), sets = 3, reps = 10, rest = 75, step = 2, cap = 20),
            s("Hamstrings", listOf("Leg Curl", "Nordic Hamstring Curl"), listOf(Pattern.Isolation), listOf(Muscle.Hamstrings), sets = 3, reps = 10, rest = 60, step = 1, cap = 15),
            s("Calves", listOf("Standing Calf Raises", "Seated Calf Raise"), listOf(Pattern.Isolation), listOf(Muscle.Calves), sets = 4, reps = 15, rest = 45, step = 2, cap = 30)
        )
    )

    val pushPullLegs = Program(
        id = "push-pull-legs",
        name = "Push / Pull / Legs",
        subtitle = "8 weeks · 6 days · strength",
        description = "Two pushes, two pulls and two leg days a week, the second of each " +
            "pair shifting the emphasis: heavy and short, then lighter and longer. " +
            "Bodyweight only until you add dumbbells, and it takes them where you have them.",
        level = Difficulty.Intermediate,
        focus = Category.Strength,
        equipment = listOf(Equipment.Bodyweight, Equipment.Dumbbell, Equipment.Barbell, Equipment.Cable, Equipment.Machine),
        weeks = ProgramBuild.linear(pplDays, weeks = 8, deloadEvery = 5),
        progression = "One rep a week on the main lift of each day, two on the accessories. " +
            "Week 5 is lighter: one set fewer, the reps of the week before."
    )

    // ---------------------------------------------------------------- full body

    private val fullBodyDays = listOf(
        day(
            "Day A",
            s("Squat", listOf("Bodyweight Squat", "Goblet Squat"), listOf(Pattern.Squat), listOf(Muscle.Quadriceps), sets = 3, reps = 12, rest = 75, step = 2, cap = 25),
            s("Hinge", listOf("Glute Bridge", "Hip Thrust"), listOf(Pattern.Hinge), listOf(Muscle.Glutes), sets = 3, reps = 12, rest = 75, step = 2, cap = 25),
            s("Push", listOf("Pushups", "Incline Push-Up"), listOf(Pattern.Push), listOf(Muscle.Chest), sets = 3, reps = 8, rest = 75, step = 1, cap = 18),
            s("Pull", listOf("Inverted Row", "Doorway Row"), listOf(Pattern.Pull), listOf(Muscle.Back), sets = 3, reps = 8, rest = 75, step = 1, cap = 18),
            s("Core", listOf("Plank"), listOf(Pattern.Core), listOf(Muscle.Core), sets = 3, seconds = 30, rest = 45, step = 5, cap = 90)
        ),
        day(
            "Day B",
            s("Lunge", listOf("Reverse Lunge", "Walking Lunge"), listOf(Pattern.Lunge), listOf(Muscle.Quadriceps), sets = 3, reps = 10, rest = 75, step = 1, cap = 20),
            s("Hinge, one leg", listOf("Single Leg Glute Bridge", "Single Leg Deadlift"), listOf(Pattern.Hinge), listOf(Muscle.Hamstrings), sets = 3, reps = 10, rest = 75, step = 1, cap = 20),
            s("Push, vertical", listOf("Pike Push-Up", "Dumbbell Shoulder Press"), listOf(Pattern.Push), listOf(Muscle.Shoulders), sets = 3, reps = 8, rest = 75, step = 1, cap = 15),
            s("Pull, horizontal", listOf("Inverted Row", "Doorway Row"), listOf(Pattern.Pull), listOf(Muscle.Back), sets = 3, reps = 10, rest = 75, step = 1, cap = 20),
            s("Core, rotation", listOf("Russian Twist", "Side Plank"), listOf(Pattern.Core), listOf(Muscle.Core), sets = 3, reps = 16, rest = 45, step = 2, cap = 30)
        ),
        day(
            "Day C",
            s("Squat, tempo", listOf("Bodyweight Squat", "Wall Sit"), listOf(Pattern.Squat), listOf(Muscle.Quadriceps), sets = 3, reps = 15, rest = 75, step = 2, cap = 30),
            s("Glutes", listOf("Hip Thrust", "Glute Bridge"), listOf(Pattern.Hinge), listOf(Muscle.Glutes), sets = 3, reps = 15, rest = 60, step = 2, cap = 30),
            s("Push, wide", listOf("Wide Push-Up", "Pushups"), listOf(Pattern.Push), listOf(Muscle.Chest), sets = 3, reps = 10, rest = 75, step = 2, cap = 20),
            s("Pull, vertical", listOf("Chin-Up", "Pullups", "Inverted Row"), listOf(Pattern.Pull), listOf(Muscle.Back), sets = 3, reps = 5, rest = 90, step = 1, cap = 12),
            s("Calves and core", listOf("Standing Calf Raises"), listOf(Pattern.Isolation), listOf(Muscle.Calves), sets = 3, reps = 20, rest = 45, step = 2, cap = 30)
        )
    )

    val fullBodyThreeDay = Program(
        id = "full-body-three",
        name = "Full Body, Three Days",
        subtitle = "8 weeks · 3 days · beginner",
        description = "Three whole-body days a week, each one a squat, a hinge, a push, a " +
            "pull and a core movement. The least complicated way to get stronger, and the " +
            "easiest to keep when the week gets busy.",
        level = Difficulty.Beginner,
        focus = Category.Strength,
        equipment = listOf(Equipment.Bodyweight, Equipment.Dumbbell),
        weeks = ProgramBuild.linear(fullBodyDays, weeks = 8, deloadEvery = 4),
        progression = "Two reps a week on the legs, one on the push and pull. " +
            "Week 4 is lighter: one set fewer, the reps of the week before."
    )

    // ---------------------------------------------------------------- couch to 5k

    /** One running interval: a block of walking or running for a number of seconds. */
    private fun interval(name: String, seconds: Int) = s(
        role = name,
        names = listOf(name),
        patterns = listOf(Pattern.Cardio),
        muscles = listOf(Muscle.Quadriceps),
        sets = 1,
        seconds = seconds,
        rest = 0,
        timed = true,
        // A running day is the same two movements alternating, so they repeat by design.
        repeatable = true
    )

    private fun runDay(label: String, vararg work: Pair<String, Int>): ProgramDay {
        val slots = mutableListOf(interval("Brisk Walk", 300))
        work.forEach { (name, seconds) -> slots += interval(name, seconds) }
        slots += interval("Brisk Walk", 300)
        return ProgramDay(label, slots)
    }

    private fun rounds(count: Int, runSeconds: Int, walkSeconds: Int): List<Pair<String, Int>> =
        (1..count).flatMap { listOf("Run" to runSeconds, "Brisk Walk" to walkSeconds) }

    val couchTo5k = Program(
        id = "couch-to-5k",
        name = "Couch to 5K",
        subtitle = "9 weeks · 3 days · running",
        description = "Nine weeks from walking to thirty minutes of running, three days a week. " +
            "Every session opens and closes with a five-minute walk, and the running gets longer " +
            "while the walking gets shorter until there is no walking left.",
        level = Difficulty.Beginner,
        focus = Category.Cardio,
        equipment = listOf(Equipment.Bodyweight),
        weeks = ProgramBuild.explicit(
            listOf(
                listOf(
                    runDay("Week 1, day 1", *rounds(8, 60, 90).toTypedArray()),
                    runDay("Week 1, day 2", *rounds(8, 60, 90).toTypedArray()),
                    runDay("Week 1, day 3", *rounds(8, 60, 90).toTypedArray())
                ),
                listOf(
                    runDay("Week 2, day 1", *rounds(6, 90, 120).toTypedArray()),
                    runDay("Week 2, day 2", *rounds(6, 90, 120).toTypedArray()),
                    runDay("Week 2, day 3", *rounds(6, 90, 120).toTypedArray())
                ),
                listOf(
                    runDay(
                        "Week 3, day 1",
                        *listOf(
                            "Run" to 90, "Brisk Walk" to 90, "Run" to 180, "Brisk Walk" to 180,
                            "Run" to 90, "Brisk Walk" to 90, "Run" to 180
                        ).toTypedArray()
                    ),
                    runDay(
                        "Week 3, day 2",
                        *listOf(
                            "Run" to 90, "Brisk Walk" to 90, "Run" to 180, "Brisk Walk" to 180,
                            "Run" to 90, "Brisk Walk" to 90, "Run" to 180
                        ).toTypedArray()
                    ),
                    runDay(
                        "Week 3, day 3",
                        *listOf(
                            "Run" to 90, "Brisk Walk" to 90, "Run" to 180, "Brisk Walk" to 180,
                            "Run" to 90, "Brisk Walk" to 90, "Run" to 180
                        ).toTypedArray()
                    )
                ),
                listOf(
                    runDay(
                        "Week 4, day 1",
                        "Run" to 180, "Brisk Walk" to 90, "Run" to 300, "Brisk Walk" to 150,
                        "Run" to 180, "Brisk Walk" to 90, "Run" to 300
                    ),
                    runDay(
                        "Week 4, day 2",
                        "Run" to 180, "Brisk Walk" to 90, "Run" to 300, "Brisk Walk" to 150,
                        "Run" to 180, "Brisk Walk" to 90, "Run" to 300
                    ),
                    runDay(
                        "Week 4, day 3",
                        "Run" to 180, "Brisk Walk" to 90, "Run" to 300, "Brisk Walk" to 150,
                        "Run" to 180, "Brisk Walk" to 90, "Run" to 300
                    )
                ),
                listOf(
                    runDay("Week 5, day 1", *rounds(3, 300, 180).toTypedArray()),
                    runDay("Week 5, day 2", "Run" to 480, "Brisk Walk" to 300, "Run" to 480),
                    runDay("Week 5, day 3", "Run" to 1200)
                ),
                listOf(
                    runDay("Week 6, day 1", "Run" to 300, "Brisk Walk" to 120, "Run" to 480, "Brisk Walk" to 180, "Run" to 300),
                    runDay("Week 6, day 2", "Run" to 600, "Brisk Walk" to 180, "Run" to 600),
                    runDay("Week 6, day 3", "Run" to 1320)
                ),
                listOf(
                    runDay("Week 7, day 1", "Run" to 1500),
                    runDay("Week 7, day 2", "Run" to 1500),
                    runDay("Week 7, day 3", "Run" to 1500)
                ),
                listOf(
                    runDay("Week 8, day 1", "Run" to 1680),
                    runDay("Week 8, day 2", "Run" to 1680),
                    runDay("Week 8, day 3", "Run" to 1680)
                ),
                listOf(
                    runDay("Week 9, day 1", "Run" to 1800),
                    runDay("Week 9, day 2", "Run" to 1800),
                    runDay("Week 9, day 3", "Run" to 1800)
                )
            )
        ),
        progression = "The running intervals get longer and the walking intervals get shorter " +
            "every week. Week 5 day 3 is the first twenty-minute run; week 9 is thirty."
    )

    // ---------------------------------------------------------------- mobility

    private val mobilityDays = listOf(
        day(
            "Hips and ankles",
            s("Hip flexor", listOf("Kneeling Hip Flexor", "All Fours Quad Stretch"), listOf(Pattern.Stretch), listOf(Muscle.Quadriceps), sets = 2, seconds = 45, rest = 15, step = 5, cap = 60),
            s("Glutes", listOf("One Knee To Chest", "Lying Glute", "Knee Across The Body"), listOf(Pattern.Stretch, Pattern.Mobility), listOf(Muscle.Glutes), sets = 2, seconds = 45, rest = 15, step = 5, cap = 60),
            s("Ankles", listOf("Ankle Circles", "Knee Circles"), listOf(Pattern.Mobility), listOf(Muscle.Calves), sets = 2, seconds = 30, rest = 15, step = 5, cap = 60),
            s("Hamstrings", listOf("Seated Floor Hamstring Stretch", "Leg-Up Hamstring Stretch", "Runner's Stretch"), listOf(Pattern.Stretch), listOf(Muscle.Hamstrings), sets = 2, seconds = 45, rest = 15, step = 5, cap = 60),
            s("Adductors", listOf("Adductor/Groin", "Side Lying Groin Stretch"), listOf(Pattern.Stretch), listOf(Muscle.Adductors), sets = 2, seconds = 45, rest = 15, step = 5, cap = 60)
        ),
        day(
            "Shoulders and upper back",
            s("Chest opener", listOf("Dynamic Chest Stretch", "Elbows Back"), listOf(Pattern.Stretch), listOf(Muscle.Chest), sets = 2, seconds = 45, rest = 15, step = 5, cap = 60),
            s("Thoracic", listOf("Middle Back Stretch", "Upper Back Stretch", "Cat Stretch"), listOf(Pattern.Stretch, Pattern.Mobility), listOf(Muscle.Back), sets = 2, seconds = 45, rest = 15, step = 5, cap = 60),
            s("Shoulders", listOf("Shoulder Circles", "Arm Circles", "Elbow Circles"), listOf(Pattern.Mobility), listOf(Muscle.Shoulders), sets = 2, seconds = 30, rest = 15, step = 5, cap = 60),
            s("Neck", listOf("Chin To Chest Stretch", "Side Neck Stretch"), listOf(Pattern.Stretch), listOf(Muscle.Neck), sets = 2, seconds = 30, rest = 15, step = 5, cap = 60),
            s("Wrists", listOf("Wrist Circles", "Kneeling Forearm Stretch"), listOf(Pattern.Mobility, Pattern.Stretch), listOf(Muscle.Forearms), sets = 2, seconds = 30, rest = 15, step = 5, cap = 60)
        ),
        day(
            "Spine and hips",
            s("Rotation", listOf("Seated Spinal Twist", "Reverse Lunge with Torso Rotation"), listOf(Pattern.Stretch, Pattern.Mobility, Pattern.Rotation), listOf(Muscle.Core, Muscle.LowerBack), sets = 2, seconds = 45, rest = 15, step = 5, cap = 60),
            s("Glutes", listOf("Lying Crossover", "Knee Across The Body", "One Knee To Chest"), listOf(Pattern.Stretch, Pattern.Mobility), listOf(Muscle.Glutes), sets = 2, seconds = 45, rest = 15, step = 5, cap = 60),
            s("Lower back", listOf("Cat Stretch", "Child's Pose", "Hug Knees To Chest"), listOf(Pattern.Stretch), listOf(Muscle.LowerBack), sets = 2, seconds = 45, rest = 15, step = 5, cap = 60),
            s("Hip flexor", listOf("Kneeling Hip Flexor", "On Your Side Quad Stretch"), listOf(Pattern.Stretch), listOf(Muscle.Quadriceps), sets = 2, seconds = 45, rest = 15, step = 5, cap = 60),
            s("Calves", listOf("Standing Soleus And Achilles Stretch", "Calf Stretch Elbows Against Wall"), listOf(Pattern.Stretch), listOf(Muscle.Calves), sets = 2, seconds = 45, rest = 15, step = 5, cap = 60)
        )
    )

    val mobilityTen = Program(
        id = "mobility-ten",
        name = "Mobility, Ten Minutes",
        subtitle = "4 weeks · 5 days · mobility",
        description = "Ten minutes of holds, three different days, for the hips, the shoulders " +
            "and the spine. Made for the end of a desk day or the morning after a hard session.",
        level = Difficulty.Beginner,
        focus = Category.Mobility,
        equipment = listOf(Equipment.Bodyweight),
        weeks = ProgramBuild.linear(mobilityDays, weeks = 4),
        progression = "Five seconds a week on every hold, up to a minute. " +
            "When a hold reaches a minute, add the second set instead."
    )

    val all: List<Program> = listOf(
        firstPullUp,
        fullBodyThreeDay,
        pushPullLegs,
        couchTo5k,
        mobilityTen
    )

    fun byId(id: String): Program? = all.firstOrNull { it.id == id }
}
