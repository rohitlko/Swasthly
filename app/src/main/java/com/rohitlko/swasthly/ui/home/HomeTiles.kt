package com.rohitlko.swasthly.ui.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.domain.current
import com.rohitlko.swasthly.domain.hasReachedTarget
import com.rohitlko.swasthly.domain.suggestedWaterGoalMl
import com.rohitlko.swasthly.domain.total
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.shrinkWhenPressed
import com.rohitlko.swasthly.ui.food.ShareBar
import com.rohitlko.swasthly.ui.gym.GymState
import com.rohitlko.swasthly.ui.gym.GymViewModel
import com.rohitlko.swasthly.ui.habits.HabitsState
import com.rohitlko.swasthly.ui.habits.HabitsViewModel
import com.rohitlko.swasthly.ui.profile.showWeight
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.TileColors
import com.rohitlko.swasthly.ui.theme.isDarkTheme
import com.rohitlko.swasthly.ui.water.WaterState
import com.rohitlko.swasthly.ui.water.WaterViewModel
import com.rohitlko.swasthly.ui.water.amountText
import com.rohitlko.swasthly.ui.weight.WeightState
import com.rohitlko.swasthly.ui.weight.WeightViewModel
import com.rohitlko.swasthly.ui.weight.dayText
import com.rohitlko.swasthly.ui.weight.weightText


/** Water, habits, workout and weight at a glance. Each one opens its page. */
@Composable
fun TilesSection(
    profile: Profile,
    onOpenWater: () -> Unit,
    onOpenHabits: () -> Unit,
    onOpenGym: () -> Unit,
    onOpenWeight: () -> Unit,
    waterViewModel: WaterViewModel = hiltViewModel(),
    habitsViewModel: HabitsViewModel = hiltViewModel(),
    gymViewModel: GymViewModel = hiltViewModel(),
    weightViewModel: WeightViewModel = hiltViewModel(),
) {
    val water by waterViewModel.state.collectAsStateWithLifecycle()
    val habits by habitsViewModel.state.collectAsStateWithLifecycle()
    val gym by gymViewModel.state.collectAsStateWithLifecycle()
    val weight by weightViewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(waterViewModel, weightViewModel) {
        waterViewModel.refreshDay()
        weightViewModel.refreshDay()
        onPauseOrDispose { }
    }
    HomeTiles(water, habits, gym, weight, profile, onOpenWater, onOpenHabits, onOpenGym, onOpenWeight)
}

private class Tile(
    @param:StringRes val name: Int,
    @param:DrawableRes val icon: Int,
    val colors: TileColors,
    val fact: Fact,
    val onOpen: () -> Unit,
)

/** What a tile says. A dash while it isn't known. */
private class Fact(val value: String, val detail: String = "", val progress: Float? = null)

@Composable
fun HomeTiles(
    water: WaterState,
    habits: HabitsState,
    gym: GymState,
    weight: WeightState,
    profile: Profile,
    onOpenWater: () -> Unit,
    onOpenHabits: () -> Unit,
    onOpenGym: () -> Unit,
    onOpenWeight: () -> Unit,
) {
    val colors = if (isDarkTheme()) DarkTiles else LightTiles
    val tiles = listOf(
        Tile(R.string.home_water, R.drawable.ic_habit_water, colors.water, waterFact(water, profile), onOpenWater),
        Tile(R.string.home_habits, R.drawable.ic_habit, colors.habits, habitsFact(habits), onOpenHabits),
        Tile(R.string.home_workout, R.drawable.ic_gym, colors.workout, workoutFact(gym), onOpenGym),
        Tile(R.string.home_weight, R.drawable.ic_scale, colors.weight, weightFact(weight, profile), onOpenWeight),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints {
            // Two by two with large text or on a narrow phone.
            val inRow = if (LocalDensity.current.fontScale > 1.15f || maxWidth < 330.dp) 2 else 4
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.chunked(inRow).forEach { row ->
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach {
                            TileCard(
                                it,
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }
        // From the + button, whose window is closed by then.
        FormError(water.error)
        FormError(weight.error)
    }
}

@Composable
private fun TileCard(tile: Tile, modifier: Modifier) {
    val touches = remember { MutableInteractionSource() }
    val colors = tile.colors
    Column(
        modifier
            .shrinkWhenPressed(touches)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.background)
            .clickable(touches, ripple(), role = Role.Button, onClick = tile.onOpen)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(tile.icon), contentDescription = null, Modifier.size(28.dp), colors.content)
        Text(stringResource(tile.name), style = MaterialTheme.typography.labelMedium, color = colors.content)
        Text(
            tile.fact.value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        if (tile.fact.detail.isNotEmpty()) {
            Text(
                tile.fact.detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        tile.fact.progress?.let { ShareBar(it, colors.content, Modifier.padding(top = 2.dp)) }
    }
}

private val Unknown = Fact("–")

@Composable
private fun waterFact(state: WaterState, profile: Profile): Fact {
    val total = state.totalMl ?: return Unknown
    val goal = state.customGoalMl ?: suggestedWaterGoalMl(profile.weightKg)
    return Fact(
        amountText(total, profile.units),
        stringResource(R.string.home_of, amountText(goal, profile.units)),
        total / goal.toFloat(),
    )
}

@Composable
private fun habitsFact(state: HabitsState): Fact {
    val habits = state.habits ?: return Unknown
    val planned = habits.filter { it.isPlanned }
    val done = planned.count { it.isDone }
    return when {
        habits.isEmpty() -> Fact(stringResource(R.string.home_add_one))
        planned.isEmpty() -> Fact(stringResource(R.string.home_none_today))
        else -> Fact(
            stringResource(R.string.home_done, done, planned.size),
            stringResource(R.string.home_done_word),
            done / planned.size.toFloat(),
        )
    }
}

@Composable
private fun workoutFact(state: GymState): Fact {
    if (state.isLoading || state.hasFailed) return Unknown
    val plan = state.plans[state.today]
    return when {
        plan == null -> Fact(stringResource(R.string.home_plan_week))
        plan.isRest -> Fact(stringResource(R.string.gym_rest_title))
        else -> Fact(
            plan.name,
            if (plan.isComplete) stringResource(R.string.home_all_done)
            else stringResource(R.string.home_part_done, plan.doneCount, plan.exercises.size),
            plan.doneCount / plan.exercises.size.toFloat(),
        )
    }
}

@Composable
private fun weightFact(state: WeightState, profile: Profile): Fact {
    if (state.entries == null) return Unknown
    val latest = state.latest ?: return Fact(stringResource(R.string.home_weigh_in))
    return Fact(
        weightText(showWeight(latest.weightKg, profile.units), profile.units),
        when {
            profile.hasReachedTarget(latest.weightKg) -> stringResource(R.string.home_target_reached)
            state.isDoneToday -> stringResource(R.string.home_weighed_today)
            else -> dayText(latest.day)
        },
    )
}
