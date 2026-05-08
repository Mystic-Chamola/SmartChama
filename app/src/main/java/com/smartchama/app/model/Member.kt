package com.smartchama.app.model

data class Member(
    val userId: String = "",
    val name: String = "",
    val role: String = "member"
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "userId" to userId,
            "name" to name,
            "role" to role
        )
    }

    companion object {
        fun fromMap(map: Map<String, Any>): Member {
            return Member(
                userId = map["userId"] as? String ?: "",
                name = map["name"] as? String ?: "",
                role = map["role"] as? String ?: "member"
            )
        }
    }
}
