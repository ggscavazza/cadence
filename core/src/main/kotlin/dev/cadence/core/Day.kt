package dev.cadence.core

import java.time.LocalTime

/** What the day is built from. Nothing here comes from a wearable or a food diary. */
data class DayInputs(
    /** The wake time the app holds for today. */
    val wake: LocalTime = LocalTime.of(7, 0),
    /** Tonight's bedtime target. */
    val bed: LocalTime = LocalTime.of(23, 0),
    /**
     * Sunset where he is, used to clamp the afternoon light. Null when the app has no
     * location fix, in which case the light window falls back to the wake anchor rather
     * than to a sunset the app made up.
     */
    val sunset: LocalTime? = null,
    /** When he last ate, for the post-meal walk. Null means the lunch default. */
    val lastMeal: LocalTime? = null,
    /** The day's heat branch: outdoor slots move or drop. */
    val heat: Boolean = false,
    /** One tap in the morning. */
    val shortNight: Boolean = false,
    /** True once he has said late training costs him sleep. */
    val lateTraining: Boolean = false,
    /** Whether yesterday actually had a hard session, which the sentence names. */
    val yesterdayHard: Boolean = false,
    /** The session the training engine planned, if there is one today. */
    val training: TrainingWindow? = null,
    /** Protocols he has already marked done today. */
    val done: Set<String> = emptySet(),
    /**
     * Slots the app put in front of him today and whose window has closed, which is what
     * decides the minimal day. A slot he was never shown was never missed.
     */
    val missedShown: Int = 0,
    /** Slots the app actually displayed as open while their window was open. */
    val shown: Set<String> = emptySet(),
    /** Where the day is now, for deciding which slot is current. */
    val now: LocalTime = LocalTime.NOON
)

data class TrainingWindow(val start: LocalTime, val end: LocalTime, val hard: Boolean = true)

enum class SlotRole { Anchor, Core, Optional }

data class DaySlot(
    val protocolId: String,
    val title: String,
    /** One line, in the library's own words. */
    val line: String,
    val why: String,
    /** What the button says when it is done. */
    val doneLabel: String,
    val start: LocalTime,
    val end: LocalTime,
    val role: SlotRole,
    /** True for the at most three slots the app actually prompts about. */
    val prompted: Boolean,
    val done: Boolean
) {
    val minutes: Int get() = minutesBetween(start, end)
}

data class Day(
    val slots: List<DaySlot>,
    /** One sentence naming what today is for. */
    val sentence: String,
    /** True when the day collapsed to the three things that still move sleep. */
    val minimal: Boolean,
    /** Where the clock was when this day was assembled. */
    val now: LocalTime = LocalTime.NOON
) {
    val prompts: List<DaySlot> get() = slots.filter { it.prompted }

    /**
     * The one open card. It is the prompted slot whose window contains the clock, and
     * otherwise the next prompted slot ahead. A slot whose window closed an hour ago is
     * not the thing to do now, so it never holds the card.
     */
    val current: DaySlot?
        get() {
            val open = slots.filter { !it.done && it.prompted }
            // A window that closed is not the thing to do now, and neither is anything
            // else once every prompt is behind him: the day is done, and the screen says
            // so instead of opening a card for a slot that shut an hour ago.
            return open.firstOrNull { !now.isBefore(it.start) && !now.isAfter(it.end) }
                ?: open.firstOrNull { it.start.isAfter(now) }
        }

    val upcoming: List<DaySlot> get() = slots.filter { !it.done }
}

private fun minutesBetween(start: LocalTime, end: LocalTime): Int {
    val raw = (end.toSecondOfDay() - start.toSecondOfDay()) / 60
    return if (raw < 0) raw + 24 * 60 else raw
}

/**
 * Assembles today from the protocol library and two anchors.
 *
 * Every offset is from the wake time or the bedtime, never from the clock, so the
 * same template works for a 6am riser and a 9am one. The rules implemented here
 * are the ones in `protocols/DAY-DESIGN.md`, in the order that file gives them.
 */
object DayPlanner {

    /** The three things that still move sleep when a day falls apart. */
    private val minimalIds = listOf("light.morning", "caffeine.cutoff", "light.evening-dim")

    /**
     * Anchors that are boundaries rather than tasks: a wake time, a cut-off, a bedtime
     * rule. Nobody does their wake time, so it cannot be missed, so it must not count
     * toward the collapse. Only anchors a person can act on and tick are counted.
     */
    private val boundaries = setOf("sleep.consistency", "caffeine.cutoff", "sleep.environment", "food.window")

    /**
     * Slots missed today: everything the app actually showed him while its window was
     * open, still unticked, with the window now closed. Boundaries are excluded because
     * nobody can do a cut-off, and optional slots because an offer is not an obligation.
     * The screen and the tests both read this, so neither can hold a different idea of
     * how far behind the day is.
     */
    fun missedShownSlots(day: Day, now: LocalTime, shown: Set<String>): Int = day.slots.count { slot ->
        slot.protocolId !in boundaries &&
            slot.role != SlotRole.Optional &&
            slot.protocolId in shown &&
            !slot.done &&
            !now.isBefore(slot.end)
    }

    fun assemble(library: ProtocolLibrary, inputs: DayInputs): Day {
        if (inputs.missedShown >= 3) return minimalDay(library, inputs)

        val candidates = mutableListOf<DaySlot>()
        fun add(id: String, start: LocalTime, end: LocalTime, role: SlotRole = SlotRole.Core) {
            val protocol = library.byId(id) ?: return
            candidates += slot(protocol, start, end, role, inputs)
        }

        // 1-2. The morning, pinned to the wake time.
        add("sleep.consistency", inputs.wake, inputs.wake, SlotRole.Anchor)
        // Light sits just after the wake marker rather than on top of it: two anchors
        // at the same minute would collide, and the wake time is the marker.
        add(
            "light.morning",
            inputs.wake.plusMinutes(5),
            inputs.wake.plusMinutes(5 + lightMinutes(library, inputs)),
            SlotRole.Anchor
        )

        val training = inputs.training
        val trainingIsFirstThing = training != null &&
            minutesBetween(inputs.wake, training.start) in 0..90
        // A workout that is already first thing satisfies the morning movement slot.
        if (!trainingIsFirstThing) {
            add("move.morning", inputs.wake.plusMinutes(10), inputs.wake.plusMinutes(20))
        }
        add("caffeine.delay", inputs.wake.plusMinutes(90), inputs.wake.plusMinutes(120))

        // 3. The first block, 1 to 4 hours after waking.
        add("focus.block", inputs.wake.plusMinutes(120), inputs.wake.plusMinutes(210))

        // 4. The middle: the cut-off is a marker, the dip is a slot, lunch has a walk.
        add("caffeine.cutoff", bedtime(inputs, -600), bedtime(inputs, -600), SlotRole.Anchor)
        val lunch = inputs.lastMeal ?: LocalTime.of(13, 0)
        add(
            "food.post-meal-walk",
            lunch.plusMinutes(10),
            lunch.plusMinutes(20),
            if (inputs.heat) SlotRole.Optional else SlotRole.Core
        )
        add("rest.nsdr", inputs.wake.plusMinutes(360), inputs.wake.plusMinutes(450))

        // 5. Afternoon light, clamped to before sunset, and dropped in heat.
        if (!inputs.heat) {
            val sunset = inputs.sunset
            val start = inputs.wake.plusMinutes(540)
            val latest = if (sunset != null) sunset.minusMinutes(45) else inputs.wake.plusMinutes(720)
            if (start.isBefore(latest)) add("light.afternoon", start, minOf(inputs.wake.plusMinutes(600), latest))
        }

        // 6. The evening, built backwards from bed.
        add("food.window", bedtime(inputs, -180), bedtime(inputs, -180))
        // The shower is an hour before bed; lights down is two hours before, as the
        // day design's worked example has it.
        add("sleep.winddown", bedtime(inputs, -60), bedtime(inputs, -50))
        add("light.evening-dim", bedtime(inputs, -120), bedtime(inputs, -60), SlotRole.Anchor)
        add("sleep.environment", bedtime(inputs, -30), bedtime(inputs, -30), SlotRole.Anchor)

        // The training session, and the cold-exposure rule around it.
        if (training != null) {
            val start = if (inputs.shortNight && training.hard) {
                // A short night moves the session, never the morning.
                maxOf(training.start, inputs.wake.plusMinutes(300))
            } else if (inputs.lateTraining && training.hard) {
                // A hard session is not placed inside three hours of bed.
                minOf(training.start, bedtime(inputs, -200))
            } else {
                training.start
            }
            val end = start.plusMinutes(minutesBetween(training.start, training.end).toLong())
            add("train.timing", start, end)
        }
        if (!inputs.heat) {
            val coldStart = coldWindow(inputs, training)
            if (coldStart != null) add("cold.exposure", coldStart, coldStart.plusMinutes(3), SlotRole.Optional)
        }

        // 7. Resolve collisions: fixed beats flexible, anchor beats core, earlier beats later.
        // Anchors are placed first and hold their minute. A collision never deletes a core
        // slot: on a sixteen-hour day the dip wants the same minute as the caffeine cut-off,
        // and dropping it there meant the deep-rest slot never appeared on the default
        // 07:00/23:00. Slots that fit go where they wanted; the ones that do not are moved
        // to the next free window of their own length.
        val kept = candidates.filter { it.role == SlotRole.Anchor }.toMutableList()
        val displaced = mutableListOf<DaySlot>()
        candidates
            .filter { it.role != SlotRole.Anchor }
            .sortedBy { it.start }
            .forEach { candidate ->
                if (clashOf(kept, candidate) == null) kept += candidate else displaced += candidate
            }
        displaced.forEach { candidate ->
            moveToFreeWindow(kept, candidate, latest = bedtime(inputs, -60))?.let { kept += it }
        }
        val ordered = kept.sortedBy { it.start }

        // 8. Cap the day at three prompts, and none of them after lights down.
        return cap(ordered, inputs)
    }

    private fun clashOf(kept: List<DaySlot>, candidate: DaySlot): DaySlot? =
        kept.firstOrNull { existing ->
            candidate.start < existing.end && existing.start < candidate.end ||
                existing.start == candidate.start
        }

    /**
     * The first free window at least this slot's length, looking forward from where it
     * wanted to be. Five-minute steps, up to four hours, never before the slot's own
     * start and never past [latest].
     */
    private fun moveToFreeWindow(kept: List<DaySlot>, slot: DaySlot, latest: LocalTime): DaySlot? {
        val length = minutesBetween(slot.start, slot.end).toLong()
        var start = slot.start
        repeat(48) {
            val end = start.plusMinutes(length)
            val blocked = kept.any { existing ->
                start < existing.end && existing.start < end || existing.start == start
            }
            if (!blocked && !end.isAfter(latest) && !start.isBefore(slot.start)) {
                return slot.copy(start = start, end = end)
            }
            start = start.plusMinutes(5)
        }
        return null
    }

    private fun minimalDay(library: ProtocolLibrary, inputs: DayInputs): Day {
        val slots = minimalIds.mapNotNull { id ->
            val protocol = library.byId(id) ?: return@mapNotNull null
            // The cut-off is ten hours before bed; lights down is two hours before it.
            // The window's own bounds are wider than the app's default position.
            val start = when (id) {
                "caffeine.cutoff" -> bedtime(inputs, -600)
                "light.evening-dim" -> bedtime(inputs, -120)
                "sleep.environment" -> bedtime(inputs, -30)
                else -> inputs.wake.plusMinutes(5)
            }
            slot(protocol, start, start.plusMinutes(10), SlotRole.Anchor, inputs)
        }.sortedBy { it.start }
        // One of the three is open, so the short day still says what to do next. At three
        // in the afternoon that is the cut-off or the evening light, never the morning
        // light with a button on it hours after its window closed.
        val ahead = slots.filter { !it.done && !it.end.isBefore(inputs.now) }
        val open = ahead.firstOrNull() ?: slots.lastOrNull { !it.done }
        return Day(
            slots = slots.map { if (it == open) it.copy(prompted = true) else it },
            // Three misses are not mentioned: the screen shows only what is still ahead.
            sentence = "Today is the short version: light, the caffeine cut-off, and an early night.",
            minimal = true,
            now = inputs.now
        )
    }

    private fun cap(slots: List<DaySlot>, inputs: DayInputs): Day {
        val lightsDown = slots.firstOrNull { it.protocolId == "light.evening-dim" }?.start
        val promptable = slots.filter { slot ->
            lightsDown == null || slot.start.isBefore(lightsDown) || slot.protocolId == "light.evening-dim"
        }
        val morning = promptable.firstOrNull { it.protocolId == "light.morning" }
        val evening = promptable.firstOrNull { it.protocolId == "light.evening-dim" }
        // The open slot is the earliest undone slot that is due now or next. A morning
        // that was missed collapses instead of holding the card all day: at three in the
        // afternoon the screen shows what is actually due, not what is already gone.
        val undone = promptable.filter { !it.done }
        val upcoming = undone.filter { !it.start.isBefore(inputs.now) }
        val current = upcoming.firstOrNull()
            ?: undone.lastOrNull()
        val morningStillRelevant = morning != null && !morning.done &&
            minutesBetween(inputs.wake, inputs.now) <= 120
        val chosen = buildSet {
            current?.let { add(it.protocolId) }
            if (morningStillRelevant) add(morning!!.protocolId)
            evening?.let { if (!it.done) add(it.protocolId) }
        }
        val capped = slots.map { it.copy(prompted = it.protocolId in chosen) }
        return Day(capped, sentence(inputs), minimal = false, now = inputs.now)
    }

    private fun sentence(inputs: DayInputs): String {
        val parts = mutableListOf<String>()
        if (inputs.shortNight) parts += "a short night"
        if (inputs.yesterdayHard) parts += "a hard session"
        val start = when {
            parts.isEmpty() && inputs.heat -> "It is hot today"
            parts.isEmpty() -> "Nothing is owed from yesterday"
            else -> "Yesterday was " + parts.joinToString(" and ")
        }
        val what = when {
            inputs.heat -> "Today is light, water, and the coolest hours you can find."
            inputs.shortNight -> "Today is light, an easy session, and an early night."
            inputs.training?.hard == true -> "Today is light, the session, and the cut-off."
            else -> "Today is light, one block of work, and an early night."
        }
        return "$start. $what"
    }

    /**
     * Light minutes from the library's own duration for a clear sky, which is the
     * ordinary case. Cloud and overcast numbers are in the library for a later pass;
     * the app has no weather source to choose between them yet.
     */
    private fun lightMinutes(library: ProtocolLibrary, inputs: DayInputs): Long {
        val durations = library.byId("light.morning")?.practice?.durationMin
        val minutes = durations?.first ?: 10
        return minutes.toLong()
    }

    private fun bedtime(inputs: DayInputs, offsetMinutes: Int): LocalTime = inputs.bed.plusMinutes(offsetMinutes.toLong())

    /**
     * Cold exposure never follows resistance work within four hours: it goes
     * before training, or six to eight hours after it.
     */
    private fun coldWindow(inputs: DayInputs, training: TrainingWindow?): LocalTime? {
        val earliest = inputs.wake.plusMinutes(30)
        if (training == null) return earliest
        val beforeTraining = training.start.minusMinutes(30)
        val afterTraining = training.end.plusMinutes(360)
        return when {
            !beforeTraining.isBefore(earliest) -> earliest
            afterTraining.isBefore(bedtime(inputs, -120)) -> afterTraining
            else -> null
        }
    }

    private fun slot(protocol: Protocol, start: LocalTime, end: LocalTime, role: SlotRole, inputs: DayInputs): DaySlot {
        val card = protocol.card
        return DaySlot(
            protocolId = protocol.id,
            title = card?.title?.takeIf { it.isNotBlank() } ?: protocol.name,
            line = card?.line?.takeIf { it.isNotBlank() } ?: protocol.oneLiner,
            why = card?.why?.takeIf { it.isNotBlank() } ?: "",
            doneLabel = card?.done?.takeIf { it.isNotBlank() } ?: "Done",
            start = start,
            end = end,
            role = role,
            prompted = false,
            done = protocol.id in inputs.done
        )
    }

    /** The count the weekly view keeps: mornings that had the anchor, in words. */
    fun morningsInWords(morningsDone: Int, days: Int = 14): String {
        val words = listOf(
            "no", "one", "two", "three", "four", "five", "six", "seven",
            "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen"
        )
        val count = morningsDone.coerceIn(0, days)
        return "${words.getOrElse(count) { "$count" }} of the last $days mornings had the morning anchor"
    }
}
