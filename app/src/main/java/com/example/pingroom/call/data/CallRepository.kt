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
import java.util.UUID

interface CallRepository {
    fun listenToIncomingCalls(userId: String): Flow<CallSignaling?>
    fun listenToCallSession(callId: String): Flow<CallSignaling?>
    fun listenToCallerCandidates(callId: String): Flow<List<Map<String, Any>>>
    fun listenToReceiverCandidates(callId: String): Flow<List<Map<String, Any>>>

    suspend fun initiateCall(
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
            val callId = UUID.randomUUID().toString()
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
                .filter { it.status in listOf(CallSessionStatus.CONNECTED, CallSessionStatus.ENDED, CallSessionStatus.DECLINED) }
                .sortedByDescending { it.createdAt }
            trySend(combined)
        }

        val reg1 = firestore.collection("calls")
            .whereEqualTo("callerUid", userId)
            .addSnapshotListener { snapshot, _ ->
                callerCalls = snapshot?.documents?.mapNotNull { it.toObject(CallSignaling::class.java) } ?: emptyList()
                emitCombined()
            }

        val reg2 = firestore.collection("calls")
            .whereEqualTo("receiverUid", userId)
            .addSnapshotListener { snapshot, _ ->
                receiverCalls = snapshot?.documents?.mapNotNull { it.toObject(CallSignaling::class.java) } ?: emptyList()
                emitCombined()
            }

        awaitClose {
            reg1.remove()
            reg2.remove()
        }
    }
}
