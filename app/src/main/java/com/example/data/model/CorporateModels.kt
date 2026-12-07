package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

enum class CorporateRole(
    val code: String,
    val titleRu: String,
    val hierarchyLevel: Int,
    val badgeDescription: String
) {
    WORKER(
        code = "WORKER",
        titleRu = "Рабочий",
        hierarchyLevel = 1,
        badgeDescription = "Личные задачи, фотоотчёты, отчёт по выполненному объёму"
    ),
    ITR(
        code = "ITR",
        titleRu = "ИТР",
        hierarchyLevel = 2,
        badgeDescription = "Постановка задач рабочим, приёмка фотоотчётов, сводный отчёт по подразделению"
    ),
    HEAD(
        code = "HEAD",
        titleRu = "Руководитель участка",
        hierarchyLevel = 3,
        badgeDescription = "Управление участком, контроль ИТР и рабочих, утверждение ролей"
    ),
    ADMIN(
        code = "ADMIN",
        titleRu = "Администратор",
        hierarchyLevel = 4,
        badgeDescription = "Полные права администратора системы без ограничений"
    );

    val hierarchyWeight: Int
        get() = hierarchyLevel

    val isAdmin: Boolean
        get() = this == ADMIN

    val isAdminOrHead: Boolean
        get() = this == ADMIN || this == HEAD

    val isSupervisor: Boolean
        get() = this != WORKER

    val shortTitleRu: String
        get() = when (this) {
            WORKER -> "Рабочий"
            ITR -> "ИТР"
            HEAD -> "Руководитель"
            ADMIN -> "Администратор"
        }

    fun canAssignTo(targetRole: CorporateRole): Boolean {
        return when (this) {
            ADMIN, HEAD -> true
            ITR -> targetRole == ITR || targetRole == WORKER
            WORKER -> targetRole == WORKER
        }
    }

    fun canAssignToOtherEmployees(): Boolean = this == ADMIN || this == HEAD || this == ITR

    fun canApproveReportOf(assigneeRole: CorporateRole): Boolean {
        return when (this) {
            ADMIN, HEAD -> true
            ITR -> assigneeRole == WORKER
            WORKER -> false
        }
    }

    fun canExportConsolidatedPersonnelReport(): Boolean = this == ADMIN || this == HEAD || this == ITR

    fun canManageTemplatesAndGroups(): Boolean = this == ADMIN || this == HEAD

    companion object {
        fun fromCode(code: String): CorporateRole =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: WORKER
    }
}

enum class TaskPriority(val code: String, val titleRu: String, val weight: Int) {
    LOW("LOW", "Низкий", 1),
    MEDIUM("MEDIUM", "Средний", 2),
    HIGH("HIGH", "Высокий", 3),
    CRITICAL("CRITICAL", "Критический", 4),
    EMERGENCY("EMERGENCY", "Аварийный", 5);

    companion object {
        fun fromCode(code: String): TaskPriority =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: MEDIUM
    }
}

enum class TaskStatus(val code: String, val titleRu: String) {
    NEW("NEW", "Новая"),
    IN_PROGRESS("IN_PROGRESS", "В работе"),
    ON_REVIEW("ON_REVIEW", "На проверке"),
    APPROVED("APPROVED", "Подтверждена"),
    REJECTED("REJECTED", "Отклонена"),
    OVERDUE("OVERDUE", "Просрочена"),
    CANCELLED("CANCELLED", "Отменена"),
    ARCHIVED("ARCHIVED", "В архиве");

    val isTerminalOrDone: Boolean
        get() = this == APPROVED || this == CANCELLED || this == ARCHIVED

    val isEligibleForCarryover: Boolean
        get() = this == NEW || this == IN_PROGRESS || this == REJECTED || this == OVERDUE

    companion object {
        fun fromCode(code: String): TaskStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: NEW
    }
}

enum class RecurrenceRule(val code: String, val titleRu: String) {
    NONE("NONE", "Без повтора"),
    DAILY("DAILY", "Ежедневно"),
    WEEKDAYS("WEEKDAYS", "По будням (Пн–Пт)"),
    WEEKLY("WEEKLY", "Еженедельно"),
    MONTHLY("MONTHLY", "Ежемесячно"),
    CUSTOM("CUSTOM", "По спец. графику СМР");

    /**
     * Возвращает следующую календарную дату (epochDay) после [fromEpochDay] согласно правилу повторения.
     */
    fun nextOccurrenceEpochDay(fromEpochDay: Long): Long {
        return when (this) {
            NONE -> fromEpochDay
            DAILY -> fromEpochDay + 1L
            WEEKDAYS -> {
                var candidate = fromEpochDay + 1L
                while (true) {
                    val dow = LocalDate.ofEpochDay(candidate).dayOfWeek
                    if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                        return candidate
                    }
                    candidate += 1L
                }
                @Suppress("UNREACHABLE_CODE")
                candidate
            }
            WEEKLY -> fromEpochDay + 7L
            MONTHLY -> LocalDate.ofEpochDay(fromEpochDay).plusMonths(1L).toEpochDay()
            CUSTOM -> fromEpochDay + 3L
        }
    }

    /**
     * Генерирует список календарных дней (epochDay) от [startEpochDay] на горизонт планирования
     * для размещения повторяющейся задачи в календаре.
     */
    fun generateOccurrenceEpochDays(startEpochDay: Long): List<Long> {
        return when (this) {
            NONE -> listOf(startEpochDay)
            DAILY -> (0L until 30L).map { startEpochDay + it }
            WEEKDAYS -> {
                val result = mutableListOf<Long>()
                for (offset in 0L..44L) {
                    val candidate = startEpochDay + offset
                    val dow = LocalDate.ofEpochDay(candidate).dayOfWeek
                    if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                        result.add(candidate)
                        if (result.size >= 30) break
                    }
                }
                result.ifEmpty { listOf(startEpochDay) }
            }
            WEEKLY -> (0L until 12L).map { startEpochDay + it * 7L }
            MONTHLY -> {
                val startDate = LocalDate.ofEpochDay(startEpochDay)
                (0L until 6L).map { startDate.plusMonths(it).toEpochDay() }
            }
            CUSTOM -> (0L until 10L).map { startEpochDay + it * 3L }
        }
    }

    companion object {
        fun fromCode(code: String): RecurrenceRule =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: NONE
    }
}

enum class ReportType(
    val code: String,
    val titleRu: String,
    val subtitleRu: String,
    val isConsolidatedOnly: Boolean = false
) {
    NEXT_DAY_PLAN(
        code = "NEXT_DAY_PLAN",
        titleRu = "План работ на следующий день",
        subtitleRu = "Выгрузка плана работ на следующий день, на указанную дату или на указанный период"
    ),
    DAILY_REPORT(
        code = "DAILY_REPORT",
        titleRu = "Отчет за текущий день",
        subtitleRu = "Выгрузка только отчёта о выполненных работах за текущий день, на указанную дату или за период"
    ),
    COMBINED_DAILY_AND_PLAN(
        code = "COMBINED_DAILY_AND_PLAN",
        titleRu = "Отчет за текущий день и план работ на следующий день (на 1 странице)",
        subtitleRu = "Совмещённая выгрузка на одной странице: Блок 1 — Отчёт за текущий день + Блок 2 — План работ на следующий день"
    ),
    PERIOD_REPORT(
        code = "PERIOD_REPORT",
        titleRu = "Отчёт за произвольный период",
        subtitleRu = "Сводная выгрузка выполненных работ по дням, исполнителям и подразделениям за выбранный период"
    ),
    PHOTO_QUALITY(
        code = "PHOTO_QUALITY",
        titleRu = "Отчёт по фотоотчётам (контроль качества)",
        subtitleRu = "Реестр задач с фотофиксацией, количеством снимков, геометками и комментариями"
    ),
    OVERDUE_CARRYOVER(
        code = "OVERDUE_CARRYOVER",
        titleRu = "Отчёт по просрочкам и переносам",
        subtitleRu = "Задачи с автоматическим переносом, остатком объёма и числом сдвигов дедлайна"
    ),
    APPROVAL_SLA(
        code = "APPROVAL_SLA",
        titleRu = "Отчёт по проверке отчётов (SLA)",
        subtitleRu = "Отправлено на проверку, подтверждено, отклонено и оперативность проверяющих ИТР",
        isConsolidatedOnly = true
    ),
    DISCIPLINE_RATING(
        code = "DISCIPLINE_RATING",
        titleRu = "Рейтинг исполнительской дисциплины",
        subtitleRu = "Рейтинг сотрудников по соблюдению сроков и доле подтверждённых с первого раза отчётов",
        isConsolidatedOnly = true
    ),
    GROUP_SITE_SUMMARY(
        code = "GROUP_SITE_SUMMARY",
        titleRu = "Сводка по бригадам и участку",
        subtitleRu = "Сравнительная выработка по группам, загрузка персонала и процент закрытия нарядов",
        isConsolidatedOnly = true
    ),
    IDLE_ACTIVITY(
        code = "IDLE_ACTIVITY",
        titleRu = "Отчёт по простоям и активности",
        subtitleRu = "Контроль отсутствия активных закрытий и длительных задержек по исполнителям",
        isConsolidatedOnly = true
    ),
    RECURRING_EXECUTION(
        code = "RECURRING_EXECUTION",
        titleRu = "Выполнение регулярных регламентов",
        subtitleRu = "Статистика соблюдения ежедневных и еженедельных регламентных проверок"
    ),
    PERIOD_COMPARISON(
        code = "PERIOD_COMPARISON",
        titleRu = "Сравнительный отчёт за два периода",
        subtitleRu = "Динамика выполнения, просрочек и фотофиксации относительно предыдущей недели"
    ),
    INDIVIDUAL_1ON1(
        code = "INDIVIDUAL_1ON1",
        titleRu = "Индивидуальная карточка сотрудника (1:1)",
        subtitleRu = "Персональная выборка выполненных задач, объёмов, возвратов на доработку и комментариев"
    ),
    PRIORITY_DISTRIBUTION(
        code = "PRIORITY_DISTRIBUTION",
        titleRu = "Распределение задач по приоритетам",
        subtitleRu = "Разрез по 5 приоритетам (от Низкого до Аварийного), доле закрытия и просрочкам"
    ),
    GAMIFICATION_SUMMARY(
        code = "GAMIFICATION_SUMMARY",
        titleRu = "Прогрессия персонала (RPG и рейтинги)",
        subtitleRu = "Уровни, XP за период, ранги, серии, репутация, достижения и квесты с учётом прав доступа"
    ),
    CUSTOM(
        code = "CUSTOM",
        titleRu = "Пользовательский отчёт (Конструктор)",
        subtitleRu = "Настраиваемый набор колонок, группировок и фильтров по шаблону"
    );

    fun formatTitleWithDate(dateText: String): String {
        return when (this) {
            DAILY_REPORT -> "Отчет за текущий день ($dateText)"
            COMBINED_DAILY_AND_PLAN -> "Отчет за текущий день ($dateText) и план работ на следующий день (на 1 странице)"
            else -> titleRu
        }
    }

    companion object {
        fun fromCode(code: String): ReportType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: DAILY_REPORT
    }
}

enum class SheetLayout(val code: String, val titleRu: String, val shortRu: String) {
    SINGLE_SHEET(
        "SINGLE_SHEET",
        "На одном листе (Раздел 1: Отчёт за день + Раздел 2: План на следующий день)",
        "На 1 листе (Отчёт + План)"
    ),
    SPLIT_SHEETS(
        "SPLIT_SHEETS",
        "На раздельных листах (Лист 1: Отчёт за день / Лист 2: План на следующий день)",
        "На 2 листах (Отчёт / План)"
    );

    companion object {
        fun fromCode(code: String): SheetLayout =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SPLIT_SHEETS
    }
}

enum class ExportFormat(val code: String, val extension: String, val mimeType: String) {
    PDF("PDF", "pdf", "application/pdf"),
    XLSX("XLSX", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    DOCX("DOCX", "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    CSV("CSV", "csv", "text/csv");

    companion object {
        fun fromCode(code: String): ExportFormat =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PDF
    }
}

data class CorporateEmployee(
    val id: String,
    val fullName: String,
    val shortName: String,
    val position: String,
    val role: CorporateRole,
    val groupId: String,
    val groupName: String,
    val siteId: String,
    val siteName: String,
    val supervisorId: String?,
    val phone: String,
    val email: String,
    val personnelNumber: String = ""
)

data class WorkGroup(
    val id: String,
    val name: String,
    val siteId: String,
    val siteName: String,
    val supervisorId: String,
    val supervisorName: String,
    val specialization: String
)

/**
 * Пункт чек-листа с обязательным учётом объёма выполнения по каждому пункту (шт, кг, м² и др.).
 * Пункт считается выполненным (isDone = true) при достижении 100% планового объёма.
 */
data class SubtaskItem(
    val id: String,
    val title: String,
    val isDone: Boolean,
    val targetVolume: Double = 1.0,
    val completedVolume: Double = 0.0,
    val unit: String = "шт"
) {
    val effectiveTargetVolume: Double
        get() = if (targetVolume > 0.0) targetVolume else 1.0

    val effectiveCompletedVolume: Double
        get() = when {
            targetVolume > 0.0 -> completedVolume.coerceAtLeast(0.0)
            isDone -> 1.0
            else -> completedVolume.coerceIn(0.0, 1.0)
        }

    val effectiveUnit: String
        get() = unit.trim().ifBlank { "шт" }

    val hasVolume: Boolean
        get() = true

    val progressPercent: Int
        get() = if (targetVolume > 0.0) {
            ((completedVolume / targetVolume) * 100.0).toInt().coerceIn(0, 100)
        } else {
            if (isDone) 100 else ((effectiveCompletedVolume / effectiveTargetVolume) * 100.0).toInt().coerceIn(0, 100)
        }

    fun formatVolumeStatus(): String {
        val u = effectiveUnit
        val cStr = formatVolumeNumber(effectiveCompletedVolume)
        val tStr = formatVolumeNumber(effectiveTargetVolume)
        return "выполнено $cStr из $tStr $u ($progressPercent%)"
    }

    fun formatConcreteVolumeForReport(index: Int? = null): String {
        val prefix = if (index != null) "$index) " else ""
        val u = effectiveUnit
        val cStr = formatVolumeNumber(effectiveCompletedVolume)
        val tStr = formatVolumeNumber(effectiveTargetVolume)
        val pct = progressPercent
        return if (pct < 100) {
            val rem = (effectiveTargetVolume - effectiveCompletedVolume).coerceAtLeast(0.0)
            val remStr = formatVolumeNumber(rem)
            "$prefix$title: выполнено $cStr из $tStr $u ($pct%, ост. $remStr $u)"
        } else {
            "$prefix$title: выполнено $cStr из $tStr $u (100%)"
        }
    }

    fun encode(): String = listOf(
        id,
        if (isDone) "1" else "0",
        title.replace("|", "/"),
        effectiveTargetVolume.toString(),
        effectiveCompletedVolume.toString(),
        effectiveUnit.replace("|", "/")
    ).joinToString("|")

    companion object {
        fun formatVolumeNumber(value: Double): String {
            return if (value % 1.0 == 0.0) {
                value.toLong().toString()
            } else {
                String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
            }
        }

        /**
         * Разбирает строку вида "Монтаж лотков : 50 п.м." или "Укладка кабеля - 120 м"
         * либо использует переданный объём по умолчанию.
         */
        fun parseFromRawLine(
            rawLine: String,
            index: Int,
            defaultTargetVolume: Double = 1.0,
            defaultUnit: String = "шт"
        ): SubtaskItem {
            val trimmed = rawLine.trim()
            if (trimmed.contains("|")) {
                return decode(trimmed)
            }
            val regex = Regex("""^(.+?)\s*[:\-—]\s*(\d+(?:[.,]\d+)?)\s*([а-яА-Яa-zA-Z0-9²³./]+)?$""")
            val match = regex.matchEntire(trimmed)
            return if (match != null) {
                val parsedTitle = match.groupValues[1].trim().ifBlank { trimmed }
                val parsedVol = match.groupValues[2].replace(",", ".").toDoubleOrNull()
                    ?.takeIf { it > 0.0 } ?: defaultTargetVolume.coerceAtLeast(1.0)
                val parsedUnit = match.groupValues[3].trim().ifBlank { defaultUnit.ifBlank { "шт" } }
                SubtaskItem(
                    id = "sub_${System.currentTimeMillis()}_$index",
                    title = parsedTitle,
                    isDone = false,
                    targetVolume = parsedVol,
                    completedVolume = 0.0,
                    unit = parsedUnit
                )
            } else {
                SubtaskItem(
                    id = "sub_${System.currentTimeMillis()}_$index",
                    title = trimmed,
                    isDone = false,
                    targetVolume = defaultTargetVolume.takeIf { it > 0.0 } ?: 1.0,
                    completedVolume = 0.0,
                    unit = defaultUnit.ifBlank { "шт" }
                )
            }
        }

        fun decode(raw: String): SubtaskItem {
            val parts = raw.split("|")
            return when {
                parts.size >= 6 -> {
                    val rawTarget = parts[3].toDoubleOrNull() ?: 0.0
                    val rawCompleted = parts[4].toDoubleOrNull() ?: 0.0
                    val wasDone = parts[1] == "1"
                    val target = if (rawTarget > 0.0) rawTarget else 1.0
                    val completed = if (rawTarget > 0.0) {
                        rawCompleted.coerceAtLeast(0.0)
                    } else {
                        if (wasDone) 1.0 else 0.0
                    }
                    val doneFlag = completed >= target
                    SubtaskItem(
                        id = parts[0],
                        isDone = doneFlag,
                        title = parts[2],
                        targetVolume = target,
                        completedVolume = completed,
                        unit = parts[5].ifBlank { "шт" }
                    )
                }
                parts.size == 3 -> {
                    val doneFlag = parts[1] == "1"
                    SubtaskItem(
                        id = parts[0],
                        isDone = doneFlag,
                        title = parts[2],
                        targetVolume = 1.0,
                        completedVolume = if (doneFlag) 1.0 else 0.0,
                        unit = "шт"
                    )
                }
                else -> {
                    SubtaskItem(
                        id = "sub_${raw.hashCode()}",
                        title = raw,
                        isDone = false,
                        targetVolume = 1.0,
                        completedVolume = 0.0,
                        unit = "шт"
                    )
                }
            }
        }
    }
}

enum class PhotoReportStage(
    val code: String,
    val titleRu: String,
    val badgeRu: String,
    val prefixTag: String
) {
    GENERAL("GENERAL", "Обычное фото", "ФОТО", ""),
    BEFORE("BEFORE", "До начала работ", "ДО", "[ДО]"),
    AFTER("AFTER", "После выполнения", "ПОСЛЕ", "[ПОСЛЕ]");

    val shortBadgeRu: String
        get() = badgeRu

    companion object {
        fun fromCode(code: String): PhotoReportStage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: GENERAL
    }
}

data class PhotoReportItem(
    val id: String,
    val uriString: String,
    val authorId: String,
    val authorName: String,
    val capturedAtText: String,
    val gpsCoords: String,
    val comment: String
) {
    val detectedStage: PhotoReportStage
        get() {
            val clean = comment.trim()
            return when {
                clean.startsWith("[ДО]", ignoreCase = true) ||
                    clean.startsWith("ДО:", ignoreCase = true) ||
                    clean.contains("до работ", ignoreCase = true) ||
                    clean.contains("до начала", ignoreCase = true) -> PhotoReportStage.BEFORE
                clean.startsWith("[ПОСЛЕ]", ignoreCase = true) ||
                    clean.startsWith("ПОСЛЕ:", ignoreCase = true) ||
                    clean.contains("после работ", ignoreCase = true) ||
                    clean.contains("после выполнения", ignoreCase = true) -> PhotoReportStage.AFTER
                else -> PhotoReportStage.GENERAL
            }
        }

    val cleanCommentWithoutStagePrefix: String
        get() = comment.trim()
            .removePrefix("[ДО]")
            .removePrefix("[до]")
            .removePrefix("[ПОСЛЕ]")
            .removePrefix("[после]")
            .removePrefix("ДО:")
            .removePrefix("ПОСЛЕ:")
            .trim()
            .ifBlank { comment.trim() }

    fun withStageTag(stage: PhotoReportStage): PhotoReportItem {
        val baseText = cleanCommentWithoutStagePrefix
        val nextComment = when (stage) {
            PhotoReportStage.GENERAL -> baseText
            PhotoReportStage.BEFORE -> if (baseText.isNotBlank()) "[ДО] $baseText" else "[ДО] Состояние до начала работ"
            PhotoReportStage.AFTER -> if (baseText.isNotBlank()) "[ПОСЛЕ] $baseText" else "[ПОСЛЕ] Результат выполнения работ"
        }
        return copy(comment = nextComment)
    }

    fun encode(): String = listOf(
        id,
        uriString.replace("|", ""),
        authorId,
        authorName.replace("|", "/"),
        capturedAtText.replace("|", "/"),
        gpsCoords.replace("|", "/"),
        comment.replace("|", "/")
    ).joinToString("|")

    companion object {
        fun formatCommentWithStage(
            rawComment: String,
            stage: PhotoReportStage,
            defaultIndex: Int = 1,
            fallbackIndex: Int = defaultIndex
        ): String {
            val clean = rawComment.trim()
                .removePrefix("[ДО]")
                .removePrefix("[ПОСЛЕ]")
                .trim()
            return when (stage) {
                PhotoReportStage.GENERAL -> clean.ifBlank { "Фотофиксация #$fallbackIndex" }
                PhotoReportStage.BEFORE -> if (clean.isNotBlank()) "[ДО] $clean" else "[ДО] До начала работ #$fallbackIndex"
                PhotoReportStage.AFTER -> if (clean.isNotBlank()) "[ПОСЛЕ] $clean" else "[ПОСЛЕ] После выполнения #$fallbackIndex"
            }
        }

        fun resolveDefaultComparisonPair(photos: List<PhotoReportItem>): Pair<PhotoReportItem, PhotoReportItem>? {
            if (photos.size < 2) return null
            val beforeCandidate = photos.firstOrNull { it.detectedStage == PhotoReportStage.BEFORE } ?: photos.first()
            val afterCandidate = photos.lastOrNull {
                it.id != beforeCandidate.id && it.detectedStage == PhotoReportStage.AFTER
            } ?: photos.lastOrNull { it.id != beforeCandidate.id } ?: photos.last()
            return beforeCandidate to afterCandidate
        }

        fun decode(raw: String): PhotoReportItem {
            val parts = raw.split("|", limit = 7)
            return if (parts.size == 7) {
                val rawGps = parts[5].trim()
                val cleanGps = if (com.example.data.seed.CorporateSeedData.isLegacyFakeSiteName(rawGps)) {
                    com.example.data.seed.CorporateSeedData.DEFAULT_SITE_NAME
                } else {
                    rawGps
                }
                PhotoReportItem(
                    id = parts[0],
                    uriString = parts[1],
                    authorId = parts[2],
                    authorName = parts[3],
                    capturedAtText = parts[4],
                    gpsCoords = cleanGps,
                    comment = parts[6].replace("Фотофиксация СМР", "Фотофиксация", ignoreCase = true)
                )
            } else {
                PhotoReportItem(
                    id = "ph_${raw.hashCode()}",
                    uriString = "stamp://site_photo",
                    authorId = "emp_worker_1",
                    authorName = "Сотрудник",
                    capturedAtText = "Сегодня",
                    gpsCoords = com.example.data.seed.CorporateSeedData.DEFAULT_SITE_NAME,
                    comment = raw.replace("Фотофиксация СМР", "Фотофиксация", ignoreCase = true)
                )
            }
        }
    }
}

data class TaskCommentItem(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorRole: String,
    val text: String,
    val mentionedUser: String,
    val createdAtText: String,
    val isRead: Boolean
) {
    fun encode(): String = listOf(
        id,
        authorId,
        authorName.replace("|", "/"),
        authorRole,
        text.replace("|", "/"),
        mentionedUser.replace("|", "/"),
        createdAtText.replace("|", "/"),
        if (isRead) "1" else "0"
    ).joinToString("|")

    companion object {
        fun decode(raw: String): TaskCommentItem {
            val parts = raw.split("|", limit = 8)
            return if (parts.size == 8) {
                TaskCommentItem(
                    id = parts[0],
                    authorId = parts[1],
                    authorName = parts[2],
                    authorRole = parts[3],
                    text = parts[4],
                    mentionedUser = parts[5],
                    createdAtText = parts[6],
                    isRead = parts[7] == "1"
                )
            } else {
                TaskCommentItem(
                    id = "cmt_${raw.hashCode()}",
                    authorId = "emp_itr_1",
                    authorName = "ИТР",
                    authorRole = "ITR",
                    text = raw,
                    mentionedUser = "",
                    createdAtText = "Сегодня",
                    isRead = true
                )
            }
        }
    }
}

data class StatusHistoryEntry(
    val timestampText: String,
    val actorName: String,
    val statusCode: String,
    val note: String
) {
    fun encode(): String = listOf(
        timestampText.replace("|", "/"),
        actorName.replace("|", "/"),
        statusCode,
        note.replace("|", "/")
    ).joinToString("|")

    companion object {
        fun decode(raw: String): StatusHistoryEntry {
            val parts = raw.split("|", limit = 4)
            return if (parts.size == 4) {
                StatusHistoryEntry(
                    timestampText = parts[0],
                    actorName = parts[1],
                    statusCode = parts[2],
                    note = parts[3]
                )
            } else {
                StatusHistoryEntry(
                    timestampText = "Сегодня",
                    actorName = "Система",
                    statusCode = "NEW",
                    note = raw
                )
            }
        }
    }
}

@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val siteName: String = "УЭСАиТМ",
    val activePersonaId: String = "emp_head_1",
    val biometricEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class TaskPhotoDocument(
    @DocumentId val id: String = "",
    val photoId: String = "",
    val taskId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val imageBase64: String = "",
    val mimeType: String = "image/jpeg",
    val width: Long = 0L,
    val height: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        fun sanitizePhotoDocId(rawId: String): String =
            rawId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
                .ifBlank { "ph_${System.currentTimeMillis()}" }
    }
}

@IgnoreExtraProperties
data class TaskDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val assigneeId: String = "",
    val assigneeName: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val siteId: String = "site_1",
    val priority: String = "MEDIUM",
    val status: String = "NEW",
    val dueDateEpochDay: Long = 20768L,
    val originalDueDateEpochDay: Long = 20768L,
    val deadlineTime: String = "18:00",
    val carryoverCount: Long = 0L,
    val requiresPhotoReport: Boolean = true,
    val minPhotoCount: Long = 1L,
    val requiresApproval: Boolean = true,
    val recurrenceRule: String = "NONE",
    val targetVolume: Double = 0.0,
    val completedVolume: Double = 0.0,
    val volumeUnit: String = "",
    val tags: List<String> = emptyList(),
    val subtaskItems: List<String> = emptyList(),
    val photoItems: List<String> = emptyList(),
    val commentItems: List<String> = emptyList(),
    val historyItems: List<String> = emptyList(),
    val rejectionReason: String? = null,
    val approvedByName: String? = null,
    val geoLocation: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:com.google.firebase.firestore.Exclude
    val taskStatus: TaskStatus get() = TaskStatus.fromCode(status)

    /**
     * Ранг жизненного цикла задачи для разрешения коллизий синхронизации между устройствами:
     * NEW (0) -> IN_PROGRESS (1) / OVERDUE (1) -> REJECTED (2) -> ON_REVIEW (3) -> APPROVED (4) -> ARCHIVED (5) / CANCELLED (5).
     */
    @get:com.google.firebase.firestore.Exclude
    val statusLifecycleRank: Int
        get() = when (taskStatus) {
            TaskStatus.NEW -> 0
            TaskStatus.IN_PROGRESS, TaskStatus.OVERDUE -> 1
            TaskStatus.REJECTED -> 2
            TaskStatus.ON_REVIEW -> 3
            TaskStatus.APPROVED -> 4
            TaskStatus.ARCHIVED, TaskStatus.CANCELLED -> 5
        }

    @get:com.google.firebase.firestore.Exclude
    val taskPriority: TaskPriority get() = TaskPriority.fromCode(priority)

    @get:com.google.firebase.firestore.Exclude
    val recurrence: RecurrenceRule
        get() {
            val fromField = RecurrenceRule.fromCode(recurrenceRule)
            if (fromField != RecurrenceRule.NONE) return fromField
            val tagCode = tags.firstOrNull { it.startsWith("__rec__|") }
                ?.split("|")
                ?.getOrNull(2)
                ?.trim()
                .orEmpty()
            return RecurrenceRule.fromCode(tagCode)
        }

    private fun parsedVolumeTag(): Triple<Double, Double, String>? {
        val raw = tags.firstOrNull { it.startsWith("__vol__|") } ?: return null
        val parts = raw.split("|")
        if (parts.size < 4) return null
        val t = parts[1].toDoubleOrNull() ?: 0.0
        val c = parts[2].toDoubleOrNull() ?: 0.0
        val u = parts[3]
        return Triple(t, c, u)
    }

    @get:com.google.firebase.firestore.Exclude
    private val hasLegacyAutoMainSubtask: Boolean
        get() = subtaskItems.any { it.startsWith("sub_vol_main|") }

    @get:com.google.firebase.firestore.Exclude
    val effectiveTargetVolume: Double
        get() {
            val subs = decodedSubtasks()
            if (hasLegacyAutoMainSubtask && subs.isNotEmpty()) {
                return subs.sumOf { it.effectiveTargetVolume }
            }
            val explicit = if (targetVolume > 0.0) targetVolume else (parsedVolumeTag()?.first ?: 0.0)
            if (explicit > 0.0) return explicit
            return if (subs.isNotEmpty()) subs.sumOf { it.effectiveTargetVolume } else 0.0
        }

    @get:com.google.firebase.firestore.Exclude
    val effectiveCompletedVolume: Double
        get() {
            val subs = decodedSubtasks()
            if (hasLegacyAutoMainSubtask && subs.isNotEmpty()) {
                return subs.sumOf { it.effectiveCompletedVolume }
            }
            val explicitTarget = if (targetVolume > 0.0) targetVolume else (parsedVolumeTag()?.first ?: 0.0)
            if (explicitTarget > 0.0) {
                return if (targetVolume > 0.0 || completedVolume > 0.0) {
                    completedVolume
                } else {
                    parsedVolumeTag()?.second ?: 0.0
                }
            }
            return if (subs.isNotEmpty()) subs.sumOf { it.effectiveCompletedVolume } else 0.0
        }

    @get:com.google.firebase.firestore.Exclude
    val effectiveVolumeUnit: String
        get() {
            val explicit = if (volumeUnit.isNotBlank()) volumeUnit else (parsedVolumeTag()?.third ?: "")
            if (explicit.isNotBlank()) return explicit
            val subs = decodedSubtasks()
            return subs.firstOrNull()?.effectiveUnit ?: "шт"
        }

    @get:com.google.firebase.firestore.Exclude
    val isTaskBoardItem: Boolean
        get() = assigneeId.equals(UNASSIGNED_BOARD_ASSIGNEE_ID, ignoreCase = true) ||
            tags.any { it.equals(TAG_TASK_BOARD, ignoreCase = true) || it.startsWith("__board__|") }

    @get:com.google.firebase.firestore.Exclude
    val boardTargetSiteLabel: String
        get() {
            val fromBoardTag = tags.firstOrNull { it.startsWith("__board__|") }
                ?.split("|")
                ?.getOrNull(2)
                ?.trim()
                .orEmpty()
            if (fromBoardTag.isNotBlank()) return fromBoardTag
            val loc = geoLocation.orEmpty().trim()
            val grp = groupName.trim()
            return when {
                loc.isNotBlank() && grp.isNotBlank() && !loc.equals(grp, ignoreCase = true) -> "$loc • $grp"
                loc.isNotBlank() -> loc
                grp.isNotBlank() -> grp
                else -> "УЭСАиТМ"
            }
        }

    fun withoutTaskBoardTag(): TaskDocument = copy(
        tags = tags.filterNot { it.equals(TAG_TASK_BOARD, ignoreCase = true) || it.startsWith("__board__|") }
    )

    @get:com.google.firebase.firestore.Exclude
    val visibleTags: List<String>
        get() = tags.filterNot {
            it.startsWith("__vol__|") ||
                it.startsWith("__asgn__|") ||
                it.startsWith("__rev__|") ||
                it.startsWith("__rec__|") ||
                it.startsWith("__xplock__|") ||
                it.startsWith("__board__|")
        }

    @get:com.google.firebase.firestore.Exclude
    val lockedPriorityAtCompletion: TaskPriority?
        get() = tags.firstOrNull { it.startsWith("__xplock__|") }
            ?.substringAfter("__xplock__|", "")
            ?.takeIf { it.isNotBlank() }
            ?.let { TaskPriority.fromCode(it) }

    fun withLockedCompletionPriority(priorityAtCompletion: TaskPriority = taskPriority): TaskDocument {
        if (lockedPriorityAtCompletion != null) return this
        val otherTags = tags.filterNot { it.startsWith("__xplock__|") }
        return copy(tags = (otherTags + "__xplock__|${priorityAtCompletion.code}").take(10))
    }

    fun canBeCancelledBy(actor: CorporateEmployee): Boolean {
        if (taskStatus.isTerminalOrDone) return false
        return actor.role.isAdminOrHead || creatorId == actor.id || actor.role == CorporateRole.ITR
    }

    @get:com.google.firebase.firestore.Exclude
    val recurrenceSeriesId: String?
        get() = tags.firstOrNull { it.startsWith("__rec__|") }
            ?.split("|")
            ?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.isNotBlank() }

    fun withRecurrenceSeries(seriesId: String, rule: RecurrenceRule): TaskDocument {
        val cleanSeries = seriesId.trim().replace("|", "").take(32)
        if (cleanSeries.isBlank() || rule == RecurrenceRule.NONE) {
            return copy(
                recurrenceRule = RecurrenceRule.NONE.code,
                tags = tags.filterNot { it.startsWith("__rec__|") }
            )
        }
        val nonRecTags = tags.filterNot { it.startsWith("__rec__|") }
        val recTag = "__rec__|$cleanSeries|${rule.code}"
        val internalTags = nonRecTags.filter {
            it.startsWith("__vol__|") || it.startsWith("__asgn__|") || it.startsWith("__rev__|")
        }
        val userTags = nonRecTags.filterNot {
            it.startsWith("__vol__|") || it.startsWith("__asgn__|") || it.startsWith("__rev__|")
        }
        return copy(
            recurrenceRule = rule.code,
            tags = (internalTags + listOf(recTag) + userTags).take(10)
        )
    }

    @get:com.google.firebase.firestore.Exclude
    val revisionTimestamp: Long
        get() {
            val raw = tags.firstOrNull { it.startsWith("__rev__|") } ?: return (updatedAt?.toDate()?.time ?: 0L)
            return raw.substringAfter("__rev__|", "").toLongOrNull() ?: (updatedAt?.toDate()?.time ?: 0L)
        }

    fun withUpdatedRevision(timestampMs: Long = System.currentTimeMillis()): TaskDocument {
        val otherTags = tags.filterNot { it.startsWith("__rev__|") }
        val updatedTags = (listOf("__rev__|$timestampMs") + otherTags).take(10)
        return copy(tags = updatedTags)
    }

    private fun parsedAssigneesTag(): Pair<List<String>, List<String>>? {
        val raw = tags.firstOrNull { it.startsWith("__asgn__|") } ?: return null
        val parts = raw.split("|")
        if (parts.size < 3) return null
        val ids = parts[1].split(";").map { it.trim() }.filter { it.isNotBlank() }
        val names = parts[2].split(";").map { it.trim() }.filter { it.isNotBlank() }
        return Pair(ids, names)
    }

    @get:com.google.firebase.firestore.Exclude
    val allAssigneeIds: List<String>
        get() {
            val fromTag = parsedAssigneesTag()?.first.orEmpty()
            val merged = (fromTag + listOfNotNull(assigneeId.takeIf { it.isNotBlank() })).distinct()
            return merged
        }

    @get:com.google.firebase.firestore.Exclude
    val allAssigneeNames: List<String>
        get() {
            val fromTag = parsedAssigneesTag()?.second.orEmpty()
            val fromField = assigneeName.split(",", ";")
                .map { it.trim() }
                .filter { it.isNotBlank() }
            return (fromTag.ifEmpty { fromField }).distinct()
        }

    fun resolveDisplayAssigneeNames(allEmployees: List<CorporateEmployee>): List<String> {
        val storedNames = allAssigneeNames
        if (allEmployees.isEmpty()) return storedNames
        val ids = allAssigneeIds
        if (ids.isEmpty()) return storedNames
        val resolved = mutableListOf<String>()
        ids.forEachIndexed { idx, rawId ->
            val cleanId = rawId.trim()
            val canonicalRaw = SiteMemberDocument.canonicalMemberId(cleanId, "")
            val matchedEmp = allEmployees.firstOrNull { emp ->
                val empId = emp.id.trim()
                val empCanonical = SiteMemberDocument.canonicalMemberId(empId, emp.email).trim()
                (cleanId.isNotBlank() && (empId.equals(cleanId, ignoreCase = true) || empCanonical.equals(cleanId, ignoreCase = true))) ||
                    (canonicalRaw.isNotBlank() && (empId.equals(canonicalRaw, ignoreCase = true) || empCanonical.equals(canonicalRaw, ignoreCase = true)))
            }
            val fallbackName = storedNames.getOrNull(idx).orEmpty()
            val finalName = matchedEmp?.fullName?.trim()?.takeIf { it.isNotBlank() } ?: fallbackName
            if (finalName.isNotBlank()) {
                resolved.add(finalName)
            }
        }
        if (storedNames.size > ids.size) {
            storedNames.drop(ids.size).forEach { extraName ->
                if (extraName.isNotBlank() && resolved.none { it.equals(extraName, ignoreCase = true) }) {
                    resolved.add(extraName)
                }
            }
        }
        return resolved.ifEmpty { storedNames }.distinct()
    }

    fun resolveDisplayAssigneeName(allEmployees: List<CorporateEmployee>): String {
        val resolved = resolveDisplayAssigneeNames(allEmployees)
        return if (resolved.isNotEmpty()) {
            resolved.joinToString(", ").take(120)
        } else {
            assigneeName
        }
    }

    fun isAssignedToEmployee(emp: CorporateEmployee): Boolean {
        val empIdClean = emp.id.trim()
        val empCanonicalId = SiteMemberDocument.canonicalMemberId(emp.id, emp.email).trim()
        val ids = allAssigneeIds.map { it.trim() }
        if (empIdClean.isNotBlank() && ids.any { it.equals(empIdClean, ignoreCase = true) }) {
            return true
        }
        if (empCanonicalId.isNotBlank() && ids.any { it.equals(empCanonicalId, ignoreCase = true) }) {
            return true
        }
        val fullClean = emp.fullName.trim().lowercase()
        val shortClean = emp.shortName.trim().lowercase()
        val emailPrefix = emp.email.substringBefore("@").trim().lowercase()
        val names = allAssigneeNames.map { it.trim().lowercase() }
        val rawAssigneeLower = assigneeName.trim().lowercase()

        if (fullClean.isNotBlank() && (names.any { it == fullClean || it.contains(fullClean) || fullClean.contains(it) } || rawAssigneeLower.contains(fullClean))) {
            return true
        }
        if (shortClean.isNotBlank() && shortClean != "сотрудник" && (names.any { it == shortClean || it.contains(shortClean) } || rawAssigneeLower.contains(shortClean))) {
            return true
        }
        if (emailPrefix.length >= 3 && !emp.email.endsWith("@site1.ru") && names.any { it.replace(" ", "").contains(emailPrefix) }) {
            return true
        }
        return false
    }

    fun withUpdatedAssignees(ids: List<String>, names: List<String>): TaskDocument {
        val cleanIds = ids.map { it.trim().replace("|", "").replace(";", "") }.filter { it.isNotBlank() }.distinct()
        val cleanNames = names.map { it.trim().replace("|", "/").replace(";", ",") }.filter { it.isNotBlank() }.distinct()
        val primaryId = (cleanIds.firstOrNull() ?: assigneeId.ifBlank { "emp_worker_1" }).take(64)
        val joinedNames = cleanNames.joinToString(", ").ifBlank { assigneeName.ifBlank { "Исполнитель" } }.take(120)
        val nonAssigneeTags = tags.filterNot { it.startsWith("__asgn__|") }
        val asgnTag = "__asgn__|${cleanIds.joinToString(";")}|${cleanNames.joinToString(";")}".take(480)
        val volTag = nonAssigneeTags.filter { it.startsWith("__vol__|") }
        val userTags = nonAssigneeTags.filterNot { it.startsWith("__vol__|") }
        val updatedTags = (volTag + listOf(asgnTag) + userTags).take(10)
        return copy(
            assigneeId = primaryId,
            assigneeName = joinedNames,
            tags = updatedTags
        )
    }

    /**
     * Обновляет ID, ФИО и подразделение сотрудника во всех полях задачи (включая мульти-исполнителей __asgn__ и создателя).
     */
    fun withReplacedEmployeeDetails(
        oldEmployee: CorporateEmployee,
        newMemberKey: String,
        newFullName: String,
        newGroupId: String,
        newGroupName: String
    ): TaskDocument? {
        val oldRawId = oldEmployee.id.trim()
        val oldCanonical = SiteMemberDocument.canonicalMemberId(oldRawId, oldEmployee.email).trim()
        val cleanNewKey = newMemberKey.trim().ifBlank { oldCanonical.ifBlank { oldRawId } }
        val cleanNewName = newFullName.trim().ifBlank { oldEmployee.fullName }

        fun idMatchesTarget(rawId: String): Boolean {
            val clean = rawId.trim()
            if (clean.isBlank()) return false
            val canonical = SiteMemberDocument.canonicalMemberId(clean, "")
            return (oldRawId.isNotBlank() && clean.equals(oldRawId, ignoreCase = true)) ||
                (oldCanonical.isNotBlank() && (clean.equals(oldCanonical, ignoreCase = true) || canonical.equals(oldCanonical, ignoreCase = true))) ||
                (cleanNewKey.isNotBlank() && (clean.equals(cleanNewKey, ignoreCase = true) || canonical.equals(cleanNewKey, ignoreCase = true)))
        }

        val oldFullLower = oldEmployee.fullName.trim().lowercase()
        val oldShortLower = oldEmployee.shortName.trim().lowercase()
        fun nameMatchesTarget(rawName: String): Boolean {
            val clean = rawName.trim().lowercase()
            if (clean.isBlank()) return false
            return (oldFullLower.isNotBlank() && clean == oldFullLower) ||
                (oldShortLower.isNotBlank() && oldShortLower != "сотрудник" && clean == oldShortLower)
        }

        val matchesAssignee = isAssignedToEmployee(oldEmployee) || allAssigneeIds.any { idMatchesTarget(it) }
        val matchesCreator = idMatchesTarget(creatorId) || (creatorId.isBlank() && nameMatchesTarget(creatorName))
        if (!matchesAssignee && !matchesCreator) return null

        var result = this
        if (matchesAssignee) {
            val ids = allAssigneeIds
            val names = allAssigneeNames
            val count = maxOf(ids.size, names.size, 1)
            val updatedIds = mutableListOf<String>()
            val updatedNames = mutableListOf<String>()
            var replacedAnySlot = false
            for (i in 0 until count) {
                val slotId = ids.getOrNull(i).orEmpty().trim()
                val slotName = names.getOrNull(i).orEmpty().trim()
                if (idMatchesTarget(slotId) || nameMatchesTarget(slotName)) {
                    replacedAnySlot = true
                    if (cleanNewKey.isNotBlank()) updatedIds.add(cleanNewKey)
                    if (cleanNewName.isNotBlank()) updatedNames.add(cleanNewName)
                } else {
                    if (slotId.isNotBlank()) updatedIds.add(slotId)
                    if (slotName.isNotBlank()) updatedNames.add(slotName)
                }
            }
            if (!replacedAnySlot) {
                if (cleanNewKey.isNotBlank()) updatedIds.add(cleanNewKey)
                if (cleanNewName.isNotBlank()) updatedNames.add(cleanNewName)
            }
            val finalIds = updatedIds.ifEmpty { listOfNotNull(cleanNewKey.takeIf { it.isNotBlank() }) }
            val finalNames = updatedNames.ifEmpty { listOfNotNull(cleanNewName.takeIf { it.isNotBlank() }) }
            result = result.withUpdatedAssignees(finalIds, finalNames)
            val isPrimaryAssignee = idMatchesTarget(assigneeId) ||
                finalIds.firstOrNull().equals(cleanNewKey, ignoreCase = true)
            if (isPrimaryAssignee) {
                result = result.copy(
                    groupId = newGroupId.ifBlank { result.groupId },
                    groupName = newGroupName.ifBlank { result.groupName }
                )
            }
        }
        if (matchesCreator) {
            result = result.copy(
                creatorId = cleanNewKey.ifBlank { result.creatorId },
                creatorName = cleanNewName.ifBlank { result.creatorName }
            )
        }
        return result.withUpdatedRevision()
    }

    fun withUpdatedVolume(newTarget: Double, newCompleted: Double, newUnit: String): TaskDocument {
        val nonVolTags = tags.filterNot { it.startsWith("__vol__|") }
        val updatedTags = if (newTarget > 0.0) {
            listOf("__vol__|$newTarget|$newCompleted|${newUnit.replace("|", "/")}") + nonVolTags
        } else {
            nonVolTags
        }
        return copy(
            targetVolume = newTarget,
            completedVolume = newCompleted,
            volumeUnit = newUnit,
            tags = updatedTags.take(10)
        )
    }

    /**
     * Возвращает список пунктов чек-листа без служебного дубликата наименования задачи (sub_vol_main).
     */
    fun decodedSubtasks(): List<SubtaskItem> {
        val all = subtaskItems.map { SubtaskItem.decode(it) }
        val cleanTaskTitle = title.trim()
        return all.filterNot { item ->
            item.id == "sub_vol_main" ||
                item.id.startsWith("Подготовить ЗИП") ||
                item.id.startsWith("Устранить дефект на узле") ||
                item.id.startsWith("Контрольная проверка и фотофиксация") ||
                (all.size > 1 && cleanTaskTitle.isNotBlank() && item.title.trim().equals(cleanTaskTitle, ignoreCase = true) && item.id.startsWith("sub_vol"))
        }
    }

    fun decodedPhotos(): List<PhotoReportItem> = photoItems.map { PhotoReportItem.decode(it) }
    fun decodedComments(): List<TaskCommentItem> = commentItems.map { TaskCommentItem.decode(it) }
    fun decodedHistory(): List<StatusHistoryEntry> = historyItems.map { StatusHistoryEntry.decode(it) }

    val isDefectEliminationTask: Boolean
        get() = visibleTags.any { it.equals("Дефект", ignoreCase = true) } ||
            title.startsWith("Устранение дефекта", ignoreCase = true)

    fun beforePhotos(): List<PhotoReportItem> =
        decodedPhotos().filter { it.detectedStage == PhotoReportStage.BEFORE }

    fun afterPhotos(): List<PhotoReportItem> =
        decodedPhotos().filter { it.detectedStage == PhotoReportStage.AFTER }

    val hasBeforePhoto: Boolean
        get() = beforePhotos().isNotEmpty()

    val hasAfterPhoto: Boolean
        get() = afterPhotos().isNotEmpty()

    /**
     * Если по задаче устранения дефекта уже зафиксирован снимок [ДО] (при фиксации дефекта или перед началом работ),
     * то для формирования отчёта о выполнении обязательно требуется повторное фотографирование [ПОСЛЕ] устранения.
     */
    val needsAfterPhotoForDefectReport: Boolean
        get() = requiresPhotoReport && hasBeforePhoto && !hasAfterPhoto &&
            (isDefectEliminationTask || minPhotoCount >= 2L)

    fun hasEnoughPhotos(): Boolean {
        if (!requiresPhotoReport) return true
        if (photoItems.size < minPhotoCount.toInt()) return false
        if (needsAfterPhotoForDefectReport) return false
        return true
    }

    fun hasVolumeTracking(): Boolean =
        effectiveTargetVolume > 0.0 || subtaskItems.isNotEmpty()

    /**
     * Общий процент выполнения задачи (0..100%).
     * Задача считается выполненной при 100%.
     */
    fun completionPercent(): Int {
        val subs = decodedSubtasks()
        val tVol = effectiveTargetVolume
        val cVol = effectiveCompletedVolume
        return when {
            subs.isNotEmpty() -> {
                val distinctUnits = subs.map { it.effectiveUnit.lowercase() }.distinct()
                if (distinctUnits.size == 1) {
                    val totalSubTarget = subs.sumOf { it.effectiveTargetVolume }
                    val totalSubCompleted = subs.sumOf { it.effectiveCompletedVolume }
                    if (totalSubTarget > 0.0) {
                        ((totalSubCompleted / totalSubTarget) * 100.0).toInt().coerceIn(0, 100)
                    } else {
                        (subs.sumOf { it.progressPercent } / subs.size).coerceIn(0, 100)
                    }
                } else {
                    (subs.sumOf { it.progressPercent } / subs.size).coerceIn(0, 100)
                }
            }
            tVol > 0.0 -> {
                ((cVol / tVol) * 100.0).toInt().coerceIn(0, 100)
            }
            taskStatus == TaskStatus.APPROVED || taskStatus == TaskStatus.ON_REVIEW -> 100
            else -> 0
        }
    }

    /**
     * Проверка, выполнен ли объём на 100% по всем пунктам чек-листа и по задаче.
     */
    fun isVolumeCompleted100Percent(): Boolean {
        val subs = decodedSubtasks()
        val tVol = effectiveTargetVolume
        val cVol = effectiveCompletedVolume
        val mainVolOk = if (tVol > 0.0) cVol >= tVol else true
        val subsOk = if (subs.isNotEmpty()) subs.all { it.progressPercent >= 100 } else true
        return mainVolOk && subsOk
    }

    /**
     * Детализация конкретного выполненного объёма по каждому пункту чек-листа для отчётов.
     */
    fun formatChecklistBreakdownForReport(): List<String> {
        val subs = decodedSubtasks()
        return subs.mapIndexed { idx, sub ->
            sub.formatConcreteVolumeForReport(index = idx + 1)
        }
    }

    /**
     * Текстовое представление конкретного выполненного объёма для карточек и отчётных документов.
     * Если работа выполнена не до конца (< 100%), явно указывает выполненный объём, остаток и расшифровку по пунктам чек-листа.
     */
    fun formatVolumeSummaryForReport(): String {
        val subs = decodedSubtasks()
        val tVol = effectiveTargetVolume
        val cVol = effectiveCompletedVolume
        val uLabel = effectiveVolumeUnit.ifBlank { "шт" }

        val perItemDetails = if (subs.isNotEmpty()) {
            subs.mapIndexed { idx, s ->
                val cItem = SubtaskItem.formatVolumeNumber(s.effectiveCompletedVolume)
                val tItem = SubtaskItem.formatVolumeNumber(s.effectiveTargetVolume)
                "${idx + 1}) ${s.title}: $cItem из $tItem ${s.effectiveUnit} (${s.progressPercent}%)"
            }.joinToString("; ")
        } else {
            ""
        }

        if (tVol > 0.0) {
            val pct = completionPercent()
            val factStr = SubtaskItem.formatVolumeNumber(cVol)
            val planStr = SubtaskItem.formatVolumeNumber(tVol)
            val mainSummary = if (pct < 100) {
                val rem = (tVol - cVol).coerceAtLeast(0.0)
                val remStr = SubtaskItem.formatVolumeNumber(rem)
                "Не до конца: $factStr из $planStr $uLabel ($pct%, ост. $remStr $uLabel)"
            } else {
                "Выполнено: $factStr из $planStr $uLabel (100%)"
            }
            return if (subs.size > 1 || (subs.size == 1 && !subs.first().title.equals(title, ignoreCase = true))) {
                "$mainSummary [Чек-лист: $perItemDetails]"
            } else {
                mainSummary
            }
        }

        if (subs.isNotEmpty()) {
            val pct = completionPercent()
            return if (pct < 100) {
                "Не до конца ($pct%): $perItemDetails"
            } else {
                "Выполнено (100%): $perItemDetails"
            }
        }

        return if (taskStatus == TaskStatus.APPROVED) {
            "Выполнено (100%)"
        } else {
            "Без объёма (${taskStatus.titleRu})"
        }
    }

    /**
     * Проверка принадлежности задачи к тематическому подразделению (бригаде / службе).
     */
    fun belongsToSubdivision(
        targetGroupName: String,
        targetGroupId: String,
        allEmployees: List<CorporateEmployee> = emptyList()
    ): Boolean {
        if (targetGroupId.isNotBlank() && groupId.isNotBlank() && groupId.equals(targetGroupId, ignoreCase = true)) {
            return true
        }
        if (targetGroupName.isNotBlank() && groupName.isNotBlank() && groupName.equals(targetGroupName, ignoreCase = true)) {
            return true
        }
        if (allEmployees.isNotEmpty() && (targetGroupId.isNotBlank() || targetGroupName.isNotBlank())) {
            val matchedAssignees = allEmployees.filter { isAssignedToEmployee(it) }
            if (matchedAssignees.any { emp ->
                    (targetGroupId.isNotBlank() && emp.groupId.equals(targetGroupId, ignoreCase = true)) ||
                        (targetGroupName.isNotBlank() && emp.groupName.equals(targetGroupName, ignoreCase = true))
                }
            ) {
                return true
            }
        }
        return false
    }

    /**
     * Проверка принадлежности задачи к строительному участку / объекту.
     */
    fun belongsToSite(
        targetSiteName: String,
        targetSiteId: String,
        allEmployees: List<CorporateEmployee> = emptyList()
    ): Boolean {
        val cleanTargetName = targetSiteName.trim()
        val loc = geoLocation.orEmpty().trim()
        val matchedAssignees = if (allEmployees.isNotEmpty()) {
            allEmployees.filter { isAssignedToEmployee(it) }
        } else {
            emptyList()
        }
        if (cleanTargetName.isNotBlank()) {
            val locMatches = loc.isNotBlank() && (
                loc.contains(cleanTargetName, ignoreCase = true) ||
                    cleanTargetName.contains(loc, ignoreCase = true)
                )
            if (locMatches) {
                return true
            }
            val assigneeSites = matchedAssignees.map { it.siteName.trim() }.filter { it.isNotBlank() }
            if (assigneeSites.isNotEmpty()) {
                return assigneeSites.any {
                    it.equals(cleanTargetName, ignoreCase = true) ||
                        it.contains(cleanTargetName, ignoreCase = true) ||
                        cleanTargetName.contains(it, ignoreCase = true)
                }
            }
            if (loc.isNotBlank()) {
                return false
            }
        }
        if (targetSiteId.isNotBlank() && siteId.isNotBlank() && siteId.equals(targetSiteId, ignoreCase = true)) {
            return true
        }
        return false
    }

    /**
     * Проверяет, есть ли среди исполнителей задачи хотя бы один рабочий (включая смешанные назначения ИТР + Рабочий).
     */
    fun hasWorkerAssignee(
        allEmployees: List<CorporateEmployee> = emptyList(),
        fallbackActor: CorporateEmployee? = null
    ): Boolean {
        val matchedAssignees = allEmployees.filter { isAssignedToEmployee(it) }
        if (matchedAssignees.isNotEmpty()) {
            return matchedAssignees.any { it.role == CorporateRole.WORKER }
        }
        return resolveAssigneeRole(allEmployees, fallbackActor) == CorporateRole.WORKER
    }

    /**
     * Определяет роль исполнителя задачи по списку сотрудников участка и признакам подразделения.
     */
    fun resolveAssigneeRole(
        allEmployees: List<CorporateEmployee> = emptyList(),
        fallbackActor: CorporateEmployee? = null
    ): CorporateRole {
        val matchedAssignees = allEmployees.filter { isAssignedToEmployee(it) }
        if (matchedAssignees.isNotEmpty()) {
            return matchedAssignees.maxBy { it.role.hierarchyLevel }.role
        }
        if (fallbackActor != null && isAssignedToEmployee(fallbackActor)) {
            return fallbackActor.role
        }
        if (groupName.contains("ИТР", ignoreCase = true) ||
            groupName.contains("Инженер", ignoreCase = true) ||
            groupId.equals("grp_itr", ignoreCase = true)
        ) {
            return CorporateRole.ITR
        }
        if (groupName.contains("АУП", ignoreCase = true) ||
            groupName.contains("Руковод", ignoreCase = true) ||
            groupId.equals("grp_control", ignoreCase = true)
        ) {
            return CorporateRole.HEAD
        }
        return CorporateRole.WORKER
    }

    /**
     * Иерархия подтверждения отчётов:
     * - Работу Рабочих (WORKER) подтверждает ИТР (ITR), а также Руководитель (HEAD) и Администратор (ADMIN).
     * - Работу ИТР (ITR) (и рабочих тоже) подтверждает только Руководитель (HEAD) или Администратор (ADMIN).
     */
    fun canBeApprovedBy(
        supervisor: CorporateEmployee,
        allEmployees: List<CorporateEmployee> = emptyList()
    ): Boolean {
        val assigneeRole = resolveAssigneeRole(allEmployees, supervisor)
        return when (supervisor.role) {
            CorporateRole.ADMIN, CorporateRole.HEAD -> true
            CorporateRole.ITR -> {
                assigneeRole == CorporateRole.WORKER && !isAssignedToEmployee(supervisor)
            }
            CorporateRole.WORKER -> false
        }
    }

    /**
     * Проверка, относится ли задача к сфере ответственности ИТР (личные задачи ИТР + все задачи рабочих его участка).
     */
    fun isRelevantToItr(
        itr: CorporateEmployee,
        allEmployees: List<CorporateEmployee> = emptyList()
    ): Boolean {
        // Лично назначенная или созданная задача относится всегда
        if (isAssignedToEmployee(itr) || creatorId == itr.id) {
            return true
        }
        val sameSite = belongsToSite(itr.siteName, itr.siteId, allEmployees)
        // Во вкладке «Рабочие» ИТР видит все задачи рабочих со своего участка (в т.ч. совместные ИТР + Рабочий)
        if (hasWorkerAssignee(allEmployees, itr) && (sameSite || itr.siteName.isBlank())) {
            return true
        }
        // Задачи своего подразделения на своём участке
        if (belongsToSubdivision(itr.groupName, itr.groupId, allEmployees) && (sameSite || itr.siteName.isBlank())) {
            return true
        }
        return false
    }

    /**
     * Проверяет, является ли [employee] автором (создателем) задачи с учётом канонического ID.
     */
    fun isCreatedBy(employee: CorporateEmployee): Boolean {
        val empIdClean = employee.id.trim()
        val empCanonicalId = SiteMemberDocument.canonicalMemberId(employee.id, employee.email).trim()
        val creatorIdClean = creatorId.trim()
        val creatorCanonical = if (creatorIdClean.isNotBlank()) {
            SiteMemberDocument.canonicalMemberId(creatorIdClean, "").trim()
        } else {
            ""
        }
        if (creatorIdClean.isNotBlank()) {
            if (empIdClean.isNotBlank() && creatorIdClean.equals(empIdClean, ignoreCase = true)) {
                return true
            }
            if (empCanonicalId.isNotBlank() &&
                (creatorIdClean.equals(empCanonicalId, ignoreCase = true) ||
                    creatorCanonical.equals(empCanonicalId, ignoreCase = true))
            ) {
                return true
            }
        }
        if (creatorName.isNotBlank()) {
            val cName = creatorName.trim()
            val fullClean = employee.fullName.trim()
            if (fullClean.isNotBlank() &&
                !fullClean.equals("Сотрудник", ignoreCase = true) &&
                cName.equals(fullClean, ignoreCase = true)
            ) {
                return true
            }
            if (creatorIdClean.isBlank() &&
                employee.shortName.isNotBlank() &&
                !employee.shortName.equals("Сотрудник", ignoreCase = true) &&
                cName.equals(employee.shortName.trim(), ignoreCase = true)
            ) {
                return true
            }
        }
        return false
    }

    /**
     * Редактировать задачу имеет право её создатель или Администратор (все права).
     */
    fun canBeEditedBy(employee: CorporateEmployee): Boolean {
        if (taskStatus == TaskStatus.ARCHIVED) return false
        return employee.role == CorporateRole.ADMIN || isCreatedBy(employee)
    }

    /**
     * Удалить задачу имеет право её создатель или Администратор (все права).
     * Задания на «Доске заданий» может удалять только Администратор (или Руководитель).
     */
    fun canBeDeletedBy(employee: CorporateEmployee): Boolean {
        if (isTaskBoardItem) {
            return employee.role.isAdminOrHead
        }
        return employee.role == CorporateRole.ADMIN || isCreatedBy(employee)
    }

    /**
     * Проверяет, доступно ли задание на «Доске заданий» для просмотра и взятия в работу сотрудником [employee].
     * Любой пользователь из участка/подразделения, к которому относится задание, может взять его себе.
     * Администратор и Руководитель видят задания всех участков.
     */
    fun isAvailableOnBoardForEmployee(
        employee: CorporateEmployee,
        allEmployees: List<CorporateEmployee> = emptyList()
    ): Boolean {
        if (employee.role.isAdminOrHead) return true
        if (isCreatedBy(employee)) return true

        val empSite = employee.siteName.trim()
        val empGroup = employee.groupName.trim()
        val taskLoc = geoLocation.orEmpty().trim()
        val taskGrp = groupName.trim()
        val explicitBoardSite = tags.firstOrNull { it.startsWith("__board__|") }
            ?.split("|")
            ?.getOrNull(2)
            ?.trim()
            .orEmpty()

        fun matchesToken(a: String, b: String): Boolean {
            if (a.isBlank() || b.isBlank()) return false
            return a.equals(b, ignoreCase = true) ||
                a.contains(b, ignoreCase = true) ||
                b.contains(a, ignoreCase = true)
        }

        if (explicitBoardSite.isNotBlank()) {
            if (matchesToken(explicitBoardSite, empSite) || matchesToken(explicitBoardSite, empGroup)) {
                return true
            }
            if (empSite.isNotBlank() || empGroup.isNotBlank()) {
                return false
            }
        }

        // Если в задаче указано конкретное подразделение/служба (например, УЭСАиТМ, ОГЭ, ОГМ, ОЭН),
        // проверяем совпадение с подразделением или участком сотрудника.
        if (taskGrp.isNotBlank() && (empGroup.isNotBlank() || empSite.isNotBlank())) {
            val groupMatch = matchesToken(taskGrp, empGroup) || matchesToken(taskGrp, empSite)
            if (groupMatch) {
                if (taskLoc.isBlank() || empSite.isBlank() || matchesToken(taskLoc, empSite) || matchesToken(taskLoc, empGroup)) {
                    return true
                }
            }
        }

        if (taskLoc.isNotBlank() && (empSite.isNotBlank() || empGroup.isNotBlank())) {
            val locMatch = matchesToken(taskLoc, empSite) || matchesToken(taskLoc, empGroup)
            if (locMatch) {
                if (taskGrp.isBlank() || empGroup.isBlank() || matchesToken(taskGrp, empGroup) || matchesToken(taskGrp, empSite) || matchesToken(taskGrp, taskLoc)) {
                    return true
                }
            }
            return false
        }

        if (visibleTags.any { tag -> matchesToken(tag, empSite) || matchesToken(tag, empGroup) }) {
            return true
        }

        return belongsToSite(empSite, employee.siteId, allEmployees) ||
            belongsToSubdivision(empGroup, employee.groupId, allEmployees)
    }

    /**
     * Проверяет, подлежит ли назначенная задача автоматическому переносу на следующий день после 23:59:
     * все работы, по которым не отчитались до 23:59 назначенного дня (срок < todayEpochDay и статус
     * NEW, IN_PROGRESS, REJECTED или OVERDUE), переносятся на текущий день.
     * Свободные задания на Доске заданий не штрафуются автопереносом до назначения исполнителя.
     */
    fun shouldAutoCarryOverToToday(todayEpochDay: Long): Boolean {
        if (isTaskBoardItem) return false
        return dueDateEpochDay < todayEpochDay && taskStatus.isEligibleForCarryover
    }

    /**
     * Переносит невыполненную задачу на указанный день [targetEpochDay], увеличивая счётчик переносов,
     * сохраняя исходную дату [originalDueDateEpochDay], добавляя запись в историю и обновляя ревизию.
     */
    fun carryOverToDay(
        targetEpochDay: Long,
        timestampText: String,
        actorName: String = "Автоперенос 23:59"
    ): TaskDocument {
        if (targetEpochDay <= dueDateEpochDay) return this
        val dayShift = (targetEpochDay - dueDateEpochDay).coerceAtLeast(1L)
        val nextCarryoverCount = carryoverCount + dayShift
        val preservedOriginalDay = if (originalDueDateEpochDay > 0L) {
            minOf(originalDueDateEpochDay, dueDateEpochDay)
        } else {
            dueDateEpochDay
        }
        val pct = completionPercent()
        val noteText = "Перенесено на следующий день после 23:59 (выполнено $pct%, перенос №$nextCarryoverCount)"
        val updatedHistory = (historyItems + StatusHistoryEntry(
            timestampText = timestampText,
            actorName = actorName,
            statusCode = status,
            note = noteText
        ).encode()).takeLast(50)

        return copy(
            dueDateEpochDay = targetEpochDay,
            originalDueDateEpochDay = preservedOriginalDay,
            carryoverCount = nextCarryoverCount,
            historyItems = updatedHistory
        ).withUpdatedRevision()
    }

    @get:com.google.firebase.firestore.Exclude
    val parsedStartTime: String
        get() {
            val parts = deadlineTime.split("–", "-").map { it.trim() }.filter { it.isNotBlank() }
            return if (parts.size >= 2) parts.first() else ""
        }

    @get:com.google.firebase.firestore.Exclude
    val parsedEndTime: String
        get() {
            val parts = deadlineTime.split("–", "-").map { it.trim() }.filter { it.isNotBlank() }
            return if (parts.size >= 2) parts.last() else deadlineTime.trim().ifBlank { "18:00" }
        }

    /**
     * Форматирует время или интервал выполнения задачи для карточек и уведомлений:
     * - если задан интервал (например, "08:00–18:00") -> "с 08:00 до 18:00"
     * - если задано только время окончания ("18:00") -> "до 18:00"
     */
    fun formattedTimeLabel(): String {
        val start = parsedStartTime
        val end = parsedEndTime
        return if (start.isNotBlank()) "с $start до $end" else "до $end"
    }

    companion object {
        const val TAG_TASK_BOARD = "__board__|OPEN"
        const val UNASSIGNED_BOARD_ASSIGNEE_ID = "board_unassigned"

        fun buildBoardTag(targetSiteOrGroup: String = ""): String {
            val clean = targetSiteOrGroup.trim().replace("|", "/").take(48)
            return if (clean.isNotBlank()) "__board__|OPEN|$clean" else TAG_TASK_BOARD
        }

        fun formatTimeRangeValue(startTime: String, endTime: String): String {
            val cleanStart = startTime.trim().take(5)
            val cleanEnd = endTime.trim().ifBlank { "18:00" }.take(5)
            return if (cleanStart.isNotBlank()) {
                "$cleanStart–$cleanEnd"
            } else {
                cleanEnd
            }
        }
    }
}

@IgnoreExtraProperties
data class ReportTemplateDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val reportType: String = "DAILY_REPORT",
    val sheetLayout: String = "SPLIT_SHEETS",
    val exportFormat: String = "PDF",
    val orgHeader: String = "ООО «Транснефть-Балтика», ЛПДС \"Быково\", УЭСАиТМ",
    val defaultPeriodDays: Long = 1L,
    val columns: List<String> = listOf("ФИО исполнителя", "Подразделение", "Задача", "Объём выполнения", "Статус", "Срок", "Фотоотчёт", "Переносы"),
    val groupByField: String? = "ASSIGNEE",
    val includeSignatures: Boolean? = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedReportType: ReportType get() = ReportType.fromCode(reportType)
    val parsedSheetLayout: SheetLayout get() = SheetLayout.fromCode(sheetLayout)
    val parsedExportFormat: ExportFormat get() = ExportFormat.fromCode(exportFormat)
}

@IgnoreExtraProperties
data class GeneratedReportDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val templateId: String = "",
    val templateName: String = "",
    val reportType: String = "DAILY_REPORT",
    val authorName: String = "",
    val periodLabel: String = "",
    val sheetLayout: String = "SPLIT_SHEETS",
    val exportFormat: String = "PDF",
    val filePath: String = "",
    val summaryText: String = "",
    val recipients: List<String> = emptyList(),
    val filterSummary: String? = null,
    val rowCount: Long? = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class AuditLogDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val actorRole: String = "HEAD",
    val actionType: String = "",
    val targetType: String = "TASK",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class TaskDraft(
    val title: String,
    val description: String,
    val assigneeId: String,
    val assigneeIds: List<String> = emptyList(),
    val customAssigneeName: String = "",
    val priority: TaskPriority,
    val dueDateEpochDay: Long,
    val deadlineTime: String,
    val requiresPhotoReport: Boolean,
    val minPhotoCount: Int,
    val requiresApproval: Boolean,
    val recurrenceRule: RecurrenceRule,
    val targetVolume: Double = 0.0,
    val volumeUnit: String = "",
    val tags: List<String>,
    val subtasks: List<String>,
    val geoLocation: String,
    val applyToFutureSeries: Boolean = false,
    val placeOnTaskBoard: Boolean = false,
    val targetBoardSubdivision: String = "",
    val photoItems: List<String> = emptyList()
)

data class EmployeeDisciplineStat(
    val employee: CorporateEmployee,
    val assigned: Int,
    val approved: Int,
    val onReview: Int,
    val rejected: Int,
    val overdue: Int,
    val carryovers: Int,
    val photoCompliancePercent: Int,
    val disciplineScore: Int
)

data class GroupStatBreakdown(
    val groupId: String,
    val groupName: String,
    val totalTasks: Int,
    val approvedTasks: Int,
    val onReviewTasks: Int,
    val overdueTasks: Int,
    val completionPercent: Int
)

data class StatisticsSummary(
    val roleScopeLabel: String,
    val totalAssigned: Int,
    val inProgressCount: Int,
    val onReviewCount: Int,
    val approvedCount: Int,
    val rejectedCount: Int,
    val overdueCount: Int,
    val totalCarryovers: Int,
    val tasksWithPhotosCount: Int,
    val photoCompliancePercent: Int,
    val avgCompletionHours: Double,
    val employeeStats: List<EmployeeDisciplineStat>,
    val groupStats: List<GroupStatBreakdown>
)

enum class MemberApprovalStatus(val code: String, val titleRu: String) {
    PENDING("PENDING", "Ожидает назначения роли"),
    APPROVED("APPROVED", "Доступ открыт"),
    REJECTED("REJECTED", "Доступ отклонён");

    companion object {
        fun fromCode(code: String): MemberApprovalStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PENDING
    }
}

@IgnoreExtraProperties
data class SiteMemberDocument(
    @DocumentId val id: String = "",
    val memberId: String = "",
    val email: String = "",
    val fullName: String = "",
    val position: String = "Специалист участка",
    val role: String = "PENDING",
    val approvalStatus: String = "PENDING",
    val groupId: String = "grp_monolith",
    val groupName: String = "",
    val approvedByName: String? = null,
    @get:com.google.firebase.firestore.Exclude val personnelNumber: String = "",
    @get:com.google.firebase.firestore.Exclude val siteName: String = "",
    @get:com.google.firebase.firestore.Exclude val phone: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:com.google.firebase.firestore.Exclude
    val isWorkspaceConfig: Boolean
        get() = memberId == WORKSPACE_CONFIG_MEMBER_ID || id == WORKSPACE_CONFIG_MEMBER_ID || groupId == "cfg_org"

    @get:com.google.firebase.firestore.Exclude
    val parsedApprovalStatus: MemberApprovalStatus
        get() = MemberApprovalStatus.fromCode(approvalStatus)

    @get:com.google.firebase.firestore.Exclude
    val isPendingRole: Boolean
        get() = !isWorkspaceConfig && (
            approvalStatus.equals(MemberApprovalStatus.PENDING.code, ignoreCase = true) ||
                role.equals("PENDING", ignoreCase = true) ||
                approvalStatus.isBlank()
            )

    @get:com.google.firebase.firestore.Exclude
    val isRejected: Boolean
        get() = approvalStatus.equals(MemberApprovalStatus.REJECTED.code, ignoreCase = true)

    @get:com.google.firebase.firestore.Exclude
    val parsedRoleOrNull: CorporateRole?
        get() = when {
            role.equals("PENDING", ignoreCase = true) || isPendingRole -> null
            extractMetaValue("adm") == "1" || isRootAdminEmail(email) -> CorporateRole.ADMIN
            else -> CorporateRole.fromCode(role)
        }

    private fun extractMetaValue(prefix: String): String {
        val raw = approvedByName ?: return ""
        val parts = raw.split("||")
        return parts.firstOrNull { it.startsWith("$prefix:") }
            ?.substringAfter("$prefix:")
            ?.trim()
            .orEmpty()
    }

    @get:com.google.firebase.firestore.Exclude
    val cleanApprovedByName: String
        get() = (approvedByName ?: "").substringBefore("||").trim()

    @get:com.google.firebase.firestore.Exclude
    val effectivePersonnelNumber: String
        get() = personnelNumber.ifBlank { extractMetaValue("tab") }

    @get:com.google.firebase.firestore.Exclude
    val effectiveSiteName: String
        get() = siteName.ifBlank { extractMetaValue("site") }

    @get:com.google.firebase.firestore.Exclude
    val effectivePhone: String
        get() = phone.ifBlank { extractMetaValue("tel") }

    fun encodeApprovedByForFirestore(
        approverName: String = cleanApprovedByName.ifBlank { "Администратор" },
        explicitPersonnelNumber: String? = null,
        explicitSiteName: String? = null,
        explicitPhone: String? = null,
        isAdminRole: Boolean = role.equals(CorporateRole.ADMIN.code, ignoreCase = true)
    ): String {
        val base = approverName.substringBefore("||").replace("|", "/").trim().take(24)
        val tabPart = (explicitPersonnelNumber ?: effectivePersonnelNumber).replace("|", "/").trim().take(14)
        val sitePart = (explicitSiteName ?: effectiveSiteName).replace("|", "/").trim().take(26)
        val telPart = (explicitPhone ?: effectivePhone).replace("|", "/").trim().take(14)
        return buildString {
            append(base.ifBlank { "Администратор" })
            if (tabPart.isNotBlank()) append("||tab:$tabPart")
            if (sitePart.isNotBlank()) append("||site:$sitePart")
            if (telPart.isNotBlank()) append("||tel:$telPart")
            if (isAdminRole) append("||adm:1")
        }.take(100)
    }

    fun decodeWorkspaceSubdivisions(): List<String> {
        val fromMeta = extractMetaValue("subs")
        val source = fromMeta.ifBlank { groupName }
        return source.split(";")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    fun decodeWorkspaceSites(): List<String> {
        val fromMeta = extractMetaValue("sites")
        val source = fromMeta.ifBlank { position }
        return source.split(";")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    fun toCorporateEmployee(defaultSiteName: String = ""): CorporateEmployee {
        val resolvedRole = parsedRoleOrNull ?: CorporateRole.WORKER
        val parts = fullName.trim().split(" ").filter { it.isNotBlank() }
        val shortName = when {
            parts.size >= 3 -> "${parts[0]} ${parts[1].first()}.${parts[2].first()}."
            parts.size == 2 -> "${parts[0]} ${parts[1].first()}."
            parts.size == 1 -> parts[0]
            else -> "Сотрудник"
        }
        val resolvedSite = com.example.data.seed.CorporateSeedData.sanitizeSiteOrLocation(
            raw = effectiveSiteName.ifBlank { defaultSiteName },
            fallbackSite = defaultSiteName,
            fallbackSubdivision = groupName
        )
        val resolvedGroup = com.example.data.seed.CorporateSeedData.sanitizeSubdivisionName(
            raw = groupName,
            fallbackSubdivision = resolvedSite
        )
        val resolvedPos = com.example.data.seed.CorporateSeedData.sanitizePositionName(
            raw = position,
            role = resolvedRole
        )
        return CorporateEmployee(
            id = memberId.ifBlank { id },
            fullName = fullName.ifBlank { "Сотрудник участка" },
            shortName = shortName,
            position = resolvedPos,
            role = resolvedRole,
            groupId = groupId.ifBlank { "grp_monolith" },
            groupName = resolvedGroup,
            siteId = "site_1",
            siteName = resolvedSite,
            supervisorId = if (resolvedRole.isAdminOrHead) null else "emp_head_1",
            phone = effectivePhone,
            email = email,
            personnelNumber = effectivePersonnelNumber
        )
    }

    companion object {
        const val WORKSPACE_CONFIG_MEMBER_ID = "workspace_org_config"

        // SHA-256 хеш учётной записи администратора (без хранения паролей и учётных данных в открытом виде)
        private const val ROOT_ADMIN_SHA256 = "cc6a70cd225a870b4731bbd77b3979cdc7f878ca1bb8c09a91d3987e97a3f1b6"

        private fun sha256Hex(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun isRootAdminEmail(email: String?): Boolean {
            if (email.isNullOrBlank()) return false
            val normalized = email.trim().lowercase()
            return sha256Hex(normalized) == ROOT_ADMIN_SHA256
        }

        fun isRootHeadEmail(email: String?): Boolean = isRootAdminEmail(email)

        fun canonicalMemberId(rawUserId: String, email: String?): String {
            if (rawUserId == WORKSPACE_CONFIG_MEMBER_ID) return WORKSPACE_CONFIG_MEMBER_ID
            val cleanEmail = email?.trim()?.lowercase().orEmpty()
            val trimmedId = rawUserId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            // Keep pre-registered employee IDs (emp_...) intact if they have placeholder @site1.ru emails
            if (trimmedId.startsWith("emp_") && (cleanEmail.isBlank() || cleanEmail.endsWith("@site1.ru"))) {
                return trimmedId
            }
            if (cleanEmail.isNotBlank() && !cleanEmail.endsWith("@site1.ru") && cleanEmail != "config@workspace.local") {
                return "usr_${cleanEmail.replace(Regex("[^a-zA-Z0-9]"), "_").take(40)}"
            }
            return trimmedId.ifBlank { "usr_${System.currentTimeMillis()}" }
        }
    }
}

enum class EquipmentDefectStatus(val code: String, val titleRu: String, val shortRu: String) {
    OPEN("OPEN", "Открыт (требует ЗИП / устранения)", "Открыт"),
    ON_BOARD("ON_BOARD", "Отправлен на Доску заданий участка", "На доске"),
    IN_PLAN("IN_PLAN", "Включён в план работ", "В плане"),
    RESOLVED("RESOLVED", "Устранён и закрыт", "Устранён");

    companion object {
        fun fromCode(code: String): EquipmentDefectStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: OPEN
    }
}

data class EquipmentDefectEntry(
    val id: String,
    val equipmentNode: String,
    val serviceTag: String = "УЭСАиТМ",
    val serviceSubdivision: String = serviceTag,
    val siteName: String = "ЛПДС \"Быково\"",
    val title: String,
    val description: String = "",
    val requiredZip: String = "",
    val priority: String = TaskPriority.HIGH.code,
    val status: EquipmentDefectStatus = EquipmentDefectStatus.OPEN,
    val photoUri: String = "",
    val photoItems: List<String> = emptyList(),
    val checklistItems: List<String> = emptyList(),
    val reportedById: String = "",
    val reportedByName: String = "",
    val reportedEpochDay: Long = 20768L,
    val createdEpochDay: Long = reportedEpochDay,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val createdAtText: String = "",
    val linkedPlanTaskId: String = "",
    val sourceTaskId: String = "",
    val sourceTaskTitle: String = ""
) {
    val priorityEnum: TaskPriority
        get() = TaskPriority.fromCode(priority)

    fun decodedChecklist(): List<SubtaskItem> =
        checklistItems.mapIndexed { idx, raw -> SubtaskItem.parseFromRawLine(raw, idx + 1) }

    fun decodedPhotos(): List<PhotoReportItem> {
        if (photoItems.isNotEmpty()) {
            return photoItems.map { raw ->
                val item = PhotoReportItem.decode(raw)
                if (item.detectedStage == PhotoReportStage.BEFORE) {
                    item
                } else {
                    item.withStageTag(PhotoReportStage.BEFORE)
                }
            }
        }
        if (photoUri.isNotBlank()) {
            return listOf(
                PhotoReportItem(
                    id = "def_ph_${id.takeLast(8)}",
                    uriString = photoUri,
                    authorId = reportedById.ifBlank { "emp_worker_1" },
                    authorName = reportedByName.ifBlank { "Сотрудник" },
                    capturedAtText = createdAtText.ifBlank { "Фотофиксация дефекта" },
                    gpsCoords = siteName.ifBlank { serviceTag },
                    comment = "[ДО] Фотофиксация дефекта: $equipmentNode"
                )
            )
        }
        return emptyList()
    }

    fun toTaskBoardDraft(
        targetEpochDay: Long,
        overrideSiteName: String = siteName
    ): TaskDraft {
        val cleanNode = equipmentNode.trim().ifBlank { "Узел оборудования" }
        val cleanService = serviceTag.ifBlank { serviceSubdivision.ifBlank { "УЭСАиТМ" } }
        val cleanZip = requiredZip.trim().ifBlank { "Без спец. ЗИП (штатный инструмент)" }
        val fullDescription = buildString {
            if (description.isNotBlank()) {
                append(description.trim())
                append("\n")
            }
            append("Узел оборудования: $cleanNode ($cleanService)\n")
            append("Необходимый ЗИП и материалы: $cleanZip")
        }
        val encodedPhotos = decodedPhotos().map { it.encode() }
        return TaskDraft(
            title = "Устранение дефекта [$cleanNode]: ${title.trim()}",
            description = fullDescription,
            assigneeId = TaskDocument.UNASSIGNED_BOARD_ASSIGNEE_ID,
            assigneeIds = emptyList(),
            customAssigneeName = "",
            priority = priorityEnum,
            dueDateEpochDay = targetEpochDay,
            deadlineTime = "08:00–17:00",
            requiresPhotoReport = true,
            minPhotoCount = maxOf(2, encodedPhotos.size + 1),
            requiresApproval = true,
            recurrenceRule = RecurrenceRule.NONE,
            targetVolume = 1.0,
            volumeUnit = "компл.",
            tags = listOf("Дефект", cleanNode, cleanService).distinct(),
            subtasks = checklistItems,
            geoLocation = overrideSiteName.ifBlank { cleanService },
            placeOnTaskBoard = true,
            targetBoardSubdivision = cleanService,
            photoItems = encodedPhotos
        )
    }

    fun toScheduledTaskDraft(
        targetEpochDay: Long,
        assignee: CorporateEmployee,
        siteName: String = assignee.siteName
    ): TaskDraft = toScheduledTaskDraft(
        targetEpochDay = targetEpochDay,
        assigneeId = assignee.id,
        assigneeIds = listOf(assignee.id),
        customAssigneeName = "",
        overrideSiteName = siteName
    )

    fun toScheduledTaskDraft(
        targetEpochDay: Long,
        assigneeId: String,
        assigneeIds: List<String> = listOf(assigneeId).filter { it.isNotBlank() },
        customAssigneeName: String = "",
        overrideSiteName: String = siteName
    ): TaskDraft {
        val cleanNode = equipmentNode.trim().ifBlank { "Узел оборудования" }
        val cleanService = serviceTag.ifBlank { serviceSubdivision.ifBlank { "УЭСАиТМ" } }
        val cleanZip = requiredZip.trim().ifBlank { "Без спец. ЗИП (штатный инструмент)" }
        val fullDescription = buildString {
            if (description.isNotBlank()) {
                append(description.trim())
                append("\n")
            }
            append("Узел оборудования: $cleanNode ($cleanService)\n")
            append("Необходимый ЗИП и материалы: $cleanZip")
        }
        val encodedPhotos = decodedPhotos().map { it.encode() }
        return TaskDraft(
            title = "Устранение дефекта [$cleanNode]: ${title.trim()}",
            description = fullDescription,
            assigneeId = assigneeId,
            assigneeIds = assigneeIds,
            customAssigneeName = customAssigneeName,
            priority = priorityEnum,
            dueDateEpochDay = targetEpochDay,
            deadlineTime = "08:00–17:00",
            requiresPhotoReport = true,
            minPhotoCount = maxOf(2, encodedPhotos.size + 1),
            requiresApproval = true,
            recurrenceRule = RecurrenceRule.NONE,
            targetVolume = 1.0,
            volumeUnit = "компл.",
            tags = listOf("Дефект", cleanNode, cleanService).distinct(),
            subtasks = checklistItems,
            geoLocation = overrideSiteName.ifBlank { cleanService },
            placeOnTaskBoard = false,
            targetBoardSubdivision = cleanService,
            photoItems = encodedPhotos
        )
    }
}


