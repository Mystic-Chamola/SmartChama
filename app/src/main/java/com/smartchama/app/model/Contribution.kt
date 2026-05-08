package com.smartchama.app.model

import com.google.firebase.Timestamp

data class Contribution(
    val id: String = "",
    val chamaId: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val timestamp: Long = 0L,
    val category: String = DEFAULT_CATEGORY
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "chamaId" to chamaId,
            "userId" to userId,
            "amount" to amount,
            "timestamp" to timestamp,
            "category" to category
        )
    }

    companion object {
        const val DEFAULT_CATEGORY = "General"
        
        val CATEGORIES = listOf(
            "General",
            "Monthly Contribution",
            "Emergency Fund",
            "Investment",
            "Social Fund",
            "Welfare",
            "Development",
            "Education",
            "Health",
            "Other"
        )

        fun fromMap(map: Map<String, Any>, id: String = ""): Contribution {
            val timestamp = when (val ts = map["timestamp"]) {
                is Timestamp -> ts.toDate().time
                is Long -> ts
                else -> 0L
            }
            return Contribution(
                id = id,
                chamaId = map["chamaId"] as? String ?: "",
                userId = map["userId"] as? String ?: "",
                amount = (map["amount"] as? Number)?.toDouble() ?: 0.0,
                timestamp = timestamp,
                category = map["category"] as? String ?: DEFAULT_CATEGORY
            )
        }
    }
}
