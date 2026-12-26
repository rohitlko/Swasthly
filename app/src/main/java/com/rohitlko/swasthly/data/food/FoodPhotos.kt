package com.rohitlko.swasthly.data.food

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import org.json.JSONArray
import java.io.IOException

private const val FOLDER = "food_photos"
private const val CACHE_BYTES = 16 * 1024 * 1024

/** Who made a photo. The licences ask for this credit. */
data class PhotoCredit(
    val id: String,
    val name: String,
    val artist: String,
    val license: String,
    /** Null for photos in the public domain. */
    val licenseUrl: String?,
    val page: String,
)

/** The photos inside the app, see tools/get_food_photos.py. */
object FoodPhotos {
    private val cache = object : LruCache<String, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    /** Only if it was shown before, so it can appear at once. */
    fun cached(id: String, isLarge: Boolean): Bitmap? = cache[key(id, isLarge)]

    /** Slow, not for the main thread. Small copies are enough for lists. Null if there's no such photo. */
    fun load(context: Context, id: String, isLarge: Boolean): Bitmap? = cached(id, isLarge) ?: try {
        val options = BitmapFactory.Options().apply { inSampleSize = if (isLarge) 1 else 3 }
        context.assets.open("$FOLDER/$id.webp").use { BitmapFactory.decodeStream(it, null, options) }
            ?.also { cache.put(key(id, isLarge), it) }
    } catch (_: IOException) {
        null
    }

    /** Slow, not for the main thread. */
    fun credits(context: Context): List<PhotoCredit> =
        readCredits(context.assets.open("$FOLDER/credits.json").bufferedReader().use { it.readText() })

    private fun key(id: String, isLarge: Boolean) = if (isLarge) "$id-large" else id
}

internal fun readCredits(json: String): List<PhotoCredit> {
    val photos = JSONArray(json)
    return List(photos.length()) { index ->
        val photo = photos.getJSONObject(index)
        PhotoCredit(
            id = photo.getString("id"),
            name = photo.getString("name"),
            artist = photo.getString("artist"),
            license = photo.getString("license"),
            licenseUrl = photo.getString("licenseUrl").ifEmpty { null },
            page = photo.getString("page"),
        )
    }
}
