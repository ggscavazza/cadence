package dev.setlist.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.setlist.core.Difficulty
import dev.setlist.core.Equipment
import dev.setlist.core.Profile
import kotlin.math.roundToInt

/** What the app knows about him: weight for the energy maths, and the kit he has. */
@Composable
fun SetupScreen(
    profile: Profile,
    equipmentOptions: List<String>,
    onSave: (Profile) -> Unit,
    onBack: () -> Unit
) {
    var weight by remember { mutableStateOf(profile.weightKg) }
    var minutes by remember { mutableStateOf(profile.minutes) }
    var difficulty by remember { mutableStateOf(profile.maxDifficulty) }
    var kit by remember { mutableStateOf(profile.equipment) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        ScreenHeader("Setup", action = "Cancel", onAction = onBack)

        Spacer(Modifier.height(16.dp))
        SectionLabel("Body weight")
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Stepper("−") { weight = (weight - 2.5).coerceAtLeast(35.0) }
            Text(
                text = "${weight.roundToInt()} kg",
                color = Ink.text,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(120.dp)
            )
            Stepper("+") { weight = (weight + 2.5).coerceAtMost(200.0) }
        }

        Spacer(Modifier.height(20.dp))
        SectionLabel("Session length")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(10, 15, 20, 30, 45, 60).forEach { option ->
                Choice("$option", option == minutes) { minutes = option }
            }
        }
        Text(
            "Minutes for a generated session. Programs set their own length.",
            color = Ink.muted,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 6.dp)
        )

        Spacer(Modifier.height(20.dp))
        SectionLabel("Level")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Difficulty.entries.forEach { option ->
                Choice(option.name, option == difficulty) { difficulty = option }
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionLabel("What you have")
        Spacer(Modifier.height(4.dp))
        Text("Bodyweight is always available.", color = Ink.muted, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        equipmentOptions.chunked(3).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                row.forEach { item ->
                    Choice(item, item in kit) {
                        kit = if (item in kit) kit - item else kit + item
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionLabel("Data and credits")
        Spacer(Modifier.height(6.dp))
        Text(
            "Exercise records: Free Exercise DB, released under the Unlicense. " +
                "MET values and movement patterns: MoveKit, CC BY 4.0. " +
                "Start and end drawings: Everkinetic by Greg Priday, CC BY-SA 4.0, " +
                "recoloured and cropped by Setlist. Pictograms are Setlist's own. " +
                "No images from Free Exercise DB are shipped. Full notices are in the " +
                "repository at library/NOTICE.md.",
            color = Ink.muted,
            fontSize = 11.sp
        )

        Spacer(Modifier.height(24.dp))
        PrimaryButton("Save") {
            onSave(
                profile.copy(
                    weightKg = weight,
                    minutes = minutes,
                    maxDifficulty = difficulty,
                    equipment = kit + Equipment.Bodyweight
                )
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Stepper(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(56.dp)
            .height(44.dp)
            .background(Ink.surfaceHigh, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Ink.text, fontSize = 20.sp)
    }
}
