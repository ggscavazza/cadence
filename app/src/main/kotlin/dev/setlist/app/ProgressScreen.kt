package dev.setlist.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.setlist.core.ActiveProgram
import dev.setlist.core.Balance
import dev.setlist.core.BalanceStatus
import dev.setlist.core.LoggedSession
import dev.setlist.core.Muscle
import dev.setlist.core.Program
import dev.setlist.core.Progress
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Is he training, is he following the plan, and is the week balanced. Three
 * questions, three answers, and no chart that needs explaining.
 */
@Composable
fun ProgressScreen(
    sessions: List<LoggedSession>,
    today: LocalDate,
    active: ActiveProgram?,
    program: Program?,
    onBack: () -> Unit
) {
    val weekly = Balance.weekly(sessions, today)
    val inWeek = sessions.count {
        !it.day.isBefore(Balance.weekStart(today)) && it.day.isBefore(Balance.weekStart(today).plusDays(7))
    }
    val streak = Progress.streak(sessions, today)
    val adherence = if (active != null && program != null) {
        Progress.adherence(active, program, sessions, today)
    } else null
    val trained = Progress.trainedDays(sessions, today, weeks = 8)
    val trainedMuscles = sessions.flatMap { it.blocks }.flatMap { block -> block.primary }.toSet()
    val muscles = Muscle.entries
        .filter { it in trainedMuscles || (weekly[it] ?: 0.0) > 0 }
        .sortedWith(
            compareBy<Muscle> { Balance.status(it, weekly[it] ?: 0.0).ordinal }
                .thenByDescending { Balance.targets.getValue(it).first - (weekly[it] ?: 0.0) }
        )

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        ScreenHeader("Progress", action = "Today", onAction = onBack)

        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Stat("$streak", "day streak")
            Stat("$inWeek", "this week")
            Stat("${sessions.size}", "all time")
        }

        if (adherence != null) {
            Spacer(Modifier.height(12.dp))
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(program?.name ?: "Program", color = Ink.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${adherence.done} of ${adherence.planned} planned sessions",
                            color = Ink.muted,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        "${adherence.percent}%",
                        color = if (adherence.isOnTrack) Ink.accent else Ink.warn,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Bar(adherence.percent / 100f, if (adherence.isOnTrack) Ink.accent else Ink.warn)
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionLabel("Last eight weeks")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            (55 downTo 0).forEach { back ->
                val day = today.minusDays(back.toLong())
                Dot(day in trained, size = 9)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "${trained.size} days trained",
            color = Ink.muted,
            fontSize = 11.sp
        )

        Spacer(Modifier.height(18.dp))
        SectionLabel("This week, sets per muscle")
        Spacer(Modifier.height(8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(muscles) { muscle -> BalanceRow(muscle, weekly[muscle] ?: 0.0) }
            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    "A set counts fully for the muscle that drives it and half for the one that helps. " +
                        "The bands are ordinary volume guidance, not data from the exercise library.",
                    color = Ink.muted,
                    fontSize = 11.sp
                )
            }
            if (sessions.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    SectionLabel("Recent sessions")
                    Spacer(Modifier.height(8.dp))
                    sessions.sortedByDescending { it.date }.take(8).forEach { session ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                session.day.format(DateTimeFormatter.ofPattern("EEE d MMM")),
                                color = Ink.text,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${session.sets} sets · ${session.kcal.roundToInt()} kcal",
                                color = Ink.muted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BalanceRow(muscle: Muscle, sets: Double) {
    val band = Balance.targets.getValue(muscle)
    val status = Balance.status(muscle, sets)
    val fraction = (sets.toFloat() / band.last).coerceIn(0f, 1f)
    val color = when (status) {
        BalanceStatus.Short -> Ink.warn
        BalanceStatus.OnTrack -> Ink.accent
        BalanceStatus.High -> Ink.muted
    }
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(muscle.label, color = Ink.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(
                "${sets.roundToInt()} / ${band.first}–${band.last}",
                color = if (status == BalanceStatus.Short) Ink.warn else Ink.muted,
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(6.dp))
        Bar(fraction, color)
    }
}
