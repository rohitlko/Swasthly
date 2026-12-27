package com.rohitlko.swasthly.ui.profile

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Sex
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.next
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.SubmitButton
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.Stepper
import com.rohitlko.swasthly.ui.components.TickMark
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.components.shrinkWhenPressed
import com.rohitlko.swasthly.ui.components.slideInTime
import com.rohitlko.swasthly.ui.progress.format
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Used both for the first setup and for editing later.
 * [exitText] is the button that leaves the form: log out during setup, cancel while editing.
 */
@Composable
fun ProfileFormScreen(
    userId: String,
    viewModel: ProfileFormViewModel,
    @StringRes exitText: Int,
    onExit: () -> Unit,
    onSaved: () -> Unit = {},
    onDelete: (() -> Unit)? = null,
) {
    val state = viewModel.state

    LaunchedEffect(state.isSaved) { if (state.isSaved) onSaved() }
    BackHandler(enabled = state.canGoBack) { viewModel.back() }

    AppPage(
        title = stringResource(if (state.onlyPage == null) R.string.profile_form_title else R.string.home_edit_profile),
        onBack = when {
            state.canGoBack -> { { viewModel.back(); Unit } }
            state.onlyPage != null -> onExit
            else -> null
        },
        actions = {
            // When editing, the arrow already leaves.
            if (state.onlyPage == null) TextButton(onExit, enabled = !state.isSaving) { Text(stringResource(exitText)) }
        },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (state.onlyPage == null) Steps(state.page)
            AnimatedContent(
                state.page,
                Modifier
                    .weight(1f)
                    .widthIn(max = 480.dp),
                transitionSpec = { slideInTime(isLater = targetState > initialState) },
                label = "page",
            ) { page ->
                // A new page starts scrolled to the top.
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (page) {
                        ProfilePage.AboutYou -> AboutYouPage(state, viewModel)
                        ProfilePage.Body -> BodyPage(state, viewModel)
                        ProfilePage.Goal -> GoalPage(state, viewModel)
                    }
                    if (onDelete != null && page == ProfilePage.AboutYou) {
                        TextButton(onDelete, Modifier.align(Alignment.CenterHorizontally), enabled = !state.isSaving) {
                            Text(stringResource(R.string.delete_title))
                        }
                    }
                }
            }
            BottomBar(state, viewModel.calorieTarget()) { viewModel.next(userId) }
        }
    }
}

/** How far along a new user is. */
@Composable
private fun Steps(page: ProfilePage) {
    val spoken = stringResource(R.string.profile_step, page.ordinal + 1, ProfilePage.entries.size)
    Row(
        Modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ProfilePage.entries.forEach {
            val color by animateColorAsState(
                MaterialTheme.colorScheme.run { if (it <= page) primary else secondaryContainer }, tween(350), label = "step",
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

/** Always in view, with the calorie target following every choice. */
@Composable
private fun BottomBar(state: ProfileFormState, calories: Int?, onNext: () -> Unit) = Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
) {
    Column(
        Modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(calories != null) {
            // Stays while it folds away.
            val last = remember { intArrayOf(0) }
            val shown = calories?.also { last[0] = it } ?: last[0]
            FlowRow(
                // Read out as one item.
                Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.calories_number, countingTo(shown)),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    stringResource(R.string.profile_calories_a_day),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        FormError(state.saveError)
        SubmitButton(
            text = if (state.isLast) R.string.profile_save else R.string.profile_next,
            isLoading = state.isSaving,
            onClick = onNext,
        )
    }
}

@Composable
private fun AboutYouPage(state: ProfileFormState, viewModel: ProfileFormViewModel) {
    Title(R.string.profile_about_title)
    Text(stringResource(R.string.profile_about_explanation), color = MaterialTheme.colorScheme.onSurfaceVariant)
    OutlinedTextField(
        value = state.firstName,
        onValueChange = viewModel::onFirstNameChange,
        label = { Text(stringResource(R.string.profile_first_name)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Done,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    BirthDateField(state.birthDate, viewModel::onBirthDateChange)
    FormError(state.errors[ProfileField.BirthDate])

    Label(R.string.profile_sex)
    // Drawn as text, not as a colourful emoji.
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BigChoice("\u2640\uFE0E", R.string.profile_female, state.sex == Sex.Female, Modifier.weight(1f)) {
            viewModel.onSexChange(Sex.Female)
        }
        BigChoice("\u2642\uFE0E", R.string.profile_male, state.sex == Sex.Male, Modifier.weight(1f)) {
            viewModel.onSexChange(Sex.Male)
        }
    }
    FormError(state.errors[ProfileField.Sex])
    Text(
        stringResource(R.string.profile_sex_explanation),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun BigChoice(sign: String, @StringRes name: Int, isSelected: Boolean, modifier: Modifier, onSelect: () -> Unit) = Column(
    modifier.choice(isSelected, onSelect),
    verticalArrangement = Arrangement.spacedBy(2.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(
        sign,
        Modifier.clearAndSetSemantics { },
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.primary,
    )
    Text(stringResource(name), fontWeight = FontWeight.SemiBold)
}

/** A card to choose, with a teal border once it's chosen. */
@Composable
private fun Modifier.choice(isSelected: Boolean, onSelect: () -> Unit): Modifier {
    val scheme = MaterialTheme.colorScheme
    val touches = remember { MutableInteractionSource() }
    val background by animateColorAsState(if (isSelected) scheme.primaryContainer else scheme.surfaceContainer, label = "background")
    val border by animateColorAsState(if (isSelected) scheme.primary else Color.Transparent, label = "border")
    return shrinkWhenPressed(touches, 0.97f)
        .fillMaxWidth()
        .clip(CardShape)
        .background(background)
        .border(2.dp, border, CardShape)
        .selectable(isSelected, touches, ripple(), role = Role.RadioButton, onClick = onSelect)
        .padding(16.dp)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthDateField(value: LocalDate?, onChange: (LocalDate) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(role = Role.Button) { isOpen = true }
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_calendar), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
            if (value == null) {
                stringResource(R.string.profile_birth_date)
            } else {
                stringResource(
                    R.string.profile_birth_date_value,
                    value.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                )
            },
            Modifier.weight(1f),
        )
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (isOpen) {
        // The date picker works in UTC, so convert with UTC or the day can shift by one.
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = value?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            yearRange = 1900..LocalDate.now().year,
            initialDisplayMode = DisplayMode.Input, // Typing beats scrolling back 30 years.
        )
        DatePickerDialog(
            onDismissRequest = { isOpen = false },
            confirmButton = {
                TextButton(
                    enabled = picker.selectedDateMillis != null,
                    onClick = {
                        picker.selectedDateMillis?.let {
                            onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        isOpen = false
                    },
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.cancel)) }
            },
        ) {
            DatePicker(state = picker)
        }
    }
}

@Composable
private fun BodyPage(state: ProfileFormState, viewModel: ProfileFormViewModel) {
    Title(R.string.profile_body_title)
    Chips(
        options = Units.entries,
        selected = state.units,
        onSelect = viewModel::onUnitsChange,
        text = {
            stringResource(if (it == Units.Metric) R.string.profile_metric else R.string.profile_imperial)
        },
    )
    val isMetric = state.units == Units.Metric
    if (isMetric) {
        Stepper(stringResource(R.string.profile_height_cm), state.heightCm, 1.0, 0.0, 170.0, viewModel::onHeightCmChange)
    } else {
        Stepper(stringResource(R.string.profile_height_ft), state.heightFeet, 1.0, 0.0, 5.0, viewModel::onHeightFeetChange)
        Stepper(stringResource(R.string.profile_height_in), state.heightInches, 1.0, 0.0, null, viewModel::onHeightInchesChange)
    }
    FormError(state.errors[ProfileField.Height])
    Stepper(
        stringResource(if (isMetric) R.string.profile_weight_kg else R.string.profile_weight_lb),
        state.weight, if (isMetric) 0.5 else 1.0, 0.0, if (isMetric) 70.0 else 155.0, viewModel::onWeightChange,
    )
    FormError(state.errors[ProfileField.Weight])
}

@Composable
private fun GoalPage(state: ProfileFormState, viewModel: ProfileFormViewModel) {
    Title(R.string.profile_goal_title)
    Label(R.string.profile_goal)
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
        Goal.entries.forEach { goal ->
            ChoiceRow(goal.icon(), goal.text(), null, state.goal == goal) { viewModel.onGoalChange(goal) }
        }
    }
    FormError(state.errors[ProfileField.Goal])

    if (state.paceOptionsKg.isNotEmpty()) {
        val isMetric = state.units == Units.Metric
        Stepper(
            stringResource(if (isMetric) R.string.profile_target_kg else R.string.profile_target_lb),
            state.targetWeight, if (isMetric) 0.5 else 1.0, 0.0, parseNumber(state.weight), viewModel::onTargetWeightChange,
        )
        FormError(state.errors[ProfileField.TargetWeight])
        Label(R.string.profile_pace)
        Chips(
            options = state.paceOptionsKg,
            selected = state.weeklyPaceKg,
            onSelect = viewModel::onWeeklyPaceChange,
            text = { paceText(it, state.units) },
        )
    }

    Label(R.string.profile_activity)
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
        ActivityLevel.entries.forEach { level ->
            val (name, description) = level.texts()
            ChoiceRow(level.icon(), name, description, state.activityLevel == level) {
                viewModel.onActivityLevelChange(level)
            }
        }
    }
    FormError(state.errors[ProfileField.Activity])
}

/** 0.25 kg is close to half a pound, so pounds are shown as 0.5, 1 and 1.5. */
@Composable
internal fun paceText(kg: Double, units: Units): String =
    if (units == Units.Metric) stringResource(R.string.profile_pace_kg, kg.toString())
    else stringResource(R.string.profile_pace_lb, formatNumber(kg * 2))

@Composable
private fun Title(@StringRes text: Int) = Text(
    stringResource(text),
    style = MaterialTheme.typography.headlineSmall,
    fontWeight = FontWeight.Bold,
    modifier = Modifier.semantics { heading() },
)

@Composable
private fun Label(@StringRes text: Int) =
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 8.dp),
    )

@Composable
private fun <T> Chips(
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    text: @Composable (T) -> String,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(text(option)) },
            )
        }
    }
}

@Composable
private fun ChoiceRow(
    @DrawableRes icon: Int,
    @StringRes name: Int,
    @StringRes description: Int?,
    isSelected: Boolean,
    onSelect: () -> Unit,
) = Row(
    Modifier.choice(isSelected, onSelect),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (isSelected) scheme.primary else scheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = if (isSelected) scheme.onPrimary else scheme.onSecondaryContainer,
            modifier = Modifier.size(24.dp),
        )
    }
    Column(Modifier.weight(1f)) {
        Text(stringResource(name), fontWeight = FontWeight.SemiBold)
        if (description != null) {
            Text(stringResource(description), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
    TickMark(if (isSelected) HabitDay.Done else HabitDay.Missed, Modifier.size(26.dp))
}

@DrawableRes
private fun ActivityLevel.icon(): Int = when (this) {
    ActivityLevel.Sitting -> R.drawable.ic_sitting
    ActivityLevel.Light -> R.drawable.ic_habit_walk
    ActivityLevel.Active -> R.drawable.ic_habit_run
    ActivityLevel.VeryActive -> R.drawable.ic_gym
}

@DrawableRes
private fun Goal.icon(): Int = when (this) {
    Goal.Lose -> R.drawable.ic_arrow_down
    Goal.Maintain -> R.drawable.ic_remove
    Goal.Gain -> R.drawable.ic_arrow_up
}

internal fun ActivityLevel.texts(): Pair<Int, Int> = when (this) {
    ActivityLevel.Sitting -> R.string.activity_sitting to R.string.activity_sitting_text
    ActivityLevel.Light -> R.string.activity_light to R.string.activity_light_text
    ActivityLevel.Active -> R.string.activity_active to R.string.activity_active_text
    ActivityLevel.VeryActive -> R.string.activity_very_active to R.string.activity_very_active_text
}

@StringRes
internal fun Goal.text(): Int = when (this) {
    Goal.Lose -> R.string.goal_lose
    Goal.Maintain -> R.string.goal_maintain
    Goal.Gain -> R.string.goal_gain
}
