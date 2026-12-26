package com.rohitlko.swasthly.ui.home

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.domain.CaloriePlan
import com.rohitlko.swasthly.domain.CaloriesLeft
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.calculateCaloriePlan
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.food.DiaryState
import com.rohitlko.swasthly.ui.food.DiaryViewModel
import com.rohitlko.swasthly.ui.gym.GymState
import com.rohitlko.swasthly.ui.gym.GymViewModel
import com.rohitlko.swasthly.ui.profile.texts
import java.time.LocalDate
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/** Today's calories: target, eaten, burnt and what's left. Shares its data with the cards below. */
@Composable
fun CaloriesSection(
    profile: Profile,
    onAddFood: (LocalDate, Meal) -> Unit,
    onOpenGym: () -> Unit,
    diaryViewModel: DiaryViewModel = hiltViewModel(),
    gymViewModel: GymViewModel = hiltViewModel(),
    settingsViewModel: CalorieSettingsViewModel = hiltViewModel(),
) {
    val diary by diaryViewModel.state.collectAsStateWithLifecycle()
    val gym by gymViewModel.state.collectAsStateWithLifecycle()
    val settings by settingsViewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(diaryViewModel, gymViewModel) {
        diaryViewModel.refreshDay()
        gymViewModel.refreshDay()
        onPauseOrDispose { }
    }
    // Checked again on a new day, so a birthday updates the target.
    val plan = remember(profile, diary.today) { calculateCaloriePlan(profile, diary.today) }
    CaloriesCard(
        today = todayCalories(plan.target, diary, gym, settings),
        plan = plan,
        profile = profile,
        settings = settings,
        onAddsBurntChange = settingsViewModel::setAddsBurnt,
        onAddFood = { onAddFood(diary.today, diaryViewModel.suggestedMeal()) },
        onOpenGym = onOpenGym,
    )
}

data class TodayCalories(
    val isLoading: Boolean = false,
    /** Null while loading, or when a number is missing. A wrong number would be worse than none. */
    val calories: CaloriesLeft? = null,
    val eaten: Nutrients? = null,
    /** False if only the workout couldn't be loaded, and it isn't needed for what's left. */
    val knowsBurnt: Boolean = true,
)

internal fun todayCalories(
    target: Int,
    diary: DiaryState,
    gym: GymState,
    settings: CalorieSettingsState,
): TodayCalories {
    val addsBurnt = settings.addsBurnt
    if (diary.isLoading || settings.isLoading || gym.isLoading) return TodayCalories(isLoading = true)
    val plan = gym.plans[gym.today]
    val burnt = when {
        // Just after midnight, one of them may still show yesterday.
        gym.hasFailed || gym.today != diary.today -> null
        plan == null || !plan.isStarted -> 0
        else -> plan.calories
    }
    if (diary.entries == null || addsBurnt == null || addsBurnt && burnt == null) return TodayCalories()
    val eaten = diary.total
    return TodayCalories(
        calories = CaloriesLeft(target, eaten.calories.roundToInt(), burnt ?: 0, addsBurnt),
        eaten = eaten,
        knowsBurnt = burnt != null,
    )
}

private enum class CaloriesDialog { Target, Burnt }

@Composable
fun CaloriesCard(
    today: TodayCalories,
    plan: CaloriePlan,
    profile: Profile,
    settings: CalorieSettingsState,
    onAddsBurntChange: (Boolean) -> Unit,
    onAddFood: () -> Unit,
    onOpenGym: () -> Unit,
) {
    var dialog by rememberSaveable { mutableStateOf<CaloriesDialog?>(null) }
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val calories = today.calories
            when {
                today.isLoading -> Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                calories == null || today.eaten == null -> FormError(R.string.calories_error_load)
                else -> {
                    Ring(calories)
                    Row {
                        Number(R.string.calories_target, stringResource(R.string.calories_number, plan.target))
                        Number(R.string.calories_eaten, stringResource(R.string.calories_number, calories.eaten))
                        Number(
                            R.string.calories_burnt,
                            if (today.knowsBurnt) stringResource(R.string.calories_number, calories.burnt) else "–",
                        )
                    }
                    HorizontalDivider()
                    Row {
                        Number(R.string.macro_protein, grams(today.eaten.protein))
                        Number(R.string.macro_carbs, grams(today.eaten.carbs))
                        Number(R.string.macro_fat, grams(today.eaten.fat))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onAddFood, Modifier.weight(1f)) { Text(stringResource(R.string.food_add)) }
                FilledTonalButton(onOpenGym, Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_open_workout))
                }
            }
            if (plan.isLimited) {
                Text(
                    text = limitText(plan, profile.goal, profile.units),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton({ dialog = CaloriesDialog.Target }) { Text(stringResource(R.string.calories_how)) }
                settings.addsBurnt?.let { addsBurnt ->
                    TextButton({ dialog = CaloriesDialog.Burnt }) {
                        Text(
                            stringResource(
                                if (addsBurnt) R.string.calories_burnt_added else R.string.calories_burnt_not_added,
                            ),
                        )
                    }
                }
            }
        }
    }
    when (dialog) {
        CaloriesDialog.Target -> TargetDialog(plan, profile.goal, profile.units, onClose = { dialog = null })
        CaloriesDialog.Burnt ->
            BurntDialog(settings, profile.activityLevel, onAddsBurntChange, onClose = { dialog = null })
        null -> Unit
    }
}

/** Fills up with what was eaten. Eating more than the target isn't shown as something bad. */
@Composable
private fun Ring(calories: CaloriesLeft) {
    // Fills up when the screen opens, and moves on when food is added.
    val filled = remember { Animatable(0f) }
    LaunchedEffect(calories.progress) { filled.animateTo(calories.progress, tween(900, easing = FastOutSlowInEasing)) }
    val progress = filled.value
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.secondaryContainer
    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(16.dp.toPx(), cap = StrokeCap.Round)
            val corner = Offset(stroke.width / 2, stroke.width / 2)
            val area = Size(size.width - stroke.width, size.height - stroke.width)
            drawArc(track, 0f, 360f, useCenter = false, corner, area, style = stroke)
            // A round end would show a dot even when nothing was eaten.
            if (progress > 0) drawArc(color, -90f, 360 * progress, useCenter = false, corner, area, style = stroke)
        }
        Column(
            // Read out as one item.
            modifier = Modifier
                .padding(28.dp)
                .semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.calories_number, calories.left.absoluteValue),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                text = stringResource(if (calories.left < 0) R.string.calories_over else R.string.calories_left),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RowScope.Number(@StringRes label: Int, value: String) {
    Column(
        modifier = Modifier
            .weight(1f)
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            stringResource(label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun grams(value: Double) = stringResource(R.string.macro_grams, value.roundToInt())

@Composable
private fun BurntDialog(
    settings: CalorieSettingsState,
    activityLevel: ActivityLevel,
    onChange: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClose) { Text(stringResource(R.string.ok)) } },
        title = { Text(stringResource(R.string.calories_burnt_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(settings.addsBurnt == true, role = Role.Switch, onValueChange = onChange)
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.calories_burnt_switch),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = settings.addsBurnt == true, onCheckedChange = null)
                }
                FormError(settings.error)
                Text(stringResource(R.string.calories_burnt_what))
                Text(
                    stringResource(
                        if (activityLevel == ActivityLevel.Sitting) {
                            R.string.calories_burnt_sitting
                        } else {
                            R.string.calories_burnt_active
                        },
                        stringResource(activityLevel.texts().first),
                    ),
                )
                Text(stringResource(R.string.calories_burnt_estimate), style = MaterialTheme.typography.bodySmall)
            }
        },
    )
}
