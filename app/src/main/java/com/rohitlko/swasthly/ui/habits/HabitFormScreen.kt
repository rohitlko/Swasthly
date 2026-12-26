package com.rohitlko.swasthly.ui.habits

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.habits.HABIT_TARGET_RANGE
import com.rohitlko.swasthly.data.habits.HabitColor
import com.rohitlko.swasthly.data.habits.HabitDetails
import com.rohitlko.swasthly.data.habits.HabitIcon
import com.rohitlko.swasthly.data.habits.HabitType
import com.rohitlko.swasthly.data.habits.MAX_HABIT_DESCRIPTION_LENGTH
import com.rohitlko.swasthly.data.habits.MAX_HABIT_NAME_LENGTH
import com.rohitlko.swasthly.data.habits.MAX_HABIT_UNIT_LENGTH
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppPage
import java.time.DayOfWeek

/** Adds a habit, or edits the one with [habitId]. Uses the habits page's own [viewModel], so the habit is already loaded. */
@Composable
fun HabitFormScreen(habitId: String?, onBack: () -> Unit, viewModel: HabitsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val habit = state.habits?.find { it.id == habitId }
    if (habitId != null && habit == null) {
        AppPage(stringResource(R.string.habits_edit), onBack) { padding ->
            Column(
                Modifier
                    .padding(padding)
                    .padding(16.dp),
            ) { HabitsNotShown(state.isLoading) }
        }
        return
    }
    HabitFormContent(
        original = habit?.habit?.details,
        onSave = {
            viewModel.save(habitId, it)
            onBack()
        },
        onBack = onBack,
    )
}

private class Idea(@StringRes val name: Int, val icon: HabitIcon)

private val BUILD_IDEAS = listOf(
    Idea(R.string.habit_idea_walk, HabitIcon.Walk),
    Idea(R.string.habit_idea_meditate, HabitIcon.Meditate),
    Idea(R.string.habit_idea_read, HabitIcon.Read),
    Idea(R.string.habit_idea_sleep, HabitIcon.Sleep),
)

private val QUIT_IDEAS = listOf(
    Idea(R.string.habit_idea_smoking, HabitIcon.NoSmoking),
    Idea(R.string.habit_idea_sugar, HabitIcon.NoAlcohol),
    Idea(R.string.habit_idea_phone, HabitIcon.NoPhone),
    Idea(R.string.habit_idea_coffee, HabitIcon.Coffee),
)

@Composable
fun HabitFormContent(original: HabitDetails?, onSave: (HabitDetails) -> Unit, onBack: () -> Unit) {
    val start = remember { original ?: HabitDetails(name = "", weekdays = DayOfWeek.entries.toSet()) }
    var name by rememberSaveable { mutableStateOf(start.name) }
    var description by rememberSaveable { mutableStateOf(start.description) }
    var icon by rememberSaveable { mutableStateOf(start.icon) }
    var color by rememberSaveable { mutableStateOf(start.color) }
    var type by rememberSaveable { mutableStateOf(start.type) }
    var hasTarget by rememberSaveable { mutableStateOf(start.target != null) }
    var target by rememberSaveable { mutableStateOf(start.target?.toString().orEmpty()) }
    var unit by rememberSaveable { mutableStateOf(start.unit) }
    var weekdays by rememberSaveable { mutableStateOf(start.weekdays) }
    var showsErrors by rememberSaveable { mutableStateOf(false) }
    var asksToLeave by rememberSaveable { mutableStateOf(false) }

    val targetNumber = target.toIntOrNull()?.takeIf { it in HABIT_TARGET_RANGE }
    val details = HabitDetails(
        name = name.trim(),
        weekdays = weekdays,
        description = description.trim(),
        icon = icon,
        color = color,
        type = type,
        target = targetNumber.takeIf { hasTarget },
        unit = if (hasTarget) unit.trim() else "",
    )
    val isTargetWrong = hasTarget && targetNumber == null
    val isChanged = details != start || isTargetWrong
    val leave = { if (isChanged) asksToLeave = true else onBack() }
    BackHandler(enabled = isChanged) { asksToLeave = true }

    HabitTheme(color) {
        AppPage(
            title = stringResource(if (original == null) R.string.habits_new_title else R.string.habits_edit),
            onBack = leave,
            bottomBar = {
                SaveBar {
                    if (name.isBlank() || weekdays.isEmpty() || isTargetWrong) showsErrors = true else onSave(details)
                }
            },
        ) { padding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    IconSection(icon) { icon = it }
                    Section(R.string.habits_name) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.take(MAX_HABIT_NAME_LENGTH) },
                            label = { Text(stringResource(R.string.habits_name_label)) },
                            isError = showsErrors && name.isBlank(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (showsErrors && name.isBlank()) FormError(R.string.habits_error_name)
                        if (original == null) {
                            Ideas(if (type == HabitType.Build) BUILD_IDEAS else QUIT_IDEAS) { text, itsIcon ->
                                name = text
                                icon = itsIcon
                            }
                        }
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it.take(MAX_HABIT_DESCRIPTION_LENGTH) },
                            label = { Text(stringResource(R.string.habits_description)) },
                            maxLines = 3,
                            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Section(R.string.habits_color) { Colors(color) { color = it } }
                    Section(R.string.habits_type) {
                        Choice(
                            first = R.string.habits_build,
                            second = R.string.habits_quit,
                            isSecond = type == HabitType.Quit,
                        ) { type = if (it) HabitType.Quit else HabitType.Build }
                        Note(if (type == HabitType.Build) R.string.habits_build_note else R.string.habits_quit_note)
                    }
                    Section(R.string.habits_target) {
                        val isBuild = type == HabitType.Build
                        Choice(
                            first = if (isBuild) R.string.habits_target_tick else R.string.habits_target_avoid,
                            second = if (isBuild) R.string.habits_target_amount else R.string.habits_target_limit,
                            isSecond = hasTarget,
                        ) { hasTarget = it }
                        AnimatedVisibility(hasTarget) {
                            TargetFields(
                                isBuild = isBuild,
                                target = target,
                                unit = unit,
                                showsError = showsErrors && isTargetWrong,
                                onTarget = { target = it },
                                onUnit = { unit = it },
                            )
                        }
                    }
                    Section(R.string.habits_days) {
                        Weekdays(weekdays) { weekdays = it }
                        if (showsErrors && weekdays.isEmpty()) FormError(R.string.habits_error_days)
                    }
                }
            }
        }
    }

    if (asksToLeave) {
        AlertDialog(
            onDismissRequest = { asksToLeave = false },
            title = { Text(stringResource(R.string.habits_leave_title)) },
            text = { Text(stringResource(R.string.habits_leave_text)) },
            confirmButton = { TextButton(onBack) { Text(stringResource(R.string.habits_leave_button)) } },
            dismissButton = {
                TextButton({ asksToLeave = false }) { Text(stringResource(R.string.habits_leave_stay)) }
            },
        )
    }
}

/** Always on screen, also above the keyboard. */
@Composable
private fun SaveBar(onSave: () -> Unit) = Surface {
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Button(
            onSave,
            Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .height(52.dp),
        ) { Text(stringResource(R.string.profile_save), style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun Section(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }

@Composable
private fun Note(@StringRes text: Int) = Text(
    stringResource(text),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun IconSection(icon: HabitIcon, onChange: (HabitIcon) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val label = stringResource(R.string.habits_icon_choose, stringResource(icon.label))
        HabitIconTile(
            icon,
            96.dp,
            Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button) { isOpen = !isOpen }
                .semantics { contentDescription = label },
            CircleShape,
        )
        TextButton({ isOpen = !isOpen }) {
            Text(stringResource(if (isOpen) R.string.habits_icon_close else R.string.habits_icon_open))
        }
        AnimatedVisibility(isOpen) {
            Column {
                HabitIcon.entries.chunked(6).forEach { row ->
                    Row {
                        row.forEach { option ->
                            IconOption(option, option == icon, Modifier.weight(1f)) {
                                onChange(option)
                                isOpen = false
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconOption(icon: HabitIcon, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.padding(vertical = 3.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (isSelected) colors.primary else colors.surfaceContainer)
                .selectable(isSelected, role = Role.RadioButton, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(icon.drawable),
                stringResource(icon.label),
                Modifier.size(24.dp),
                if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Ideas(ideas: List<Idea>, onChoose: (name: String, icon: HabitIcon) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ideas.forEach { idea ->
            val text = stringResource(idea.name)
            SuggestionChip(onClick = { onChoose(text, idea.icon) }, label = { Text(text) })
        }
    }

@Composable
private fun Colors(selected: HabitColor, onChange: (HabitColor) -> Unit) = Column {
    // The normal colours, not this page's own: teal would look like the chosen one.
    val scheme = LocalAppColors.current
    HabitColor.entries.chunked(6).forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEach { color ->
                val main = color.main(scheme)
                val label = stringResource(color.label)
                val isSelected = color == selected
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .selectable(isSelected, role = Role.RadioButton) { onChange(color) }
                            .semantics { contentDescription = label }
                            .then(if (isSelected) Modifier.border(2.5.dp, main, CircleShape) else Modifier)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(main),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(painterResource(R.drawable.ic_check), null, Modifier.size(20.dp), scheme.of(color).onPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Choice(@StringRes first: Int, @StringRes second: Int, isSecond: Boolean, onChange: (Boolean) -> Unit) =
    SingleChoiceSegmentedButtonRow(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        listOf(first, second).forEachIndexed { index, text ->
            SegmentedButton(
                selected = isSecond == (index == 1),
                onClick = { onChange(index == 1) },
                shape = SegmentedButtonDefaults.itemShape(index, 2),
                modifier = Modifier.fillMaxHeight(),
                icon = {},
            ) { Text(stringResource(text)) }
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TargetFields(
    isBuild: Boolean,
    target: String,
    unit: String,
    showsError: Boolean,
    onTarget: (String) -> Unit,
    onUnit: (String) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = target,
            onValueChange = { new -> onTarget(new.filter { it in '0'..'9' }.take(5)) },
            label = { Text(stringResource(if (isBuild) R.string.habits_target_number else R.string.habits_limit_number)) },
            isError = showsError,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = unit,
            onValueChange = { onUnit(it.take(MAX_HABIT_UNIT_LENGTH)) },
            label = { Text(stringResource(R.string.habits_unit)) },
            singleLine = true,
            modifier = Modifier.weight(1.4f),
        )
    }
    if (showsError) FormError(R.string.habits_error_target)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        stringArrayResource(if (isBuild) R.array.habits_units_build else R.array.habits_units_quit).forEach {
            SuggestionChip(onClick = { onUnit(it) }, label = { Text(it) })
        }
    }
    Note(if (isBuild) R.string.habits_target_note else R.string.habits_limit_note)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Weekdays(weekdays: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val isEveryDay = weekdays.size == DayOfWeek.entries.size
        FilterChip(
            selected = isEveryDay,
            onClick = { onChange(if (isEveryDay) emptySet() else DayOfWeek.entries.toSet()) },
            label = { Text(stringResource(R.string.habits_every_day)) },
        )
        weekInOrder().forEach { day ->
            FilterChip(
                selected = day in weekdays,
                onClick = { onChange(if (day in weekdays) weekdays - day else weekdays + day) },
                label = { Text(day.shortName()) },
            )
        }
    }
