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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.cadence.core.Exercise
import dev.cadence.core.Profile
import dev.cadence.core.SessionRun
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * The session itself: one exercise at a time, one set at a time, with the rest
 * counted for you.
 *
 * Everything on this screen is about the next thing to do. The frames show the
 * movement, the button does the set, and the rest timer runs whether or not the
 * screen is on.
 */
@Composable
fun RunScreen(
    run: SessionRun,
    profile: Profile,
    alternatives: (Exercise) -> List<Exercise>,
    onFinish: () -> Unit,
    onQuit: () -> Unit
) {
    val context = LocalContext.current
    val rest = remember { RestTimer(context) }

    // A propped-up phone must not lock mid-set: the countdown has to stay readable.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    var version by remember { mutableIntStateOf(0) }
    var showSwap by remember { mutableStateOf(false) }
    var showQuitConfirm by remember { mutableStateOf(false) }

    // The countdown ticks here while the screen is open; the service keeps its own
    // clock so the notification stays right when the screen is off.
    LaunchedEffect(rest.running) {
        while (rest.running) {
            delay(1000)
            rest.tick()
            version += 1
        }
    }

    val block = run.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Exercise ${(run.index + 1).coerceAtMost(run.blocks.size)} of ${run.blocks.size}" +
                    " · ${run.doneSets} of ${run.totalSets} sets done",
                color = Ink.muted,
                fontSize = 13.sp
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showQuitConfirm = true }) { Text("End", color = Ink.muted) }
        }
        Spacer(Modifier.height(8.dp))
        Bar(run.progress, Ink.accent)

        Spacer(Modifier.height(24.dp))

        if (block == null) {
            Card {
                Text("Session done", color = Ink.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                val done = run.log(profile.weightKg)
                Text(
                    text = "${done.sets} sets · ${done.workSeconds / 60} work min · ${done.kcal.roundToInt()} kcal",
                    color = Ink.muted,
                    fontSize = 15.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (done.blocks.any { it.skipped }) "Skipped exercises are logged as skipped." else "",
                    color = Ink.muted,
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton("Finish and log it", onClick = onFinish)
            return@Column
        }

        Text(block.block.exercise.name, color = Ink.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        if (block.block.role.isNotBlank()) {
            Text(block.block.role, color = Ink.muted, fontSize = 13.sp)
        }

        Spacer(Modifier.height(12.dp))
        MovementFrames(block.block.exercise, height = 140)

        Spacer(Modifier.height(16.dp))
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Set ${run.setIndex} of ${block.block.sets}",
                        color = Ink.text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            block.block.timed -> "${block.block.seconds} seconds"
                            block.block.exercise.unilateral -> "${block.block.reps} reps per side"
                            else -> "${block.block.reps} reps"
                        },
                        color = Ink.accent,
                        fontSize = 17.sp
                    )
                }
                Text("${block.block.restSeconds}s rest", color = Ink.muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = energyLine(block.block.exercise),
                color = Ink.muted,
                fontSize = 11.sp
            )
        }

        Spacer(Modifier.height(16.dp))

        if (rest.running) {
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Rest", color = Ink.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(rest.label, color = Ink.text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = {
                        rest.skip()
                        version += 1
                    }) { Text("Skip", color = Ink.muted) }
                }
                rest.notice?.let { notice ->
                    Spacer(Modifier.height(6.dp))
                    Text(notice, color = Ink.warn, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        PrimaryButton(
            text = if (rest.running) "Resting" else "Set done",
            enabled = !rest.running,
            onClick = {
                run.completeSet()
                val pause = run.restAfterSet()
                if (pause > 0 && !run.finished) {
                    rest.start(pause, "Next: ${run.current?.block?.exercise?.name ?: "finish"}")
                }
                version += 1
            }
        )
        if (rest.running) {
            Spacer(Modifier.height(10.dp))
            SecondaryButton("Skip the rest") {
                rest.skip()
                version += 1
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) {
                SecondaryButton("Skip exercise") {
                    run.skipExercise()
                    rest.skip()
                    version += 1
                }
            }
            Box(Modifier.weight(1f)) {
                SecondaryButton("Swap") { showSwap = !showSwap }
            }
        }

        if (showSwap) {
            Spacer(Modifier.height(12.dp))
            SectionLabel("swap for")
            Spacer(Modifier.height(8.dp))
            val options = alternatives(block.block.exercise)
            if (options.isEmpty()) {
                Text(
                    "Nothing else in the library trains the same muscles with your kit.",
                    color = Ink.muted,
                    fontSize = 13.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { option ->
                        Card(onClick = {
                            run.swap(option)
                            showSwap = false
                            version += 1
                        }) {
                            Text(option.name, color = Ink.text, fontSize = 15.sp)
                            Text(
                                option.primary.joinToString(", ") { it.label } + " · " + option.equipment.joinToString(", "),
                                color = Ink.muted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        if (showQuitConfirm) {
            Spacer(Modifier.height(12.dp))
            Card {
                Text("End this session?", color = Ink.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "The sets you finished are logged; the rest is not.",
                    color = Ink.muted,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        SecondaryButton("Keep going") { showQuitConfirm = false }
                    }
                    Box(Modifier.weight(1f)) {
                        PrimaryButton("End and log", onClick = onFinish)
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

/** The one number the app is allowed to show, and where it came from. */
private fun energyLine(exercise: Exercise): String = when {
    exercise.energyEstimated ->
        "kcal is an estimate: this exercise has no measured MET in the library."
    else ->
        "MET ${exercise.met} from the exercise index · ${exercise.category.label}"
}
