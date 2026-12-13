package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.BuildCheckStatus
import com.example.model.EvidenceCategory
import com.example.model.EvidenceEntry
import com.example.model.EvidenceSeverity
import com.example.model.ProjectPhase
import com.example.model.TargetFormat
import com.example.model.WorkbenchSettings
import com.example.model.WorkflowSession
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeSessions(userId: String): Flow<List<WorkflowSession>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/sessions"
        emitAll(
            db.collection("users").document(userId).collection("sessions")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WorkflowSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeEvidence(userId: String): Flow<List<EvidenceEntry>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/evidence"
        emitAll(
            db.collection("users").document(userId).collection("evidence")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        EvidenceEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(userId: String): Flow<WorkbenchSettings?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/settings/preferences"
        emitAll(
            db.collection("users").document(userId).collection("settings").document("preferences")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            WorkbenchSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createSession(
        userId: String,
        name: String,
        targetName: String,
        targetFormat: TargetFormat,
        targetSha256: String,
        targetSizeBytes: Long,
        workspaceLabel: String,
        summary: String
    ): Result<String> {
        var docPath = "users/$userId/sessions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid).collection("sessions").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to name.trim().ifEmpty { "Session" }.take(100),
                "targetName" to targetName.trim().ifEmpty { "target.bin" }.take(120),
                "targetFormat" to targetFormat.wireName,
                "targetSha256" to targetSha256.take(128),
                "targetSizeBytes" to targetSizeBytes.coerceAtLeast(0L),
                "projectPhase" to ProjectPhase.INSPECTING.wireName,
                "workspaceLabel" to workspaceLabel.take(120),
                "activeTool" to "deep.rs",
                "summary" to summary.take(2000),
                "reconstructedCode" to "",
                "buildCheckStatus" to BuildCheckStatus.PENDING.wireName,
                "buildCheckReport" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSession(
        userId: String,
        sessionId: String,
        updates: Map<String, Any>
    ): Result<Unit> {
        var docPath = "users/$userId/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(sessionId.isNotBlank()) { "Session ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
            docPath = docRef.path
            val safePayload = updates.toMutableMap().apply {
                remove("id")
                remove("userId")
                remove("createdAt")
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(safePayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(userId: String, sessionId: String): Result<Unit> {
        val docPath = "users/$userId/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid).collection("sessions").document(sessionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun appendEvidence(
        userId: String,
        sessionId: String,
        toolModule: String,
        category: EvidenceCategory,
        title: String,
        detail: String,
        digest: String,
        severity: EvidenceSeverity
    ): Result<Unit> {
        var docPath = "users/$userId/evidence"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(sessionId.isNotBlank()) { "Parent sessionId must not be blank" }
            val docRef = db.collection("users").document(uid).collection("evidence").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "sessionId" to sessionId,
                "toolModule" to toolModule.ifBlank { "deep.rs" }.take(64),
                "category" to category.wireName,
                "title" to title.ifBlank { "Inspection event" }.take(140),
                "detail" to detail.take(8000),
                "digest" to digest.take(128),
                "severity" to severity.wireName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEvidence(userId: String, entryId: String): Result<Unit> {
        val docPath = "users/$userId/evidence/$entryId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid).collection("evidence").document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSettings(
        userId: String,
        preferredModel: String,
        thinkingDepth: String,
        renderBackendUrl: String,
        githubRepoSlug: String,
        autoRecordEvidence: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId/settings/preferences"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid).collection("settings").document("preferences")
            val existing = docRef.get().await()
            val safeModel = if (preferredModel in setOf("gemini-4-hydrogen", "gemini-3.5-flash-lite")) {
                preferredModel
            } else "gemini-4-hydrogen"
            val safeDepth = if (thinkingDepth in setOf("LOW", "MINIMAL")) thinkingDepth else "LOW"
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "preferredModel" to safeModel,
                        "thinkingDepth" to safeDepth,
                        "renderBackendUrl" to renderBackendUrl.trim().take(500),
                        "githubRepoSlug" to githubRepoSlug.trim().take(200),
                        "autoRecordEvidence" to autoRecordEvidence,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "preferredModel" to safeModel,
                        "thinkingDepth" to safeDepth,
                        "renderBackendUrl" to renderBackendUrl.trim().take(500),
                        "githubRepoSlug" to githubRepoSlug.trim().take(200),
                        "autoRecordEvidence" to autoRecordEvidence,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
