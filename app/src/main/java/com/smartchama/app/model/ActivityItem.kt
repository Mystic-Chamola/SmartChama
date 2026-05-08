package com.smartchama.app.model

import com.google.firebase.Timestamp
import java.util.Date

sealed class ActivityItem {
    abstract val id: String
    abstract val timestamp: Long
    abstract val userId: String
    abstract val amount: Double
    abstract val userName: String
    abstract val role: String

    data class TransactionActivity(
        override val id: String = "",
        override val amount: Double = 0.0,
        override val userId: String = "",
        override val timestamp: Long = 0L,
        override val userName: String = "",
        override val role: String = "member",
        val type: String = ""
    ) : ActivityItem()

    data class ContributionActivity(
        override val id: String = "",
        override val amount: Double = 0.0,
        override val userId: String = "",
        override val timestamp: Long = 0L,
        override val userName: String = "",
        override val role: String = "member",
        val chamaId: String = "",
        val category: String = "General"
    ) : ActivityItem()

    val displayType: String
        get() = when (this) {
            is TransactionActivity -> type.replaceFirstChar { it.uppercase() }
            is ContributionActivity -> "Contribution"
        }

    val formattedTime: String
        get() {
            val date = Date(timestamp)
            val format = java.text.SimpleDateFormat("MMM dd, yyyy HH:mm", java.util.Locale.getDefault())
            return format.format(date)
        }

    companion object {
        fun fromMap(data: Map<String, Any?>, id: String, userName: String = ""): ActivityItem? {
            val type = data["type"] as? String ?: return null
            val amount = data["amount"] as? Double ?: 0.0
            val userId = data["userId"] as? String ?: ""
            val timestamp = when (val ts = data["timestamp"]) {
                is Timestamp -> ts.toDate().time
                is Long -> ts
                else -> 0L
            }

            return if (type == "contribution") {
                ContributionActivity(
                    id = id,
                    amount = amount,
                    userId = userId,
                    timestamp = timestamp,
                    userName = userName,
                    chamaId = data["chamaId"] as? String ?: "",
                    category = data["category"] as? String ?: "General"
                )
            } else {
                TransactionActivity(
                    id = id,
                    amount = amount,
                    userId = userId,
                    timestamp = timestamp,
                    userName = userName,
                    type = type
                )
            }
        }
    }
}
