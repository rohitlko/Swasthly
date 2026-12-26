package com.rohitlko.swasthly.ui.food

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodPhotos
import com.rohitlko.swasthly.data.food.SavedMeal
import com.rohitlko.swasthly.data.food.barcodeOf
import com.rohitlko.swasthly.domain.FOOD_PHOTOS
import com.rohitlko.swasthly.domain.FOOD_PICTURES
import com.rohitlko.swasthly.domain.FoodPicture
import com.rohitlko.swasthly.domain.PACKET
import com.rohitlko.swasthly.domain.PLATE
import com.rohitlko.swasthly.domain.current
import com.rohitlko.swasthly.domain.foodPicture
import com.rohitlko.swasthly.domain.next
import com.rohitlko.swasthly.domain.savedPicture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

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
) { Picture(picture, size * 0.55f, isLarge = size > 80.dp) }

/** The photo softly fades in, unless it was shown before. */
@Composable
private fun Picture(picture: FoodPicture, emojiSize: Dp, isLarge: Boolean = false) {
    val id = picture.photo ?: return Emoji(picture, emojiSize)
    val context = LocalContext.current
    val atOnce = remember(id, isLarge) { FoodPhotos.cached(id, isLarge) }
    val photo by produceState(atOnce, id, isLarge) {
        value = withContext(Dispatchers.IO) { FoodPhotos.load(context, id, isLarge) }
    }
    val alpha by animateFloatAsState(if (photo != null) 1f else 0f, tween(350), label = "photo")
    photo?.let {
        Image(
            remember(it) { it.asImageBitmap() },
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { this.alpha = if (atOnce != null) 1f else alpha },
            contentScale = ContentScale.Crop,
        )
    }
}

/** The food on top of a page: a large photo, which makes room as soon as the user types. */
@Composable
internal fun FoodHeader(name: String, picture: FoodPicture) {
    if (picture.photo == null) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            FoodImage(picture, 56.dp, MaterialTheme.colorScheme.surfaceContainer)
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
        }
        return
    }
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    val isTyping by remember(keyboard, density) { derivedStateOf { keyboard.getBottom(density) > 0 } }
    val size by animateDpAsState(if (isTyping) 72.dp else 184.dp, spring(0.8f, Spring.StiffnessMediumLow), label = "size")
    val grown = remember { Animatable(0.8f) }
    LaunchedEffect(Unit) { grown.animateTo(1f, spring(0.6f, Spring.StiffnessLow)) }
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = grown.value
                    scaleY = grown.value
                }
                .shadow(8.dp, CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                .clearAndSetSemantics {},
        ) { Picture(picture, 40.dp, isLarge = true) }
        Text(name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    }
}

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
        val emoji = remember { FOOD_PICTURES.filter { canShow(it.emoji) } }
        val context = LocalContext.current
        val names by produceState(emptyMap<String, String>()) {
            value = withContext(Dispatchers.IO) { FoodPhotos.credits(context).associate { it.id to it.name } }
        }
        LazyVerticalGrid(GridCells.Adaptive(64.dp), Modifier.heightIn(max = 400.dp)) {
            items(FOOD_PHOTOS, key = { it.key }) { PictureChoice(it, it.key == chosen, names[it.photo], onChoose) }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.dish_picture_emoji),
                    Modifier.padding(top = 12.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            items(emoji, key = { it.key }) { PictureChoice(it, it.key == chosen, null, onChoose) }
        }
    },
    confirmButton = { TextButton(onClick = { onChoose(null) }) { Text(stringResource(R.string.dish_picture_auto)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
)

@Composable
private fun PictureChoice(picture: FoodPicture, isChosen: Boolean, name: String?, onChoose: (String?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .padding(4.dp)
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(if (isChosen) colors.primaryContainer else Color.Transparent)
            .then(if (isChosen) Modifier.border(3.dp, colors.primary, CircleShape) else Modifier)
            .selectable(isChosen, role = Role.RadioButton) { onChoose(picture.key) }
            .semantics { if (name != null) contentDescription = name },
        contentAlignment = Alignment.Center,
    ) { Picture(picture, 30.dp) }
}
