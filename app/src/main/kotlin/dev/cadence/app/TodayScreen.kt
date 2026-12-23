package dev.setlist.app

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.setlist.core.ActiveProgram
import dev.setlist.core.LoggedSession
import dev.setlist.core.Program
import dev.setlist.core.Profile
import dev.setlist.core.Session
import dev.setlist.core.SessionSource
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Today, which is the whole promise of the app: it opens on the plan for the
 * day, with no taps, whichever of the three sources that plan came from.
 */
@Composable
fun TodayScreen(
    session: Session?,
    loggedToday: LoggedSession?,
    profile: Profile,
    activeProgram: Program?,
    active: ActiveProgram?,
    librarySize: Int,
    onStart: () -> Unit,
    onSetup: () -> Unit,
    onPlans: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "SETLIST",
                color = Ink.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onPlans) { Text("Plans", color = Ink.accent) }
            TextButton(onClick = onSetup) { Text("Setup", color = Ink.muted) }
        }

        Text(
            text = session?.day?.format(DateTimeFormatter.ofPattern("EEEE d MMMM")) ?: "",
            color = Ink.muted,
            fontSize = 14.sp
        )

        Spacer(Modifier.height(16.dp))

        when {
            session == null -> Card { Text("Loading the library…", color = Ink.muted, fontSize = 15.sp) }
            session.isEmpty -> Card {
                Text("Nothing to plan", color = Ink.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "No exercise in the library matches ${profile.equipment.joinToString(", ")} " +
                        "at ${profile.maxDifficulty.name.lowercase()} level. Add kit in Setup, or pick a plan.",
                    color = Ink.muted,
                    fontSize = 14.sp
                )
            }
            else -> SessionCard(session, activeProgram, active)
        }

        if (loggedToday != null) {
            Spacer(Modifier.height(12.dp))
            Card {
                Text("Logged today", color = Ink.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${loggedToday.sets} sets · ${loggedToday.kcal.roundToInt()} kcal",
                    color = Ink.text,
                    fontSize = 15.sp
                )
                Text(
                    text = if (active != null) {
                        "The program moves on when you train it."
                    } else {
                        "Tomorrow is planned from what this week is still missing."
                    },
                    color = Ink.muted,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        PrimaryButton(
            text = when {
                loggedToday != null -> "Train again"
                else -> "Start session"
            },
            enabled = session != null && !session.isEmpty,
            onClick = onStart
        )

        Spacer(Modifier.height(14.dp))

        Text(
            text = "$librarySize exercises bundled · works with no account and no network",
            color = Ink.muted,
            fontSize = 11.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Exercises: Free Exercise DB (Unlicense) · METs: MoveKit, CC BY 4.0 · " +
                "Drawings: Everkinetic, CC BY-SA 4.0 · full notices in Setup",
            color = Ink.muted,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun SessionCard(session: Session, program: Program?, active: ActiveProgram?) {
    Card {
        Text(
            text = when (session.source) {
                SessionSource.Program -> "PROGRAM"
                SessionSource.Custom -> "MY PLAN"
                SessionSource.Generated -> "TODAY"
            },
            color = Ink.muted,
            fontSize = 11.sp,
            letterSpacing = 1.5.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (session.title.isNotBlank()) session.title else "${session.blocks.size} exercises",
            color = Ink.text,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        if (session.week > 0 && program != null) {
            Text(
                text = "Week ${session.week} of ${program.weekCount}",
                color = Ink.muted,
                fontSize = 13.sp
            )
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Stat("${session.minutes}", "minutes")
            Stat("${session.kcal.roundToInt()}", if (session.energyEstimated) "kcal est." else "kcal")
            Stat("${session.sets}", "sets")
        }

        Spacer(Modifier.height(14.dp))
        ChipRow(session.muscles.take(4).map { it.label })

        Spacer(Modifier.height(16.dp))
        session.blocks.take(6).forEach { block ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(block.exercise.name, color = Ink.text, fontSize = 15.sp)
                    if (block.role.isNotBlank()) {
                        Text(block.role, color = Ink.muted, fontSize = 11.sp)
                    }
                }
                Text(block.prescription, color = Ink.muted, fontSize = 13.sp)
            }
        }
        if (session.blocks.size > 6) {
            Text(
                text = "and ${session.blocks.size - 6} more",
                color = Ink.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (session.energyEstimated) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Some of this session has no measured MET, so its kcal is an estimate.",
                color = Ink.muted,
                fontSize = 11.sp
            )
        }
        if (active != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Program days: " + active.weekdays.joinToString(", ") { shortWeekday(it) },
                color = Ink.muted,
                fontSize = 11.sp
            )
        }
    }
}

private fun shortWeekday(index: Int): String =
    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").getOrElse(index) { "?" }
