package dev.cadence.core

import java.io.File
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The day is the product, so its rules are tested rather than eyeballed: the
 * anchors, the three-prompt cap, the heat branch, the training conflicts and the
 * minimal day.
 */
class DayTest {

    private val library = Protocols.parse(File("../protocols/protocols.json").readText())

    private val officeDay = DayInputs(
        wake = LocalTime.of(7, 0),
        bed = LocalTime.of(23, 0),
        sunset = LocalTime.of(17, 45),
        now = LocalTime.of(9, 0)
    )

    private fun slot(day: Day, id: String) = day.slots.firstOrNull { it.protocolId == id }

    @Test
    fun `the day hangs off the two anchors`() {
        val early = DayPlanner.assemble(library, officeDay)
        val late = DayPlanner.assemble(library, officeDay.copy(wake = LocalTime.of(8, 30), bed = LocalTime.of(0, 30)))

        val earlyLight = slot(early, "light.morning")!!
        val lateLight = slot(late, "light.morning")!!
        assertEquals(LocalTime.of(7, 5), earlyLight.start)
        assertEquals(LocalTime.of(8, 35), lateLight.start)

        // The cut-off is ten hours before bed, whichever bed that is.
        assertEquals(LocalTime.of(13, 0), slot(early, "caffeine.cutoff")!!.start)
        assertEquals(LocalTime.of(14, 30), slot(late, "caffeine.cutoff")!!.start)
    }

    @Test
    fun `the evening is built backwards from bed`() {
        val day = DayPlanner.assemble(library, officeDay)
        assertEquals(LocalTime.of(20, 0), slot(day, "food.window")!!.start)
        assertEquals(LocalTime.of(22, 0), slot(day, "sleep.winddown")!!.start)
        assertEquals(LocalTime.of(21, 0), slot(day, "light.evening-dim")!!.start)
        assertEquals(LocalTime.of(22, 30), slot(day, "sleep.environment")!!.start)
    }

    @Test
    fun `the afternoon light stops before sunset`() {
        val day = DayPlanner.assemble(library, officeDay)
        val afternoon = slot(day, "light.afternoon")!!
        assertTrue(
            !afternoon.end.isAfter(LocalTime.of(17, 0)),
            "afternoon light ran to ${afternoon.end} against a 17:45 sunset"
        )
    }

    @Test
    fun `heat drops the afternoon light and keeps the morning`() {
        val day = DayPlanner.assemble(library, officeDay.copy(heat = true))
        assertTrue(slot(day, "light.afternoon") == null, "afternoon light survived a hot day")
        assertTrue(slot(day, "light.morning") != null, "the morning light is the one that stays")
        assertTrue(day.sentence.contains("hot"), "the sentence should say it is hot: ${day.sentence}")
    }

    @Test
    fun `at most three prompts, and none after lights down`() {
        val day = DayPlanner.assemble(library, officeDay)
        assertTrue(day.prompts.size <= 3, "the app may not prompt more than three times: ${day.prompts.map { it.title }}")
        val lightsDown = slot(day, "light.evening-dim")!!.start
        day.prompts.forEach { prompt ->
            assertTrue(
                prompt.start.isBefore(lightsDown) || prompt.protocolId == "light.evening-dim",
                "${prompt.title} at ${prompt.start} is after lights down"
            )
        }
        assertEquals(3, day.prompts.size, "expected the morning, one current slot and the evening")
    }

    @Test
    fun `a morning workout absorbs the movement slot`() {
        val training = TrainingWindow(LocalTime.of(7, 30), LocalTime.of(8, 15))
        val day = DayPlanner.assemble(library, officeDay.copy(training = training))
        assertTrue(slot(day, "move.morning") == null, "movement was scheduled on top of a morning session")
        assertTrue(slot(day, "train.timing") != null)
    }

    @Test
    fun `cold never follows a session within four hours`() {
        val training = TrainingWindow(LocalTime.of(9, 0), LocalTime.of(10, 0))
        val day = DayPlanner.assemble(library, officeDay.copy(training = training))
        val cold = slot(day, "cold.exposure")
        if (cold != null) {
            val gap = cold.start.toSecondOfDay() - training.end.toSecondOfDay()
            assertTrue(gap >= 4 * 3600 || cold.start.isBefore(training.start), "cold sat $gap seconds after training")
        }
    }

    @Test
    fun `a short night keeps the morning and moves the session`() {
        val training = TrainingWindow(LocalTime.of(7, 30), LocalTime.of(8, 15))
        val day = DayPlanner.assemble(library, officeDay.copy(training = training, shortNight = true))
        assertEquals(LocalTime.of(7, 5), slot(day, "light.morning")!!.start, "the morning moved")
        val moved = slot(day, "train.timing")!!
        assertTrue(moved.start.isAfter(LocalTime.of(11, 0)), "the session stayed at ${moved.start}")
    }

    @Test
    fun `late training is not put inside three hours of bed`() {
        val training = TrainingWindow(LocalTime.of(21, 30), LocalTime.of(22, 30))
        val day = DayPlanner.assemble(library, officeDay.copy(training = training, lateTraining = true))
        val placed = slot(day, "train.timing")!!
        assertTrue(
            placed.start.isBefore(LocalTime.of(20, 0)),
            "a hard session landed at ${placed.start} with a 23:00 bed"
        )
    }

    @Test
    fun `three missed anchors collapse the day without mentioning them`() {
        val day = DayPlanner.assemble(library, officeDay.copy(missedAnchors = 3))
        assertTrue(day.minimal)
        assertEquals(
            listOf("light.morning", "caffeine.cutoff", "light.evening-dim"),
            day.slots.map { it.protocolId }
        )
        assertTrue(!day.sentence.contains("miss"), "the sentence mentions the misses: ${day.sentence}")
    }

    @Test
    fun `at three in the afternoon a missed morning does not hold the card`() {
        val afternoon = officeDay.copy(now = LocalTime.of(15, 0), done = emptySet())
        val day = DayPlanner.assemble(library, afternoon)
        val open = day.current
        assertTrue(open != null, "nothing is open at 15:00")
        assertTrue(
            open!!.protocolId != "light.morning",
            "the open slot at 15:00 is the morning light, which was missed hours ago"
        )
        assertTrue(!open.start.isBefore(LocalTime.of(13, 0)), "the open slot is at ${open.start}")
        assertTrue(day.slots.none { it.protocolId == "light.morning" && it.prompted })
    }

    @Test
    fun `a morning still inside its window is the open slot`() {
        val morning = officeDay.copy(now = LocalTime.of(7, 30), done = emptySet())
        val day = DayPlanner.assemble(library, morning)
        assertEquals("light.morning", day.current?.protocolId)
    }

    @Test
    fun `slots that overlap in time collide, not only slots that share a start`() {
        val day = DayPlanner.assemble(library, officeDay)
        val ordered = day.slots.sortedBy { it.start }
        ordered.zipWithNext().forEach { (a, b) ->
            assertTrue(
                !b.start.isBefore(a.end),
                "${a.title} (${a.start}-${a.end}) overlaps ${b.title} (${b.start}-${b.end})"
            )
        }
    }

    @Test
    fun `a done slot is marked done and the day moves on`() {
        val day = DayPlanner.assemble(library, officeDay.copy(done = setOf("light.morning")))
        assertTrue(slot(day, "light.morning")!!.done)
        assertTrue(day.current?.protocolId != "light.morning")
    }

    @Test
    fun `nothing the library calls reference-only ever reaches the day`() {
        val day = DayPlanner.assemble(library, officeDay)
        val referenceOnly = library.protocols.filter { it.isReferenceOnly }.map { it.id }.toSet()
        day.slots.forEach { slot ->
            assertTrue(slot.protocolId !in referenceOnly, "${slot.protocolId} is reference-only and was scheduled")
        }
    }

    @Test
    fun `the fourteen-morning count is words, never a percentage`() {
        val words = DayPlanner.morningsInWords(11)
        assertEquals("eleven of the last 14 mornings had the morning anchor", words)
        assertTrue(!words.contains("%"))
    }
    @Test
    fun `the day changes when the clock moves`() {
        val morning = DayPlanner.assemble(library, officeDay.copy(now = LocalTime.of(9, 0), done = emptySet()))
        val afternoon = DayPlanner.assemble(library, officeDay.copy(now = LocalTime.of(15, 0), done = emptySet()))
        val morningOpen = morning.current
        val afternoonOpen = afternoon.current
        assertTrue(morningOpen != null && afternoonOpen != null, "nothing is open at one of the two times")
        assertTrue(
            morningOpen!!.protocolId != afternoonOpen!!.protocolId ||
                morningOpen.start != afternoonOpen.start,
            "the open card is the same at 09:00 and 15:00: ${morningOpen.protocolId} at ${morningOpen.start}"
        )
        assertTrue(
            afternoonOpen.start.isAfter(morningOpen.start),
            "the open card at 15:00 starts before the one at 09:00"
        )
        val morningPrompts = morning.prompts.map { it.protocolId }
        val afternoonPrompts = afternoon.prompts.map { it.protocolId }
        assertTrue(
            morningPrompts != afternoonPrompts,
            "the day is identical at 09:00 and 15:00, so nothing moves with the clock: $morningPrompts"
        )
    }

    /** The app's own two passes, so a fixture cannot hand the planner the answer. */
    private fun asTheAppBuildsIt(now: LocalTime, done: Set<String> = emptySet()): Day {
        val inputs = officeDay.copy(now = now, done = done, missedAnchors = 0)
        val provisional = DayPlanner.assemble(library, inputs)
        return DayPlanner.assemble(
            library,
            inputs.copy(missedAnchors = DayPlanner.missedAnchors(provisional, now))
        )
    }

    @Test
    fun `an afternoon with nothing ticked is not the short version`() {
        for (hour in 6..23) {
            val day = asTheAppBuildsIt(LocalTime.of(hour, 0))
            assertTrue(
                !day.minimal,
                "the day collapsed to the short version at ${hour}:00 with nothing ticked, " +
                    "so the session and the block disappear for someone who has not opened the app"
            )
        }
    }

    @Test
    fun `the boundaries nobody can tick are not counted as misses`() {
        val atThree = asTheAppBuildsIt(LocalTime.of(15, 0))
        assertEquals(
            1,
            DayPlanner.missedAnchors(atThree, LocalTime.of(15, 0)),
            "only the morning light can be missed by three in the afternoon; the wake marker and " +
                "the caffeine cut-off are boundaries, not tasks"
        )
        val atLateEvening = asTheAppBuildsIt(LocalTime.of(23, 0))
        assertEquals(
            2,
            DayPlanner.missedAnchors(atLateEvening, LocalTime.of(23, 0)),
            "the two lights are the only anchors a person can tick"
        )
    }

}
