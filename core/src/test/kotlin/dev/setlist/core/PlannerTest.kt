package dev.setlist.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlannerTest {

    private val catalog: List<Exercise> = Catalog.bundled()
    private val day = LocalDate.of(2026, 12, 23)

    private val homeProfile = Profile(weightKg = 72.0, minutes = 20, equipment = setOf("Bodyweight"))
    private val kitProfile = Profile(
        weightKg = 72.0,
        minutes = 25,
        maxDifficulty = Difficulty.Intermediate,
        equipment = setOf("Bodyweight", "Dumbbell", "Chair", "Wall")
    )

    @Test
    fun `catalogue loads with usable values`() {
        assertTrue(catalog.size >= 300, "expected the full portable-kit catalogue, got ${catalog.size}")
        assertTrue(catalog.all { it.met > 0.0 })
        assertTrue(catalog.all { it.primary.isNotEmpty() })
        assertEquals(catalog.size, catalog.map { it.slug }.distinct().size)
    }

    @Test
    fun `every pick is something the profile can do`() {
        val session = Planner.plan(catalog, homeProfile, day)
        assertTrue(session.blocks.isNotEmpty())
        session.blocks.forEach { block ->
            assertTrue(
                homeProfile.equipment.containsAll(block.exercise.equipment),
                "${block.exercise.name} needs ${block.exercise.equipment}"
            )
            assertTrue(homeProfile.maxDifficulty.allows(block.exercise.difficulty))
        }
    }

    @Test
    fun `a beginner ceiling never plans advanced work`() {
        val beginner = Profile(maxDifficulty = Difficulty.Beginner)
        val session = Planner.plan(catalog, beginner, day)
        assertTrue(session.blocks.all { it.exercise.difficulty == Difficulty.Beginner })
    }

    @Test
    fun `session length lands near the requested time`() {
        listOf(12, 20, 30).forEach { minutes ->
            val profile = kitProfile.copy(minutes = minutes)
            val session = Planner.plan(catalog, profile, day)
            val target = minutes * 60
            assertTrue(
                session.clockSeconds >= target * 0.55 && session.clockSeconds <= target * 1.3,
                "$minutes min asked, ${session.clockSeconds / 60.0} min planned"
            )
        }
    }

    @Test
    fun `the same day always plans the same session`() {
        val first = Planner.plan(catalog, kitProfile, day)
        val second = Planner.plan(catalog, kitProfile, day)
        assertContentEquals(first.blocks.map { it.exercise.slug }, second.blocks.map { it.exercise.slug })
        assertContentEquals(first.blocks.map { it.reps }, second.blocks.map { it.reps })
    }

    @Test
    fun `different days plan different sessions`() {
        val week = (0L..6L).map { Planner.plan(catalog, kitProfile, day.plusDays(it)) }
        val distinct = week.map { session -> session.blocks.map { it.exercise.slug } }.distinct().size
        assertTrue(distinct >= 5, "expected variety across a week, got $distinct distinct sessions")
    }

    @Test
    fun `the week's gaps lead the session`() {
        val gap = Muscle.entries.associateWith { muscle ->
            if (muscle == Muscle.Back) 20.0 else 0.0
        }
        val session = Planner.plan(catalog, kitProfile, day, shortOn = gap)
        assertTrue(
            session.blocks.any { Muscle.Back in it.exercise.primary },
            "no back work planned while back was the biggest gap: ${session.blocks.map { it.exercise.name }}"
        )
    }

    @Test
    fun `no exercise is planned twice in one session`() {
        val session = Planner.plan(catalog, kitProfile, day)
        assertEquals(session.blocks.size, session.blocks.map { it.exercise.slug }.distinct().size)
    }

    @Test
    fun `recent work is pushed down the list`() {
        val first = Planner.plan(catalog, kitProfile, day)
        val recent = first.blocks.map { it.exercise.slug }.toSet()
        val next = Planner.plan(catalog, kitProfile, day, recent = recent)
        val repeated = next.blocks.count { it.exercise.slug in recent }
        assertTrue(repeated <= 1, "the same exercises came back $repeated times")
    }

    @Test
    fun `energy follows the met formula`() {
        // 6 MET at 70 kg for 10 minutes of work.
        val expected = 6.0 * 3.5 * 70.0 / 200.0 * 10.0
        assertEquals(expected, Energy.kcal(6.0, 70.0, 600), 1e-9)
        assertEquals(0.0, Energy.kcal(6.0, 70.0, 0), 1e-9)
        assertTrue(Energy.kcal(8.0, 70.0, 600) > Energy.kcal(4.0, 70.0, 600))
    }

    @Test
    fun `session energy is the sum of its blocks`() {
        val session = Planner.plan(catalog, kitProfile, day)
        val summed = session.blocks.sumOf {
            Energy.kcal(it.exercise.met, kitProfile.weightKg, it.workSeconds)
        }
        assertEquals(summed, session.kcal, 1e-9)
        assertTrue(session.kcal > 0.0)
        assertTrue(session.workSeconds > 0)
        assertTrue(session.minutes > 0)
    }

    @Test
    fun `an impossible profile plans nothing instead of inventing work`() {
        val nothing = Profile(equipment = setOf("Sled"))
        assertTrue(Planner.plan(catalog, nothing, day).isEmpty)
    }
}
