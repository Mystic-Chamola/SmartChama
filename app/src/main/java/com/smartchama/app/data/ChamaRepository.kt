package com.smartchama.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.DocumentSnapshot
import com.smartchama.app.model.Chama
import com.smartchama.app.model.Contribution
import com.smartchama.app.model.Member
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import android.util.Log

class ChamaRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val currentUid: String
        get() = auth.currentUser?.uid ?: ""

    // ----------------------------------------------------------------------
    // Real‑time streams (using callbackFlow)
    // ----------------------------------------------------------------------

    fun observeChama(chamaId: String): Flow<Chama?> = callbackFlow {
        val listener = firestore.collection("chamas").document(chamaId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val chama = snapshot?.let { docToChama(it) }
                trySend(chama)
            }
        awaitClose { listener.remove() }
    }

    /**
     * Real‑time stream of contributions (full list) – consider using pagination instead.
     * Kept for compatibility; you may replace it with paginated queries.
     */
    fun observeContributions(chamaId: String): Flow<List<Contribution>> = callbackFlow {
        val query = firestore.collection("chamas").document(chamaId)
            .collection("contributions")
            .orderBy("timestamp", Query.Direction.DESCENDING)
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val list = snapshot?.documents?.mapNotNull { doc ->
                Contribution.fromMap(doc.data ?: emptyMap(), doc.id)
            } ?: emptyList()
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    // ----------------------------------------------------------------------
    // Paginated read (non‑streaming)
    // ----------------------------------------------------------------------

    /**
     * Fetch a single page of contributions for a chama.
     * @param chamaId The chama document ID.
     * @param pageSize Number of items per page.
     * @param startAfterDocument The last document of the previous page (null for first page).
     * @return Pair of (list of contributions, last document snapshot for next page).
     */
    suspend fun getContributionsPage(
        chamaId: String,
        pageSize: Int,
        startAfterDocument: DocumentSnapshot? = null
    ): Result<Pair<List<Contribution>, DocumentSnapshot?>> {
        return try {
            var query = firestore.collection("chamas").document(chamaId)
                .collection("contributions")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(pageSize.toLong())
            startAfterDocument?.let {
                query = query.startAfter(it)
            }
            val snapshot = query.get().await()
            val documents = snapshot.documents
            val lastDoc = if (documents.isNotEmpty()) documents.last() else null
            val contributions = documents.mapNotNull { doc ->
                Contribution.fromMap(doc.data ?: emptyMap(), doc.id)
            }
            Result.success(Pair(contributions, lastDoc))
        } catch (e: Exception) {
            Log.e("ChamaRepo", "Failed to load contributions page", e)
            Result.failure(e)
        }
    }

    // ----------------------------------------------------------------------
    // One‑time read (non‑streaming)
    // ----------------------------------------------------------------------

    suspend fun getChamaOnce(chamaId: String): Chama? {
        return try {
            val snapshot = firestore.collection("chamas").document(chamaId).get().await()
            docToChama(snapshot)
        } catch (e: Exception) {
            null
        }
    }

    fun observeUserNames(userIds: List<String>): Flow<Map<String, String>> = callbackFlow {
        if (userIds.isEmpty()) {
            trySend(emptyMap())
            close()
            return@callbackFlow
        }

        val resultMap = mutableMapOf<String, String>()
        val listeners = mutableListOf<ListenerRegistration>()

        userIds.chunked(10).forEach { chunk ->
            val listener = firestore.collection("users")
                .whereIn(FieldPath.documentId(), chunk)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) return@addSnapshotListener
                    snapshot?.documents?.forEach { doc ->
                        val name = doc.getString("name") ?: "Unknown User"
                        resultMap[doc.id] = name
                    }
                    trySend(resultMap.toMap())
                }
            listeners.add(listener)
        }

        awaitClose { listeners.forEach { it.remove() } }
    }

    fun observeUserChamaIds(): Flow<List<String>> = callbackFlow {
        val userId = currentUid
        if (userId.isEmpty()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = firestore.collection("users").document(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val ids = snapshot?.get("chamaIds") as? List<String> ?: emptyList()
                trySend(ids)
            }
        awaitClose { listener.remove() }
    }

    // ----------------------------------------------------------------------
    // Write operations
    // ----------------------------------------------------------------------

    suspend fun createChama(name: String): Result<String> {
        val userId = currentUid
        if (userId.isEmpty()) return Result.failure(Exception("User not logged in"))

        val inviteCode = generateInviteCode()
        val adminMember = Member(userId = userId, name = "", role = "admin")
        val chamaMap = mapOf(
            "name" to name,
            "adminId" to userId,
            "ownerId" to userId,
            "inviteCode" to inviteCode,
            "createdBy" to userId,
            "createdAt" to System.currentTimeMillis(),
            "members" to listOf(adminMember.toMap()),
            "memberIds" to listOf(userId),
            "adminIds" to listOf(userId),
            "totalSavings" to 0.0
        )

        return try {
            val docRef = firestore.collection("chamas").add(chamaMap).await()
            firestore.collection("users").document(userId)
                .update("chamaIds", FieldValue.arrayUnion(docRef.id)).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun joinChama(inviteCode: String): Result<String> {
        val userId = currentUid
        if (userId.isEmpty()) return Result.failure(Exception("User not logged in"))

        return try {
            val querySnapshot = firestore.collection("chamas")
                .whereEqualTo("inviteCode", inviteCode)
                .limit(1)
                .get()
                .await()
            val doc = querySnapshot.documents.firstOrNull()
                ?: return Result.failure(Exception("Invalid invite code"))

            val chamaId = doc.id
            val memberIds = doc.get("memberIds") as? List<String> ?: emptyList()
            if (memberIds.contains(userId)) {
                return Result.failure(Exception("Already a member of this chama"))
            }

            val newMember = Member(userId = userId, name = "", role = "member")
            val batch = firestore.batch()
            batch.update(doc.reference, "members", FieldValue.arrayUnion(newMember.toMap()))
            batch.update(doc.reference, "memberIds", FieldValue.arrayUnion(userId))
            batch.commit().await()

            firestore.collection("users").document(userId)
                .update("chamaIds", FieldValue.arrayUnion(chamaId)).await()

            Result.success(chamaId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addContribution(chamaId: String, amount: Double, category: String): Result<String> {
        val userId = currentUid
        if (userId.isEmpty()) return Result.failure(Exception("User not logged in"))

        val contributionRef = firestore.collection("chamas").document(chamaId)
            .collection("contributions").document()
        // Removed the redundant "id" field – Firestore will assign ID automatically.
        val contributionMap = mapOf(
            "chamaId" to chamaId,
            "userId" to userId,
            "amount" to amount,
            "timestamp" to System.currentTimeMillis(),
            "category" to category
        )

        return try {
            val batch = firestore.batch()
            batch.set(contributionRef, contributionMap)
            batch.update(firestore.collection("chamas").document(chamaId),
                "totalSavings", FieldValue.increment(amount))
            batch.commit().await()
            Result.success(contributionRef.id)
        } catch (e: Exception) {
            Log.e("ChamaRepo", "Failed to add contribution: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun updateContribution(chamaId: String, contributionId: String, newAmount: Double): Result<Unit> {
        return try {
            val contributionRef = firestore.collection("chamas").document(chamaId)
                .collection("contributions").document(contributionId)
            val snapshot = contributionRef.get().await()
            val oldAmount = snapshot.getDouble("amount") ?: 0.0
            val delta = newAmount - oldAmount

            val batch = firestore.batch()
            batch.update(contributionRef, "amount", newAmount)
            batch.update(firestore.collection("chamas").document(chamaId),
                "totalSavings", FieldValue.increment(delta))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteContribution(chamaId: String, contributionId: String): Result<Unit> {
        return try {
            val contributionRef = firestore.collection("chamas").document(chamaId)
                .collection("contributions").document(contributionId)
            val snapshot = contributionRef.get().await()
            val amount = snapshot.getDouble("amount") ?: 0.0

            val batch = firestore.batch()
            batch.delete(contributionRef)
            batch.update(firestore.collection("chamas").document(chamaId),
                "totalSavings", FieldValue.increment(-amount))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ----------------------------------------------------------------------
    // Member management
    // ----------------------------------------------------------------------

    suspend fun promoteMember(chamaId: String, userId: String): Result<Unit> {
        val currentUserId = currentUid
        if (currentUserId.isEmpty()) return Result.failure(Exception("Not logged in"))

        return try {
            val chamaRef = firestore.collection("chamas").document(chamaId)
            val snapshot = chamaRef.get().await()
            val members = (snapshot.get("members") as? List<*>)?.mapNotNull { member ->
                when (member) {
                    is Map<*, *> -> Member.fromMap(member as Map<String, Any>)
                    else -> null
                }
            } ?: emptyList()

            val memberIndex = members.indexOfFirst { it.userId == userId }
            if (memberIndex == -1) return Result.failure(Exception("Member not found"))

            val member = members[memberIndex]
            if (member.role == "admin") return Result.failure(Exception("Already admin"))

            val updatedMember = Member.fromMap(member.toMap().plus("role" to "admin"))
            val updatedMembers = members.toMutableList().apply { set(memberIndex, updatedMember) }

            val batch = firestore.batch()
            batch.update(chamaRef, "members", updatedMembers.map { it.toMap() })
            batch.update(chamaRef, "adminIds", FieldValue.arrayUnion(userId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeMember(chamaId: String, userId: String): Result<Unit> {
        val currentUserId = currentUid
        if (currentUserId.isEmpty()) return Result.failure(Exception("Not logged in"))

        return try {
            val chamaRef = firestore.collection("chamas").document(chamaId)
            val snapshot = chamaRef.get().await()
            val members = (snapshot.get("members") as? List<*>)?.mapNotNull { member ->
                when (member) {
                    is Map<*, *> -> Member.fromMap(member as Map<String, Any>)
                    else -> null
                }
            } ?: emptyList()
            if (members.none { it.userId == userId }) return Result.failure(Exception("Member not found"))

            val updatedMembers = members.filter { it.userId != userId }
            val memberIds = snapshot.get("memberIds") as? List<String> ?: members.map { it.userId }
            val updatedMemberIds = memberIds.filter { it != userId }
            val adminIds = snapshot.get("adminIds") as? List<String> ?: emptyList()
            val updatedAdminIds = adminIds.filter { it != userId }

            val batch = firestore.batch()
            batch.update(chamaRef, "members", updatedMembers.map { it.toMap() })
            batch.update(chamaRef, "memberIds", updatedMemberIds)
            batch.update(chamaRef, "adminIds", updatedAdminIds)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ----------------------------------------------------------------------
    // Utils
    // ----------------------------------------------------------------------

    fun getCurrentUserId(): String = currentUid

    private fun docToChama(doc: DocumentSnapshot): Chama {
        val membersList = doc.get("members") as? List<*> ?: emptyList<Any>()
        val members = membersList.mapNotNull { member ->
            when (member) {
                is Map<*, *> -> Member.fromMap(member as Map<String, Any>)
                else -> null
            }
        }
        return Chama(
            id = doc.id,
            name = doc.getString("name") ?: "",
            adminId = doc.getString("adminId") ?: "",
            ownerId = doc.getString("ownerId") ?: "",
            inviteCode = doc.getString("inviteCode") ?: "",
            createdBy = doc.getString("createdBy") ?: "",
            createdAt = doc.getLong("createdAt") ?: 0L,
            members = members,
            memberIds = doc.get("memberIds") as? List<String> ?: members.map { it.userId },
            adminIds = doc.get("adminIds") as? List<String> ?: emptyList(),
            totalSavings = doc.getDouble("totalSavings") ?: 0.0
        )
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return (1..6).map { chars.random() }.joinToString("")
    }
}