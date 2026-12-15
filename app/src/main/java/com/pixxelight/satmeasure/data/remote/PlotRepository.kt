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
            val docId = if (record.id.isNotBlank()) {
                record.id
            } else {
                generateReadablePlotId(record.name, record.timestamp.takeIf { it > 0L } ?: System.currentTimeMillis())
            }
            val docRef = collection.document(docId)
            val toSave = record.copy(
                id = docRef.id,
                userId = userId
            )
            docRef.set(toSave).await()
            Result.success(docRef.id)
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
            plotsCollection(userId).document(plotId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAllPlots(userId: String): Result<Unit> {
        return try {
            val snapshot = plotsCollection(userId).get().await()
            val docs = snapshot.documents
            docs.chunked(450).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
