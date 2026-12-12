package com.pixxelight.satmeasure.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.pixxelight.satmeasure.data.model.MeasurementRecord
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlotRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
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
            val docRef = if (record.id.isNotBlank()) {
                collection.document(record.id)
            } else {
                collection.document()
            }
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
            // Firestore writeBatch supports up to 500 operations per batch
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
