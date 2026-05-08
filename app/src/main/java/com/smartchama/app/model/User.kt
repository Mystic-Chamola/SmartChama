package com.smartchama.app.model

data class User(
    val id: String = "",
    val name: String = "",
    val email: String = ""
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "uid" to id,
            "name" to name,
            "email" to email
        )
    }

    companion object {
        fun fromMap(map: Map<String, Any>, id: String = ""): User {
            return User(
                id = id,
                name = map["name"] as? String ?: "",
                email = map["email"] as? String ?: ""
            )
        }
    }
}
