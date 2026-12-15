package com.pixxelight.satmeasure.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.pixxelight.satmeasure.data.auth.firestoreUserKey
import com.pixxelight.satmeasure.domain.entitlement.EntitlementEvaluator
import com.pixxelight.satmeasure.domain.model.BusinessProfile
import com.pixxelight.satmeasure.domain.model.SubscriptionPlan
import com.pixxelight.satmeasure.domain.model.UsageStats
import com.pixxelight.satmeasure.domain.model.UserProfile
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    private fun userDoc(uid: String) = firestore.collection("users").document(uid)

    fun observeUserProfile(uid: String): Flow<UserProfile> = callbackFlow {
        val registration = userDoc(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                return@addSnapshotListener
            }
            trySend(snapshot.toUserProfile(uid))
        }
        awaitClose { registration.remove() }
    }

    /**
     * Stores human-readable identity metadata (`uid`, `email`, `displayName`, `photoUrl`, `updatedAt`)
     * on `users/{email}` so accounts are clearly identifiable in Firestore Console & Admin Panel.
     * Never touches server-only `plan` or `proExpiresAt` fields.
     */
    suspend fun syncUserIdentity(user: FirebaseUser): Result<Unit> {
        return try {
            val payload = mapOf(
                "uid" to user.uid,
                "email" to (user.email ?: ""),
                "displayName" to (user.displayName ?: ""),
                "photoUrl" to (user.photoUrl?.toString() ?: ""),
                "updatedAt" to System.currentTimeMillis()
            )
            userDoc(user.firestoreUserKey()).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Atomically increments the user's monthly PDF export counter in Firestore.
     * Respects security rules: only touches `usage`, never writes `plan` or `proExpiresAt`.
     */
    suspend fun incrementMonthlyPdfCount(
        uid: String,
        currentIstMonth: String = EntitlementEvaluator.currentIstYearMonth()
    ): Result<Int> {
        return try {
            val docRef = userDoc(uid)
            val newCount = firestore.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                val existingProfile = snapshot.toUserProfile(uid)
                val nextCount = if (existingProfile.usage.month == currentIstMonth) {
                    existingProfile.usage.pdfCount + 1
                } else {
                    1
                }
                val usageMap = mapOf(
                    "month" to currentIstMonth,
                    "pdfCount" to nextCount
                )
                if (snapshot.exists()) {
                    transaction.update(docRef, "usage", usageMap)
                } else {
                    transaction.set(docRef, mapOf("usage" to usageMap))
                }
                nextCount
            }.await()
            Result.success(newCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateBusinessProfile(uid: String, profile: BusinessProfile): Result<Unit> {
        return try {
            val payload = mapOf(
                "businessProfile" to mapOf(
                    "name" to profile.name,
                    "phone" to profile.phone,
                    "agency" to profile.agency,
                    "logoBase64" to profile.logoBase64
                )
            )
            userDoc(uid).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot?.toUserProfile(uid: String): UserProfile {
        if (this == null || !exists()) return UserProfile(uid = uid)

        val plan = SubscriptionPlan.fromFirestore(getString("plan"))
        val expiresAtMillis = when (val raw = get("proExpiresAt")) {
            is Timestamp -> raw.toDate().time
            is Number -> raw.toLong()
            else -> null
        }

        val businessMap = get("businessProfile") as? Map<String, Any?>
        val businessProfile = BusinessProfile(
            name = businessMap?.get("name") as? String ?: "",
            phone = businessMap?.get("phone") as? String ?: "",
            agency = businessMap?.get("agency") as? String ?: "",
            logoBase64 = businessMap?.get("logoBase64") as? String ?: ""
        )

        val usageMap = get("usage") as? Map<String, Any?>
        val usage = UsageStats(
            month = usageMap?.get("month") as? String ?: "",
            pdfCount = (usageMap?.get("pdfCount") as? Number)?.toInt() ?: 0
        )

        return UserProfile(
            uid = uid,
            plan = plan,
            proExpiresAtMillis = expiresAtMillis,
            businessProfile = businessProfile,
            usage = usage
        )
    }
}
