package dev.cadence.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.cadence.core.ActiveProgram
import dev.cadence.core.CustomPlan
import dev.cadence.core.Difficulty
import dev.cadence.core.Program
import dev.cadence.core.Programs
import dev.cadence.core.Schedule

/** The plans: the five programs that ship, and the ones he built himself. */
@Composable
fun PlansScreen(
    store: Store,
    active: ActiveProgram?,
    onOpenProgram: (String) -> Unit,
    onEditPlan: (String) -> Unit,
    onNewPlan: () -> Unit,
    onChanged: () -> Unit
) {
    var version by remember { mutableIntStateOf(0) }
    val plans: List<CustomPlan> = remember(version) { store.plans() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        ScreenHeader("Plans")

        if (active != null) {
            val program = Programs.byId(active.programId)
            Spacer(Modifier.height(12.dp))
            Card {
                Text("RUNNING NOW", color = Ink.accent, fontSize = 11.sp, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(4.dp))
                Text(program?.name ?: active.programId, color = Ink.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Day ${active.sessionsDone + 1} · started ${active.startedOn}",
                    color = Ink.muted,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionLabel("Programs")
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Programs.all.forEach { program ->
                ProgramRow(program) { onOpenProgram(program.id) }
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("My plans")
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onNewPlan) { Text("New plan", color = Ink.accent) }
        }
        Spacer(Modifier.height(6.dp))

        if (plans.isEmpty()) {
            Text(
                "Build a day, pick the exercises, set the sets and the rest, and it is on your Today screen on the day you chose.",
                color = Ink.muted,
                fontSize = 13.sp
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                plans.forEach { plan ->
                    Card(onClick = { onEditPlan(plan.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(plan.name, color = Ink.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${plan.days.size} days · ${plan.totalItems} exercises" +
                                        if (store.selectedPlanId == plan.id) " · used on Today" else "",
                                    color = Ink.muted,
                                    fontSize = 12.sp
                                )
                            }
                            Text("edit", color = Ink.accent, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ProgramRow(program: Program, onClick: () -> Unit) {
    Card(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(program.name, color = Ink.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(program.subtitle, color = Ink.muted, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    program.description,
                    color = Ink.muted,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** One program: what it is, how it progresses, and what its weeks contain. */
@Composable
fun ProgramDetailScreen(
    program: Program?,
    library: List<dev.cadence.core.Exercise>,
    profile: dev.cadence.core.Profile,
    active: ActiveProgram?,
    onStart: (Program, List<Int>) -> Unit,
    onLeave: () -> Unit,
    onBack: () -> Unit
) {
    if (program == null) {
        Column(Modifier.padding(20.dp)) {
            Text("That program is not here any more.", color = Ink.text)
            TextButton(onClick = onBack) { Text("Back", color = Ink.accent) }
        }
        return
    }
    var week by remember(program.id) { mutableIntStateOf(1) }
    val running = active?.programId == program.id
    val weekdays = remember(program.id) { Schedule.defaultWeekdays(program.daysPerWeek) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        ScreenHeader(program.name, action = "Back", onAction = onBack)
        Text(program.subtitle, color = Ink.muted, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Text(program.description, color = Ink.text, fontSize = 14.sp)
        Spacer(Modifier.height(12.dp))
        Card {
            SectionLabel("How it gets harder")
            Spacer(Modifier.height(4.dp))
            Text(program.progression, color = Ink.text, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                "Level ${program.level.name.lowercase()} · " +
                    "kit ${program.equipment.joinToString(", ")}",
                color = Ink.muted,
                fontSize = 11.sp
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel("Weeks")
        Spacer(Modifier.height(8.dp))
        WrappingChoices(
            labels = (1..program.weekCount).map { "W$it" },
            selected = { it == "W$week" },
            onClick = { label -> label.removePrefix("W").toIntOrNull()?.let { week = it } }
        )

        Spacer(Modifier.height(14.dp))
        val programWeek = program.week(week)
        programWeek.days.forEachIndexed { index, day ->
            val resolved = remember(program.id, week, index, library, profile) {
                dev.cadence.core.ProgramResolver.resolve(program, week, index, library, profile, java.time.LocalDate.now())
            }
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(day.label, color = Ink.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("${resolved.session.minutes} min", color = Ink.muted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(6.dp))
                resolved.session.blocks.forEach { block ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(block.exercise.name, color = Ink.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(block.prescription, color = Ink.muted, fontSize = 12.sp)
                    }
                }
                if (resolved.unresolved.isNotEmpty()) {
                    Text(
                        "Not in your library: " + resolved.unresolved.joinToString(", ") { it.role },
                        color = Ink.warn,
                        fontSize = 11.sp
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(12.dp))
        if (running) {
            Card {
                Text("This is the program you are running.", color = Ink.accent, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                SecondaryButton("Stop this program") { onLeave() }
            }
        } else {
            Text(
                "Train on " + weekdays.joinToString(", ") { weekdayName(it) } + ".",
                color = Ink.muted,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton("Start this program") { onStart(program, weekdays) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

internal fun weekdayName(index: Int): String =
    listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday").getOrElse(index) { "?" }
