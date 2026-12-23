package dev.cadence.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The programs are only worth shipping if every slot in them resolves to a real
 * exercise at the program's own kit and level. This runs against the shipped
 * library when it is in the tree, and against the bundled fixture otherwise.
 */
class ProgramTest {

    private val day = LocalDate.of(2026, 12, 21)

    private val library: List<Exercise> = run {
        val file = java.io.File("../library/library.json")
        val shipped = if (file.exists()) Catalog.parse(file.readText()) else emptyList()
        Builtin.merge(if (shipped.isNotEmpty()) shipped else Catalog.bundled())
    }

    private fun profileFor(program: Program) = Profile(
        weightKg = 72.0,
        equipment = (program.equipment + Equipment.Bodyweight).toSet(),
        maxDifficulty = program.level
    )

    @Test
    fun `the library the app ships parses`() {
        assertTrue(library.size > 500, "expected the shipped library, got ${library.size}")
        assertEquals(library.size, library.map { it.slug }.distinct().size, "ids must be unique")
    }

    @Test
    fun `every slot of every program resolves`() {
        Programs.all.forEach { program ->
            val profile = profileFor(program)
            program.weeks.forEach { week ->
                week.days.forEachIndexed { index, programDay ->
                    val resolved = ProgramResolver.resolve(
                        program, week.number, index, library, profile, day
                    )
                    assertTrue(
                        resolved.unresolved.isEmpty(),
                        "${program.name} week ${week.number} ${programDay.label} left " +
                            "${resolved.unresolved.map { it.role }} unfilled"
                    )
                    assertEquals(
                        programDay.slots.size,
                        resolved.session.blocks.size,
                        "${program.name} ${programDay.label} lost blocks"
                    )
                }
            }
        }
    }

    @Test
    fun `a program never plans work above its own level`() {
        Programs.all.forEach { program ->
            val profile = profileFor(program)
            program.weeks.forEach { week ->
                week.days.forEachIndexed { index, _ ->
                    val resolved = ProgramResolver.resolve(program, week.number, index, library, profile, day)
                    resolved.session.blocks.forEach { block ->
                        assertTrue(
                            block.exercise.difficulty.ordinal <= program.level.ordinal,
                            "${program.name} planned ${block.exercise.name} at ${block.exercise.difficulty}"
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `no program day uses the same exercise twice`() {
        Programs.all.forEach { program ->
            val profile = profileFor(program)
            program.weeks.forEach { week ->
                week.days.forEachIndexed { index, programDay ->
                    val resolved = ProgramResolver.resolve(program, week.number, index, library, profile, day)
                    val slugs = resolved.session.blocks.map { it.exercise.slug }
                    // An interval day alternates the same two movements by design, so a
                    // repeat is only wrong when no slot asked for one.
                    val allowed = programDay.slots.count { it.repeatable }
                    assertTrue(
                        slugs.size - slugs.distinct().size <= allowed,
                        "${program.name} ${programDay.label} repeats an exercise it should not"
                    )
                }
            }
        }
    }

    @Test
    fun `reps climb week by week and the deload week is lighter`() {
        val program = Programs.firstPullUp
        val first = program.week(1).days.first().slots.first()
        val second = program.week(2).days.first().slots.first()
        val third = program.week(3).days.first().slots.first()
        val deload = program.week(4).days.first().slots.first()

        assertTrue(second.repsIn(2) > first.repsIn(1), "week 2 did not add a rep")
        assertTrue(third.repsIn(3) > second.repsIn(2), "week 3 did not add a rep")
        assertEquals(third.setsIn(3) - 1, deload.setsIn(4), "the deload week should drop a set")
        assertEquals(third.repsIn(3), deload.repsIn(4), "the deload week keeps the previous reps")
    }

    @Test
    fun `reps stop at the slot's ceiling`() {
        val program = Programs.firstPullUp
        val slot = program.week(1).days.first().slots.first()
        assertTrue(slot.cap > 0)
        assertTrue(slot.repsIn(40) <= slot.cap, "reps ran past the cap: ${slot.repsIn(40)}")
        assertEquals(slot.cap, slot.repsIn(40))
    }

    @Test
    fun `couch to 5k gets longer every week`() {
        val program = Programs.couchTo5k
        val longest = (1..program.weekCount).map { week ->
            program.week(week).days.maxOf { day -> day.slots.filter { it.names.contains("Run") }.maxOf { it.seconds } }
        }
        longest.zipWithNext { previous, next ->
            assertTrue(next > previous, "the longest run did not grow: $previous then $next")
        }
        assertEquals(60, longest.first())
        assertEquals(1800, longest.last(), "the last week should be a thirty minute run")
    }

    @Test
    fun `a running plan has walking and running in it`() {
        val program = Programs.couchTo5k
        val firstDay = program.week(1).days.first()
        val names = firstDay.slots.map { it.names.first() }.toSet()
        assertTrue("Run" in names, "no running in the running plan")
        assertTrue("Brisk Walk" in names, "no warm-up walk")
    }

    @Test
    fun `every program day is a session of a plausible length`() {
        Programs.all.forEach { program ->
            val profile = profileFor(program)
            program.weeks.forEach { week ->
                week.days.forEachIndexed { index, programDay ->
                    val resolved = ProgramResolver.resolve(program, week.number, index, library, profile, day)
                    val minutes = resolved.session.clockSeconds / 60.0
                    assertTrue(
                        minutes >= 4.0 && minutes <= 90.0,
                        "${program.name} ${programDay.label} is $minutes minutes"
                    )
                }
            }
        }
    }

    @Test
    fun `a program with equipment he does not have leaves the slot empty instead of substituting`() {
        val program = Programs.pushPullLegs
        val bodyweightOnly = Profile(equipment = setOf(Equipment.Bodyweight), maxDifficulty = Difficulty.Intermediate)
        val resolved = ProgramResolver.resolve(program, 1, 0, library, bodyweightOnly, day)
        // Bodyweight push work exists, so this still fills; what must never happen is
        // a machine or barbell movement appearing in a bodyweight-only profile.
        resolved.session.blocks.forEach { block ->
            assertTrue(
                bodyweightOnly.equipment.containsAll(block.exercise.equipment),
                "${block.exercise.name} needs ${block.exercise.equipment}"
            )
        }
    }

    @Test
    fun `the five programs cover what he asked for`() {
        val focuses = Programs.all.map { it.focus }.toSet()
        assertTrue(Category.Calisthenics in focuses, "no calisthenics program")
        assertTrue(Category.Cardio in focuses, "no cardio program")
        assertTrue(Category.Strength in focuses, "no strength program")
        assertTrue(Category.Mobility in focuses, "no mobility program")
        assertEquals(5, Programs.all.size)
    }
}
