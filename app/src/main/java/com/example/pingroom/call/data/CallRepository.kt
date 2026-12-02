package com.example.pingroom.call.data

import android.util.Log
import com.example.pingroom.data.model.CallQualityMetrics
import com.example.pingroom.data.model.CallSessionStatus
import com.example.pingroom.data.model.CallSignaling
import com.example.pingroom.data.model.CallType
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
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

    suspend fun markRinging(callId: String)
    suspend fun answerCall(callId: String, answerSdp: String): Result<Unit>
    suspend fun updateOfferSdp(callId: String, offerSdp: String): Result<Unit>
    suspend fun updateAnswerSdp(callId: String, answerSdp: String): Result<Unit>
    suspend fun addCandidate(callId: String, isCaller: Boolean, sdpMid: String, sdpMLineIndex: Int, sdp: String)
    suspend fun endCall(
        callId: String,
        durationSeconds: Long,
        metrics: CallQualityMetrics? = null,
        endReason: String = "ENDED"
    )
    suspend fun declineCall(callId: String)
    suspend fun markMissed(callId: String)
    suspend fun updateCallType(callId: String, type: CallType)
    suspend fun requestSwitchToVideo(callId: String, requesterUid: String, targetType: CallType)
    suspend fun clearSwitchRequest(callId: String)
    suspend fun requestRecordingConsent(callId: String, requesterUid: String?)
    suspend fun setRecordingActive(callId: String, activeByUid: String?)
    suspend fun sendCallReaction(callId: String, reactionPayload: String, senderUid: String)
    suspend fun inviteParticipant(callId: String, participantUid: String): Result<Unit>
    suspend fun getCallById(callId: String): CallSignaling?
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
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("CallRepository", "listenToCallSession error for $callId: ${error.message}")
                    return@addSnapshotListener
                }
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
            Log.e("CallRepository", "initiateCall failed for $callId", e)
            Result.failure(e)
        }
    }

    override suspend fun markRinging(callId: String) {
        try {
            firestore.collection("calls").document(callId)
                .update("status", CallSessionStatus.RINGING.name)
                .await()
        } catch (_: Exception) {}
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
            Log.e("CallRepository", "answerCall failed for $callId", e)
            Result.failure(e)
        }
    }

    override suspend fun updateOfferSdp(callId: String, offerSdp: String): Result<Unit> {
        return try {
            firestore.collection("calls").document(callId).update("offerSdp", offerSdp).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateAnswerSdp(callId: String, answerSdp: String): Result<Unit> {
        return try {
            firestore.collection("calls").document(callId).update("answerSdp", answerSdp).await()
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
        } catch (e: Exception) {
            Log.w("CallRepository", "addCandidate failed for $callId/$isCaller: ${e.message}")
        }
    }

    override suspend fun endCall(
        callId: String,
        durationSeconds: Long,
        metrics: CallQualityMetrics?,
        endReason: String
    ) {
        try {
            val updates = mutableMapOf<String, Any>(
                "status" to CallSessionStatus.ENDED.name,
                "endedAt" to System.currentTimeMillis(),
                "durationSeconds" to durationSeconds,
                "endReason" to endReason
            )
            if (metrics != null) {
                updates["avgBitrateKbps"] = metrics.avgBitrateKbps
                updates["rttMs"] = metrics.rttMs
                updates["packetLossPct"] = metrics.packetLossPct
                updates["resolution"] = metrics.resolution
                updates["fps"] = metrics.fps
                updates["codec"] = metrics.codec
            }
            firestore.collection("calls").document(callId).update(updates).await()
        } catch (_: Exception) {}
    }

    override suspend fun declineCall(callId: String) {
        try {
            firestore.collection("calls").document(callId).update(
                mapOf(
                    "status" to CallSessionStatus.DECLINED.name,
                    "endedAt" to System.currentTimeMillis(),
                    "endReason" to "DECLINED"
                )
            ).await()
        } catch (_: Exception) {}
    }

    override suspend fun markMissed(callId: String) {
        try {
            firestore.collection("calls").document(callId).update(
                mapOf(
                    "status" to CallSessionStatus.MISSED.name,
                    "endedAt" to System.currentTimeMillis(),
                    "endReason" to "MISSED"
                )
            ).await()
        } catch (_: Exception) {}
    }

    override suspend fun updateCallType(callId: String, type: CallType) {
        try {
            firestore.collection("calls").document(callId).update("type", type.name).await()
        } catch (_: Exception) {}
    }

    override suspend fun requestSwitchToVideo(callId: String, requesterUid: String, targetType: CallType) {
        try {
            firestore.collection("calls").document(callId).update(
                mapOf(
                    "switchRequestedBy" to requesterUid,
                    "switchTargetType" to targetType.name
                )
            ).await()
        } catch (_: Exception) {}
    }

    override suspend fun clearSwitchRequest(callId: String) {
        try {
            firestore.collection("calls").document(callId).update(
                mapOf(
                    "switchRequestedBy" to null,
                    "switchTargetType" to null
                )
            ).await()
        } catch (_: Exception) {}
    }

    override suspend fun requestRecordingConsent(callId: String, requesterUid: String?) {
        try {
            firestore.collection("calls").document(callId)
                .update("recordingRequestedBy", requesterUid)
                .await()
        } catch (_: Exception) {}
    }

    override suspend fun setRecordingActive(callId: String, activeByUid: String?) {
        try {
            firestore.collection("calls").document(callId).update(
                mapOf(
                    "recordingRequestedBy" to null,
                    "recordingActiveBy" to activeByUid
                )
            ).await()
        } catch (_: Exception) {}
    }

    override suspend fun sendCallReaction(callId: String, reactionPayload: String, senderUid: String) {
        try {
            firestore.collection("calls").document(callId).update(
                mapOf(
                    "lastReaction" to reactionPayload,
                    "lastReactionAt" to System.currentTimeMillis(),
                    "lastReactionBy" to senderUid
                )
            ).await()
        } catch (_: Exception) {}
    }

    override suspend fun inviteParticipant(callId: String, participantUid: String): Result<Unit> {
        return try {
            firestore.collection("calls").document(callId).update(
                "invitedParticipantUids", FieldValue.arrayUnion(participantUid)
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getCallById(callId: String): CallSignaling? {
        return try {
            firestore.collection("calls").document(callId).get().await()
                .toObject(CallSignaling::class.java)
        } catch (_: Exception) {
            null
        }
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
        status in setOf(CallSessionStatus.ENDED, CallSessionStatus.DECLINED, CallSessionStatus.MISSED)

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
                .filter { it.isHistoryEntry() }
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
