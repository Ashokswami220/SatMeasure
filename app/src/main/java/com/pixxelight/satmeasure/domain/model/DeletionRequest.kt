package com.pixxelight.satmeasure.domain.model

enum class DeletionRequestType(val firestoreValue: String) {
    DATA("DATA"),
    ACCOUNT("ACCOUNT");

    companion object {
        fun fromFirestore(value: String?): DeletionRequestType =
            entries.find { it.firestoreValue.equals(value, ignoreCase = true) } ?: DATA
    }
}

enum class DeletionRequestStatus(val firestoreValue: String) {
    PENDING("PENDING"),
    APPROVED("APPROVED"),
    AUTO_APPROVED("AUTO_APPROVED"),
    REJECTED("REJECTED"),
    CANCELLED("CANCELLED");

    companion object {
        fun fromFirestore(value: String?): DeletionRequestStatus =
            entries.find { it.firestoreValue.equals(value, ignoreCase = true) } ?: PENDING
    }
}

data class DeletionRequest(
    val id: String = "",
    val uid: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val type: DeletionRequestType = DeletionRequestType.DATA,
    val status: DeletionRequestStatus = DeletionRequestStatus.PENDING,
    val requestedAtMillis: Long = 0L,
    val autoApproveAtMillis: Long = 0L,
    val adminNote: String = ""
)
