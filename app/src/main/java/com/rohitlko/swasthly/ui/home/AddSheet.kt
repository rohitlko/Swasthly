package com.rohitlko.swasthly.ui.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.domain.current
import com.rohitlko.swasthly.domain.suggestedWaterGoalMl
import com.rohitlko.swasthly.domain.total
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.components.shrinkWhenPressed
import com.rohitlko.swasthly.ui.food.ShareBar
import com.rohitlko.swasthly.ui.food.scanBarcode
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.TileColors
import com.rohitlko.swasthly.ui.theme.isDarkTheme
import com.rohitlko.swasthly.ui.water.DrinkButtons
import com.rohitlko.swasthly.ui.water.WaterState
import com.rohitlko.swasthly.ui.water.WaterViewModel
import com.rohitlko.swasthly.ui.water.waterProgressText


/** What the + button offers. Drinks are added right here, the rest opens its own page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSheet(
    profile: Profile,
    waterViewModel: WaterViewModel,
    onAddFood: () -> Unit,
    onScanned: (barcode: String) -> Unit,
    onWeighIn: () -> Unit,
    onClose: () -> Unit,
) {
    val water by waterViewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(waterViewModel) { waterViewModel.refreshDay() }
    val context = LocalContext.current
    var scanError by remember { mutableStateOf<Int?>(null) }
    ModalBottomSheet(
        onDismissRequest = onClose,
        // Opens fully, so nothing is hidden below the edge.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        AddContent(
            water = water,
            profile = profile,
            onAddFood = onAddFood,
            onScan = {
                scanError = null
                scanBarcode(context, onScanned) { scanError = it }
            },
            scanError = scanError,
            onWeighIn = onWeighIn,
            onDrink = waterViewModel::add,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddContent(
    water: WaterState,
    profile: Profile,
    onAddFood: () -> Unit,
    onScan: () -> Unit,
    @StringRes scanError: Int?,
    onWeighIn: () -> Unit,
    onDrink: (Int) -> Unit,
) = Column(
    Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
) {
    val scheme = MaterialTheme.colorScheme
    val colors = if (isDarkTheme()) DarkTiles else LightTiles
    CardTitle(R.string.add_title)
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Choice(R.drawable.ic_lunch, R.string.add_food, TileColors(scheme.primaryContainer, scheme.onPrimaryContainer), onAddFood)
        Choice(R.drawable.ic_scan, R.string.add_scan, colors.habits, onScan)
        Choice(R.drawable.ic_scale, R.string.home_weight, colors.weight, onWeighIn)
    }
    FormError(scanError)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.water.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_habit_water), contentDescription = null, tint = colors.water.content)
            Text(
                stringResource(R.string.water_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
        }
        val total = water.totalMl
        if (total == null) {
            if (water.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth()) else FormError(R.string.water_error_load)
            return@Column
        }
        val goal = water.customGoalMl ?: suggestedWaterGoalMl(profile.weightKg)
        Text(
            waterProgressText(countingTo(total), goal, profile.units),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.water.content,
        )
        ShareBar(total / goal.toFloat(), colors.water.content)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            DrinkButtons(profile.units, onDrink)
        }
        FormError(water.error)
    }
}

@Composable
private fun RowScope.Choice(@DrawableRes icon: Int, @StringRes text: Int, colors: TileColors, onClick: () -> Unit) {
    val touches = remember { MutableInteractionSource() }
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .shrinkWhenPressed(touches)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.background)
            .clickable(touches, ripple(), role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(30.dp), colors.content)
        Text(
            stringResource(text),
            style = MaterialTheme.typography.labelLarge,
            color = colors.content,
            textAlign = TextAlign.Center,
        )
    }
}
