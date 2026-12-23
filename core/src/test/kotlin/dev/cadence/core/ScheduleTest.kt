package dev.cadence.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScheduleTest {

    private val library = Builtin.merge(Catalog.bundled())
    private val profile = Profile(weightKg = 72.0, minutes = 20, equipment = setOf(Equipment.Bodyweight))

    /** Monday 21 December 2026. */
    private val monday = LocalDate.of(2026, 12, 21)
    private val wednesday = monday.plusDays(2)
    private val thursday = monday.plusDays(3)

    @Test
    fun `with nothing running today is generated`() {
        val session = Schedule.today(TrainingState(), Programs.all, library, profile, monday)
        assertEquals(SessionSource.Generated, session.source)
        assertTrue(session.blocks.isNotEmpty())
    }

    @Test
    fun `an active program decides today when today is one of its days`() {
        val state = TrainingState(
            active = ActiveProgram(
                programId = "first-pull-up",
                startedOn = "2026-12-21",
                weekdays = listOf(0, 2, 4)
            )
        )
        val session = Schedule.today(state, Programs.all, library, profile, monday)
        assertEquals(SessionSource.Program, session.source)
        assertEquals("first-pull-up", session.programId)
        assertEquals(1, session.week)
        assertTrue(session.title.startsWith("First Pull-Up"))
    }

    @Test
    fun `a program day off falls through to the generator`() {
        val state = TrainingState(
            active = ActiveProgram(
                programId = "first-pull-up",
                startedOn = "2026-12-21",
                weekdays = listOf(0, 2, 4)
            )
        )
        val session = Schedule.today(state, Programs.all, library, profile, thursday)
        assertEquals(SessionSource.Generated, session.source)
    }

    @Test
    fun `the program week counts from the week it started`() {
        val active = ActiveProgram(programId = "first-pull-up", startedOn = "2026-12-21")
        assertEquals(1, active.weekOn(monday))
        assertEquals(1, active.weekOn(monday.plusDays(6)))
        assertEquals(2, active.weekOn(monday.plusDays(7)))
        assertEquals(3, active.weekOn(monday.plusDays(14)))
    }

    @Test
    fun `the next program day follows the sessions done`() {
        val program = Programs.firstPullUp
        val first = Schedule.nextDay(ActiveProgram("first-pull-up", "2026-12-21", sessionsDone = 0), program)
        val second = Schedule.nextDay(ActiveProgram("first-pull-up", "2026-12-21", sessionsDone = 1), program)
        val wrapped = Schedule.nextDay(ActiveProgram("first-pull-up", "2026-12-21", sessionsDone = 3), program)
        assertEquals("Push and core", first?.label)
        assertEquals("Legs and hinge", second?.label)
        assertEquals("Push and core", wrapped?.label, "the day list should come round again")
    }

    @Test
    fun `a plan he built beats the generator when it is scheduled today`() {
        val plan = CustomPlans.newPlan("Home plan", weekdays = listOf(0, 2, 4))
        val withDay = CustomPlans.addItem(
            plan, 0,
            CustomItem(slug = "builtin-run", name = "Run", sets = 1, seconds = 600)
        )
        val state = TrainingState(plans = listOf(withDay), selectedPlanId = withDay.id)
        val session = Schedule.today(state, Programs.all, library, profile, monday)
        assertEquals(SessionSource.Custom, session.source)
        assertEquals(1, session.blocks.size)
        assertEquals("builtin-run", session.blocks.first().exercise.slug)
    }

    @Test
    fun `a program beats a custom plan`() {
        val plan = CustomPlans.newPlan("Home plan", weekdays = listOf(0))
        val withDay = CustomPlans.addItem(plan, 0, CustomItem("builtin-run", "Run", 1, seconds = 600))
        val state = TrainingState(
            active = ActiveProgram("first-pull-up", "2026-12-21", weekdays = listOf(0)),
            plans = listOf(withDay),
            selectedPlanId = withDay.id
        )
        val session = Schedule.today(state, Programs.all, library, profile, monday)
        assertEquals(SessionSource.Program, session.source)
    }

    @Test
    fun `a custom plan on a day it does not cover falls through to the generator`() {
        val plan = CustomPlans.newPlan("Home plan", weekdays = listOf(0))
        val state = TrainingState(plans = listOf(plan), selectedPlanId = plan.id)
        val session = Schedule.today(state, Programs.all, library, profile, wednesday)
        assertEquals(SessionSource.Generated, session.source)
    }

    @Test
    fun `the generator still leans on the week's gaps`() {
        val gapDay = monday
        val sessions = listOf(
            LoggedSession.of(gapDay.minusDays(1), listOf(
                LoggedBlock("x", "x", listOf(Muscle.Chest), emptyList(), 12, 300, kcal = 40.0)
            ))
        )
        val session = Schedule.generated(sessions, library, profile, gapDay)
        assertTrue(session.blocks.isNotEmpty())
        assertTrue(
            session.blocks.none { Muscle.Chest in it.exercise.primary },
            "chest was already at volume and still led the session"
        )
    }

    @Test
    fun `default weekdays fit the number of days`() {
        assertEquals(listOf(0, 2, 4), Schedule.defaultWeekdays(3))
        assertEquals(listOf(0, 1, 2, 3, 4, 5), Schedule.defaultWeekdays(6))
        assertTrue(Schedule.defaultWeekdays(5).size == 5)
    }
}
