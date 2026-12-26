package com.rohitlko.swasthly.data.food

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.rohitlko.swasthly.data.savedOrQueued
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject

class FirestoreMyProductsRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : MyProductsRepository {

    private fun product(userId: String, barcode: String) =
        firestore.collection("users").document(userId).collection("products").document(barcode)

    override fun observe(userId: String, barcode: String): Flow<Product?> = callbackFlow {
        val registration = product(userId, barcode).addSnapshotListener { snapshot, error ->
            if (error != null) Log.w("MyProductsRepository", "Couldn't load: ${error.code}")
            trySend(snapshot?.data?.toProduct(barcode))
        }
        awaitClose { registration.remove() }
    }

    override suspend fun save(userId: String, product: Product): Boolean =
        product(userId, product.barcode)
            .set(product.toFields() + ("updatedAt" to FieldValue.serverTimestamp()))
            .savedOrQueued()

    override suspend fun delete(userId: String, barcode: String): Boolean =
        product(userId, barcode).delete().savedOrQueued()
}

internal fun Product.toFields(): Map<String, Any> = buildMap {
    put("name", name)
    putAll(per100g.toFields())
    servingGrams?.let { put("servingGrams", it) }
    packGrams?.let { put("packGrams", it) }
}

/** Returns null if something required is missing or unreadable. */
internal fun Map<String, Any?>.toProduct(barcode: String): Product? = Product(
    barcode = barcode,
    name = this["name"] as? String ?: return null,
    per100g = toNutrients() ?: return null,
    servingGrams = number("servingGrams")?.takeIf { it > 0 },
    packGrams = number("packGrams")?.takeIf { it > 0 },
)
