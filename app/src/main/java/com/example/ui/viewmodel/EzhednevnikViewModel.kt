package com.example.ui.viewmodel

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.MainActivity
import com.example.R
import com.example.data.local.LocalWorkspaceStore
import com.example.data.model.AuditLogDocument
import com.example.data.model.CorporateEmployee
import com.example.data.model.CorporateRole
import com.example.data.model.EquipmentDefectEntry
import com.example.data.model.EquipmentDefectStatus
import com.example.data.model.ExportFormat
import com.example.data.model.GeneratedReportDocument
import com.example.data.model.MemberApprovalStatus
import com.example.data.model.PhotoReportItem
import com.example.data.model.PhotoReportStage
import com.example.data.model.RecurrenceRule
import com.example.data.model.ReportTemplateDocument
import com.example.data.model.SheetLayout
import com.example.data.model.SiteMemberDocument
import com.example.data.model.StatisticsSummary
import com.example.data.model.StatusHistoryEntry
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskCommentItem
import com.example.data.model.TaskDocument
import com.example.data.model.TaskDraft
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.UserProfile
import com.example.data.model.WorkGroup
import com.example.data.repository.EzhednevnikRepository
import com.example.data.seed.CorporateSeedData
import com.example.domain.reporting.GeneratedDocumentResult
import com.example.domain.reporting.ReportDocumentGenerator
import com.example.domain.rpg.GamificationConfig
import com.example.domain.rpg.LeaderboardPrivacy
import com.example.domain.rpg.RpgOperationResult
import com.example.domain.rpg.RpgProgressionEngine
import com.example.domain.rpg.RpgWorkspaceState
import com.example.ui.auth.CorporateLoginSession
import com.example.ui.auth.saveCorporateSession
import com.example.ui.components.PhotoCaptureUtils
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TaskFilterTab(val titleRu: String) {
    ALL("Все"),
    TODAY("Сегодня"),
    TOMORROW("Завтра"),
    CALENDAR_DATE("По дате"),
    ON_REVIEW("Проверка"),
    OVERDUE("Просрочено"),
    APPROVED("Готово"),
    RECURRING("Регулярные"),
    ARCHIVE("Архив")
}

class EzhednevnikViewModel(
    private val repository: EzhednevnikRepository,
    private val currentUserId: String,
    private val currentUserEmail: String = "",
    private val currentUserName: String = "",
    private val initialHeadActivated: Boolean = false,
    private val initialSubdivision: String = "",
    private val initialSiteName: String = "",
    private val initialPosition: String = "",
    private val appContext: Context? = null
) : ViewModel() {

    private val isCloudAuthenticated: Boolean
        get() = try {
            Firebase.auth.currentUser != null
        } catch (_: Exception) {
            false
        }

    private val _isCloudSyncActive = MutableStateFlow(isCloudAuthenticated)
    val isCloudSyncActive: StateFlow<Boolean> = _isCloudSyncActive.asStateFlow()

    private val _cloudPhotoCacheVersion = MutableStateFlow(0)
    val cloudPhotoCacheVersion: StateFlow<Int> = _cloudPhotoCacheVersion.asStateFlow()

    private val _uploadingPhotoTaskIds = MutableStateFlow<Set<String>>(emptySet())
    val uploadingPhotoTaskIds: StateFlow<Set<String>> = _uploadingPhotoTaskIds.asStateFlow()

    private val _hydratingPhotoTaskIds = MutableStateFlow<Set<String>>(emptySet())
    val hydratingPhotoTaskIds: StateFlow<Set<String>> = _hydratingPhotoTaskIds.asStateFlow()

    private val _failedPhotoSyncTaskIds = MutableStateFlow<Set<String>>(emptySet())
    val failedPhotoSyncTaskIds: StateFlow<Set<String>> = _failedPhotoSyncTaskIds.asStateFlow()

    private val _pendingCloudTaskSyncIds = MutableStateFlow(
        appContext?.let { LocalWorkspaceStore.loadPendingSyncTaskIds(it) } ?: emptySet()
    )

    private fun markTaskPendingCloudSync(taskId: String) {
        if (taskId.isBlank()) return
        val updated = _pendingCloudTaskSyncIds.value + taskId
        _pendingCloudTaskSyncIds.value = updated
        appContext?.let { LocalWorkspaceStore.savePendingSyncTaskIds(it, updated) }
    }

    private fun clearTaskPendingCloudSync(taskId: String) {
        if (taskId.isBlank() || taskId !in _pendingCloudTaskSyncIds.value) return
        val updated = _pendingCloudTaskSyncIds.value - taskId
        _pendingCloudTaskSyncIds.value = updated
        appContext?.let { LocalWorkspaceStore.savePendingSyncTaskIds(it, updated) }
    }

    private val uploadedCloudPhotoDocIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val optimisticMemberWrites = java.util.concurrent.ConcurrentHashMap<String, Pair<SiteMemberDocument, Long>>()

    private fun isSameMemberSyncState(a: SiteMemberDocument, b: SiteMemberDocument): Boolean =
        a.role.equals(b.role, ignoreCase = true) &&
            a.approvalStatus.equals(b.approvalStatus, ignoreCase = true) &&
            a.groupName == b.groupName &&
            a.groupId == b.groupId &&
            a.position == b.position &&
            a.fullName == b.fullName &&
            a.effectiveSiteName == b.effectiveSiteName &&
            a.effectivePhone == b.effectivePhone &&
            a.effectivePersonnelNumber == b.effectivePersonnelNumber

    private fun getActiveOptimisticMember(canonicalKey: String, remote: SiteMemberDocument?): SiteMemberDocument? {
        val entry = optimisticMemberWrites[canonicalKey] ?: return null
        val (optimisticMember, expiresAt) = entry
        if (System.currentTimeMillis() > expiresAt) {
            optimisticMemberWrites.remove(canonicalKey)
            return null
        }
        if (remote != null && isSameMemberSyncState(remote, optimisticMember)) {
            optimisticMemberWrites.remove(canonicalKey)
            return null
        }
        return optimisticMember
    }

    private val notifiedPendingMemberKeys = mutableSetOf<String>()
    private val notifiedTaskEventKeys = mutableSetOf<String>().apply {
        appContext?.let { addAll(LocalWorkspaceStore.loadNotifiedTaskEvents(it)) }
    }
    private var taskNotifBaselineReady: Boolean =
        appContext?.let { LocalWorkspaceStore.isTaskNotifBaselineReady(it) } ?: false

    private val effectiveUserId: String
        get() = try {
            Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: currentUserId
        } catch (_: Exception) {
            currentUserId
        }

    private val _currentEpochDay = MutableStateFlow(CorporateSeedData.currentDeviceEpochDay())
    val currentEpochDay: StateFlow<Long> = _currentEpochDay.asStateFlow()

    private val _selectedCalendarEpochDay = MutableStateFlow(CorporateSeedData.currentDeviceEpochDay())
    val selectedCalendarEpochDay: StateFlow<Long> = _selectedCalendarEpochDay.asStateFlow()

    private val _selectedFilter = MutableStateFlow(TaskFilterTab.ALL)
    val selectedFilter: StateFlow<TaskFilterTab> = _selectedFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _activeReportPreview = MutableStateFlow<GeneratedDocumentResult?>(null)
    val activeReportPreview: StateFlow<GeneratedDocumentResult?> = _activeReportPreview.asStateFlow()

    private val _autoSchedulePlanEvening = MutableStateFlow(true)
    val autoSchedulePlanEvening: StateFlow<Boolean> = _autoSchedulePlanEvening.asStateFlow()

    private val _autoScheduleReportNight = MutableStateFlow(true)
    val autoScheduleReportNight: StateFlow<Boolean> = _autoScheduleReportNight.asStateFlow()

    private val _rpgState = MutableStateFlow(
        appContext?.let { LocalWorkspaceStore.loadRpgState(it) } ?: RpgWorkspaceState()
    )
    val rpgState: StateFlow<RpgWorkspaceState> = _rpgState.asStateFlow()

    private val _defectJournal = MutableStateFlow(
        appContext?.let { LocalWorkspaceStore.loadDefectJournal(it) }
            ?: LocalWorkspaceStore.buildDefaultSeedDefects()
    )
    val defectJournal: StateFlow<List<EquipmentDefectEntry>> = _defectJournal.asStateFlow()

    private fun persistDefectJournal(entries: List<EquipmentDefectEntry>) {
        _defectJournal.value = entries
        appContext?.let { LocalWorkspaceStore.saveDefectJournal(it, entries) }
    }

    private fun persistRpgState(nextState: RpgWorkspaceState, syncToCloud: Boolean = true) {
        _rpgState.value = nextState
        appContext?.let { LocalWorkspaceStore.saveRpgState(it, nextState) }
        if (syncToCloud && isCloudAuthenticated) {
            viewModelScope.launch {
                repository.saveRpgWorkspaceStateToCloud(nextState)
            }
        }
    }

    private fun observeRpgWorkspaceUpdates() {
        viewModelScope.launch {
            repository.observeRpgWorkspaceState().collect { remoteState ->
                if (remoteState != null) {
                    val merged = LocalWorkspaceStore.mergeRpgWorkspaceStates(
                        local = _rpgState.value,
                        remote = remoteState
                    )
                    if (merged != _rpgState.value) {
                        _rpgState.value = merged
                        appContext?.let { LocalWorkspaceStore.saveRpgState(it, merged) }
                    }
                }
            }
        }
    }

    private suspend fun syncRpgWorkspaceWithCloudSilently() {
        if (!isCloudAuthenticated) return
        val remoteState = repository.fetchRpgWorkspaceStateOnce()
        if (remoteState != null) {
            val merged = LocalWorkspaceStore.mergeRpgWorkspaceStates(
                local = _rpgState.value,
                remote = remoteState
            )
            if (merged != _rpgState.value) {
                _rpgState.value = merged
                appContext?.let { LocalWorkspaceStore.saveRpgState(it, merged) }
            }
            if (merged.profiles.size > remoteState.profiles.size ||
                merged.transactions.size > remoteState.transactions.size
            ) {
                repository.saveRpgWorkspaceStateToCloud(merged)
            }
        } else if (_rpgState.value.profiles.isNotEmpty() || _rpgState.value.transactions.isNotEmpty()) {
            repository.saveRpgWorkspaceStateToCloud(_rpgState.value)
        }
    }

    private fun resolveTaskAssigneesForRpg(task: TaskDocument): List<CorporateEmployee> {
        val employees = availableEmployees.value
        val byIdOrAssigned = employees.filter { emp ->
            val canonicalId = SiteMemberDocument.canonicalMemberId(emp.id, emp.email)
            val normId = normalizeMemberKey(emp.id)
            emp.id in task.allAssigneeIds ||
                canonicalId in task.allAssigneeIds ||
                normId in task.allAssigneeIds ||
                task.isAssignedToEmployee(emp)
        }
        if (byIdOrAssigned.isNotEmpty()) return byIdOrAssigned
        if (task.assigneeId.isNotBlank()) {
            val displayName = task.assigneeName.ifBlank { "Исполнитель" }
            val canonicalAssigneeId = SiteMemberDocument.canonicalMemberId(task.assigneeId, "")
            return listOf(
                CorporateEmployee(
                    id = canonicalAssigneeId.ifBlank { task.assigneeId },
                    fullName = displayName,
                    shortName = displayName,
                    position = CorporateRole.WORKER.titleRu,
                    role = CorporateRole.WORKER,
                    groupId = task.groupId,
                    groupName = task.groupName,
                    siteId = task.siteId,
                    siteName = _siteName.value,
                    supervisorId = null,
                    phone = "",
                    email = ""
                )
            )
        }
        return listOf(activeEmployee.value)
    }

    private fun formatRpgOutcomeBanner(res: RpgOperationResult): String {
        val parts = mutableListOf<String>()
        if (res.bannerNote.isNotBlank()) parts.add(res.bannerNote)
        if (res.leveledUpTo != null) parts.add("Новый уровень: ${res.leveledUpTo}!")
        if (res.unlockedAchievementIds.isNotEmpty()) {
            val titles = res.unlockedAchievementIds.mapNotNull { id ->
                RpgProgressionEngine.achievementCatalog.firstOrNull { it.id == id }?.titleRu
            }
            if (titles.isNotEmpty()) parts.add("Ачивка: ${titles.joinToString(", ")}")
        }
        if (res.completedQuestIds.isNotEmpty()) {
            val qTitles = res.completedQuestIds.mapNotNull { id ->
                RpgProgressionEngine.questCatalog.firstOrNull { it.id == id }?.titleRu
            }
            if (qTitles.isNotEmpty()) parts.add("Квест: ${qTitles.joinToString(", ")}")
        }
        return parts.joinToString(" • ")
    }

    private val _organizationName = MutableStateFlow(
        appContext?.let { LocalWorkspaceStore.loadOrganizationName(it) } ?: CorporateSeedData.DEFAULT_ORG_NAME
    )
    val organizationName: StateFlow<String> = _organizationName.asStateFlow()

    private val _siteName = MutableStateFlow(
        appContext?.let { LocalWorkspaceStore.loadSiteName(it) } ?: CorporateSeedData.DEFAULT_SITE_NAME
    )
    val siteName: StateFlow<String> = _siteName.asStateFlow()

    private val _subdivisionsList = MutableStateFlow(
        appContext?.let { LocalWorkspaceStore.loadSubdivisions(it) } ?: LocalWorkspaceStore.DEFAULT_SUBDIVISIONS
    )
    val subdivisionsList: StateFlow<List<String>> = _subdivisionsList.asStateFlow()

    private val _sitesList = MutableStateFlow(
        appContext?.let { LocalWorkspaceStore.loadSites(it) } ?: LocalWorkspaceStore.DEFAULT_SITES
    )
    val sitesList: StateFlow<List<String>> = _sitesList.asStateFlow()

    // Чистое локальное состояние без фейковых задач, фейковых сотрудников и дублирующих пунктов sub_vol_main
    private val _deletedTaskIds = MutableStateFlow(
        appContext?.let { LocalWorkspaceStore.loadDeletedTaskIds(it) } ?: emptySet()
    )
    private val _deletedMemberIds = MutableStateFlow(
        appContext?.let { LocalWorkspaceStore.loadDeletedMemberIds(it) } ?: emptySet()
    )
    private val _localTasks = MutableStateFlow(
        appContext?.let { ctx ->
            val todayReal = CorporateSeedData.currentDeviceEpochDay()
            LocalWorkspaceStore.loadTasks(ctx)
                .filterNot { CorporateSeedData.isLegacyFakeSeedTaskId(it.id) }
                .map { task ->
                    val cleanSubtasks = task.decodedSubtasks()
                    val cleanEncoded = cleanSubtasks.map { it.encode() }
                    val baseDateTask = if (task.dueDateEpochDay == 20768L && todayReal > 20768L) {
                        task.copy(dueDateEpochDay = todayReal, originalDueDateEpochDay = todayReal)
                    } else {
                        task
                    }
                    if (cleanEncoded != baseDateTask.subtaskItems) {
                        val newT = if (cleanSubtasks.isNotEmpty()) cleanSubtasks.sumOf { it.effectiveTargetVolume } else baseDateTask.effectiveTargetVolume
                        val newC = if (cleanSubtasks.isNotEmpty()) cleanSubtasks.sumOf { it.effectiveCompletedVolume }.coerceIn(0.0, newT) else baseDateTask.effectiveCompletedVolume
                        baseDateTask.copy(subtaskItems = cleanEncoded).withUpdatedVolume(newT, newC, baseDateTask.effectiveVolumeUnit)
                    } else {
                        baseDateTask
                    }
                }
        } ?: emptyList()
    )
    private val _localSiteMembers = MutableStateFlow(
        appContext?.let { ctx ->
            LocalWorkspaceStore.loadMembers(ctx).filterNot {
                it.isWorkspaceConfig ||
                    CorporateSeedData.isLegacyFakeSeedMemberId(it.memberId.ifBlank { it.id })
            }
        } ?: emptyList()
    )
    private val _localTemplates = MutableStateFlow(
        CorporateSeedData.buildInitialReportTemplates(
            userId = currentUserId,
            dateLabel = ReportDocumentGenerator.formatEpochDay(_currentEpochDay.value),
            orgName = _organizationName.value,
            siteName = _siteName.value
        )
    )
    private val _localGeneratedReports = MutableStateFlow<List<GeneratedReportDocument>>(emptyList())
    private val _localAuditLogs = MutableStateFlow<List<AuditLogDocument>>(emptyList())

    private val _currentMemberRecord = MutableStateFlow<SiteMemberDocument?>(null)
    val currentMemberRecord: StateFlow<SiteMemberDocument?> = _currentMemberRecord.asStateFlow()

    private fun normalizeMemberKey(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")

    private val normalizedCurrentUserId: String =
        SiteMemberDocument.canonicalMemberId(currentUserId, currentUserEmail)

    private val firestoreProfileFlow = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .onStart { emit(UiState.Success(null)) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(
                UiState.Success(
                    UserProfile(
                        id = currentUserId,
                        userId = currentUserId,
                        displayName = currentUserName.ifBlank { "Руководитель" },
                        siteName = CorporateSeedData.DEFAULT_SITE_NAME,
                        activePersonaId = currentUserId
                    )
                )
            )
        }

    val userProfileState: StateFlow<UiState<UserProfile?>> = firestoreProfileFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    private val firestoreSiteMembersFlow = repository.observeSiteMembers()
        .onStart { emit(emptyList()) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }

    // Объединение облачных и локальных сотрудников без потери заявок на назначение роли
    val siteMembersState: StateFlow<List<SiteMemberDocument>> = combine(
        firestoreSiteMembersFlow,
        _localSiteMembers,
        _deletedMemberIds
    ) { remoteList, localList, deletedIds ->
        val mergedMap = LinkedHashMap<String, SiteMemberDocument>()
        remoteList.forEach { m ->
            if (m.isWorkspaceConfig) return@forEach
            val rawKey = m.memberId.ifBlank { m.id }
            val normKey = normalizeMemberKey(rawKey)
            val canonicalKey = SiteMemberDocument.canonicalMemberId(rawKey, m.email)
            val isDeleted = (rawKey in deletedIds || normKey in deletedIds || canonicalKey in deletedIds) && !m.isPendingRole
            if (canonicalKey.isNotBlank() &&
                !CorporateSeedData.isLegacyFakeSeedMemberId(rawKey) &&
                !CorporateSeedData.isLegacyFakeSeedMemberId(normKey) &&
                !isDeleted
            ) {
                mergedMap[canonicalKey] = m.copy(id = canonicalKey, memberId = canonicalKey)
            }
        }
        // Локальный список объединяется с облачным:
        // - если в облаке заявка ожидает подтверждения (PENDING), облачная заявка имеет приоритет над устаревшей локальной записью,
        //   кроме случая, когда администратор только что локально утвердил эту заявку (!m.isPendingRole && !m.isRejected).
        // - если в облаке заявка уже подтверждена (APPROVED), сохраняем подтверждённую роль из облака.
        localList.forEach { m ->
            if (m.isWorkspaceConfig) return@forEach
            val rawKey = m.memberId.ifBlank { m.id }
            val normKey = normalizeMemberKey(rawKey)
            val canonicalKey = SiteMemberDocument.canonicalMemberId(rawKey, m.email)
            val isDeleted = (rawKey in deletedIds || normKey in deletedIds || canonicalKey in deletedIds) && !m.isPendingRole
            if (canonicalKey.isNotBlank() &&
                !CorporateSeedData.isLegacyFakeSeedMemberId(rawKey) &&
                !CorporateSeedData.isLegacyFakeSeedMemberId(normKey) &&
                !isDeleted
            ) {
                val existingRemote = mergedMap[canonicalKey]
                when {
                    existingRemote == null -> {
                        mergedMap[canonicalKey] = m.copy(id = canonicalKey, memberId = canonicalKey)
                    }
                    existingRemote.isPendingRole && !existingRemote.isRejected -> {
                        // В облаке висит активная заявка PENDING: оставляем её видимой для администратора,
                        // заменяя только если администратор уже утвердил её локально
                        val isAdminActor = (_currentMemberRecord.value?.parsedRoleOrNull?.isAdminOrHead == true) ||
                            initialHeadActivated ||
                            SiteMemberDocument.isRootAdminEmail(currentUserEmail)
                        if (isAdminActor && !m.isPendingRole && !m.isRejected && m.cleanApprovedByName.isNotBlank() && m.cleanApprovedByName != "Заявка") {
                            mergedMap[canonicalKey] = m.copy(id = canonicalKey, memberId = canonicalKey)
                        } else {
                            mergedMap[canonicalKey] = existingRemote
                        }
                    }
                    !existingRemote.isPendingRole && !existingRemote.isRejected && m.isPendingRole -> {
                        val optimistic = getActiveOptimisticMember(canonicalKey, existingRemote)
                        mergedMap[canonicalKey] = optimistic ?: existingRemote
                    }
                    else -> {
                        val optimistic = getActiveOptimisticMember(canonicalKey, existingRemote)
                        mergedMap[canonicalKey] = optimistic ?: existingRemote
                    }
                }
            }
        }
        mergedMap.values.sortedWith(
            compareBy<SiteMemberDocument> { !it.isPendingRole }
                .thenBy { it.fullName }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = _localSiteMembers.value
    )

    val activeEmployee: StateFlow<CorporateEmployee> = combine(
        _currentMemberRecord,
        siteMembersState,
        _siteName
    ) { memberRecord, allMembers, currentSiteName ->
        // Актуальная запись из объединённого облачно-локального списка приоритетна, чтобы смена роли вступала в силу мгновенно
        val matchedFromList = allMembers.firstOrNull { m ->
            val mNorm = normalizeMemberKey(m.memberId.ifBlank { m.id })
            mNorm == normalizedCurrentUserId ||
                m.memberId == currentUserId ||
                m.id == currentUserId ||
                (memberRecord != null && mNorm == normalizeMemberKey(memberRecord.memberId.ifBlank { memberRecord.id })) ||
                (currentUserEmail.isNotBlank() && m.email.equals(currentUserEmail, ignoreCase = true))
        }
        val matched = matchedFromList ?: memberRecord

        if (matched != null) {
            matched.toCorporateEmployee(defaultSiteName = currentSiteName)
        } else {
            val isRootAdmin = initialHeadActivated || SiteMemberDocument.isRootAdminEmail(currentUserEmail)
            val fallbackRole = if (isRootAdmin) CorporateRole.ADMIN else CorporateRole.HEAD
            val defaultName = currentUserName.ifBlank {
                currentUserEmail.substringBefore("@").ifBlank { fallbackRole.titleRu }
            }
            CorporateEmployee(
                id = currentUserId,
                fullName = defaultName,
                shortName = defaultName,
                position = fallbackRole.titleRu,
                role = fallbackRole,
                groupId = "grp_control",
                groupName = initialSubdivision.ifBlank { "АУП и управление участком" },
                siteId = CorporateSeedData.DEFAULT_SITE_ID,
                siteName = initialSiteName.ifBlank { currentSiteName },
                supervisorId = null,
                phone = "",
                email = currentUserEmail
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CorporateEmployee(
            id = currentUserId,
            fullName = currentUserName.ifBlank { "Администратор" },
            shortName = currentUserName.ifBlank { "Администратор" },
            position = "Администратор",
            role = if (initialHeadActivated || SiteMemberDocument.isRootAdminEmail(currentUserEmail)) {
                CorporateRole.ADMIN
            } else {
                CorporateRole.HEAD
            },
            groupId = "grp_control",
            groupName = initialSubdivision.ifBlank { "АУП и управление участком" },
            siteId = CorporateSeedData.DEFAULT_SITE_ID,
            siteName = initialSiteName.ifBlank { _siteName.value },
            supervisorId = null,
            phone = "",
            email = currentUserEmail
        )
    )

    // Список реальных сотрудников для назначения задач (без фейковых людей)
    val availableEmployees: StateFlow<List<CorporateEmployee>> = combine(
        activeEmployee,
        siteMembersState,
        _siteName
    ) { currentEmp, members, currentSiteName ->
        val approvedEmployees = members
            .filter { !it.isPendingRole && !it.isRejected }
            .map { it.toCorporateEmployee(defaultSiteName = currentSiteName) }
        val map = LinkedHashMap<String, CorporateEmployee>()
        map[normalizeMemberKey(currentEmp.id)] = currentEmp
        approvedEmployees.forEach { emp ->
            map[normalizeMemberKey(emp.id)] = emp
        }
        map.values.toList()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = listOf(activeEmployee.value)
    )

    private val firestoreTasksFlow = repository.observeTasks(currentUserId)
        .onStart { emit(emptyList()) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }

    private fun sanitizeTaskLocationAndSubdivision(task: TaskDocument): TaskDocument {
        val fallbackSite = _siteName.value
        val cleanGroup = CorporateSeedData.sanitizeSubdivisionName(task.groupName)
        val cleanGeo = CorporateSeedData.sanitizeSiteOrLocation(
            raw = task.geoLocation,
            fallbackSite = fallbackSite,
            fallbackSubdivision = cleanGroup
        )
        return if (cleanGroup != task.groupName || cleanGeo != task.geoLocation) {
            task.copy(
                groupName = cleanGroup,
                geoLocation = cleanGeo
            )
        } else {
            task
        }
    }

    // Локальные задачи и изменения объединяются поверх Firestore и фильтруют удалённые/демо задачи,
    // а также автоматически переносят на текущий день все работы, по которым не отчитались до 23:59.
    val tasksState: StateFlow<UiState<List<TaskDocument>>> = combine(
        firestoreTasksFlow,
        _localTasks,
        _deletedTaskIds,
        _currentEpochDay
    ) { remoteTasks, localTasks, deletedIds, todayEpochDay ->
        val mergedMap = LinkedHashMap<String, TaskDocument>()
        remoteTasks.forEach { rawTask ->
            val task = sanitizeTaskLocationAndSubdivision(rawTask)
            if (task.id.isNotBlank() &&
                !CorporateSeedData.isLegacyFakeSeedTaskId(task.id) &&
                task.id !in deletedIds
            ) {
                mergedMap[task.id] = task
            }
        }
        // Объединяем локальные и облачные задачи, выбирая более свежую ревизию по истории/фото/комментариям
        localTasks.forEach { rawLocal ->
            val localTask = sanitizeTaskLocationAndSubdivision(rawLocal)
            if (localTask.id.isNotBlank() &&
                !CorporateSeedData.isLegacyFakeSeedTaskId(localTask.id) &&
                localTask.id !in deletedIds
            ) {
                val remoteTask = mergedMap[localTask.id]
                if (remoteTask == null) {
                    mergedMap[localTask.id] = localTask
                } else {
                    mergedMap[localTask.id] = sanitizeTaskLocationAndSubdivision(
                        mergeTaskRevisions(remoteTask, localTask)
                    )
                }
            }
        }
        val normalizedTasks = mergedMap.values.map { task ->
            if (task.shouldAutoCarryOverToToday(todayEpochDay)) {
                val shift = (todayEpochDay - task.dueDateEpochDay).coerceAtLeast(1L)
                val origDay = if (task.originalDueDateEpochDay > 0L) {
                    minOf(task.originalDueDateEpochDay, task.dueDateEpochDay)
                } else {
                    task.dueDateEpochDay
                }
                task.copy(
                    dueDateEpochDay = todayEpochDay,
                    originalDueDateEpochDay = origDay,
                    carryoverCount = task.carryoverCount + shift
                )
            } else {
                task
            }
        }
        UiState.Success(
            normalizedTasks.sortedWith(
                compareBy<TaskDocument> { it.taskStatus.isTerminalOrDone }
                    .thenBy { it.dueDateEpochDay }
                    .thenByDescending { it.taskPriority.weight }
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UiState.Success(_localTasks.value)
    )

    private val firestoreTemplatesFlow = repository.observeReportTemplates(currentUserId)
        .onStart { emit(emptyList()) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }

    val templatesState: StateFlow<UiState<List<ReportTemplateDocument>>> = combine(
        firestoreTemplatesFlow,
        _localTemplates,
        _currentEpochDay,
        combine(_organizationName, _siteName, ::Pair),
        activeEmployee
    ) { remote, local, epochDay, orgSite, emp ->
        val (org, site) = orgSite
        val baseList = if (remote.isNotEmpty()) remote else local
        val resolvedHeader = ReportDocumentGenerator.formatOrgHeader(
            organizationName = org,
            subdivisionName = emp.groupName,
            siteName = emp.siteName.ifBlank { site }
        )
        val normalized = baseList.map { tpl ->
            val resolvedName = ReportDocumentGenerator.resolveTemplateDisplayName(tpl, epochDay)
            tpl.copy(
                name = resolvedName,
                orgHeader = resolvedHeader
            )
        }
        UiState.Success(normalized)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Success(_localTemplates.value)
    )

    private val firestoreGeneratedReportsFlow = repository.observeGeneratedReports(currentUserId)
        .onStart { emit(emptyList()) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }

    val generatedReportsState: StateFlow<UiState<List<GeneratedReportDocument>>> = combine(
        firestoreGeneratedReportsFlow,
        _localGeneratedReports
    ) { remote, local ->
        val merged = (local + remote).distinctBy { it.id.ifBlank { it.filePath } }
        UiState.Success(merged)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Success(emptyList())
    )

    private val firestoreAuditLogsFlow = repository.observeAuditLogs(currentUserId)
        .onStart { emit(emptyList()) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }

    val auditLogsState: StateFlow<UiState<List<AuditLogDocument>>> = combine(
        firestoreAuditLogsFlow,
        _localAuditLogs
    ) { remote, local ->
        val cleanRemote = remote.filterNot { it.id.contains("audit_seed_") }
        val merged = (local + cleanRemote).distinctBy { it.id }
        UiState.Success(merged)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Success(_localAuditLogs.value)
    )

    val statisticsState: StateFlow<StatisticsSummary> = combine(
        activeEmployee,
        tasksState,
        availableEmployees
    ) { employee, tState, employeesList ->
        val allTasks = (tState as? UiState.Success)?.data ?: emptyList()
        repository.calculateRoleScopedStatistics(employee, allTasks, employeesList)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = repository.calculateRoleScopedStatistics(
            activeEmployee.value,
            _localTasks.value,
            listOf(activeEmployee.value)
        )
    )

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val connected = firebaseAuth.currentUser != null
        val wasConnected = _isCloudSyncActive.value
        _isCloudSyncActive.value = connected
        if (connected && !wasConnected) {
            onCloudAuthConnected()
        }
    }

    init {
        try {
            Firebase.auth.addAuthStateListener(authStateListener)
        } catch (_: Exception) {
        }
        initializeUserAndRoleStatus()
        observeFirestoreCarryoverTasks()
        observeMemberRoleUpdates()
        observeRpgWorkspaceUpdates()
        observeTaskReportNotifications()
        startPeriodicCloudMembersSync()
    }

    override fun onCleared() {
        super.onCleared()
        try {
            Firebase.auth.removeAuthStateListener(authStateListener)
        } catch (_: Exception) {
        }
    }

    fun onCloudAuthConnected() {
        _isCloudSyncActive.value = isCloudAuthenticated
        initializeUserAndRoleStatus()
        refreshSiteMembersQueue(showBanner = true)
        viewModelScope.launch {
            if (isCloudAuthenticated) {
                syncSiteMembersFromCloudSilently()
                syncTasksAndPhotosWithCloudSilently()
                syncRpgWorkspaceWithCloudSilently()
            }
        }
    }

    private fun startPeriodicCloudMembersSync() {
        viewModelScope.launch {
            // Первичная подгрузка очереди заявок и фотоотчётов из Firestore при старте
            delay(1200L)
            processAutomaticMidnightCarryover()
            if (isCloudAuthenticated) {
                syncSiteMembersFromCloudSilently()
                syncTasksAndPhotosWithCloudSilently()
                syncRpgWorkspaceWithCloudSilently()
            }
            while (isActive) {
                delay(12_000L)
                _isCloudSyncActive.value = isCloudAuthenticated
                processAutomaticMidnightCarryover()
                if (isCloudAuthenticated) {
                    syncSiteMembersFromCloudSilently()
                    syncTasksAndPhotosWithCloudSilently()
                    syncRpgWorkspaceWithCloudSilently()
                    val cur = _currentMemberRecord.value
                    if (cur != null && cur.isPendingRole) {
                        val grp = CorporateSeedData.workGroups.firstOrNull {
                            it.name.equals(cur.groupName, ignoreCase = true)
                        }?.copy(name = cur.groupName)
                            ?: CorporateSeedData.workGroups.first().copy(id = cur.groupId, name = cur.groupName)
                        val remoteResolved = repository.registerOrResolveSiteMember(
                            rawMemberId = SiteMemberDocument.canonicalMemberId(cur.memberId.ifBlank { cur.id }, cur.email),
                            email = cur.email,
                            fullName = cur.fullName,
                            position = cur.position,
                            requestedGroup = grp,
                            siteName = cur.effectiveSiteName.ifBlank { _siteName.value },
                            forceHeadActivation = false
                        ).getOrNull()
                        if (remoteResolved != null && !remoteResolved.isPendingRole && !remoteResolved.isRejected) {
                            val canonicalId = SiteMemberDocument.canonicalMemberId(cur.memberId.ifBlank { cur.id }, cur.email)
                            val unlocked = remoteResolved.copy(id = canonicalId, memberId = canonicalId)
                            _currentMemberRecord.value = unlocked
                            upsertLocalMember(unlocked)
                            _bannerMessage.value = "Доступ открыт! Назначена роль: ${unlocked.parsedRoleOrNull?.titleRu}"
                        }
                    }
                }
            }
        }
    }

    private suspend fun syncSiteMembersFromCloudSilently() {
        val remoteMembers = repository.fetchAllSiteMembersOnce()
        if (remoteMembers.isEmpty()) return
        remoteMembers.firstOrNull { it.isWorkspaceConfig }?.let { configDoc ->
            applyWorkspaceConfigDocument(configDoc)
        }
        remoteMembers.forEach { remote ->
            if (remote.isWorkspaceConfig) return@forEach
            val canonicalId = SiteMemberDocument.canonicalMemberId(remote.memberId.ifBlank { remote.id }, remote.email)
            val normalizedRemote = remote.copy(id = canonicalId, memberId = canonicalId)
            if (getActiveOptimisticMember(canonicalId, normalizedRemote) != null) return@forEach
            val existingLocal = _localSiteMembers.value.firstOrNull {
                SiteMemberDocument.canonicalMemberId(it.memberId.ifBlank { it.id }, it.email) == canonicalId
            }
            if (existingLocal == null ||
                (remote.isPendingRole && !remote.isRejected) ||
                (!remote.isPendingRole && !remote.isRejected && existingLocal.isPendingRole) ||
                !isSameMemberSyncState(existingLocal, normalizedRemote)
            ) {
                upsertLocalMember(normalizedRemote)
            }
        }
    }

    private fun applyWorkspaceConfigDocument(configDoc: SiteMemberDocument) {
        val cloudSubdivisions = configDoc.decodeWorkspaceSubdivisions()
            .map { it.trim() }
            .filter { it.isNotBlank() && it !in LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
            .distinct()
        if (cloudSubdivisions != _subdivisionsList.value) {
            _subdivisionsList.value = cloudSubdivisions
            appContext?.let { LocalWorkspaceStore.saveSubdivisions(it, cloudSubdivisions) }
        }
        val cloudSites = configDoc.decodeWorkspaceSites()
            .map { it.trim() }
            .filter { it.isNotBlank() && it !in LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
            .distinct()
        if (cloudSites.isNotEmpty() && cloudSites != _sitesList.value) {
            _sitesList.value = cloudSites
            appContext?.let { LocalWorkspaceStore.saveSites(it, cloudSites) }
        }
    }

    private fun extractPhotoSortEpoch(photo: PhotoReportItem): Long {
        val match = Regex("""^ph_(\d{10,16})""").find(photo.id)
        return match?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
    }

    private fun mergePhotoListsPreservingBase64(
        remoteEncoded: List<String>,
        localEncoded: List<String>
    ): List<String> {
        if (remoteEncoded.isEmpty() && localEncoded.isEmpty()) return emptyList()
        val remoteDecoded = remoteEncoded.map { PhotoReportItem.decode(it) }
        val localDecoded = localEncoded.map { PhotoReportItem.decode(it) }
        val mergedByKey = LinkedHashMap<String, PhotoReportItem>()

        (remoteDecoded + localDecoded).forEach { item ->
            val key = item.id.ifBlank { "${item.capturedAtText}_${item.comment}" }
            val upgradedUri = PhotoCaptureUtils.ensureCloudSyncedUriString(item.uriString, item.id)
            val candidate = if (upgradedUri != item.uriString) item.copy(uriString = upgradedUri) else item
            val existing = mergedByKey[key]
            if (existing == null) {
                mergedByKey[key] = candidate
            } else {
                val candidateLocal = PhotoCaptureUtils.extractLocalPath(candidate.uriString)
                val existingLocal = PhotoCaptureUtils.extractLocalPath(existing.uriString)
                val resolvedLocal = candidateLocal.ifBlank { existingLocal }
                val resolvedDocId = PhotoCaptureUtils.extractCloudPhotoDocId(candidate.uriString)
                    ?: PhotoCaptureUtils.extractCloudPhotoDocId(existing.uriString)
                    ?: candidate.id.takeIf { it.isNotBlank() }
                val resolvedB64 = PhotoCaptureUtils.extractBase64Payload(candidate.uriString)
                    .ifBlank { PhotoCaptureUtils.extractBase64Payload(existing.uriString) }
                val mergedUri = if (resolvedLocal.startsWith("stamp://")) {
                    existing.uriString
                } else {
                    PhotoCaptureUtils.buildCombinedUri(
                        localPath = resolvedLocal,
                        photoDocId = resolvedDocId,
                        inlineBase64 = resolvedB64
                    )
                }
                mergedByKey[key] = candidate.copy(uriString = mergedUri)
            }
        }
        return mergedByKey.values
            .sortedWith(
                compareBy<PhotoReportItem> { extractPhotoSortEpoch(it) }
                    .thenBy { it.capturedAtText }
                    .thenBy { it.id }
            )
            .map { it.encode() }
            .takeLast(15)
    }

    private fun mergeTaskRevisions(
        remoteTask: TaskDocument,
        localTask: TaskDocument
    ): TaskDocument {
        val mergedPhotos = mergePhotoListsPreservingBase64(remoteTask.photoItems, localTask.photoItems)
        return resolveMergedTaskRevision(
            remoteTask = remoteTask,
            localTask = localTask,
            isLocalPendingCloudSync = localTask.id in _pendingCloudTaskSyncIds.value,
            mergedPhotos = mergedPhotos
        )
    }

    private suspend fun hydrateMissingTaskPhotosBlocking(
        task: TaskDocument,
        forceRefresh: Boolean = false
    ): Int {
        val ctx = appContext ?: return 0
        if (!isCloudAuthenticated || task.id.isBlank()) return 0
        val photos = task.decodedPhotos()
        if (photos.isEmpty()) return 0

        val missingDocIds = photos.mapNotNull { ph ->
            val docId = PhotoCaptureUtils.extractCloudPhotoDocId(ph.uriString) ?: ph.id.takeIf { it.isNotBlank() }
            if (docId != null && (forceRefresh || !PhotoCaptureUtils.hasCachedCloudPhoto(ctx, docId))) {
                docId
            } else {
                null
            }
        }.distinct()
        if (missingDocIds.isEmpty()) return 0

        return withContext(Dispatchers.IO) {
            var count = 0
            val cachedIds = mutableSetOf<String>()
            val byTaskDocs = repository.fetchTaskPhotosForTaskFromCloud(task.id).getOrNull().orEmpty()
            byTaskDocs.forEach { photoDoc ->
                val docId = photoDoc.photoId.ifBlank { photoDoc.id }
                if (docId.isNotBlank() && photoDoc.imageBase64.isNotBlank()) {
                    if (PhotoCaptureUtils.saveCloudPhotoBytesToLocalCache(ctx, docId, photoDoc.imageBase64) != null) {
                        cachedIds.add(docId)
                        count++
                    }
                }
            }
            missingDocIds.filterNot { it in cachedIds }.forEach { docId ->
                val singleDoc = repository.fetchTaskPhotoFromCloud(docId).getOrNull()
                if (singleDoc != null && singleDoc.imageBase64.isNotBlank()) {
                    if (PhotoCaptureUtils.saveCloudPhotoBytesToLocalCache(ctx, docId, singleDoc.imageBase64) != null) {
                        count++
                    }
                }
            }
            count
        }
    }

    fun hydrateTaskPhotosFromCloud(task: TaskDocument, forceRefresh: Boolean = false) {
        val ctx = appContext ?: return
        if (!isCloudAuthenticated || task.id.isBlank()) return
        val photos = task.decodedPhotos()
        if (photos.isEmpty()) return
        if (task.id in _hydratingPhotoTaskIds.value) return

        val hasMissing = photos.any { ph ->
            val docId = PhotoCaptureUtils.extractCloudPhotoDocId(ph.uriString) ?: ph.id.takeIf { it.isNotBlank() }
            docId != null && (forceRefresh || !PhotoCaptureUtils.hasCachedCloudPhoto(ctx, docId))
        }
        if (!hasMissing) return

        _hydratingPhotoTaskIds.value = _hydratingPhotoTaskIds.value + task.id
        viewModelScope.launch {
            try {
                val downloadedCount = hydrateMissingTaskPhotosBlocking(task, forceRefresh)
                if (downloadedCount > 0 || forceRefresh) {
                    _cloudPhotoCacheVersion.value = _cloudPhotoCacheVersion.value + 1
                }
            } finally {
                _hydratingPhotoTaskIds.value = _hydratingPhotoTaskIds.value - task.id
            }
        }
    }

    private suspend fun uploadTaskPhotosListToCloud(
        taskId: String,
        authorName: String,
        photos: List<PhotoReportItem>,
        onlyMissingFromSessionCache: Boolean = true
    ): Pair<Boolean, String?> {
        if (!isCloudAuthenticated || taskId.isBlank()) return false to "Нет авторизации Google"
        var allSucceeded = true
        var firstError: String? = null
        withContext(Dispatchers.IO) {
            photos.forEach { ph ->
                val docId = PhotoCaptureUtils.extractCloudPhotoDocId(ph.uriString) ?: ph.id
                if (docId.isBlank()) return@forEach
                if (onlyMissingFromSessionCache && docId in uploadedCloudPhotoDocIds) return@forEach
                val payload = PhotoCaptureUtils.prepareFullCloudPayload(appContext, ph.uriString, docId)
                if (payload != null) {
                    val res = repository.uploadTaskPhotoToCloud(
                        taskId = taskId,
                        photoId = docId,
                        authorName = ph.authorName.ifBlank { authorName },
                        imageBase64 = payload.first,
                        width = payload.second,
                        height = payload.third
                    )
                    if (res.isSuccess) {
                        uploadedCloudPhotoDocIds.add(docId)
                    } else {
                        allSucceeded = false
                        if (firstError == null) {
                            firstError = res.exceptionOrNull()?.localizedMessage ?: "ошибка записи task_photos"
                        }
                    }
                }
            }
        }
        return allSucceeded to firstError
    }

    fun retryOrHydrateTaskPhotos(taskId: String) {
        val currentTask = findTaskById(taskId) ?: return
        if (!isCloudAuthenticated) {
            _bannerMessage.value = "Подключите Google-аккаунт для синхронизации фото с облаком"
            return
        }
        val photos = currentTask.decodedPhotos()
        val hasLocalUploadableSource = photos.any { ph ->
            val localPath = PhotoCaptureUtils.extractLocalPath(ph.uriString)
            (localPath.isNotBlank() && java.io.File(localPath).exists()) ||
                PhotoCaptureUtils.hasInlineBase64(ph.uriString)
        }
        if (taskId in _failedPhotoSyncTaskIds.value || hasLocalUploadableSource) {
            _uploadingPhotoTaskIds.value = _uploadingPhotoTaskIds.value + taskId
            viewModelScope.launch {
                try {
                    val (uploadedOk, photoErr) = uploadTaskPhotosListToCloud(
                        taskId = taskId,
                        authorName = activeEmployee.value.shortName,
                        photos = photos,
                        onlyMissingFromSessionCache = false
                    )
                    val upgradedPhotos = photos.map { ph ->
                        val docId = PhotoCaptureUtils.extractCloudPhotoDocId(ph.uriString) ?: ph.id
                        val synced = PhotoCaptureUtils.ensureCloudSyncedUriString(ph.uriString, docId)
                        ph.copy(uriString = PhotoCaptureUtils.attachCloudDocId(synced, docId)).encode()
                    }
                    val upgradedTask = currentTask.copy(photoItems = upgradedPhotos)
                    val saveTaskRes = repository.saveTaskPhotosToFirestore(upgradedTask)
                    if (saveTaskRes.isSuccess && uploadedOk) {
                        upsertLocalTask(upgradedTask)
                        _failedPhotoSyncTaskIds.value = _failedPhotoSyncTaskIds.value - taskId
                        _bannerMessage.value = "Фотоотчёт синхронизирован с облаком"
                    } else {
                        _failedPhotoSyncTaskIds.value = _failedPhotoSyncTaskIds.value + taskId
                        val reason = saveTaskRes.exceptionOrNull()?.localizedMessage ?: photoErr ?: "проверьте сеть"
                        _bannerMessage.value = "Не удалось отправить фото в облако: $reason"
                    }
                } finally {
                    _uploadingPhotoTaskIds.value = _uploadingPhotoTaskIds.value - taskId
                }
            }
        }
        hydrateTaskPhotosFromCloud(currentTask, forceRefresh = true)
    }

    private suspend fun syncTasksAndPhotosWithCloudSilently() {
        val remoteTasks = repository.getUserTasks().getOrNull().orEmpty()
        val deletedIds = _deletedTaskIds.value
        val currentLocalMap = _localTasks.value.associateBy { it.id }.toMutableMap()
        var localChanged = false

        // Повторная отправка в Firestore всех задач, ожидающих облачной синхронизации (включая задачи без фото)
        val pendingSyncSnapshot = _pendingCloudTaskSyncIds.value.toList()
        pendingSyncSnapshot.forEach { pendingId ->
            if (pendingId in deletedIds) {
                clearTaskPendingCloudSync(pendingId)
                return@forEach
            }
            val localVer = currentLocalMap[pendingId]
            if (localVer != null) {
                val remoteVer = remoteTasks.firstOrNull { it.id == pendingId }
                val taskToPush = if (remoteVer != null) mergeTaskRevisions(remoteVer, localVer) else localVer
                if (repository.upsertTaskInFirestore(taskToPush).isSuccess) {
                    clearTaskPendingCloudSync(pendingId)
                }
            } else {
                clearTaskPendingCloudSync(pendingId)
            }
        }

        remoteTasks.forEach { remote ->
            if (remote.id.isNotBlank() &&
                !CorporateSeedData.isLegacyFakeSeedTaskId(remote.id) &&
                remote.id !in deletedIds
            ) {
                val existingLocal = currentLocalMap[remote.id]
                val merged = if (existingLocal == null) remote else mergeTaskRevisions(remote, existingLocal)
                val todayReal = CorporateSeedData.currentDeviceEpochDay()
                val normalized = if (merged.shouldAutoCarryOverToToday(todayReal)) {
                    val carried = merged.carryOverToDay(
                        targetEpochDay = todayReal,
                        timestampText = nowText(),
                        actorName = "Автоперенос 23:59"
                    )
                    markTaskPendingCloudSync(carried.id)
                    carried
                } else {
                    merged
                }
                if (existingLocal != normalized) {
                    currentLocalMap[remote.id] = normalized
                    localChanged = true
                }
            }
        }

        // Автоматическая догрузка компактного #b64= и полноразмерных task_photos в облако для локальных снимков
        val ctx = appContext
        currentLocalMap.values.toList().forEach { task ->
            val decoded = task.decodedPhotos()
            if (decoded.isEmpty()) return@forEach

            var taskPhotosUpgraded = false
            val upgradedPhotos = decoded.map { ph ->
                val syncedUri = PhotoCaptureUtils.ensureCloudSyncedUriString(ph.uriString, ph.id)
                val withDoc = PhotoCaptureUtils.attachCloudDocId(syncedUri, ph.id)
                if (withDoc != ph.uriString) {
                    taskPhotosUpgraded = true
                    ph.copy(uriString = withDoc)
                } else {
                    ph
                }
            }
            val effectiveTask = if (taskPhotosUpgraded) {
                val updated = task.copy(photoItems = upgradedPhotos.map { it.encode() })
                currentLocalMap[task.id] = updated
                localChanged = true
                updated
            } else {
                task
            }

            // 1. Повторная отправка полноразмерных фото, созданных на этом устройстве или упавших ранее
            val shouldAttemptUpload = task.id in _failedPhotoSyncTaskIds.value ||
                taskPhotosUpgraded ||
                decoded.any { ph ->
                    val docId = PhotoCaptureUtils.extractCloudPhotoDocId(ph.uriString) ?: ph.id
                    val lp = PhotoCaptureUtils.extractLocalPath(ph.uriString)
                    docId.isNotBlank() &&
                        docId !in uploadedCloudPhotoDocIds &&
                        lp.isNotBlank() &&
                        java.io.File(lp).exists()
                }
            var taskSaveOk = true
            var photoUploadOk = true
            if (shouldAttemptUpload) {
                val (upOk, _) = uploadTaskPhotosListToCloud(
                    taskId = effectiveTask.id,
                    authorName = activeEmployee.value.shortName,
                    photos = effectiveTask.decodedPhotos(),
                    onlyMissingFromSessionCache = true
                )
                photoUploadOk = upOk
            }

            val remoteVersion = remoteTasks.firstOrNull { it.id == task.id }
            val localHasB64 = effectiveTask.photoItems.any { PhotoCaptureUtils.hasInlineBase64(it) }
            val remoteHasB64 = remoteVersion?.photoItems?.any { PhotoCaptureUtils.hasInlineBase64(it) } == true
            val countMismatch = remoteVersion != null && effectiveTask.photoItems.size > remoteVersion.photoItems.size
            if (taskPhotosUpgraded || (localHasB64 && !remoteHasB64) || countMismatch || task.id in _failedPhotoSyncTaskIds.value) {
                taskSaveOk = repository.saveTaskPhotosToFirestore(effectiveTask).isSuccess
            }
            if (taskSaveOk && photoUploadOk) {
                _failedPhotoSyncTaskIds.value = _failedPhotoSyncTaskIds.value - task.id
            }

            // 2. Подгрузка полноразмерных фото из task_photos на телефон проверяющего
            if (ctx != null) {
                val needsCloudCache = effectiveTask.decodedPhotos().any { ph ->
                    val docId = PhotoCaptureUtils.extractCloudPhotoDocId(ph.uriString) ?: ph.id
                    docId.isNotBlank() && !PhotoCaptureUtils.hasCachedCloudPhoto(ctx, docId)
                }
                if (needsCloudCache) {
                    hydrateTaskPhotosFromCloud(effectiveTask, forceRefresh = false)
                }
            }
        }

        if (localChanged) {
            persistTasksLocally(currentLocalMap.values.toList())
        }
    }

    private fun postSystemNotificationForPendingMember(member: SiteMemberDocument, totalPendingCount: Int) {
        val ctx = appContext ?: return
        try {
            val channelId = "pending_user_requests_channel"
            val notificationManager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    channelId,
                    "Заявки новых пользователей",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Извещения руководителю и администратору о новых заявках на вход в систему"
                    enableVibration(true)
                }
                notificationManager.createNotificationChannel(channel)
            }

            val intent = Intent(ctx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                ctx,
                member.memberId.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val emailPart = if (member.email.isNotBlank() && !member.email.endsWith("@site1.ru")) {
                " (${member.email})"
            } else {
                ""
            }
            val detailsText = buildString {
                append("${member.fullName}$emailPart ожидает подтверждения роли")
                if (member.position.isNotBlank()) append(" • ${member.position}")
                if (member.groupName.isNotBlank()) append(" • ${member.groupName}")
                if (totalPendingCount > 1) append(" (всего ожидают: $totalPendingCount чел.)")
            }

            val notification = NotificationCompat.Builder(ctx, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Новая заявка на вход в систему")
                .setContentText(detailsText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(detailsText))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            notificationManager.notify(
                10000 + (member.memberId.ifBlank { member.id }.hashCode() and 0x7FFF),
                notification
            )
        } catch (_: Exception) {
            // Безопасная обработка при отсутствии разрешения POST_NOTIFICATIONS или в unit-тестах
        }
    }

    private fun markTaskEventKeysSeen(keys: Collection<String>) {
        if (keys.isEmpty()) return
        synchronized(notifiedTaskEventKeys) {
            var changed = false
            keys.forEach { k ->
                if (k.isNotBlank() && notifiedTaskEventKeys.add(k)) {
                    changed = true
                }
            }
            if (changed) {
                appContext?.let { LocalWorkspaceStore.saveNotifiedTaskEvents(it, notifiedTaskEventKeys) }
            }
        }
    }

    private fun postSystemNotificationForTaskEvent(event: TaskNotificationEvent) {
        val ctx = appContext ?: return
        try {
            val channelId = "task_reports_notifications_channel"
            val notificationManager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    channelId,
                    "Отчёты и задачи",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Уведомления телефона о сдаче отчётов, фотофиксации, подтверждении и отклонении задач"
                    enableVibration(true)
                    enableLights(true)
                }
                notificationManager.createNotificationChannel(channel)
            }

            val intent = Intent(ctx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_task_id", event.taskId)
            }
            val pendingIntent = PendingIntent.getActivity(
                ctx,
                event.eventKey.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(ctx, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(event.title)
                .setContentText(event.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(event.body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            val notifId = 20000 + (event.eventKey.hashCode() and 0x7FFF)
            notificationManager.notify(notifId, notification)
        } catch (_: Exception) {
            // Безопасная обработка при отсутствии разрешения POST_NOTIFICATIONS или в unit-тестах
        }
    }

    private fun observeTaskReportNotifications() {
        viewModelScope.launch {
            combine(
                tasksState,
                activeEmployee,
                availableEmployees
            ) { tState, currentEmp, employeesList ->
                val tasksList = (tState as? UiState.Success)?.data ?: emptyList()
                Triple(tasksList, currentEmp, employeesList)
            }.collect { (tasksList, currentEmp, employeesList) ->
                if (tasksList.isEmpty()) return@collect
                val seenSnapshot = synchronized(notifiedTaskEventKeys) { notifiedTaskEventKeys.toSet() }
                val outcome = computePendingTaskNotifications(
                    tasks = tasksList,
                    currentEmployee = currentEmp,
                    employees = employeesList,
                    seenEventKeys = seenSnapshot,
                    isBaselineReady = taskNotifBaselineReady
                )
                if (outcome.keysToMarkSeen.isNotEmpty()) {
                    markTaskEventKeysSeen(outcome.keysToMarkSeen)
                }
                if (!taskNotifBaselineReady) {
                    taskNotifBaselineReady = true
                    appContext?.let { LocalWorkspaceStore.setTaskNotifBaselineReady(it, true) }
                }
                if (outcome.eventsToNotify.isNotEmpty()) {
                    outcome.eventsToNotify.take(5).forEach { ev ->
                        postSystemNotificationForTaskEvent(ev)
                    }
                    val firstEv = outcome.eventsToNotify.first()
                    if (firstEv.type == TaskNotificationType.REPORT_SUBMITTED ||
                        firstEv.type == TaskNotificationType.TASK_REJECTED ||
                        firstEv.type == TaskNotificationType.TASK_APPROVED
                    ) {
                        _bannerMessage.value = "${firstEv.title}: ${firstEv.body}"
                    }
                }
            }
        }
    }

    fun showBanner(message: String) {
        if (message.isNotBlank()) {
            _bannerMessage.value = message
        }
    }

    private fun observeMemberRoleUpdates() {
        viewModelScope.launch {
            firestoreSiteMembersFlow.collect { remoteRaw ->
                remoteRaw.firstOrNull { it.isWorkspaceConfig }?.let { configDoc ->
                    applyWorkspaceConfigDocument(configDoc)
                }
            }
        }
        viewModelScope.launch {
            siteMembersState.collect { members ->
                val cleanedSubdivisions = _subdivisionsList.value
                    .map { it.trim() }
                    .filter { it.isNotBlank() && it !in LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
                    .distinct()
                if (cleanedSubdivisions != _subdivisionsList.value) {
                    _subdivisionsList.value = cleanedSubdivisions
                    appContext?.let { LocalWorkspaceStore.saveSubdivisions(it, cleanedSubdivisions) }
                }
                val cleanedSites = _sitesList.value
                    .map { it.trim() }
                    .filter { it.isNotBlank() && it !in LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
                    .distinct()
                if (cleanedSites != _sitesList.value) {
                    _sitesList.value = cleanedSites
                    appContext?.let { LocalWorkspaceStore.saveSites(it, cleanedSites) }
                }

                // Извещение для Администратора / Руководителя о новых пользователях, ожидающих подтверждения
                val isCurrentAdminOrHead = initialHeadActivated ||
                    SiteMemberDocument.isRootAdminEmail(currentUserEmail) ||
                    activeEmployee.value.role.isAdminOrHead

                if (isCurrentAdminOrHead) {
                    val activePendingList = members.filter { it.isPendingRole && !it.isRejected }
                    val newPendingMembers = activePendingList.filter { pending ->
                        val key = SiteMemberDocument.canonicalMemberId(
                            pending.memberId.ifBlank { pending.id },
                            pending.email
                        )
                        key.isNotBlank() && key != normalizedCurrentUserId && notifiedPendingMemberKeys.add(key)
                    }
                    if (newPendingMembers.isNotEmpty()) {
                        val newest = newPendingMembers.first()
                        val emailLabel = newest.email.takeIf { it.isNotBlank() && !it.endsWith("@site1.ru") }?.let { " ($it)" }.orEmpty()
                        _bannerMessage.value = if (activePendingList.size == 1) {
                            "Новая заявка на вход: ${newest.fullName}$emailLabel — ожидает подтверждения роли"
                        } else {
                            "Новые заявки на вход (${activePendingList.size} чел.): ${newest.fullName}$emailLabel — назначьте роль"
                        }
                        newPendingMembers.forEach { pendingUser ->
                            postSystemNotificationForPendingMember(pendingUser, activePendingList.size)
                        }
                    }
                }

                // При любом изменении роли/профиля текущего пользователя в облаке обновляем локальную сессию мгновенно
                val cur = _currentMemberRecord.value ?: return@collect
                val curCanonical = SiteMemberDocument.canonicalMemberId(cur.memberId.ifBlank { cur.id }, cur.email)
                if (getActiveOptimisticMember(curCanonical, null) == null) {
                    val matched = members.firstOrNull { m ->
                        val mCanonical = SiteMemberDocument.canonicalMemberId(m.memberId.ifBlank { m.id }, m.email)
                        mCanonical == curCanonical ||
                            (cur.email.isNotBlank() && !cur.email.endsWith("@site1.ru") && m.email.equals(cur.email, ignoreCase = true))
                    }
                    if (matched != null && (!isSameMemberSyncState(cur, matched) || cur.isPendingRole != matched.isPendingRole)) {
                        val roleChanged = !cur.role.equals(matched.role, ignoreCase = true)
                        _currentMemberRecord.value = matched
                        upsertLocalMember(matched)
                        appContext?.let { ctx ->
                            saveCorporateSession(
                                ctx,
                                CorporateLoginSession(
                                    userId = currentUserId,
                                    email = matched.email.ifBlank { currentUserEmail },
                                    fullName = matched.fullName.ifBlank { currentUserName },
                                    isHeadActivated = !matched.isPendingRole && !matched.isRejected &&
                                        (matched.parsedRoleOrNull?.isAdminOrHead == true || SiteMemberDocument.isRootAdminEmail(currentUserEmail)),
                                    requestedSubdivision = matched.groupName,
                                    requestedSiteName = matched.effectiveSiteName,
                                    requestedPosition = matched.position
                                )
                            )
                        }
                        if (roleChanged && !matched.isPendingRole && !matched.isRejected) {
                            _bannerMessage.value = "Ваш статус обновлён: ${matched.parsedRoleOrNull?.titleRu ?: matched.role}"
                        }
                    }
                }
            }
        }
    }

    private fun persistTasksLocally(tasks: List<TaskDocument>) {
        _localTasks.value = tasks
        appContext?.let { LocalWorkspaceStore.saveTasks(it, tasks) }
    }

    private fun persistMembersLocally(members: List<SiteMemberDocument>) {
        _localSiteMembers.value = members
        appContext?.let { LocalWorkspaceStore.saveMembers(it, members) }
    }

    private fun initializeUserAndRoleStatus() {
        viewModelScope.launch {
            val cleanName = currentUserName.ifBlank {
                currentUserEmail.substringBefore("@").ifBlank { "Администратор" }
            }
            if (isCloudAuthenticated) {
                repository.ensureWorkspaceSeeded(cleanName)
            }

            val normalizedEmail = currentUserEmail.trim().lowercase()
            val isRootAdmin = initialHeadActivated || SiteMemberDocument.isRootAdminEmail(normalizedEmail)

            // Un-mark current user's keys from deletedIds so re-registration is never hidden
            val keysToUnblock = listOf(
                currentUserId,
                normalizeMemberKey(currentUserId),
                normalizedCurrentUserId
            ).filter { it.isNotBlank() }.distinct()
            _deletedMemberIds.value = _deletedMemberIds.value - keysToUnblock.toSet()
            appContext?.let { LocalWorkspaceStore.removeDeletedMemberIds(it, keysToUnblock) }

            // Refresh local store snapshot on startup
            appContext?.let { ctx ->
                val freshLocal = LocalWorkspaceStore.loadMembers(ctx).filterNot {
                    CorporateSeedData.isLegacyFakeSeedMemberId(it.memberId.ifBlank { it.id })
                }
                if (freshLocal.isNotEmpty()) {
                    _localSiteMembers.value = freshLocal
                }
            }

            val existingLocal = _localSiteMembers.value.firstOrNull { m ->
                val mEmail = m.email.trim().lowercase()
                val hasDifferentRealEmail = normalizedEmail.isNotBlank() &&
                    !normalizedEmail.endsWith("@site1.ru") &&
                    mEmail.isNotBlank() &&
                    !mEmail.endsWith("@site1.ru") &&
                    !mEmail.equals(normalizedEmail, ignoreCase = true)

                if (hasDifferentRealEmail) {
                    false
                } else {
                    val mNorm = SiteMemberDocument.canonicalMemberId(m.memberId.ifBlank { m.id }, mEmail)
                    mNorm == normalizedCurrentUserId ||
                        m.memberId == currentUserId ||
                        m.id == currentUserId ||
                        (normalizedEmail.isNotBlank() && mEmail == normalizedEmail)
                }
            }

            val resolvedMember = if (existingLocal != null) {
                val preserved = if (isRootAdmin && (existingLocal.isPendingRole || existingLocal.parsedRoleOrNull != CorporateRole.ADMIN)) {
                    val baseAdmin = existingLocal.copy(
                        id = normalizedCurrentUserId,
                        memberId = normalizedCurrentUserId,
                        email = normalizedEmail.ifBlank { existingLocal.email },
                        role = CorporateRole.ADMIN.code,
                        approvalStatus = MemberApprovalStatus.APPROVED.code,
                        position = existingLocal.position.ifBlank { "Администратор" }
                    )
                    baseAdmin.copy(
                        approvedByName = baseAdmin.encodeApprovedByForFirestore(
                            approverName = "Администратор",
                            isAdminRole = true
                        )
                    )
                } else if (!isRootAdmin && existingLocal.isPendingRole) {
                    val updatedSub = initialSubdivision.ifBlank { existingLocal.groupName }
                    val updatedSite = initialSiteName.ifBlank { existingLocal.effectiveSiteName.ifBlank { _siteName.value } }
                    val updatedPos = initialPosition.ifBlank { existingLocal.position.ifBlank { "Специалист" } }
                    val matchedGroup = CorporateSeedData.workGroups.firstOrNull {
                        it.name.equals(updatedSub, ignoreCase = true)
                    } ?: CorporateSeedData.workGroups.first().copy(name = updatedSub)
                    val draftPending = existingLocal.copy(
                        id = normalizedCurrentUserId,
                        memberId = normalizedCurrentUserId,
                        email = normalizedEmail.ifBlank { existingLocal.email },
                        fullName = cleanName.ifBlank { existingLocal.fullName },
                        position = updatedPos,
                        groupId = matchedGroup.id,
                        groupName = updatedSub,
                        siteName = updatedSite
                    )
                    draftPending.copy(
                        approvedByName = draftPending.encodeApprovedByForFirestore(
                            approverName = "Заявка",
                            explicitSiteName = updatedSite,
                            isAdminRole = false
                        )
                    )
                } else {
                    existingLocal.copy(
                        id = normalizedCurrentUserId,
                        memberId = normalizedCurrentUserId,
                        email = normalizedEmail.ifBlank { existingLocal.email }
                    )
                }
                upsertLocalMember(preserved, previousKey = existingLocal.memberId.ifBlank { existingLocal.id })

                // Always sync with Firestore so pending users appear on Admin devices and approved users get unlocked
                val remoteSynced = if (isCloudAuthenticated) {
                    val grp = CorporateSeedData.workGroups.firstOrNull {
                        it.name.equals(preserved.groupName, ignoreCase = true)
                    }?.copy(name = preserved.groupName)
                        ?: CorporateSeedData.workGroups.first().copy(id = preserved.groupId, name = preserved.groupName)

                    repository.registerOrResolveSiteMember(
                        rawMemberId = normalizedCurrentUserId,
                        email = preserved.email,
                        fullName = preserved.fullName,
                        position = preserved.position,
                        requestedGroup = grp,
                        siteName = preserved.effectiveSiteName.ifBlank { _siteName.value },
                        forceHeadActivation = isRootAdmin
                    ).getOrNull()
                } else {
                    null
                }

                if (remoteSynced != null && !remoteSynced.isPendingRole && !remoteSynced.isRejected) {
                    val synced = remoteSynced.copy(
                        id = normalizedCurrentUserId,
                        memberId = normalizedCurrentUserId
                    )
                    upsertLocalMember(synced)
                    synced
                } else {
                    preserved
                }
            } else if (isRootAdmin) {
                val resolvedSubdivision = initialSubdivision.ifBlank { "АУП и управление участком" }
                val resolvedSite = initialSiteName.ifBlank { _siteName.value }
                val baseAdminDoc = SiteMemberDocument(
                    id = normalizedCurrentUserId,
                    memberId = normalizedCurrentUserId,
                    email = normalizedEmail,
                    fullName = cleanName,
                    position = initialPosition.ifBlank { "Администратор" },
                    role = CorporateRole.ADMIN.code,
                    approvalStatus = MemberApprovalStatus.APPROVED.code,
                    groupId = "grp_control",
                    groupName = resolvedSubdivision,
                    approvedByName = "Администратор",
                    siteName = resolvedSite
                )
                val adminDoc = baseAdminDoc.copy(
                    approvedByName = baseAdminDoc.encodeApprovedByForFirestore(
                        approverName = "Администратор",
                        explicitSiteName = resolvedSite,
                        isAdminRole = true
                    )
                )
                upsertLocalMember(adminDoc)
                if (isCloudAuthenticated) {
                    repository.registerOrResolveSiteMember(
                        rawMemberId = normalizedCurrentUserId,
                        email = adminDoc.email,
                        fullName = adminDoc.fullName,
                        position = adminDoc.position,
                        requestedGroup = CorporateSeedData.workGroups.last().copy(name = resolvedSubdivision),
                        siteName = resolvedSite,
                        forceHeadActivation = true
                    )
                }
                adminDoc
            } else {
                val resolvedSubdivision = initialSubdivision.trim()
                val resolvedSite = initialSiteName.trim()
                val resolvedPos = initialPosition.ifBlank { "Специалист" }
                val matchedGroup = CorporateSeedData.workGroups.firstOrNull {
                    resolvedSubdivision.isNotBlank() && it.name.equals(resolvedSubdivision, ignoreCase = true)
                } ?: CorporateSeedData.workGroups.first().copy(name = resolvedSubdivision)

                val baseLocalPending = SiteMemberDocument(
                    id = normalizedCurrentUserId,
                    memberId = normalizedCurrentUserId,
                    email = normalizedEmail,
                    fullName = cleanName,
                    position = resolvedPos,
                    role = "PENDING",
                    approvalStatus = MemberApprovalStatus.PENDING.code,
                    groupId = matchedGroup.id,
                    groupName = resolvedSubdivision,
                    siteName = resolvedSite
                ).let { doc ->
                    doc.copy(
                        approvedByName = doc.encodeApprovedByForFirestore(
                            approverName = "Заявка",
                            explicitSiteName = resolvedSite,
                            isAdminRole = false
                        )
                    )
                }
                // Save locally first so the pending request is persisted immediately even before network completes
                upsertLocalMember(baseLocalPending)
                _currentMemberRecord.value = baseLocalPending

                val created = repository.registerOrResolveSiteMember(
                    rawMemberId = normalizedCurrentUserId,
                    email = normalizedEmail,
                    fullName = cleanName,
                    position = resolvedPos,
                    requestedGroup = matchedGroup.copy(name = resolvedSubdivision),
                    siteName = resolvedSite,
                    forceHeadActivation = false
                ).getOrNull()?.let { remoteMember ->
                    remoteMember.copy(
                        id = normalizedCurrentUserId,
                        memberId = normalizedCurrentUserId,
                        groupName = remoteMember.groupName.ifBlank { resolvedSubdivision },
                        siteName = remoteMember.effectiveSiteName.ifBlank { resolvedSite }
                    )
                } ?: baseLocalPending

                upsertLocalMember(created)
                created
            }

            _currentMemberRecord.value = resolvedMember
        }
    }

    private fun upsertLocalMember(member: SiteMemberDocument, previousKey: String? = null) {
        val rawKey = member.memberId.ifBlank { member.id }
        val normKey = SiteMemberDocument.canonicalMemberId(rawKey, member.email)
            .ifBlank { "emp_${System.currentTimeMillis()}" }
        val prevNormKey = previousKey?.let { normalizeMemberKey(it) }
        val cleanMemberEmail = member.email.trim().lowercase()
        val hasRealEmail = cleanMemberEmail.isNotBlank() && !cleanMemberEmail.endsWith("@site1.ru")

        val keysToUnblock = listOfNotNull(rawKey, normalizeMemberKey(rawKey), normKey, previousKey, prevNormKey)
            .filter { it.isNotBlank() }
            .distinct()
        _deletedMemberIds.value = _deletedMemberIds.value - keysToUnblock.toSet()
        appContext?.let { LocalWorkspaceStore.removeDeletedMemberIds(it, keysToUnblock) }

        val normalizedMember = member.copy(id = normKey, memberId = normKey)
        val updated = listOf(normalizedMember) +
            _localSiteMembers.value.filterNot { existing ->
                val itRaw = existing.memberId.ifBlank { existing.id }
                val itNorm = SiteMemberDocument.canonicalMemberId(itRaw, existing.email)
                val existingEmail = existing.email.trim().lowercase()
                val sameRealEmail = hasRealEmail && existingEmail == cleanMemberEmail
                itNorm == normKey ||
                    itRaw == rawKey ||
                    sameRealEmail ||
                    (prevNormKey != null && (itNorm == prevNormKey || itRaw == previousKey))
            }
        persistMembersLocally(updated)
    }

    private fun upsertLocalTask(task: TaskDocument) {
        val stampedTask = task.withUpdatedRevision()
        val updated = listOf(stampedTask) + _localTasks.value.filterNot { it.id == stampedTask.id }
        persistTasksLocally(updated)
    }

    private fun upsertLocalTasks(tasks: List<TaskDocument>) {
        if (tasks.isEmpty()) return
        val stamped = tasks.map { it.withUpdatedRevision() }
        val incomingIds = stamped.map { it.id }.toSet()
        val updated = stamped + _localTasks.value.filterNot { it.id in incomingIds }
        persistTasksLocally(updated)
    }

    private fun findTaskById(taskId: String): TaskDocument? {
        val fromLocal = _localTasks.value.firstOrNull { it.id == taskId }
        val fromState = (tasksState.value as? UiState.Success)?.data?.firstOrNull { it.id == taskId }
        return when {
            fromLocal != null && fromState != null -> mergeTaskRevisions(fromState, fromLocal)
            fromLocal != null -> fromLocal
            else -> fromState
        }
    }

    fun updateMyPendingRequestDetails(
        position: String,
        group: WorkGroup,
        siteName: String = _siteName.value
    ) {
        val current = _currentMemberRecord.value ?: return
        val cleanSite = siteName.trim().ifBlank { _siteName.value }
        val canonicalId = SiteMemberDocument.canonicalMemberId(current.memberId.ifBlank { current.id }, current.email)
        val draftUpdated = current.copy(
            id = canonicalId,
            memberId = canonicalId,
            position = position.ifBlank { "Специалист" },
            groupId = group.id,
            groupName = group.name,
            siteName = cleanSite
        )
        val updated = draftUpdated.copy(
            approvedByName = draftUpdated.encodeApprovedByForFirestore(
                approverName = "Заявка",
                explicitSiteName = cleanSite,
                isAdminRole = false
            )
        )
        _currentMemberRecord.value = updated
        upsertLocalMember(updated, previousKey = current.memberId.ifBlank { current.id })
        appContext?.let { ctx ->
            saveCorporateSession(
                ctx,
                CorporateLoginSession(
                    userId = canonicalId,
                    email = updated.email,
                    fullName = updated.fullName,
                    isHeadActivated = false,
                    requestedSubdivision = group.name,
                    requestedSiteName = cleanSite,
                    requestedPosition = updated.position
                )
            )
        }
        viewModelScope.launch {
            if (isCloudAuthenticated) {
                repository.registerOrResolveSiteMember(
                    rawMemberId = updated.memberId,
                    email = updated.email,
                    fullName = updated.fullName,
                    position = updated.position,
                    requestedGroup = group,
                    siteName = cleanSite,
                    forceHeadActivation = false,
                    forceUpdatePendingDetails = true
                )
            }
            _bannerMessage.value = "Данные заявки обновлены (подразделение: ${group.name}, участок: $cleanSite)"
        }
    }

    fun refreshMyRoleAssignmentStatus() {
        val current = _currentMemberRecord.value ?: return
        val currentNorm = SiteMemberDocument.canonicalMemberId(current.memberId.ifBlank { current.id }, current.email)

        // Reload local store in case role was assigned on this device
        appContext?.let { ctx ->
            val freshLocal = LocalWorkspaceStore.loadMembers(ctx).filterNot {
                CorporateSeedData.isLegacyFakeSeedMemberId(it.memberId.ifBlank { it.id })
            }
            if (freshLocal.isNotEmpty()) {
                _localSiteMembers.value = freshLocal
            }
        }

        viewModelScope.launch {
            val remoteFetched = if (isCloudAuthenticated) {
                val existing = repository.fetchSiteMemberByIdOrEmail(currentNorm, current.email)
                if (existing != null) {
                    existing
                } else {
                    val grp = CorporateSeedData.workGroups.firstOrNull {
                        it.name.equals(current.groupName, ignoreCase = true)
                    }?.copy(name = current.groupName)
                        ?: CorporateSeedData.workGroups.first().copy(id = current.groupId, name = current.groupName)
                    repository.registerOrResolveSiteMember(
                        rawMemberId = currentNorm,
                        email = current.email,
                        fullName = current.fullName,
                        position = current.position,
                        requestedGroup = grp,
                        siteName = current.effectiveSiteName.ifBlank { _siteName.value },
                        forceHeadActivation = false,
                        forceUpdatePendingDetails = true
                    ).getOrNull()
                }
            } else {
                null
            }
            val latestFromList = siteMembersState.value.firstOrNull {
                SiteMemberDocument.canonicalMemberId(it.memberId.ifBlank { it.id }, it.email) == currentNorm ||
                    (current.email.isNotBlank() && it.email.equals(current.email, ignoreCase = true))
            }
            val resolved = when {
                remoteFetched != null && !remoteFetched.isPendingRole -> remoteFetched.copy(id = currentNorm, memberId = currentNorm)
                latestFromList != null && !latestFromList.isPendingRole -> latestFromList
                remoteFetched != null -> remoteFetched.copy(id = currentNorm, memberId = currentNorm)
                else -> latestFromList
            }
            if (resolved != null) {
                _currentMemberRecord.value = resolved
                upsertLocalMember(resolved)
                if (!resolved.isPendingRole) {
                    _bannerMessage.value = "Назначена роль: ${resolved.parsedRoleOrNull?.titleRu}"
                } else {
                    _bannerMessage.value = if (isCloudAuthenticated) {
                        "Заявка отправлена в облако и ожидает подтверждения администратором"
                    } else {
                        "Подключите Google-синхронизацию для отправки заявки администратору"
                    }
                }
            } else {
                _bannerMessage.value = "Заявка ожидает подтверждения администратором"
            }
        }
    }

    fun refreshSiteMembersQueue(showBanner: Boolean = false) {
        appContext?.let { ctx ->
            val freshLocal = LocalWorkspaceStore.loadMembers(ctx).filterNot {
                CorporateSeedData.isLegacyFakeSeedMemberId(it.memberId.ifBlank { it.id })
            }
            _localSiteMembers.value = freshLocal
            _deletedMemberIds.value = LocalWorkspaceStore.loadDeletedMemberIds(ctx)
        }
        viewModelScope.launch {
            if (isCloudAuthenticated) {
                val remoteMembers = repository.fetchAllSiteMembersOnce()
                remoteMembers.firstOrNull { it.isWorkspaceConfig }?.let { configDoc ->
                    applyWorkspaceConfigDocument(configDoc)
                }
                remoteMembers.forEach { remote ->
                    if (remote.isWorkspaceConfig) return@forEach
                    val canonicalId = SiteMemberDocument.canonicalMemberId(remote.memberId.ifBlank { remote.id }, remote.email)
                    val normalizedRemote = remote.copy(id = canonicalId, memberId = canonicalId)
                    if (getActiveOptimisticMember(canonicalId, normalizedRemote) != null) return@forEach
                    val existingLocal = _localSiteMembers.value.firstOrNull {
                        SiteMemberDocument.canonicalMemberId(it.memberId.ifBlank { it.id }, it.email) == canonicalId
                    }
                    if (existingLocal == null || remote.isPendingRole || !isSameMemberSyncState(existingLocal, normalizedRemote)) {
                        upsertLocalMember(normalizedRemote)
                    }
                }
            }
            if (showBanner) {
                val pendingCount = siteMembersState.value.count { it.isPendingRole && !it.isRejected }
                _bannerMessage.value = if (pendingCount > 0) {
                    "Список обновлён: ожидают назначения роли — $pendingCount чел."
                } else {
                    "Список персонала обновлён (новых заявок нет)"
                }
            }
        }
    }

    fun assignRoleToMember(
        targetMember: SiteMemberDocument,
        assignedRole: CorporateRole,
        assignedGroup: WorkGroup,
        customPosition: String? = null
    ) {
        val actor = activeEmployee.value
        val originalRawKey = targetMember.memberId.ifBlank { targetMember.id }
        val key = SiteMemberDocument.canonicalMemberId(originalRawKey, targetMember.email)
            .ifBlank { "usr_${System.currentTimeMillis()}" }
        val newPosition = customPosition?.takeIf { it.isNotBlank() }
            ?: targetMember.position.ifBlank { assignedRole.titleRu }
        val preservedGroup = assignedGroup.copy(
            id = assignedGroup.id.ifBlank { targetMember.groupId },
            name = assignedGroup.name.ifBlank { targetMember.groupName }
        )

        val draftApproved = targetMember.copy(
            id = key,
            memberId = key,
            role = assignedRole.code,
            approvalStatus = MemberApprovalStatus.APPROVED.code,
            groupId = preservedGroup.id,
            groupName = preservedGroup.name,
            position = newPosition
        )
        val approvedMember = draftApproved.copy(
            approvedByName = draftApproved.encodeApprovedByForFirestore(
                approverName = actor.fullName,
                isAdminRole = assignedRole == CorporateRole.ADMIN
            )
        )

        // Фиксируем оптимистичную запись на 10 сек., чтобы старый снимок из Firestore не перезаписал новую роль
        optimisticMemberWrites[key] = approvedMember to (System.currentTimeMillis() + 10_000L)
        upsertLocalMember(approvedMember, previousKey = originalRawKey)
        val currentRecKey = _currentMemberRecord.value?.let {
            SiteMemberDocument.canonicalMemberId(it.memberId.ifBlank { it.id }, it.email)
        }
        if (currentRecKey == key || key == normalizedCurrentUserId) {
            _currentMemberRecord.value = approvedMember
        }
        appendLocalAudit(
            actor = actor,
            actionType = "ASSIGN_USER_ROLE",
            targetType = "USER",
            targetId = key,
            details = "Назначена роль «${assignedRole.titleRu}» пользователю ${approvedMember.fullName}"
        )
        _bannerMessage.value = "Пользователь ${approvedMember.fullName} утверждён (${assignedRole.titleRu})"

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                repository.assignRoleToSiteMember(
                    actor = actor,
                    targetMember = approvedMember,
                    assignedRole = assignedRole,
                    assignedGroup = preservedGroup,
                    customPosition = newPosition
                )
            }
        }
    }

    fun rejectMemberAccess(targetMember: SiteMemberDocument) {
        val actor = activeEmployee.value
        val key = targetMember.memberId.ifBlank { targetMember.id }
        deleteSiteMember(targetMember)
        appendLocalAudit(
            actor = actor,
            actionType = "REJECT_USER_ACCESS",
            targetType = "USER",
            targetId = key,
            details = "Отклонена заявка ${targetMember.fullName}"
        )
        _bannerMessage.value = "Заявка ${targetMember.fullName} отклонена"
    }

    fun deleteSiteMember(targetMember: SiteMemberDocument) {
        val rawKey = targetMember.memberId.ifBlank { targetMember.id }
        val normKey = SiteMemberDocument.canonicalMemberId(rawKey, targetMember.email)
        _deletedMemberIds.value = _deletedMemberIds.value + setOf(rawKey, normKey)
        appContext?.let {
            LocalWorkspaceStore.addDeletedMemberId(it, rawKey)
            LocalWorkspaceStore.addDeletedMemberId(it, normKey)
        }
        val remaining = _localSiteMembers.value.filterNot {
            val itRaw = it.memberId.ifBlank { it.id }
            val itNorm = SiteMemberDocument.canonicalMemberId(itRaw, it.email)
            itRaw == rawKey || itNorm == normKey
        }
        persistMembersLocally(remaining)
        viewModelScope.launch {
            if (isCloudAuthenticated) {
                repository.deleteSiteMember(activeEmployee.value, normKey)
            }
            _bannerMessage.value = "Запись пользователя ${targetMember.fullName} удалена"
        }
    }

    fun preRegisterEmployeeByEmail(
        email: String,
        fullName: String,
        position: String,
        assignedRole: CorporateRole,
        assignedGroup: WorkGroup,
        personnelNumber: String = "",
        siteName: String = "",
        phone: String = ""
    ) {
        if (fullName.isBlank()) {
            _bannerMessage.value = "Укажите ФИО сотрудника"
            return
        }
        val actor = activeEmployee.value
        val normalizedEmail = email.trim().lowercase().ifBlank {
            "emp_${System.currentTimeMillis()}@site1.ru"
        }
        val fallbackId = "emp_${normalizedEmail.replace(Regex("[^a-zA-Z0-9]"), "_").take(40)}"
        val safeId = SiteMemberDocument.canonicalMemberId(fallbackId, normalizedEmail)
        val resolvedPosition = position.ifBlank { assignedRole.titleRu }
        val resolvedSite = siteName.trim().ifBlank { _siteName.value }

        val baseCreated = SiteMemberDocument(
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
            siteName = resolvedSite,
            phone = phone.trim()
        )
        val created = baseCreated.copy(
            approvedByName = baseCreated.encodeApprovedByForFirestore(
                approverName = actor.fullName,
                explicitPersonnelNumber = personnelNumber.trim(),
                explicitSiteName = resolvedSite,
                explicitPhone = phone.trim(),
                isAdminRole = assignedRole == CorporateRole.ADMIN
            )
        )
        // Если сотрудник с таким safeId был ранее удалён, снимаем пометку удаления
        _deletedMemberIds.value = _deletedMemberIds.value - setOf(safeId, fallbackId)
        upsertLocalMember(created, previousKey = fallbackId)
        appendLocalAudit(
            actor = actor,
            actionType = "PRE_REGISTER_USER",
            targetType = "USER",
            targetId = created.memberId,
            details = "Добавлен сотрудник ${created.fullName} (таб. № ${personnelNumber.ifBlank { "—" }}, участок: $resolvedSite) — ${assignedRole.titleRu}"
        )
        _bannerMessage.value = "Сотрудник ${created.fullName} добавлен (${assignedRole.titleRu})"

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                repository.preRegisterSiteMemberByEmail(
                    actor = actor,
                    email = normalizedEmail,
                    fullName = fullName.trim(),
                    position = resolvedPosition,
                    assignedRole = assignedRole,
                    assignedGroup = assignedGroup,
                    personnelNumber = personnelNumber.trim(),
                    siteName = resolvedSite,
                    phone = phone.trim()
                )
            }
        }
    }

    fun updateEmployeeDetails(
        targetMember: SiteMemberDocument,
        fullName: String,
        position: String,
        personnelNumber: String,
        siteName: String,
        groupName: String,
        phone: String,
        email: String,
        role: CorporateRole
    ) {
        val cleanName = fullName.trim().ifBlank { targetMember.fullName.ifBlank { "Сотрудник участка" } }
        val actor = activeEmployee.value
        val originalRawKey = targetMember.memberId.ifBlank { targetMember.id }
        val prelimCleanEmail = email.trim().ifBlank { targetMember.email }
        val key = SiteMemberDocument.canonicalMemberId(originalRawKey, prelimCleanEmail)
            .ifBlank { "emp_${System.currentTimeMillis()}" }
        val resolvedPosition = position.trim().ifBlank { role.titleRu }
        val resolvedSite = siteName.trim().ifBlank { _siteName.value }
        val resolvedGroupName = groupName.trim().ifBlank {
            targetMember.groupName.ifBlank { "Основное подразделение" }
        }
        val matchedGroup = CorporateSeedData.workGroups.firstOrNull {
            it.name.equals(resolvedGroupName, ignoreCase = true) || it.id == targetMember.groupId
        }
        val resolvedGroupId = matchedGroup?.id ?: targetMember.groupId.ifBlank { "grp_monolith" }
        val cleanTab = personnelNumber.trim()
        val cleanPhone = phone.trim()
        val cleanEmail = prelimCleanEmail.ifBlank { "$key@site1.ru" }

        val draftUpdated = targetMember.copy(
            id = key,
            memberId = key,
            fullName = cleanName,
            position = resolvedPosition,
            role = role.code,
            approvalStatus = MemberApprovalStatus.APPROVED.code,
            groupId = resolvedGroupId,
            groupName = resolvedGroupName,
            email = cleanEmail,
            personnelNumber = cleanTab,
            siteName = resolvedSite,
            phone = cleanPhone
        )
        val encodedMeta = draftUpdated.encodeApprovedByForFirestore(
            approverName = actor.fullName,
            explicitPersonnelNumber = cleanTab,
            explicitSiteName = resolvedSite,
            explicitPhone = cleanPhone,
            isAdminRole = (role == CorporateRole.ADMIN)
        )
        val updatedMember = draftUpdated.copy(approvedByName = encodedMeta)

        // Мгновенно сохраняем локально и защищаем от отката кэша Firestore на 10 сек.
        optimisticMemberWrites[key] = updatedMember to (System.currentTimeMillis() + 10_000L)
        upsertLocalMember(updatedMember, previousKey = originalRawKey)

        // Проверяем, является ли редактируемый сотрудник текущим пользователем
        val currentRecNorm = _currentMemberRecord.value?.let { normalizeMemberKey(it.memberId.ifBlank { it.id }) }
        val isEditingCurrentUser = key == normalizedCurrentUserId ||
            originalRawKey == currentUserId ||
            currentRecNorm == key ||
            (currentUserEmail.isNotBlank() && targetMember.email.equals(currentUserEmail, ignoreCase = true))

        if (isEditingCurrentUser) {
            _currentMemberRecord.value = updatedMember
            appContext?.let { ctx ->
                saveCorporateSession(
                    ctx,
                    CorporateLoginSession(
                        userId = currentUserId,
                        email = cleanEmail,
                        fullName = cleanName,
                        isHeadActivated = role.isAdminOrHead || SiteMemberDocument.isRootAdminEmail(currentUserEmail),
                        requestedSubdivision = resolvedGroupName,
                        requestedSiteName = resolvedSite,
                        requestedPosition = resolvedPosition
                    )
                )
            }
        }

        // Обновляем ФИО, ID и подразделение во всех задачах этого сотрудника (включая мульти-исполнителей и облачные задачи)
        val oldEmployeeMatcher = targetMember.toCorporateEmployee(defaultSiteName = _siteName.value)
        val allKnownTasksMap = LinkedHashMap<String, TaskDocument>()
        (tasksState.value as? UiState.Success)?.data.orEmpty().forEach { t ->
            if (t.id.isNotBlank()) allKnownTasksMap[t.id] = t
        }
        _localTasks.value.forEach { t ->
            if (t.id.isNotBlank()) allKnownTasksMap[t.id] = t
        }
        val changedTasksForCloud = mutableListOf<TaskDocument>()
        allKnownTasksMap.values.forEach { task ->
            val updatedTask = task.withReplacedEmployeeDetails(
                oldEmployee = oldEmployeeMatcher,
                newMemberKey = key,
                newFullName = cleanName,
                newGroupId = resolvedGroupId,
                newGroupName = resolvedGroupName
            )
            if (updatedTask != null && updatedTask != task) {
                allKnownTasksMap[task.id] = updatedTask
                markTaskPendingCloudSync(updatedTask.id)
                changedTasksForCloud.add(updatedTask)
            }
        }
        if (changedTasksForCloud.isNotEmpty()) {
            val localIdSet = _localTasks.value.map { it.id }.toMutableSet()
            changedTasksForCloud.forEach { localIdSet.add(it.id) }
            val nextLocalList = allKnownTasksMap.values.filter { it.id in localIdSet }
            persistTasksLocally(nextLocalList)
        }

        appendLocalAudit(
            actor = actor,
            actionType = "UPDATE_EMPLOYEE",
            targetType = "USER",
            targetId = key,
            details = "Изменены данные сотрудника: $cleanName, должн.: $resolvedPosition, таб. №: ${cleanTab.ifBlank { "—" }}, участок: $resolvedSite"
        )
        _bannerMessage.value = "Карточка сотрудника «$cleanName» обновлена"

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                repository.updateSiteMemberDetails(actor, updatedMember)
                changedTasksForCloud.forEach { updatedTask ->
                    val res = repository.updateTaskAssigneesInFirestore(
                        task = updatedTask,
                        assigneeId = updatedTask.assigneeId,
                        assigneeName = updatedTask.assigneeName,
                        groupId = updatedTask.groupId,
                        groupName = updatedTask.groupName,
                        tags = updatedTask.tags,
                        historyItems = updatedTask.historyItems
                    )
                    if (res.isSuccess) {
                        clearTaskPendingCloudSync(updatedTask.id)
                    }
                }
            }
        }
    }

    fun updateOrganizationAndSite(newOrgName: String, newSiteName: String) {
        updateAdminSettings(
            newOrgName = newOrgName,
            newSiteName = newSiteName,
            newSubdivisions = _subdivisionsList.value,
            newSites = _sitesList.value
        )
    }

    fun updateAdminSettings(
        newOrgName: String,
        newSiteName: String,
        newSubdivisions: List<String>,
        newSites: List<String>
    ) {
        val cleanOrg = newOrgName.trim().ifBlank { CorporateSeedData.DEFAULT_ORG_NAME }
        val cleanSite = newSiteName.trim().ifBlank { CorporateSeedData.DEFAULT_SITE_NAME }
        val cleanSubdivisions = newSubdivisions
            .map { it.trim() }
            .filter { it.isNotBlank() && it !in LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
            .distinct()
        val cleanSites = (newSites.map { it.trim() }.filter { it.isNotBlank() && it !in LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS } + cleanSite).distinct()
            .ifEmpty { LocalWorkspaceStore.DEFAULT_SITES }

        _organizationName.value = cleanOrg
        _siteName.value = cleanSite
        _subdivisionsList.value = cleanSubdivisions
        _sitesList.value = cleanSites

        appContext?.let { ctx ->
            LocalWorkspaceStore.saveOrganizationAndSite(ctx, cleanOrg, cleanSite)
            LocalWorkspaceStore.saveSubdivisions(ctx, cleanSubdivisions)
            LocalWorkspaceStore.saveSites(ctx, cleanSites)
        }

        val newHeader = ReportDocumentGenerator.formatOrgHeader(
            organizationName = cleanOrg,
            subdivisionName = activeEmployee.value.groupName,
            siteName = cleanSite
        )
        _localTemplates.value = _localTemplates.value.map { it.copy(orgHeader = newHeader) }

        _currentMemberRecord.value?.let { cur ->
            val updatedCur = cur.copy(
                siteName = cleanSite,
                approvedByName = cur.encodeApprovedByForFirestore(
                    explicitSiteName = cleanSite,
                    isAdminRole = cur.role.equals(CorporateRole.ADMIN.code, ignoreCase = true)
                )
            )
            _currentMemberRecord.value = updatedCur
            upsertLocalMember(updatedCur)
        }

        appendLocalAudit(
            actor = activeEmployee.value,
            actionType = "UPDATE_ORG_SETTINGS",
            targetType = "SITE",
            targetId = "site_1",
            details = "Обновлены настройки администратора: организация «$cleanOrg», участок «$cleanSite», подразделений: ${cleanSubdivisions.size}, участков: ${cleanSites.size}"
        )
        _bannerMessage.value = "Настройки сохранены: $cleanOrg • $cleanSite"

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                repository.updateOrganizationAndSiteProfile(
                    orgName = cleanOrg,
                    siteName = cleanSite,
                    subdivisions = cleanSubdivisions,
                    sites = cleanSites
                )
            }
        }
    }

    fun selectFilter(tab: TaskFilterTab) {
        _selectedFilter.value = tab
    }

    fun selectCalendarDate(epochDay: Long) {
        _selectedCalendarEpochDay.value = epochDay
        _selectedFilter.value = TaskFilterTab.CALENDAR_DATE
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun closeReportPreview() {
        _activeReportPreview.value = null
    }

    fun toggleAutoSchedulePlan(enabled: Boolean) {
        _autoSchedulePlanEvening.value = enabled
        _bannerMessage.value = if (enabled) {
            "Автогенерация плана на завтра (19:00) включена"
        } else {
            "Автогенерация плана отключена"
        }
    }

    fun toggleAutoScheduleReport(enabled: Boolean) {
        _autoScheduleReportNight.value = enabled
        val dateStr = ReportDocumentGenerator.formatEpochDay(_currentEpochDay.value)
        _bannerMessage.value = if (enabled) {
            "Автогенерация отчета за текущий день ($dateStr) в 21:00 включена"
        } else {
            "Автогенерация отчета за текущий день отключена"
        }
    }

    fun switchPersona(personaId: String) {
        val target = availableEmployees.value.firstOrNull { it.id == personaId } ?: return
        _bannerMessage.value = "Профиль: ${target.fullName} (${target.role.titleRu})"
    }

    private fun resolveOrCreateEmployees(
        selectedIds: List<String>,
        customNamesRaw: String
    ): List<CorporateEmployee> {
        val actor = activeEmployee.value
        val result = LinkedHashMap<String, CorporateEmployee>()

        selectedIds.map { it.trim() }.filter { it.isNotBlank() }.forEach { targetId ->
            val found = availableEmployees.value.firstOrNull {
                it.id == targetId || normalizeMemberKey(it.id) == normalizeMemberKey(targetId)
            }
            if (found != null) {
                result[normalizeMemberKey(found.id)] = found
            }
        }

        val customNames = customNamesRaw.split(",", ";")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        customNames.forEach { customFio ->
            val existingByName = availableEmployees.value.firstOrNull {
                it.fullName.equals(customFio, ignoreCase = true) ||
                    it.shortName.equals(customFio, ignoreCase = true)
            }
            if (existingByName != null) {
                result[normalizeMemberKey(existingByName.id)] = existingByName
            } else {
                val newEmpId = "emp_${UUID.randomUUID().toString().replace("-", "").take(10)}"
                val newMember = SiteMemberDocument(
                    id = newEmpId,
                    memberId = newEmpId,
                    email = "$newEmpId@site1.ru",
                    fullName = customFio,
                    position = "Исполнитель",
                    role = CorporateRole.WORKER.code,
                    approvalStatus = MemberApprovalStatus.APPROVED.code,
                    groupId = CorporateSeedData.workGroups.first().id,
                    groupName = CorporateSeedData.workGroups.first().name,
                    approvedByName = actor.fullName,
                    siteName = _siteName.value
                )
                upsertLocalMember(newMember)
                val createdEmp = newMember.toCorporateEmployee(defaultSiteName = _siteName.value)
                result[normalizeMemberKey(createdEmp.id)] = createdEmp
            }
        }

        return result.values.toList()
    }

    fun createNewTask(draft: TaskDraft) {
        val actor = activeEmployee.value
        val isBoardPlacement = draft.placeOnTaskBoard
        val boardSubdivision = draft.targetBoardSubdivision.trim()
            .ifBlank { actor.groupName.trim().ifBlank { "УЭСАиТМ" } }

        val resolvedAssignees = if (isBoardPlacement || !actor.role.canAssignToOtherEmployees()) {
            // Рабочий может назначать задания только самому себе (или отправлять на Доску заданий участка)
            listOf(actor)
        } else {
            val candidateIds = (draft.assigneeIds + listOfNotNull(draft.assigneeId.takeIf { it.isNotBlank() })).distinct()
            resolveOrCreateEmployees(
                selectedIds = candidateIds,
                customNamesRaw = draft.customAssigneeName
            ).ifEmpty { listOf(actor) }
        }

        val assignee = resolvedAssignees.first()
        val allAssigneeIds = resolvedAssignees.map { it.id }
        val allAssigneeFullNames = resolvedAssignees.map { it.fullName }
        val allAssigneeShortNames = if (isBoardPlacement) {
            "Доска заданий ($boardSubdivision)"
        } else {
            resolvedAssignees.joinToString(", ") { it.shortName }
        }

        val occurrenceDays = draft.recurrenceRule.generateOccurrenceEpochDays(draft.dueDateEpochDay)
        val firstDay = occurrenceDays.first()
        val seriesId = if (occurrenceDays.size > 1) {
            "ser_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        } else {
            null
        }

        val cleanTitle = draft.title.trim().ifBlank {
            draft.description.lines().firstOrNull { it.isNotBlank() }?.trim()
                ?: "Задание — $allAssigneeShortNames (${ReportDocumentGenerator.formatEpochDay(firstDay)})"
        }

        val safeTargetVol = draft.targetVolume.coerceAtLeast(0.0)
        val safeUnit = draft.volumeUnit.trim().ifBlank { "шт" }

        val rawSubtaskLines = draft.subtasks
            .map { it.trim() }
            .filter { it.isNotBlank() }

        // Не создаём фиктивный пункт из наименования задачи (sub_vol_main), в чек-лист входят только реальные пункты
        val decodedInitialSubtasks: List<SubtaskItem> = if (rawSubtaskLines.isEmpty()) {
            emptyList()
        } else {
            val perItemDefaultVol = if (safeTargetVol > 0.0 && rawSubtaskLines.size == 1) {
                safeTargetVol
            } else {
                1.0
            }
            rawSubtaskLines.mapIndexed { idx, s ->
                SubtaskItem.parseFromRawLine(
                    rawLine = s,
                    index = idx + 1,
                    defaultTargetVolume = if (idx == 0 && safeTargetVol > 0.0 && !s.contains("|")) safeTargetVol else perItemDefaultVol,
                    defaultUnit = safeUnit
                ).copy(isDone = false, completedVolume = 0.0)
            }.filterNot { it.id == "sub_vol_main" }
        }

        val encodedSubtasks = decodedInitialSubtasks.map { it.encode() }
        val sumSubTargetVol = decodedInitialSubtasks.sumOf { it.effectiveTargetVolume }
        val resolvedTaskTargetVol = when {
            sumSubTargetVol > 0.0 -> sumSubTargetVol
            safeTargetVol > 0.0 -> safeTargetVol
            else -> 0.0
        }
        val resolvedTaskUnit = if (draft.volumeUnit.isNotBlank()) {
            draft.volumeUnit.trim()
        } else {
            decodedInitialSubtasks.firstOrNull()?.effectiveUnit ?: "шт"
        }

        val createdTimeStr = nowText()
        val resolvedGeo = CorporateSeedData.sanitizeSiteOrLocation(
            raw = draft.geoLocation,
            fallbackSite = if (isBoardPlacement) actor.siteName.ifBlank { _siteName.value } else assignee.siteName.ifBlank { actor.siteName.ifBlank { _siteName.value } },
            fallbackSubdivision = if (isBoardPlacement) boardSubdivision else assignee.groupName.ifBlank { actor.groupName }
        )
        val boardTags = if (isBoardPlacement) {
            (listOf(TaskDocument.buildBoardTag(boardSubdivision)) + draft.tags).distinct()
        } else {
            draft.tags
        }
        val createdTasks = occurrenceDays.mapIndexed { idx, occEpochDay ->
            val taskId = "task_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val historyNote = when {
                isBoardPlacement -> "Задание отправлено на Доску заданий участка ($boardSubdivision)"
                seriesId != null -> "Задача создана (${draft.recurrenceRule.titleRu}, день ${idx + 1} из ${occurrenceDays.size}, исп.: $allAssigneeShortNames)"
                else -> "Задача создана (исп.: $allAssigneeShortNames, пунктов: ${decodedInitialSubtasks.size}, план: ${SubtaskItem.formatVolumeNumber(resolvedTaskTargetVol)} $resolvedTaskUnit)"
            }
            val baseDoc = TaskDocument(
                id = taskId,
                userId = effectiveUserId,
                title = cleanTitle,
                description = draft.description.trim(),
                creatorId = actor.id,
                creatorName = actor.fullName,
                assigneeId = if (isBoardPlacement) TaskDocument.UNASSIGNED_BOARD_ASSIGNEE_ID else assignee.id,
                assigneeName = if (isBoardPlacement) "Свободно на доске ($boardSubdivision)" else allAssigneeFullNames.joinToString(", ").take(120),
                groupId = if (isBoardPlacement) actor.groupId else assignee.groupId,
                groupName = if (isBoardPlacement) boardSubdivision else CorporateSeedData.sanitizeSubdivisionName(assignee.groupName, actor.groupName),
                siteId = if (isBoardPlacement) actor.siteId else assignee.siteId,
                priority = draft.priority.code,
                status = TaskStatus.NEW.code,
                dueDateEpochDay = occEpochDay,
                originalDueDateEpochDay = occEpochDay,
                deadlineTime = draft.deadlineTime.ifBlank { "18:00" },
                carryoverCount = 0L,
                requiresPhotoReport = draft.requiresPhotoReport,
                minPhotoCount = if (draft.requiresPhotoReport) draft.minPhotoCount.coerceAtLeast(1).toLong() else 0L,
                requiresApproval = draft.requiresApproval,
                recurrenceRule = draft.recurrenceRule.code,
                targetVolume = resolvedTaskTargetVol,
                completedVolume = 0.0,
                volumeUnit = resolvedTaskUnit,
                tags = boardTags,
                subtaskItems = encodedSubtasks,
                photoItems = draft.photoItems,
                commentItems = emptyList(),
                historyItems = listOf(
                    StatusHistoryEntry(
                        createdTimeStr,
                        actor.shortName,
                        TaskStatus.NEW.code,
                        historyNote
                    ).encode()
                ),
                geoLocation = resolvedGeo
            ).withUpdatedVolume(resolvedTaskTargetVol, 0.0, resolvedTaskUnit)

            val assignedDoc = if (isBoardPlacement) {
                baseDoc
            } else {
                baseDoc.withUpdatedAssignees(allAssigneeIds, allAssigneeFullNames)
            }
            assignedDoc
                .let { if (seriesId != null) it.withRecurrenceSeries(seriesId, draft.recurrenceRule) else it }
                .withUpdatedRevision()
        }

        val firstTask = createdTasks.first()

        // Сохраняем запланированные экземпляры и отправляем системное оповещение о назначении задачи
        markTaskEventKeysSeen(createdTasks.map { taskEventKeyNew(it.id) })
        createdTasks.forEach { markTaskPendingCloudSync(it.id) }
        upsertLocalTasks(createdTasks)
        postSystemNotificationForTaskEvent(
            TaskNotificationEvent(
                eventKey = "local_assign_${firstTask.id}",
                taskId = firstTask.id,
                type = TaskNotificationType.TASK_ASSIGNED,
                title = if (isBoardPlacement) "Новое задание на Доске ($boardSubdivision)" else "Назначена задача",
                body = "«$cleanTitle» • ${if (isBoardPlacement) "Участок: $boardSubdivision" else "Исполнитель: $allAssigneeShortNames"} • Срок: ${ReportDocumentGenerator.formatEpochDay(firstDay)} до ${firstTask.deadlineTime}"
            )
        )
        _searchQuery.value = ""
        _selectedCalendarEpochDay.value = firstDay

        // Автоматически переключаем вкладку фильтра так, чтобы созданная задача сразу была видна в списке
        if (!isBoardPlacement) {
            when {
                _selectedFilter.value == TaskFilterTab.CALENDAR_DATE -> {
                    _selectedCalendarEpochDay.value = firstDay
                }
                firstDay == _currentEpochDay.value && _selectedFilter.value == TaskFilterTab.TODAY -> {
                    // остаёмся на «Сегодня»
                }
                firstDay == _currentEpochDay.value + 1L && _selectedFilter.value == TaskFilterTab.TOMORROW -> {
                    // остаёмся на «Завтра»
                }
                firstDay == _currentEpochDay.value -> {
                    if (_selectedFilter.value != TaskFilterTab.ALL) {
                        _selectedFilter.value = TaskFilterTab.TODAY
                    }
                }
                firstDay == _currentEpochDay.value + 1L -> {
                    if (_selectedFilter.value != TaskFilterTab.ALL) {
                        _selectedFilter.value = TaskFilterTab.TOMORROW
                    }
                }
                else -> {
                    _selectedFilter.value = TaskFilterTab.CALENDAR_DATE
                }
            }
        }

        _bannerMessage.value = when {
            isBoardPlacement -> {
                "Задание «$cleanTitle» отправлено на Доску заданий участка ($boardSubdivision)"
            }
            createdTasks.size > 1 -> {
                val rangeStr = "${ReportDocumentGenerator.formatEpochDay(firstDay)} – ${ReportDocumentGenerator.formatEpochDay(occurrenceDays.last())}"
                if (isCloudAuthenticated) {
                    "Создано ${createdTasks.size} задач (${draft.recurrenceRule.titleRu}: $rangeStr)"
                } else {
                    "Создано ${createdTasks.size} задач в календаре ($rangeStr) — подключите Google для синхронизации"
                }
            }
            isCloudAuthenticated -> {
                "Задача «$cleanTitle» назначена (${ReportDocumentGenerator.formatEpochDay(firstDay)}, исп.: $allAssigneeShortNames)"
            }
            else -> {
                "Задача «$cleanTitle» сохранена на устройстве — подключите Google для отправки команде"
            }
        }

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                if (createdTasks.size == 1) {
                    val createRes = repository.createTask(
                        actor = actor,
                        draft = draft.copy(
                            title = cleanTitle,
                            dueDateEpochDay = firstDay,
                            assigneeId = firstTask.assigneeId,
                            assigneeIds = if (isBoardPlacement) emptyList() else allAssigneeIds,
                            targetVolume = resolvedTaskTargetVol,
                            volumeUnit = resolvedTaskUnit,
                            subtasks = encodedSubtasks,
                            tags = firstTask.tags,
                            placeOnTaskBoard = isBoardPlacement,
                            targetBoardSubdivision = boardSubdivision,
                            photoItems = firstTask.photoItems
                        ),
                        resolvedAssignee = assignee,
                        customTaskId = firstTask.id,
                        resolvedAssignees = resolvedAssignees
                    )
                    if (createRes.isSuccess) {
                        clearTaskPendingCloudSync(firstTask.id)
                    } else {
                        val err = createRes.exceptionOrNull()?.localizedMessage ?: "проверьте соединение"
                        _bannerMessage.value = "Задача сохранена на устройстве; повтор отправки в облако... ($err)"
                    }
                } else {
                    val batchRes = repository.createTasksBatch(actor, createdTasks)
                    if (batchRes.isSuccess) {
                        createdTasks.forEach { clearTaskPendingCloudSync(it.id) }
                    } else {
                        val err = batchRes.exceptionOrNull()?.localizedMessage ?: "проверьте соединение"
                        _bannerMessage.value = "Серия задач сохранена на устройстве; повтор отправки в облако... ($err)"
                    }
                }
            }
        }
    }

    fun updateTaskDetails(originalTask: TaskDocument, draft: TaskDraft) {
        val currentTask = findTaskById(originalTask.id) ?: originalTask
        val actor = activeEmployee.value
        if (!currentTask.canBeEditedBy(actor)) {
            _bannerMessage.value = "Редактировать задачу может только её создатель или администратор"
            return
        }

        val resolvedAssignees = if (!actor.role.canAssignToOtherEmployees()) {
            listOf(actor)
        } else {
            val candidateIds = (draft.assigneeIds + listOfNotNull(draft.assigneeId.takeIf { it.isNotBlank() })).distinct()
            resolveOrCreateEmployees(
                selectedIds = candidateIds,
                customNamesRaw = draft.customAssigneeName
            ).ifEmpty { listOf(actor) }
        }

        val assignee = resolvedAssignees.first()
        val allAssigneeIds = resolvedAssignees.map { it.id }
        val allAssigneeFullNames = resolvedAssignees.map { it.fullName }
        val allAssigneeShortNames = resolvedAssignees.joinToString(", ") { it.shortName }

        val cleanTitle = draft.title.trim().ifBlank {
            draft.description.lines().firstOrNull { it.isNotBlank() }?.trim()
                ?: currentTask.title.ifBlank { "Задание — $allAssigneeShortNames" }
        }

        val safeTargetVol = draft.targetVolume.coerceAtLeast(0.0)
        val safeUnit = draft.volumeUnit.trim().ifBlank { currentTask.effectiveVolumeUnit.ifBlank { "шт" } }
        val existingSubtasksById = currentTask.decodedSubtasks().associateBy { it.id }
        val rawSubtaskLines = draft.subtasks.map { it.trim() }.filter { it.isNotBlank() }

        val mergedSubtasks: List<SubtaskItem> = if (rawSubtaskLines.isEmpty()) {
            emptyList()
        } else {
            val perItemDefaultVol = if (safeTargetVol > 0.0 && rawSubtaskLines.size == 1) safeTargetVol else 1.0
            rawSubtaskLines.mapIndexed { idx, s ->
                val parsed = SubtaskItem.parseFromRawLine(
                    rawLine = s,
                    index = idx + 1,
                    defaultTargetVolume = if (idx == 0 && safeTargetVol > 0.0 && !s.contains("|")) safeTargetVol else perItemDefaultVol,
                    defaultUnit = safeUnit
                )
                val prev = existingSubtasksById[parsed.id]
                val preservedCompleted = prev?.completedVolume?.coerceAtLeast(0.0) ?: parsed.completedVolume.coerceAtLeast(0.0)
                val tVol = parsed.effectiveTargetVolume
                parsed.copy(
                    targetVolume = tVol,
                    completedVolume = preservedCompleted,
                    isDone = preservedCompleted >= tVol
                )
            }.filterNot { it.id == "sub_vol_main" }
        }

        val encodedSubtasks = mergedSubtasks.map { it.encode() }
        val sumSubTarget = mergedSubtasks.sumOf { it.effectiveTargetVolume }
        val sumSubCompleted = mergedSubtasks.sumOf { it.effectiveCompletedVolume }
        val resolvedTaskTargetVol = when {
            sumSubTarget > 0.0 -> sumSubTarget
            safeTargetVol > 0.0 -> safeTargetVol
            else -> 0.0
        }
        val resolvedTaskCompletedVol = when {
            mergedSubtasks.isNotEmpty() -> sumSubCompleted
            resolvedTaskTargetVol > 0.0 -> currentTask.effectiveCompletedVolume.coerceIn(0.0, resolvedTaskTargetVol)
            else -> 0.0
        }
        val resolvedTaskUnit = if (draft.volumeUnit.isNotBlank()) {
            draft.volumeUnit.trim()
        } else {
            mergedSubtasks.firstOrNull()?.effectiveUnit ?: currentTask.effectiveVolumeUnit.ifBlank { "шт" }
        }

        val nowStr = nowText()
        val resolvedGeo = CorporateSeedData.sanitizeSiteOrLocation(
            raw = draft.geoLocation.trim().ifBlank { currentTask.geoLocation ?: _siteName.value },
            fallbackSite = assignee.siteName.ifBlank { actor.siteName.ifBlank { _siteName.value } },
            fallbackSubdivision = assignee.groupName.ifBlank { actor.groupName }
        )
        val resolvedMinPhotos = if (draft.requiresPhotoReport) draft.minPhotoCount.coerceAtLeast(1).toLong() else 0L

        var editedTask = currentTask.copy(
            title = cleanTitle,
            description = draft.description.trim(),
            assigneeId = assignee.id,
            assigneeName = allAssigneeFullNames.joinToString(", ").take(120),
            groupId = assignee.groupId,
            groupName = CorporateSeedData.sanitizeSubdivisionName(assignee.groupName, actor.groupName),
            siteId = assignee.siteId,
            priority = draft.priority.code,
            dueDateEpochDay = draft.dueDateEpochDay,
            deadlineTime = draft.deadlineTime.ifBlank { "18:00" },
            requiresPhotoReport = draft.requiresPhotoReport,
            minPhotoCount = resolvedMinPhotos,
            requiresApproval = draft.requiresApproval,
            recurrenceRule = draft.recurrenceRule.code,
            geoLocation = resolvedGeo,
            subtaskItems = encodedSubtasks,
            historyItems = (currentTask.historyItems + StatusHistoryEntry(
                nowStr,
                actor.shortName,
                currentTask.status,
                "Задача отредактирована: «$cleanTitle»"
            ).encode()).takeLast(50)
        )
            .withUpdatedVolume(resolvedTaskTargetVol, resolvedTaskCompletedVol, resolvedTaskUnit)
            .withUpdatedAssignees(allAssigneeIds, allAssigneeFullNames)

        val newlySpawnedTasks = mutableListOf<TaskDocument>()
        val updatedSeriesTasks = mutableListOf<TaskDocument>()

        val currentSeriesId = currentTask.recurrenceSeriesId
        if (currentSeriesId == null && draft.recurrenceRule != RecurrenceRule.NONE) {
            // Преобразование одиночной задачи в повторяющуюся: планируем будущие даты в календаре
            val newSeriesId = "ser_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            editedTask = editedTask.withRecurrenceSeries(newSeriesId, draft.recurrenceRule)

            val freshEncodedSubtasks = mergedSubtasks.map {
                it.copy(isDone = false, completedVolume = 0.0).encode()
            }
            val futureDays = draft.recurrenceRule
                .generateOccurrenceEpochDays(draft.dueDateEpochDay)
                .filter { it > draft.dueDateEpochDay }
            futureDays.forEach { futureDay ->
                val futureId = "task_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                val futureTask = TaskDocument(
                    id = futureId,
                    userId = effectiveUserId,
                    title = cleanTitle,
                    description = draft.description.trim(),
                    creatorId = currentTask.creatorId.ifBlank { actor.id },
                    creatorName = currentTask.creatorName.ifBlank { actor.fullName },
                    assigneeId = assignee.id,
                    assigneeName = allAssigneeFullNames.joinToString(", ").take(120),
                    groupId = assignee.groupId,
                    groupName = assignee.groupName,
                    siteId = assignee.siteId,
                    priority = draft.priority.code,
                    status = TaskStatus.NEW.code,
                    dueDateEpochDay = futureDay,
                    originalDueDateEpochDay = futureDay,
                    deadlineTime = draft.deadlineTime.ifBlank { "18:00" },
                    carryoverCount = 0L,
                    requiresPhotoReport = draft.requiresPhotoReport,
                    minPhotoCount = resolvedMinPhotos,
                    requiresApproval = draft.requiresApproval,
                    recurrenceRule = draft.recurrenceRule.code,
                    targetVolume = resolvedTaskTargetVol,
                    completedVolume = 0.0,
                    volumeUnit = resolvedTaskUnit,
                    tags = emptyList(),
                    subtaskItems = freshEncodedSubtasks,
                    photoItems = emptyList(),
                    commentItems = emptyList(),
                    historyItems = listOf(
                        StatusHistoryEntry(
                            nowStr,
                            actor.shortName,
                            TaskStatus.NEW.code,
                            "Добавлено по графику «${draft.recurrenceRule.titleRu}» при редактировании"
                        ).encode()
                    ),
                    geoLocation = resolvedGeo
                )
                    .withUpdatedVolume(resolvedTaskTargetVol, 0.0, resolvedTaskUnit)
                    .withUpdatedAssignees(allAssigneeIds, allAssigneeFullNames)
                    .withRecurrenceSeries(newSeriesId, draft.recurrenceRule)
                    .withUpdatedRevision()
                newlySpawnedTasks.add(futureTask)
            }
        } else if (draft.applyToFutureSeries && currentSeriesId != null) {
            val knownTasksMap = LinkedHashMap<String, TaskDocument>()
            (tasksState.value as? UiState.Success)?.data.orEmpty().forEach { t ->
                if (t.id.isNotBlank()) knownTasksMap[t.id] = t
            }
            _localTasks.value.forEach { t ->
                if (t.id.isNotBlank()) knownTasksMap[t.id] = t
            }
            knownTasksMap.values.forEach { sibling ->
                if (sibling.id != currentTask.id &&
                    sibling.recurrenceSeriesId == currentSeriesId &&
                    sibling.dueDateEpochDay >= currentTask.dueDateEpochDay &&
                    sibling.taskStatus != TaskStatus.APPROVED &&
                    sibling.taskStatus != TaskStatus.ARCHIVED
                ) {
                    val siblingPrevSubtasks = sibling.decodedSubtasks().associateBy { it.id }
                    val siblingSubtasks = mergedSubtasks.map { editedSub ->
                        val prevSib = siblingPrevSubtasks[editedSub.id]
                        val comp = prevSib?.completedVolume?.coerceAtLeast(0.0) ?: 0.0
                        editedSub.copy(
                            completedVolume = comp,
                            isDone = comp >= editedSub.effectiveTargetVolume
                        )
                    }
                    val sibTarget = if (siblingSubtasks.isNotEmpty()) {
                        siblingSubtasks.sumOf { it.effectiveTargetVolume }
                    } else {
                        resolvedTaskTargetVol
                    }
                    val sibCompleted = if (siblingSubtasks.isNotEmpty()) {
                        siblingSubtasks.sumOf { it.effectiveCompletedVolume }
                    } else if (sibTarget > 0.0) {
                        sibling.effectiveCompletedVolume.coerceIn(0.0, sibTarget)
                    } else {
                        0.0
                    }
                    val updatedSibling = sibling.copy(
                        title = cleanTitle,
                        description = draft.description.trim(),
                        assigneeId = assignee.id,
                        assigneeName = allAssigneeFullNames.joinToString(", ").take(120),
                        groupId = assignee.groupId,
                        groupName = assignee.groupName,
                        siteId = assignee.siteId,
                        priority = draft.priority.code,
                        deadlineTime = draft.deadlineTime.ifBlank { "18:00" },
                        requiresPhotoReport = draft.requiresPhotoReport,
                        minPhotoCount = resolvedMinPhotos,
                        requiresApproval = draft.requiresApproval,
                        recurrenceRule = draft.recurrenceRule.code,
                        geoLocation = resolvedGeo,
                        subtaskItems = siblingSubtasks.map { it.encode() },
                        historyItems = (sibling.historyItems + StatusHistoryEntry(
                            nowStr,
                            actor.shortName,
                            sibling.status,
                            "Обновлено серией (${actor.shortName})"
                        ).encode()).takeLast(50)
                    )
                        .withUpdatedVolume(sibTarget, sibCompleted, resolvedTaskUnit)
                        .withUpdatedAssignees(allAssigneeIds, allAssigneeFullNames)
                        .let {
                            if (draft.recurrenceRule == RecurrenceRule.NONE) {
                                it.withRecurrenceSeries("", RecurrenceRule.NONE)
                            } else {
                                it.withRecurrenceSeries(currentSeriesId, draft.recurrenceRule)
                            }
                        }
                        .withUpdatedRevision()
                    updatedSeriesTasks.add(updatedSibling)
                }
            }
        }

        val stampedEdited = editedTask.withUpdatedRevision()
        val allModified = listOf(stampedEdited) + updatedSeriesTasks
        val allToPersist = allModified + newlySpawnedTasks

        if (newlySpawnedTasks.isNotEmpty()) {
            markTaskEventKeysSeen(newlySpawnedTasks.map { taskEventKeyNew(it.id) })
        }
        allToPersist.forEach { markTaskPendingCloudSync(it.id) }
        upsertLocalTasks(allToPersist)

        if (_selectedFilter.value == TaskFilterTab.CALENDAR_DATE) {
            _selectedCalendarEpochDay.value = stampedEdited.dueDateEpochDay
        }

        appendLocalAudit(
            actor = actor,
            actionType = "EDIT_TASK",
            targetType = "TASK",
            targetId = stampedEdited.id,
            details = "Отредактирована задача «$cleanTitle» (исп.: $allAssigneeShortNames)"
        )

        _bannerMessage.value = when {
            newlySpawnedTasks.isNotEmpty() ->
                "Задача «$cleanTitle» обновлена (+${newlySpawnedTasks.size} дат по графику «${draft.recurrenceRule.titleRu}»)"
            updatedSeriesTasks.isNotEmpty() ->
                "Обновлено задач в серии: ${allModified.size}"
            else ->
                "Задача «$cleanTitle» обновлена"
        }

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                allModified.forEach { modTask ->
                    val res = repository.upsertTaskInFirestore(modTask)
                    if (res.isSuccess) {
                        clearTaskPendingCloudSync(modTask.id)
                    }
                }
                if (newlySpawnedTasks.isNotEmpty()) {
                    val batchRes = repository.createTasksBatch(actor, newlySpawnedTasks)
                    if (batchRes.isSuccess) {
                        newlySpawnedTasks.forEach { clearTaskPendingCloudSync(it.id) }
                    }
                }
            }
        }
    }

    fun updateTaskAssignees(
        task: TaskDocument,
        assigneeIds: List<String>,
        customAssigneeName: String = ""
    ) {
        val currentTask = findTaskById(task.id) ?: task
        val actor = activeEmployee.value
        val resolvedAssignees = resolveOrCreateEmployees(
            selectedIds = assigneeIds,
            customNamesRaw = customAssigneeName
        )
        if (resolvedAssignees.isEmpty()) return

        val primary = resolvedAssignees.first()
        val allIds = resolvedAssignees.map { it.id }
        val allFullNames = resolvedAssignees.map { it.fullName }
        val displayNames = allFullNames.joinToString(", ").take(120)

        val updatedTask = currentTask
            .copy(
                assigneeId = primary.id,
                assigneeName = displayNames,
                groupId = primary.groupId,
                groupName = primary.groupName,
                historyItems = currentTask.historyItems + StatusHistoryEntry(
                    nowText(),
                    actor.shortName,
                    currentTask.status,
                    "Назначены исполнители: $displayNames"
                ).encode()
            )
            .withUpdatedAssignees(allIds, allFullNames)

        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)
        _bannerMessage.value = "Исполнители задачи: $displayNames"

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                val res = repository.updateTaskAssigneesInFirestore(
                    task = updatedTask,
                    assigneeId = updatedTask.assigneeId,
                    assigneeName = updatedTask.assigneeName,
                    groupId = updatedTask.groupId,
                    groupName = updatedTask.groupName,
                    tags = updatedTask.tags,
                    historyItems = updatedTask.historyItems
                )
                if (res.isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    fun updateTaskAssignee(task: TaskDocument, assigneeId: String, customAssigneeName: String = "") {
        updateTaskAssignees(
            task = task,
            assigneeIds = listOfNotNull(assigneeId.takeIf { it.isNotBlank() }),
            customAssigneeName = customAssigneeName
        )
    }

    fun deleteTask(task: TaskDocument) {
        val currentTask = findTaskById(task.id) ?: task
        val taskId = currentTask.id
        if (taskId.isBlank()) return
        val actor = activeEmployee.value
        if (currentTask.isTaskBoardItem && !actor.role.isAdminOrHead) {
            _bannerMessage.value = "Удалять задания с Доски заданий может только Администратор"
            return
        }
        val rollbackRes = RpgProgressionEngine.rollbackTaskOnCancellationOrDelete(
            state = _rpgState.value,
            task = currentTask,
            actor = actor,
            reason = "Удаление задачи «${currentTask.title}»"
        )
        persistRpgState(rollbackRes.state)
        clearTaskPendingCloudSync(taskId)
        _deletedTaskIds.value = _deletedTaskIds.value + taskId
        appContext?.let { LocalWorkspaceStore.addDeletedTaskId(it, taskId) }
        val remaining = _localTasks.value.filterNot { it.id == taskId }
        persistTasksLocally(remaining)

        if (_defectJournal.value.any { it.linkedPlanTaskId == taskId }) {
            val updatedDefects = _defectJournal.value.map { entry ->
                if (entry.linkedPlanTaskId == taskId && entry.status == EquipmentDefectStatus.ON_BOARD) {
                    entry.copy(status = EquipmentDefectStatus.OPEN, linkedPlanTaskId = "")
                } else {
                    entry
                }
            }
            persistDefectJournal(updatedDefects)
        }

        appendLocalAudit(
            actor = actor,
            actionType = "DELETE_TASK",
            targetType = "TASK",
            targetId = taskId,
            details = "Удалена задача «${currentTask.title}» (с откатом XP при наличии)"
        )
        _bannerMessage.value = if (currentTask.isTaskBoardItem) {
            "Задание «${currentTask.title}» удалено с Доски заданий"
        } else {
            "Задача «${currentTask.title}» удалена"
        }

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                repository.deleteTask(actor, currentTask)
            }
        }
    }

    fun cancelTask(task: TaskDocument) {
        val currentTask = findTaskById(task.id) ?: task
        val actor = activeEmployee.value
        if (!currentTask.canBeCancelledBy(actor)) {
            _bannerMessage.value = "Отменить задачу может только её создатель, ИТР или администратор"
            return
        }
        val rollbackRes = RpgProgressionEngine.rollbackTaskOnCancellationOrDelete(
            state = _rpgState.value,
            task = currentTask,
            actor = actor,
            reason = "Отмена задачи «${currentTask.title}»"
        )
        persistRpgState(rollbackRes.state)
        val updatedTask = currentTask.copy(
            status = TaskStatus.CANCELLED.code,
            historyItems = (currentTask.historyItems + StatusHistoryEntry(
                nowText(),
                actor.shortName,
                TaskStatus.CANCELLED.code,
                "Задача отменена (${actor.shortName}), XP откачен"
            ).encode()).takeLast(50)
        ).withUpdatedRevision()
        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)
        appendLocalAudit(
            actor = actor,
            actionType = "CANCEL_TASK",
            targetType = "TASK",
            targetId = updatedTask.id,
            details = "Отменена задача «${updatedTask.title}» (с откатом связанных XP/квестов)"
        )
        _bannerMessage.value = "Задача «${updatedTask.title}» отменена, XP откачен"

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                val res = repository.upsertTaskInFirestore(updatedTask)
                if (res.isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    fun addPhotosToTask(
        task: TaskDocument,
        items: List<Pair<String, String>>,
        gpsCoords: String
    ) {
        if (items.isEmpty()) return
        val currentTask = findTaskById(task.id) ?: task
        val actor = activeEmployee.value
        val nowStr = nowText()
        val baseMillis = System.currentTimeMillis()
        val cleanPhotoGps = CorporateSeedData.sanitizeSiteOrLocation(
            raw = gpsCoords,
            fallbackSite = actor.siteName.ifBlank { _siteName.value },
            fallbackSubdivision = actor.groupName
        )
        val existingUpgraded = currentTask.decodedPhotos().map { ph ->
            val synced = PhotoCaptureUtils.ensureCloudSyncedUriString(ph.uriString, ph.id)
            ph.copy(
                uriString = PhotoCaptureUtils.attachCloudDocId(synced, ph.id),
                gpsCoords = CorporateSeedData.sanitizeSiteOrLocation(
                    raw = ph.gpsCoords,
                    fallbackSite = cleanPhotoGps,
                    fallbackSubdivision = actor.groupName
                )
            )
        }
        val hasExistingBeforePhoto = existingUpgraded.any { it.detectedStage == PhotoReportStage.BEFORE }
        val isDefectTask = currentTask.isDefectEliminationTask
        val newPhotoItems = items.mapIndexed { idx, (uriString, comment) ->
            val photoId = "ph_${baseMillis + idx}_${(100..999).random()}"
            val cloudSyncedUri = PhotoCaptureUtils.attachCloudDocId(
                PhotoCaptureUtils.ensureCloudSyncedUriString(uriString, photoId),
                photoId
            )
            val rawStage = PhotoReportItem(
                id = photoId,
                uriString = cloudSyncedUri,
                authorId = actor.id,
                authorName = actor.shortName,
                capturedAtText = nowStr,
                gpsCoords = cleanPhotoGps,
                comment = comment
            ).detectedStage
            val resolvedComment = when {
                rawStage != PhotoReportStage.GENERAL -> comment
                hasExistingBeforePhoto -> {
                    PhotoReportItem.formatCommentWithStage(
                        rawComment = comment.ifBlank { "Устранение дефекта выполнено" },
                        stage = PhotoReportStage.AFTER,
                        fallbackIndex = existingUpgraded.size + idx + 1
                    )
                }
                isDefectTask && existingUpgraded.isEmpty() && idx == 0 -> {
                    PhotoReportItem.formatCommentWithStage(
                        rawComment = comment.ifBlank { "Фиксация дефекта" },
                        stage = PhotoReportStage.BEFORE,
                        fallbackIndex = 1
                    )
                }
                isDefectTask -> {
                    PhotoReportItem.formatCommentWithStage(
                        rawComment = comment.ifBlank { "Устранение дефекта выполнено" },
                        stage = PhotoReportStage.AFTER,
                        fallbackIndex = existingUpgraded.size + idx + 1
                    )
                }
                else -> comment.ifBlank { "Фотофиксация выполнения" }
            }
            PhotoReportItem(
                id = photoId,
                uriString = cloudSyncedUri,
                authorId = actor.id,
                authorName = actor.shortName,
                capturedAtText = nowStr,
                gpsCoords = cleanPhotoGps,
                comment = resolvedComment
            )
        }
        val allDecodedPhotos = (existingUpgraded + newPhotoItems)
            .sortedWith(
                compareBy<PhotoReportItem> {
                    when (it.detectedStage) {
                        PhotoReportStage.BEFORE -> 0
                        PhotoReportStage.GENERAL -> 1
                        PhotoReportStage.AFTER -> 2
                    }
                }
                    .thenBy { extractPhotoSortEpoch(it) }
                    .thenBy { it.capturedAtText }
                    .thenBy { it.id }
            )
            .takeLast(15)
        val updatedPhotos = allDecodedPhotos.map { it.encode() }
        val nextStatus = if (currentTask.taskStatus == TaskStatus.NEW) {
            TaskStatus.IN_PROGRESS.code
        } else {
            currentTask.status
        }
        val updatedTask = currentTask.copy(
            photoItems = updatedPhotos,
            status = nextStatus,
            historyItems = currentTask.historyItems + StatusHistoryEntry(
                nowStr,
                actor.shortName,
                nextStatus,
                "Добавлено фото в отчёт (+${newPhotoItems.size} шт., всего: ${updatedPhotos.size} шт.)"
            ).encode()
        )
        upsertLocalTask(updatedTask)
        _failedPhotoSyncTaskIds.value = _failedPhotoSyncTaskIds.value - updatedTask.id
        _uploadingPhotoTaskIds.value = _uploadingPhotoTaskIds.value + updatedTask.id
        _bannerMessage.value = "Отправка фотоотчёта в облако (всего фото: ${updatedPhotos.size} шт.)..."

        viewModelScope.launch {
            try {
                if (!isCloudAuthenticated) {
                    _failedPhotoSyncTaskIds.value = _failedPhotoSyncTaskIds.value + updatedTask.id
                    _bannerMessage.value = "Фото сохранено локально. Войдите в Google-аккаунт для отправки в облако."
                    return@launch
                }
                val (photosUploadedOk, photoErr) = uploadTaskPhotosListToCloud(
                    taskId = updatedTask.id,
                    authorName = actor.shortName,
                    photos = allDecodedPhotos,
                    onlyMissingFromSessionCache = true
                )
                val taskSaveRes = withContext(Dispatchers.IO) {
                    repository.saveTaskPhotosToFirestore(updatedTask)
                }
                if (taskSaveRes.isSuccess && photosUploadedOk) {
                    _failedPhotoSyncTaskIds.value = _failedPhotoSyncTaskIds.value - updatedTask.id
                    _bannerMessage.value = "Фотоотчёт загружен в облако (всего фото: ${updatedPhotos.size} шт.)"
                } else {
                    _failedPhotoSyncTaskIds.value = _failedPhotoSyncTaskIds.value + updatedTask.id
                    val errReason = taskSaveRes.exceptionOrNull()?.localizedMessage ?: photoErr ?: "ошибка сети"
                    _bannerMessage.value = "Ошибка отправки фото в облако: $errReason"
                }
            } finally {
                _uploadingPhotoTaskIds.value = _uploadingPhotoTaskIds.value - updatedTask.id
            }
        }
    }

    fun addPhotoToTask(task: TaskDocument, uriString: String, gpsCoords: String, comment: String) {
        addPhotosToTask(task, listOf(uriString to comment), gpsCoords)
    }

    fun deletePhotoFromTask(task: TaskDocument, photoId: String) {
        val currentTask = findTaskById(task.id) ?: task
        val decoded = currentTask.decodedPhotos()
        val targetPhoto = decoded.firstOrNull { it.id == photoId }
        if (targetPhoto != null) {
            PhotoCaptureUtils.deletePhotoFileIfLocal(targetPhoto.uriString, appContext, photoId)
        }
        val remainingEncoded = decoded.filterNot { it.id == photoId }.map { it.encode() }
        val updatedTask = currentTask.copy(photoItems = remainingEncoded).withUpdatedRevision()
        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)
        _bannerMessage.value = "Фото удалено"

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                val res = repository.deletePhotoFromTask(activeEmployee.value, currentTask, photoId)
                if (res.isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    private fun syncTaskVolumeFromChecklist(
        currentTask: TaskDocument,
        updatedSubtasks: List<SubtaskItem>
    ): Triple<Double, Double, String> {
        if (updatedSubtasks.isEmpty()) {
            return Triple(
                currentTask.effectiveTargetVolume,
                currentTask.effectiveCompletedVolume,
                currentTask.effectiveVolumeUnit
            )
        }
        val distinctUnits = updatedSubtasks.map { it.effectiveUnit.lowercase() }.distinct()
        return if (distinctUnits.size == 1) {
            val totalTarget = updatedSubtasks.sumOf { it.effectiveTargetVolume }
            val totalCompleted = updatedSubtasks.sumOf { it.effectiveCompletedVolume }.coerceIn(0.0, totalTarget)
            val unit = updatedSubtasks.first().effectiveUnit
            Triple(totalTarget, totalCompleted, unit)
        } else {
            val tVol = currentTask.effectiveTargetVolume.takeIf { it > 0.0 }
                ?: updatedSubtasks.sumOf { it.effectiveTargetVolume }
            val avgRatio = updatedSubtasks.sumOf { it.progressPercent } / (updatedSubtasks.size * 100.0)
            val cVol = (tVol * avgRatio).coerceIn(0.0, tVol)
            val unit = currentTask.effectiveVolumeUnit.ifBlank { updatedSubtasks.first().effectiveUnit }
            Triple(tVol, cVol, unit)
        }
    }

    fun toggleSubtask(task: TaskDocument, subtaskId: String) {
        val currentTask = findTaskById(task.id) ?: task
        val decoded = currentTask.decodedSubtasks()
        val updatedDecoded = decoded.map { item ->
            if (item.id == subtaskId) {
                val nextDone = !item.isDone
                val nextCompletedVol = if (nextDone) item.effectiveTargetVolume else 0.0
                item.copy(
                    isDone = nextDone,
                    targetVolume = item.effectiveTargetVolume,
                    completedVolume = nextCompletedVol,
                    unit = item.effectiveUnit
                )
            } else {
                item
            }
        }
        val updatedEncoded = updatedDecoded.map { it.encode() }
        val (newTarget, newCompleted, newUnit) = syncTaskVolumeFromChecklist(currentTask, updatedDecoded)

        val nextStatus = if (currentTask.taskStatus == TaskStatus.NEW && updatedDecoded.any { it.progressPercent > 0 }) {
            TaskStatus.IN_PROGRESS.code
        } else {
            currentTask.status
        }

        val updatedTask = currentTask
            .copy(subtaskItems = updatedEncoded, status = nextStatus)
            .withUpdatedVolume(newTarget, newCompleted, newUnit)

        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                if (repository.updateSubtasksList(updatedTask, updatedEncoded, updatedTask.tags).isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    fun updateSubtaskVolume(task: TaskDocument, subtaskId: String, newCompletedVol: Double) {
        val currentTask = findTaskById(task.id) ?: task
        val actor = activeEmployee.value
        val decoded = currentTask.decodedSubtasks()
        var changedItem: SubtaskItem? = null
        val updatedDecoded = decoded.map { item ->
            if (item.id == subtaskId) {
                val effTarget = item.effectiveTargetVolume
                val clamped = newCompletedVol.coerceIn(0.0, effTarget)
                val isDoneNow = clamped >= effTarget
                val updatedItem = item.copy(
                    targetVolume = effTarget,
                    completedVolume = clamped,
                    isDone = isDoneNow,
                    unit = item.effectiveUnit
                )
                changedItem = updatedItem
                updatedItem
            } else {
                item
            }
        }
        val updatedEncoded = updatedDecoded.map { it.encode() }
        val (newTarget, newCompleted, newUnit) = syncTaskVolumeFromChecklist(currentTask, updatedDecoded)

        val nextStatus = if (currentTask.taskStatus == TaskStatus.NEW && newCompletedVol > 0.0) {
            TaskStatus.IN_PROGRESS.code
        } else {
            currentTask.status
        }

        val itemLog = changedItem?.let {
            "Пункт «${it.title}»: выполнено ${SubtaskItem.formatVolumeNumber(it.effectiveCompletedVolume)} из ${SubtaskItem.formatVolumeNumber(it.effectiveTargetVolume)} ${it.effectiveUnit} (${it.progressPercent}%)"
        } ?: "Обновлён объём по чек-листу"

        val updatedTask = currentTask
            .copy(
                subtaskItems = updatedEncoded,
                status = nextStatus,
                historyItems = currentTask.historyItems + StatusHistoryEntry(
                    nowText(),
                    actor.shortName,
                    nextStatus,
                    itemLog
                ).encode()
            )
            .withUpdatedVolume(newTarget, newCompleted, newUnit)

        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)
        _bannerMessage.value = itemLog

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                if (repository.updateSubtasksList(updatedTask, updatedEncoded, updatedTask.tags).isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    fun updateSubtaskDetails(
        task: TaskDocument,
        subtaskId: String,
        newTargetVol: Double,
        newCompletedVol: Double,
        newUnit: String
    ) {
        val currentTask = findTaskById(task.id) ?: task
        val actor = activeEmployee.value
        val safeTarget = newTargetVol.takeIf { it > 0.0 } ?: 1.0
        val safeCompleted = newCompletedVol.coerceIn(0.0, safeTarget)
        val safeUnit = newUnit.trim().ifBlank { "шт" }
        var changedItem: SubtaskItem? = null

        val updatedDecoded = currentTask.decodedSubtasks().map { item ->
            if (item.id == subtaskId) {
                val updatedItem = item.copy(
                    targetVolume = safeTarget,
                    completedVolume = safeCompleted,
                    isDone = safeCompleted >= safeTarget,
                    unit = safeUnit
                )
                changedItem = updatedItem
                updatedItem
            } else {
                item
            }
        }
        val updatedEncoded = updatedDecoded.map { it.encode() }
        val (taskTarget, taskCompleted, taskUnit) = syncTaskVolumeFromChecklist(currentTask, updatedDecoded)

        val nextStatus = if (currentTask.taskStatus == TaskStatus.NEW && safeCompleted > 0.0) {
            TaskStatus.IN_PROGRESS.code
        } else {
            currentTask.status
        }

        val itemLog = changedItem?.let {
            "Пункт «${it.title}»: выполнено ${SubtaskItem.formatVolumeNumber(it.effectiveCompletedVolume)} из ${SubtaskItem.formatVolumeNumber(it.effectiveTargetVolume)} ${it.effectiveUnit} (${it.progressPercent}%)"
        } ?: "Обновлены параметры пункта чек-листа"

        val updatedTask = currentTask
            .copy(
                subtaskItems = updatedEncoded,
                status = nextStatus,
                historyItems = currentTask.historyItems + StatusHistoryEntry(
                    nowText(),
                    actor.shortName,
                    nextStatus,
                    itemLog
                ).encode()
            )
            .withUpdatedVolume(taskTarget, taskCompleted, taskUnit)

        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)
        _bannerMessage.value = itemLog

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                if (repository.updateSubtasksList(updatedTask, updatedEncoded, updatedTask.tags).isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    fun updateTaskVolumeProgress(task: TaskDocument, newCompletedVol: Double) {
        val currentTask = findTaskById(task.id) ?: task
        val actor = activeEmployee.value
        val tVol = currentTask.effectiveTargetVolume
        if (tVol <= 0.0) return

        val clamped = newCompletedVol.coerceIn(0.0, tVol)
        val unit = currentTask.effectiveVolumeUnit.ifBlank { "шт" }
        val ratio = (clamped / tVol).coerceIn(0.0, 1.0)
        val pct = (ratio * 100.0).toInt().coerceIn(0, 100)

        // Пропорционально синхронизируем выполненный объём по пунктам чек-листа
        val decoded = currentTask.decodedSubtasks()
        val updatedDecoded = decoded.map { sub ->
            val subTarget = sub.effectiveTargetVolume
            val subCompleted = if (decoded.size == 1) {
                clamped.coerceIn(0.0, subTarget)
            } else {
                (subTarget * ratio).coerceIn(0.0, subTarget)
            }
            sub.copy(
                targetVolume = subTarget,
                completedVolume = subCompleted,
                isDone = subCompleted >= subTarget,
                unit = sub.effectiveUnit
            )
        }
        val updatedEncoded = updatedDecoded.map { it.encode() }

        val nextStatus = if (currentTask.taskStatus == TaskStatus.NEW && clamped > 0.0) {
            TaskStatus.IN_PROGRESS.code
        } else {
            currentTask.status
        }

        val updatedTask = currentTask
            .copy(
                subtaskItems = updatedEncoded,
                status = nextStatus,
                historyItems = currentTask.historyItems + StatusHistoryEntry(
                    nowText(),
                    actor.shortName,
                    nextStatus,
                    "Обновлён объём работ: ${SubtaskItem.formatVolumeNumber(clamped)} из ${SubtaskItem.formatVolumeNumber(tVol)} $unit ($pct%)"
                ).encode()
            )
            .withUpdatedVolume(tVol, clamped, unit)

        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)
        _bannerMessage.value = "Выполнено: ${SubtaskItem.formatVolumeNumber(clamped)} из ${SubtaskItem.formatVolumeNumber(tVol)} $unit ($pct%)"

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                if (repository.updateSubtasksList(updatedTask, updatedEncoded, updatedTask.tags).isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    fun addSubtaskToTask(
        task: TaskDocument,
        title: String,
        targetVolume: Double = 1.0,
        unit: String = "шт"
    ) {
        val clean = title.trim()
        if (clean.isBlank()) return
        val currentTask = findTaskById(task.id) ?: task
        val resolvedTarget = targetVolume.takeIf { it > 0.0 } ?: 1.0
        val resolvedUnit = unit.trim().ifBlank { currentTask.effectiveVolumeUnit.ifBlank { "шт" } }
        val newItem = SubtaskItem(
            id = "sub_${System.currentTimeMillis()}",
            title = clean,
            isDone = false,
            targetVolume = resolvedTarget,
            completedVolume = 0.0,
            unit = resolvedUnit
        )
        val updatedDecoded = currentTask.decodedSubtasks() + newItem
        val updatedEncoded = updatedDecoded.map { it.encode() }
        val (taskTarget, taskCompleted, taskUnit) = syncTaskVolumeFromChecklist(currentTask, updatedDecoded)

        val updatedTask = currentTask
            .copy(subtaskItems = updatedEncoded)
            .withUpdatedVolume(taskTarget, taskCompleted, taskUnit)

        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)
        _bannerMessage.value = "Добавлен пункт чек-листа «$clean» (план: ${SubtaskItem.formatVolumeNumber(resolvedTarget)} $resolvedUnit)"

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                if (repository.updateSubtasksList(updatedTask, updatedEncoded, updatedTask.tags).isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    fun deleteSubtaskFromTask(task: TaskDocument, subtaskId: String) {
        val currentTask = findTaskById(task.id) ?: task
        val updatedDecoded = currentTask.decodedSubtasks().filterNot { it.id == subtaskId }
        val updatedEncoded = updatedDecoded.map { it.encode() }
        val (taskTarget, taskCompleted, taskUnit) = if (updatedDecoded.isNotEmpty()) {
            syncTaskVolumeFromChecklist(currentTask, updatedDecoded)
        } else {
            Triple(0.0, 0.0, currentTask.effectiveVolumeUnit)
        }

        val updatedTask = currentTask
            .copy(subtaskItems = updatedEncoded)
            .withUpdatedVolume(taskTarget, taskCompleted, taskUnit)

        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)
        _bannerMessage.value = "Пункт чек-листа удалён"

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                if (repository.updateSubtasksList(updatedTask, updatedEncoded, updatedTask.tags).isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    fun addComment(task: TaskDocument, text: String, mentionedUser: String) {
        if (text.isBlank()) return
        val currentTask = findTaskById(task.id) ?: task
        val actor = activeEmployee.value
        val newComment = TaskCommentItem(
            id = "cmt_${System.currentTimeMillis()}",
            authorId = actor.id,
            authorName = actor.shortName,
            authorRole = actor.role.code,
            text = text.trim(),
            mentionedUser = mentionedUser.trim(),
            createdAtText = nowText(),
            isRead = false
        ).encode()
        val updatedTask = currentTask.copy(
            commentItems = currentTask.commentItems + newComment
        )
        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                if (repository.addComment(actor, currentTask, text, mentionedUser).isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    fun submitWorkerReportWithVolume(
        task: TaskDocument,
        manualCompletedVolume: Double?,
        note: String
    ) {
        var currentTask = findTaskById(task.id) ?: task
        val actor = activeEmployee.value

        val targetVol = currentTask.effectiveTargetVolume
        val unitLabel = currentTask.effectiveVolumeUnit.ifBlank { "шт" }
        val decoded = currentTask.decodedSubtasks()

        if (manualCompletedVolume != null && targetVol > 0.0) {
            val clamped = manualCompletedVolume.coerceIn(0.0, targetVol)
            val ratio = (clamped / targetVol).coerceIn(0.0, 1.0)
            val updatedDecoded = decoded.map { sub ->
                val subTarget = sub.effectiveTargetVolume
                val subCompleted = if (decoded.size == 1) {
                    clamped.coerceIn(0.0, subTarget)
                } else {
                    (subTarget * ratio).coerceIn(0.0, subTarget)
                }
                sub.copy(
                    targetVolume = subTarget,
                    completedVolume = subCompleted,
                    isDone = subCompleted >= subTarget,
                    unit = sub.effectiveUnit
                )
            }
            val updatedEncoded = updatedDecoded.map { it.encode() }
            currentTask = currentTask
                .copy(subtaskItems = updatedEncoded)
                .withUpdatedVolume(targetVol, clamped, unitLabel)
        } else if (manualCompletedVolume == null && currentTask.completionPercent() == 0 && (decoded.isNotEmpty() || targetVol > 0.0)) {
            // Если работник нажимает «Подтвердить выполнение» без ручного ввода, отмечаем 100% выполнения
            val updatedDecoded = decoded.map { sub ->
                val subTarget = sub.effectiveTargetVolume
                sub.copy(
                    targetVolume = subTarget,
                    completedVolume = subTarget,
                    isDone = true,
                    unit = sub.effectiveUnit
                )
            }
            val updatedEncoded = updatedDecoded.map { it.encode() }
            currentTask = currentTask
                .copy(subtaskItems = updatedEncoded)
                .let { if (targetVol > 0.0) it.withUpdatedVolume(targetVol, targetVol, unitLabel) else it }
        }

        val finalCompleted = currentTask.effectiveCompletedVolume
        val finalTarget = currentTask.effectiveTargetVolume
        val pct = currentTask.completionPercent()

        val nextStatus = if (currentTask.requiresApproval) {
            TaskStatus.ON_REVIEW
        } else {
            TaskStatus.APPROVED
        }

        val reportLogNote = buildString {
            if (finalTarget > 0.0) {
                append("Выполнено и передано на проверку: ${SubtaskItem.formatVolumeNumber(finalCompleted)} из ${SubtaskItem.formatVolumeNumber(finalTarget)} $unitLabel ($pct%)")
            } else {
                append("Выполнено и передано на проверку ($pct%)")
            }
            if (note.isNotBlank()) {
                append(" • ${note.trim()}")
            }
        }

        val decodedCloudPhotos = currentTask.decodedPhotos().map { ph ->
            val synced = PhotoCaptureUtils.ensureCloudSyncedUriString(ph.uriString, ph.id)
            ph.copy(uriString = PhotoCaptureUtils.attachCloudDocId(synced, ph.id))
        }
        val cloudReadyPhotos = decodedCloudPhotos.map { it.encode() }

        val updatedTask = currentTask.copy(
            status = nextStatus.code,
            photoItems = cloudReadyPhotos,
            rejectionReason = null,
            approvedByName = if (nextStatus == TaskStatus.APPROVED) actor.fullName else currentTask.approvedByName,
            historyItems = currentTask.historyItems + StatusHistoryEntry(
                nowText(),
                actor.shortName,
                nextStatus.code,
                reportLogNote
            ).encode()
        ).withLockedCompletionPriority(currentTask.taskPriority).withUpdatedRevision()
        markTaskEventKeysSeen(
            listOf(
                taskEventKeyReportSubmitted(updatedTask),
                taskEventKeyApproved(updatedTask)
            )
        )
        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)
        postSystemNotificationForTaskEvent(
            TaskNotificationEvent(
                eventKey = "local_complete_${updatedTask.id}_${updatedTask.historyItems.size}",
                taskId = updatedTask.id,
                type = TaskNotificationType.REPORT_SUBMITTED,
                title = if (nextStatus == TaskStatus.ON_REVIEW) "Отчёт отправлен на проверку" else "Задача выполнена",
                body = "«${updatedTask.title}» • ${actor.shortName} ($pct%)${if (updatedTask.photoItems.isNotEmpty()) " • Фото: ${updatedTask.photoItems.size} шт." else ""}"
            )
        )
        if (nextStatus == TaskStatus.APPROVED) {
            val rpgRes = RpgProgressionEngine.recordTaskCompletionOrApproval(
                state = _rpgState.value,
                task = updatedTask,
                assignees = resolveTaskAssigneesForRpg(updatedTask),
                supervisor = null,
                currentEpochDay = _currentEpochDay.value,
                isApprovalStep = false
            )
            persistRpgState(rpgRes.state)
            val rpgMsg = formatRpgOutcomeBanner(rpgRes)
            _bannerMessage.value = if (rpgMsg.isNotBlank()) "$reportLogNote • $rpgMsg" else reportLogNote
        } else {
            _bannerMessage.value = reportLogNote
        }

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                if (decodedCloudPhotos.isNotEmpty()) {
                    _uploadingPhotoTaskIds.value = _uploadingPhotoTaskIds.value + updatedTask.id
                }
                try {
                    val (photosOk, photoErr) = if (decodedCloudPhotos.isNotEmpty()) {
                        uploadTaskPhotosListToCloud(
                            taskId = updatedTask.id,
                            authorName = actor.shortName,
                            photos = decodedCloudPhotos,
                            onlyMissingFromSessionCache = true
                        )
                    } else {
                        true to null
                    }
                    val submitRes = repository.submitTaskCompletion(actor, updatedTask, reportLogNote)
                    if (submitRes.isFailure || !photosOk) {
                        _failedPhotoSyncTaskIds.value = _failedPhotoSyncTaskIds.value + updatedTask.id
                        val reason = submitRes.exceptionOrNull()?.localizedMessage ?: photoErr ?: "ошибка сети"
                        _bannerMessage.value = "Отчёт сохранён локально, ошибка отправки в облако: $reason"
                    } else {
                        clearTaskPendingCloudSync(updatedTask.id)
                        _failedPhotoSyncTaskIds.value = _failedPhotoSyncTaskIds.value - updatedTask.id
                    }
                } finally {
                    _uploadingPhotoTaskIds.value = _uploadingPhotoTaskIds.value - updatedTask.id
                }
            }
        }
    }

    fun submitCompletion(task: TaskDocument, note: String) {
        submitWorkerReportWithVolume(task = task, manualCompletedVolume = null, note = note)
    }

    /**
     * Быстрая отметка «Выполнено» прямо с карточки задачи на главном экране РАБОЧЕГО без проваливания внутрь.
     */
    fun quickCompleteTaskFromCard(task: TaskDocument) {
        val currentTask = findTaskById(task.id) ?: task
        val actor = activeEmployee.value
        val targetVol = currentTask.effectiveTargetVolume
        val unitLabel = currentTask.effectiveVolumeUnit.ifBlank { "шт" }
        val decoded = currentTask.decodedSubtasks()
        val updatedDecoded = decoded.map { sub ->
            val subTarget = sub.effectiveTargetVolume
            sub.copy(
                targetVolume = subTarget,
                completedVolume = subTarget,
                isDone = true,
                unit = sub.effectiveUnit
            )
        }
        val updatedEncoded = updatedDecoded.map { it.encode() }
        val nextStatus = if (currentTask.requiresApproval) TaskStatus.ON_REVIEW else TaskStatus.APPROVED
        val logText = if (targetVol > 0.0) {
            "Отмечено «Выполнено» с карточки: ${SubtaskItem.formatVolumeNumber(targetVol)} / ${SubtaskItem.formatVolumeNumber(targetVol)} $unitLabel"
        } else {
            "Отмечено «Выполнено» с карточки"
        }
        val updatedTask = currentTask
            .copy(
                subtaskItems = updatedEncoded,
                status = nextStatus.code,
                rejectionReason = null,
                historyItems = currentTask.historyItems + StatusHistoryEntry(
                    nowText(),
                    actor.shortName,
                    nextStatus.code,
                    logText
                ).encode()
            )
            .let {
                if (targetVol > 0.0) it.withUpdatedVolume(targetVol, targetVol, unitLabel) else it
            }
            .withLockedCompletionPriority(currentTask.taskPriority)
            .withUpdatedRevision()

        markTaskEventKeysSeen(
            listOf(
                taskEventKeyReportSubmitted(updatedTask),
                taskEventKeyApproved(updatedTask)
            )
        )
        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)
        postSystemNotificationForTaskEvent(
            TaskNotificationEvent(
                eventKey = "local_quick_complete_${updatedTask.id}_${updatedTask.historyItems.size}",
                taskId = updatedTask.id,
                type = TaskNotificationType.REPORT_SUBMITTED,
                title = if (nextStatus == TaskStatus.ON_REVIEW) "Отчёт отправлен на проверку" else "Задача выполнена",
                body = "«${updatedTask.title}» • ${actor.shortName} (100%)"
            )
        )
        if (nextStatus == TaskStatus.APPROVED) {
            val rpgRes = RpgProgressionEngine.recordTaskCompletionOrApproval(
                state = _rpgState.value,
                task = updatedTask,
                assignees = resolveTaskAssigneesForRpg(updatedTask),
                supervisor = null,
                currentEpochDay = _currentEpochDay.value,
                isApprovalStep = false
            )
            persistRpgState(rpgRes.state)
            val rpgMsg = formatRpgOutcomeBanner(rpgRes)
            _bannerMessage.value = if (rpgMsg.isNotBlank()) {
                "Задача «${currentTask.title}» выполнена • $rpgMsg"
            } else {
                "Задача «${currentTask.title}» отмечена выполненной (${nextStatus.titleRu})"
            }
        } else {
            _bannerMessage.value = "Задача «${currentTask.title}» отмечена выполненной (${nextStatus.titleRu})"
        }

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                val res = repository.submitTaskCompletion(actor, updatedTask, logText)
                if (res.isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    fun approveReport(task: TaskDocument, comment: String) {
        val currentTask = findTaskById(task.id) ?: task
        val supervisor = activeEmployee.value
        val employees = availableEmployees.value
        val assigneeRole = currentTask.resolveAssigneeRole(employees, supervisor)
        if (!currentTask.canBeApprovedBy(supervisor, employees)) {
            _bannerMessage.value = "Недостаточно прав: работу ИТР подтверждает Руководитель"
            return
        }
        val cleanComment = comment.trim()
        val updatedComments = if (cleanComment.isNotBlank()) {
            (currentTask.commentItems + TaskCommentItem(
                id = "cmt_${System.currentTimeMillis()}",
                authorId = supervisor.id,
                authorName = supervisor.shortName,
                authorRole = supervisor.role.code,
                text = "Подтверждено: $cleanComment",
                mentionedUser = currentTask.assigneeName,
                createdAtText = nowText(),
                isRead = false
            ).encode()).takeLast(50)
        } else {
            currentTask.commentItems
        }
        val updatedTask = currentTask.copy(
            status = TaskStatus.APPROVED.code,
            approvedByName = supervisor.fullName,
            rejectionReason = null,
            commentItems = updatedComments,
            historyItems = currentTask.historyItems + StatusHistoryEntry(
                nowText(),
                supervisor.shortName,
                TaskStatus.APPROVED.code,
                cleanComment.ifBlank { "Отчёт подтверждён (${supervisor.role.titleRu})" }
            ).encode()
        ).withLockedCompletionPriority(currentTask.taskPriority).withUpdatedRevision()
        markTaskEventKeysSeen(listOf(taskEventKeyApproved(updatedTask)))
        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)

        val rpgRes = RpgProgressionEngine.recordTaskCompletionOrApproval(
            state = _rpgState.value,
            task = updatedTask,
            assignees = resolveTaskAssigneesForRpg(updatedTask),
            supervisor = supervisor,
            currentEpochDay = _currentEpochDay.value,
            isApprovalStep = true
        )
        persistRpgState(rpgRes.state)
        val rpgMsg = formatRpgOutcomeBanner(rpgRes)
        _bannerMessage.value = if (rpgMsg.isNotBlank()) {
            "Отчёт подтверждён • $rpgMsg"
        } else {
            "Выполнение задачи подтверждено и перенесено в выполненные задачи"
        }

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                val res = repository.approveTaskReport(supervisor, updatedTask, cleanComment, assigneeRole)
                if (res.isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    fun rejectReport(task: TaskDocument, reason: String) {
        val cleanReason = reason.trim()
        if (cleanReason.isBlank()) {
            _bannerMessage.value = "Укажите причину отклонения задачи"
            return
        }
        val currentTask = findTaskById(task.id) ?: task
        val supervisor = activeEmployee.value
        val employees = availableEmployees.value
        val assigneeRole = currentTask.resolveAssigneeRole(employees, supervisor)
        if (!currentTask.canBeApprovedBy(supervisor, employees)) {
            _bannerMessage.value = "Недостаточно прав: работу ИТР проверяет и отклоняет Руководитель"
            return
        }
        val rejectComment = TaskCommentItem(
            id = "cmt_${System.currentTimeMillis()}",
            authorId = supervisor.id,
            authorName = supervisor.shortName,
            authorRole = supervisor.role.code,
            text = "@${currentTask.assigneeName} Причина отклонения: $cleanReason",
            mentionedUser = currentTask.assigneeName,
            createdAtText = nowText(),
            isRead = false
        ).encode()
        val updatedTask = currentTask.copy(
            status = TaskStatus.REJECTED.code,
            rejectionReason = cleanReason,
            commentItems = (currentTask.commentItems + rejectComment).takeLast(50),
            historyItems = currentTask.historyItems + StatusHistoryEntry(
                nowText(),
                supervisor.shortName,
                TaskStatus.REJECTED.code,
                "Отклонено: $cleanReason"
            ).encode()
        ).withUpdatedRevision()
        markTaskEventKeysSeen(listOf(taskEventKeyRejected(updatedTask)))
        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)

        val rejRes = RpgProgressionEngine.recordTaskRejection(
            state = _rpgState.value,
            task = updatedTask,
            assignees = resolveTaskAssigneesForRpg(updatedTask),
            supervisor = supervisor,
            reason = cleanReason
        )
        persistRpgState(rejRes.state)
        _bannerMessage.value = "Задание отклонено и возвращено в работу: $cleanReason (${rejRes.bannerNote})"

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                val res = repository.rejectTaskReport(supervisor, updatedTask, cleanReason, assigneeRole)
                if (res.isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    fun archiveTask(task: TaskDocument) {
        val currentTask = findTaskById(task.id) ?: task
        val actor = activeEmployee.value
        val updatedTask = currentTask.copy(status = TaskStatus.ARCHIVED.code)
        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)
        _bannerMessage.value = "Задача перемещена в архив"

        viewModelScope.launch {
            if (isCloudAuthenticated) {
                val res = repository.archiveTask(actor, currentTask)
                if (res.isSuccess) {
                    clearTaskPendingCloudSync(updatedTask.id)
                }
            }
        }
    }

    private fun observeFirestoreCarryoverTasks() {
        viewModelScope.launch {
            combine(
                firestoreTasksFlow,
                _deletedTaskIds,
                _currentEpochDay
            ) { remoteTasks, deletedIds, todayEpochDay ->
                Triple(remoteTasks, deletedIds, todayEpochDay)
            }.collect { (remoteTasks, deletedIds, todayEpochDay) ->
                if (remoteTasks.isEmpty()) return@collect
                val currentLocalMap = _localTasks.value.associateBy { it.id }.toMutableMap()
                val movedTasksList = mutableListOf<TaskDocument>()
                var localChanged = false

                remoteTasks.forEach { rawRemote ->
                    val remote = sanitizeTaskLocationAndSubdivision(rawRemote)
                    if (remote.id.isNotBlank() &&
                        !CorporateSeedData.isLegacyFakeSeedTaskId(remote.id) &&
                        remote.id !in deletedIds
                    ) {
                        val existingLocal = currentLocalMap[remote.id]
                        val merged = if (existingLocal == null) {
                            remote
                        } else {
                            sanitizeTaskLocationAndSubdivision(mergeTaskRevisions(remote, existingLocal))
                        }
                        if (merged.shouldAutoCarryOverToToday(todayEpochDay)) {
                            val moved = merged.carryOverToDay(
                                targetEpochDay = todayEpochDay,
                                timestampText = nowText(),
                                actorName = "Автоперенос 23:59"
                            )
                            currentLocalMap[moved.id] = moved
                            markTaskPendingCloudSync(moved.id)
                            movedTasksList.add(moved)
                            localChanged = true
                        } else if (existingLocal != merged) {
                            currentLocalMap[merged.id] = merged
                            localChanged = true
                        }
                    }
                }

                if (localChanged) {
                    persistTasksLocally(currentLocalMap.values.toList())
                }
                if (movedTasksList.isNotEmpty() && isCloudAuthenticated) {
                    val actor = activeEmployee.value
                    val res = repository.runEndOfDayCarryover(
                        actor = actor,
                        tasks = movedTasksList,
                        currentEpochDay = todayEpochDay - 1L,
                        targetEpochDay = todayEpochDay
                    )
                    if (res.isSuccess) {
                        movedTasksList.forEach { clearTaskPendingCloudSync(it.id) }
                    }
                }
            }
        }
    }

    /**
     * Автоматический перенос после 23:59:
     * проверяет наступление нового календарного дня и автоматически переносит на текущий день
     * все назначенные задачи, по которым не отчитались до 23:59 (срок < todayEpochDay и статус
     * NEW, IN_PROGRESS, REJECTED или OVERDUE).
     */
    private fun processAutomaticMidnightCarryover() {
        val realToday = CorporateSeedData.currentDeviceEpochDay()
        val previousCurrentDay = _currentEpochDay.value
        if (realToday > previousCurrentDay) {
            _currentEpochDay.value = realToday
            if (_selectedCalendarEpochDay.value == previousCurrentDay) {
                _selectedCalendarEpochDay.value = realToday
            }
        }
        val targetToday = _currentEpochDay.value
        val currentLocal = _localTasks.value
        if (currentLocal.isEmpty()) return

        val movedTasksList = mutableListOf<TaskDocument>()
        val updatedList = currentLocal.map { t ->
            if (t.shouldAutoCarryOverToToday(targetToday)) {
                val moved = t.carryOverToDay(
                    targetEpochDay = targetToday,
                    timestampText = nowText(),
                    actorName = "Автоперенос 23:59"
                )
                markTaskPendingCloudSync(moved.id)
                movedTasksList.add(moved)
                moved
            } else {
                t
            }
        }

        if (movedTasksList.isNotEmpty()) {
            persistTasksLocally(updatedList)
            val nextRpg = RpgProgressionEngine.processCarryoverPenalties(
                state = _rpgState.value,
                movedTasks = movedTasksList,
                employees = availableEmployees.value,
                currentEpochDay = targetToday - 1L
            )
            persistRpgState(nextRpg)
            viewModelScope.launch {
                if (isCloudAuthenticated) {
                    val actor = activeEmployee.value
                    val res = repository.runEndOfDayCarryover(
                        actor = actor,
                        tasks = movedTasksList,
                        currentEpochDay = targetToday - 1L,
                        targetEpochDay = targetToday
                    )
                    if (res.isSuccess) {
                        movedTasksList.forEach { clearTaskPendingCloudSync(it.id) }
                    }
                }
            }
        }
    }

    fun triggerEndOfDayCarryover() {
        viewModelScope.launch {
            val actor = activeEmployee.value
            val allTasks = (tasksState.value as? UiState.Success)?.data ?: emptyList()
            val day = _currentEpochDay.value
            val nextDay = day + 1L
            var movedCount = 0
            val movedTasksList = mutableListOf<TaskDocument>()
            val updatedList = allTasks.map { t ->
                if (t.dueDateEpochDay <= day && t.taskStatus.isEligibleForCarryover) {
                    movedCount++
                    val moved = t.carryOverToDay(
                        targetEpochDay = nextDay,
                        timestampText = nowText(),
                        actorName = "Автоперенос"
                    )
                    markTaskPendingCloudSync(moved.id)
                    movedTasksList.add(moved)
                    moved
                } else {
                    t
                }
            }
            persistTasksLocally(updatedList)
            if (movedTasksList.isNotEmpty()) {
                val nextRpg = RpgProgressionEngine.processCarryoverPenalties(
                    state = _rpgState.value,
                    movedTasks = movedTasksList,
                    employees = availableEmployees.value,
                    currentEpochDay = day
                )
                persistRpgState(nextRpg)
            }
            if (isCloudAuthenticated && movedTasksList.isNotEmpty()) {
                val res = repository.runEndOfDayCarryover(
                    actor = actor,
                    tasks = movedTasksList,
                    currentEpochDay = day,
                    targetEpochDay = nextDay
                )
                if (res.isSuccess) {
                    movedTasksList.forEach { clearTaskPendingCloudSync(it.id) }
                }
            }
            _bannerMessage.value = if (movedCount > 0) {
                "Перенесено на следующий день невыполненных задач: $movedCount"
            } else {
                "Нет активных невыполненных задач для переноса"
            }
        }
    }

    fun upgradeRpgSkill(skillId: String) {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.upgradeSkill(_rpgState.value, actor, skillId)
        if (res.isSuccess) {
            persistRpgState(res.getOrThrow())
            val title = RpgProgressionEngine.skillCatalog.firstOrNull { it.id == skillId }?.titleRu ?: skillId
            _bannerMessage.value = "Навык «$title» улучшен"
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Не удалось улучшить навык"
        }
    }

    fun resetRpgSkillsForSeason() {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.resetSkillsForSeason(_rpgState.value, actor)
        if (res.isSuccess) {
            persistRpgState(res.getOrThrow())
            _bannerMessage.value = "Навыки сброшены в рамках текущего сезона"
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Сброс навыков недоступен"
        }
    }

    fun equipRpgInventoryItem(itemId: String) {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.purchaseOrEquipInventoryItem(_rpgState.value, actor, itemId)
        if (res.isSuccess) {
            val (nextState, msg) = res.getOrThrow()
            persistRpgState(nextState)
            _bannerMessage.value = msg
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Предмет пока закрыт"
        }
    }

    fun buyShopConsumable(consumable: com.example.domain.rpg.ShopConsumableType) {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.purchaseShopConsumable(_rpgState.value, actor, consumable)
        if (res.isSuccess) {
            val (nextState, msg) = res.getOrThrow()
            persistRpgState(nextState)
            _bannerMessage.value = msg
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Не удалось приобрести расходник"
        }
    }

    fun requestWorkPerk(perk: com.example.domain.rpg.WorkPerkType) {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.redeemWorkPerk(_rpgState.value, actor, perk)
        if (res.isSuccess) {
            val (nextState, msg) = res.getOrThrow()
            persistRpgState(nextState)
            _bannerMessage.value = msg
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Не удалось оформить привилегию"
        }
    }

    fun reviewWorkPerk(targetEmployeeId: String, redemptionId: String, approve: Boolean) {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.reviewWorkPerkRedemption(
            state = _rpgState.value,
            reviewer = actor,
            targetEmployeeId = targetEmployeeId,
            redemptionId = redemptionId,
            approve = approve
        )
        if (res.isSuccess) {
            val (nextState, msg) = res.getOrThrow()
            persistRpgState(nextState)
            _bannerMessage.value = msg
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Ошибка согласования купона"
        }
    }

    fun sendPeerSupportGift(recipient: CorporateEmployee) {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.sendPeerSupportGift(_rpgState.value, actor, recipient)
        if (res.isSuccess) {
            val (nextState, msg) = res.getOrThrow()
            persistRpgState(nextState)
            _bannerMessage.value = msg
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Не удалось отправить подарок"
        }
    }

    fun contributeSiteTotem(amountCoins: Int = 100) {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.contributeToSiteTotem(_rpgState.value, actor, amountCoins)
        if (res.isSuccess) {
            val (nextState, msg) = res.getOrThrow()
            persistRpgState(nextState)
            _bannerMessage.value = msg
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Не удалось внести вклад в Тотем"
        }
    }

    fun openMysteryBox() {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.openEngineerMysteryBox(_rpgState.value, actor)
        if (res.isSuccess) {
            val (nextState, msg) = res.getOrThrow()
            persistRpgState(nextState)
            _bannerMessage.value = msg
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Не удалось открыть Ящик ЗИП"
        }
    }

    fun updateShopPriceByAdmin(categoryKey: String, itemId: String, newPriceCoins: Int) {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.updateSingleShopPriceByAdmin(
            state = _rpgState.value,
            actor = actor,
            categoryKey = categoryKey,
            itemId = itemId,
            newPriceCoins = newPriceCoins
        )
        if (res.isSuccess) {
            val (nextState, msg) = res.getOrThrow()
            persistRpgState(nextState)
            appendLocalAudit(
                actor = actor,
                actionType = "RPG_SHOP_PRICE_UPDATE",
                targetType = categoryKey,
                targetId = itemId,
                details = msg
            )
            _bannerMessage.value = msg
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Ошибка изменения стоимости"
        }
    }

    fun resetShopPricesByAdmin() {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.resetAllShopPricesByAdmin(_rpgState.value, actor)
        if (res.isSuccess) {
            val (nextState, msg) = res.getOrThrow()
            persistRpgState(nextState)
            appendLocalAudit(
                actor = actor,
                actionType = "RPG_SHOP_PRICE_RESET",
                targetType = "SHOP",
                targetId = "all_prices",
                details = msg
            )
            _bannerMessage.value = msg
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Ошибка сброса цен"
        }
    }

    fun createOrUpdateCustomQuestByAdmin(
        titleRu: String,
        descriptionRu: String,
        cadence: com.example.domain.rpg.QuestCadence,
        metricType: com.example.domain.rpg.QuestMetricType,
        targetCount: Int,
        xpReward: Int,
        coinsReward: Int,
        reputationReward: Int,
        minRoleWeight: Int
    ) {
        val actor = activeEmployee.value
        val (nextState, msg) = RpgProgressionEngine.createOrUpdateCustomQuestByAdmin(
            state = _rpgState.value,
            actor = actor,
            titleRu = titleRu,
            descriptionRu = descriptionRu,
            cadence = cadence,
            metricType = metricType,
            targetCount = targetCount,
            xpReward = xpReward,
            coinsReward = coinsReward,
            reputationReward = reputationReward,
            minRoleWeight = minRoleWeight
        )
        persistRpgState(nextState)
        appendLocalAudit(
            actor = actor,
            actionType = "RPG_CUSTOM_QUEST_CREATE",
            targetType = "QUEST",
            targetId = titleRu.take(32),
            details = msg
        )
        _bannerMessage.value = msg
    }

    fun deleteCustomQuestByAdmin(questId: String) {
        val actor = activeEmployee.value
        val (nextState, msg) = RpgProgressionEngine.deleteCustomQuestByAdmin(
            state = _rpgState.value,
            actor = actor,
            questId = questId
        )
        persistRpgState(nextState)
        _bannerMessage.value = msg
    }

    fun updateTaskPhotoStageTag(task: TaskDocument, photoId: String, stage: PhotoReportStage) {
        val currentTask = findTaskById(task.id) ?: task
        val decoded = currentTask.decodedPhotos()
        val updatedPhotos = decoded.map { ph ->
            if (ph.id == photoId) ph.withStageTag(stage) else ph
        }.map { it.encode() }
        val updatedTask = currentTask.copy(photoItems = updatedPhotos).withUpdatedRevision()
        markTaskPendingCloudSync(updatedTask.id)
        upsertLocalTask(updatedTask)
        _bannerMessage.value = "Фото помечено как «${stage.titleRu}»"
        viewModelScope.launch {
            if (isCloudAuthenticated) {
                val res = repository.upsertTaskInFirestore(updatedTask)
                if (res.isSuccess) clearTaskPendingCloudSync(updatedTask.id)
            }
        }
    }

    fun addEquipmentDefect(
        equipmentNode: String,
        serviceTag: String,
        title: String,
        description: String,
        requiredZip: String,
        priority: TaskPriority,
        sourceTask: TaskDocument? = null,
        sendToBoardImmediately: Boolean = true,
        convertToTomorrowTaskImmediately: Boolean = false,
        photoItems: List<String> = emptyList(),
        checklistItems: List<String> = emptyList()
    ) {
        val actor = activeEmployee.value
        val normalizedBeforePhotos = photoItems.map { raw ->
            val decoded = PhotoReportItem.decode(raw)
            if (decoded.detectedStage == PhotoReportStage.BEFORE) {
                raw
            } else {
                decoded.withStageTag(PhotoReportStage.BEFORE).encode()
            }
        }
        val firstPhotoUri = normalizedBeforePhotos.firstOrNull()?.let { PhotoReportItem.decode(it).uriString }.orEmpty()
        val newEntry = EquipmentDefectEntry(
            id = "def_${System.currentTimeMillis()}_${(100..999).random()}",
            equipmentNode = equipmentNode.trim().ifBlank { "Узел оборудования" },
            serviceTag = serviceTag.trim().ifBlank { "УЭСАиТМ" },
            siteName = actor.siteName.ifBlank { _siteName.value },
            title = title.trim().ifBlank { "Замечание по оборудованию" },
            description = description.trim(),
            requiredZip = requiredZip.trim(),
            priority = priority.code,
            status = EquipmentDefectStatus.OPEN,
            reportedById = actor.id,
            reportedByName = actor.shortName,
            reportedEpochDay = _currentEpochDay.value,
            sourceTaskId = sourceTask?.id.orEmpty(),
            sourceTaskTitle = sourceTask?.title.orEmpty(),
            photoUri = firstPhotoUri,
            photoItems = normalizedBeforePhotos,
            checklistItems = checklistItems,
            createdAtText = nowText()
        )
        val updatedList = listOf(newEntry) + _defectJournal.value
        persistDefectJournal(updatedList)
        appendLocalAudit(
            actor = actor,
            actionType = "DEFECT_REPORTED",
            targetType = "EQUIPMENT",
            targetId = newEntry.id,
            details = "Зафиксирован дефект [${newEntry.equipmentNode}]: ${newEntry.title}"
        )
        when {
            convertToTomorrowTaskImmediately && actor.role.isAdminOrHead -> {
                convertDefectToTomorrowTask(newEntry, actor)
            }
            sendToBoardImmediately -> {
                sendDefectToTaskBoard(newEntry)
            }
            else -> {
                _bannerMessage.value = "Дефект по узлу «${newEntry.equipmentNode}» добавлен в Журнал дефектов и ЗИП"
            }
        }
    }

    fun sendDefectToTaskBoard(defect: EquipmentDefectEntry) {
        val boardDraft = defect.toTaskBoardDraft(
            targetEpochDay = _currentEpochDay.value,
            overrideSiteName = defect.siteName.ifBlank { _siteName.value }
        )
        createNewTask(boardDraft)
        val updatedList = _defectJournal.value.map { entry ->
            if (entry.id == defect.id) {
                entry.copy(
                    status = EquipmentDefectStatus.ON_BOARD,
                    linkedPlanTaskId = "board_${_currentEpochDay.value}_${defect.id.takeLast(6)}"
                )
            } else {
                entry
            }
        }
        persistDefectJournal(updatedList)
        _bannerMessage.value = "Дефект «${defect.equipmentNode}» отправлен на Доску заданий участка (${defect.serviceTag})"
    }

    fun convertDefectToTomorrowTask(
        defect: EquipmentDefectEntry,
        targetAssignee: CorporateEmployee = activeEmployee.value
    ) {
        if (!activeEmployee.value.role.isAdminOrHead) {
            _bannerMessage.value = "Определять дефекты в план работ и назначать исполнителя может только Администратор"
            return
        }
        val tomorrowEpochDay = _currentEpochDay.value + 1L
        val draft = defect.toScheduledTaskDraft(
            targetEpochDay = tomorrowEpochDay,
            assignee = targetAssignee,
            siteName = targetAssignee.siteName.ifBlank { _siteName.value }
        )
        createNewTask(draft)
        val updatedList = _defectJournal.value.map { entry ->
            if (entry.id == defect.id) {
                entry.copy(
                    status = EquipmentDefectStatus.IN_PLAN,
                    linkedPlanTaskId = "plan_${tomorrowEpochDay}_${defect.id.takeLast(6)}"
                )
            } else {
                entry
            }
        }
        persistDefectJournal(updatedList)
        _bannerMessage.value = "Дефект «${defect.equipmentNode}» переведён в план на завтра (${targetAssignee.shortName})"
    }

    fun claimTaskFromBoard(task: TaskDocument) {
        val currentTask = findTaskById(task.id) ?: task
        val actor = activeEmployee.value
        if (!currentTask.isAvailableOnBoardForEmployee(actor, availableEmployees.value)) {
            _bannerMessage.value = "Это задание относится к другому участку (${currentTask.boardTargetSiteLabel})"
            return
        }
        val historyEntry = StatusHistoryEntry(
            timestampText = nowText(),
            actorName = actor.shortName,
            statusCode = TaskStatus.IN_PROGRESS.code,
            note = "Взял задание с Доски заданий участка и приступил к выполнению"
        ).encode()
        val claimedTask = currentTask
            .withoutTaskBoardTag()
            .copy(
                assigneeId = actor.id,
                assigneeName = actor.fullName,
                groupId = actor.groupId,
                groupName = CorporateSeedData.sanitizeSubdivisionName(actor.groupName, currentTask.groupName),
                siteId = actor.siteId,
                status = TaskStatus.IN_PROGRESS.code,
                historyItems = currentTask.historyItems + historyEntry
            )
            .withUpdatedAssignees(listOf(actor.id), listOf(actor.fullName))
            .withUpdatedRevision()

        markTaskPendingCloudSync(claimedTask.id)
        upsertLocalTask(claimedTask)
        appendLocalAudit(
            actor = actor,
            actionType = "CLAIM_BOARD_TASK",
            targetType = "TASK",
            targetId = claimedTask.id,
            details = "Сотрудник ${actor.shortName} взял с Доски заданий задачу «${claimedTask.title}» в работу"
        )
        _bannerMessage.value = "Вы взяли задание «${claimedTask.title}» в работу!"
        viewModelScope.launch {
            if (isCloudAuthenticated) {
                val res = repository.upsertTaskInFirestore(claimedTask)
                if (res.isSuccess) clearTaskPendingCloudSync(claimedTask.id)
            }
        }
    }

    fun adminAssignBoardTaskToPlan(
        task: TaskDocument,
        assigneeIds: List<String>,
        targetEpochDay: Long,
        deadlineTime: String
    ) {
        val currentTask = findTaskById(task.id) ?: task
        val actor = activeEmployee.value
        if (!actor.role.isAdminOrHead) {
            _bannerMessage.value = "Определять задания с доски в план работ и назначать исполнителя может только Администратор"
            return
        }
        val resolvedAssignees = resolveOrCreateEmployees(
            selectedIds = assigneeIds,
            customNamesRaw = ""
        ).ifEmpty { listOf(actor) }
        val primaryAssignee = resolvedAssignees.first()
        val allIds = resolvedAssignees.map { it.id }
        val allFullNames = resolvedAssignees.map { it.fullName }
        val allShortNames = resolvedAssignees.joinToString(", ") { it.shortName }
        val dateLabel = ReportDocumentGenerator.formatEpochDay(targetEpochDay)
        val historyEntry = StatusHistoryEntry(
            timestampText = nowText(),
            actorName = actor.shortName,
            statusCode = TaskStatus.NEW.code,
            note = "Администратор определил задание с Доски в план работ на $dateLabel (исп.: $allShortNames)"
        ).encode()

        val scheduledTask = currentTask
            .withoutTaskBoardTag()
            .copy(
                assigneeId = primaryAssignee.id,
                assigneeName = allFullNames.joinToString(", ").take(120),
                groupId = primaryAssignee.groupId,
                groupName = CorporateSeedData.sanitizeSubdivisionName(primaryAssignee.groupName, currentTask.groupName),
                siteId = primaryAssignee.siteId,
                dueDateEpochDay = targetEpochDay,
                deadlineTime = deadlineTime.ifBlank { currentTask.deadlineTime.ifBlank { "18:00" } },
                status = TaskStatus.NEW.code,
                historyItems = currentTask.historyItems + historyEntry
            )
            .withUpdatedAssignees(allIds, allFullNames)
            .withUpdatedRevision()

        markTaskPendingCloudSync(scheduledTask.id)
        upsertLocalTask(scheduledTask)
        appendLocalAudit(
            actor = actor,
            actionType = "ASSIGN_BOARD_TASK_TO_PLAN",
            targetType = "TASK",
            targetId = scheduledTask.id,
            details = "Администратор определил задание «${scheduledTask.title}» в план работ на $dateLabel (исп.: $allShortNames)"
        )
        _bannerMessage.value = "Задание «${scheduledTask.title}» определено в план работ на $dateLabel (исп.: $allShortNames)"
        viewModelScope.launch {
            if (isCloudAuthenticated) {
                val res = repository.upsertTaskInFirestore(scheduledTask)
                if (res.isSuccess) clearTaskPendingCloudSync(scheduledTask.id)
            }
        }
    }

    fun markEquipmentDefectResolved(defectId: String) {
        if (!activeEmployee.value.role.isAdminOrHead) {
            _bannerMessage.value = "Закрытие дефекта из журнала напрямую доступно только Администратору"
            return
        }
        val updatedList = _defectJournal.value.map { entry ->
            if (entry.id == defectId) entry.copy(status = EquipmentDefectStatus.RESOLVED) else entry
        }
        persistDefectJournal(updatedList)
        _bannerMessage.value = "Дефект отмечен как устранённый"
    }

    fun deleteEquipmentDefect(defectId: String) {
        if (!activeEmployee.value.role.isAdminOrHead) {
            _bannerMessage.value = "Удаление записей дефектов доступно только Администратору"
            return
        }
        val updatedList = _defectJournal.value.filterNot { it.id == defectId }
        persistDefectJournal(updatedList)
        _bannerMessage.value = "Запись дефекта удалена из журнала"
    }

    fun useRpgStreakRecovery() {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.useStreakRecovery(_rpgState.value, actor, _currentEpochDay.value)
        if (res.isSuccess) {
            persistRpgState(res.getOrThrow())
            _bannerMessage.value = "Серия выполнения восстановлена!"
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Восстановление недоступно"
        }
    }

    fun activateRpgPrestige() {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.activatePrestige(_rpgState.value, actor)
        if (res.isSuccess) {
            persistRpgState(res.getOrThrow())
            appendLocalAudit(
                actor = actor,
                actionType = "RPG_PRESTIGE",
                targetType = "EMPLOYEE",
                targetId = actor.id,
                details = "${actor.fullName} активировал Престиж"
            )
            _bannerMessage.value = "Поздравляем! Активирован новый уровень Престижа"
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Престиж пока недоступен"
        }
    }

    fun setRpgLeaderboardPrivacy(privacy: LeaderboardPrivacy) {
        val actor = activeEmployee.value
        persistRpgState(RpgProgressionEngine.setLeaderboardPrivacy(_rpgState.value, actor.id, privacy))
        _bannerMessage.value = "Приватность рейтинга: ${privacy.titleRu}"
    }

    fun updateMyAvatar(avatarPresetId: String, customAvatarUri: String) {
        val actor = activeEmployee.value
        val result = RpgProgressionEngine.purchaseOrSelectAvatar(
            state = _rpgState.value,
            employee = actor,
            avatarPresetId = avatarPresetId,
            customAvatarUri = customAvatarUri,
            email = actor.email.ifBlank { currentUserEmail }
        )
        if (result.isSuccess) {
            val (updatedState, message) = result.getOrThrow()
            persistRpgState(updatedState)
            _bannerMessage.value = message
        } else {
            _bannerMessage.value = result.exceptionOrNull()?.localizedMessage
                ?: "Не удалось выбрать или купить аватар"
        }
    }

    fun adjustEmployeeRpgManually(
        targetEmployee: CorporateEmployee,
        xpDelta: Int,
        reputationDelta: Int,
        reason: String
    ) {
        val actor = activeEmployee.value
        val res = RpgProgressionEngine.adjustManually(
            state = _rpgState.value,
            actor = actor,
            target = targetEmployee,
            xpDelta = xpDelta,
            reputationDelta = reputationDelta,
            reason = reason
        )
        if (res.isSuccess) {
            persistRpgState(res.getOrThrow())
            appendLocalAudit(
                actor = actor,
                actionType = "RPG_MANUAL_ADJUSTMENT",
                targetType = "EMPLOYEE",
                targetId = targetEmployee.id,
                details = "Корректировка RPG для ${targetEmployee.shortName}: ${if (xpDelta >= 0) "+$xpDelta" else "$xpDelta"} XP, ${if (reputationDelta >= 0) "+$reputationDelta" else "$reputationDelta"} реп. Причина: $reason"
            )
            _bannerMessage.value = "Прогрессия ${targetEmployee.shortName} обновлена (${if (xpDelta >= 0) "+$xpDelta" else "$xpDelta"} XP)"
        } else {
            _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Ошибка корректировки"
        }
    }

    fun updateGamificationConfig(newConfig: GamificationConfig) {
        val actor = activeEmployee.value
        if (!RpgProgressionEngine.canAdjustProgression(actor)) {
            _bannerMessage.value = "Настройки геймификации доступны только Руководителю или Администратору"
            return
        }
        persistRpgState(_rpgState.value.copy(config = newConfig))
        appendLocalAudit(
            actor = actor,
            actionType = "RPG_CONFIG_UPDATE",
            targetType = "SETTINGS",
            targetId = "gamification_config",
            details = "Обновлены правила XP (Аварийный=${newConfig.ruleFor(com.example.data.model.TaskPriority.EMERGENCY).baseXp} XP, макс. ур.=${newConfig.maxLevel})"
        )
        _bannerMessage.value = "Правила начисления XP и прогрессии сохранены"
    }

    fun previewOrGenerateReport(
        context: Context,
        template: ReportTemplateDocument,
        sheetLayout: SheetLayout,
        exportFormat: ExportFormat,
        saveToHistory: Boolean,
        includePhotos: Boolean = true,
        targetEpochDay: Long? = null,
        startEpochDay: Long? = null,
        endEpochDay: Long? = null,
        contentScope: com.example.domain.reporting.ReportContentScope? = null
    ) {
        viewModelScope.launch {
            processAutomaticMidnightCarryover()
            val todayReal = CorporateSeedData.currentDeviceEpochDay()
            if (_currentEpochDay.value != todayReal) {
                _currentEpochDay.value = todayReal
            }
            val actor = activeEmployee.value
            val allTasks = (tasksState.value as? UiState.Success)?.data ?: emptyList()
            val day = targetEpochDay ?: _currentEpochDay.value
            val orgHeader = ReportDocumentGenerator.formatOrgHeader(
                organizationName = _organizationName.value,
                subdivisionName = actor.groupName,
                siteName = actor.siteName.ifBlank { _siteName.value }
            )
            val resolvedName = ReportDocumentGenerator.resolveTemplateDisplayName(
                template = template,
                currentEpochDay = day,
                startEpochDay = startEpochDay,
                endEpochDay = endEpochDay,
                contentScope = contentScope
            )
            val normalizedTemplate = template.copy(
                name = resolvedName,
                orgHeader = orgHeader
            )
            val result = runCatching {
                if (includePhotos && isCloudAuthenticated) {
                    var hydratedTotal = 0
                    allTasks.forEach { task ->
                        if (task.photoItems.isNotEmpty()) {
                            hydratedTotal += hydrateMissingTaskPhotosBlocking(task, forceRefresh = false)
                        }
                    }
                    if (hydratedTotal > 0) {
                        _cloudPhotoCacheVersion.value = _cloudPhotoCacheVersion.value + 1
                    }
                }
                withContext(Dispatchers.IO) {
                    ReportDocumentGenerator.generateAndSaveDocument(
                        context = context,
                        actor = actor,
                        template = normalizedTemplate,
                        allTasks = allTasks,
                        currentEpochDay = day,
                        overrideLayout = sheetLayout,
                        overrideFormat = exportFormat,
                        includePhotos = includePhotos,
                        saveToDownloads = saveToHistory,
                        allEmployees = availableEmployees.value,
                        rpgState = _rpgState.value,
                        startEpochDay = startEpochDay,
                        endEpochDay = endEpochDay,
                        contentScope = contentScope
                    )
                }
            }
            if (result.isSuccess) {
                val generated = result.getOrThrow()
                _activeReportPreview.value = generated
                if (saveToHistory) {
                    val rowCount = generated.sheets.sumOf { it.rows.size }.toLong()
                    val record = GeneratedReportDocument(
                        id = "rep_${System.currentTimeMillis()}",
                        userId = effectiveUserId,
                        templateId = template.id.ifBlank { "tpl_custom" },
                        templateName = "${normalizedTemplate.name} (${if (generated.includePhotos) "с фото" else "без фото"})",
                        reportType = template.reportType,
                        authorName = actor.fullName,
                        periodLabel = generated.periodLabel,
                        sheetLayout = generated.sheetLayout.code,
                        exportFormat = exportFormat.code,
                        filePath = generated.file.absolutePath,
                        summaryText = generated.summaryText,
                        recipients = listOf("Руководитель"),
                        filterSummary = generated.roleScopeLabel,
                        rowCount = rowCount,
                        createdAt = Timestamp.now()
                    )
                    _localGeneratedReports.value = listOf(record) + _localGeneratedReports.value
                    if (isCloudAuthenticated) {
                        repository.recordGeneratedReport(actor, record)
                    }
                    _bannerMessage.value = "Скачано в папку «Загрузки» телефона: ${generated.file.name}"
                }
            } else {
                _bannerMessage.value = result.exceptionOrNull()?.localizedMessage ?: "Ошибка формирования отчёта"
            }
        }
    }

    fun saveCustomTemplate(template: ReportTemplateDocument) {
        viewModelScope.launch {
            val actor = activeEmployee.value
            _localTemplates.value = listOf(template) + _localTemplates.value.filterNot { it.id == template.id }
            if (isCloudAuthenticated) {
                repository.saveReportTemplate(actor, template)
            }
            _bannerMessage.value = "Шаблон «${template.name}» сохранён"
        }
    }

    private fun appendLocalAudit(
        actor: CorporateEmployee,
        actionType: String,
        targetType: String,
        targetId: String,
        details: String
    ) {
        val log = AuditLogDocument(
            id = "audit_${System.currentTimeMillis()}",
            userId = effectiveUserId,
            actorId = actor.id,
            actorName = actor.fullName,
            actorRole = actor.role.code,
            actionType = actionType,
            targetType = targetType,
            targetId = targetId,
            details = details,
            createdAt = Timestamp.now()
        )
        _localAuditLogs.value = listOf(log) + _localAuditLogs.value
    }

    private fun nowText(): String =
        SimpleDateFormat("dd.MM HH:mm", Locale.forLanguageTag("ru")).format(Date())

    enum class TaskNotificationType {
        REPORT_SUBMITTED,
        TASK_APPROVED,
        TASK_REJECTED,
        TASK_ASSIGNED
    }

    data class TaskNotificationEvent(
        val eventKey: String,
        val taskId: String,
        val type: TaskNotificationType,
        val title: String,
        val body: String
    )

    data class TaskNotificationEvaluation(
        val eventsToNotify: List<TaskNotificationEvent>,
        val keysToMarkSeen: Set<String>
    )

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5000L

        /**
         * Разрешает конфликт между облачной [remoteTask] и локальной [localTask] версиями задачи:
         * - Если локальная задача НЕ ожидает отправки в облако ([isLocalPendingCloudSync] == false),
         *   но в облаке статус задачи изменился (например, сдан отчёт ON_REVIEW, задача утверждена APPROVED
         *   или возвращена на доработку REJECTED), приоритет всегда отдаётся облачному статусу, даже если
         *   локальный revisionTimestamp был увеличен автопереносом или локальным кэшем.
         * - Более высокий статус жизненного цикла (ON_REVIEW, APPROVED, ARCHIVED, CANCELLED) из облака
         *   защищён от перезаписи устаревшим локальным статусом.
         */
        fun resolveMergedTaskRevision(
            remoteTask: TaskDocument,
            localTask: TaskDocument,
            isLocalPendingCloudSync: Boolean,
            mergedPhotos: List<String> = remoteTask.photoItems.ifEmpty { localTask.photoItems }
        ): TaskDocument {
            val remoteStatus = remoteTask.taskStatus
            val localStatus = localTask.taskStatus

            // 1. Если локальных несохранённых правок нет, а в облаке статус или история обновились — берём облачную версию
            if (!isLocalPendingCloudSync && remoteStatus != localStatus) {
                return remoteTask.copy(photoItems = mergedPhotos)
            }

            // 2. Если в облаке задача уже принята (APPROVED) или архивирована (ARCHIVED),
            // а локально она ещё висит в ON_REVIEW / IN_PROGRESS / NEW — всегда побеждает принятый статус из облака
            if ((remoteStatus == TaskStatus.APPROVED || remoteStatus == TaskStatus.ARCHIVED) &&
                localStatus != TaskStatus.APPROVED &&
                localStatus != TaskStatus.ARCHIVED &&
                localStatus != TaskStatus.CANCELLED
            ) {
                return remoteTask.copy(photoItems = mergedPhotos)
            }

            // 3. Если в облаке сдан отчёт на проверку (ON_REVIEW), а локально задача в NEW / IN_PROGRESS / OVERDUE
            // (например, локально сработал автоперенос 23:59), отчёт на проверку из облака не должен теряться
            if (remoteStatus == TaskStatus.ON_REVIEW &&
                (localStatus == TaskStatus.NEW || localStatus == TaskStatus.IN_PROGRESS || localStatus == TaskStatus.OVERDUE)
            ) {
                return remoteTask.copy(photoItems = mergedPhotos)
            }

            // 4. Если в облаке отчёт отклонён руководителем (REJECTED) с причиной отклонения,
            // а локально задача всё ещё висит в ON_REVIEW (и не находится в процессе повторной отправки)
            if (!isLocalPendingCloudSync &&
                remoteStatus == TaskStatus.REJECTED &&
                localStatus == TaskStatus.ON_REVIEW
            ) {
                return remoteTask.copy(photoItems = mergedPhotos)
            }

            val remoteRev = remoteTask.revisionTimestamp
            val localRev = localTask.revisionTimestamp

            if (isLocalPendingCloudSync && localRev >= remoteRev) {
                return localTask.copy(photoItems = mergedPhotos)
            }
            if (remoteRev > localRev) {
                return remoteTask.copy(photoItems = mergedPhotos)
            }
            if (localRev > remoteRev) {
                // Локальная ревизия новее, но не помечена как pending: проверяем, не отстаёт ли её статус от облака
                if (remoteTask.statusLifecycleRank > localTask.statusLifecycleRank) {
                    return remoteTask.copy(photoItems = mergedPhotos)
                }
                return localTask.copy(photoItems = mergedPhotos)
            }

            val remoteHasB64 = remoteTask.photoItems.any { PhotoCaptureUtils.hasInlineBase64(it) }
            val localHasB64 = localTask.photoItems.any { PhotoCaptureUtils.hasInlineBase64(it) }
            val remoteWeight = remoteTask.statusLifecycleRank * 30 +
                remoteTask.carryoverCount.toInt() * 15 +
                remoteTask.historyItems.size * 10 +
                remoteTask.photoItems.size * 5 +
                remoteTask.commentItems.size * 2 +
                (if (remoteHasB64) 4 else 0)
            val localWeight = localTask.statusLifecycleRank * 30 +
                localTask.carryoverCount.toInt() * 15 +
                localTask.historyItems.size * 10 +
                localTask.photoItems.size * 5 +
                localTask.commentItems.size * 2 +
                (if (localHasB64) 4 else 0)
            val winner = when {
                remoteWeight > localWeight -> remoteTask
                localWeight > remoteWeight -> localTask
                remoteTask.statusLifecycleRank >= localTask.statusLifecycleRank -> remoteTask
                else -> localTask
            }
            return winner.copy(photoItems = mergedPhotos)
        }

        fun taskEventKeyNew(taskId: String): String = "new|$taskId"

        fun taskEventKeyReportSubmitted(task: TaskDocument): String =
            "rev|${task.id}|${task.status}|${task.historyItems.size}|${task.photoItems.size}"

        fun taskEventKeyApproved(task: TaskDocument): String =
            "app|${task.id}|${task.historyItems.size}"

        fun taskEventKeyRejected(task: TaskDocument): String =
            "rej|${task.id}|${task.historyItems.size}"

        /**
         * Чистая функция вычисления новых телефонных уведомлений по задачам и отчётам:
         * - Руководителю / ИТР / Создателю при сдаче отчёта о выполнении (в том числе с фото)
         * - Исполнителю / Создателю при принятии отчёта
         * - Исполнителю при отклонении задания с причиной
         * - Исполнителю при назначении нового задания другим пользователем
         */
        fun computePendingTaskNotifications(
            tasks: List<TaskDocument>,
            currentEmployee: CorporateEmployee,
            employees: List<CorporateEmployee>,
            seenEventKeys: Set<String>,
            isBaselineReady: Boolean
        ): TaskNotificationEvaluation {
            val eventsToNotify = mutableListOf<TaskNotificationEvent>()
            val keysToMarkSeen = mutableSetOf<String>()
            val shortLower = currentEmployee.shortName.trim().lowercase()
            val fullLower = currentEmployee.fullName.trim().lowercase()

            tasks.forEach { task ->
                val lastActor = task.decodedHistory().lastOrNull()?.actorName.orEmpty().trim().lowercase()
                val isLastActorMe = lastActor.isNotBlank() &&
                    (lastActor == shortLower || lastActor == fullLower)
                val status = task.taskStatus
                val isAssignedToMe = task.isAssignedToEmployee(currentEmployee)
                val isCreator = task.isCreatedBy(currentEmployee)

                // 1. Отчёт о выполнении задачи (ON_REVIEW или завершение без обязательной приёмки)
                val isCompletedReport = status == TaskStatus.ON_REVIEW ||
                    (status == TaskStatus.APPROVED && !task.requiresApproval)
                val isSupervisorForTask = task.canBeApprovedBy(currentEmployee, employees) ||
                    isCreator ||
                    currentEmployee.role.isAdminOrHead
                if (isCompletedReport && isSupervisorForTask) {
                    val revKey = taskEventKeyReportSubmitted(task)
                    if (revKey !in seenEventKeys) {
                        keysToMarkSeen.add(revKey)
                        if (!isLastActorMe) {
                            val photoCount = task.photoItems.size
                            val title = if (photoCount > 0) {
                                "Отчёт с фото о выполнении задачи"
                            } else {
                                "Отчёт о выполнении задачи"
                            }
                            val pct = task.completionPercent()
                            val photoSuffix = if (photoCount > 0) " • Фото: $photoCount шт." else ""
                            val body = "«${task.title}» — ${task.assigneeName} ($pct%)$photoSuffix"
                            eventsToNotify.add(
                                TaskNotificationEvent(
                                    eventKey = revKey,
                                    taskId = task.id,
                                    type = TaskNotificationType.REPORT_SUBMITTED,
                                    title = title,
                                    body = body
                                )
                            )
                        }
                    }
                }

                // 2. Отчёт принят и подтверждён руководителем / ИТР
                if (status == TaskStatus.APPROVED && task.requiresApproval && (isAssignedToMe || isCreator)) {
                    val appKey = taskEventKeyApproved(task)
                    if (appKey !in seenEventKeys) {
                        keysToMarkSeen.add(appKey)
                        if (!isLastActorMe) {
                            val approver = task.approvedByName?.takeIf { it.isNotBlank() } ?: "руководитель"
                            eventsToNotify.add(
                                TaskNotificationEvent(
                                    eventKey = appKey,
                                    taskId = task.id,
                                    type = TaskNotificationType.TASK_APPROVED,
                                    title = "Отчёт по задаче принят",
                                    body = "«${task.title}» — подтвердил(а) $approver"
                                )
                            )
                        }
                    }
                }

                // 3. Задание отклонено на доработку
                if (status == TaskStatus.REJECTED && isAssignedToMe) {
                    val rejKey = taskEventKeyRejected(task)
                    if (rejKey !in seenEventKeys) {
                        keysToMarkSeen.add(rejKey)
                        if (!isLastActorMe) {
                            val reasonText = task.rejectionReason?.takeIf { it.isNotBlank() }
                                ?: "откройте карточку для просмотра комментария"
                            eventsToNotify.add(
                                TaskNotificationEvent(
                                    eventKey = rejKey,
                                    taskId = task.id,
                                    type = TaskNotificationType.TASK_REJECTED,
                                    title = "Задание отклонено на доработку",
                                    body = "«${task.title}» — $reasonText"
                                )
                            )
                        }
                    }
                }

                // 4. Назначено новое задание от другого сотрудника
                if ((status == TaskStatus.NEW || status == TaskStatus.IN_PROGRESS) && isAssignedToMe && !isCreator) {
                    val newKey = taskEventKeyNew(task.id)
                    if (newKey !in seenEventKeys) {
                        keysToMarkSeen.add(newKey)
                        if (!isLastActorMe) {
                            val fromName = task.creatorName.ifBlank { "руководитель" }
                            eventsToNotify.add(
                                TaskNotificationEvent(
                                    eventKey = newKey,
                                    taskId = task.id,
                                    type = TaskNotificationType.TASK_ASSIGNED,
                                    title = "Новое задание",
                                    body = "«${task.title}» от $fromName • срок до ${task.deadlineTime}"
                                )
                            )
                        }
                    }
                }
            }

            return TaskNotificationEvaluation(
                eventsToNotify = eventsToNotify,
                keysToMarkSeen = keysToMarkSeen
            )
        }
    }
}
