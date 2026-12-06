package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CorporateEmployee
import com.example.data.model.PhotoReportItem
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskDocument
import com.example.data.model.TaskPriority
import com.example.domain.reporting.ReportDocumentGenerator

/**
 * Вкладка «Доска заданий участка»:
 * - Сюда по умолчанию попадают все отправленные задания и зафиксированные дефекты.
 * - Любой пользователь из участка/подразделения, к которому относится задание, может сам выбрать
 *   задание для себя и сразу начать его выполнять («Взять себе и начать выполнение»).
 * - Администратор может любое задание с доски определить в план работ на выбранную дату и назначить исполнителя.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskBoardContent(
    allTasks: List<TaskDocument>,
    activeEmployee: CorporateEmployee,
    allEmployees: List<CorporateEmployee>,
    availableSites: List<String>,
    availableSubdivisions: List<String>,
    todayEpochDay: Long,
    openDefectsCount: Int,
    onClaimTaskFromBoard: (TaskDocument) -> Unit,
    onAdminAssignTaskToPlan: (
        task: TaskDocument,
        assigneeIds: List<String>,
        targetEpochDay: Long,
        deadlineTime: String
    ) -> Unit,
    onAdminDeleteBoardTask: (TaskDocument) -> Unit = {},
    onOpenTaskDetail: (TaskDocument) -> Unit,
    onCreateBoardTaskClick: () -> Unit,
    onOpenDefectJournalClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAdminOrHead = activeEmployee.role.isAdminOrHead
    var selectedSiteFilter by remember(activeEmployee.id, isAdminOrHead) {
        mutableStateOf(if (isAdminOrHead) "ВСЕ_УЧАСТКИ" else "МОЙ_УЧАСТОК")
    }
    var taskForAdminPlanAssignment by remember { mutableStateOf<TaskDocument?>(null) }
    var taskForAdminDeletion by remember { mutableStateOf<TaskDocument?>(null) }
    var previewPhotoState by remember {
        mutableStateOf<Pair<PhotoReportItem, List<PhotoReportItem>>?>(null)
    }
    var previewTaskTitle by remember { mutableStateOf("") }

    val allOpenBoardTasks = remember(allTasks) {
        allTasks.filter { task ->
            task.isTaskBoardItem && !task.taskStatus.isTerminalOrDone
        }.sortedWith(
            compareByDescending<TaskDocument> { it.taskPriority.weight }
                .thenByDescending { it.revisionTimestamp }
        )
    }

    val actualConfiguredSites = remember(availableSites, activeEmployee) {
        availableSites
            .map { it.trim() }
            .filter { it.isNotBlank() && it !in com.example.data.local.LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
            .distinct()
            .ifEmpty {
                listOf(
                    activeEmployee.siteName.trim()
                        .takeIf { it.isNotBlank() && it !in com.example.data.local.LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
                        ?: "УЭСАиТМ"
                )
            }
    }

    val filterOptions = remember(actualConfiguredSites, isAdminOrHead) {
        if (!isAdminOrHead || actualConfiguredSites.size <= 1) {
            emptyList()
        } else {
            buildList {
                add("ВСЕ_УЧАСТКИ")
                add("МОЙ_УЧАСТОК")
                addAll(actualConfiguredSites)
            }.distinct()
        }
    }

    val visibleBoardTasks = remember(allOpenBoardTasks, selectedSiteFilter, activeEmployee, allEmployees, isAdminOrHead) {
        allOpenBoardTasks.filter { task ->
            if (!isAdminOrHead) {
                task.isAvailableOnBoardForEmployee(activeEmployee, allEmployees)
            } else {
                when (selectedSiteFilter) {
                    "ВСЕ_УЧАСТКИ" -> true
                    "МОЙ_УЧАСТОК" -> task.isAvailableOnBoardForEmployee(activeEmployee, allEmployees)
                    else -> {
                        val label = task.boardTargetSiteLabel
                        val loc = task.geoLocation.orEmpty()
                        val grp = task.groupName
                        label.contains(selectedSiteFilter, ignoreCase = true) ||
                            loc.contains(selectedSiteFilter, ignoreCase = true) ||
                            grp.contains(selectedSiteFilter, ignoreCase = true) ||
                            task.visibleTags.any { it.equals(selectedSiteFilter, ignoreCase = true) }
                    }
                }
            }
        }
    }

    val userSiteDisplay = remember(activeEmployee, actualConfiguredSites) {
        activeEmployee.siteName.trim()
            .takeIf { it.isNotBlank() && it !in com.example.data.local.LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
            ?: actualConfiguredSites.firstOrNull()
            ?: "УЭСАиТМ"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("task_board_screen"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Компактная плашка Доски заданий без избыточного текста и без дублирующей кнопки «Отправить задание»
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.3f)),
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = Color(0xFFE0F2FE),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF7DD3FC))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Assignment,
                            contentDescription = null,
                            tint = Color(0xFF0284C7),
                            modifier = Modifier
                                .padding(7.dp)
                                .size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Доска заданий (${visibleBoardTasks.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Участок: $userSiteDisplay",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedButton(
                    onClick = onOpenDefectJournalClick,
                    border = BorderStroke(1.dp, Color(0xFFEA580C)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .testTag("board_open_defect_journal_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = null,
                        tint = Color(0xFFEA580C),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (openDefectsCount > 0) "Дефекты ($openDefectsCount)" else "Журнал дефектов",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFEA580C),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Полоса фильтров по участку отображается только Администратору, если настроено более одного участка
        if (filterOptions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                filterOptions.forEach { filterKey ->
                    val label = when (filterKey) {
                        "ВСЕ_УЧАСТКИ" -> "Все участки (${allOpenBoardTasks.size})"
                        "МОЙ_УЧАСТОК" -> "Мой участок: $userSiteDisplay"
                        else -> filterKey
                    }
                    FilterChip(
                        selected = selectedSiteFilter == filterKey,
                        onClick = { selectedSiteFilter = filterKey },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }
        }

        if (visibleBoardTasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Assignment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "На Доске заданий выбранного участка пока пусто",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Новые отправленные задания и дефекты появятся здесь для свободного выбора сотрудниками участка или распределения Администратором в план работ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 84.dp)
            ) {
                items(visibleBoardTasks, key = { it.id }) { task ->
                    TaskBoardItemCard(
                        task = task,
                        currentUser = activeEmployee,
                        allEmployees = allEmployees,
                        todayEpochDay = todayEpochDay,
                        onClaimTask = { onClaimTaskFromBoard(task) },
                        onAdminAssignToPlan = { taskForAdminPlanAssignment = task },
                        onAdminDeleteTask = { taskForAdminDeletion = task },
                        onOpenDetail = { onOpenTaskDetail(task) },
                        onOpenPhotoPreview = { photoItem, allTaskPhotos ->
                            previewTaskTitle = task.title
                            previewPhotoState = photoItem to allTaskPhotos
                        }
                    )
                }
            }
        }
    }

    taskForAdminPlanAssignment?.let { targetTask ->
        AdminAssignBoardTaskToPlanDialog(
            task = targetTask,
            allEmployees = allEmployees,
            todayEpochDay = todayEpochDay,
            onDismiss = { taskForAdminPlanAssignment = null },
            onConfirmAssign = { chosenAssigneeIds, chosenEpochDay, chosenDeadline ->
                onAdminAssignTaskToPlan(targetTask, chosenAssigneeIds, chosenEpochDay, chosenDeadline)
                taskForAdminPlanAssignment = null
            }
        )
    }

    taskForAdminDeletion?.let { targetTask ->
        AlertDialog(
            onDismissRequest = { taskForAdminDeletion = null },
            title = {
                Text(
                    text = "Удалить задание с Доски?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text("Задание «${targetTask.title}» будет удалено с Доски заданий участка.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdminDeleteBoardTask(targetTask)
                        taskForAdminDeletion = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_admin_delete_board_task_button")
                ) {
                    Text("Удалить", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { taskForAdminDeletion = null }) {
                    Text("Отмена")
                }
            }
        )
    }

    previewPhotoState?.let { (activePhoto, photosList) ->
        FullScreenPhotoDialog(
            photo = activePhoto,
            allPhotos = photosList,
            task = null,
            taskTitle = previewTaskTitle,
            preparedByName = activeEmployee.fullName,
            canDelete = false,
            onDismiss = { previewPhotoState = null },
            onDelete = {}
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskBoardItemCard(
    task: TaskDocument,
    currentUser: CorporateEmployee,
    allEmployees: List<CorporateEmployee>,
    todayEpochDay: Long,
    onClaimTask: () -> Unit,
    onAdminAssignToPlan: () -> Unit,
    onAdminDeleteTask: () -> Unit,
    onOpenDetail: () -> Unit,
    onOpenPhotoPreview: (PhotoReportItem, List<PhotoReportItem>) -> Unit
) {
    val prioColor = when (task.taskPriority) {
        TaskPriority.EMERGENCY, TaskPriority.CRITICAL -> Color(0xFFDC2626)
        TaskPriority.HIGH -> Color(0xFFEA580C)
        TaskPriority.MEDIUM -> Color(0xFF0284C7)
        TaskPriority.LOW -> Color(0xFF64748B)
    }
    val taskPhotos = remember(task.photoItems) { task.decodedPhotos() }
    val subtasks = remember(task.subtaskItems) { task.decodedSubtasks() }
    val canClaim = remember(task, currentUser, allEmployees) {
        task.isAvailableOnBoardForEmployee(currentUser, allEmployees)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, prioColor.copy(alpha = 0.38f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenDetail() }
            .testTag("board_task_card_${task.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top badges: Site/Subdivision + Priority + Date + Admin delete icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = Color(0xFF0F172A),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Place,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Участок: ${task.boardTargetSiteLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Surface(
                        color = prioColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Приоритет: ${task.taskPriority.titleRu}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = prioColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = ReportDocumentGenerator.formatEpochDay(task.dueDateEpochDay) +
                                " (${task.formattedTimeLabel()})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (currentUser.role.isAdminOrHead) {
                    IconButton(
                        onClick = onAdminDeleteTask,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("admin_delete_board_task_icon_${task.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Удалить задание с Доски",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )

            if (task.description.isNotBlank()) {
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (subtasks.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Чек-лист работ (${subtasks.size}):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        subtasks.take(3).forEachIndexed { idx, sub ->
                            Text(
                                text = "${idx + 1}. ${sub.title} (${SubtaskItem.formatVolumeNumber(sub.effectiveTargetVolume)} ${sub.effectiveUnit})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Полоса фотографий дефекта / задания с кнопкой просмотра
            if (taskPhotos.isNotEmpty()) {
                DefectPhotoThumbnailsRow(
                    photos = taskPhotos,
                    titleForViewer = task.title,
                    authorForViewer = task.creatorName.ifBlank { currentUser.fullName },
                    onOpenPhotoPreview = { item ->
                        onOpenPhotoPreview(item, taskPhotos)
                    }
                )
            }

            if (task.visibleTags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    task.visibleTags.forEach { tag ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = "Разместил на доске: ${task.creatorName.ifBlank { "Сотрудник участка" }}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Кнопки действий:
            // 1. Любой пользователь соответствующего участка может сам выбрать задание для себя и начать выполнение
            // 2. Администратор может определить любое задание с доски в план работ и выбрать исполнителя
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onClaimTask,
                    enabled = canClaim,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .testTag("claim_board_task_${task.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Взять себе и начать выполнение (${currentUser.shortName})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (currentUser.role.isAdminOrHead) {
                    OutlinedButton(
                        onClick = onAdminAssignToPlan,
                        border = BorderStroke(1.5.dp, Color(0xFF0284C7)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .testTag("admin_assign_board_task_${task.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ManageAccounts,
                            contentDescription = null,
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Определить в план работ (Выбрать исполнителя)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0284C7)
                        )
                    }

                    OutlinedButton(
                        onClick = onAdminDeleteTask,
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .testTag("admin_delete_board_task_${task.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Удалить задание с Доски заданий",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Удалить задание с доски",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

/**
 * Диалог Администратора для определения любого задания с «Доски заданий» в план работ
 * с выбором даты выполнения и назначением конкретного исполнителя (или бригады исполнителей).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAssignBoardTaskToPlanDialog(
    task: TaskDocument,
    allEmployees: List<CorporateEmployee>,
    todayEpochDay: Long,
    onDismiss: () -> Unit,
    onConfirmAssign: (
        assigneeIds: List<String>,
        targetEpochDay: Long,
        deadlineTime: String
    ) -> Unit
) {
    var filterOnlyMatchingSubdivision by remember { mutableStateOf(false) }
    val filteredEmployees = remember(allEmployees, task, filterOnlyMatchingSubdivision) {
        val sorted = allEmployees.sortedWith(
            compareByDescending<CorporateEmployee> { emp ->
                task.isAvailableOnBoardForEmployee(emp, allEmployees)
            }.thenBy { it.fullName }
        )
        if (!filterOnlyMatchingSubdivision) {
            sorted
        } else {
            val matching = sorted.filter { emp ->
                emp.groupName.equals(task.groupName, ignoreCase = true) ||
                    emp.siteName.equals(task.geoLocation.orEmpty(), ignoreCase = true) ||
                    task.boardTargetSiteLabel.contains(emp.groupName, ignoreCase = true)
            }
            matching.ifEmpty { sorted }
        }
    }

    val selectedAssigneeIds = remember(filteredEmployees) {
        val initial = filteredEmployees.firstOrNull()?.id
        mutableStateListOf<String>().apply {
            if (initial != null) add(initial)
        }
    }
    var selectedDateEpochDay by remember(task.dueDateEpochDay, todayEpochDay) {
        mutableLongStateOf(maxOf(task.dueDateEpochDay, todayEpochDay))
    }
    var deadlineTimeInput by remember(task.deadlineTime) {
        mutableStateOf(task.deadlineTime.ifBlank { "08:00–17:00" })
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .fillMaxHeight(0.84f)
                    .testTag("admin_assign_board_task_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = Color(0xFF0284C7)
                        )
                        Column {
                            Text(
                                text = "Определить задание в план работ",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Участок задания: ${task.boardTargetSiteLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Закрыть")
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (task.description.isNotBlank()) {
                            Text(
                                text = task.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Выбор даты плана работ
                Text(
                    text = "Дата включения в план работ:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val dateOptions = listOf(
                        todayEpochDay to "Сегодня",
                        (todayEpochDay + 1L) to "Завтра",
                        (todayEpochDay + 2L) to "Послезавтра"
                    )
                    dateOptions.forEach { (epochDay, label) ->
                        FilterChip(
                            selected = selectedDateEpochDay == epochDay,
                            onClick = { selectedDateEpochDay = epochDay },
                            label = {
                                Text(
                                    text = "$label (${ReportDocumentGenerator.formatEpochDay(epochDay)})",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = deadlineTimeInput,
                    onValueChange = { deadlineTimeInput = it },
                    label = { Text("Время / интервал выполнения в плане") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Выбор исполнителя
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Выберите исполнителя (${selectedAssigneeIds.size}):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FilterChip(
                        selected = filterOnlyMatchingSubdivision,
                        onClick = { filterOnlyMatchingSubdivision = !filterOnlyMatchingSubdivision },
                        label = {
                            Text(
                                text = "Только ${task.groupName.ifBlank { "участок" }}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filteredEmployees.forEach { emp ->
                        val isChecked = selectedAssigneeIds.contains(emp.id)
                        Surface(
                            color = if (isChecked) {
                                Color(0xFFE0F2FE)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isChecked) Color(0xFF0284C7) else Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isChecked) {
                                        if (selectedAssigneeIds.size > 1) {
                                            selectedAssigneeIds.remove(emp.id)
                                        }
                                    } else {
                                        selectedAssigneeIds.add(emp.id)
                                    }
                                }
                                .testTag("admin_plan_assignee_option_${emp.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = emp.fullName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isChecked) Color(0xFF0369A1) else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${emp.role.titleRu} • ${emp.groupName.ifBlank { emp.siteName }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            if (!selectedAssigneeIds.contains(emp.id)) {
                                                selectedAssigneeIds.add(emp.id)
                                            }
                                        } else if (selectedAssigneeIds.size > 1) {
                                            selectedAssigneeIds.remove(emp.id)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                    ) {
                        Text("Отмена")
                    }

                    Button(
                        onClick = {
                            if (selectedAssigneeIds.isNotEmpty()) {
                                onConfirmAssign(
                                    selectedAssigneeIds.toList(),
                                    selectedDateEpochDay,
                                    deadlineTimeInput.trim().ifBlank { "18:00" }
                                )
                            }
                        },
                        enabled = selectedAssigneeIds.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 44.dp)
                            .testTag("confirm_admin_assign_board_task_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "В план работ",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
}
