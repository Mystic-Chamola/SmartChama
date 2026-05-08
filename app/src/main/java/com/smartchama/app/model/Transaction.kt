package com.smartchama.app.model

import com.google.firebase.Timestamp

data class Transaction(
    val id: String = "",
    val type: String = "",
    val amount: Double = 0.0,
    val userId: String = "",
    val timestamp: Long = 0L
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "type" to type,
            "amount" to amount,
            "userId" to userId
        )
    }

    companion object {
        fun fromMap(map: Map<String, Any>, id: String = ""): Transaction {
            val timestamp = when (val ts = map["timestamp"]) {
                is Timestamp -> ts.toDate().time
                is Long -> ts
                else -> 0L
            }
            return Transaction(
                id = id,
                type = map["type"] as? String ?: "",
                amount = (map["amount"] as? Number)?.toDouble() ?: 0.0,
                userId = map["userId"] as? String ?: "",
                timestamp = timestamp
            )
        }
    }
}
