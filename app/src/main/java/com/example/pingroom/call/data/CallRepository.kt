package com.example.pingroom.call.data

import com.example.pingroom.data.model.CallSessionStatus
import com.example.pingroom.data.model.CallSignaling
import com.example.pingroom.data.model.CallType
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

interface CallRepository {
    fun listenToIncomingCalls(userId: String): Flow<CallSignaling?>
    fun listenToCallSession(callId: String): Flow<CallSignaling?>
    fun listenToCallerCandidates(callId: String): Flow<List<Map<String, Any>>>
    fun listenToReceiverCandidates(callId: String): Flow<List<Map<String, Any>>>

    suspend fun initiateCall(
        callId: String,
        callerUid: String,
        callerName: String,
        callerPhotoUrl: String,
        receiverUid: String,
        receiverName: String = "",
        receiverPhotoUrl: String = "",
        type: CallType,
        offerSdp: String
    ): Result<CallSignaling>

    suspend fun answerCall(callId: String, answerSdp: String): Result<Unit>
    suspend fun addCandidate(callId: String, isCaller: Boolean, sdpMid: String, sdpMLineIndex: Int, sdp: String)
    suspend fun endCall(callId: String, durationSeconds: Long)
    suspend fun declineCall(callId: String)
    suspend fun deleteCallHistoryItem(callId: String, userId: String): Result<Unit>
    suspend fun clearCallHistory(userId: String): Result<Int>
    fun getCallHistory(userId: String): Flow<List<CallSignaling>>
}

class CallRepositoryImpl(
    private val firestore: FirebaseFirestore = try { FirebaseFirestore.getInstance() } catch (_: Exception) { FirebaseFirestore.getInstance() }
) : CallRepository {

    override fun listenToIncomingCalls(userId: String): Flow<CallSignaling?> = callbackFlow {
        if (userId.isBlank()) {
            trySend(null)
            awaitClose {}
            return@callbackFlow
        }
        val listener = firestore.collection("calls")
            .whereEqualTo("receiverUid", userId)
            .whereEqualTo("status", CallSessionStatus.CALLING.name)
            .limit(1)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                val call = snapshot?.documents?.firstOrNull()?.toObject(CallSignaling::class.java)
                trySend(call)
            }
        awaitClose { listener.remove() }
    }

    override fun listenToCallSession(callId: String): Flow<CallSignaling?> = callbackFlow {
        val listener = firestore.collection("calls").document(callId)
            .addSnapshotListener { snapshot, _ ->
                val call = snapshot?.toObject(CallSignaling::class.java)
                trySend(call)
            }
        awaitClose { listener.remove() }
    }

    override fun listenToCallerCandidates(callId: String): Flow<List<Map<String, Any>>> = callbackFlow {
        val listener = firestore.collection("calls").document(callId)
            .collection("callerCandidates")
            .addSnapshotListener { snapshot, _ ->
                val candidates = snapshot?.documents?.mapNotNull { it.data } ?: emptyList()
                trySend(candidates)
            }
        awaitClose { listener.remove() }
    }

    override fun listenToReceiverCandidates(callId: String): Flow<List<Map<String, Any>>> = callbackFlow {
        val listener = firestore.collection("calls").document(callId)
            .collection("receiverCandidates")
            .addSnapshotListener { snapshot, _ ->
                val candidates = snapshot?.documents?.mapNotNull { it.data } ?: emptyList()
                trySend(candidates)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun initiateCall(
        callId: String,
        callerUid: String,
        callerName: String,
        callerPhotoUrl: String,
        receiverUid: String,
        receiverName: String,
        receiverPhotoUrl: String,
        type: CallType,
        offerSdp: String
    ): Result<CallSignaling> {
        return try {
            val callSession = CallSignaling(
                callId = callId,
                callerUid = callerUid,
                callerName = callerName,
                callerPhotoUrl = callerPhotoUrl,
                receiverUid = receiverUid,
                receiverName = receiverName,
                receiverPhotoUrl = receiverPhotoUrl,
                participants = listOf(callerUid, receiverUid),
                type = type,
                status = CallSessionStatus.CALLING,
                offerSdp = offerSdp,
                createdAt = System.currentTimeMillis()
            )

            firestore.collection("calls").document(callId).set(callSession).await()
            Result.success(callSession)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun answerCall(callId: String, answerSdp: String): Result<Unit> {
        return try {
            firestore.collection("calls").document(callId).update(
                mapOf(
                    "status" to CallSessionStatus.CONNECTED.name,
                    "answerSdp" to answerSdp
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addCandidate(
        callId: String,
        isCaller: Boolean,
        sdpMid: String,
        sdpMLineIndex: Int,
        sdp: String
    ) {
        try {
            val subcollection = if (isCaller) "callerCandidates" else "receiverCandidates"
            val candidateMap = mapOf(
                "sdpMid" to sdpMid,
                "sdpMLineIndex" to sdpMLineIndex,
                "sdp" to sdp,
                "timestamp" to System.currentTimeMillis()
            )
            firestore.collection("calls").document(callId)
                .collection(subcollection)
                .add(candidateMap)
                .await()
        } catch (_: Exception) {}
    }

    override suspend fun endCall(callId: String, durationSeconds: Long) {
        try {
            firestore.collection("calls").document(callId).update(
                mapOf(
                    "status" to CallSessionStatus.ENDED.name,
                    "endedAt" to System.currentTimeMillis(),
                    "durationSeconds" to durationSeconds
                )
            ).await()
        } catch (_: Exception) {}
    }

    override suspend fun declineCall(callId: String) {
        try {
            firestore.collection("calls").document(callId).update(
                mapOf(
                    "status" to CallSessionStatus.DECLINED.name,
                    "endedAt" to System.currentTimeMillis()
                )
            ).await()
        } catch (_: Exception) {}
    }

    override suspend fun deleteCallHistoryItem(callId: String, userId: String): Result<Unit> {
        return try {
            val callRef = firestore.collection("calls").document(callId)
            val snapshot = callRef.get().await()
            val call = snapshot.toObject(CallSignaling::class.java)
                ?: throw IllegalStateException("Call history item no longer exists")
            if (userId != call.callerUid && userId != call.receiverUid) {
                throw SecurityException("You cannot delete this call")
            }
            if (!call.isHistoryEntry()) {
                throw IllegalStateException("An active call cannot be deleted from history")
            }
            deleteCallDocument(callRef)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun clearCallHistory(userId: String): Result<Int> {
        if (userId.isBlank()) return Result.failure(IllegalArgumentException("User is not signed in"))
        return try {
            val callerSnapshot = firestore.collection("calls")
                .whereEqualTo("callerUid", userId)
                .get().await()
            val receiverSnapshot = firestore.collection("calls")
                .whereEqualTo("receiverUid", userId)
                .get().await()
            val historyCalls = (callerSnapshot.documents + receiverSnapshot.documents)
                .distinctBy { it.id }
                .filter { it.toObject(CallSignaling::class.java)?.isHistoryEntry() == true }

            historyCalls.forEach { deleteCallDocument(it.reference) }
            Result.success(historyCalls.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun CallSignaling.isHistoryEntry(): Boolean =
        status in setOf(CallSessionStatus.ENDED, CallSessionStatus.DECLINED)

    private suspend fun deleteCallDocument(callRef: com.google.firebase.firestore.DocumentReference) {
        for (collectionName in listOf("callerCandidates", "receiverCandidates")) {
            val candidates = callRef.collection(collectionName).get().await().documents
            candidates.chunked(450).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
        callRef.delete().await()
    }

    override fun getCallHistory(userId: String): Flow<List<CallSignaling>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        var callerCalls = emptyList<CallSignaling>()
        var receiverCalls = emptyList<CallSignaling>()

        fun emitCombined() {
            val combined = (callerCalls + receiverCalls)
                .distinctBy { it.callId }
                .filter { it.status in listOf(CallSessionStatus.ENDED, CallSessionStatus.DECLINED) }
                .sortedByDescending { it.createdAt }
            trySend(combined)
        }

        val reg1 = firestore.collection("calls")
            .whereEqualTo("callerUid", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    callerCalls = emptyList()
                    emitCombined()
                    return@addSnapshotListener
                }
                callerCalls = snapshot?.documents?.mapNotNull { it.toObject(CallSignaling::class.java) } ?: emptyList()
                emitCombined()
            }

        val reg2 = firestore.collection("calls")
            .whereEqualTo("receiverUid", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    receiverCalls = emptyList()
                    emitCombined()
                    return@addSnapshotListener
                }
                receiverCalls = snapshot?.documents?.mapNotNull { it.toObject(CallSignaling::class.java) } ?: emptyList()
                emitCombined()
            }

        awaitClose {
            reg1.remove()
            reg2.remove()
        }
    }
}
