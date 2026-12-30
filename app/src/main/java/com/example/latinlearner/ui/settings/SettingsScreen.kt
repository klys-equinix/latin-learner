package com.example.latinlearner.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.latinlearner.R
import com.example.latinlearner.data.StudyPrefs
import com.example.latinlearner.data.wordbase.DEFAULT_WEEKLY_GOAL
import com.example.latinlearner.data.wordbase.MIN_WEEKLY_GOAL
import com.example.latinlearner.data.wordbase.WeeklyGoalEntity
import com.example.latinlearner.ui.theme.ArtCraftExtraColors
import com.example.latinlearner.ui.theme.ArtCraftTypography

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel()) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = {
                Text(
                    stringResource(R.string.settings_title),
                    style = ArtCraftTypography.titleMedium,
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WeeklyGoalRow(viewModel.weeklyGoal, viewModel::changeWeeklyGoal, viewModel::resetWeeklyGoal)
            NewPerDayRow(viewModel.newPerDay, viewModel::changeNewPerDay)
        }
    }
}

/** Stepper for the weekly verse goal; overriding pauses the automatic recalculation. */
@Composable
private fun WeeklyGoalRow(
    goal: WeeklyGoalEntity?,
    onChange: (Int) -> Unit,
    onAuto: () -> Unit,
) {
    val value = goal?.verseCount ?: DEFAULT_WEEKLY_GOAL
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.settings_weekly_goal, value),
                style = ArtCraftTypography.labelMedium,
                color = ArtCraftExtraColors.muted,
            )
            Text(
                stringResource(
                    if (goal?.overridden == true) R.string.settings_weekly_goal_manual
                    else R.string.settings_weekly_goal_auto
                ),
                style = ArtCraftTypography.labelSmall,
                color = ArtCraftExtraColors.faint,
            )
        }
        TextButton(
            onClick = { onChange(value - WEEKLY_GOAL_STEP) },
            enabled = value > MIN_WEEKLY_GOAL,
        ) { Text("−", style = ArtCraftTypography.labelLarge) }
        TextButton(
            onClick = { onChange(value + WEEKLY_GOAL_STEP) },
        ) { Text("+", style = ArtCraftTypography.labelLarge) }
        if (goal?.overridden == true) {
            TextButton(onClick = onAuto) {
                Text(
                    stringResource(R.string.settings_auto),
                    style = ArtCraftTypography.labelSmall,
                    color = ArtCraftExtraColors.faint,
                )
            }
        }
    }
}

private const val WEEKLY_GOAL_STEP = 5

/** Stepper for the daily new-word cap. */
@Composable
private fun NewPerDayRow(value: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.exam_new_per_day, value),
            Modifier.weight(1f),
            style = ArtCraftTypography.labelMedium,
            color = ArtCraftExtraColors.muted,
        )
        TextButton(
            onClick = { onChange(value - NEW_PER_DAY_STEP) },
            enabled = value > StudyPrefs.MIN_NEW_PER_DAY,
        ) { Text("−", style = ArtCraftTypography.labelLarge) }
        TextButton(
            onClick = { onChange(value + NEW_PER_DAY_STEP) },
            enabled = value < StudyPrefs.MAX_NEW_PER_DAY,
        ) { Text("+", style = ArtCraftTypography.labelLarge) }
    }
}

private const val NEW_PER_DAY_STEP = 5
