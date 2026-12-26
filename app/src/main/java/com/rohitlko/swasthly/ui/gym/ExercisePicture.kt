package com.rohitlko.swasthly.ui.gym

import android.content.Context
import android.graphics.BitmapFactory
import android.provider.Settings
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.rohitlko.swasthly.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException

/** What the drawings themselves have behind them. */
private val PICTURE_BACKGROUND = Color(0xFFDAF1FD)

private const val POSE_MILLIS = 1_100L
private const val FADE_MILLIS = 350
private const val CACHE_BYTES = 16 * 1024 * 1024

private val cache = object : LruCache<String, ImageBitmap>(CACHE_BYTES) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
}

/**
 * The exercise's picture, or a dumbbell if it has none. When [isMoving], it switches between the
 * start and end of the movement. The name is always next to it, so screen readers skip it.
 */
@Composable
internal fun ExercisePicture(
    pictures: List<String>,
    modifier: Modifier = Modifier,
    isMoving: Boolean = false,
    /** Shows all of it in a wide place, which then looks like one large picture. */
    isWide: Boolean = false,
) {
    val context = LocalContext.current
    val background = if (isWide && pictures.isNotEmpty()) PICTURE_BACKGROUND else MaterialTheme.colorScheme.secondaryContainer
    Box(modifier.background(background), contentAlignment = Alignment.Center) {
        if (pictures.isEmpty()) {
            Icon(painterResource(R.drawable.ic_gym), null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            return@Box
        }
        var pose by remember(pictures) { mutableIntStateOf(0) }
        if (isMoving && pictures.size > 1 && remember { context.allowsAnimations() }) {
            LaunchedEffect(pictures) {
                while (true) {
                    delay(POSE_MILLIS)
                    pose = (pose + 1) % pictures.size
                }
            }
        }
        // Small copies are enough for lists, and much faster.
        val shown = if (isMoving) pictures else pictures.take(1)
        val images by produceState(shown.map { cache[cacheKey(it, isMoving)] }, shown, isMoving) {
            value = withContext(Dispatchers.IO) { shown.map { loadPicture(context, it, isMoving) } }
        }
        Crossfade(pose, animationSpec = tween(FADE_MILLIS), label = "pose") { index ->
            images.getOrNull(index)?.let {
                Image(it, contentDescription = null, Modifier.fillMaxSize(), contentScale = if (isWide) ContentScale.Fit else ContentScale.Crop)
            }
        }
    }
}

private fun cacheKey(path: String, isLarge: Boolean) = if (isLarge) "$path-large" else path

private fun loadPicture(context: Context, path: String, isLarge: Boolean): ImageBitmap? {
    val key = cacheKey(path, isLarge)
    cache[key]?.let { return it }
    return try {
        val options = BitmapFactory.Options().apply { inSampleSize = if (isLarge) 1 else 2 }
        context.assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
            ?.asImageBitmap()
            ?.also { cache.put(key, it) }
    } catch (_: IOException) {
        null
    }
}

/** False if the user turned animations off in the phone's settings. */
private fun Context.allowsAnimations(): Boolean =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
