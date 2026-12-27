package com.rohitlko.swasthly.ui.weight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.WEIGHT_RANGE_KG
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.SubmitButton
import com.rohitlko.swasthly.ui.components.StepButton
import com.rohitlko.swasthly.ui.gym.weightUnit
import com.rohitlko.swasthly.ui.profile.formatNumber
import com.rohitlko.swasthly.ui.profile.kgToPounds
import com.rohitlko.swasthly.ui.profile.parseNumber
import com.rohitlko.swasthly.ui.profile.showWeight
import com.rohitlko.swasthly.ui.profile.weightInKg
import com.rohitlko.swasthly.ui.profile.weightRangeError
import com.rohitlko.swasthly.ui.progress.Muted
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Enters a weight, for today or any earlier day: with the ruler, with − and +, or by typing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeightSheet(
    title: String,
    startKg: Double,
    units: Units,
    onSave: (Double) -> Unit,
    onRemove: (() -> Unit)?,
    onClose: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val slideAway: () -> Unit = { scope.launch { sheet.hide() }.invokeOnCompletion { onClose() } }
    ModalBottomSheet(onClose, sheetState = sheet) {
        WeightEntryForm(
            title, startKg, units,
            onSave = {
                onSave(it)
                slideAway()
            },
            onRemove = onRemove?.let {
                {
                    it()
                    slideAway()
                }
            },
        )
    }
}

@Composable
private fun WeightEntryForm(title: String, startKg: Double, units: Units, onSave: (Double) -> Unit, onRemove: (() -> Unit)?) {
    var text by rememberSaveable { mutableStateOf(showWeight(startKg, units)) }
    var showsError by rememberSaveable { mutableStateOf(false) }
    val change = { new: String ->
        text = new
        showsError = false
    }
    val keyboard = LocalFocusManager.current
    // In tenths, as the ruler counts them.
    val range = WEIGHT_RANGE_KG.let { ceil(inUnits(it.start, units) * 10).toInt()..floor(inUnits(it.endInclusive, units) * 10).toInt() }
    val tenths = parseNumber(text)?.let { (it * 10).roundToInt() }
    val step = { by: Int ->
        keyboard.clearFocus()
        change(formatNumber(((tenths ?: 0) + by).coerceIn(range) / 10.0))
    }
    val unit = stringResource(units.weightUnit())
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton(R.drawable.ic_remove, stringResource(R.string.gym_less, unit)) { step(-1) }
            NumberField(text, unit, Modifier.weight(1f), change)
            StepButton(R.drawable.ic_add, stringResource(R.string.gym_more, unit)) { step(1) }
        }
        WeightRuler(tenths ?: range.first, range, unit) {
            keyboard.clearFocus()
            change(formatNumber(it / 10.0))
        }
        if (showsError) FormError(weightRangeError(units))
        Muted(stringResource(R.string.weight_note), Modifier.fillMaxWidth())
        SubmitButton(
            R.string.profile_save, isLoading = false,
            onClick = {
                val kg = weightInKg(text, units)
                if (kg != null && kg in WEIGHT_RANGE_KG) onSave(kg) else showsError = true
            },
        )
        if (onRemove != null) TextButton(onRemove) { Text(stringResource(R.string.weight_remove)) }
    }
}

private fun inUnits(kg: Double, units: Units) = if (units == Units.Metric) kg else kgToPounds(kg)

/** The large number. Tapping it opens the keyboard. */
@Composable
private fun NumberField(value: String, unit: String, modifier: Modifier, onChange: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.displayMedium.copy(
        color = scheme.primary, fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
    )
    val name = stringResource(R.string.weight_number, unit)
    val keyboard = LocalFocusManager.current
    // As wide as its text, so the unit stays right next to it, with room for the cursor.
    val measured = rememberTextMeasurer().measure(value.ifEmpty { "0" }, style, maxLines = 1).size.width
    val width = with(LocalDensity.current) { measured.toDp() } + 4.dp
    Row(modifier, horizontalArrangement = Arrangement.Center) {
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(6)) },
            textStyle = style,
            singleLine = true,
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions { keyboard.clearFocus() },
            modifier = Modifier
                .alignByBaseline()
                .width(width)
                .semantics { contentDescription = name },
        )
        Text(
            unit,
            Modifier
                .alignByBaseline()
                .padding(start = 6.dp)
                .clearAndSetSemantics { },
            style = MaterialTheme.typography.titleLarge,
            color = scheme.onSurfaceVariant,
        )
    }
}
