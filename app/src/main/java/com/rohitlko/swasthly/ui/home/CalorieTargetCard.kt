package com.rohitlko.swasthly.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.CaloriePlan
import com.rohitlko.swasthly.ui.profile.formatNumber

@Composable
fun CalorieTargetCard(plan: CaloriePlan, goal: Goal, units: Units) {
    var showsExplanation by rememberSaveable { mutableStateOf(false) }

    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.calories_title), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(R.string.calories_number, plan.target),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(stringResource(R.string.calories_unit))
            if (plan.isLimited) {
                Text(
                    text = limitText(plan, goal, units),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            TextButton(onClick = { showsExplanation = true }) {
                Text(stringResource(R.string.calories_how))
            }
        }
    }

    if (showsExplanation) {
        ExplanationDialog(plan, goal, units, onClose = { showsExplanation = false })
    }
}

@Composable
private fun ExplanationDialog(plan: CaloriePlan, goal: Goal, units: Units, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.ok)) } },
        title = { Text(stringResource(R.string.calories_how)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NumberRow(
                    R.string.calories_resting,
                    stringResource(R.string.calories_number, plan.resting),
                )
                NumberRow(
                    R.string.calories_maintenance,
                    stringResource(R.string.calories_number, plan.maintenance),
                )
                if (goal != Goal.Maintain) {
                    NumberRow(
                        if (goal == Goal.Lose) R.string.calories_for_losing else R.string.calories_for_gaining,
                        stringResource(R.string.calories_signed_number, plan.goalAdjustment),
                    )
                }
                HorizontalDivider()
                NumberRow(
                    R.string.calories_your_target,
                    stringResource(R.string.calories_number, plan.target),
                    isBold = true,
                )
                if (plan.isLimited) Text(limitText(plan, goal, units))
                Text(stringResource(R.string.calories_formula))
                Text(stringResource(R.string.calories_disclaimer))
            }
        },
    )
}

@Composable
private fun NumberRow(label: Int, value: String, isBold: Boolean = false) {
    val weight = if (isBold) FontWeight.Bold else null
    Row(
        // Read out as one item, so the label and the number stay together.
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(label), Modifier.weight(1f), fontWeight = weight)
        Text(value, fontWeight = weight)
    }
}

@Composable
private fun limitText(plan: CaloriePlan, goal: Goal, units: Units): String {
    val isMetric = units == Units.Metric
    // Pounds use the same "1 kg is about 2 lb" rounding as the pace choices in the profile.
    val pace = formatNumber(if (isMetric) plan.expectedWeeklyLossKg else plan.expectedWeeklyLossKg * 2)
    return when {
        goal != Goal.Lose -> stringResource(R.string.calories_limit, plan.minimum)
        pace == "0" -> stringResource(R.string.calories_limit_no_loss, plan.minimum)
        else -> stringResource(
            if (isMetric) R.string.calories_limit_slower_kg else R.string.calories_limit_slower_lb,
            plan.minimum,
            pace,
        )
    }
}
