package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLogDocument
import com.example.data.model.CorporateEmployee
import com.example.data.model.CorporateRole
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskDocument
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.domain.reporting.ReportDocumentGenerator
import com.example.ui.theme.LocalAppThemeTokens
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * 3 ролевых интерфейса (Persona-based UI) главного экрана в стиле Linear / Notion / Apple:
 * 1. WORKER — Интерфейс РАБОЧЕГО / вкладка «Рабочие» для ИТР и Руководителя.
 * 2. ITR — Интерфейс ИТР (Инженер, Мастер): личные задачи ИТР, контроль, горизонтальный скролл дат.
 * 3. DIRECTOR — Интерфейс РУКОВОДИТЕЛЯ (Директор): Executive Dashboard, Donut-график, KPI, риски, лента событий.
 */
enum class PersonaUiMode(
    val titleRu: String,
    val subtitleRu: String
) {
    WORKER("Рабочий", "Сменное задание на сегодня"),
    ITR("ИТР", "Мои задачи, контроль и приёмка"),
    DIRECTOR("Руководитель", "Аналитика, KPI и риски объекта");

    companion object {
        fun defaultForRole(role: CorporateRole): PersonaUiMode = when (role) {
            CorporateRole.WORKER -> WORKER
            CorporateRole.ITR -> ITR
            CorporateRole.HEAD, CorporateRole.ADMIN -> ITR
        }

        fun allowedModesForRole(role: CorporateRole): List<PersonaUiMode> = when (role) {
            CorporateRole.WORKER -> listOf(WORKER)
            CorporateRole.ITR -> listOf(WORKER, ITR)
            CorporateRole.HEAD, CorporateRole.ADMIN -> listOf(WORKER, ITR, DIRECTOR)
        }
    }
}

/**
 * Определение области видимости задач для ИТР и Руководителя:
 * - ALL: Все задачи организации/объекта (полный доступ Администратора / Руководителя)
 * - SUBDIVISION: Задачи тематического подразделения (профильная бригада / служба ИТР)
 * - SITE: Задачи строительного участка (все подразделения на объекте)
 * - PERSONAL: Личные задачи, назначенные сотруднику
 */
enum class ItrScopeFilter(val titleRu: String, val chipLabel: String) {
    ALL("Все задачи", "Все"),
    SUBDIVISION("Моё подразделение", "Бригада"),
    SITE("Весь участок", "Участок"),
    PERSONAL("Мои задачи", "Мои задачи")
}

/**
 * Фильтры-пилюли для интерфейса ИТР (Инженер, Мастер):
 * В работе | На проверке | Проблемы | Выполненные | Все
 */
enum class ItrQuickFilter(val titleRu: String) {
    IN_WORK("В работе"),
    ON_REVIEW("На проверке"),
    PROBLEMS("Проблемы"),
    COMPLETED("Выполненные"),
    ALL("Все")
}

/**
 * Режимы отображения карточек задач на главном экране:
 * 1. COMPACT — Компактный диспетчерский список (до 3 пунктов чек-листа, высокая плотность обзора).
 * 2. TIMELINE — Таймлайн по часам смены (выделенная шкала интервала с ЧЧ:ММ до ЧЧ:ММ слева).
 * 3. QUICK_ACTION — Карточки с быстрыми действиями (весь чек-лист с объёмами + кнопка сдачи в 1 клик).
 */
enum class TaskCardDisplayMode(val titleRu: String) {
    COMPACT("Список"),
    TIMELINE("По часам"),
    QUICK_ACTION("Быстрый отчёт")
}

@Composable
fun TaskDisplayModeSwitcherBar(
    selectedMode: TaskCardDisplayMode,
    onSelectMode: (TaskCardDisplayMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAppThemeTokens.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Вид карточек:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TaskCardDisplayMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isDark) 0.24f else 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    border = if (isSelected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    } else {
                        null
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("task_display_mode_${mode.name}")
                ) {
                    Text(
                        text = mode.titleRu,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

/**
 * Сегментированный переключатель ролевых интерфейсов, отображающий только режимы,
 * доступные уровню прав текущего пользователя:
 * - Рабочий видит только свой список задач
 * - ИТР видит «Рабочие» и «ИТР»
 * - Руководитель / Администратор видит «Рабочие», «ИТР» и «Руководитель»
 */
@Composable
fun PersonaModeSwitcherBar(
    selectedMode: PersonaUiMode,
    onSelectMode: (PersonaUiMode) -> Unit,
    allowedModes: List<PersonaUiMode> = PersonaUiMode.entries,
    labelTransform: (PersonaUiMode) -> String = { it.titleRu },
    modifier: Modifier = Modifier
) {
    val tokens = LocalAppThemeTokens.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (tokens.isDark) 0.55f else 0.72f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("persona_mode_switcher")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            allowedModes.forEach { mode ->
                val isSelected = selectedMode == mode || allowedModes.size == 1
                val displayLabel = labelTransform(mode)
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shadowElevation = if (isSelected && !tokens.isDark) 1.5.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("persona_tab_${mode.name}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp)
                    ) {
                        Text(
                            text = if (allowedModes.size == 1) {
                                "$displayLabel • ${mode.subtitleRu}"
                            } else {
                                displayLabel
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 1. ИНТЕРФЕЙС РАБОЧЕГО (Монтажник)
// Фокус: «Что мне сделать сегодня?». Только текущая дата в шапке, крупные карточки
// без жёстких рамок, локация, огромный чекбокс «Выполнено» на карточке и иконка камеры с фото.
// ============================================================================

@Composable
fun WorkerTodayHeaderCard(
    currentEpochDay: Long,
    selectedEpochDay: Long = currentEpochDay,
    totalTasksToday: Int,
    completedTasksToday: Int,
    headerTitle: String = "Мои задачи",
    headerSubtitle: String? = null,
    isAllDatesSelected: Boolean = false,
    onSelectAllDates: (() -> Unit)? = null,
    onCreateTaskClick: () -> Unit = {},
    onSelectDate: (Long) -> Unit = {},
    isCalendarExpanded: Boolean = false,
    onToggleExpandCalendar: () -> Unit = {}
) {
    val tokens = LocalAppThemeTokens.current
    val dateText = remember(selectedEpochDay) {
        ReportDocumentGenerator.formatEpochDay(selectedEpochDay)
    }
    val dayRelationText = if (isAllDatesSelected) {
        "Все даты"
    } else {
        when (selectedEpochDay) {
            currentEpochDay -> "Сегодня • $dateText"
            currentEpochDay + 1L -> "Завтра • $dateText"
            currentEpochDay - 1L -> "Вчера • $dateText"
            else -> dateText
        }
    }
    val russianLocale = remember { Locale.forLanguageTag("ru-RU") }
    val dayStripOffsets = remember { (-1..4).toList() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Верхняя строка: заголовок + компактный селектор даты (без лишней рамки и дубля кнопки «+ Задача»)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = headerSubtitle ?: if (totalTasksToday > 0) {
                        "Выполнено на смену: $completedTasksToday из $totalTasksToday"
                    } else {
                        "Сменное задание и контроль объёмов"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isDark) 0.16f else 0.1f),
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleExpandCalendar)
                    .testTag("worker_expand_calendar_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = dayRelationText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
        }

        // Воздушный горизонтальный скролл дат прямо на фоне
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onSelectAllDates != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isAllDatesSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    shadowElevation = if (!tokens.isDark && !isAllDatesSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onSelectAllDates)
                        .testTag("worker_date_pill_all")
                ) {
                    Text(
                        text = "Все даты",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isAllDatesSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isAllDatesSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
            dayStripOffsets.forEach { offset ->
                val dayEpoch = currentEpochDay + offset
                val localDate = remember(dayEpoch) { LocalDate.ofEpochDay(dayEpoch) }
                val isSelected = !isAllDatesSelected && dayEpoch == selectedEpochDay
                val isToday = dayEpoch == currentEpochDay
                val shortDow = remember(localDate) {
                    localDate.dayOfWeek.getDisplayName(TextStyle.SHORT, russianLocale)
                        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(russianLocale) else it.toString() }
                }
                val pillText = when (offset) {
                    -1 -> "Вчера, ${localDate.dayOfMonth}"
                    0 -> "Сегодня, ${localDate.dayOfMonth}"
                    1 -> "Завтра, ${localDate.dayOfMonth}"
                    else -> "$shortDow, ${localDate.dayOfMonth}.${String.format(Locale.US, "%02d", localDate.monthValue)}"
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        isToday -> MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isDark) 0.16f else 0.1f)
                        else -> MaterialTheme.colorScheme.surface
                    },
                    shadowElevation = if (!tokens.isDark && !isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onSelectDate(dayEpoch) }
                ) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            isToday -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun WorkerPersonaTaskCard(
    task: TaskDocument,
    onOpenDetail: () -> Unit,
    onQuickComplete: () -> Unit = {},
    onToggleSubtask: (String) -> Unit = {},
    canApprove: Boolean = false,
    showAssigneeName: Boolean = false,
    availableEmployees: List<CorporateEmployee> = emptyList(),
    expectedXp: Int? = null,
    onApproveTask: (() -> Unit)? = null,
    onRejectTask: (() -> Unit)? = null,
    displayMode: TaskCardDisplayMode = TaskCardDisplayMode.COMPACT
) {
    val tokens = LocalAppThemeTokens.current
    val doneColor = tokens.statusDoneColor
    val targetVol = task.effectiveTargetVolume
    val completedVol = task.effectiveCompletedVolume
    val unitLabel = task.effectiveVolumeUnit.ifBlank { "шт" }
    val pct = task.completionPercent()
    val progressRatio = (pct / 100f).coerceIn(0f, 1f)
    val subtasks = remember(task.subtaskItems) { task.decodedSubtasks() }
    val doneCount = subtasks.count { it.isDone }
    val requiredPhotos = task.minPhotoCount.toInt()
    val currentPhotos = task.photoItems.size
    val taskStatusColor = statusColor(task.taskStatus)
    val displayAssigneeName = remember(task.assigneeName, task.tags, availableEmployees) {
        task.resolveDisplayAssigneeName(availableEmployees)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = tokens.cardShadowElevationDp.dp,
        border = if (tokens.cardBorderWidthDp > 0f) {
            BorderStroke(tokens.cardBorderWidthDp.dp, tokens.cardBorderColor)
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail)
            .testTag("task_card_${task.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Заголовок + минималистичный статус с цветной точкой (без громоздких рамок)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(top = 3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(taskStatusColor)
                    )
                    Text(
                        text = task.taskStatus.titleRu,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = taskStatusColor
                    )
                }
            }

            if (task.taskPriority.weight >= TaskPriority.HIGH.weight ||
                task.carryoverCount > 0L ||
                (expectedXp != null && expectedXp > 0 && !task.taskStatus.isTerminalOrDone)
            ) {
                val prioColor = priorityColor(task.taskPriority)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task.taskPriority.weight >= TaskPriority.HIGH.weight) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = prioColor.copy(alpha = 0.13f)
                        ) {
                            Text(
                                text = task.taskPriority.titleRu,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = prioColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (task.carryoverCount > 0L) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFD97706).copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Перенос ×${task.carryoverCount}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFD97706),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (expectedXp != null && expectedXp > 0 && !task.taskStatus.isTerminalOrDone) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF7C3AED).copy(alpha = 0.11f)
                        ) {
                            Text(
                                text = "+$expectedXp XP",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF6D28D9),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // 2. Единый лаконичный прогресс (цифры + тонкая линия 3dp + превью пунктов чек-листа)
            if (targetVol > 0.0 || subtasks.isNotEmpty()) {
                val summaryLabel = when {
                    subtasks.isNotEmpty() && targetVol > 0.0 ->
                        "Чек-лист: $doneCount/${subtasks.size} • ${SubtaskItem.formatVolumeNumber(completedVol)} / ${SubtaskItem.formatVolumeNumber(targetVol)} $unitLabel"
                    targetVol > 0.0 -> "${SubtaskItem.formatVolumeNumber(completedVol)} / ${SubtaskItem.formatVolumeNumber(targetVol)} $unitLabel"
                    subtasks.isNotEmpty() -> "Чек-лист: $doneCount из ${subtasks.size} пунктов"
                    else -> ""
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (summaryLabel.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = summaryLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (pct >= 100) doneColor else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { progressRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = if (pct >= 100) doneColor else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    if (subtasks.isNotEmpty()) {
                        val visibleSubtasks = if (displayMode == TaskCardDisplayMode.QUICK_ACTION) {
                            subtasks
                        } else {
                            subtasks.take(3)
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            visibleSubtasks.forEach { sub ->
                                val subDone = sub.isDone || sub.progressPercent >= 100
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onToggleSubtask(sub.id) }
                                        .padding(vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = if (subDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (subDone) doneColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = sub.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (subDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (sub.effectiveTargetVolume > 0.0) {
                                        Text(
                                            text = "${SubtaskItem.formatVolumeNumber(sub.effectiveCompletedVolume)}/${SubtaskItem.formatVolumeNumber(sub.effectiveTargetVolume)} ${sub.effectiveUnit}".trim(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (subDone) doneColor else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (displayMode != TaskCardDisplayMode.QUICK_ACTION && subtasks.size > 3) {
                                Text(
                                    text = "+ ещё ${subtasks.size - 3} п. в чек-листе",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            if (displayMode == TaskCardDisplayMode.TIMELINE && task.deadlineTime.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isDark) 0.16f else 0.09f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PendingActions,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Слот смены: ${task.formattedTimeLabel()}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (task.parsedStartTime.isNotBlank()) {
                            Text(
                                text = "${task.parsedStartTime} → ${task.parsedEndTime}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (displayMode == TaskCardDisplayMode.QUICK_ACTION &&
                !task.taskStatus.isTerminalOrDone &&
                task.taskStatus != TaskStatus.ON_REVIEW
            ) {
                val needPhotosBeforeSubmit = task.requiresPhotoReport && !task.hasEnoughPhotos()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (needPhotosBeforeSubmit) {
                        OutlinedButton(
                            onClick = onOpenDetail,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Прикрепить фото ($currentPhotos/$requiredPhotos)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Button(
                            onClick = onQuickComplete,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = doneColor,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .testTag("quick_complete_btn_${task.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (task.requiresApproval) "Сдать в 1 клик" else "Завершить в 1 клик",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 3. Тихая мета-строка: исполнитель / локация · фото · интервал времени
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val metaLeft = buildString {
                    if (showAssigneeName && displayAssigneeName.isNotBlank()) {
                        append(displayAssigneeName)
                        append(" · ")
                    }
                    append(task.geoLocation.orEmpty().ifBlank { "Участок №1" })
                    if (task.deadlineTime.isNotBlank()) {
                        append(" · ${task.formattedTimeLabel()}")
                    }
                }
                Text(
                    text = metaLeft,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (task.requiresPhotoReport) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Фотоотчёт",
                            tint = if (currentPhotos >= requiredPhotos && requiredPhotos > 0) doneColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (requiredPhotos > 0) "$currentPhotos/$requiredPhotos" else "$currentPhotos",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (currentPhotos >= requiredPhotos && requiredPhotos > 0) doneColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (canApprove &&
                (task.taskStatus == TaskStatus.ON_REVIEW ||
                    (task.taskStatus == TaskStatus.IN_PROGRESS && pct >= 100 && currentPhotos > 0)) &&
                onApproveTask != null &&
                onRejectTask != null
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onApproveTask,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = doneColor,
                            contentColor = if (tokens.isHighContrastField) Color(0xFF111312) else Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Text("Принять", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onRejectTask)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Отклонить",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            if (!task.rejectionReason.isNullOrBlank() && task.taskStatus == TaskStatus.REJECTED) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Возврат: ${task.rejectionReason}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

// ============================================================================
// 2. ИНТЕРФЕЙС ИТР (Инженер, Мастер)
// Фокус: Контроль, распределение, проверка.
// Сверху компактный горизонтальный скролл дат (полоска дней недели),
// под ним — горизонтальные пилюли-фильтры: В работе | На проверке | Проблемы | Все.
// Карточки среднего размера с прогресс-баром, статусом и аватаркой исполнителя.
// ============================================================================

@Composable
fun ItrHorizontalDateStrip(
    currentEpochDay: Long,
    selectedEpochDay: Long,
    allVisibleTasks: List<TaskDocument>,
    onSelectDate: (Long) -> Unit,
    onCreateTaskForDate: (Long) -> Unit,
    onToggleFullCalendar: () -> Unit = {},
    isFullCalendarExpanded: Boolean = false,
    activeEmployee: CorporateEmployee? = null,
    selectedScope: ItrScopeFilter = ItrScopeFilter.SUBDIVISION,
    allCount: Int = 0,
    subdivisionCount: Int = 0,
    siteCount: Int = 0,
    personalCount: Int = 0,
    onSelectScope: (ItrScopeFilter) -> Unit = {}
) {
    val tokens = LocalAppThemeTokens.current
    val daysWindow = remember(currentEpochDay) {
        (-3L..10L).map { offset -> currentEpochDay + offset }
    }
    val countByDay = remember(allVisibleTasks) {
        allVisibleTasks
            .filter { it.taskStatus != TaskStatus.ARCHIVED && it.taskStatus != TaskStatus.APPROVED }
            .groupBy { it.dueDateEpochDay }
            .mapValues { it.value.size }
    }
    var scopeMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Верхняя строка прямо на фоне: селектор области видимости (Все / Бригада / Участок / Мои) + выбор даты/периода
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = if (!tokens.isDark) 1.5.dp else 0.dp,
                    border = if (tokens.cardBorderWidthDp > 0f) {
                        BorderStroke(tokens.cardBorderWidthDp.dp, tokens.cardBorderColor)
                    } else {
                        null
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { scopeMenuExpanded = true }
                        .testTag("itr_scope_dropdown_trigger")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = when (selectedScope) {
                                ItrScopeFilter.ALL -> Icons.Default.Dashboard
                                ItrScopeFilter.SUBDIVISION -> Icons.Default.Groups
                                ItrScopeFilter.SITE -> Icons.Default.Apartment
                                ItrScopeFilter.PERSONAL -> Icons.Default.Person
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        val scopeLabel = when (selectedScope) {
                            ItrScopeFilter.ALL -> "Все задачи ($allCount)"
                            ItrScopeFilter.SUBDIVISION -> "Моя бригада ($subdivisionCount)"
                            ItrScopeFilter.SITE -> "Весь участок ($siteCount)"
                            ItrScopeFilter.PERSONAL -> "Мои задачи ($personalCount)"
                        }
                        Text(
                            text = scopeLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = scopeMenuExpanded,
                    onDismissRequest = { scopeMenuExpanded = false }
                ) {
                    if (activeEmployee?.role?.isAdminOrHead == true) {
                        DropdownMenuItem(
                            text = { Text("Все задачи ($allCount)") },
                            leadingIcon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                            onClick = {
                                onSelectScope(ItrScopeFilter.ALL)
                                scopeMenuExpanded = false
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Моя бригада ($subdivisionCount)") },
                        leadingIcon = { Icon(Icons.Default.Groups, contentDescription = null) },
                        onClick = {
                            onSelectScope(ItrScopeFilter.SUBDIVISION)
                            scopeMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Весь участок ($siteCount)") },
                        leadingIcon = { Icon(Icons.Default.Apartment, contentDescription = null) },
                        onClick = {
                            onSelectScope(ItrScopeFilter.SITE)
                            scopeMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Мои задачи ($personalCount)") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        onClick = {
                            onSelectScope(ItrScopeFilter.PERSONAL)
                            scopeMenuExpanded = false
                        }
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isDark) 0.16f else 0.1f),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleFullCalendar)
                    .testTag("itr_calendar_toggle_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Календарь",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    val dateLabel = remember(selectedEpochDay) {
                        ReportDocumentGenerator.formatEpochDay(selectedEpochDay)
                    }
                    Text(
                        text = if (selectedEpochDay == currentEpochDay) "Сегодня" else dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Воздушный горизонтальный скролл дат (iOS / Linear стиль без тяжелой подложки)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val ruLocale = remember { Locale.forLanguageTag("ru") }
            daysWindow.forEach { dayEpoch ->
                val localDate = remember(dayEpoch) { LocalDate.ofEpochDay(dayEpoch) }
                val dayOfWeekShort = remember(localDate, ruLocale) {
                    localDate.dayOfWeek.getDisplayName(TextStyle.SHORT, ruLocale)
                        .replaceFirstChar { it.titlecase(ruLocale) }
                }
                val isSelected = dayEpoch == selectedEpochDay
                val isToday = dayEpoch == currentEpochDay
                val count = countByDay[dayEpoch] ?: 0

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        isToday -> MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isDark) 0.18f else 0.11f)
                        else -> MaterialTheme.colorScheme.surface
                    },
                    shadowElevation = if (!tokens.isDark && !isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .width(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectDate(dayEpoch) }
                        .testTag("itr_date_pill_$dayEpoch")
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = dayOfWeekShort,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = localDate.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        count == 0 -> Color.Transparent
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        isToday -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Панель определения области видимости для ИТР:
 * Тематическое подразделение (бригада) / Строительный участок / Личные задачи
 */
@Composable
fun ItrSubdivisionScopeBar(
    activeEmployee: CorporateEmployee,
    selectedScope: ItrScopeFilter,
    subdivisionCount: Int,
    siteCount: Int,
    personalCount: Int,
    onSelectScope: (ItrScopeFilter) -> Unit,
    modifier: Modifier = Modifier,
    allCount: Int = 0
) {
    val tokens = LocalAppThemeTokens.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (!tokens.isDark) 2.dp else 0.dp,
        border = if (tokens.isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)) else null,
        modifier = modifier.fillMaxWidth()
    ) {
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = activeEmployee.groupName.ifBlank { "Тематическое подразделение" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = activeEmployee.siteName.ifBlank { "Строительный участок" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Селектор области видимости задач ИТР
            val availableScopes = if (activeEmployee.role.isAdminOrHead) {
                ItrScopeFilter.entries
            } else {
                ItrScopeFilter.entries.filter { it != ItrScopeFilter.ALL }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableScopes.forEach { scope ->
                    val isSelected = selectedScope == scope
                    val count = when (scope) {
                        ItrScopeFilter.ALL -> allCount
                        ItrScopeFilter.SUBDIVISION -> subdivisionCount
                        ItrScopeFilter.SITE -> siteCount
                        ItrScopeFilter.PERSONAL -> personalCount
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        modifier = Modifier
                            .clickable { onSelectScope(scope) }
                            .testTag("itr_scope_chip_${scope.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = scope.titleRu,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ) {
                                Text(
                                    text = count.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ItrFilterPillsRow(
    selectedItrFilter: ItrQuickFilter,
    inWorkCount: Int,
    onReviewCount: Int,
    problemsCount: Int,
    completedCount: Int = 0,
    allCount: Int,
    onSelectFilter: (ItrQuickFilter) -> Unit
) {
    val tokens = LocalAppThemeTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ItrQuickFilter.entries.forEach { filter ->
            val isSelected = selectedItrFilter == filter
            val count = when (filter) {
                ItrQuickFilter.IN_WORK -> inWorkCount
                ItrQuickFilter.ON_REVIEW -> onReviewCount
                ItrQuickFilter.PROBLEMS -> problemsCount
                ItrQuickFilter.COMPLETED -> completedCount
                ItrQuickFilter.ALL -> allCount
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                },
                shadowElevation = if (!tokens.isDark && !isSelected) 1.dp else 0.dp,
                border = if (tokens.cardBorderWidthDp > 0f && !isSelected) {
                    BorderStroke(tokens.cardBorderWidthDp.dp, tokens.cardBorderColor)
                } else {
                    null
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelectFilter(filter) }
                    .testTag("itr_filter_pill_${filter.name}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = filter.titleRu,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (count > 0) {
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ItrPersonaTaskCard(
    task: TaskDocument,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onToggleSubtask: ((String) -> Unit)? = null,
    canApprove: Boolean = false,
    availableEmployees: List<CorporateEmployee> = emptyList(),
    expectedXp: Int? = null,
    onQuickComplete: (() -> Unit)? = null,
    onApproveTask: (() -> Unit)? = null,
    onRejectTask: (() -> Unit)? = null,
    displayMode: TaskCardDisplayMode = TaskCardDisplayMode.COMPACT
) {
    val tokens = LocalAppThemeTokens.current
    val doneColor = tokens.statusDoneColor
    val targetVol = task.effectiveTargetVolume
    val completedVol = task.effectiveCompletedVolume
    val unitLabel = task.effectiveVolumeUnit.ifBlank { "шт" }
    val pct = task.completionPercent()
    val subtasks = remember(task.subtaskItems) { task.decodedSubtasks() }
    val doneCount = subtasks.count { it.isDone }
    val taskStatusColor = statusColor(task.taskStatus)
    val displayAssigneeNames = remember(task.assigneeName, task.tags, availableEmployees) {
        task.resolveDisplayAssigneeNames(availableEmployees)
    }
    val displayAssigneeName = remember(displayAssigneeNames, task.assigneeName) {
        if (displayAssigneeNames.isNotEmpty()) {
            displayAssigneeNames.joinToString(", ").take(120)
        } else {
            task.assigneeName
        }
    }
    val initials = remember(displayAssigneeName, displayAssigneeNames) {
        if (displayAssigneeNames.size > 1) {
            "${displayAssigneeNames.size}"
        } else {
            displayAssigneeName
                .trim()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifBlank { "И" }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = tokens.cardShadowElevationDp.dp,
        border = if (tokens.cardBorderWidthDp > 0f) {
            BorderStroke(tokens.cardBorderWidthDp.dp, tokens.cardBorderColor)
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("task_card_${task.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Заголовок + минималистичная точка статуса
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(top = 3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(taskStatusColor)
                    )
                    Text(
                        text = task.taskStatus.titleRu,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = taskStatusColor
                    )
                }
            }

            if (task.taskPriority.weight >= TaskPriority.HIGH.weight ||
                task.carryoverCount > 0L ||
                (expectedXp != null && expectedXp > 0 && !task.taskStatus.isTerminalOrDone)
            ) {
                val prioColor = priorityColor(task.taskPriority)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task.taskPriority.weight >= TaskPriority.HIGH.weight) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = prioColor.copy(alpha = 0.13f)
                        ) {
                            Text(
                                text = task.taskPriority.titleRu,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = prioColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (task.carryoverCount > 0L) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFD97706).copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Перенос ×${task.carryoverCount}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFD97706),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (expectedXp != null && expectedXp > 0 && !task.taskStatus.isTerminalOrDone) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF7C3AED).copy(alpha = 0.11f)
                        ) {
                            Text(
                                text = "+$expectedXp XP",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF6D28D9),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // 2. Единый лаконичный прогресс (цифры + тонкая полоса 3dp + превью контрольного чек-листа)
            if (targetVol > 0.0 || subtasks.isNotEmpty()) {
                val progressRatio = (pct / 100f).coerceIn(0f, 1f)
                val summaryLabel = when {
                    subtasks.isNotEmpty() && targetVol > 0.0 ->
                        "Чек-лист: $doneCount/${subtasks.size} • ${SubtaskItem.formatVolumeNumber(completedVol)} / ${SubtaskItem.formatVolumeNumber(targetVol)} $unitLabel"
                    targetVol > 0.0 -> "${SubtaskItem.formatVolumeNumber(completedVol)} / ${SubtaskItem.formatVolumeNumber(targetVol)} $unitLabel"
                    subtasks.isNotEmpty() -> "Чек-лист: $doneCount из ${subtasks.size} пунктов"
                    else -> ""
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (summaryLabel.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = summaryLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (pct >= 100) doneColor else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { progressRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = if (pct >= 100) doneColor else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    if (subtasks.isNotEmpty()) {
                        val visibleSubtasks = if (displayMode == TaskCardDisplayMode.QUICK_ACTION) {
                            subtasks
                        } else {
                            subtasks.take(3)
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            visibleSubtasks.forEach { sub ->
                                val subDone = sub.isDone || sub.progressPercent >= 100
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .then(
                                            if (onToggleSubtask != null) {
                                                Modifier.clickable { onToggleSubtask(sub.id) }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = if (subDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (subDone) doneColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = sub.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (subDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (sub.effectiveTargetVolume > 0.0) {
                                        Text(
                                            text = "${SubtaskItem.formatVolumeNumber(sub.effectiveCompletedVolume)}/${SubtaskItem.formatVolumeNumber(sub.effectiveTargetVolume)} ${sub.effectiveUnit}".trim(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (subDone) doneColor else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (displayMode != TaskCardDisplayMode.QUICK_ACTION && subtasks.size > 3) {
                                Text(
                                    text = "+ ещё ${subtasks.size - 3} п. в чек-листе",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            if (displayMode == TaskCardDisplayMode.TIMELINE && task.deadlineTime.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isDark) 0.16f else 0.09f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PendingActions,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Слот смены: ${task.formattedTimeLabel()}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (task.parsedStartTime.isNotBlank()) {
                            Text(
                                text = "${task.parsedStartTime} → ${task.parsedEndTime}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 3. Тихая нижняя строка: мини-аватар + исполнитель + фото + время с..до
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = displayAssigneeName.ifBlank { "Без исполнителя" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (task.requiresPhotoReport) {
                        val currentPhotos = task.photoItems.size
                        val requiredPhotos = task.minPhotoCount.toInt()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = if (currentPhotos >= requiredPhotos && requiredPhotos > 0) doneColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (requiredPhotos > 0) "$currentPhotos/$requiredPhotos" else "$currentPhotos",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (currentPhotos >= requiredPhotos && requiredPhotos > 0) doneColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (task.deadlineTime.isNotBlank()) {
                        Text(
                            text = task.formattedTimeLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!task.rejectionReason.isNullOrBlank() && task.taskStatus == TaskStatus.REJECTED) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Возврат: ${task.rejectionReason}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (canApprove &&
                (task.taskStatus == TaskStatus.ON_REVIEW ||
                    (task.taskStatus == TaskStatus.IN_PROGRESS && pct >= 100 && task.photoItems.isNotEmpty())) &&
                onApproveTask != null &&
                onRejectTask != null
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onApproveTask,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = doneColor,
                            contentColor = if (tokens.isHighContrastField) Color(0xFF111312) else Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Text("Принять", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onRejectTask)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Отклонить",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            } else if (displayMode == TaskCardDisplayMode.QUICK_ACTION &&
                !task.taskStatus.isTerminalOrDone &&
                task.taskStatus != TaskStatus.ON_REVIEW &&
                onQuickComplete != null
            ) {
                val currentPhotos = task.photoItems.size
                val requiredPhotos = task.minPhotoCount.toInt()
                val needPhotosBeforeSubmit = task.requiresPhotoReport && !task.hasEnoughPhotos()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (needPhotosBeforeSubmit) {
                        OutlinedButton(
                            onClick = onClick,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Прикрепить фото ($currentPhotos/$requiredPhotos)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Button(
                            onClick = onQuickComplete,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = doneColor,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .testTag("itr_quick_complete_btn_${task.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (task.requiresApproval) "Сдать в 1 клик" else "Завершить в 1 клик",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. ИНТЕРФЕЙС РУКОВОДИТЕЛЯ (Директор) — Executive Dashboard
// Фокус: Аналитика и риски.
// - Круговой график готовности объекта (Donut Chart)
// - Сетка KPI (Просрочено, На проверке, Людей на объекте)
// - Блок «Требуют внимания» (критичные задачи с кнопками «Принять» / «Отклонить»)
// - «Лента событий» (живой лог: кто и какую работу сдал)
// ============================================================================

@Composable
fun DirectorExecutiveDashboard(
    allTasks: List<TaskDocument>,
    activeStaffCount: Int,
    auditLogs: List<AuditLogDocument>,
    availableEmployees: List<CorporateEmployee> = emptyList(),
    onApproveTask: (TaskDocument) -> Unit,
    onRejectTask: (TaskDocument) -> Unit,
    onOpenTaskDetail: (TaskDocument) -> Unit
) {
    val tokens = LocalAppThemeTokens.current
    val doneColor = tokens.statusDoneColor
    val activeTasks = remember(allTasks) {
        allTasks.filter { it.taskStatus != TaskStatus.CANCELLED }
    }
    val completedArchiveTasks = remember(allTasks) {
        allTasks.filter {
            it.taskStatus == TaskStatus.APPROVED || it.taskStatus == TaskStatus.ARCHIVED
        }.sortedByDescending { it.dueDateEpochDay }
    }
    val approvedCount = completedArchiveTasks.size
    val onReviewCount = remember(activeTasks) { activeTasks.count { it.taskStatus == TaskStatus.ON_REVIEW } }
    val overdueCount = remember(activeTasks) {
        activeTasks.count {
            it.taskStatus == TaskStatus.OVERDUE || it.carryoverCount > 0L
        }
    }
    val inProgressCount = remember(activeTasks) {
        activeTasks.count {
            it.taskStatus == TaskStatus.NEW ||
                it.taskStatus == TaskStatus.IN_PROGRESS ||
                it.taskStatus == TaskStatus.REJECTED
        }
    }
    val overdueOrRejectedCount = overdueCount

    val overallReadinessFraction = remember(activeTasks) {
        if (activeTasks.isEmpty()) 0f
        else (activeTasks.sumOf { it.completionPercent() }.toFloat() / (activeTasks.size * 100f)).coerceIn(0f, 1f)
    }
    val totalPlannedVolume = remember(activeTasks) { activeTasks.sumOf { it.effectiveTargetVolume } }
    val totalCompletedVolume = remember(activeTasks) { activeTasks.sumOf { it.effectiveCompletedVolume } }

    // В панели «Требуют внимания» отображаются все задачи, ожидающие решения руководителя (На проверке / Просрочено без возврата).
    // После принятия задача уходит в «Выполненные (Архив)», а после отклонения — возвращается в работу исполнителю.
    val attentionTasks = remember(activeTasks) {
        activeTasks.filter { task ->
            task.taskStatus != TaskStatus.APPROVED &&
                task.taskStatus != TaskStatus.ARCHIVED &&
                task.taskStatus != TaskStatus.REJECTED &&
                task.rejectionReason.isNullOrBlank() &&
                (task.taskStatus == TaskStatus.ON_REVIEW ||
                    task.taskStatus == TaskStatus.OVERDUE ||
                    (task.taskStatus == TaskStatus.IN_PROGRESS && task.completionPercent() >= 100 && task.photoItems.isNotEmpty()))
        }
    }
    val allActiveTasks = remember(activeTasks) {
        activeTasks.filter {
            it.taskStatus != TaskStatus.APPROVED && it.taskStatus != TaskStatus.ARCHIVED
        }
    }
    var directorSectionTab by remember { mutableStateOf(0) } // 0 = На приёмке, 1 = Все в работе, 2 = Выполненные (Архив)

    // Живая лента событий из истории задач и журнала аудита
    val recentEvents = remember(activeTasks, auditLogs) {
        val taskEvents = activeTasks.flatMap { task ->
            task.decodedHistory().map { entry ->
                Triple(entry.timestampText, entry.actorName, "${task.title}: ${entry.note}")
            }
        }
        val auditEvents = auditLogs.take(6).map { log ->
            Triple("Недавно", log.actorName, log.details)
        }
        (taskEvents.asReversed() + auditEvents).take(6)
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1. Круговой график готовности объекта (Donut Chart)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = tokens.cardShadowElevationDp.dp,
            border = if (tokens.cardBorderWidthDp > 0f) {
                BorderStroke(tokens.cardBorderWidthDp.dp, tokens.cardBorderColor)
            } else {
                null
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("director_readiness_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Круговой Donut-график
                val primaryColor = MaterialTheme.colorScheme.primary
                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                Box(
                    modifier = Modifier.size(104.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(92.dp)) {
                        val strokeWidth = 11.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = if (overallReadinessFraction >= 1f) doneColor else primaryColor,
                            startAngle = -90f,
                            sweepAngle = 360f * overallReadinessFraction,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val readinessPct = (overallReadinessFraction * 100f).toInt()
                        Text(
                            text = "$readinessPct%",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$approvedCount из ${activeTasks.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Готовность объекта",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (totalPlannedVolume > 0.0) {
                        Text(
                            text = "${SubtaskItem.formatVolumeNumber(totalCompletedVolume)} / ${SubtaskItem.formatVolumeNumber(totalPlannedVolume)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            LegendRowItem(color = doneColor, label = "Принято", count = approvedCount)
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            LegendRowItem(color = MaterialTheme.colorScheme.primary, label = "В работе", count = inProgressCount)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            LegendRowItem(color = Color(0xFF7C3AED), label = "Проверка", count = onReviewCount)
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            LegendRowItem(color = Color(0xFFDC2626), label = "Риски", count = overdueOrRejectedCount)
                        }
                    }
                }
            }
        }

        // 2. Сетка KPI (Просрочено | На проверке | Людей на объекте)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DirectorKpiTile(
                title = "Просрочено",
                value = overdueOrRejectedCount.toString(),
                accentColor = if (overdueOrRejectedCount > 0) Color(0xFFDC2626) else doneColor,
                icon = Icons.Default.ErrorOutline,
                modifier = Modifier.weight(1f)
            )
            DirectorKpiTile(
                title = "На проверке",
                value = onReviewCount.toString(),
                accentColor = Color(0xFF7C3AED),
                icon = Icons.Default.PendingActions,
                modifier = Modifier.weight(1f)
            )
            DirectorKpiTile(
                title = "На объекте",
                value = "$activeStaffCount чел.",
                accentColor = MaterialTheme.colorScheme.primary,
                icon = Icons.Default.Groups,
                modifier = Modifier.weight(1f)
            )
        }

        // 3. Блок «Требуют внимания» и вкладка «Выполненные задачи (Архив)»
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = tokens.cardShadowElevationDp.dp,
            border = if (tokens.cardBorderWidthDp > 0f) {
                BorderStroke(tokens.cardBorderWidthDp.dp, tokens.cardBorderColor)
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Переключатель вкладок: На приёмке | Все в работе | Выполненные
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val isAttentionTab = directorSectionTab == 0
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isAttentionTab) MaterialTheme.colorScheme.surface else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { directorSectionTab = 0 }
                                .testTag("director_tab_attention")
                        ) {
                            Text(
                                text = "Внимание (${attentionTasks.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isAttentionTab) FontWeight.Bold else FontWeight.Medium,
                                color = if (isAttentionTab) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }

                        val isAllActiveTab = directorSectionTab == 1
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isAllActiveTab) MaterialTheme.colorScheme.surface else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { directorSectionTab = 1 }
                                .testTag("director_tab_all_active")
                        ) {
                            Text(
                                text = "В работе (${allActiveTasks.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isAllActiveTab) FontWeight.Bold else FontWeight.Medium,
                                color = if (isAllActiveTab) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }

                        val isCompletedTab = directorSectionTab == 2
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isCompletedTab) MaterialTheme.colorScheme.surface else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { directorSectionTab = 2 }
                                .testTag("director_tab_completed")
                        ) {
                            Text(
                                text = "Готово (${completedArchiveTasks.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isCompletedTab) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCompletedTab) doneColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }

                if (directorSectionTab == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Требуют внимания",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Приёмка работ и устранение отклонений в один клик",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${attentionTasks.size}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (attentionTasks.isEmpty()) {
                        Text(
                            text = "Критических отклонений и задач, ожидающих приёмки, сейчас нет.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        attentionTasks.forEach { task ->
                            val tVol = task.effectiveTargetVolume
                            val cVol = task.effectiveCompletedVolume
                            val uLbl = task.effectiveVolumeUnit.ifBlank { "шт" }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenTaskDetail(task) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (tVol > 0.0) {
                                            Text(
                                                text = "${SubtaskItem.formatVolumeNumber(cVol)} / ${SubtaskItem.formatVolumeNumber(tVol)} $uLbl",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${task.resolveDisplayAssigneeName(availableEmployees)} • ${task.geoLocation.orEmpty().ifBlank { "Участок №1" }} • 📷 ${task.photoItems.size}/${task.minPhotoCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onApproveTask(task) },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = doneColor,
                                                contentColor = if (tokens.isHighContrastField) Color(0xFF111312) else Color.White
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Принять", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = { onRejectTask(task) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Отклонить", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (directorSectionTab == 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Все активные задачи",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Все задачи объекта и подразделений, находящиеся в работе",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${allActiveTasks.size}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (allActiveTasks.isEmpty()) {
                        Text(
                            text = "Активных задач в работе сейчас нет.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        allActiveTasks.forEach { task ->
                            val tVol = task.effectiveTargetVolume
                            val cVol = task.effectiveCompletedVolume
                            val uLbl = task.effectiveVolumeUnit.ifBlank { "шт" }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenTaskDetail(task) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = task.taskStatus.titleRu,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    val volSuffix = if (tVol > 0.0) {
                                        " • ${SubtaskItem.formatVolumeNumber(cVol)} / ${SubtaskItem.formatVolumeNumber(tVol)} $uLbl"
                                    } else {
                                        ""
                                    }
                                    Text(
                                        text = "${task.resolveDisplayAssigneeName(availableEmployees)} • ${task.groupName.ifBlank { task.geoLocation.orEmpty() }} • ${ReportDocumentGenerator.formatEpochDay(task.dueDateEpochDay)}$volSuffix • 📷 ${task.photoItems.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (task.taskStatus == TaskStatus.ON_REVIEW) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = { onApproveTask(task) },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = doneColor,
                                                    contentColor = if (tokens.isHighContrastField) Color(0xFF111312) else Color.White
                                                ),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Принять", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { onRejectTask(task) },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Отклонить", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Выполненные задачи (Архив)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Принятые и подтверждённые отчёты по объекту",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = doneColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "${completedArchiveTasks.size}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = doneColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (completedArchiveTasks.isEmpty()) {
                        Text(
                            text = "Принятых задач в архиве пока нет.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        completedArchiveTasks.forEach { task ->
                            val tVol = task.effectiveTargetVolume
                            val cVol = task.effectiveCompletedVolume
                            val uLbl = task.effectiveVolumeUnit.ifBlank { "шт" }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = doneColor.copy(alpha = 0.08f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenTaskDetail(task) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (tVol > 0.0) {
                                            Text(
                                                text = "${SubtaskItem.formatVolumeNumber(cVol)} / ${SubtaskItem.formatVolumeNumber(tVol)} $uLbl",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = doneColor
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Исполнитель: ${task.resolveDisplayAssigneeName(availableEmployees)} • Дата: ${ReportDocumentGenerator.formatEpochDay(task.dueDateEpochDay)} • 📷 ${task.photoItems.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!task.approvedByName.isNullOrBlank()) {
                                        Text(
                                            text = "Принял: ${task.approvedByName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = doneColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. «Лента событий» (живой лог: кто и какую работу сдал)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = tokens.cardShadowElevationDp.dp,
            border = if (tokens.cardBorderWidthDp > 0f) {
                BorderStroke(tokens.cardBorderWidthDp.dp, tokens.cardBorderColor)
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Лента событий",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (recentEvents.isEmpty()) {
                    Text(
                        text = "События появятся по мере выполнения и приёмки работ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    recentEvents.forEach { (timeLabel, actorName, description) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 5.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$actorName • $timeLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendRowItem(
    color: Color,
    label: String,
    count: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DirectorKpiTile(
    title: String,
    value: String,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAppThemeTokens.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = tokens.cardShadowElevationDp.dp,
        border = if (tokens.cardBorderWidthDp > 0f) {
            BorderStroke(tokens.cardBorderWidthDp.dp, tokens.cardBorderColor)
        } else {
            null
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
