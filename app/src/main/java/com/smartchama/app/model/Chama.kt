package com.smartchama.app.model

data class Chama(
    val id: String = "",
    val name: String = "",
    val adminId: String = "",
    val ownerId: String = "",
    val inviteCode: String = "",
    val createdBy: String = "",
    val createdAt: Long = 0L,
    val members: List<Member> = emptyList(),
    val memberIds: List<String> = emptyList(),
    val adminIds: List<String> = emptyList(),   // NEW: list of user IDs who are admins
    val totalSavings: Double = 0.0
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "name" to name,
            "adminId" to adminId,
            "ownerId" to ownerId,
            "inviteCode" to inviteCode,
            "createdBy" to createdBy,
            "createdAt" to createdAt,
            "members" to members.map { it.toMap() },
            "memberIds" to memberIds,
            "adminIds" to adminIds,   // include in Firestore document
            "totalSavings" to totalSavings
        )
    }

    fun isUserAdmin(userId: String): Boolean {
        // Prefer using adminIds array for O(1) check
        return userId in adminIds || adminId == userId || members.find { it.userId == userId }?.role == "admin"
    }
}