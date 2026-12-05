package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AuditLogDocument
import com.example.data.model.CorporateEmployee
import com.example.data.model.CorporateRole
import com.example.data.model.EmployeeDisciplineStat
import com.example.data.model.GeneratedReportDocument
import com.example.data.model.GroupStatBreakdown
import com.example.data.model.MemberApprovalStatus
import com.example.data.model.PhotoReportItem
import com.example.data.model.RecurrenceRule
import com.example.data.model.ReportTemplateDocument
import com.example.data.model.SiteMemberDocument
import com.example.data.model.StatisticsSummary
import com.example.data.model.StatusHistoryEntry
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskCommentItem
import com.example.data.model.TaskDocument
import com.example.data.model.TaskDraft
import com.example.data.model.TaskPhotoDocument
import com.example.data.model.TaskStatus
import com.example.data.model.UserProfile
import com.example.data.model.WorkGroup
import com.example.data.seed.CorporateSeedData
import com.example.ui.components.PhotoCaptureUtils
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class EzhednevnikRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun authUidFlow(): Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.uid)
        }
        try {
            auth.addAuthStateListener(listener)
            trySend(auth.currentUser?.uid)
        } catch (_: Exception) {
            trySend(null)
        }
        awaitClose {
            try {
                auth.removeAuthStateListener(listener)
            } catch (_: Exception) {
            }
        }
    }.distinctUntilChanged()

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun nowTimeText(): String =
        SimpleDateFormat("dd.MM HH:mm", Locale.forLanguageTag("ru")).format(Date())

    // --- REALTIME OBSERVATION FLOWS ---

    fun observeUserProfile(userId: String = ""): Flow<UserProfile?> = authUidFlow().flatMapLatest { authUid ->
        if (authUid.isNullOrBlank()) {
            flowOf(null)
        } else {
            val uid = userId.ifBlank { authUid }
            val path = "users/$uid"
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    logStreamErrorIfActive(error, OperationType.GET, path, authUid)
                    emit(null)
                }
        }
    }

    fun observeTasks(userId: String = ""): Flow<List<TaskDocument>> = authUidFlow().flatMapLatest { authUid ->
        if (authUid.isNullOrBlank()) {
            flowOf(emptyList())
        } else {
            val path = "tasks"
            db.collection(path)
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.toObjects(
                        TaskDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<TaskDocument> { it.taskStatus.isTerminalOrDone }
                            .thenBy { it.dueDateEpochDay }
                            .thenByDescending { it.taskPriority.weight }
                    )
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    logStreamErrorIfActive(error, OperationType.LIST, path, authUid)
                    emit(emptyList())
                }
        }
    }

    fun observeReportTemplates(userId: String = ""): Flow<List<ReportTemplateDocument>> = authUidFlow().flatMapLatest { authUid ->
        if (authUid.isNullOrBlank()) {
            flowOf(emptyList())
        } else {
            val uid = userId.ifBlank { authUid }
            val path = "report_templates"
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.toObjects(
                        ReportTemplateDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    logStreamErrorIfActive(error, OperationType.LIST, path, authUid)
                    emit(emptyList())
                }
        }
    }

    fun observeGeneratedReports(userId: String = ""): Flow<List<GeneratedReportDocument>> = authUidFlow().flatMapLatest { authUid ->
        if (authUid.isNullOrBlank()) {
            flowOf(emptyList())
        } else {
            val uid = userId.ifBlank { authUid }
            val path = "generated_reports"
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.toObjects(
                        GeneratedReportDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    logStreamErrorIfActive(error, OperationType.LIST, path, authUid)
                    emit(emptyList())
                }
        }
    }

    fun observeAuditLogs(userId: String = ""): Flow<List<AuditLogDocument>> = authUidFlow().flatMapLatest { authUid ->
        if (authUid.isNullOrBlank()) {
            flowOf(emptyList())
        } else {
            val uid = userId.ifBlank { authUid }
            val path = "audit_logs"
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.toObjects(
                        AuditLogDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    logStreamErrorIfActive(error, OperationType.LIST, path, authUid)
                    emit(emptyList())
                }
        }
    }

    fun observeSiteMembers(): Flow<List<SiteMemberDocument>> = authUidFlow().flatMapLatest { authUid ->
        if (authUid.isNullOrBlank()) {
            flowOf(emptyList())
        } else {
            val path = "site_members"
            db.collection(path)
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.toObjects(
                        SiteMemberDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<SiteMemberDocument> { !it.isPendingRole }
                            .thenBy { it.fullName }
                    )
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    logStreamErrorIfActive(error, OperationType.LIST, path, authUid)
                    emit(emptyList())
                }
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    // --- SEEDING & WORKSPACE INITIALIZATION ---

    suspend fun ensureWorkspaceSeeded(displayName: String = "Руководитель"): Result<Unit> = runCatching {
        val uid = requireUserId()
        val userRef = db.collection("users").document(uid)
        val userSnap = try {
            userRef.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, userRef.path)
            throw e
        }

        if (!userSnap.exists()) {
            val profilePayload = mapOf(
                "userId" to uid,
                "displayName" to displayName.ifBlank { "Руководитель" }.take(100),
                "siteName" to CorporateSeedData.DEFAULT_SITE_NAME,
                "activePersonaId" to uid,
                "biometricEnabled" to true,
                "notificationsEnabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                userRef.set(profilePayload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, userRef.path)
                throw e
            }
        }

        // Purge any legacy fake seed tasks and fake accounts from previous versions
        purgeLegacyFakeSeedData(uid)
    }

    suspend fun purgeLegacyFakeSeedData(uid: String = auth.currentUser?.uid ?: "") {
        if (uid.isBlank()) return
        try {
            val batch = db.batch()
            for (i in 1..8) {
                batch.delete(db.collection("tasks").document("${uid}_seed_task_$i"))
                batch.delete(db.collection("tasks").document("seed_task_$i"))
            }
            listOf(
                "emp_head_1",
                "emp_itr_1",
                "emp_itr_2",
                "emp_worker_1",
                "emp_worker_2",
                "emp_worker_3",
                "emp_worker_4",
                "pending_emp_1",
                "pending_emp_2"
            ).forEach { fakeId ->
                batch.delete(db.collection("site_members").document(fakeId))
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Ignore if already purged or offline
        }
    }

    suspend fun fetchAllSiteMembersOnce(): List<SiteMemberDocument> {
        if (auth.currentUser == null) return emptyList()
        return try {
            val snap = db.collection("site_members").get().await()
            snap.toObjects(
                SiteMemberDocument::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedWith(
                compareBy<SiteMemberDocument> { !it.isPendingRole }
                    .thenBy { it.fullName }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchSiteMemberByIdOrEmail(
        rawMemberId: String,
        email: String
    ): SiteMemberDocument? {
        if (auth.currentUser == null) return null
        val normalizedEmail = email.trim().lowercase()
        val canonicalId = SiteMemberDocument.canonicalMemberId(rawMemberId, normalizedEmail)
        if (normalizedEmail.isNotBlank() && !normalizedEmail.endsWith("@site1.ru")) {
            val byEmail = try {
                db.collection("site_members")
                    .whereEqualTo("email", normalizedEmail)
                    .get()
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val docs = byEmail?.toObjects(
                SiteMemberDocument::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).orEmpty()
            // Prefer an approved document if multiple exist
            val approved = docs.firstOrNull { !it.isPendingRole && !it.isRejected }
            if (approved != null) return approved
            if (docs.isNotEmpty()) return docs.first()
        }
        for (candidateId in listOf(canonicalId, rawMemberId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")).distinct()) {
            if (candidateId.isBlank()) continue
            val snap = try {
                db.collection("site_members").document(candidateId).get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (snap != null && snap.exists()) {
                val obj = snap.toObject(
                    SiteMemberDocument::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (obj != null) return obj
            }
        }
        return null
    }

    suspend fun registerOrResolveSiteMember(
        rawMemberId: String,
        email: String,
        fullName: String,
        position: String = "Специалист участка",
        requestedGroup: WorkGroup = CorporateSeedData.workGroups.first(),
        siteName: String = "",
        forceHeadActivation: Boolean = false,
        forceUpdatePendingDetails: Boolean = false
    ): Result<SiteMemberDocument> = runCatching {
        val normalizedEmail = email.trim().lowercase()
        val safeMemberId = SiteMemberDocument.canonicalMemberId(rawMemberId, normalizedEmail)
        val effectiveEmail = normalizedEmail.ifBlank { "$safeMemberId@site1.ru" }
        val isAutoAdmin = forceHeadActivation || SiteMemberDocument.isRootAdminEmail(effectiveEmail)

        val resolvedRole = if (isAutoAdmin) CorporateRole.ADMIN.code else "PENDING"
        val resolvedStatus = if (isAutoAdmin) {
            MemberApprovalStatus.APPROVED.code
        } else {
            MemberApprovalStatus.PENDING.code
        }
        val resolvedGroup = if (isAutoAdmin) {
            requestedGroup.takeIf { it.name.isNotBlank() } ?: CorporateSeedData.workGroups.last()
        } else {
            requestedGroup
        }
        val resolvedPosition = if (isAutoAdmin) {
            position.ifBlank { "Администратор системы" }
        } else {
            position.ifBlank { "Специалист участка" }
        }
        val resolvedSite = siteName.trim().ifBlank { CorporateSeedData.DEFAULT_SITE_NAME }

        val templateDoc = SiteMemberDocument(
            id = safeMemberId,
            memberId = safeMemberId,
            email = effectiveEmail,
            fullName = fullName.ifBlank { "Сотрудник участка" },
            position = resolvedPosition,
            role = resolvedRole,
            approvalStatus = resolvedStatus,
            groupId = resolvedGroup.id.ifBlank { "grp_monolith" },
            groupName = resolvedGroup.name.ifBlank { "Основное подразделение" },
            siteName = resolvedSite
        )
        val encodedMeta = templateDoc.encodeApprovedByForFirestore(
            approverName = if (isAutoAdmin) "Администратор" else "Заявка",
            explicitSiteName = resolvedSite,
            isAdminRole = isAutoAdmin
        )

        if (auth.currentUser != null) {
            // Check if pre-registered by email or already registered by memberId
            val existingByEmail = try {
                db.collection("site_members")
                    .whereEqualTo("email", effectiveEmail)
                    .get()
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

            val emailDocs = existingByEmail?.documents.orEmpty()
            val approvedDoc = emailDocs.firstOrNull { doc ->
                val obj = doc.toObject(SiteMemberDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                obj != null && !obj.isPendingRole && !obj.isRejected
            } ?: emailDocs.firstOrNull()

            if (approvedDoc != null && approvedDoc.exists()) {
                val existingObj = approvedDoc.toObject(
                    SiteMemberDocument::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existingObj != null) {
                    if (isAutoAdmin && existingObj.parsedRoleOrNull != CorporateRole.ADMIN) {
                        runCatching {
                            approvedDoc.reference.update(
                                mapOf(
                                    "role" to CorporateRole.ADMIN.code,
                                    "approvalStatus" to MemberApprovalStatus.APPROVED.code,
                                    "position" to resolvedPosition.take(120),
                                    "approvedByName" to encodedMeta,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                        return@runCatching existingObj.copy(
                            role = CorporateRole.ADMIN.code,
                            approvalStatus = MemberApprovalStatus.APPROVED.code,
                            position = resolvedPosition,
                            approvedByName = encodedMeta,
                            siteName = resolvedSite
                        )
                    }
                    // If user is still pending (or re-applying after rejection), update their pending request details in Firestore
                    if (!isAutoAdmin && (existingObj.isPendingRole || existingObj.isRejected || forceUpdatePendingDetails)) {
                        val updatedPosition = if (forceUpdatePendingDetails || existingObj.position.isBlank() || existingObj.position == "Специалист участка" || existingObj.position == "Специалист") {
                            resolvedPosition
                        } else {
                            existingObj.position
                        }
                        val updatedGroupName = if (forceUpdatePendingDetails || existingObj.groupName.isBlank()) {
                            resolvedGroup.name
                        } else {
                            existingObj.groupName
                        }
                        val updatedGroupId = if (forceUpdatePendingDetails || existingObj.groupId.isBlank()) {
                            resolvedGroup.id
                        } else {
                            existingObj.groupId
                        }
                        val updatedSite = if (forceUpdatePendingDetails || existingObj.effectiveSiteName.isBlank()) {
                            resolvedSite
                        } else {
                            existingObj.effectiveSiteName
                        }
                        val newMeta = existingObj.encodeApprovedByForFirestore(
                            approverName = "Заявка",
                            explicitSiteName = updatedSite,
                            isAdminRole = false
                        )
                        val cleanFullName = fullName.ifBlank { existingObj.fullName }.ifBlank { "Сотрудник участка" }.take(120)
                        runCatching {
                            approvedDoc.reference.update(
                                mapOf(
                                    "email" to effectiveEmail.take(160),
                                    "fullName" to cleanFullName,
                                    "position" to updatedPosition.take(120),
                                    "role" to "PENDING",
                                    "approvalStatus" to MemberApprovalStatus.PENDING.code,
                                    "groupId" to updatedGroupId.ifBlank { "grp_monolith" }.take(64),
                                    "groupName" to updatedGroupName.ifBlank { "Основное подразделение" }.take(120),
                                    "approvedByName" to newMeta,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }.onFailure {
                            runCatching {
                                approvedDoc.reference.set(
                                    mapOf(
                                        "memberId" to safeMemberId,
                                        "email" to effectiveEmail.take(160),
                                        "fullName" to cleanFullName,
                                        "position" to updatedPosition.take(120),
                                        "role" to "PENDING",
                                        "approvalStatus" to MemberApprovalStatus.PENDING.code,
                                        "groupId" to updatedGroupId.ifBlank { "grp_monolith" }.take(64),
                                        "groupName" to updatedGroupName.ifBlank { "Основное подразделение" }.take(120),
                                        "approvedByName" to newMeta,
                                        "createdAt" to (existingObj.createdAt ?: FieldValue.serverTimestamp()),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            }
                        }
                        return@runCatching existingObj.copy(
                            email = effectiveEmail,
                            fullName = cleanFullName,
                            position = updatedPosition,
                            role = "PENDING",
                            approvalStatus = MemberApprovalStatus.PENDING.code,
                            groupId = updatedGroupId.ifBlank { "grp_monolith" },
                            groupName = updatedGroupName.ifBlank { "Основное подразделение" },
                            approvedByName = newMeta,
                            siteName = updatedSite
                        )
                    }
                    return@runCatching existingObj
                }
            }

            val docRef = db.collection("site_members").document(safeMemberId)
            val existingByIdSnap = try {
                docRef.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (existingByIdSnap != null && existingByIdSnap.exists()) {
                val existingObj = existingByIdSnap.toObject(
                    SiteMemberDocument::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existingObj != null) {
                    if (!isAutoAdmin && (existingObj.isPendingRole || existingObj.isRejected || forceUpdatePendingDetails)) {
                        val updatedSite = resolvedSite.ifBlank { existingObj.effectiveSiteName }
                        val newMeta = existingObj.encodeApprovedByForFirestore(
                            approverName = "Заявка",
                            explicitSiteName = updatedSite,
                            isAdminRole = false
                        )
                        val cleanFullName = fullName.ifBlank { existingObj.fullName }.ifBlank { "Сотрудник участка" }.take(120)
                        runCatching {
                            docRef.update(
                                mapOf(
                                    "email" to effectiveEmail.take(160),
                                    "fullName" to cleanFullName,
                                    "position" to resolvedPosition.take(120),
                                    "role" to "PENDING",
                                    "approvalStatus" to MemberApprovalStatus.PENDING.code,
                                    "groupId" to resolvedGroup.id.ifBlank { "grp_monolith" }.take(64),
                                    "groupName" to resolvedGroup.name.ifBlank { "Основное подразделение" }.take(120),
                                    "approvedByName" to newMeta,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }.onFailure {
                            runCatching {
                                docRef.set(
                                    mapOf(
                                        "memberId" to safeMemberId,
                                        "email" to effectiveEmail.take(160),
                                        "fullName" to cleanFullName,
                                        "position" to resolvedPosition.take(120),
                                        "role" to "PENDING",
                                        "approvalStatus" to MemberApprovalStatus.PENDING.code,
                                        "groupId" to resolvedGroup.id.ifBlank { "grp_monolith" }.take(64),
                                        "groupName" to resolvedGroup.name.ifBlank { "Основное подразделение" }.take(120),
                                        "approvedByName" to newMeta,
                                        "createdAt" to (existingObj.createdAt ?: FieldValue.serverTimestamp()),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            }
                        }
                        return@runCatching existingObj.copy(
                            email = effectiveEmail,
                            fullName = cleanFullName,
                            position = resolvedPosition,
                            role = "PENDING",
                            approvalStatus = MemberApprovalStatus.PENDING.code,
                            groupId = resolvedGroup.id.ifBlank { "grp_monolith" },
                            groupName = resolvedGroup.name.ifBlank { "Основное подразделение" },
                            approvedByName = newMeta,
                            siteName = updatedSite
                        )
                    }
                    return@runCatching existingObj
                }
            }

            val firestoreSafeRole = if (isAutoAdmin) CorporateRole.ADMIN.code else resolvedRole
            val payload = mutableMapOf<String, Any>(
                "memberId" to safeMemberId,
                "email" to effectiveEmail.take(160),
                "fullName" to fullName.ifBlank { "Сотрудник участка" }.take(120),
                "position" to resolvedPosition.take(120),
                "role" to firestoreSafeRole,
                "approvalStatus" to resolvedStatus,
                "groupId" to resolvedGroup.id.ifBlank { "grp_monolith" }.take(64),
                "groupName" to resolvedGroup.name.ifBlank { "Основное подразделение" }.take(120),
                "approvedByName" to encodedMeta,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path)
            }
        }

        templateDoc.copy(approvedByName = encodedMeta)
    }

    suspend fun assignRoleToSiteMember(
        actor: CorporateEmployee,
        targetMember: SiteMemberDocument,
        assignedRole: CorporateRole,
        assignedGroup: WorkGroup,
        customPosition: String? = null
    ): Result<SiteMemberDocument> = runCatching {
        if (!actor.role.isAdminOrHead) {
            throw IllegalAccessException("Назначать роли пользователям может только Администратор или Руководитель участка")
        }
        val safeId = SiteMemberDocument.canonicalMemberId(
            targetMember.memberId.ifBlank { targetMember.id },
            targetMember.email
        )
        val rawOriginalId = targetMember.memberId.ifBlank { targetMember.id }
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val newPosition = customPosition?.takeIf { it.isNotBlank() }
            ?: targetMember.position.ifBlank { assignedRole.titleRu }

        val encodedApprovedBy = targetMember.encodeApprovedByForFirestore(
            approverName = actor.fullName,
            isAdminRole = assignedRole == CorporateRole.ADMIN
        )
        val updatedMember = targetMember.copy(
            id = safeId,
            memberId = safeId,
            role = assignedRole.code,
            approvalStatus = MemberApprovalStatus.APPROVED.code,
            groupId = assignedGroup.id.ifBlank { "grp_monolith" },
            groupName = assignedGroup.name.ifBlank { "Основное подразделение" },
            position = newPosition,
            approvedByName = encodedApprovedBy
        )

        val currentUid = auth.currentUser?.uid
        if (currentUid != null) {
            val idsToUpdate = listOf(safeId, rawOriginalId).filter { it.isNotBlank() }.distinct()
            idsToUpdate.forEach { docId ->
                val docRef = db.collection("site_members").document(docId)
                val snap = try {
                    docRef.get().await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                if (snap != null && snap.exists()) {
                    docRef.update(
                        mapOf(
                            "role" to assignedRole.code,
                            "approvalStatus" to MemberApprovalStatus.APPROVED.code,
                            "groupId" to assignedGroup.id.ifBlank { "grp_monolith" }.take(64),
                            "groupName" to assignedGroup.name.ifBlank { "Основное подразделение" }.take(120),
                            "position" to newPosition.take(120),
                            "approvedByName" to encodedApprovedBy,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else if (docId == safeId) {
                    docRef.set(
                        mapOf(
                            "memberId" to safeId,
                            "email" to updatedMember.email.ifBlank { "$safeId@site1.ru" }.take(160),
                            "fullName" to updatedMember.fullName.ifBlank { "Сотрудник" }.take(120),
                            "position" to newPosition.take(120),
                            "role" to assignedRole.code,
                            "approvalStatus" to MemberApprovalStatus.APPROVED.code,
                            "groupId" to assignedGroup.id.ifBlank { "grp_monolith" }.take(64),
                            "groupName" to assignedGroup.name.ifBlank { "Основное подразделение" }.take(120),
                            "approvedByName" to encodedApprovedBy,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // Also update any other site_members docs matching by email
            val cleanEmail = updatedMember.email.trim().lowercase()
            if (cleanEmail.isNotBlank() && !cleanEmail.endsWith("@site1.ru")) {
                runCatching {
                    val byEmail = db.collection("site_members")
                        .whereEqualTo("email", cleanEmail)
                        .get()
                        .await()
                    byEmail.documents.forEach { doc ->
                        if (doc.id !in idsToUpdate) {
                            doc.reference.update(
                                mapOf(
                                    "role" to assignedRole.code,
                                    "approvalStatus" to MemberApprovalStatus.APPROVED.code,
                                    "groupId" to assignedGroup.id.ifBlank { "grp_monolith" }.take(64),
                                    "groupName" to assignedGroup.name.ifBlank { "Основное подразделение" }.take(120),
                                    "position" to newPosition.take(120),
                                    "approvedByName" to encodedApprovedBy,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                }
            }

            appendAuditLog(
                uid = currentUid,
                actor = actor,
                actionType = "ASSIGN_USER_ROLE",
                targetType = "USER",
                targetId = safeId,
                details = "Назначена роль «${assignedRole.titleRu}» и подразделение «${assignedGroup.name}» сотруднику ${updatedMember.fullName} (${updatedMember.email})"
            )
        }
        updatedMember
    }

    suspend fun rejectSiteMemberAccess(
        actor: CorporateEmployee,
        targetMember: SiteMemberDocument
    ): Result<SiteMemberDocument> = runCatching {
        if (!actor.role.isAdminOrHead) {
            throw IllegalAccessException("Отклонять заявки на вход может только Администратор или Руководитель участка")
        }
        val safeId = targetMember.memberId.ifBlank { targetMember.id }
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val updatedMember = targetMember.copy(
            approvalStatus = MemberApprovalStatus.REJECTED.code,
            approvedByName = actor.fullName
        )
        val currentUid = auth.currentUser?.uid
        if (currentUid != null) {
            val docRef = db.collection("site_members").document(safeId)
            try {
                docRef.update(
                    mapOf(
                        "approvalStatus" to MemberApprovalStatus.REJECTED.code,
                        "approvedByName" to actor.fullName.take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Ignore if only local seed
            }
            appendAuditLog(
                uid = currentUid,
                actor = actor,
                actionType = "REJECT_USER_ACCESS",
                targetType = "USER",
                targetId = safeId,
                details = "Отклонён доступ в систему пользователю ${targetMember.fullName} (${targetMember.email})"
            )
        }
        updatedMember
    }

    suspend fun preRegisterSiteMemberByEmail(
        actor: CorporateEmployee,
        email: String,
        fullName: String,
        position: String,
        assignedRole: CorporateRole,
        assignedGroup: WorkGroup,
        personnelNumber: String = "",
        siteName: String = "",
        phone: String = ""
    ): Result<SiteMemberDocument> = runCatching {
        if (!actor.role.isAdminOrHead) {
            throw IllegalAccessException("Регистрировать сотрудников и назначать роли может только Администратор или Руководитель")
        }
        require(fullName.isNotBlank()) { "Укажите ФИО сотрудника" }

        val normalizedEmail = email.trim().lowercase().ifBlank {
            "emp_${System.currentTimeMillis()}@site1.ru"
        }
        val fallbackEmpId = "emp_${normalizedEmail.replace(Regex("[^a-zA-Z0-9]"), "_").take(40)}"
        val safeId = SiteMemberDocument.canonicalMemberId(fallbackEmpId, normalizedEmail)
        val resolvedPosition = position.ifBlank { assignedRole.titleRu }

        val baseMember = SiteMemberDocument(
            id = safeId,
            memberId = safeId,
            email = normalizedEmail,
            fullName = fullName.trim(),
            position = resolvedPosition,
            role = assignedRole.code,
            approvalStatus = MemberApprovalStatus.APPROVED.code,
            groupId = assignedGroup.id,
            groupName = assignedGroup.name,
            approvedByName = actor.fullName,
            personnelNumber = personnelNumber.trim(),
            siteName = siteName.trim().ifBlank { actor.siteName },
            phone = phone.trim()
        )
        val encodedApprovedBy = baseMember.encodeApprovedByForFirestore(
            approverName = actor.fullName,
            explicitPersonnelNumber = personnelNumber.trim(),
            explicitSiteName = siteName.trim().ifBlank { actor.siteName },
            explicitPhone = phone.trim()
        )
        val newMember = baseMember.copy(approvedByName = encodedApprovedBy)

        val currentUid = auth.currentUser?.uid
        if (currentUid != null) {
            val docRef = db.collection("site_members").document(safeId)
            val snap = try {
                docRef.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (snap != null && snap.exists()) {
                docRef.update(
                    mapOf(
                        "email" to normalizedEmail.take(160),
                        "fullName" to newMember.fullName.take(120),
                        "position" to resolvedPosition.take(120),
                        "role" to assignedRole.code,
                        "approvalStatus" to MemberApprovalStatus.APPROVED.code,
                        "groupId" to assignedGroup.id.take(64),
                        "groupName" to assignedGroup.name.take(120),
                        "approvedByName" to encodedApprovedBy,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "memberId" to safeId,
                        "email" to normalizedEmail.take(160),
                        "fullName" to newMember.fullName.take(120),
                        "position" to resolvedPosition.take(120),
                        "role" to assignedRole.code,
                        "approvalStatus" to MemberApprovalStatus.APPROVED.code,
                        "groupId" to assignedGroup.id.take(64),
                        "groupName" to assignedGroup.name.take(120),
                        "approvedByName" to encodedApprovedBy,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            appendAuditLog(
                uid = currentUid,
                actor = actor,
                actionType = "PRE_REGISTER_USER",
                targetType = "USER",
                targetId = safeId,
                details = "Зарегистрирован сотрудник ${newMember.fullName} (таб. № ${personnelNumber.ifBlank { "—" }}, участок: ${newMember.effectiveSiteName}) с ролью «${assignedRole.titleRu}»"
            )
        }
        newMember
    }

    suspend fun updateSiteMemberDetails(
        actor: CorporateEmployee,
        updatedMember: SiteMemberDocument
    ): Result<SiteMemberDocument> = runCatching {
        val safeId = updatedMember.memberId.ifBlank { updatedMember.id }
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)
        val encodedApprovedBy = updatedMember.encodeApprovedByForFirestore(
            approverName = actor.fullName,
            isAdminRole = updatedMember.role.equals(CorporateRole.ADMIN.code, ignoreCase = true)
        )
        val normalizedMember = updatedMember.copy(
            id = safeId,
            memberId = safeId,
            approvedByName = encodedApprovedBy
        )

        val currentUid = auth.currentUser?.uid
        if (currentUid != null && safeId.isNotBlank()) {
            val docRef = db.collection("site_members").document(safeId)
            val snap = try {
                docRef.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val safeEmail = normalizedMember.email.ifBlank { "$safeId@site1.ru" }.take(160)
            val safeRole = when (normalizedMember.role) {
                in listOf("PENDING", "WORKER", "ITR", "HEAD", "ADMIN") -> normalizedMember.role
                else -> CorporateRole.WORKER.code
            }
            val safeStatus = normalizedMember.approvalStatus.takeIf {
                it in listOf("PENDING", "APPROVED", "REJECTED")
            } ?: MemberApprovalStatus.APPROVED.code

            val updateMap = mapOf(
                "email" to safeEmail,
                "fullName" to normalizedMember.fullName.ifBlank { "Сотрудник" }.take(120),
                "position" to normalizedMember.position.take(120),
                "role" to safeRole,
                "approvalStatus" to safeStatus,
                "groupId" to normalizedMember.groupId.ifBlank { "grp_monolith" }.take(64),
                "groupName" to normalizedMember.groupName.ifBlank { "Основное подразделение" }.take(120),
                "approvedByName" to encodedApprovedBy,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap != null && snap.exists()) {
                docRef.update(updateMap).await()
            } else {
                docRef.set(
                    updateMap + mapOf(
                        "memberId" to safeId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val cleanEmail = safeEmail.trim().lowercase()
            if (cleanEmail.isNotBlank() && !cleanEmail.endsWith("@site1.ru")) {
                runCatching {
                    val byEmail = db.collection("site_members")
                        .whereEqualTo("email", cleanEmail)
                        .get()
                        .await()
                    byEmail.documents.forEach { doc ->
                        if (doc.id != safeId) {
                            doc.reference.update(updateMap).await()
                        }
                    }
                }
            }

            appendAuditLog(
                uid = currentUid,
                actor = actor,
                actionType = "UPDATE_EMPLOYEE",
                targetType = "USER",
                targetId = safeId,
                details = "Обновлены данные сотрудника: ${normalizedMember.fullName}, должн.: ${normalizedMember.position}, таб. №: ${normalizedMember.effectivePersonnelNumber.ifBlank { "—" }}, участок: ${normalizedMember.effectiveSiteName}"
            )
        }
        normalizedMember
    }

    suspend fun updateOrganizationAndSiteProfile(
        orgName: String,
        siteName: String,
        subdivisions: List<String> = emptyList(),
        sites: List<String> = emptyList()
    ): Result<Unit> = runCatching {
        val currentUid = auth.currentUser?.uid ?: return@runCatching
        val combinedSiteLabel = "${orgName.trim()} • ${siteName.trim()}".take(160)
        val docRef = db.collection("users").document(currentUid)
        val snap = try {
            docRef.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (snap != null && snap.exists()) {
            docRef.update(
                mapOf(
                    "siteName" to combinedSiteLabel.ifBlank { CorporateSeedData.DEFAULT_SITE_NAME },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Сохраняем справочник подразделений и участков администратора в облако для всех устройств
        runCatching {
            val configRef = db.collection("site_members")
                .document(SiteMemberDocument.WORKSPACE_CONFIG_MEMBER_ID)
            val encodedSubdivisions = subdivisions.map { it.trim() }.filter { it.isNotBlank() }.distinct()
                .joinToString(";;").take(120)
            val encodedSites = sites.map { it.trim() }.filter { it.isNotBlank() }.distinct()
                .joinToString(";;").take(120)
            val configSnap = configRef.get().await()
            val payload = mapOf(
                "memberId" to SiteMemberDocument.WORKSPACE_CONFIG_MEMBER_ID,
                "email" to "config@site1.ru",
                "fullName" to orgName.trim().ifBlank { CorporateSeedData.DEFAULT_ORG_NAME }.take(120),
                "position" to encodedSites,
                "role" to CorporateRole.HEAD.code,
                "approvalStatus" to MemberApprovalStatus.APPROVED.code,
                "groupId" to "grp_control",
                "groupName" to encodedSubdivisions,
                "approvedByName" to siteName.trim().ifBlank { CorporateSeedData.DEFAULT_SITE_NAME }.take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (configSnap.exists()) {
                configRef.update(payload).await()
            } else {
                configRef.set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
        }
    }

    suspend fun switchActivePersona(
        personaId: String,
        biometricEnabled: Boolean? = null,
        notificationsEnabled: Boolean? = null
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        val employee = CorporateSeedData.findEmployee(personaId)
        val snap = docRef.get().await()
        if (!snap.exists()) {
            val createPayload = mapOf(
                "userId" to uid,
                "displayName" to employee.fullName,
                "siteName" to employee.siteName,
                "activePersonaId" to employee.id,
                "biometricEnabled" to (biometricEnabled ?: true),
                "notificationsEnabled" to (notificationsEnabled ?: true),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(createPayload).await()
        } else {
            val updates = mutableMapOf<String, Any>(
                "displayName" to employee.fullName,
                "activePersonaId" to employee.id,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (biometricEnabled != null) updates["biometricEnabled"] = biometricEnabled
            if (notificationsEnabled != null) updates["notificationsEnabled"] = notificationsEnabled
            docRef.update(updates).await()
        }
    }

    suspend fun deleteSiteMember(
        actor: CorporateEmployee,
        memberId: String
    ): Result<Unit> = runCatching {
        if (!actor.role.isAdminOrHead) {
            throw IllegalAccessException("Удалять учётные записи сотрудников может только Администратор или Руководитель")
        }
        val safeId = memberId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        if (auth.currentUser != null && safeId.isNotBlank()) {
            try {
                db.collection("site_members").document(safeId).delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    // --- TASK CRUD & RBAC OPERATIONS ---

    suspend fun createTask(
        actor: CorporateEmployee,
        draft: TaskDraft,
        resolvedAssignee: CorporateEmployee? = null,
        customTaskId: String? = null,
        resolvedAssignees: List<CorporateEmployee> = emptyList()
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val assigneesList = resolvedAssignees.ifEmpty {
            listOf(resolvedAssignee ?: CorporateSeedData.findEmployee(draft.assigneeId))
        }
        val assignee = assigneesList.first()

        val isBoardPlacement = draft.placeOnTaskBoard
        val boardSubdivision = draft.targetBoardSubdivision.trim()
            .ifBlank { actor.groupName.trim().ifBlank { "УЭСАиТМ" } }

        // RBAC Enforcement: Check hierarchy rights (only when assigning directly to specific employees)
        if (!isBoardPlacement) {
            assigneesList.forEach { targetEmp ->
                if (actor.id != targetEmp.id && !actor.role.canAssignTo(targetEmp.role)) {
                    throw IllegalArgumentException(
                        "Роль «${actor.role.titleRu}» не может назначать задачи сотруднику с ролью «${targetEmp.role.titleRu}»"
                    )
                }
                if (actor.role == CorporateRole.WORKER && actor.id != targetEmp.id) {
                    throw IllegalArgumentException("Рабочий может создавать только личные задачи для себя")
                }
            }
        }

        val docId = customTaskId?.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")?.take(64)
            ?.takeIf { it.isNotBlank() }
            ?: "task_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val docRef = db.collection("tasks").document(docId)
        val encodedSubtasks = draft.subtasks.mapIndexed { idx, raw ->
            if (raw.contains("|")) {
                raw
            } else {
                SubtaskItem("sub_${idx + 1}", raw, false).encode()
            }
        }
        val allShortNames = if (isBoardPlacement) {
            "Доска заданий ($boardSubdivision)"
        } else {
            assigneesList.joinToString(", ") { it.shortName }
        }
        val allFullNames = assigneesList.map { it.fullName }
        val allAssigneeIds = assigneesList.map { it.id }

        val initialHistory = listOf(
            StatusHistoryEntry(
                timestampText = nowTimeText(),
                actorName = actor.shortName,
                statusCode = TaskStatus.NEW.code,
                note = if (isBoardPlacement) {
                    "Отправлено на Доску заданий участка ($boardSubdivision)"
                } else {
                    "Задача поставлена исполнителям: $allShortNames"
                }
            ).encode()
        )
        val baseTags = if (isBoardPlacement) {
            (listOf(TaskDocument.buildBoardTag(boardSubdivision)) + draft.tags).distinct()
        } else {
            draft.tags
        }
        val mergedTags = if (draft.targetVolume > 0.0) {
            listOf("__vol__|${draft.targetVolume}|0.0|${draft.volumeUnit.replace("|", "/")}") +
                baseTags.filterNot { it.startsWith("__vol__|") }
        } else {
            baseTags
        }

        val baseTaskModel = TaskDocument(
            id = docId,
            userId = uid,
            title = draft.title.trim().take(200),
            description = draft.description.trim().take(2000),
            creatorId = actor.id,
            creatorName = actor.fullName,
            assigneeId = if (isBoardPlacement) TaskDocument.UNASSIGNED_BOARD_ASSIGNEE_ID else assignee.id,
            assigneeName = if (isBoardPlacement) "Свободно на доске ($boardSubdivision)" else allFullNames.joinToString(", ").take(120),
            groupId = if (isBoardPlacement) actor.groupId else assignee.groupId,
            groupName = if (isBoardPlacement) boardSubdivision else assignee.groupName,
            siteId = if (isBoardPlacement) actor.siteId else assignee.siteId,
            priority = draft.priority.code,
            status = TaskStatus.NEW.code,
            dueDateEpochDay = draft.dueDateEpochDay,
            originalDueDateEpochDay = draft.dueDateEpochDay,
            deadlineTime = draft.deadlineTime.ifBlank { "18:00" }.take(16),
            carryoverCount = 0L,
            requiresPhotoReport = draft.requiresPhotoReport,
            minPhotoCount = if (draft.requiresPhotoReport) draft.minPhotoCount.coerceAtLeast(1).toLong() else 0L,
            requiresApproval = draft.requiresApproval,
            recurrenceRule = draft.recurrenceRule.code,
            targetVolume = draft.targetVolume,
            completedVolume = 0.0,
            volumeUnit = draft.volumeUnit,
            tags = mergedTags.take(10),
            subtaskItems = encodedSubtasks.take(25),
            photoItems = draft.photoItems.take(20),
            commentItems = emptyList(),
            historyItems = initialHistory,
            geoLocation = draft.geoLocation.ifBlank { if (isBoardPlacement) actor.siteName else assignee.siteName }.take(120)
        )
        val taskModel = if (isBoardPlacement) {
            baseTaskModel
        } else {
            baseTaskModel.withUpdatedAssignees(allAssigneeIds, allFullNames)
        }

        try {
            docRef.set(taskToCreatePayload(uid, taskModel)).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }

        if (actor.id != assignee.id || actor.role != CorporateRole.WORKER) {
            appendAuditLog(
                uid = uid,
                actor = actor,
                actionType = "CREATE_TASK",
                targetType = "TASK",
                targetId = docRef.id,
                details = "Поставлена задача «${taskModel.title}» исполнителям: $allShortNames"
            )
        }
        docRef.id
    }

    suspend fun createTasksBatch(
        actor: CorporateEmployee,
        tasks: List<TaskDocument>
    ): Result<Int> = runCatching {
        val uid = requireUserId()
        if (tasks.isEmpty()) return@runCatching 0

        tasks.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { task ->
                val docId = task.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                    .take(64)
                    .ifBlank { "task_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
                val docRef = db.collection("tasks").document(docId)
                batch.set(docRef, taskToCreatePayload(uid, task))
            }
            try {
                batch.commit().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, "tasks/batch")
                throw e
            }
        }

        val firstTask = tasks.first()
        appendAuditLog(
            uid = uid,
            actor = actor,
            actionType = "CREATE_RECURRING_SERIES",
            targetType = "TASK",
            targetId = firstTask.id.ifBlank { "series" },
            details = "Поставлена повторяющаяся задача «${firstTask.title}» (${firstTask.recurrence.titleRu}, ${tasks.size} дат)"
        )
        tasks.size
    }

    suspend fun deleteTask(
        actor: CorporateEmployee,
        task: TaskDocument
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(task.id.isNotBlank()) { "Task ID must not be blank" }
        val docRef = db.collection("tasks").document(task.id)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
        appendAuditLog(
            uid = uid,
            actor = actor,
            actionType = "DELETE_TASK",
            targetType = "TASK",
            targetId = task.id,
            details = "Удалена задача «${task.title}»"
        )
    }

    suspend fun deletePhotoFromTask(
        actor: CorporateEmployee,
        task: TaskDocument,
        photoId: String
    ): Result<Unit> = runCatching {
        require(task.id.isNotBlank()) { "Task ID must not be blank" }
        val updatedPhotos = task.decodedPhotos()
            .filterNot { it.id == photoId }
            .map { it.encode() }
        val docRef = db.collection("tasks").document(task.id)
        try {
            docRef.update(
                mapOf(
                    "photoItems" to updatedPhotos,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
        val safePhotoDocId = TaskPhotoDocument.sanitizePhotoDocId(photoId)
        runCatching {
            db.collection("task_photos").document(safePhotoDocId).delete().await()
        }
    }

    suspend fun updateSubtasksList(
        task: TaskDocument,
        encodedSubtasks: List<String>,
        encodedTags: List<String>? = null
    ): Result<Unit> = runCatching {
        require(task.id.isNotBlank()) { "Task ID must not be blank" }
        val boundedSubtasks = encodedSubtasks.take(25).map { it.take(480) }
        val boundedTags = encodedTags?.take(10)?.map { it.take(480) }
        val docRef = db.collection("tasks").document(task.id)
        val payload = mutableMapOf<String, Any>(
            "subtaskItems" to boundedSubtasks,
            "targetVolume" to task.targetVolume,
            "completedVolume" to task.completedVolume,
            "volumeUnit" to task.volumeUnit.take(32),
            "historyItems" to task.historyItems.takeLast(50).map { it.take(480) },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        // Не перезаписываем статус в Firestore, если задача уже отправлена на проверку (ON_REVIEW) или принята (APPROVED)
        val existingSnap = runCatching { docRef.get().await() }.getOrNull()
        val remoteStatus = existingSnap?.getString("status")?.let { TaskStatus.fromCode(it) }
        if (remoteStatus != TaskStatus.ON_REVIEW && remoteStatus != TaskStatus.APPROVED && remoteStatus != TaskStatus.ARCHIVED) {
            payload["status"] = task.status
        }
        if (boundedTags != null) {
            payload["tags"] = boundedTags
        }
        try {
            docRef.update(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val uid = auth.currentUser?.uid
            val isNotFound = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.NOT_FOUND
            if (uid != null && isNotFound) {
                try {
                    docRef.set(
                        taskToCreatePayload(
                            uid,
                            task.copy(
                                subtaskItems = boundedSubtasks,
                                tags = boundedTags ?: task.tags
                            )
                        )
                    ).await()
                } catch (e2: CancellationException) {
                    throw e2
                } catch (e2: Exception) {
                    handleFirestoreError(e2, OperationType.CREATE, docRef.path)
                    throw e2
                }
            } else {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }
    }

    suspend fun upsertTaskInFirestore(task: TaskDocument): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(task.id.isNotBlank()) { "Task ID must not be blank" }
        val docRef = db.collection("tasks").document(task.id)
        try {
            docRef.update(taskToUpdatePayload(task)).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isNotFound = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.NOT_FOUND
            if (isNotFound) {
                try {
                    docRef.set(taskToCreatePayload(uid, task)).await()
                } catch (e2: CancellationException) {
                    throw e2
                } catch (e2: Exception) {
                    handleFirestoreError(e2, OperationType.CREATE, docRef.path)
                    throw e2
                }
            } else {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }
    }

    suspend fun getTaskById(taskId: String): Result<TaskDocument> = runCatching {
        val docRef = db.collection("tasks").document(taskId)
        val snapshot = try {
            docRef.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            throw e
        }
        snapshot.toObject(TaskDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: throw NoSuchElementException("Задача не найдена")
    }

    suspend fun getUserTasks(): Result<List<TaskDocument>> = runCatching {
        requireUserId()
        val path = "tasks"
        val snapshot = try {
            db.collection(path).get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            throw e
        }
        snapshot.toObjects(TaskDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }

    suspend fun updateTaskAssigneesInFirestore(
        task: TaskDocument,
        assigneeId: String,
        assigneeName: String,
        groupId: String,
        groupName: String,
        tags: List<String>,
        historyItems: List<String>
    ): Result<Unit> = runCatching {
        require(task.id.isNotBlank()) { "Task ID must not be blank" }
        val boundedTags = tags.take(10).map { it.take(480) }
        val boundedHistory = historyItems.takeLast(50).map { it.take(480) }
        val docRef = db.collection("tasks").document(task.id)
        try {
            docRef.update(
                mapOf(
                    "assigneeId" to assigneeId.take(64),
                    "assigneeName" to assigneeName.take(120),
                    "groupId" to groupId.take(64),
                    "groupName" to groupName.take(120),
                    "tags" to boundedTags,
                    "historyItems" to boundedHistory,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val uid = auth.currentUser?.uid
            val isNotFound = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.NOT_FOUND
            if (uid != null && isNotFound) {
                try {
                    docRef.set(
                        taskToCreatePayload(
                            uid,
                            task.copy(
                                assigneeId = assigneeId.take(64),
                                assigneeName = assigneeName.take(120),
                                groupId = groupId.take(64),
                                groupName = groupName.take(120),
                                tags = boundedTags,
                                historyItems = boundedHistory
                            )
                        )
                    ).await()
                } catch (e2: CancellationException) {
                    throw e2
                } catch (e2: Exception) {
                    handleFirestoreError(e2, OperationType.CREATE, docRef.path)
                    throw e2
                }
            } else {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }
    }

    private fun sanitizePhotoItemsForTaskDoc(items: List<String>): List<String> {
        // Ограничиваем суммарный объём встроенных превью, чтобы документ tasks/{taskId} всегда оставался < 1 МиБ,
        // но никогда не обрезаем Base64 посередине строки (отбрасываем только сверхлимитный inline #b64, сохраняя #pdoc).
        val boundedCount = items.takeLast(15)
        var totalChars = 0
        return boundedCount.map { raw ->
            val decoded = PhotoReportItem.decode(raw)
            val safeDocId = decoded.id.takeIf { it.isNotBlank() }?.let { TaskPhotoDocument.sanitizePhotoDocId(it) }.orEmpty()
            var candidate = if (safeDocId.isNotBlank()) {
                decoded.copy(uriString = PhotoCaptureUtils.attachCloudDocId(decoded.uriString, safeDocId)).encode()
            } else {
                raw
            }
            if (candidate.length > 180_000 || totalChars + candidate.length > 720_000) {
                val localOnly = PhotoCaptureUtils.extractLocalPath(decoded.uriString)
                val minimalUri = PhotoCaptureUtils.buildCombinedUri(
                    localPath = localOnly,
                    photoDocId = PhotoCaptureUtils.extractCloudPhotoDocId(decoded.uriString) ?: safeDocId,
                    inlineBase64 = null
                )
                candidate = decoded.copy(uriString = minimalUri).encode()
            }
            totalChars += candidate.length
            candidate
        }
    }

    suspend fun uploadTaskPhotoToCloud(
        taskId: String,
        photoId: String,
        authorName: String,
        imageBase64: String,
        width: Int,
        height: Int
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val safePhotoId = TaskPhotoDocument.sanitizePhotoDocId(photoId)
        val safeTaskId = taskId.trim().take(128)
        require(safeTaskId.isNotBlank()) { "Task ID must not be blank" }
        require(imageBase64.length in 10..500_000) {
            "Недопустимый размер облачного фото (${imageBase64.length} симв.)"
        }

        val docRef = db.collection("task_photos").document(safePhotoId)
        try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                if (existing.getString("userId") == uid) {
                    docRef.update(
                        mapOf(
                            "imageBase64" to imageBase64,
                            "width" to width.coerceIn(0, 8000),
                            "height" to height.coerceIn(0, 8000),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                val payload = mapOf(
                    "photoId" to safePhotoId,
                    "taskId" to safeTaskId,
                    "userId" to uid,
                    "authorName" to authorName.ifBlank { "Сотрудник" }.take(120),
                    "imageBase64" to imageBase64,
                    "mimeType" to "image/jpeg",
                    "width" to width.coerceIn(0, 8000),
                    "height" to height.coerceIn(0, 8000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun fetchTaskPhotoFromCloud(photoId: String): Result<TaskPhotoDocument?> = runCatching {
        requireUserId()
        val safePhotoId = TaskPhotoDocument.sanitizePhotoDocId(photoId)
        val docRef = db.collection("task_photos").document(safePhotoId)
        try {
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                snapshot.toObject(TaskPhotoDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            throw e
        }
    }

    suspend fun fetchTaskPhotosForTaskFromCloud(taskId: String): Result<List<TaskPhotoDocument>> = runCatching {
        requireUserId()
        val safeTaskId = taskId.trim()
        require(safeTaskId.isNotBlank()) { "Task ID must not be blank" }
        val path = "task_photos"
        try {
            db.collection(path)
                .whereEqualTo("taskId", safeTaskId)
                .get()
                .await()
                .toObjects(TaskPhotoDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            throw e
        }
    }

    suspend fun addPhotoToTask(
        actor: CorporateEmployee,
        task: TaskDocument,
        uriString: String,
        gpsCoords: String,
        comment: String
    ): Result<Unit> = runCatching {
        require(task.id.isNotBlank()) { "Task ID must not be blank" }
        if (task.taskStatus == TaskStatus.APPROVED || task.taskStatus == TaskStatus.ARCHIVED) {
            throw IllegalStateException("Фотоотчёт можно дополнять только до подтверждения задачи")
        }

        val generatedPhotoId = "ph_${System.currentTimeMillis()}"
        val syncedUri = PhotoCaptureUtils.ensureCloudSyncedUriString(uriString, generatedPhotoId)
        val newPhoto = PhotoReportItem(
            id = generatedPhotoId,
            uriString = syncedUri,
            authorId = actor.id,
            authorName = actor.shortName,
            capturedAtText = nowTimeText(),
            gpsCoords = gpsCoords.ifBlank { "55.7558° N, 37.6173° E" }.take(60),
            comment = comment.ifBlank { "Фотофиксация выполнения на объекте" }.take(180)
        )
        val updatedPhotos = sanitizePhotoItemsForTaskDoc(task.photoItems + newPhoto.encode())
        val newStatus = if (task.taskStatus == TaskStatus.NEW) TaskStatus.IN_PROGRESS.code else task.status
        val newHistory = (task.historyItems + StatusHistoryEntry(
            timestampText = nowTimeText(),
            actorName = actor.shortName,
            statusCode = newStatus,
            note = "Добавлено фото в отчёт (всего фото: ${updatedPhotos.size})"
        ).encode()).takeLast(50).map { it.take(480) }

        val docRef = db.collection("tasks").document(task.id)
        try {
            docRef.update(
                mapOf(
                    "photoItems" to updatedPhotos,
                    "status" to newStatus,
                    "historyItems" to newHistory,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val uid = auth.currentUser?.uid
            val isNotFound = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.NOT_FOUND
            if (uid != null && isNotFound) {
                try {
                    docRef.set(
                        taskToCreatePayload(
                            uid,
                            task.copy(
                                photoItems = updatedPhotos,
                                status = newStatus,
                                historyItems = newHistory
                            )
                        )
                    ).await()
                } catch (e2: CancellationException) {
                    throw e2
                } catch (e2: Exception) {
                    handleFirestoreError(e2, OperationType.CREATE, docRef.path)
                    throw e2
                }
            } else {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }
    }

    suspend fun saveTaskPhotosToFirestore(
        updatedTask: TaskDocument
    ): Result<Unit> = runCatching {
        require(updatedTask.id.isNotBlank()) { "Task ID must not be blank" }
        val safePhotos = sanitizePhotoItemsForTaskDoc(updatedTask.photoItems)
        val safeHistory = updatedTask.historyItems.takeLast(50).map { it.take(480) }
        val docRef = db.collection("tasks").document(updatedTask.id)
        try {
            val payload = mutableMapOf<String, Any>(
                "photoItems" to safePhotos,
                "historyItems" to safeHistory,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Не откатываем статус задачи в Firestore с ON_REVIEW / APPROVED обратно на IN_PROGRESS при фоновой догрузке фото
            val existingSnap = runCatching { docRef.get().await() }.getOrNull()
            val remoteStatus = existingSnap?.getString("status")?.let { TaskStatus.fromCode(it) }
            if (remoteStatus != TaskStatus.ON_REVIEW && remoteStatus != TaskStatus.APPROVED && remoteStatus != TaskStatus.ARCHIVED) {
                payload["status"] = updatedTask.status
            }
            docRef.update(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val uid = auth.currentUser?.uid
            val isNotFound = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.NOT_FOUND
            if (uid != null && isNotFound) {
                try {
                    docRef.set(
                        taskToCreatePayload(
                            uid,
                            updatedTask.copy(photoItems = safePhotos, historyItems = safeHistory)
                        )
                    ).await()
                } catch (e2: CancellationException) {
                    throw e2
                } catch (e2: Exception) {
                    handleFirestoreError(e2, OperationType.CREATE, docRef.path)
                    throw e2
                }
            } else {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }
    }

    suspend fun toggleSubtask(
        actor: CorporateEmployee,
        task: TaskDocument,
        subtaskId: String
    ): Result<Unit> = runCatching {
        require(task.id.isNotBlank()) { "Task ID must not be blank" }
        if (task.taskStatus == TaskStatus.ARCHIVED) {
            throw IllegalStateException("Архивная задача недоступна для редактирования")
        }
        val updatedSubtasks = task.decodedSubtasks().map { item ->
            if (item.id == subtaskId) item.copy(isDone = !item.isDone) else item
        }.map { it.encode().take(480) }.take(25)

        val docRef = db.collection("tasks").document(task.id)
        try {
            docRef.update(
                mapOf(
                    "subtaskItems" to updatedSubtasks,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val uid = auth.currentUser?.uid
            val isNotFound = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.NOT_FOUND
            if (uid != null && isNotFound) {
                try {
                    docRef.set(taskToCreatePayload(uid, task.copy(subtaskItems = updatedSubtasks))).await()
                } catch (e2: CancellationException) {
                    throw e2
                } catch (e2: Exception) {
                    handleFirestoreError(e2, OperationType.CREATE, docRef.path)
                    throw e2
                }
            } else {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }
    }

    suspend fun addComment(
        actor: CorporateEmployee,
        task: TaskDocument,
        text: String,
        mentionedUser: String = ""
    ): Result<Unit> = runCatching {
        require(task.id.isNotBlank()) { "Task ID must not be blank" }
        require(text.isNotBlank()) { "Текст комментария не может быть пустым" }
        val newComment = TaskCommentItem(
            id = "cmt_${System.currentTimeMillis()}",
            authorId = actor.id,
            authorName = actor.shortName,
            authorRole = actor.role.code,
            text = text.trim().take(280),
            mentionedUser = mentionedUser.trim().take(80),
            createdAtText = nowTimeText(),
            isRead = false
        )
        val updatedComments = (task.commentItems + newComment.encode()).takeLast(50).map { it.take(480) }
        val docRef = db.collection("tasks").document(task.id)
        try {
            docRef.update(
                mapOf(
                    "commentItems" to updatedComments,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val uid = auth.currentUser?.uid
            val isNotFound = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.NOT_FOUND
            if (uid != null && isNotFound) {
                try {
                    docRef.set(taskToCreatePayload(uid, task.copy(commentItems = updatedComments))).await()
                } catch (e2: CancellationException) {
                    throw e2
                } catch (e2: Exception) {
                    handleFirestoreError(e2, OperationType.CREATE, docRef.path)
                    throw e2
                }
            } else {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }
    }

    suspend fun submitTaskCompletion(
        actor: CorporateEmployee,
        task: TaskDocument,
        completionNote: String = ""
    ): Result<TaskStatus> = runCatching {
        val uid = requireUserId()
        require(task.id.isNotBlank()) { "Task ID must not be blank" }

        val stampedTask = task.withUpdatedRevision()
        val safePhotos = sanitizePhotoItemsForTaskDoc(stampedTask.photoItems)
        val currentPhotos = safePhotos.size
        val targetStatus = if (stampedTask.requiresApproval) TaskStatus.ON_REVIEW else TaskStatus.APPROVED
        val historyNote = if (targetStatus == TaskStatus.ON_REVIEW) {
            "Выполнено и отправлено на проверку ИТР/Руководителю (фото: $currentPhotos шт.)"
        } else {
            "Выполнено (подтверждение не требуется)"
        }

        val updatedHistory = (stampedTask.historyItems + StatusHistoryEntry(
            timestampText = nowTimeText(),
            actorName = actor.shortName,
            statusCode = targetStatus.code,
            note = historyNote
        ).encode()).takeLast(50).map { it.take(480) }.distinct()

        val updatedComments = if (completionNote.isNotBlank()) {
            (stampedTask.commentItems + TaskCommentItem(
                id = "cmt_${System.currentTimeMillis()}",
                authorId = actor.id,
                authorName = actor.shortName,
                authorRole = actor.role.code,
                text = completionNote.trim().take(280),
                mentionedUser = "",
                createdAtText = nowTimeText(),
                isRead = false
            ).encode()).takeLast(50).map { it.take(480) }.distinct()
        } else {
            stampedTask.commentItems.takeLast(50).map { it.take(480) }.distinct()
        }

        val boundedTags = stampedTask.tags.take(10).map { it.take(480) }
        val boundedSubtasks = stampedTask.subtaskItems.take(25).map { it.take(480) }
        val docRef = db.collection("tasks").document(stampedTask.id)
        val updates = mutableMapOf<String, Any>(
            "status" to targetStatus.code,
            "rejectionReason" to "",
            "targetVolume" to stampedTask.targetVolume,
            "completedVolume" to stampedTask.completedVolume,
            "volumeUnit" to stampedTask.volumeUnit.take(32),
            "photoItems" to safePhotos,
            "subtaskItems" to boundedSubtasks,
            "tags" to boundedTags,
            "historyItems" to updatedHistory,
            "commentItems" to updatedComments,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (targetStatus == TaskStatus.APPROVED) {
            updates["approvedByName"] = actor.fullName.take(120)
        }

        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isNotFound = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.NOT_FOUND
            if (isNotFound) {
                try {
                    docRef.set(
                        taskToCreatePayload(
                            uid,
                            stampedTask.copy(
                                status = targetStatus.code,
                                rejectionReason = null,
                                photoItems = safePhotos,
                                subtaskItems = boundedSubtasks,
                                tags = boundedTags,
                                historyItems = updatedHistory,
                                commentItems = updatedComments,
                                approvedByName = if (targetStatus == TaskStatus.APPROVED) actor.fullName.take(120) else stampedTask.approvedByName
                            )
                        )
                    ).await()
                } catch (e2: CancellationException) {
                    throw e2
                } catch (e2: Exception) {
                    handleFirestoreError(e2, OperationType.CREATE, docRef.path)
                    throw e2
                }
            } else {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }

        // Spawn next instance only for legacy recurring tasks without a pre-scheduled calendar series
        if (stampedTask.recurrence != RecurrenceRule.NONE && stampedTask.recurrenceSeriesId == null) {
            val nextEpochDay = stampedTask.recurrence.nextOccurrenceEpochDay(stampedTask.dueDateEpochDay)
            if (nextEpochDay > stampedTask.dueDateEpochDay) {
                val nextDocRef = db.collection("tasks")
                    .document("rec_${UUID.randomUUID().toString().replace("-", "").take(14)}")
                val resetSubtasks = stampedTask.decodedSubtasks().map {
                    it.copy(isDone = false, completedVolume = 0.0).encode()
                }
                val nextTask = stampedTask.copy(
                    id = "",
                    status = TaskStatus.NEW.code,
                    dueDateEpochDay = nextEpochDay,
                    originalDueDateEpochDay = nextEpochDay,
                    carryoverCount = 0L,
                    completedVolume = 0.0,
                    subtaskItems = resetSubtasks,
                    photoItems = emptyList(),
                    commentItems = emptyList(),
                    historyItems = listOf(
                        StatusHistoryEntry(
                            timestampText = nowTimeText(),
                            actorName = "Система повторов",
                            statusCode = TaskStatus.NEW.code,
                            note = "Автосоздание по правилу «${stampedTask.recurrence.titleRu}»"
                        ).encode()
                    ),
                    rejectionReason = null,
                    approvedByName = null
                )
                try {
                    nextDocRef.set(taskToCreatePayload(uid, nextTask)).await()
                } catch (_: Exception) {
                }
            }
        }

        targetStatus
    }

    suspend fun approveTaskReport(
        supervisor: CorporateEmployee,
        task: TaskDocument,
        comment: String = "",
        assigneeRole: CorporateRole = task.resolveAssigneeRole(emptyList(), supervisor)
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(task.id.isNotBlank()) { "Task ID must not be blank" }

        if (!supervisor.role.canApproveReportOf(assigneeRole)) {
            throw IllegalAccessException(
                "Недостаточно прав: роль «${supervisor.role.titleRu}» не может подтверждать отчёт сотрудника «${task.assigneeName}»"
            )
        }

        val stampedTask = task.withUpdatedRevision()
        val updatedHistory = (stampedTask.historyItems + StatusHistoryEntry(
            timestampText = nowTimeText(),
            actorName = supervisor.shortName,
            statusCode = TaskStatus.APPROVED.code,
            note = "Отчёт подтверждён (${supervisor.role.titleRu})${if (comment.isNotBlank()) ": ${comment.take(200)}" else ""}"
        ).encode()).takeLast(50).map { it.take(480) }.distinct()

        val updatedComments = if (comment.isNotBlank()) {
            (stampedTask.commentItems + TaskCommentItem(
                id = "cmt_${System.currentTimeMillis()}",
                authorId = supervisor.id,
                authorName = supervisor.shortName,
                authorRole = supervisor.role.code,
                text = "Подтверждено: ${comment.trim().take(240)}",
                mentionedUser = stampedTask.assigneeName,
                createdAtText = nowTimeText(),
                isRead = false
            ).encode()).takeLast(50).map { it.take(480) }.distinct()
        } else {
            stampedTask.commentItems.takeLast(50).map { it.take(480) }.distinct()
        }

        val boundedTags = stampedTask.tags.take(10).map { it.take(480) }
        val docRef = db.collection("tasks").document(stampedTask.id)
        try {
            docRef.update(
                mapOf(
                    "status" to TaskStatus.APPROVED.code,
                    "approvedByName" to supervisor.fullName.take(120),
                    "rejectionReason" to "",
                    "tags" to boundedTags,
                    "historyItems" to updatedHistory,
                    "commentItems" to updatedComments,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isNotFound = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.NOT_FOUND
            if (isNotFound) {
                try {
                    docRef.set(
                        taskToCreatePayload(
                            uid,
                            stampedTask.copy(
                                status = TaskStatus.APPROVED.code,
                                approvedByName = supervisor.fullName.take(120),
                                rejectionReason = null,
                                tags = boundedTags,
                                historyItems = updatedHistory,
                                commentItems = updatedComments
                            )
                        )
                    ).await()
                } catch (e2: CancellationException) {
                    throw e2
                } catch (e2: Exception) {
                    handleFirestoreError(e2, OperationType.CREATE, docRef.path)
                    throw e2
                }
            } else {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }

        appendAuditLog(
            uid = uid,
            actor = supervisor,
            actionType = "APPROVE_REPORT",
            targetType = "TASK",
            targetId = stampedTask.id,
            details = "Подтверждён отчёт по задаче «${stampedTask.title}» (исполнитель: ${stampedTask.assigneeName})"
        )
    }

    suspend fun rejectTaskReport(
        supervisor: CorporateEmployee,
        task: TaskDocument,
        reason: String,
        assigneeRole: CorporateRole = task.resolveAssigneeRole(emptyList(), supervisor)
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(task.id.isNotBlank()) { "Task ID must not be blank" }
        val cleanReason = reason.trim()
        if (cleanReason.isBlank()) {
            throw IllegalArgumentException("При отклонении фотоотчёта необходимо указать обязательную причину возврата")
        }

        if (!supervisor.role.canApproveReportOf(assigneeRole)) {
            throw IllegalAccessException(
                "Недостаточно прав: роль «${supervisor.role.titleRu}» не может отклонять отчёт сотрудника «${task.assigneeName}»"
            )
        }

        val stampedTask = task.withUpdatedRevision()
        val updatedHistory = (stampedTask.historyItems + StatusHistoryEntry(
            timestampText = nowTimeText(),
            actorName = supervisor.shortName,
            statusCode = TaskStatus.REJECTED.code,
            note = "Отчёт отклонён, возвращено в доработку. Причина: ${cleanReason.take(200)}"
        ).encode()).takeLast(50).map { it.take(480) }.distinct()

        val updatedComments = (stampedTask.commentItems + TaskCommentItem(
            id = "cmt_${System.currentTimeMillis()}",
            authorId = supervisor.id,
            authorName = supervisor.shortName,
            authorRole = supervisor.role.code,
            text = "@${stampedTask.assigneeName} Возврат на доработку: ${cleanReason.take(220)}",
            mentionedUser = stampedTask.assigneeName,
            createdAtText = nowTimeText(),
            isRead = false
        ).encode()).takeLast(50).map { it.take(480) }.distinct()

        val boundedTags = stampedTask.tags.take(10).map { it.take(480) }
        val docRef = db.collection("tasks").document(stampedTask.id)
        try {
            docRef.update(
                mapOf(
                    "status" to TaskStatus.REJECTED.code,
                    "rejectionReason" to cleanReason.take(500),
                    "tags" to boundedTags,
                    "historyItems" to updatedHistory,
                    "commentItems" to updatedComments,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isNotFound = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.NOT_FOUND
            if (isNotFound) {
                try {
                    docRef.set(
                        taskToCreatePayload(
                            uid,
                            stampedTask.copy(
                                status = TaskStatus.REJECTED.code,
                                rejectionReason = cleanReason.take(500),
                                tags = boundedTags,
                                historyItems = updatedHistory,
                                commentItems = updatedComments
                            )
                        )
                    ).await()
                } catch (e2: CancellationException) {
                    throw e2
                } catch (e2: Exception) {
                    handleFirestoreError(e2, OperationType.CREATE, docRef.path)
                    throw e2
                }
            } else {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }

        appendAuditLog(
            uid = uid,
            actor = supervisor,
            actionType = "REJECT_REPORT",
            targetType = "TASK",
            targetId = stampedTask.id,
            details = "Отклонён отчёт «${stampedTask.title}» (причина: ${cleanReason.take(150)})"
        )
    }

    suspend fun archiveTask(
        actor: CorporateEmployee,
        task: TaskDocument
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(task.id.isNotBlank()) { "Task ID must not be blank" }
        val updatedHistory = (task.historyItems + StatusHistoryEntry(
            timestampText = nowTimeText(),
            actorName = actor.shortName,
            statusCode = TaskStatus.ARCHIVED.code,
            note = "Задача перенесена в архив"
        ).encode()).takeLast(50).map { it.take(480) }

        val docRef = db.collection("tasks").document(task.id)
        try {
            docRef.update(
                mapOf(
                    "status" to TaskStatus.ARCHIVED.code,
                    "historyItems" to updatedHistory,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isNotFound = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.NOT_FOUND
            if (isNotFound) {
                try {
                    docRef.set(
                        taskToCreatePayload(
                            uid,
                            task.copy(
                                status = TaskStatus.ARCHIVED.code,
                                historyItems = updatedHistory
                            )
                        )
                    ).await()
                } catch (e2: CancellationException) {
                    throw e2
                } catch (e2: Exception) {
                    handleFirestoreError(e2, OperationType.CREATE, docRef.path)
                    throw e2
                }
            } else {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }

        appendAuditLog(
            uid = uid,
            actor = actor,
            actionType = "ARCHIVE_TASK",
            targetType = "TASK",
            targetId = task.id,
            details = "Задача «${task.title}» отправлена в архив"
        )
    }

    // --- AUTOMATIC END-OF-DAY CARRYOVER ENGINE ---

    suspend fun runEndOfDayCarryover(
        actor: CorporateEmployee,
        tasks: List<TaskDocument>,
        currentEpochDay: Long,
        targetEpochDay: Long = currentEpochDay + 1L
    ): Result<Int> = runCatching {
        val uid = requireUserId()
        val eligibleTasks = tasks.filter { task ->
            task.id.isNotBlank() && task.taskStatus.isEligibleForCarryover && (
                task.dueDateEpochDay <= currentEpochDay ||
                    (task.dueDateEpochDay == targetEpochDay && task.carryoverCount > 0L)
                )
        }
        if (eligibleTasks.isEmpty()) return@runCatching 0

        var carriedInCloudCount = 0
        eligibleTasks.forEach { task ->
            val docRef = db.collection("tasks").document(task.id)
            val existingSnap = runCatching { docRef.get().await() }.getOrNull()
            val remoteStatus = existingSnap?.getString("status")?.let { TaskStatus.fromCode(it) }
            // Никогда не перезаписываем автопереносом задачу, если в облаке по ней уже отправлен отчёт (ON_REVIEW) или она принята (APPROVED)
            if (remoteStatus != null && !remoteStatus.isEligibleForCarryover) {
                return@forEach
            }
            val carriedTask = if (task.dueDateEpochDay < targetEpochDay) {
                task.carryOverToDay(
                    targetEpochDay = targetEpochDay,
                    timestampText = nowTimeText(),
                    actorName = "Автоперенос смены"
                )
            } else {
                if (task.revisionTimestamp > 0L) task else task.withUpdatedRevision()
            }
            upsertTaskInFirestore(carriedTask).getOrThrow()
            carriedInCloudCount++
        }

        if (carriedInCloudCount > 0) {
            appendAuditLog(
                uid = uid,
                actor = actor,
                actionType = "AUTO_CARRYOVER",
                targetType = "SYSTEM",
                targetId = "day_$currentEpochDay",
                details = "Автоматический перенос $carriedInCloudCount невыполненных задач на следующий день с сохранением originalDueDate"
            )
        }

        carriedInCloudCount
    }

    // --- TEMPLATES & GENERATED REPORTS ---

    suspend fun saveReportTemplate(
        actor: CorporateEmployee,
        template: ReportTemplateDocument
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val docId = template.id.ifBlank { "tpl_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val docRef = db.collection("report_templates").document(docId)
        try {
            if (template.id.isNotBlank() && template.createdAt != null) {
                docRef.update(
                    mapOf(
                        "name" to template.name.take(150),
                        "reportType" to template.reportType,
                        "sheetLayout" to template.sheetLayout,
                        "exportFormat" to template.exportFormat,
                        "orgHeader" to template.orgHeader.take(300),
                        "defaultPeriodDays" to template.defaultPeriodDays.coerceIn(1L, 366L),
                        "columns" to template.columns.take(20),
                        "groupByField" to (template.groupByField ?: "ASSIGNEE"),
                        "includeSignatures" to (template.includeSignatures ?: true),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(templateToCreatePayload(uid, template)).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
        docId
    }

    suspend fun recordGeneratedReport(
        actor: CorporateEmployee,
        report: GeneratedReportDocument
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val docId = "rep_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val docRef = db.collection("generated_reports").document(docId)
        val payload = mapOf(
            "userId" to uid,
            "templateId" to report.templateId.ifBlank { "custom" }.take(128),
            "templateName" to report.templateName.ifBlank { "Отчёт" }.take(150),
            "reportType" to report.reportType.take(64),
            "authorName" to actor.fullName.take(120),
            "periodLabel" to report.periodLabel.take(120),
            "sheetLayout" to report.sheetLayout,
            "exportFormat" to report.exportFormat,
            "filePath" to report.filePath.take(500),
            "summaryText" to report.summaryText.take(5000),
            "recipients" to report.recipients.take(20),
            "filterSummary" to (report.filterSummary ?: "Роль: ${actor.role.titleRu}").take(300),
            "rowCount" to (report.rowCount ?: 0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }

        appendAuditLog(
            uid = uid,
            actor = actor,
            actionType = "EXPORT_REPORT",
            targetType = "REPORT",
            targetId = docId,
            details = "Сформирован документ «${report.templateName}» (${report.exportFormat}, ${report.sheetLayout})"
        )
        docId
    }

    // --- ROLE-SCOPED STATISTICS ENGINE ---

    fun calculateRoleScopedStatistics(
        actor: CorporateEmployee,
        allTasks: List<TaskDocument>,
        customEmployees: List<CorporateEmployee>? = null
    ): StatisticsSummary = computeRoleScopedStatistics(actor, allTasks, customEmployees)

    // --- RPG WORKSPACE CLOUD SYNC ---

    fun observeRpgWorkspaceState(): Flow<com.example.domain.rpg.RpgWorkspaceState?> =
        authUidFlow().flatMapLatest { authUid ->
            if (authUid.isNullOrBlank()) {
                flowOf(null)
            } else {
                val docRef = db.collection("rpg_workspace").document(RPG_WORKSPACE_DOC_ID)
                docRef.snapshots()
                    .map { snapshot ->
                        val payloadJson = snapshot.getString("payloadJson")
                        if (!payloadJson.isNullOrBlank()) {
                            com.example.data.local.LocalWorkspaceStore.deserializeRpgStateFromJson(payloadJson)
                        } else {
                            null
                        }
                    }
                    .catch { e ->
                        if (e is CancellationException) throw e
                        try {
                            handleFirestoreError(e, OperationType.GET, docRef.path)
                        } catch (_: Exception) {
                        }
                        emit(null)
                    }
            }
        }

    suspend fun fetchRpgWorkspaceStateOnce(): com.example.domain.rpg.RpgWorkspaceState? {
        if (auth.currentUser == null) return null
        val docRef = db.collection("rpg_workspace").document(RPG_WORKSPACE_DOC_ID)
        return try {
            val snap = docRef.get().await()
            val payloadJson = snap.getString("payloadJson")
            if (!payloadJson.isNullOrBlank()) {
                com.example.data.local.LocalWorkspaceStore.deserializeRpgStateFromJson(payloadJson)
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.GET, docRef.path)
            } catch (_: Exception) {
            }
            null
        }
    }

    suspend fun saveRpgWorkspaceStateToCloud(state: com.example.domain.rpg.RpgWorkspaceState): Result<Unit> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("rpg_workspace").document(RPG_WORKSPACE_DOC_ID)
        val payloadJson = com.example.data.local.LocalWorkspaceStore.serializeRpgStateToJson(state).take(890_000)
        val nowMillis = System.currentTimeMillis()
        try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                val remoteState = existing.getString("payloadJson")?.let {
                    com.example.data.local.LocalWorkspaceStore.deserializeRpgStateFromJson(it)
                }
                val finalJson = if (remoteState != null) {
                    val merged = com.example.data.local.LocalWorkspaceStore.mergeRpgWorkspaceStates(
                        local = state,
                        remote = remoteState
                    ).copy(
                        config = state.config,
                        currentSeason = state.currentSeason
                    )
                    com.example.data.local.LocalWorkspaceStore.serializeRpgStateToJson(merged).take(890_000)
                } else {
                    payloadJson
                }
                val updatePayload = mapOf(
                    "workspaceId" to RPG_WORKSPACE_DOC_ID,
                    "userId" to uid,
                    "payloadJson" to finalJson,
                    "revisionMillis" to nowMillis,
                    "createdAt" to (existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(updatePayload).await()
            } else {
                val createPayload = mapOf(
                    "workspaceId" to RPG_WORKSPACE_DOC_ID,
                    "userId" to uid,
                    "payloadJson" to payloadJson,
                    "revisionMillis" to nowMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
        }
    }

    // --- INTERNAL PAYLOAD HELPERS ---

    private suspend fun appendAuditLog(
        uid: String,
        actor: CorporateEmployee,
        actionType: String,
        targetType: String,
        targetId: String,
        details: String
    ) {
        val logRef = db.collection("audit_logs")
            .document("log_${UUID.randomUUID().toString().replace("-", "").take(14)}")
        val payload = mapOf(
            "userId" to uid,
            "actorId" to actor.id.take(64),
            "actorName" to actor.fullName.take(120),
            "actorRole" to actor.role.code,
            "actionType" to actionType.take(64),
            "targetType" to targetType.take(64),
            "targetId" to targetId.take(128),
            "details" to details.take(1000),
            "createdAt" to FieldValue.serverTimestamp()
        )
        try {
            logRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, logRef.path)
        }
    }

    private fun taskToUpdatePayload(task: TaskDocument): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "title" to task.title.ifBlank { "Задача" }.take(200),
            "description" to task.description.take(2000),
            "assigneeId" to task.assigneeId.take(64),
            "assigneeName" to task.assigneeName.take(120),
            "groupId" to task.groupId.take(64),
            "groupName" to task.groupName.take(120),
            "siteId" to task.siteId.take(64),
            "priority" to task.priority,
            "status" to task.status,
            "dueDateEpochDay" to task.dueDateEpochDay,
            "deadlineTime" to task.deadlineTime.take(16),
            "carryoverCount" to task.carryoverCount.coerceAtLeast(0L),
            "requiresPhotoReport" to task.requiresPhotoReport,
            "minPhotoCount" to task.minPhotoCount.coerceAtLeast(0L),
            "requiresApproval" to task.requiresApproval,
            "recurrenceRule" to task.recurrenceRule,
            "targetVolume" to task.targetVolume,
            "completedVolume" to task.completedVolume,
            "volumeUnit" to task.volumeUnit.take(32),
            "tags" to task.tags.take(10).map { it.take(480) },
            "subtaskItems" to task.subtaskItems.take(25).map { it.take(480) },
            "photoItems" to sanitizePhotoItemsForTaskDoc(task.photoItems),
            "commentItems" to task.commentItems.takeLast(50).map { it.take(480) },
            "historyItems" to task.historyItems.takeLast(50).map { it.take(480) },
            "rejectionReason" to task.rejectionReason?.take(500),
            "approvedByName" to task.approvedByName?.take(120),
            "geoLocation" to task.geoLocation?.take(120),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun taskToCreatePayload(uid: String, task: TaskDocument): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "userId" to uid,
            "title" to task.title.ifBlank { "Задача" }.take(200),
            "description" to task.description.take(2000),
            "creatorId" to task.creatorId.take(64),
            "creatorName" to task.creatorName.take(120),
            "assigneeId" to task.assigneeId.take(64),
            "assigneeName" to task.assigneeName.take(120),
            "groupId" to task.groupId.take(64),
            "groupName" to task.groupName.take(120),
            "siteId" to task.siteId.take(64),
            "priority" to task.priority,
            "status" to task.status,
            "dueDateEpochDay" to task.dueDateEpochDay,
            "originalDueDateEpochDay" to task.originalDueDateEpochDay,
            "deadlineTime" to task.deadlineTime.take(16),
            "carryoverCount" to task.carryoverCount.coerceAtLeast(0L),
            "requiresPhotoReport" to task.requiresPhotoReport,
            "minPhotoCount" to task.minPhotoCount.coerceAtLeast(0L),
            "requiresApproval" to task.requiresApproval,
            "recurrenceRule" to task.recurrenceRule,
            "targetVolume" to task.targetVolume,
            "completedVolume" to task.completedVolume,
            "volumeUnit" to task.volumeUnit.take(32),
            "tags" to task.tags.take(10).map { it.take(480) },
            "subtaskItems" to task.subtaskItems.take(25).map { it.take(480) },
            "photoItems" to sanitizePhotoItemsForTaskDoc(task.photoItems),
            "commentItems" to task.commentItems.takeLast(50).map { it.take(480) },
            "historyItems" to task.historyItems.takeLast(50).map { it.take(480) },
            "rejectionReason" to task.rejectionReason?.take(500),
            "approvedByName" to task.approvedByName?.take(120),
            "geoLocation" to task.geoLocation?.take(120),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun templateToCreatePayload(uid: String, tpl: ReportTemplateDocument): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "userId" to uid,
            "name" to tpl.name.take(150),
            "reportType" to tpl.reportType,
            "sheetLayout" to tpl.sheetLayout,
            "exportFormat" to tpl.exportFormat,
            "orgHeader" to tpl.orgHeader.take(300),
            "defaultPeriodDays" to tpl.defaultPeriodDays.coerceIn(1L, 366L),
            "columns" to tpl.columns.take(20),
            "groupByField" to (tpl.groupByField ?: "ASSIGNEE"),
            "includeSignatures" to (tpl.includeSignatures ?: true),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    companion object {
        const val RPG_WORKSPACE_DOC_ID = "site_rpg_state"

        fun computeRoleScopedStatistics(
            actor: CorporateEmployee,
            allTasks: List<TaskDocument>,
            customEmployees: List<CorporateEmployee>? = null
        ): StatisticsSummary {
            val employeesForScoping = customEmployees.orEmpty()
            // Access control rules:
            // - ADMIN, HEAD: all tasks across the organization and all sites
            // - ITR: tasks relevant to ITR (personal, created, same subdivision, or workers on same site)
            // - WORKER: personal tasks
            val scopedTasks = when (actor.role) {
                CorporateRole.ADMIN, CorporateRole.HEAD -> allTasks
                CorporateRole.ITR -> allTasks.filter {
                    it.isRelevantToItr(actor, employeesForScoping)
                }
                CorporateRole.WORKER -> allTasks.filter { it.isAssignedToEmployee(actor) }
            }

            val scopeLabel = when (actor.role) {
                CorporateRole.ADMIN -> "Полный доступ администратора (${actor.shortName})"
                CorporateRole.HEAD -> "Весь участок (${actor.shortName})"
                CorporateRole.ITR -> "Подчинённые и ${actor.groupName}"
                CorporateRole.WORKER -> "Личная статистика (${actor.shortName})"
            }

            val total = scopedTasks.size
            val inProgress = scopedTasks.count {
                it.taskStatus == TaskStatus.NEW || it.taskStatus == TaskStatus.IN_PROGRESS
            }
            val onReview = scopedTasks.count { it.taskStatus == TaskStatus.ON_REVIEW }
            val approved = scopedTasks.count { it.taskStatus == TaskStatus.APPROVED }
            val rejected = scopedTasks.count { it.taskStatus == TaskStatus.REJECTED }
            val overdue = scopedTasks.count { it.taskStatus == TaskStatus.OVERDUE }
            val carryovers = scopedTasks.sumOf { it.carryoverCount.toInt() }
            val withPhotos = scopedTasks.count { it.photoItems.isNotEmpty() }
            val photoCompliance = if (total > 0) ((withPhotos * 100.0) / total).toInt() else 100

            val basePool = if (!customEmployees.isNullOrEmpty()) {
                when (actor.role) {
                    CorporateRole.ADMIN, CorporateRole.HEAD -> customEmployees
                    CorporateRole.ITR -> customEmployees.filter { emp ->
                        emp.id == actor.id ||
                            ((emp.role == CorporateRole.WORKER || emp.role == CorporateRole.ITR) &&
                                (actor.siteName.isBlank() ||
                                    emp.siteName.isBlank() ||
                                    emp.siteName.equals(actor.siteName, ignoreCase = true) ||
                                    emp.groupId == actor.groupId ||
                                    emp.groupName.equals(actor.groupName, ignoreCase = true)))
                    }
                    CorporateRole.WORKER -> customEmployees.filter { it.id == actor.id }
                }.ifEmpty { listOf(actor) }
            } else {
                CorporateSeedData.getVisibleEmployeesForStats(actor)
            }

            val visibleEmployees = basePool
            val employeeStats = visibleEmployees.map { emp ->
                val empTasks = scopedTasks.filter { it.isAssignedToEmployee(emp) }
                val empTotal = empTasks.size
                val empApproved = empTasks.count { it.taskStatus == TaskStatus.APPROVED }
                val empOnReview = empTasks.count { it.taskStatus == TaskStatus.ON_REVIEW }
                val empRejected = empTasks.count { it.taskStatus == TaskStatus.REJECTED }
                val empOverdue = empTasks.count { it.taskStatus == TaskStatus.OVERDUE }
                val empCarryovers = empTasks.sumOf { it.carryoverCount.toInt() }
                val empPhotoPct = if (empTotal > 0) {
                    (empTasks.count { it.photoItems.isNotEmpty() } * 100) / empTotal
                } else 100
                val rawScore = if (empTotal > 0) {
                    (((empApproved + empOnReview) * 100) / empTotal) - (empOverdue * 15) - (empRejected * 10)
                } else 95
                EmployeeDisciplineStat(
                    employee = emp,
                    assigned = empTotal,
                    approved = empApproved,
                    onReview = empOnReview,
                    rejected = empRejected,
                    overdue = empOverdue,
                    carryovers = empCarryovers,
                    photoCompliancePercent = empPhotoPct,
                    disciplineScore = rawScore.coerceIn(20, 100)
                )
            }.sortedByDescending { it.disciplineScore }

            // Dynamic subdivision breakdown built from actual scoped tasks and staff (with seed fallback only if empty)
            val groupNamesMap = LinkedHashMap<String, String>() // normalized name -> display name
            scopedTasks.forEach { t ->
                val name = t.groupName.trim().ifBlank { "Основное подразделение" }
                groupNamesMap.putIfAbsent(name.lowercase(), name)
            }
            visibleEmployees.forEach { emp ->
                val name = emp.groupName.trim()
                if (name.isNotBlank()) {
                    groupNamesMap.putIfAbsent(name.lowercase(), name)
                }
            }
            if (groupNamesMap.isEmpty() && customEmployees.isNullOrEmpty()) {
                val fallbackGroups = when (actor.role) {
                    CorporateRole.ADMIN, CorporateRole.HEAD -> CorporateSeedData.workGroups
                    CorporateRole.ITR, CorporateRole.WORKER -> CorporateSeedData.workGroups.filter { it.id == actor.groupId }
                }
                fallbackGroups.forEach { grp ->
                    groupNamesMap.putIfAbsent(grp.name.lowercase(), grp.name)
                }
            }
            val groupStats = groupNamesMap.entries.map { (normName, displayName) ->
                val grpTasks = scopedTasks.filter {
                    val tName = it.groupName.trim().ifBlank { "Основное подразделение" }
                    tName.equals(normName, ignoreCase = true)
                }
                val grpId = grpTasks.firstOrNull { it.groupId.isNotBlank() }?.groupId
                    ?: visibleEmployees.firstOrNull { it.groupName.trim().equals(normName, ignoreCase = true) }?.groupId
                    ?: "grp_${normName.hashCode().toUInt()}"
                val gTotal = grpTasks.size
                val gApproved = grpTasks.count { it.taskStatus == TaskStatus.APPROVED }
                val gReview = grpTasks.count { it.taskStatus == TaskStatus.ON_REVIEW }
                val gOverdue = grpTasks.count { it.taskStatus == TaskStatus.OVERDUE }
                val pct = if (gTotal > 0) ((gApproved + gReview) * 100) / gTotal else 0
                GroupStatBreakdown(
                    groupId = grpId,
                    groupName = displayName,
                    totalTasks = gTotal,
                    approvedTasks = gApproved,
                    onReviewTasks = gReview,
                    overdueTasks = gOverdue,
                    completionPercent = pct
                )
            }

            return StatisticsSummary(
                roleScopeLabel = scopeLabel,
                totalAssigned = total,
                inProgressCount = inProgress,
                onReviewCount = onReview,
                approvedCount = approved,
                rejectedCount = rejected,
                overdueCount = overdue,
                totalCarryovers = carryovers,
                tasksWithPhotosCount = withPhotos,
                photoCompliancePercent = photoCompliance,
                avgCompletionHours = 4.2,
                employeeStats = employeeStats,
                groupStats = groupStats
            )
        }
    }
}
