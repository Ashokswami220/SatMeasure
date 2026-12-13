package com.pixxelight.satmeasure.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.pixxelight.satmeasure.domain.model.DeletionRequest
import com.pixxelight.satmeasure.domain.model.DeletionRequestStatus
import com.pixxelight.satmeasure.domain.model.DeletionRequestType
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeletionRequestRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val functions: FirebaseFunctions
) {
    private fun docId(uid: String, type: DeletionRequestType) = "${uid}_${type.firestoreValue}"

    private fun observeSingleRequest(
        uid: String,
        type: DeletionRequestType
    ): Flow<DeletionRequest?> = callbackFlow {
        val docRef = firestore.collection("deletionRequests").document(docId(uid, type))
        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener
            trySend(snapshot.toDeletionRequest())
        }
        awaitClose { registration.remove() }
    }

    fun observePendingRequests(uid: String): Flow<Pair<DeletionRequest?, DeletionRequest?>> {
        return combine(
            observeSingleRequest(uid, DeletionRequestType.DATA),
            observeSingleRequest(uid, DeletionRequestType.ACCOUNT)
        ) { dataReq, accountReq ->
            val activeData = dataReq?.takeIf { it.status == DeletionRequestStatus.PENDING }
            val activeAccount = accountReq?.takeIf { it.status == DeletionRequestStatus.PENDING }
            Pair(activeData, activeAccount)
        }
    }

    suspend fun submitRequest(type: DeletionRequestType): Result<Unit> {
        return try {
            functions.getHttpsCallable("submitDeletionRequest")
                .call(mapOf("type" to type.firestoreValue))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun cancelRequest(type: DeletionRequestType): Result<Unit> {
        return try {
            functions.getHttpsCallable("cancelDeletionRequest")
                .call(mapOf("type" to type.firestoreValue))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun DocumentSnapshot?.toDeletionRequest(): DeletionRequest? {
        if (this == null || !exists()) return null
        return DeletionRequest(
            id = id,
            uid = getString("uid") ?: "",
            userEmail = getString("userEmail") ?: "",
            userName = getString("userName") ?: "",
            type = DeletionRequestType.fromFirestore(getString("type")),
            status = DeletionRequestStatus.fromFirestore(getString("status")),
            requestedAtMillis = readMillis("requestedAt"),
            autoApproveAtMillis = readMillis("autoApproveAt"),
            adminNote = getString("adminNote") ?: ""
        )
    }

    private fun DocumentSnapshot.readMillis(field: String): Long {
        return when (val raw = get(field)) {
            is Timestamp -> raw.toDate().time
            is Number -> raw.toLong()
            else -> 0L
        }
    }
}
