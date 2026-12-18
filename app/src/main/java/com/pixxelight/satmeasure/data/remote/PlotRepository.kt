package com.pixxelight.satmeasure.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.pixxelight.satmeasure.data.model.MeasurementRecord
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlotRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private val random = SecureRandom()
        private val istTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")
        private const val SHARE_TOKEN_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        private const val SHARE_TOKEN_LENGTH = 12

        fun generateShareToken(): String {
            return buildString(SHARE_TOKEN_LENGTH) {
                repeat(SHARE_TOKEN_LENGTH) {
                    append(SHARE_TOKEN_CHARS[random.nextInt(SHARE_TOKEN_CHARS.length)])
                }
            }
        }

        /**
         * Generates a readable, chronological, collision-safe Firestore document ID such as:
         * `20261213_1115_north_farm_plot_a7f2`
         */
        fun generateReadablePlotId(
            name: String,
            timestampMillis: Long = System.currentTimeMillis()
        ): String {
            val datePrefix = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).apply {
                timeZone = istTimeZone
            }.format(Date(timestampMillis))

            val slug = name.trim()
                .lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(24)
                .ifBlank { "plot" }

            val suffix = String.format(Locale.US, "%04x", random.nextInt(0x10000))
            return "${datePrefix}_${slug}_${suffix}"
        }
    }

    private fun plotsCollection(userId: String) =
        firestore.collection("users").document(userId).collection("plots")

    private fun sharedPlotsCollection() =
        firestore.collection("sharedPlots")

    private fun buildSharedPlotPayload(ownerKey: String, record: MeasurementRecord): Map<String, Any?> {
        return mapOf(
            "ownerKey" to ownerKey,
            "plotId" to record.id,
            "name" to record.name,
            "timestamp" to record.timestamp,
            "areaSqMeters" to record.areaSqMeters,
            "perimeterMeters" to record.perimeterMeters,
            "centerPoint" to record.centerPoint,
            "points" to record.points,
            "mapStyleId" to record.mapStyleId,
            "unitId" to record.unitId
        )
    }

    /**
     * Real-time Firestore listener (ordered newest first, works seamlessly with offline cache).
     */
    fun observePlots(userId: String): Flow<List<MeasurementRecord>> = callbackFlow {
        val registration = plotsCollection(userId)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    return@addSnapshotListener
                }
                val records = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(MeasurementRecord::class.java)?.copy(id = doc.id)
                }.orEmpty()
                trySend(records)
            }
        awaitClose { registration.remove() }
    }

    suspend fun getPlots(userId: String): Result<List<MeasurementRecord>> {
        return try {
            val snapshot = plotsCollection(userId)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .await()
            val records = snapshot.documents.mapNotNull { doc ->
                doc.toObject(MeasurementRecord::class.java)?.copy(id = doc.id)
            }
            Result.success(records)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun savePlot(userId: String, record: MeasurementRecord): Result<String> {
        return try {
            val collection = plotsCollection(userId)
            val isExisting = record.id.isNotBlank()
            val docId = if (isExisting) {
                record.id
            } else {
                generateReadablePlotId(record.name, record.timestamp.takeIf { it > 0L } ?: System.currentTimeMillis())
            }
            val docRef = collection.document(docId)

            // Preserve existing shareToken when updating an already-shared plot
            val preservedShareToken = if (record.shareToken.isNotBlank()) {
                record.shareToken
            } else if (isExisting) {
                runCatching { docRef.get().await().getString("shareToken").orEmpty() }
                    .getOrDefault("")
            } else {
                ""
            }

            val toSave = record.copy(
                id = docRef.id,
                userId = userId,
                shareToken = preservedShareToken
            )
            docRef.set(toSave).await()

            // Keep the link-only shared snapshot in sync if this plot was already shared
            if (preservedShareToken.isNotBlank()) {
                runCatching {
                    sharedPlotsCollection()
                        .document(preservedShareToken)
                        .set(buildSharedPlotPayload(userId, toSave))
                        .await()
                }
            }

            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Publishes (or refreshes) a link-only snapshot in `sharedPlots/{shareToken}` so anyone with
     * the exact URL can view this single plot without exposing the owner's email or private plots.
     */
    suspend fun createOrGetShareToken(userId: String, record: MeasurementRecord): Result<String> {
        return try {
            val token = record.shareToken.ifBlank { generateShareToken() }
            val batch = firestore.batch()
            val sharedRef = sharedPlotsCollection().document(token)
            batch.set(sharedRef, buildSharedPlotPayload(userId, record))
            if (record.shareToken.isBlank() && record.id.isNotBlank()) {
                val plotRef = plotsCollection(userId).document(record.id)
                batch.update(plotRef, "shareToken", token)
            }
            batch.commit().await()
            Result.success(token)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getSharedPlotByToken(shareToken: String): Result<MeasurementRecord> {
        return try {
            val doc = sharedPlotsCollection().document(shareToken).get().await()
            val record = doc.toObject(MeasurementRecord::class.java)
            if (record != null) {
                Result.success(record.copy(id = doc.id))
            } else {
                Result.failure(NoSuchElementException("Shared plot not found"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getSharedPlot(ownerId: String, plotId: String): Result<MeasurementRecord> {
        return try {
            val doc = plotsCollection(ownerId).document(plotId).get().await()
            val record = doc.toObject(MeasurementRecord::class.java)
            if (record != null) {
                Result.success(record.copy(id = doc.id))
            } else {
                Result.failure(NoSuchElementException("Measurement not found"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePlot(userId: String, plotId: String): Result<Unit> {
        return try {
            val docRef = plotsCollection(userId).document(plotId)
            val shareToken = runCatching { docRef.get().await().getString("shareToken").orEmpty() }
                .getOrDefault("")
            val batch = firestore.batch()
            batch.delete(docRef)
            if (shareToken.isNotBlank()) {
                batch.delete(sharedPlotsCollection().document(shareToken))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAllPlots(userId: String): Result<Unit> {
        return try {
            val snapshot = plotsCollection(userId).get().await()
            val docs = snapshot.documents
            docs.chunked(220).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc ->
                    batch.delete(doc.reference)
                    val token = doc.getString("shareToken").orEmpty()
                    if (token.isNotBlank()) {
                        batch.delete(sharedPlotsCollection().document(token))
                    }
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
