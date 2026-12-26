package com.rohitlko.swasthly.ui.home

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.domain.CaloriePlan
import com.rohitlko.swasthly.domain.CaloriesLeft
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.calculateCaloriePlan
import com.rohitlko.swasthly.domain.current
import com.rohitlko.swasthly.domain.macroShares
import com.rohitlko.swasthly.domain.total
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.food.DiaryState
import com.rohitlko.swasthly.ui.food.DiaryViewModel
import com.rohitlko.swasthly.ui.food.ShareBar
import com.rohitlko.swasthly.ui.food.macroColors
import com.rohitlko.swasthly.ui.gym.GymState
import com.rohitlko.swasthly.ui.gym.GymViewModel
import com.rohitlko.swasthly.ui.profile.texts
import com.rohitlko.swasthly.ui.theme.DarkHero
import com.rohitlko.swasthly.ui.theme.HeroMint
import com.rohitlko.swasthly.ui.theme.LightHero
import com.rohitlko.swasthly.ui.theme.isDarkTheme
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/** Today's calories: eaten, target, what's left and burnt. Shares its data with the cards below. */
@Composable
fun CaloriesSection(
    profile: Profile,
    onOpenNutrition: (LocalDate) -> Unit,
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
        onOpenNutrition = { onOpenNutrition(diary.today) },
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
    onOpenNutrition: () -> Unit,
) {
    var dialog by rememberSaveable { mutableStateOf<CaloriesDialog?>(null) }
    val hero = if (isDarkTheme()) DarkHero else LightHero
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(hero.top, hero.bottom))),
        ) {
            val calories = today.calories
            if (calories == null || today.eaten == null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 190.dp)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (today.isLoading) CircularProgressIndicator(color = Color.White)
                    else Text(stringResource(R.string.calories_error_load), color = Color.White, textAlign = TextAlign.Center)
                }
            } else {
                val numbers = @Composable { modifier: Modifier ->
                    Numbers(today, calories, settings, modifier) { dialog = it }
                }
                // Large text needs the whole width.
                if (LocalDensity.current.fontScale > 1.2f) {
                    Column(
                        Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Ring(calories, 184.dp, onOpenNutrition)
                        numbers(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        Modifier.padding(20.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Ring(calories, 148.dp, onOpenNutrition)
                        numbers(Modifier.weight(1f))
                    }
                }
                MacroStrip(today.eaten, onOpenNutrition)
            }
        }
        if (plan.isLimited) {
            Text(
                text = limitText(plan, profile.goal, profile.units),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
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
private fun Ring(calories: CaloriesLeft, size: Dp, onClick: () -> Unit) {
    // Fills up when the screen opens, and moves on when food is added.
    val filled = remember { Animatable(0f) }
    LaunchedEffect(calories.progress) { filled.animateTo(calories.progress, tween(1_100, easing = FastOutSlowInEasing)) }
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClickLabel = stringResource(R.string.nutrition_all), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val line = 14.dp.toPx()
            val corner = Offset(line / 2, line / 2)
            val area = Size(this.size.width - line, this.size.height - line)
            drawArc(Color.White.copy(alpha = 0.18f), 0f, 360f, false, corner, area, style = Stroke(line))
            // A round end would show a dot even when nothing was eaten.
            if (filled.value > 0) {
                drawArc(
                    Brush.verticalGradient(listOf(Color.White, HeroMint)), -90f, 360 * filled.value, false, corner, area,
                    style = Stroke(line, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(R.string.calories_number, countingTo(calories.eaten, startsAtZero = true)),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
            Text(stringResource(R.string.calories_eaten), style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}

@Composable
private fun Numbers(
    today: TodayCalories,
    calories: CaloriesLeft,
    settings: CalorieSettingsState,
    modifier: Modifier,
    onOpen: (CaloriesDialog) -> Unit,
) = Column(modifier) {
    HeroRow(stringResource(R.string.calories_how), { onOpen(CaloriesDialog.Target) }) {
        Text(
            stringResource(R.string.calories_number, calories.target),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(stringResource(R.string.calories_target), style = MaterialTheme.typography.labelLarge)
    }
    HorizontalDivider(color = Color.White.copy(alpha = 0.25f))
    Column(
        Modifier
            .padding(vertical = 8.dp)
            // Read out as one item.
            .semantics(mergeDescendants = true) {},
    ) {
        Text(
            stringResource(R.string.calories_number, countingTo(calories.left.absoluteValue, startsAtZero = true)),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
        )
        Text(
            stringResource(if (calories.left < 0) R.string.calories_over else R.string.calories_left),
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
        )
    }
    HorizontalDivider(color = Color.White.copy(alpha = 0.25f))
    HeroRow(stringResource(R.string.calories_burnt_title), { onOpen(CaloriesDialog.Burnt) }) {
        val burnt = if (today.knowsBurnt) stringResource(R.string.calories_number, calories.burnt) else "–"
        Text(
            stringResource(if (settings.addsBurnt == true) R.string.home_burnt_added else R.string.home_burnt_not_added, burnt),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** The arrow shows that it opens something. */
@Composable
private fun HeroRow(action: String, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Row(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClickLabel = action, role = Role.Button, onClick = onClick)
        .heightIn(min = 48.dp)
        .padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Column(Modifier.weight(1f), content = content)
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, Modifier.size(20.dp))
    }
}

/** Protein, carbs and fat, each with its share of the calories. */
@Composable
private fun MacroStrip(eaten: Nutrients, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val colors = macroColors()
    val shares = eaten.macroShares()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(if (isDarkTheme()) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest)
            .clickable(onClickLabel = stringResource(R.string.nutrition_all), onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        MacroPart(R.string.macro_protein, eaten.protein, shares?.protein, colors.protein)
        MacroPart(R.string.macro_carbs, eaten.carbs, shares?.carbs, colors.carbs)
        MacroPart(R.string.macro_fat, eaten.fat, shares?.fat, colors.fat)
    }
}

@Composable
private fun RowScope.MacroPart(@StringRes name: Int, grams: Double, share: Int?, color: Color) = Column(
    Modifier.weight(1f),
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    val scheme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            stringResource(name),
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurface,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(9.sp, MaterialTheme.typography.labelLarge.fontSize),
        )
    }
    Text(
        stringResource(R.string.macro_grams, countingTo(grams.roundToInt(), startsAtZero = true)),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = scheme.onSurface,
    )
    Text(
        share?.let { stringResource(R.string.habits_percent, it) }.orEmpty(),
        style = MaterialTheme.typography.labelMedium,
        color = scheme.onSurfaceVariant,
    )
    ShareBar((share ?: 0) / 100f, color)
}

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
