package com.rohitlko.swasthly.data.gym

import android.content.Context
import android.util.Log
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.Equipment
import com.rohitlko.swasthly.domain.Exercise
import com.rohitlko.swasthly.domain.SearchableFood
import com.rohitlko.swasthly.domain.searchFoods
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private const val FOLDER = "exercises"
internal const val BUILT_IN_PREFIX = "repdb:"

interface ExerciseLibrary {
    /** Sorted by name. Empty if the exercise files are missing from this build. */
    suspend fun all(): List<Exercise>
}

/** RepDB's free set, which needs a visible credit. See tools/get_exercises.py. */
@Singleton
class BuiltInExerciseLibrary @Inject constructor(
    @ApplicationContext private val context: Context,
) : ExerciseLibrary {

    private val mutex = Mutex()
    private var exercises: List<Exercise>? = null

    override suspend fun all(): List<Exercise> = mutex.withLock {
        exercises ?: withContext(Dispatchers.IO) { read() }.also { exercises = it }
    }

    private fun read(): List<Exercise> =
        try {
            readExercises(context.assets.open("$FOLDER/exercises.json").bufferedReader().use { it.readText() })
        } catch (e: IOException) {
            Log.e("ExerciseLibrary", "Run tools/get_exercises.py, then build again", e)
            emptyList()
        }
}

internal fun readExercises(json: String): List<Exercise> {
    val list = JSONArray(json)
    return (0 until list.length()).mapNotNull { list.getJSONObject(it).toExercise() }
}

private fun JSONObject.toExercise(): Exercise? = Exercise(
    key = BUILT_IN_PREFIX + getString("id"),
    name = getString("name"),
    bodyPart = BodyPart.entries.find { it.key == getString("bodyPart") } ?: return null,
    equipment = Equipment.entries.find { it.key == getString("equipment") } ?: Equipment.Other,
    isTimed = getBoolean("isTimed"),
    muscles = texts("muscles"),
    otherMuscles = texts("otherMuscles"),
    steps = texts("steps"),
    tips = texts("tips"),
    otherNames = texts("otherNames"),
    pictures = texts("pictures").map { "$FOLDER/$it" },
    met = optDouble("met").takeIf { it.isFinite() },
)

private fun JSONObject.texts(key: String): List<String> =
    getJSONArray(key).let { list -> (0 until list.length()).map(list::getString) }

/**
 * Matching names come before exercises that only match by muscle or another name. The user's own
 * and well-known exercises come before the many variations. No body parts means all of them.
 */
fun List<Exercise>.matching(query: String, bodyParts: Set<BodyPart>, equipment: Equipment?): List<Exercise> {
    val allowed = filter {
        (bodyParts.isEmpty() || it.bodyPart in bodyParts) && (equipment == null || it.equipment == equipment)
    }.sortedBy { if (it.key.startsWith(OWN_PREFIX)) 0 else if (it.key in WELL_KNOWN) 1 else 2 }
    if (query.isBlank()) return allowed
    fun search(otherWords: (Exercise) -> List<String>): List<Exercise> {
        val byKey = allowed.associateBy { it.key }
        val searchable = allowed.map { SearchableFood(it.key, it.name, 0.0, otherWords(it).joinToString(" ")) }
        return searchFoods(searchable, query, limit = allowed.size).mapNotNull { byKey[it.key] }
    }
    val byName = search { emptyList() }.sortedBy { it.key !in WELL_KNOWN && !it.key.startsWith(OWN_PREFIX) }
    return (byName + search { it.otherNames + it.muscles + it.bodyPart.key }).distinctBy { it.key }
}
