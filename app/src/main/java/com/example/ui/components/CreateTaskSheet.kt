package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CorporateEmployee
import com.example.data.model.CorporateRole
import com.example.data.model.RecurrenceRule
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskDocument
import com.example.data.model.TaskDraft
import com.example.data.model.TaskPriority
import com.example.data.seed.CorporateSeedData
import com.example.domain.reporting.ReportDocumentGenerator
import com.example.ui.theme.LocalAppThemeTokens
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private data class CreateTaskInitialValues(
    val title: String,
    val description: String,
    val initialAssigneeIds: List<String>,
    val useCustomAssigneeName: Boolean,
    val customAssigneeName: String,
    val resolvedInitialDueDay: Long,
    val initialMonthOffset: Int,
    val selectedPriority: TaskPriority,
    val useTimeRange: Boolean,
    val startTime: String,
    val endTime: String,
    val requiresPhoto: Boolean,
    val minPhotoCountText: String,
    val initialEditSubtasks: List<SubtaskItem>,
    val hasVolumeRequirement: Boolean,
    val targetVolumeText: String,
    val selectedUnit: String,
    val isCustomUnitSelected: Boolean,
    val customUnitText: String,
    val requiresApproval: Boolean,
    val selectedRecurrence: RecurrenceRule,
    val geoLocation: String,
    val showMoreOptions: Boolean,
    val hasRecurrenceSeries: Boolean
)

private fun parseInitialStartAndEndTime(rawDeadlineTime: String): Triple<Boolean, String, String> {
    val clean = rawDeadlineTime.trim()
    val parts = clean.split("–", "-").map { it.trim() }.filter { it.isNotBlank() }
    return if (parts.size >= 2) {
        Triple(true, parts.first().take(5), parts.last().take(5))
    } else {
        Triple(true, "08:00", clean.ifBlank { "18:00" }.take(5))
    }
}

private fun shiftTimeByMinutes(timeText: String, deltaMinutes: Int, fallback: String): String {
    val parts = timeText.trim().split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull()
    val minute = parts.getOrNull(1)?.toIntOrNull()
    if (hour == null || minute == null) return fallback
    val total = ((hour * 60 + minute + deltaMinutes) % (24 * 60) + (24 * 60)) % (24 * 60)
    val h = total / 60
    val m = total % 60
    return String.format(Locale.US, "%02d:%02d", h, m)
}

private fun computeCreateTaskInitialValues(
    editingTask: TaskDocument?,
    activeEmployee: CorporateEmployee,
    assignees: List<CorporateEmployee>,
    currentEpochDay: Long,
    initialDueDateEpochDay: Long,
    defaultSiteName: String
): CreateTaskInitialValues {
    val fallbackAssigneeId = assignees.first().id
    if (editingTask == null) {
        val baseYm = YearMonth.from(LocalDate.ofEpochDay(currentEpochDay))
        val targetYm = YearMonth.from(LocalDate.ofEpochDay(initialDueDateEpochDay))
        val monthOffset = ChronoUnit.MONTHS.between(baseYm, targetYm).toInt()
        return CreateTaskInitialValues(
            title = "",
            description = "",
            initialAssigneeIds = listOf(fallbackAssigneeId),
            useCustomAssigneeName = false,
            customAssigneeName = "",
            resolvedInitialDueDay = initialDueDateEpochDay,
            initialMonthOffset = monthOffset,
            selectedPriority = TaskPriority.MEDIUM,
            useTimeRange = true,
            startTime = "08:00",
            endTime = "18:00",
            requiresPhoto = false,
            minPhotoCountText = "1",
            initialEditSubtasks = emptyList(),
            hasVolumeRequirement = false,
            targetVolumeText = "",
            selectedUnit = "шт",
            isCustomUnitSelected = false,
            customUnitText = "",
            requiresApproval = true,
            selectedRecurrence = RecurrenceRule.NONE,
            geoLocation = CorporateSeedData.sanitizeSiteOrLocation(
                raw = defaultSiteName,
                fallbackSite = activeEmployee.siteName,
                fallbackSubdivision = activeEmployee.groupName
            ),
            showMoreOptions = false,
            hasRecurrenceSeries = false
        )
    }

    val matchedIds = assignees.filter { editingTask.isAssignedToEmployee(it) }.map { it.id }
    val useCustomName = matchedIds.isEmpty() && editingTask.assigneeName.isNotBlank()
    val customName = if (matchedIds.isEmpty()) editingTask.assigneeName else ""
    val dueDay = editingTask.dueDateEpochDay
    val baseYm = YearMonth.from(LocalDate.ofEpochDay(currentEpochDay))
    val targetYm = YearMonth.from(LocalDate.ofEpochDay(dueDay))
    val monthOffset = ChronoUnit.MONTHS.between(baseYm, targetYm).toInt()

    val subtasks = editingTask.decodedSubtasks()
    val hasSingleVol = subtasks.isEmpty() && editingTask.effectiveTargetVolume > 0.0
    val editUnit = editingTask.effectiveVolumeUnit.ifBlank { "шт" }
    val isStdUnit = editUnit in STANDARD_VOLUME_UNITS
    val rawTime = editingTask.deadlineTime.ifBlank { "18:00" }
    val hasExplicitRange = rawTime.contains("–") || rawTime.contains("-")
    val (_, parsedStart, parsedEnd) = parseInitialStartAndEndTime(rawTime)

    return CreateTaskInitialValues(
        title = editingTask.title,
        description = editingTask.description,
        initialAssigneeIds = matchedIds.ifEmpty { listOf(fallbackAssigneeId) }.distinct(),
        useCustomAssigneeName = useCustomName,
        customAssigneeName = customName,
        resolvedInitialDueDay = dueDay,
        initialMonthOffset = monthOffset,
        selectedPriority = editingTask.taskPriority,
        useTimeRange = hasExplicitRange,
        startTime = if (hasExplicitRange) parsedStart else "08:00",
        endTime = parsedEnd,
        requiresPhoto = editingTask.requiresPhotoReport,
        minPhotoCountText = editingTask.minPhotoCount.toInt().coerceAtLeast(1).toString(),
        initialEditSubtasks = subtasks,
        hasVolumeRequirement = hasSingleVol,
        targetVolumeText = if (hasSingleVol) {
            SubtaskItem.formatVolumeNumber(editingTask.effectiveTargetVolume)
        } else {
            ""
        },
        selectedUnit = if (isStdUnit) editUnit else "шт",
        isCustomUnitSelected = !isStdUnit,
        customUnitText = if (!isStdUnit) editUnit else "",
        requiresApproval = editingTask.requiresApproval,
        selectedRecurrence = editingTask.recurrence,
        geoLocation = CorporateSeedData.sanitizeSiteOrLocation(
            raw = editingTask.geoLocation,
            fallbackSite = activeEmployee.siteName.ifBlank { defaultSiteName },
            fallbackSubdivision = activeEmployee.groupName
        ),
        showMoreOptions = editingTask.description.isNotBlank() ||
            editingTask.recurrence != RecurrenceRule.NONE ||
            editingTask.recurrenceSeriesId != null,
        hasRecurrenceSeries = editingTask.recurrenceSeriesId != null
    )
}

/**
 * Защищённая карточка создания и редактирования задачи:
 * - Не сбрасывается при случайном свайпе вниз (использует защищённый Dialog с вертикальной прокруткой внутри).
 * - Нажатие системной кнопки «Назад» сначала сворачивает открытые вложенные списки/календарь,
 *   а при наличии введённого черновика запрашивает подтверждение перед выходом.
 * - Поддерживает установку интервала времени выполнения «со скольки до скольки» (с ЧЧ:ММ до ЧЧ:ММ) или дедлайна «до ЧЧ:ММ».
 * - Позволяет включить/отключить фотоотчёт в 1 касание прямо на главной карточке без перехода в подменю.
 * - Содержит явный, всегда видимый блок «Контрольный чек-лист и объём работ».
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateTaskDialog(
    activeEmployee: CorporateEmployee,
    availableEmployees: List<CorporateEmployee> = listOf(activeEmployee),
    existingTasks: List<TaskDocument> = emptyList(),
    currentEpochDay: Long,
    initialDueDateEpochDay: Long = currentEpochDay,
    editingTask: TaskDocument? = null,
    defaultSiteName: String = activeEmployee.siteName,
    availableSites: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onCreate: (TaskDraft) -> Unit
) {
    val tokens = LocalAppThemeTokens.current
    val editTaskId = editingTask?.id
    val isEditMode = editingTask != null

    var itrAssigneeFilterBySubdivision by remember(editTaskId) {
        mutableStateOf(activeEmployee.role == CorporateRole.ITR && !isEditMode)
    }
    val assignees = remember(availableEmployees, activeEmployee, itrAssigneeFilterBySubdivision) {
        if (!activeEmployee.role.canAssignToOtherEmployees()) {
            listOf(activeEmployee)
        } else {
            val candidates = availableEmployees
                .filter { activeEmployee.role.canAssignTo(it.role) }
                .ifEmpty { listOf(activeEmployee) }

            if (activeEmployee.role == CorporateRole.ITR && itrAssigneeFilterBySubdivision) {
                val myGroup = candidates.filter {
                    it.groupId == activeEmployee.groupId ||
                        (it.groupName.isNotBlank() && it.groupName.equals(activeEmployee.groupName, ignoreCase = true)) ||
                        it.id == activeEmployee.id
                }
                myGroup.ifEmpty { candidates }
            } else {
                candidates.sortedWith(
                    compareByDescending<CorporateEmployee> {
                        it.groupId == activeEmployee.groupId ||
                            (it.groupName.isNotBlank() && it.groupName.equals(activeEmployee.groupName, ignoreCase = true))
                    }.thenBy { it.fullName }
                )
            }
        }
    }

    val initialValues = remember(
        editTaskId,
        assignees,
        currentEpochDay,
        initialDueDateEpochDay,
        activeEmployee.siteName,
        defaultSiteName
    ) {
        computeCreateTaskInitialValues(
            editingTask = editingTask,
            activeEmployee = activeEmployee,
            assignees = assignees,
            currentEpochDay = currentEpochDay,
            initialDueDateEpochDay = initialDueDateEpochDay,
            defaultSiteName = defaultSiteName
        )
    }

    var title by remember(editTaskId) { mutableStateOf(initialValues.title) }
    var description by remember(editTaskId) { mutableStateOf(initialValues.description) }

    val selectedAssigneeIds = remember(editTaskId, assignees) {
        mutableStateListOf<String>().apply { addAll(initialValues.initialAssigneeIds) }
    }
    val selectedAssignees = remember(assignees, selectedAssigneeIds.toList()) {
        assignees.filter { it.id in selectedAssigneeIds }.ifEmpty { listOf(assignees.first()) }
    }
    val selectedAssignee = selectedAssignees.first()
    var useCustomAssigneeName by remember(editTaskId) {
        mutableStateOf(initialValues.useCustomAssigneeName)
    }
    var customAssigneeName by remember(editTaskId) {
        mutableStateOf(initialValues.customAssigneeName)
    }
    var assigneeSearchQuery by remember(editTaskId) { mutableStateOf("") }
    var assigneesExpanded by remember(editTaskId) { mutableStateOf(false) }

    var selectedPriority by remember(editTaskId) {
        mutableStateOf(initialValues.selectedPriority)
    }
    var selectedDueEpochDay by remember(editTaskId, initialDueDateEpochDay) {
        mutableLongStateOf(initialValues.resolvedInitialDueDay)
    }
    var calendarExpanded by remember(editTaskId) { mutableStateOf(false) }
    var displayedMonthOffset by remember(editTaskId, initialValues.initialMonthOffset) {
        mutableIntStateOf(initialValues.initialMonthOffset)
    }

    var useTimeRange by remember(editTaskId) { mutableStateOf(initialValues.useTimeRange) }
    var startTime by remember(editTaskId) { mutableStateOf(initialValues.startTime) }
    var endTime by remember(editTaskId) { mutableStateOf(initialValues.endTime) }

    val effectiveDeadlineTime = remember(useTimeRange, startTime, endTime) {
        TaskDocument.formatTimeRangeValue(
            startTime = if (useTimeRange) startTime else "",
            endTime = endTime
        )
    }

    var requiresPhoto by remember(editTaskId) { mutableStateOf(initialValues.requiresPhoto) }
    var minPhotoCountText by remember(editTaskId) { mutableStateOf(initialValues.minPhotoCountText) }

    val draftChecklistItems = remember(editTaskId) {
        mutableStateListOf<SubtaskItem>().apply { addAll(initialValues.initialEditSubtasks) }
    }
    var draftItemTitle by remember(editTaskId) { mutableStateOf("") }
    var draftItemVolText by remember(editTaskId) { mutableStateOf("") }
    var draftItemUnit by remember(editTaskId) { mutableStateOf("шт") }
    var draftUnitMenuExpanded by remember(editTaskId) { mutableStateOf(false) }

    var hasVolumeRequirement by remember(editTaskId) {
        mutableStateOf(initialValues.hasVolumeRequirement)
    }
    var targetVolumeText by remember(editTaskId) {
        mutableStateOf(initialValues.targetVolumeText)
    }
    var selectedUnit by remember(editTaskId) { mutableStateOf(initialValues.selectedUnit) }
    var isCustomUnitSelected by remember(editTaskId) {
        mutableStateOf(initialValues.isCustomUnitSelected)
    }
    var customUnitText by remember(editTaskId) { mutableStateOf(initialValues.customUnitText) }

    var requiresApproval by remember(editTaskId) { mutableStateOf(initialValues.requiresApproval) }
    var selectedRecurrence by remember(editTaskId) {
        mutableStateOf(initialValues.selectedRecurrence)
    }
    var applyToFutureSeries by remember(editTaskId) { mutableStateOf(false) }
    var geoLocation by remember(editTaskId) { mutableStateOf(initialValues.geoLocation) }
    var placeOnTaskBoard by remember(editTaskId, activeEmployee.role) {
        mutableStateOf(
            if (isEditMode) {
                editingTask?.isTaskBoardItem == true
            } else {
                true
            }
        )
    }
    val boardSectionOptions = remember(availableSites, activeEmployee.siteName, defaultSiteName) {
        val cleaned = availableSites
            .map { it.trim() }
            .filter { it.isNotBlank() && it !in com.example.data.local.LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
            .distinct()
        cleaned.ifEmpty {
            val fallbackSite = activeEmployee.siteName.trim()
                .takeIf { it.isNotBlank() && it !in com.example.data.local.LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
                ?: defaultSiteName.trim()
                    .takeIf { it.isNotBlank() && it !in com.example.data.local.LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
                ?: "УЭСАиТМ"
            listOf(fallbackSite)
        }
    }
    var targetBoardSubdivision by remember(editTaskId, activeEmployee, boardSectionOptions) {
        val initialSub = editingTask?.groupName?.trim()
            ?.takeIf { it.isNotBlank() && it !in com.example.data.local.LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
            ?: boardSectionOptions.firstOrNull {
                it.equals(activeEmployee.siteName, ignoreCase = true) ||
                    it.equals(activeEmployee.groupName, ignoreCase = true)
            }
            ?: boardSectionOptions.firstOrNull()
            ?: "УЭСАиТМ"
        mutableStateOf(initialSub)
    }
    var showMoreOptions by remember(editTaskId) { mutableStateOf(initialValues.showMoreOptions) }
    var showDiscardConfirmDialog by remember { mutableStateOf(false) }

    val hasUnsavedUserChanges = remember(
        title,
        description,
        draftChecklistItems.size,
        draftItemTitle,
        targetVolumeText,
        isEditMode
    ) {
        if (isEditMode) {
            title != initialValues.title ||
                description != initialValues.description ||
                draftChecklistItems.size != initialValues.initialEditSubtasks.size ||
                draftItemTitle.isNotBlank()
        } else {
            title.isNotBlank() ||
                description.isNotBlank() ||
                draftChecklistItems.isNotEmpty() ||
                draftItemTitle.isNotBlank() ||
                targetVolumeText.isNotBlank()
        }
    }

    val requestSafeDismiss: () -> Unit = {
        if (hasUnsavedUserChanges) {
            showDiscardConfirmDialog = true
        } else {
            onDismiss()
        }
    }

    val handleBackNavigation: () -> Unit = {
        when {
            draftUnitMenuExpanded -> draftUnitMenuExpanded = false
            calendarExpanded -> calendarExpanded = false
            assigneesExpanded -> assigneesExpanded = false
            showMoreOptions -> showMoreOptions = false
            hasUnsavedUserChanges -> showDiscardConfirmDialog = true
            else -> onDismiss()
        }
    }

    val formScrollState = rememberScrollState()

    val saveTaskAction: () -> Unit = {
        val dueDay = selectedDueEpochDay
        val assigneeLabel = when {
            placeOnTaskBoard -> "Доска заданий ($targetBoardSubdivision)"
            useCustomAssigneeName && customAssigneeName.isNotBlank() -> customAssigneeName.trim()
            else -> selectedAssignees.joinToString(", ") { it.shortName }
        }

        val pendingDraftSubtasks = buildList {
            addAll(draftChecklistItems)
            if (draftItemTitle.isNotBlank()) {
                val v = (draftItemVolText.replace(",", ".").toDoubleOrNull() ?: 1.0).coerceAtLeast(0.1)
                add(
                    SubtaskItem(
                        id = "sub_${System.currentTimeMillis()}_${size + 1}",
                        title = draftItemTitle.trim(),
                        isDone = false,
                        targetVolume = v,
                        completedVolume = 0.0,
                        unit = draftItemUnit.trim().ifBlank { "шт" }
                    )
                )
            }
        }

        val fallbackTitle = description.lines().map { it.trim() }.firstOrNull { it.isNotBlank() }
            ?: pendingDraftSubtasks.firstOrNull()?.title
            ?: ""
        val effectiveTitle = title.trim()
            .ifBlank { fallbackTitle }
            .ifBlank { "Задание — $assigneeLabel (${ReportDocumentGenerator.formatEpochDay(dueDay)})" }

        val resolvedUnitFromTask = if (hasVolumeRequirement) {
            if (isCustomUnitSelected) customUnitText.trim().ifBlank { "шт" } else selectedUnit
        } else {
            pendingDraftSubtasks.firstOrNull()?.effectiveUnit ?: selectedUnit.ifBlank { "шт" }
        }
        val resolvedTargetVolFromTask = if (hasVolumeRequirement) {
            (targetVolumeText.replace(",", ".").toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        } else {
            0.0
        }

        val encodedSubtasks = pendingDraftSubtasks.map { it.encode() }
        val resolvedTargetVol = when {
            pendingDraftSubtasks.isNotEmpty() -> pendingDraftSubtasks.sumOf { it.effectiveTargetVolume }
            resolvedTargetVolFromTask > 0.0 -> resolvedTargetVolFromTask
            else -> 0.0
        }
        val resolvedMinPhotos = (minPhotoCountText.toIntOrNull() ?: 1).coerceAtLeast(1)

        onCreate(
            TaskDraft(
                title = effectiveTitle,
                description = description.trim(),
                assigneeId = if (placeOnTaskBoard) TaskDocument.UNASSIGNED_BOARD_ASSIGNEE_ID else selectedAssignee.id,
                assigneeIds = if (placeOnTaskBoard) emptyList() else selectedAssignees.map { it.id },
                customAssigneeName = if (!placeOnTaskBoard && useCustomAssigneeName) customAssigneeName.trim() else "",
                priority = selectedPriority,
                dueDateEpochDay = dueDay,
                deadlineTime = effectiveDeadlineTime.ifBlank { "18:00" },
                requiresPhotoReport = requiresPhoto,
                minPhotoCount = if (requiresPhoto) resolvedMinPhotos else 0,
                requiresApproval = requiresApproval,
                recurrenceRule = selectedRecurrence,
                targetVolume = resolvedTargetVol,
                volumeUnit = resolvedUnitFromTask,
                tags = if (placeOnTaskBoard && targetBoardSubdivision.isNotBlank()) {
                    listOf(targetBoardSubdivision)
                } else {
                    emptyList()
                },
                subtasks = encodedSubtasks,
                geoLocation = if (placeOnTaskBoard && geoLocation.isBlank()) targetBoardSubdivision else geoLocation.trim(),
                applyToFutureSeries = applyToFutureSeries,
                placeOnTaskBoard = placeOnTaskBoard,
                targetBoardSubdivision = targetBoardSubdivision
            )
        )
        onDismiss()
    }

    val softFieldBg = MaterialTheme.colorScheme.surfaceVariant.copy(
        alpha = if (tokens.isDark) 0.42f else 0.52f
    )
    val softPanelBg = MaterialTheme.colorScheme.surfaceVariant.copy(
        alpha = if (tokens.isDark) 0.25f else 0.35f
    )

    val assigneeSummaryLabel = remember(
        activeEmployee,
        useCustomAssigneeName,
        customAssigneeName,
        selectedAssignees
    ) {
        when {
            !activeEmployee.role.canAssignToOtherEmployees() -> "Я (${activeEmployee.shortName})"
            useCustomAssigneeName && customAssigneeName.isNotBlank() -> customAssigneeName.trim()
            selectedAssignees.size > 1 -> "${selectedAssignees.joinToString(", ") { it.shortName }} (${selectedAssignees.size})"
            else -> "${selectedAssignee.fullName} • ${selectedAssignee.position.ifBlank { selectedAssignee.role.titleRu }}"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(enabled = true, onClick = {})
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BackHandler(enabled = true) {
            handleBackNavigation()
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .fillMaxHeight()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                    // =========================================================================
                    // ШАПКА КАРТОЧКИ ПОСТАНОВКИ ЗАДАЧИ (КОМПАКТНАЯ, В ГРАНИЦАХ ЭКРАНА)
                    // =========================================================================
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEditMode) "Редактирование задания" else "Постановка задачи",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitleText = buildString {
                                if (activeEmployee.siteName.isNotBlank()) {
                                    append(activeEmployee.siteName)
                                    append(" • ")
                                }
                                append(ReportDocumentGenerator.formatEpochDay(selectedDueEpochDay))
                                append(" • ")
                                append(if (useTimeRange) "с $startTime до $endTime" else "до $endTime")
                            }
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = saveTaskAction)
                                    .testTag("header_quick_save_task_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (isEditMode) "Сохранить" else "Готово",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                            IconButton(
                                onClick = requestSafeDismiss,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Закрыть",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

                    // =========================================================================
                    // ОСНОВНАЯ ПРОКРУЧИВАЕМАЯ ФОРМА ЗАДАНИЯ
                    // =========================================================================
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(formScrollState)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // ---------------------------------------------------------------------
                        // БЛОК 1. НАИМЕНОВАНИЕ РАБОТ И ПРИОРИТЕТ
                        // ---------------------------------------------------------------------
                        TextField(
                            value = title,
                            onValueChange = { title = it },
                            placeholder = {
                                Text(
                                    text = "Что нужно сделать? (наименование задачи)",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                unfocusedContainerColor = softFieldBg,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_task_title_input")
                        )

                        // Компактная полоса приоритета сразу под названием
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TaskPriority.entries.forEach { prio ->
                                val isSel = selectedPriority == prio
                                val pColor = priorityColor(prio)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSel) pColor.copy(alpha = 0.16f) else softPanelBg,
                                    border = BorderStroke(
                                        width = if (isSel) 1.5.dp else 1.dp,
                                        color = if (isSel) pColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedPriority = prio }
                                        .testTag("priority_chip_${prio.code}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(pColor)
                                        )
                                        Text(
                                            text = prio.titleRu,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSel) pColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // ---------------------------------------------------------------------
                        // БЛОК 2. МАРШРУТИЗАЦИЯ: НА ДОСКУ ЗАДАНИЙ УЧАСТКА (ПО УМОЛЧАНИЮ) ИЛИ ИСПОЛНИТЕЛЮ
                        // ---------------------------------------------------------------------
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = softPanelBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Куда направить задание:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (activeEmployee.role.isAdminOrHead) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = placeOnTaskBoard,
                                            onClick = { placeOnTaskBoard = true },
                                            label = {
                                                Text(
                                                    text = "На Доску заданий участка (по умолчанию)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            },
                                            modifier = Modifier.testTag("mode_send_to_task_board_chip")
                                        )
                                        FilterChip(
                                            selected = !placeOnTaskBoard,
                                            onClick = { placeOnTaskBoard = false },
                                            label = {
                                                Text(
                                                    text = "В план работ исполнителю",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            },
                                            modifier = Modifier.testTag("mode_assign_direct_executor_chip")
                                        )
                                    }
                                }

                                if (placeOnTaskBoard) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (boardSectionOptions.size > 1) {
                                            Text(
                                                text = "Участок / служба (кто видит задание на Доске):",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                boardSectionOptions.forEach { sec ->
                                                    FilterChip(
                                                        selected = targetBoardSubdivision.equals(sec, ignoreCase = true),
                                                        onClick = { targetBoardSubdivision = sec },
                                                        label = {
                                                            Text(
                                                                text = sec,
                                                                style = MaterialTheme.typography.labelSmall
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                        } else {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "Доска заданий участка:",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = targetBoardSubdivision,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "Задание попадёт во вкладку «Доска заданий». Любой сотрудник участка ($targetBoardSubdivision) сможет сам выбрать его и начать выполнение.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .clickable {
                                                if (activeEmployee.role.canAssignToOtherEmployees()) {
                                                    assigneesExpanded = !assigneesExpanded
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .testTag(
                                                if (activeEmployee.role.canAssignToOtherEmployees()) {
                                                    "assignee_dropdown_field"
                                                } else {
                                                    "self_assignee_readonly_card"
                                                }
                                            ),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = if (selectedAssignees.size > 1) Icons.Default.Group else Icons.Default.Person,
                                                        contentDescription = "Исполнитель",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Ответственный исполнитель",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = assigneeSummaryLabel,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (activeEmployee.role.canAssignToOtherEmployees()) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = if (assigneesExpanded) "Готово" else "Выбрать",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1
                                                    )
                                                    Icon(
                                                        imageVector = if (assigneesExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    AnimatedVisibility(visible = assigneesExpanded) {
                                        CreateTaskAssigneesPanel(
                                            activeEmployee = activeEmployee,
                                            assignees = assignees,
                                            selectedAssigneesCount = selectedAssignees.size,
                                            selectedAssigneeIds = selectedAssigneeIds,
                                            useCustomAssigneeName = useCustomAssigneeName,
                                            onToggleCustomAssigneeName = { useCustomAssigneeName = it },
                                            customAssigneeName = customAssigneeName,
                                            onCustomAssigneeNameChange = { customAssigneeName = it },
                                            itrAssigneeFilterBySubdivision = itrAssigneeFilterBySubdivision,
                                            onItrFilterChange = { itrAssigneeFilterBySubdivision = it },
                                            assigneeSearchQuery = assigneeSearchQuery,
                                            onAssigneeSearchQueryChange = { assigneeSearchQuery = it }
                                        )
                                    }
                                }
                            }
                        }

                        // ---------------------------------------------------------------------
                        // БЛОК 3. ДАТА И ВРЕМЯ ВЫПОЛНЕНИЯ («СО СКОЛЬКИ ДО СКОЛЬКИ»)
                        // ---------------------------------------------------------------------
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = softPanelBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CreateTaskDeadlineAndTimeRangePanel(
                                currentEpochDay = currentEpochDay,
                                existingTasks = existingTasks,
                                selectedDueEpochDay = selectedDueEpochDay,
                                onSelectDueEpochDay = { selectedDueEpochDay = it },
                                useTimeRange = useTimeRange,
                                onUseTimeRangeChange = { useTimeRange = it },
                                startTime = startTime,
                                onStartTimeChange = { startTime = it },
                                endTime = endTime,
                                onEndTimeChange = { endTime = it },
                                calendarExpanded = calendarExpanded,
                                onToggleCalendar = { calendarExpanded = !calendarExpanded },
                                displayedMonthOffset = displayedMonthOffset,
                                onChangeMonthOffset = { displayedMonthOffset += it },
                                softFieldBg = softFieldBg
                            )
                        }

                        // ---------------------------------------------------------------------
                        // БЛОК 4. ПРЯМОЕ УПРАВЛЕНИЕ ФОТООТЧЁТОМ (В 1 КАСАНИЕ БЕЗ ВЫХОДА ЗА ЭКРАН)
                        // ---------------------------------------------------------------------
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = softPanelBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (requiresPhoto) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f)
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.PhotoCamera,
                                                    contentDescription = "Фотоотчёт",
                                                    tint = if (requiresPhoto) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Фото для отчёта",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (requiresPhoto) {
                                                    "Обязательно (мин. ${minPhotoCountText.ifBlank { "1" }} фото)"
                                                } else {
                                                    "Отключено — сдача без фото"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (requiresPhoto) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = requiresPhoto,
                                        onCheckedChange = { requiresPhoto = it },
                                        modifier = Modifier.testTag("create_task_requires_photo_switch")
                                    )
                                }

                                AnimatedVisibility(visible = requiresPhoto) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Минимальное количество фото:",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = softFieldBg,
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        val cur = minPhotoCountText.toIntOrNull() ?: 1
                                                        minPhotoCountText = (cur - 1).coerceAtLeast(1).toString()
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Default.Remove,
                                                        contentDescription = "Меньше фото",
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                            BasicTextField(
                                                value = minPhotoCountText,
                                                onValueChange = { valDigits ->
                                                    minPhotoCountText = valDigits.filter { it.isDigit() }.take(2)
                                                },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                textStyle = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = TextAlign.Center,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                ),
                                                modifier = Modifier
                                                    .width(32.dp)
                                                    .testTag("min_photo_manual_input")
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = softFieldBg,
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        val cur = minPhotoCountText.toIntOrNull() ?: 1
                                                        minPhotoCountText = (cur + 1).coerceAtMost(99).toString()
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Default.Add,
                                                        contentDescription = "Больше фото",
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ---------------------------------------------------------------------
                        // БЛОК 5. ЯВНЫЙ БЛОК «КОНТРОЛЬНЫЙ ЧЕК-ЛИСТ И ОБЪЁМ РАБОТ»
                        // ---------------------------------------------------------------------
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = softPanelBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CreateTaskWorkScopePanel(
                                hasVolumeRequirement = hasVolumeRequirement,
                                onHasVolumeRequirementChange = { hasVolumeRequirement = it },
                                draftChecklistItems = draftChecklistItems,
                                draftItemTitle = draftItemTitle,
                                onDraftItemTitleChange = { draftItemTitle = it },
                                draftItemVolText = draftItemVolText,
                                onDraftItemVolTextChange = { draftItemVolText = it },
                                draftItemUnit = draftItemUnit,
                                onDraftItemUnitChange = { draftItemUnit = it },
                                draftUnitMenuExpanded = draftUnitMenuExpanded,
                                onDraftUnitMenuExpandedChange = { draftUnitMenuExpanded = it },
                                targetVolumeText = targetVolumeText,
                                onTargetVolumeTextChange = { targetVolumeText = it },
                                selectedUnit = selectedUnit,
                                isCustomUnitSelected = isCustomUnitSelected,
                                onSelectStandardUnit = { unitItem ->
                                    isCustomUnitSelected = false
                                    selectedUnit = unitItem
                                },
                                softFieldBg = softFieldBg
                            )
                        }

                        // ---------------------------------------------------------------------
                        // БЛОК 6. ДОПОЛНИТЕЛЬНЫЕ ПАРАМЕТРЫ (ОПИСАНИЕ, УЧАСТОК, ПОВТОР, ПРИЁМКА)
                        // ---------------------------------------------------------------------
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = softPanelBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { showMoreOptions = !showMoreOptions }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("toggle_advanced_options_button"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Tune,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Описание, участок, повтор и приёмка",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val advancedSummary = buildList {
                                                if (description.isNotBlank()) add("есть описание")
                                                if (geoLocation.isNotBlank()) add(geoLocation)
                                                if (selectedRecurrence != RecurrenceRule.NONE) add(selectedRecurrence.titleRu.lowercase())
                                                if (!requiresApproval) add("без приёмки") else add("с приёмкой")
                                            }.joinToString(" · ")
                                            Text(
                                                text = advancedSummary,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = if (showMoreOptions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                AnimatedVisibility(visible = showMoreOptions) {
                                    CreateTaskMoreOptionsPanel(
                                        description = description,
                                        onDescriptionChange = { description = it },
                                        geoLocation = geoLocation,
                                        onGeoLocationChange = { geoLocation = it },
                                        selectedPriority = selectedPriority,
                                        onSelectPriority = { selectedPriority = it },
                                        selectedRecurrence = selectedRecurrence,
                                        onSelectRecurrence = { selectedRecurrence = it },
                                        selectedDueEpochDay = selectedDueEpochDay,
                                        isEditMode = isEditMode,
                                        hasRecurrenceSeries = initialValues.hasRecurrenceSeries,
                                        applyToFutureSeries = applyToFutureSeries,
                                        onApplyToFutureSeriesChange = { applyToFutureSeries = it },
                                        requiresApproval = requiresApproval,
                                        onRequiresApprovalChange = { requiresApproval = it },
                                        softPanelBg = Color.Transparent
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                    }

                    // =========================================================================
                    // ЗАКРЕПЛЁННАЯ НИЖНЯЯ ПАНЕЛЬ КНОПОК (ГАРАНТИРОВАННО В ГРАНИЦАХ ЭКРАНА)
                    // =========================================================================
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = requestSafeDismiss,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text(
                                text = "Отмена",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = saveTaskAction,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1.45f)
                                .height(46.dp)
                                .testTag("confirm_create_task_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isEditMode) "Сохранить" else "Поставить задачу",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
        }
    }

    if (showDiscardConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirmDialog = false },
            title = { Text("Закрыть создание задачи?") },
            text = {
                Text("Введённые данные по задаче и пункты чек-листа не сохранены. Продолжить заполнение или сбросить черновик?")
            },
            confirmButton = {
                Button(
                    onClick = { showDiscardConfirmDialog = false }
                ) {
                    Text("Продолжить заполнение")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirmDialog = false
                        onDismiss()
                    }
                ) {
                    Text("Сбросить и выйти", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}

@Composable
private fun CreateTaskAssigneesPanel(
    activeEmployee: CorporateEmployee,
    assignees: List<CorporateEmployee>,
    selectedAssigneesCount: Int,
    selectedAssigneeIds: SnapshotStateList<String>,
    useCustomAssigneeName: Boolean,
    onToggleCustomAssigneeName: (Boolean) -> Unit,
    customAssigneeName: String,
    onCustomAssigneeNameChange: (String) -> Unit,
    itrAssigneeFilterBySubdivision: Boolean,
    onItrFilterChange: (Boolean) -> Unit,
    assigneeSearchQuery: String,
    onAssigneeSearchQueryChange: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
        if (!activeEmployee.role.canAssignToOtherEmployees()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = activeEmployee.fullName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${activeEmployee.position} • Назначение себе",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedAssigneesCount > 1) {
                        "Выбрано: $selectedAssigneesCount"
                    } else {
                        "Выберите сотрудников"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!useCustomAssigneeName && assignees.size > 1) {
                        TextButton(
                            onClick = {
                                if (selectedAssigneeIds.size == assignees.size) {
                                    selectedAssigneeIds.clear()
                                    selectedAssigneeIds.add(assignees.first().id)
                                } else {
                                    selectedAssigneeIds.clear()
                                    selectedAssigneeIds.addAll(assignees.map { it.id })
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(30.dp)
                                .testTag("select_all_assignees_button")
                        ) {
                            Text(
                                text = if (selectedAssigneeIds.size == assignees.size) "Сбросить" else "Все (${assignees.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    TextButton(
                        onClick = { onToggleCustomAssigneeName(!useCustomAssigneeName) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(30.dp)
                            .testTag(if (useCustomAssigneeName) "assignee_mode_dropdown_chip" else "custom_assignee_chip")
                    ) {
                        Text(
                            text = if (useCustomAssigneeName) "Из списка" else "+ ФИО вручную",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (activeEmployee.role == CorporateRole.ITR && !useCustomAssigneeName) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = itrAssigneeFilterBySubdivision,
                        onClick = { onItrFilterChange(true) },
                        label = { Text("Моё подразделение", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("create_itr_assignees_subdivision_chip")
                    )
                    FilterChip(
                        selected = !itrAssigneeFilterBySubdivision,
                        onClick = { onItrFilterChange(false) },
                        label = { Text("Весь участок", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("create_itr_assignees_all_chip")
                    )
                }
            }

            if (useCustomAssigneeName) {
                TextField(
                    value = customAssigneeName,
                    onValueChange = onCustomAssigneeNameChange,
                    placeholder = { Text("ФИО через запятую...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_assignee_name_input")
                )
            } else {
                if (assignees.size > 4) {
                    TextField(
                        value = assigneeSearchQuery,
                        onValueChange = onAssigneeSearchQueryChange,
                        placeholder = { Text("Поиск сотрудника по ФИО или должности...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val filteredAssignees = remember(assignees, assigneeSearchQuery) {
                    val q = assigneeSearchQuery.trim()
                    if (q.isEmpty()) assignees
                    else assignees.filter {
                        it.fullName.contains(q, ignoreCase = true) ||
                            it.position.contains(q, ignoreCase = true)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    filteredAssignees.forEach { emp ->
                        val isChecked = selectedAssigneeIds.contains(emp.id)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isChecked) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (isChecked) {
                                        if (selectedAssigneeIds.size > 1) {
                                            selectedAssigneeIds.remove(emp.id)
                                        }
                                    } else {
                                        selectedAssigneeIds.add(emp.id)
                                    }
                                    onToggleCustomAssigneeName(false)
                                }
                                .testTag("quick_assignee_chip_${emp.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(checked = isChecked, onCheckedChange = null)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = emp.fullName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${emp.position} • ${emp.role.titleRu}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Панель выбора даты и интервала времени выполнения задачи («со скольки до скольки»).
 */
@Composable
private fun CreateTaskDeadlineAndTimeRangePanel(
    currentEpochDay: Long,
    existingTasks: List<TaskDocument>,
    selectedDueEpochDay: Long,
    onSelectDueEpochDay: (Long) -> Unit,
    useTimeRange: Boolean,
    onUseTimeRangeChange: (Boolean) -> Unit,
    startTime: String,
    onStartTimeChange: (String) -> Unit,
    endTime: String,
    onEndTimeChange: (String) -> Unit,
    calendarExpanded: Boolean,
    onToggleCalendar: () -> Unit,
    displayedMonthOffset: Int,
    onChangeMonthOffset: (Int) -> Unit,
    softFieldBg: Color
) {
    Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Заголовок даты + кнопка разворота полного месяца
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Event,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                val dayRel = when (selectedDueEpochDay) {
                    currentEpochDay -> "Сегодня"
                    currentEpochDay + 1L -> "Завтра"
                    else -> null
                }
                Text(
                    text = buildString {
                        append("Дата: ")
                        append(ReportDocumentGenerator.formatEpochDay(selectedDueEpochDay))
                        if (dayRel != null) append(" ($dayRel)")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onToggleCalendar,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(30.dp)
                    .testTag("create_task_calendar_expand_button")
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (calendarExpanded) "Свернуть" else "Календарь",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Горизонтальная лента дней
        val stripDays = remember(currentEpochDay) {
            (0L..10L).map { currentEpochDay + it }
        }
        val dayNamesMondayFirst = remember {
            listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            stripDays.forEach { dayEpoch ->
                val isSelected = dayEpoch == selectedDueEpochDay
                val isToday = dayEpoch == currentEpochDay
                val localDate = remember(dayEpoch) { LocalDate.ofEpochDay(dayEpoch) }
                val dow = dayNamesMondayFirst[(localDate.dayOfWeek.value - 1).coerceIn(0, 6)]
                val tasksCountOnDay = remember(existingTasks, dayEpoch) {
                    existingTasks.count { it.dueDateEpochDay == dayEpoch }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else -> MaterialTheme.colorScheme.surface
                    },
                    modifier = Modifier
                        .width(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectDueEpochDay(dayEpoch) }
                        .testTag("date_pill_$dayEpoch")
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = dow,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = localDate.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface
                        )
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (tasksCountOnDay > 0) {
                                        if (isSelected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.primary
                                    } else Color.Transparent
                                )
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = calendarExpanded) {
            val displayedYearMonth = remember(currentEpochDay, displayedMonthOffset) {
                val baseDate = LocalDate.ofEpochDay(currentEpochDay)
                YearMonth.of(baseDate.year, baseDate.monthValue).plusMonths(displayedMonthOffset.toLong())
            }
            val ruLocale = remember { Locale.forLanguageTag("ru-RU") }
            val monthTitle = remember(displayedYearMonth, ruLocale) {
                val mName = displayedYearMonth.month
                    .getDisplayName(TextStyle.FULL_STANDALONE, ruLocale)
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(ruLocale) else it.toString() }
                "$mName ${displayedYearMonth.year}"
            }
            val daysInMonth = displayedYearMonth.lengthOfMonth()
            val firstOfMonth = displayedYearMonth.atDay(1)
            val firstDayWeekOffset = firstOfMonth.dayOfWeek.value - 1
            val baseMonthStartEpochDay = firstOfMonth.toEpochDay()

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onChangeMonthOffset(-1) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Предыдущий месяц")
                        }
                        Text(
                            text = monthTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = { onChangeMonthOffset(1) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Следующий месяц")
                        }
                    }
                    val totalCells = firstDayWeekOffset + daysInMonth
                    val rowsCount = (totalCells + 6) / 7
                    for (r in 0 until rowsCount) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (c in 0 until 7) {
                                val cellIdx = r * 7 + c
                                val dayNum = cellIdx - firstDayWeekOffset + 1
                                if (dayNum in 1..daysInMonth) {
                                    val cellEpochDay = baseMonthStartEpochDay + (dayNum - 1)
                                    val isSel = cellEpochDay == selectedDueEpochDay
                                    val isTodayCell = cellEpochDay == currentEpochDay
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                            .padding(1.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                when {
                                                    isSel -> MaterialTheme.colorScheme.primary
                                                    isTodayCell -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .clickable { onSelectDueEpochDay(cellEpochDay) }
                                    ) {
                                        Text(
                                            text = dayNum.toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSel || isTodayCell) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSel) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).height(34.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))

        // 2. Блок установки времени «со скольки до скольки» (интервал или дедлайн)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (useTimeRange) "с $startTime до $endTime" else "Срок: до $endTime",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(modifier = Modifier.padding(2.dp)) {
                    listOf(true to "С — До", false to "Только до").forEach { (isRangeMode, modeTitle) ->
                        val active = useTimeRange == isRangeMode
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onUseTimeRangeChange(isRangeMode) }
                                .testTag(if (isRangeMode) "time_mode_range_chip" else "time_mode_deadline_chip")
                        ) {
                            Text(
                                text = modeTitle,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Поля точной настройки времени «С (начало)» и «До (окончание)» с кнопками -30м / +30м
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (useTimeRange) {
                TimeStepperBox(
                    label = "Со скольки (с)",
                    timeValue = startTime,
                    onTimeChange = onStartTimeChange,
                    fallbackTime = "08:00",
                    softFieldBg = softFieldBg,
                    inputTestTag = "create_task_start_time_input",
                    modifier = Modifier.weight(1f)
                )
            }
            TimeStepperBox(
                label = if (useTimeRange) "До скольки (до)" else "К какому времени (до)",
                timeValue = endTime,
                onTimeChange = onEndTimeChange,
                fallbackTime = "18:00",
                softFieldBg = softFieldBg,
                inputTestTag = "create_task_end_time_input",
                modifier = Modifier.weight(1f)
            )
        }

        // Быстрые пресеты интервалов времени в 1 касание
        val intervalPresets = remember {
            listOf(
                Triple("08:00", "17:00", "08:00–17:00"),
                Triple("08:00", "18:00", "08:00–18:00"),
                Triple("08:00", "12:00", "08:00–12:00"),
                Triple("13:00", "17:00", "13:00–17:00"),
                Triple("13:00", "14:00", "13:00–14:00"),
                Triple("09:00", "18:00", "09:00–18:00")
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            intervalPresets.forEach { (pStart, pEnd, pLabel) ->
                val isSelectedPreset = useTimeRange && startTime == pStart && endTime == pEnd
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isSelectedPreset) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            onUseTimeRangeChange(true)
                            onStartTimeChange(pStart)
                            onEndTimeChange(pEnd)
                        }
                ) {
                    Text(
                        text = pLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelectedPreset) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelectedPreset) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeStepperBox(
    label: String,
    timeValue: String,
    onTimeChange: (String) -> Unit,
    fallbackTime: String,
    softFieldBg: Color,
    inputTestTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = softFieldBg,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable {
                            onTimeChange(shiftTimeByMinutes(timeValue, -30, fallbackTime))
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Remove, contentDescription = "-30 мин", modifier = Modifier.size(14.dp))
                    }
                }

                BasicTextField(
                    value = timeValue,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == ':' }.take(5)
                        onTimeChange(cleaned)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                        .testTag(inputTestTag)
                )

                Surface(
                    shape = CircleShape,
                    color = softFieldBg,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable {
                            onTimeChange(shiftTimeByMinutes(timeValue, 30, fallbackTime))
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Add, contentDescription = "+30 мин", modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

/**
 * Явный, всегда видимый блок «Контрольный чек-лист и объём работ» на главной карточке создания задания.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateTaskWorkScopePanel(
    hasVolumeRequirement: Boolean,
    onHasVolumeRequirementChange: (Boolean) -> Unit,
    draftChecklistItems: SnapshotStateList<SubtaskItem>,
    draftItemTitle: String,
    onDraftItemTitleChange: (String) -> Unit,
    draftItemVolText: String,
    onDraftItemVolTextChange: (String) -> Unit,
    draftItemUnit: String,
    onDraftItemUnitChange: (String) -> Unit,
    draftUnitMenuExpanded: Boolean,
    onDraftUnitMenuExpandedChange: (Boolean) -> Unit,
    targetVolumeText: String,
    onTargetVolumeTextChange: (String) -> Unit,
    selectedUnit: String,
    isCustomUnitSelected: Boolean,
    onSelectStandardUnit: (String) -> Unit,
    softFieldBg: Color
) {
    val addCurrentChecklistItem: () -> Unit = {
        if (draftItemTitle.isNotBlank()) {
            val v = (draftItemVolText.replace(",", ".").toDoubleOrNull() ?: 1.0).coerceAtLeast(0.1)
            val u = draftItemUnit.trim().ifBlank { "шт" }
            draftChecklistItems.add(
                SubtaskItem(
                    id = "sub_${System.currentTimeMillis()}_${draftChecklistItems.size + 1}",
                    title = draftItemTitle.trim(),
                    isDone = false,
                    targetVolume = v,
                    completedVolume = 0.0,
                    unit = u
                )
            )
            onDraftItemTitleChange("")
            onDraftItemVolTextChange("")
        }
    }

    Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FormatListBulleted,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "Контрольный чек-лист и объём",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (!hasVolumeRequirement) {
                            if (draftChecklistItems.isEmpty()) "Добавьте контрольные пункты для проверки"
                            else "Пунктов в чек-листе: ${draftChecklistItems.size}"
                        } else {
                            "Учёт по общему плановому объёму"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(false to "Контрольный чек-лист", true to "Единый объём").forEach { (isSingleVol, label) ->
                    val sel = hasVolumeRequirement == isSingleVol
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (sel) MaterialTheme.colorScheme.primary else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onHasVolumeRequirementChange(isSingleVol) }
                            .then(
                                if (isSingleVol) Modifier.testTag("toggle_volume_requirement_switch")
                                else Modifier
                            )
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }

        if (!hasVolumeRequirement) {
            // Список уже добавленных пунктов контрольного чек-листа
            draftChecklistItems.forEachIndexed { idx, item ->
                var rowQtyText by remember(item.id) {
                    mutableStateOf(SubtaskItem.formatVolumeNumber(item.effectiveTargetVolume))
                }
                var rowUnitExpanded by remember(item.id) { mutableStateOf(false) }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${idx + 1}.",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        BasicTextField(
                            value = item.title,
                            onValueChange = { newTitle ->
                                draftChecklistItems[idx] = item.copy(title = newTitle)
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(softFieldBg)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            BasicTextField(
                                value = rowQtyText,
                                onValueChange = { newVal ->
                                    rowQtyText = newVal
                                    val parsed = newVal.replace(",", ".").toDoubleOrNull()
                                    if (parsed != null && parsed > 0.0) {
                                        draftChecklistItems[idx] = item.copy(targetVolume = parsed)
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier
                                    .width(56.dp)
                                    .testTag("draft_subtask_qty_row_$idx")
                            )
                            Box {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { rowUnitExpanded = true }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = item.effectiveUnit,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = rowUnitExpanded,
                                    onDismissRequest = { rowUnitExpanded = false }
                                ) {
                                    STANDARD_VOLUME_UNITS.forEach { uOpt ->
                                        DropdownMenuItem(
                                            text = { Text(uOpt) },
                                            onClick = {
                                                draftChecklistItems[idx] = item.copy(unit = uOpt)
                                                rowUnitExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(
                            onClick = { draftChecklistItems.removeAt(idx) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Удалить пункт",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Удобная карточка добавления нового пункта контрольного чек-листа:
            // строка 1 — полное название пункта; строка 2 — широкое поле количества (по умолчанию пустое), выбор ед. изм. и кнопка «Добавить»
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (draftItemTitle.isNotBlank()) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextField(
                        value = draftItemTitle,
                        onValueChange = onDraftItemTitleChange,
                        placeholder = {
                            Text(
                                text = "Новый пункт чек-листа (что проверить / сделать)...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = softFieldBg,
                            unfocusedContainerColor = softFieldBg,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("draft_subtask_title_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextField(
                            value = draftItemVolText,
                            onValueChange = onDraftItemVolTextChange,
                            placeholder = {
                                Text(
                                    text = "Кол-во (объём)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(10.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = softFieldBg,
                                unfocusedContainerColor = softFieldBg,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("draft_subtask_volume_input")
                        )

                        Box {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = softFieldBg,
                                modifier = Modifier
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onDraftUnitMenuExpandedChange(true) }
                                    .testTag("draft_subtask_unit_dropdown")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = draftItemUnit,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = draftUnitMenuExpanded,
                                onDismissRequest = { onDraftUnitMenuExpandedChange(false) }
                            ) {
                                STANDARD_VOLUME_UNITS.forEach { uItem ->
                                    DropdownMenuItem(
                                        text = { Text(uItem) },
                                        onClick = {
                                            onDraftItemUnitChange(uItem)
                                            onDraftUnitMenuExpandedChange(false)
                                        }
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = addCurrentChecklistItem,
                            enabled = draftItemTitle.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("add_draft_subtask_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Добавить",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (draftChecklistItems.isNotEmpty()) {
                        Text(
                            text = "Добавлено пунктов в чек-лист: ${draftChecklistItems.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Быстрые шаблоны пунктов контрольного чек-листа в 1 касание
            val quickChecklistPresets = remember {
                listOf(
                    "Проверка датчика / цепи",
                    "Осмотр и диагностика",
                    "Монтаж / подключение",
                    "Испытание и пуск",
                    "Уборка рабочего места"
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickChecklistPresets.forEach { presetTitle ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                draftChecklistItems.add(
                                    SubtaskItem(
                                        id = "sub_${System.currentTimeMillis()}_${draftChecklistItems.size + 1}",
                                        title = presetTitle,
                                        isDone = false,
                                        targetVolume = 1.0,
                                        completedVolume = 0.0,
                                        unit = "шт"
                                    )
                                )
                            }
                    ) {
                        Text(
                            text = "+ $presetTitle",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        } else {
            TextField(
                value = targetVolumeText,
                onValueChange = onTargetVolumeTextChange,
                label = { Text("Плановый объём работ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_task_target_volume_input")
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                STANDARD_VOLUME_UNITS.forEach { unitItem ->
                    FilterChip(
                        selected = !isCustomUnitSelected && selectedUnit == unitItem,
                        onClick = { onSelectStandardUnit(unitItem) },
                        label = { Text(unitItem) },
                        modifier = Modifier.testTag("unit_chip_$unitItem")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateTaskMoreOptionsPanel(
    description: String,
    onDescriptionChange: (String) -> Unit,
    geoLocation: String,
    onGeoLocationChange: (String) -> Unit,
    selectedPriority: TaskPriority,
    onSelectPriority: (TaskPriority) -> Unit,
    selectedRecurrence: RecurrenceRule,
    onSelectRecurrence: (RecurrenceRule) -> Unit,
    selectedDueEpochDay: Long,
    isEditMode: Boolean,
    hasRecurrenceSeries: Boolean,
    applyToFutureSeries: Boolean,
    onApplyToFutureSeriesChange: (Boolean) -> Unit,
    requiresApproval: Boolean,
    onRequiresApprovalChange: (Boolean) -> Unit,
    softPanelBg: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(softPanelBg)
            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

        TextField(
            value = description,
            onValueChange = onDescriptionChange,
            placeholder = { Text("Описание, тех. требования, отметки...") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(12.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("create_task_desc_input")
        )

        TextField(
            value = geoLocation,
            onValueChange = onGeoLocationChange,
            label = { Text("Участок / зона на объекте") },
            leadingIcon = {
                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Default.Repeat,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Повторяемость",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    RecurrenceRule.NONE,
                    RecurrenceRule.DAILY,
                    RecurrenceRule.WEEKDAYS,
                    RecurrenceRule.WEEKLY,
                    RecurrenceRule.MONTHLY
                ).forEach { rule ->
                    FilterChip(
                        selected = selectedRecurrence == rule,
                        onClick = { onSelectRecurrence(rule) },
                        label = { Text(rule.titleRu, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("recurrence_chip_${rule.code}")
                    )
                }
            }
            if (selectedRecurrence != RecurrenceRule.NONE) {
                val scheduledDays = remember(selectedRecurrence, selectedDueEpochDay) {
                    selectedRecurrence.generateOccurrenceEpochDays(selectedDueEpochDay)
                }
                Text(
                    text = "Будет добавлено в календарь: ${scheduledDays.size} дн. (${ReportDocumentGenerator.formatEpochDay(scheduledDays.first())} – ${ReportDocumentGenerator.formatEpochDay(scheduledDays.last())})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
            if (isEditMode && hasRecurrenceSeries) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Применить к будущим задачам серии",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Обновит все неутверждённые задачи серии от выбранной даты",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = applyToFutureSeries,
                        onCheckedChange = onApplyToFutureSeriesChange,
                        modifier = Modifier.testTag("edit_apply_future_series_switch")
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Требует подтверждения (приёмки)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "После выполнения уйдёт на проверку руководителю/ИТР",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = requiresApproval, onCheckedChange = onRequiresApprovalChange)
        }
    }
}
