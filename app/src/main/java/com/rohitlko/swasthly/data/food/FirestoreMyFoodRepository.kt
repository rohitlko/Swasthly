package com.rohitlko.swasthly.data.food

import android.util.Log
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.rohitlko.swasthly.data.savedOrQueued
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject

class FirestoreMyFoodRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : MyFoodRepository {

    private fun dishes(userId: String) =
        firestore.collection("users").document(userId).collection("dishes")

    private fun meals(userId: String) =
        firestore.collection("users").document(userId).collection("savedMeals")

    override fun observeDishes(userId: String) = dishes(userId).observe { id -> toDish(id) }

    override suspend fun saveDish(userId: String, dish: Dish): Boolean =
        dishes(userId).save(dish.id, dish.toFields())

    override suspend fun deleteDish(userId: String, dishId: String): Boolean =
        dishes(userId).document(dishId).delete().savedOrQueued()

    override fun observeMeals(userId: String) = meals(userId).observe { id -> toSavedMeal(id) }

    override suspend fun saveMeal(userId: String, meal: SavedMeal): Boolean =
        meals(userId).save(meal.id, meal.toFields())

    override suspend fun deleteMeal(userId: String, mealId: String): Boolean =
        meals(userId).document(mealId).delete().savedOrQueued()

    private fun <T : Any> CollectionReference.observe(
        read: Map<String, Any?>.(id: String) -> T?,
    ): Flow<List<T>?> = callbackFlow {
        val registration = orderBy("createdAtMillis").addSnapshotListener { snapshot, error ->
            if (error != null) Log.w("MyFoodRepository", "Couldn't load $id: ${error.code}")
            trySend(snapshot?.documents?.mapNotNull { it.data?.read(it.id) })
        }
        awaitClose { registration.remove() }
    }

    private suspend fun CollectionReference.save(id: String, fields: Map<String, Any>): Boolean {
        val document = if (id.isEmpty()) document() else document(id)
        return document.set(fields + ("updatedAt" to FieldValue.serverTimestamp())).savedOrQueued()
    }
}

internal fun Dish.toFields(): Map<String, Any> = buildMap {
    put("name", name)
    put("ingredients", ingredients.map { it.toFields() })
    put("servings", servings)
    cookedGrams?.let { put("cookedGrams", it) }
    putAll(nutrients.toFields())
    put("createdAtMillis", createdAtMillis)
    picture?.let { put("picture", it) }
}

/** Returns null if something required is missing or unreadable. */
internal fun Map<String, Any?>.toDish(id: String): Dish? = Dish(
    id = id,
    name = this["name"] as? String ?: return null,
    ingredients = toFoodAmounts("ingredients") ?: return null,
    servings = number("servings")?.takeIf { it > 0 } ?: return null,
    cookedGrams = number("cookedGrams")?.takeIf { it > 0 },
    nutrients = toNutrients() ?: return null,
    createdAtMillis = (this["createdAtMillis"] as? Number)?.toLong() ?: return null,
    picture = this["picture"] as? String,
)

internal fun SavedMeal.toFields(): Map<String, Any> = mapOf(
    "name" to name,
    "items" to items.map { it.toFields() },
    "createdAtMillis" to createdAtMillis,
)

/** Returns null if something required is missing or unreadable. */
internal fun Map<String, Any?>.toSavedMeal(id: String): SavedMeal? = SavedMeal(
    id = id,
    name = this["name"] as? String ?: return null,
    items = toFoodAmounts("items") ?: return null,
    createdAtMillis = (this["createdAtMillis"] as? Number)?.toLong() ?: return null,
)

/** Null if any food in the list is unreadable, because the total would be wrong without it. */
private fun Map<String, Any?>.toFoodAmounts(key: String): List<FoodAmount>? =
    (this[key] as? List<*>)?.map { item ->
        @Suppress("UNCHECKED_CAST") // Firestore's maps always have text keys.
        (item as? Map<String, Any?>)?.toFoodAmount() ?: return null
    }
