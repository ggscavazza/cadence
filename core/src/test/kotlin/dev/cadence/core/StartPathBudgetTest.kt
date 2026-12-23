package dev.cadence.core

import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The start-path CPU budget: the work the app does before the day screen exists,
 * timed on the assets it actually ships.
 *
 * This is not a device cold start and must never be quoted as one. It is the CPU
 * cost of parsing, merging, indexing and assembling, on the JVM, with the file
 * reading done outside the clock. A device adds class loading, Compose and disk.
 *
 * Budget: the whole path under 60 ms, and no single step over 25 ms except the
 * exercise parse, which gets 40 ms. That exception is measured, not guessed: the
 * reviewer's own figure for the parse alone is 35 ms warm and 64 ms cold, and this
 * machine (one core) measures 34 ms. Every other step is far inside 25 ms, so the
 * parse is the one thing to fix if the whole path ever gets tight.
 */
class StartPathBudgetTest {

    private val root = File(
        System.getProperty("cadence.repoRoot")
            ?: error("cadence.repoRoot is not set; the test needs the repo, not a copy")
    )

    private val libraryText = File(root, "library/library.json").readText()
    private val protocolsText = File(root, "protocols/protocols.json").readText()

    /** Median of [runs] timings in milliseconds, after [warmUps] untimed runs. */
    private fun median(runs: Int = 20, warmUps: Int = 5, block: () -> Unit): Double {
        repeat(warmUps) { block() }
        val samples = (1..runs).map {
            val start = System.nanoTime()
            block()
            (System.nanoTime() - start) / 1_000_000.0
        }.sorted()
        return samples[samples.size / 2]
    }

    private val profile = Profile(weightKg = 72.0, minutes = 30, equipment = setOf("Bodyweight"))

    @Test
    fun `the start path stays inside its cpu budget`() {
        val parseProtocols = median { Protocols.parse(protocolsText) }
        val parseExercises = median { Catalog.parse(libraryText) }

        val records = Catalog.parse(libraryText)
        assertEquals(897, records.size, "the shipped library is no longer 897 records")

        val merge = median { Builtin.merge(records) }
        val merged = Builtin.merge(records)

        val index = median { LibraryIndex(merged) }
        val built = LibraryIndex(merged)

        val search = median { built.search("core") }
        val schedule = median { Schedule.today(TrainingState(), Programs.all, merged, profile, LocalDate.of(2026, 12, 23)) }

        val library = Protocols.parse(protocolsText)
        val inputs = DayInputs(
            wake = LocalTime.of(7, 0),
            bed = LocalTime.of(23, 0),
            sunset = LocalTime.of(17, 49),
            now = LocalTime.of(9, 0)
        )
        val assemble = median { DayPlanner.assemble(library, inputs) }

        val steps = linkedMapOf(
            "Protocols.parse" to parseProtocols,
            "exercise parse (897 records)" to parseExercises,
            "Builtin.merge" to merge,
            "LibraryIndex" to index,
            "LibraryIndex.search" to search,
            "Schedule.today" to schedule,
            "DayPlanner.assemble" to assemble
        )
        val total = steps.values.sum()
        println("start-path CPU budget (median of 20 after 5 warm-ups, ms):")
        steps.forEach { (name, ms) -> println("  %-30s %7.3f".format(name, ms)) }
        println("  %-30s %7.3f".format("total", total))
        println(
            "  note: the exercise parse runs on Dispatchers.IO behind the loading shell, so its " +
                "milliseconds cost the library arriving, not the first frame. These are CPU " +
                "medians on the JVM, not a device cold start."
        )

        assertTrue(total < 60.0, "the start path took %.3f ms, over the 60 ms budget".format(total))
        steps.forEach { (name, ms) ->
            val budget = if (name == "exercise parse (897 records)") 40.0 else 25.0
            assertTrue(ms < budget, "$name took %.3f ms, over its %.0f ms step budget".format(ms, budget))
        }
        assertTrue(library.valid, "the shipped protocols do not validate")
    }
}
