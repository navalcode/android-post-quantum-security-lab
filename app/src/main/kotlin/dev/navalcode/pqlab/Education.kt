package dev.navalcode.pqlab

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private enum class Lesson(@param:StringRes val title: Int) {
    THREAT(R.string.threat_tab),
    MIGRATE(R.string.migration_tab),
    CHECKLIST(R.string.hygiene_tab),
}

@Composable
fun Education(model: LabModel) = LabPage {
    var selection by rememberSaveable { mutableIntStateOf(0) }
    Intro(R.string.learn_title, R.string.learn_intro)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Lesson.entries.forEachIndexed { index, lesson ->
            FilterChip(
                selected = selection == index,
                onClick = { selection = index },
                label = { Text(stringResource(lesson.title)) },
            )
        }
    }
    when (Lesson.entries[selection]) {
        Lesson.THREAT -> ThreatLesson()
        Lesson.MIGRATE -> MigrationLesson()
        Lesson.CHECKLIST -> {
            val checks by model.checklist.collectAsStateWithLifecycle()
            HygieneLesson(checks, model::setChecklistItem)
        }
    }
}

private val threatSteps =
    listOf(
        R.string.threat_capture to R.string.threat_capture_body,
        R.string.threat_shor to R.string.threat_shor_body,
        R.string.threat_grover to R.string.threat_grover_body,
        R.string.threat_response to R.string.threat_response_body,
    )

@Composable
private fun ThreatLesson() {
    var step by rememberSaveable { mutableIntStateOf(0) }
    Panel {
        Section(R.string.threat_title)
        Text(
            stringResource(R.string.threat_scope),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val active = MaterialTheme.colorScheme.primary
        val inactive = MaterialTheme.colorScheme.outline
        AnimatedContent(targetState = step, label = "quantum threat scenario") { page ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Canvas(Modifier.fillMaxWidth().height(47.dp)) {
                    val y = size.height / 2
                    val distance = size.width / (threatSteps.size + 1)
                    drawLine(
                        inactive,
                        Offset(distance, y),
                        Offset(distance * threatSteps.size, y),
                        1.5.dp.toPx(),
                    )
                    repeat(threatSteps.size) { index ->
                        val color = if (index <= page) active else inactive
                        val center = Offset(distance * (index + 1), y)
                        drawCircle(color, 8.dp.toPx(), center, style = Stroke(1.7.dp.toPx()))
                        if (index <= page) drawCircle(color, 3.dp.toPx(), center)
                    }
                }
                Text(
                    stringResource(R.string.threat_progress, page + 1, threatSteps.size),
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    stringResource(threatSteps[page].first),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(stringResource(threatSteps[page].second))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ step -= 1 }, enabled = step > 0) {
                Text(stringResource(R.string.previous))
            }
            OutlinedButton({ step += 1 }, enabled = step < threatSteps.lastIndex) {
                Text(stringResource(R.string.next))
            }
        }
    }
    Panel {
        Section(R.string.kem_concept)
        Text(stringResource(R.string.kem_concept_body))
        Section(R.string.signature_concept)
        Text(stringResource(R.string.signature_concept_body))
    }
}

@Composable
private fun MigrationLesson() {
    Section(R.string.migration_title)
    Panel {
        DataRow(stringResource(R.string.inventory), stringResource(R.string.inventory_body))
        DataRow(stringResource(R.string.pilot), stringResource(R.string.pilot_body))
        DataRow(stringResource(R.string.rollout), stringResource(R.string.rollout_body))
    }
    Panel {
        DataRow(stringResource(R.string.mobile_owner), stringResource(R.string.mobile_body))
        DataRow(stringResource(R.string.backend_owner), stringResource(R.string.backend_body))
        DataRow(stringResource(R.string.platform_owner), stringResource(R.string.platform_body))
        DataRow(stringResource(R.string.security_owner), stringResource(R.string.security_body))
    }
}

private data class Habit(
    val id: String,
    @param:StringRes val title: Int,
    @param:StringRes val action: Int,
)

private val habits =
    listOf(
        Habit("recovery", R.string.habit_recovery, R.string.habit_recovery_body),
        Habit("passwords", R.string.habit_passwords, R.string.habit_passwords_body),
        Habit("factors", R.string.habit_factors, R.string.habit_factors_body),
        Habit("carrier", R.string.habit_carrier, R.string.habit_carrier_body),
        Habit("device", R.string.habit_device, R.string.habit_device_body),
        Habit("backups", R.string.habit_backups, R.string.habit_backups_body),
        Habit("verify", R.string.habit_verify, R.string.habit_verify_body),
        Habit("payments", R.string.habit_payments, R.string.habit_payments_body),
        Habit("identity", R.string.habit_identity, R.string.habit_identity_body),
    )

@Composable
private fun HygieneLesson(checked: Set<String>, toggle: (String, Boolean) -> Unit) {
    Section(R.string.hygiene_title)
    Text(stringResource(R.string.hygiene_intro))
    Text(
        stringResource(R.string.hygiene_progress, habits.count { it.id in checked }, habits.size),
        style = MaterialTheme.typography.labelMedium,
    )
    habits.forEach { habit ->
        val done = habit.id in checked
        Panel(padding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Row(
                Modifier.fillMaxWidth()
                    .testTag("habit_${habit.id}")
                    .toggleable(
                        done,
                        role = Role.Checkbox,
                        onValueChange = { toggle(habit.id, it) },
                    )
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Checkbox(checked = done, onCheckedChange = null)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(habit.title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(habit.action),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    val uriHandler = LocalUriHandler.current
    TextButton(
        onClick = {
            uriHandler.openUri(
                "https://girishgupta.com/beyond-the-parrot/20260810-digital-security-checklist-for-the-age-of-ai/",
            )
        },
    ) {
        Text(stringResource(R.string.hygiene_source))
    }
}
