package dev.setlist.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.setlist.core.Balance
import dev.setlist.core.BalanceStatus
import dev.setlist.core.Catalog
import dev.setlist.core.Difficulty
import dev.setlist.core.Exercise
import dev.setlist.core.LoggedSession
import dev.setlist.core.Muscle
import dev.setlist.core.PlannedBlock
import dev.setlist.core.Planner
import dev.setlist.core.Profile
import dev.setlist.core.Session
import dev.setlist.core.SessionLog
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SetlistTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val store = remember { Store(applicationContext) }
                    val catalog = remember { Catalog.bundled() }
                    SetlistApp(store, catalog)
                }
            }
        }
    }
}

private enum class Screen { Today, Session, Week, Settings }

/** A session in progress. */
private class Run(val session: Session) {
    var blockIndex by mutableStateOf(0)
    var setIndex by mutableStateOf(1)
    var doneSets by mutableStateOf(0)
    val completed = mutableListOf<PlannedBlock>()

    val block: PlannedBlock? get() = session.blocks.getOrNull(blockIndex)
    val totalSets: Int get() = session.blocks.sumOf { it.sets }
}

@Composable
private fun SetlistApp(store: Store, catalog: List<Exercise>) {
    var screen by remember { mutableStateOf(Screen.Today) }
    var version by remember { mutableStateOf(0) }
    var run by remember { mutableStateOf<Run?>(null) }
    var profile by remember { mutableStateOf(store.profile) }

    val today = LocalDate.now()
    val sessions = remember(version) { store.sessions() }
    val weekly = remember(version, today) { Balance.weekly(sessions, today) }
    val gaps = remember(version, today) { Balance.deficits(weekly) }
    val recent = remember(version, today) { recentSlugs(sessions, today) }
    val rested = remember(version, today) { musclesTrainedSince(sessions, today.minusDays(2)) }
    val session = remember(version, today, profile) {
        Planner.plan(catalog, profile, today, gaps, recent, rested)
    }
    val loggedToday = sessions.firstOrNull { it.day == today }

    val current = run
    when {
        screen == Screen.Session && current != null -> SessionScreen(
            run = current,
            onSetDone = {
                val block = current.block
                if (block != null) {
                    current.doneSets += 1
                    if (current.setIndex < block.sets) {
                        current.setIndex += 1
                    } else {
                        current.completed += block
                        current.blockIndex += 1
                        current.setIndex = 1
                    }
                }
            },
            onFinish = {
                if (current.completed.isNotEmpty()) {
                    val done = Session(
                        day = current.session.day,
                        blocks = current.completed.toList(),
                        workSeconds = current.completed.sumOf { it.workSeconds },
                        clockSeconds = current.completed.sumOf { it.clockSeconds },
                        kcal = current.completed.sumOf {
                            dev.setlist.core.Energy.kcal(it.exercise.met, profile.weightKg, it.workSeconds)
                        }
                    )
                    store.log(SessionLog.from(done, profile.weightKg))
                }
                run = null
                version += 1
                screen = Screen.Today
            },
            onQuit = {
                run = null
                screen = Screen.Today
            }
        )

        screen == Screen.Week -> WeekScreen(
            weekly = weekly,
            sessions = sessions,
            today = today,
            onBack = { screen = Screen.Today }
        )

        screen == Screen.Settings -> SettingsScreen(
            profile = profile,
            onSave = { updated ->
                profile = updated
                store.weightKg = updated.weightKg
                store.minutes = updated.minutes
                store.difficulty = updated.maxDifficulty
                store.kit = updated.equipment
                version += 1
                screen = Screen.Today
            },
            onBack = { screen = Screen.Today }
        )

        else -> TodayScreen(
            session = session,
            loggedToday = loggedToday,
            profile = profile,
            librarySize = catalog.size,
            onStart = {
                run = Run(session)
                screen = Screen.Session
            },
            onWeek = { screen = Screen.Week },
            onSettings = { screen = Screen.Settings }
        )
    }
}

@Composable
private fun TodayScreen(
    session: Session,
    loggedToday: LoggedSession?,
    profile: Profile,
    librarySize: Int,
    onStart: () -> Unit,
    onWeek: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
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
            TextButton(onClick = onWeek) { Text("Week", color = Ink.accent) }
            TextButton(onClick = onSettings) { Text("Setup", color = Ink.muted) }
        }

        Text(
            text = session.day.format(DateTimeFormatter.ofPattern("EEEE d MMMM")),
            color = Ink.muted,
            fontSize = 14.sp
        )

        Spacer(Modifier.height(16.dp))

        if (session.isEmpty) {
            EmptyCard(profile)
        } else {
            SessionCard(session)
        }

        Spacer(Modifier.height(12.dp))

        if (loggedToday != null) {
            Surface(
                color = Ink.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Logged today", color = Ink.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${loggedToday.blocks.size} exercises · ${loggedToday.kcal.roundToInt()} kcal",
                        color = Ink.text,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Tomorrow's session is planned from what this week is still missing.",
                        color = Ink.muted,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        Text(
            text = "$librarySize exercises from the MoveKit index · CC BY 4.0",
            color = Ink.muted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        Button(
            onClick = onStart,
            enabled = !session.isEmpty,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Ink.accent,
                contentColor = Ink.background,
                disabledContainerColor = Ink.surfaceHigh,
                disabledContentColor = Ink.muted
            )
        ) {
            Text(
                text = if (loggedToday != null) "Train again" else "Start session",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SessionCard(session: Session) {
    Surface(
        color = Ink.surface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("TODAY", color = Ink.muted, fontSize = 11.sp, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${session.blocks.size} exercises",
                color = Ink.text,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Stat("${session.minutes}", "minutes")
                Stat("${session.kcal.roundToInt()}", "kcal")
                Stat("${session.blocks.sumOf { it.sets }}", "sets")
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                session.muscles.take(4).forEach { Chip(it.label, highlight = true) }
            }
            Spacer(Modifier.height(16.dp))
            session.blocks.forEach { block ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = block.exercise.name,
                        color = Ink.text,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${block.sets} × ${block.reps}" + if (block.exercise.unilateral) " /side" else "",
                        color = Ink.muted,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyCard(profile: Profile) {
    Surface(
        color = Ink.surface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("Nothing to plan", color = Ink.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "No exercise in the library matches ${profile.equipment.joinToString(", ")} at ${profile.maxDifficulty.name.lowercase()} level. Add kit in Setup.",
                color = Ink.muted,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column {
        Text(value, color = Ink.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(label, color = Ink.muted, fontSize = 12.sp)
    }
}

@Composable
private fun SessionScreen(
    run: Run,
    onSetDone: () -> Unit,
    onFinish: () -> Unit,
    onQuit: () -> Unit
) {
    val block = run.block
    val fraction = if (run.totalSets == 0) 0f else run.doneSets.toFloat() / run.totalSets

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${run.doneSets} of ${run.totalSets} sets", color = Ink.muted, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onQuit) { Text("End", color = Ink.muted) }
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = Ink.accent,
            trackColor = Ink.surfaceHigh
        )

        Spacer(Modifier.height(28.dp))

        if (block == null) {
            Text("Session complete", color = Ink.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        } else {
            Text(
                text = "EXERCISE ${run.blockIndex + 1} OF ${run.session.blocks.size}",
                color = Ink.muted,
                fontSize = 11.sp,
                letterSpacing = 1.5.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = block.exercise.name,
                color = Ink.text,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                block.exercise.primary.take(2).forEach { Chip(it.label, highlight = true) }
                Chip(block.exercise.equipment.joinToString(", "))
            }
            Spacer(Modifier.height(28.dp))
            Surface(color = Ink.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        text = "Set ${run.setIndex} of ${block.sets}",
                        color = Ink.text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${block.reps} reps" + if (block.exercise.unilateral) " per side" else "",
                        color = Ink.accent,
                        fontSize = 18.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "About ${block.workSeconds / block.sets}s of work, then ${block.restSeconds}s rest. " +
                            "MET ${block.exercise.met} from the MoveKit index.",
                        color = Ink.muted,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = { if (run.block == null) onFinish() else onSetDone() },
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Ink.accent,
                contentColor = Ink.background
            )
        ) {
            Text(
                text = if (block == null) "Finish" else "Set done",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun WeekScreen(
    weekly: Map<Muscle, Double>,
    sessions: List<LoggedSession>,
    today: LocalDate,
    onBack: () -> Unit
) {
    val weekStart = Balance.weekStart(today)
    val inWeek = sessions.filter { !it.day.isBefore(weekStart) && it.day.isBefore(weekStart.plusDays(7)) }
    val shortlist = Balance.shortlist(weekly, limit = 3)
    val muscles = Muscle.entries.sortedWith(
        compareBy<Muscle> { Balance.status(it, weekly[it] ?: 0.0).ordinal }
            .thenByDescending { (Balance.targets.getValue(it).first) - (weekly[it] ?: 0.0) }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Week", color = Ink.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("Today", color = Ink.accent) }
        }
        Text(
            text = "From ${weekStart.format(DateTimeFormatter.ofPattern("d MMMM"))}",
            color = Ink.muted,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Stat("${inWeek.size}", "sessions")
            Stat("${inWeek.sumOf { it.kcal }.roundToInt()}", "kcal")
            Stat("${inWeek.sumOf { it.workSeconds } / 60}", "work min")
        }

        Spacer(Modifier.height(18.dp))

        if (shortlist.isNotEmpty()) {
            Text("SHORT ON", color = Ink.muted, fontSize = 11.sp, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                shortlist.forEach { (muscle, gap) ->
                    Chip("${muscle.label} +${gap.roundToInt()}", highlight = true)
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(muscles) { muscle ->
                BalanceRow(muscle, weekly[muscle] ?: 0.0)
            }
        }
    }
}

@Composable
private fun BalanceRow(muscle: Muscle, sets: Double) {
    val band = Balance.targets.getValue(muscle)
    val status = Balance.status(muscle, sets)
    val ceiling = band.last.toFloat()
    val fraction = (sets.toFloat() / ceiling).coerceIn(0f, 1f)
    val barColor = when (status) {
        BalanceStatus.Short -> Ink.warn
        BalanceStatus.OnTrack -> Ink.accent
        BalanceStatus.High -> Ink.muted
    }

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(muscle.label, color = Ink.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(
                text = "${sets.roundToInt()} / ${band.first}–${band.last}",
                color = if (status == BalanceStatus.Short) Ink.warn else Ink.muted,
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Ink.surfaceHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun SettingsScreen(profile: Profile, onSave: (Profile) -> Unit, onBack: () -> Unit) {
    var weight by remember { mutableStateOf(profile.weightKg) }
    var minutes by remember { mutableStateOf(profile.minutes) }
    var difficulty by remember { mutableStateOf(profile.maxDifficulty) }
    var kit by remember { mutableStateOf(profile.equipment) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Setup", color = Ink.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("Cancel", color = Ink.muted) }
        }
        Spacer(Modifier.height(18.dp))

        Text("BODY WEIGHT", color = Ink.muted, fontSize = 11.sp, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton("-") { weight = (weight - 2.5).coerceAtLeast(35.0) }
            Text(
                text = "${weight.roundToInt()} kg",
                color = Ink.text,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(110.dp)
            )
            StepButton("+") { weight = (weight + 2.5).coerceAtMost(200.0) }
        }

        Spacer(Modifier.height(20.dp))
        Text("SESSION LENGTH", color = Ink.muted, fontSize = 11.sp, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(10, 15, 20, 30, 45).forEach { option ->
                Choice("$option min", option == minutes) { minutes = option }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("LEVEL", color = Ink.muted, fontSize = 11.sp, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Difficulty.entries.forEach { option ->
                Choice(option.name, option == difficulty) { difficulty = option }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("WHAT YOU HAVE", color = Ink.muted, fontSize = 11.sp, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        val options = listOf("Dumbbell", "Kettlebell", "Band", "Pull-up Bar", "Chair", "Wall", "Box")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(options) { item ->
                val on = item in kit
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { kit = if (on) kit - item else kit + item }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(item, color = Ink.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(
                        text = if (on) "IN" else "OUT",
                        color = if (on) Ink.accent else Ink.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))
        Text(
            text = "Bodyweight is always available.",
            color = Ink.muted,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                onSave(
                    profile.copy(
                        weightKg = weight,
                        minutes = minutes,
                        maxDifficulty = difficulty,
                        equipment = kit + "Bodyweight"
                    )
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink.accent, contentColor = Ink.background)
        ) {
            Text("Save", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Surface(
        color = Ink.surfaceHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .height(48.dp)
            .width(56.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = Ink.text, fontSize = 20.sp)
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) Ink.accent else Ink.surfaceHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .height(44.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
            Text(
                text = label,
                color = if (selected) Ink.background else Ink.text,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

private fun recentSlugs(sessions: List<LoggedSession>, today: LocalDate): Set<String> =
    sessions
        .filter { it.day.isBefore(today) }
        .sortedByDescending { it.date }
        .take(3)
        .flatMap { it.blocks }
        .map { it.slug }
        .toSet()

/** Muscles trained in the last two days, so today's session leaves them alone. */
private fun musclesTrainedSince(sessions: List<LoggedSession>, since: LocalDate): Set<Muscle> =
    sessions
        .filter { !it.day.isBefore(since) }
        .flatMap { it.blocks }
        .flatMap { it.primary }
        .toSet()
