package com.rohitlko.swasthly.ui.food

import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.SavedMeal
import com.rohitlko.swasthly.data.food.barcodeOf
import com.rohitlko.swasthly.domain.FOOD_PICTURES
import com.rohitlko.swasthly.domain.FoodPicture
import com.rohitlko.swasthly.domain.PACKET
import com.rohitlko.swasthly.domain.PLATE
import com.rohitlko.swasthly.domain.current
import com.rohitlko.swasthly.domain.foodPicture
import com.rohitlko.swasthly.domain.next
import com.rohitlko.swasthly.domain.savedPicture
import kotlinx.coroutines.flow.first

/** What a food looks like: the user's choice for a dish, or else whatever fits its name. */
internal fun pictureOf(name: String, foodKey: String, chosen: String?): FoodPicture = when {
    chosen != null -> savedPicture(chosen)
    else -> foodPicture(name) ?: if (barcodeOf(foodKey) != null) PACKET else PLATE
}

/** A meal called "Usual lunch" looks like its first food. */
internal fun pictureOf(meal: SavedMeal, chosen: Map<String, String>): FoodPicture =
    foodPicture(meal.name)
        ?: meal.items.firstOrNull()?.let { pictureOf(it.name, it.foodKey, chosen[it.foodKey]) }
        ?: PLATE

/** Only decoration: the name is always next to it. */
@Composable
internal fun FoodImage(
    picture: FoodPicture,
    size: Dp = 40.dp,
    background: Color = MaterialTheme.colorScheme.surface,
) = Box(
    Modifier
        .size(size)
        .clip(CircleShape)
        .background(background)
        .clearAndSetSemantics {},
    contentAlignment = Alignment.Center,
) { Emoji(picture, size * 0.55f) }

/** Fills its circle the same way, also with large text. */
@Composable
private fun Emoji(picture: FoodPicture, size: Dp) {
    val shown = remember(picture) { if (canShow(picture.emoji)) picture.emoji else picture.older }
    val fontSize = with(LocalDensity.current) { size.toSp() }
    Text(shown, fontSize = fontSize, lineHeight = fontSize * 1.2f, color = MaterialTheme.colorScheme.onSurface)
}

private fun canShow(emoji: String): Boolean = Paint().hasGlyph(emoji)

/** Shows the dish's picture. Tapping it opens all of them. */
@Composable
internal fun PictureButton(name: String, chosen: String?, onChoose: (String?) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.dish_picture)
    Box {
        Box(
            Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button) { isOpen = true }
                .semantics { contentDescription = label },
        ) { FoodImage(pictureOf(name, "", chosen), 56.dp, MaterialTheme.colorScheme.surfaceContainer) }
        Icon(
            painterResource(R.drawable.ic_edit),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(20.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .padding(4.dp),
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
    if (isOpen) {
        PictureDialog(
            chosen = chosen,
            onChoose = {
                isOpen = false
                onChoose(it)
            },
            onDismiss = { isOpen = false },
        )
    }
}

@Composable
private fun PictureDialog(chosen: String?, onChoose: (String?) -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dish_picture)) },
    text = {
        val pictures = remember { FOOD_PICTURES.filter { canShow(it.emoji) } }
        LazyVerticalGrid(GridCells.Adaptive(52.dp), Modifier.heightIn(max = 360.dp)) {
            items(pictures) { picture ->
                val isChosen = picture.emoji == chosen
                val colors = MaterialTheme.colorScheme
                Box(
                    Modifier
                        .padding(4.dp)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(if (isChosen) colors.primaryContainer else Color.Transparent)
                        .then(if (isChosen) Modifier.border(2.dp, colors.primary, CircleShape) else Modifier)
                        .selectable(isChosen, role = Role.RadioButton) { onChoose(picture.emoji) },
                    contentAlignment = Alignment.Center,
                ) { Emoji(picture, 26.dp) }
            }
        }
    },
    confirmButton = { TextButton(onClick = { onChoose(null) }) { Text(stringResource(R.string.dish_picture_auto)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
)
