package com.rohitlko.swasthly.ui.profile

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.data.settings.Appearance
import com.rohitlko.swasthly.domain.WayToGoal
import com.rohitlko.swasthly.domain.calculateCaloriePlan
import com.rohitlko.swasthly.domain.wayToGoal
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.heroBrush
import com.rohitlko.swasthly.ui.components.shrinkWhenPressed
import com.rohitlko.swasthly.ui.food.ConfirmDialog
import com.rohitlko.swasthly.ui.gym.locale
import com.rohitlko.swasthly.ui.home.TargetDialog
import com.rohitlko.swasthly.ui.progress.format
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.HeroMint
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.TileColors
import com.rohitlko.swasthly.ui.theme.isDarkTheme
import com.rohitlko.swasthly.ui.weight.weightText
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** The pages that open from the profile. */
class ProfileLinks(
    val onEdit: (ProfilePage) -> Unit,
    val onWater: () -> Unit,
    val onReminders: () -> Unit,
    val onPrivacy: () -> Unit,
    val onPhotoCredits: () -> Unit,
    val onDeleteAccount: () -> Unit,
    val onLogOut: () -> Unit,
    val onBack: () -> Unit,
)

@Composable
fun ProfileScreen(email: String, profile: Profile, links: ProfileLinks, viewModel: ProfileViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProfileContent(state, email, profile, links, viewModel::setAppearance) { viewModel.setUnits(profile, it) }
}

private enum class ProfileDialog { Calories, Appearance, Units, LogOut }

@Composable
fun ProfileContent(
    state: ProfileState,
    email: String,
    profile: Profile,
    links: ProfileLinks,
    onAppearance: (Appearance) -> Unit,
    onUnits: (Units) -> Unit,
) {
    var dialog by rememberSaveable { mutableStateOf<ProfileDialog?>(null) }
    val plan = calculateCaloriePlan(profile, state.today)
    val target = stringResource(R.string.calories_number, plan.target)
    val tiles = if (isDarkTheme()) DarkTiles else LightTiles
    val teal = MaterialTheme.colorScheme.run { TileColors(secondaryContainer, primary) }
    AppPage(stringResource(R.string.profile_title_page), links.onBack) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Entering(0) { HeroCard(state, email, profile) }
            Entering(1) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TileRow {
                        Tile(R.drawable.ic_height, R.string.profile_fact_height, heightText(profile), tiles.water) {
                            links.onEdit(ProfilePage.Body)
                        }
                        val age = ChronoUnit.YEARS.between(profile.birthDate, state.today).toInt()
                        Tile(R.drawable.ic_calendar, R.string.profile_fact_age, age.toString(), tiles.habits) {
                            links.onEdit(ProfilePage.AboutYou)
                        }
                    }
                    TileRow {
                        val activity = stringResource(profile.activityLevel.texts().first)
                        Tile(R.drawable.ic_habit_run, R.string.profile_fact_activity, activity, tiles.workout) {
                            links.onEdit(ProfilePage.Goal)
                        }
                        Tile(R.drawable.ic_lunch, R.string.profile_calories_a_day, target, tiles.weight) {
                            dialog = ProfileDialog.Calories
                        }
                    }
                }
            }
            FormError(state.error)
            Entering(2) {
                Group(R.string.profile_group_plan) {
                    Line(R.drawable.ic_person, R.string.profile_line_about, tiles.habits) { links.onEdit(ProfilePage.AboutYou) }
                    Line(R.drawable.ic_height, R.string.profile_line_body, tiles.water) { links.onEdit(ProfilePage.Body) }
                    Line(R.drawable.ic_habit_star, R.string.profile_line_goal, tiles.workout) { links.onEdit(ProfilePage.Goal) }
                    Line(R.drawable.ic_lunch, R.string.profile_line_calories, tiles.weight, target) { dialog = ProfileDialog.Calories }
                    Line(R.drawable.ic_habit_water, R.string.profile_line_water, tiles.water, onClick = links.onWater)
                }
            }
            Entering(3) {
                Group(R.string.profile_group_app) {
                    Line(R.drawable.ic_habit_alarm, R.string.reminders_title, tiles.workout, onClick = links.onReminders)
                    Line(
                        R.drawable.ic_appearance, R.string.profile_line_appearance, tiles.habits,
                        stringResource(state.appearance.text()),
                    ) { dialog = ProfileDialog.Appearance }
                    Line(R.drawable.ic_scale, R.string.profile_line_units, tiles.weight, stringResource(profile.units.text())) {
                        dialog = ProfileDialog.Units
                    }
                }
            }
            Entering(4) {
                Group(R.string.profile_group_help) {
                    Line(R.drawable.ic_lock, R.string.privacy_title, teal, onClick = links.onPrivacy)
                    Line(R.drawable.ic_camera, R.string.photo_credits, teal, onClick = links.onPhotoCredits)
                    Line(R.drawable.ic_info, R.string.profile_line_version, teal, appVersion())
                }
            }
            Entering(5) {
                Group(R.string.profile_group_account) {
                    Line(R.drawable.ic_logout, R.string.logout_button, teal) { dialog = ProfileDialog.LogOut }
                    val red = MaterialTheme.colorScheme.run { TileColors(errorContainer, error) }
                    Line(R.drawable.ic_delete, R.string.delete_title, red, color = red.content, onClick = links.onDeleteAccount)
                }
            }
        }
    }
    val close = { dialog = null }
    when (dialog) {
        ProfileDialog.Calories -> TargetDialog(plan, profile.goal, profile.units, close)
        ProfileDialog.Appearance -> ChoiceDialog(
            R.string.profile_line_appearance, Appearance.entries, state.appearance, { it.text() }, onAppearance, close,
        )
        ProfileDialog.Units -> ChoiceDialog(R.string.profile_line_units, Units.entries, profile.units, { it.text() }, onUnits, close)
        ProfileDialog.LogOut -> ConfirmDialog(
            title = R.string.profile_logout_title,
            text = stringResource(R.string.profile_logout_text),
            confirm = R.string.logout_button,
            onConfirm = {
                close()
                links.onLogOut()
            },
            onDismiss = close,
        )
        null -> Unit
    }
}

/** Who it is, and the way to the target weight. */
@Composable
private fun HeroCard(state: ProfileState, email: String, profile: Profile) = Column(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(28.dp))
        .background(heroBrush())
        .padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
) {
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                val letter = profile.firstName?.trim()?.firstOrNull()?.uppercase()
                if (letter == null) {
                    Icon(painterResource(R.drawable.ic_person), contentDescription = null, Modifier.size(34.dp))
                } else {
                    // Fills its circle the same way, also with large text.
                    val fontSize = with(LocalDensity.current) { 31.dp.toSp() }
                    Text(
                        letter,
                        Modifier.clearAndSetSemantics { },
                        fontSize = fontSize, lineHeight = fontSize * 1.2f, fontWeight = FontWeight.Bold,
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                profile.firstName?.let {
                    Text(it, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                Text(email, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(Color.White.copy(alpha = 0.12f))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val way = state.weights?.let { wayToGoal(profile, it, state.today) }
            if (way == null) PlainGoal(profile) else Way(way, profile)
        }
    }
}

/** Without a target weight or a weigh-in there is no way to show yet. */
@Composable
private fun PlainGoal(profile: Profile) {
    Text(stringResource(profile.goal.text()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    val now = weightText(showWeight(profile.weightKg, profile.units), profile.units)
    val target = profile.targetWeightKg?.let { weightText(showWeight(it, profile.units), profile.units) }
    Text(
        if (target == null) stringResource(R.string.profile_weight_now, now)
        else stringResource(R.string.profile_weight_now_target, now, target),
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun Way(way: WayToGoal, profile: Profile) {
    val units = profile.units
    @Composable
    fun text(kg: Double) = weightText(showWeight(kg, units), units)
    val isReached = way.leftKg == 0.0
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (isReached) stringResource(R.string.home_target_reached) else stringResource(R.string.profile_to_go, text(way.leftKg)),
            Modifier.padding(end = 12.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(stringResource(R.string.profile_weight_now, text(way.nowKg)), style = MaterialTheme.typography.labelLarge)
    }
    WayBar(way.progress)
    Row {
        End(R.string.profile_start, text(way.startKg), Alignment.Start)
        End(R.string.profile_fact_target, text(way.targetKg), Alignment.End)
    }
    way.reachedOn?.let { date ->
        val month = date.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale()))
        Text(stringResource(R.string.profile_reached_around, month), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun RowScope.End(@StringRes name: Int, value: String, side: Alignment.Horizontal) = Column(
    Modifier
        .weight(1f)
        // Read out as one item.
        .semantics(mergeDescendants = true) {},
    horizontalAlignment = side,
) {
    Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Text(stringResource(name), style = MaterialTheme.typography.labelMedium)
}

/** Only a picture: the numbers are written around it. */
@Composable
private fun WayBar(progress: Float) {
    val length = remember { Animatable(0f) }
    LaunchedEffect(progress) { length.animateTo(progress, tween(1_100, easing = FastOutSlowInEasing)) }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(16.dp),
    ) {
        val line = 10.dp.toPx()
        val radius = size.height / 2
        val end = Offset(radius + (size.width - 2 * radius) * length.value, center.y)
        drawLine(Color.White.copy(alpha = 0.22f), Offset(radius, center.y), Offset(size.width - radius, center.y), line, StrokeCap.Round)
        drawLine(
            Brush.horizontalGradient(listOf(HeroMint, Color.White), 0f, end.x.coerceAtLeast(1f)),
            Offset(radius, center.y), end, line, StrokeCap.Round,
        )
        // Where the user is now.
        drawCircle(Color.White, radius, end)
    }
}

@Composable
private fun TileRow(content: @Composable RowScope.() -> Unit) = Row(
    Modifier.height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    content = content,
)

@Composable
private fun RowScope.Tile(
    @DrawableRes icon: Int,
    @StringRes name: Int,
    value: String,
    colors: TileColors,
    onClick: () -> Unit,
) {
    val touches = remember { MutableInteractionSource() }
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .shrinkWhenPressed(touches)
            .clip(CardShape)
            .background(colors.background)
            .clickable(touches, ripple(), role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(24.dp), colors.content)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(stringResource(name), style = MaterialTheme.typography.labelMedium, color = colors.content)
    }
}

@Composable
private fun Group(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CardTitle(title, Modifier.padding(start = 4.dp))
        AppCard { Column(Modifier.padding(vertical = 6.dp), content = content) }
    }

/** @param onClick null for a line that only tells something */
@Composable
private fun Line(
    @DrawableRes icon: Int,
    @StringRes text: Int,
    colors: TileColors,
    value: String? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
) = Row(
    Modifier
        .fillMaxWidth()
        .then(
            if (onClick == null) Modifier.semantics(mergeDescendants = true) {}
            else Modifier.clickable(role = Role.Button, onClick = onClick),
        )
        .heightIn(min = 56.dp)
        .padding(horizontal = 14.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.background),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), colors.content) }
    // With large text the value moves below.
    FlowRow(
        Modifier.weight(1f),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(text), color = color)
        if (value != null) {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (onClick != null) {
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Choosing one already saves it. */
@Composable
private fun <T> ChoiceDialog(
    @StringRes title: Int,
    options: List<T>,
    selected: T,
    text: (T) -> Int,
    onChoose: (T) -> Unit,
    onClose: () -> Unit,
) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(stringResource(title)) },
    text = {
        Column(Modifier.selectableGroup()) {
            options.forEach {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .selectable(it == selected, role = Role.RadioButton) {
                            onClose()
                            onChoose(it)
                        }
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(it == selected, onClick = null)
                    Text(stringResource(text(it)))
                }
            }
        }
    },
    confirmButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
)

@StringRes
private fun Appearance.text(): Int = when (this) {
    Appearance.System -> R.string.appearance_system
    Appearance.Light -> R.string.appearance_light
    Appearance.Dark -> R.string.appearance_dark
}

@StringRes
private fun Units.text(): Int = if (this == Units.Metric) R.string.profile_metric else R.string.profile_imperial

@Composable
private fun heightText(profile: Profile): String {
    if (profile.units == Units.Metric) return stringResource(R.string.profile_height_text_cm, formatNumber(profile.heightCm))
    val (feet, inches) = cmToFeetAndInches(profile.heightCm)
    return stringResource(R.string.profile_height_text_ft, feet, inches)
}

@Composable
private fun appVersion(): String {
    val context = LocalContext.current
    return remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
}
