package com.example.domain.rpg

import com.example.data.model.CorporateRole
import com.example.data.model.TaskPriority
import kotlin.math.roundToInt

enum class XpTransactionType(val code: String, val titleRu: String) {
    TASK_COMPLETION("TASK_COMPLETION", "Выполнение задачи"),
    SUPERVISOR_APPROVAL("SUPERVISOR_APPROVAL", "Подтверждение приёмки"),
    QUEST_REWARD("QUEST_REWARD", "Награда за квест"),
    ACHIEVEMENT_BONUS("ACHIEVEMENT_BONUS", "Бонус достижения"),
    AVATAR_PURCHASE("AVATAR_PURCHASE", "Покупка аватара"),
    SHOP_PURCHASE("SHOP_PURCHASE", "Покупка в магазине"),
    TEAM_GIFT("TEAM_GIFT", "Поддержка напарника"),
    TOTEM_CONTRIBUTION("TOTEM_CONTRIBUTION", "Вклад в тотем участка"),
    MYSTERY_BOX("MYSTERY_BOX", "Ящик ЗИП инженера"),
    REJECTION_PENALTY("REJECTION_PENALTY", "Штраф за возврат"),
    OVERDUE_PENALTY("OVERDUE_PENALTY", "Штраф за просрочку"),
    ROLLBACK_CANCELLATION("ROLLBACK_CANCELLATION", "Откат при отмене задачи"),
    ROLLBACK_REJECTION("ROLLBACK_REJECTION", "Откат при отклонении"),
    MANUAL_ADJUSTMENT("MANUAL_ADJUSTMENT", "Корректировка руководителем"),
    SEASON_RESET("SEASON_RESET", "Сезонный сброс"),
    PRESTIGE_RESET("PRESTIGE_RESET", "Переход на Престиж");

    companion object {
        fun fromCode(code: String): XpTransactionType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TASK_COMPLETION
    }
}

data class XpTransaction(
    val id: String,
    val employeeId: String,
    val employeeName: String,
    val taskId: String = "",
    val taskTitle: String = "",
    val type: XpTransactionType,
    val xpDelta: Int = 0,
    val reputationDelta: Int = 0,
    val coinsDelta: Int = 0,
    val priorityAtCompletion: TaskPriority? = null,
    val appliedMultipliersSummary: String = "",
    val reason: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val idempotencyKey: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val isRolledBack: Boolean = false
)

data class PriorityXpRule(
    val priority: TaskPriority,
    val baseXp: Int,
    val approvalBonusXp: Int,
    val coinDropChancePercent: Int = defaultCoinDropChance(priority),
    val minCoinsReward: Int = defaultMinCoins(priority),
    val maxCoinsReward: Int = defaultMaxCoins(priority)
) {
    companion object {
        fun defaultCoinDropChance(priority: TaskPriority): Int = when (priority) {
            TaskPriority.LOW -> 35
            TaskPriority.MEDIUM -> 55
            TaskPriority.HIGH -> 75
            TaskPriority.CRITICAL -> 90
            TaskPriority.EMERGENCY -> 100
        }

        fun defaultMinCoins(priority: TaskPriority): Int = when (priority) {
            TaskPriority.LOW -> 15
            TaskPriority.MEDIUM -> 30
            TaskPriority.HIGH -> 55
            TaskPriority.CRITICAL -> 90
            TaskPriority.EMERGENCY -> 140
        }

        fun defaultMaxCoins(priority: TaskPriority): Int = when (priority) {
            TaskPriority.LOW -> 25
            TaskPriority.MEDIUM -> 45
            TaskPriority.HIGH -> 80
            TaskPriority.CRITICAL -> 130
            TaskPriority.EMERGENCY -> 200
        }
    }
}

data class GamificationConfig(
    val priorityRules: Map<TaskPriority, PriorityXpRule> = defaultPriorityRules(),
    val onTimeBonusRate: Double = 0.20,
    val earlyBonusRate: Double = 0.35,
    val cleanPhotoBonusRate: Double = 0.10,
    val overduePenaltyRate: Double = 0.50,
    val rejectedPenaltyRate: Double = 0.25,
    val streakTier1Days: Int = 5,
    val streakTier1Multiplier: Double = 1.10,
    val streakTier2Days: Int = 10,
    val streakTier2Multiplier: Double = 1.25,
    val streakTier3Days: Int = 20,
    val streakTier3Multiplier: Double = 1.50,
    val levelCurveBaseXp: Double = 45.0,
    val levelCurveExponent: Double = 1.5,
    val maxLevel: Int = 20,
    val seasonalResetSpPenalty: Int = 1,
    val prestigePermanentBonusPerLevel: Double = 0.05,
    val customAvatarPrices: Map<String, Int> = emptyMap(),
    val customInventoryPrices: Map<String, Int> = emptyMap(),
    val customConsumablePrices: Map<String, Int> = emptyMap(),
    val customWorkPerkPrices: Map<String, Int> = emptyMap(),
    val peerGiftPriceCoins: Int = 50,
    val siteTotemStepCoins: Int = 100,
    val siteTotemTargetCoins: Int = 2000,
    val mysteryBoxPriceCoins: Int = 100,
    val customQuests: List<Quest> = emptyList()
) {
    fun ruleFor(priority: TaskPriority): PriorityXpRule =
        priorityRules[priority] ?: defaultPriorityRules()[priority] ?: PriorityXpRule(priority, 10, 5)

    fun priceForAvatar(preset: WorkAvatarPreset): Int =
        (customAvatarPrices[preset.id] ?: preset.priceCoins).coerceAtLeast(0)

    fun priceForInventoryItem(item: InventoryItem): Int =
        (customInventoryPrices[item.id] ?: item.priceCoins).coerceAtLeast(0)

    fun priceForConsumable(consumable: ShopConsumableType): Int =
        (customConsumablePrices[consumable.code] ?: consumable.priceCoins).coerceAtLeast(0)

    fun priceForWorkPerk(perk: WorkPerkType): Int =
        (customWorkPerkPrices[perk.code] ?: perk.priceCoins).coerceAtLeast(0)

    fun xpRequiredForLevel(level: Int): Int {
        if (level <= 1) return 0
        var cumulative = 0.0
        for (n in 1 until level) {
            cumulative += levelCurveBaseXp * Math.pow(n.toDouble(), levelCurveExponent)
        }
        return cumulative.roundToInt().coerceAtLeast(10)
    }

    companion object {
        fun defaultPriorityRules(): Map<TaskPriority, PriorityXpRule> = mapOf(
            TaskPriority.LOW to PriorityXpRule(TaskPriority.LOW, baseXp = 5, approvalBonusXp = 2, coinDropChancePercent = 35, minCoinsReward = 15, maxCoinsReward = 25),
            TaskPriority.MEDIUM to PriorityXpRule(TaskPriority.MEDIUM, baseXp = 10, approvalBonusXp = 5, coinDropChancePercent = 55, minCoinsReward = 30, maxCoinsReward = 45),
            TaskPriority.HIGH to PriorityXpRule(TaskPriority.HIGH, baseXp = 20, approvalBonusXp = 10, coinDropChancePercent = 75, minCoinsReward = 55, maxCoinsReward = 80),
            TaskPriority.CRITICAL to PriorityXpRule(TaskPriority.CRITICAL, baseXp = 35, approvalBonusXp = 15, coinDropChancePercent = 90, minCoinsReward = 90, maxCoinsReward = 130),
            TaskPriority.EMERGENCY to PriorityXpRule(TaskPriority.EMERGENCY, baseXp = 50, approvalBonusXp = 20, coinDropChancePercent = 100, minCoinsReward = 140, maxCoinsReward = 200)
        )
    }
}

data class LevelDefinition(
    val level: Int,
    val titleRu: String,
    val cumulativeXpRequired: Int,
    val rewardSkillPoints: Int
)

data class UserLevel(
    val level: Int,
    val totalXp: Int,
    val currentLevelFloorXp: Int,
    val nextLevelXp: Int,
    val progressFraction: Float,
    val isMaxLevel: Boolean
)

enum class ServiceSpecialization(
    val code: String,
    val shortTitleRu: String,
    val fullTitleRu: String,
    val descriptionRu: String
) {
    ASUTP_UESAITM(
        code = "ASUTP_UESAITM",
        shortTitleRu = "УЭСАиТМ (АСУТП)",
        fullTitleRu = "УЭСАиТМ — Участок эксплуатации средств автоматики и телемеханики (АСУТП / КИПиА)",
        descriptionRu = "ПЛК, SCADA, датчики 4–20 мА / HART, ССВД, пожарная сигнализация, шкафы САиТМ и радиосвязь"
    ),
    OGE(
        code = "OGE",
        shortTitleRu = "ОГЭ (Энергетика)",
        fullTitleRu = "ОГЭ — Отдел главного энергетика",
        descriptionRu = "Силовые трансформаторы, РУ-6/10/0.4 кВ, релейная защита (РЗА), АВР, ВЛ и электроустановки"
    ),
    OGM(
        code = "OGM",
        shortTitleRu = "ОГМ (Механика)",
        fullTitleRu = "ОГМ — Отдел главного механика",
        descriptionRu = "Магистральные насосные агрегаты (МНА), запорная арматура, приводы задвижек, центровка и подшипники"
    ),
    OEN(
        code = "OEN",
        shortTitleRu = "ОЭН (Нефтепроводы)",
        fullTitleRu = "ОЭН — Отдел эксплуатации нефтепроводов",
        descriptionRu = "Линейная часть МН, камеры пуска-приёма СОД, резервуарный парк (РВС) и технологические трубопроводы"
    );

    companion object {
        fun fromCode(code: String): ServiceSpecialization =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ASUTP_UESAITM
    }
}

enum class TaskWorkNature(val code: String, val titleRu: String) {
    PHYSICAL_LABOR("PHYSICAL_LABOR", "Физический труд и полевой монтаж"),
    MENTAL_AUTOMATION_ELECTRICAL("MENTAL_AUTOMATION_ELECTRICAL", "Умственный труд: Электрика, Электроника и АСУТП"),
    DOCUMENTATION_AND_SCHEMES("DOCUMENTATION_AND_SCHEMES", "Документация, схемы и отчётность"),
    SAFETY_AND_IRONY("SAFETY_AND_IRONY", "ТБ, дисциплина и ирония (опыт на ошибках)"),
    SERVICE_SPECIALIZATION("SERVICE_SPECIALIZATION", "Профиль службы (УЭСАиТМ / ОГЭ / ОГМ / ОЭН) и Надзор")
}

enum class SkillBranch(val code: String, val titleRu: String, val subtitleRu: String) {
    PROFESSIONAL(
        "PROFESSIONAL",
        "Физический труд и полевой монтаж",
        "Силовой и кабельный монтаж, шкафы САиТМ, задвижки, трассы и работа руками"
    ),
    QUALITY(
        "QUALITY",
        "Умственный труд: Электрика, Электроника и АСУТП",
        "ПЛК, SCADA, токовые петли 4–20 мА, датчики КИПиА, телемеханика и поиск плавающих КЗ"
    ),
    TEAM(
        "TEAM",
        "Документация, схемы и бюрократия",
        "Исполнительные схемы, журналы, акты поверки, сводные таблицы, письма и планы работ"
    ),
    SAFETY(
        "SAFETY",
        "ТБ, выживание и ироничные навыки",
        "ПУЭ, электробезопасность + юмористические навыки начального этапа, возвратов и переносов"
    ),
    LEADERSHIP(
        "LEADERSHIP",
        "Спецслужбы (УЭСАиТМ / ОГЭ / ОГМ / ОЭН) и Надзор",
        "Специализация служб эксплуатации (АСУТП, энергетики, механики, трубопроводчики) и контроль ИТР"
    );

    companion object {
        fun fromCode(code: String): SkillBranch =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PROFESSIONAL
    }
}

data class SkillDefinition(
    val id: String,
    val branch: SkillBranch,
    val titleRu: String,
    val descriptionRu: String,
    val maxLevel: Int = 5,
    val xpBonusPercentPerLevel: Int = 2,
    val prerequisiteSkillId: String? = null,
    val minRoleWeight: Int = CorporateRole.WORKER.hierarchyWeight,
    val isHumorousOrPenaltySkill: Boolean = false,
    val serviceTitlesRu: Map<ServiceSpecialization, String> = emptyMap(),
    val serviceDescriptionsRu: Map<ServiceSpecialization, String> = emptyMap()
) {
    fun titleForService(service: ServiceSpecialization): String =
        serviceTitlesRu[service]?.takeIf { it.isNotBlank() } ?: titleRu

    fun descriptionForService(service: ServiceSpecialization): String =
        serviceDescriptionsRu[service]?.takeIf { it.isNotBlank() } ?: descriptionRu
}

data class UserSkill(
    val skillId: String,
    val level: Int = 0
)

data class SkillPoint(
    val available: Int,
    val totalEarned: Int,
    val spent: Int
)

data class StatusDefinition(
    val rankIndex: Int,
    val minRoleWeight: Int,
    val minLevel: Int,
    val titleRu: String,
    val perkRu: String
)

data class UserStatus(
    val titleRu: String,
    val perkRu: String,
    val rankIndex: Int
)

enum class AchievementRarity(val code: String, val titleRu: String, val hexColor: Long) {
    COMMON("COMMON", "Обычное", 0xFF64748B),
    RARE("RARE", "Редкое", 0xFF2563EB),
    EPIC("EPIC", "Эпическое", 0xFF7C3AED),
    LEGENDARY("LEGENDARY", "Легендарное", 0xFFD97706);

    companion object {
        fun fromCode(code: String): AchievementRarity =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: COMMON
    }
}

data class Achievement(
    val id: String,
    val titleRu: String,
    val descriptionRu: String,
    val rarity: AchievementRarity,
    val xpReward: Int,
    val badgeItemId: String = ""
)

data class UserAchievement(
    val achievementId: String,
    val unlockedAtMillis: Long,
    val progressNote: String = ""
)

enum class QuestCadence(val code: String, val titleRu: String) {
    DAILY("DAILY", "Ежедневный"),
    WEEKLY("WEEKLY", "Еженедельный"),
    SEASONAL("SEASONAL", "Сезонный"),
    STORY("STORY", "Карьерный");

    companion object {
        fun fromCode(code: String): QuestCadence =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: DAILY
    }
}

enum class QuestMetricType(val code: String, val titleRu: String) {
    COMPLETE_TASKS("COMPLETE_TASKS", "Выполнение любых задач"),
    PHOTO_VERIFIED_TASKS("PHOTO_VERIFIED_TASKS", "Задачи с фотофиксацией"),
    FIRST_TRY_APPROVALS("FIRST_TRY_APPROVALS", "Приёмка с первого раза без возвратов"),
    HIGH_OR_ABOVE_TASKS("HIGH_OR_ABOVE_TASKS", "Задачи высокого/критического/аварийного приоритета"),
    SUPERVISOR_REVIEWS("SUPERVISOR_REVIEWS", "Приёмка и проверка отчётов (ИТР/Руководитель)");

    companion object {
        fun fromCode(code: String): QuestMetricType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: COMPLETE_TASKS
    }
}

data class Quest(
    val id: String,
    val titleRu: String,
    val descriptionRu: String,
    val cadence: QuestCadence,
    val metricType: QuestMetricType,
    val targetCount: Int,
    val xpReward: Int,
    val coinsReward: Int = 0,
    val reputationReward: Int = 1,
    val rewardItemId: String = "",
    val minRoleWeight: Int = CorporateRole.WORKER.hierarchyWeight,
    val isCustomAdminQuest: Boolean = false
)

data class UserQuestProgress(
    val questId: String,
    val periodKey: String,
    val currentCount: Int = 0,
    val countedTaskIds: List<String> = emptyList(),
    val completedAtMillis: Long? = null,
    val rewarded: Boolean = false
)

enum class InventoryItemCategory(val code: String, val titleRu: String) {
    BADGE("BADGE", "Значок"),
    AVATAR_FRAME("AVATAR_FRAME", "Рамка профиля"),
    TITLE("TITLE", "Титул"),
    THEME("THEME", "Тема карточки");

    companion object {
        fun fromCode(code: String): InventoryItemCategory =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: BADGE
    }
}

data class InventoryItem(
    val id: String,
    val nameRu: String,
    val descriptionRu: String,
    val category: InventoryItemCategory,
    val rarity: AchievementRarity,
    val accentHexLong: Long,
    val priceCoins: Int = 0,
    val minLevel: Int = 1
)

data class UserInventory(
    val ownedItemIds: List<String> = emptyList(),
    val equippedBadgeId: String? = null,
    val equippedFrameId: String? = null,
    val equippedTitleId: String? = null,
    val equippedThemeId: String? = null,
    val streakRecoveryTokens: Int = 1,
    val xpBoosterCharges: Int = 0
)

enum class ShopConsumableType(
    val code: String,
    val titleRu: String,
    val subtitleRu: String,
    val emoji: String,
    val priceCoins: Int,
    val rarity: AchievementRarity,
    val accentHex: Long,
    val minLevel: Int = 1
) {
    XP_BOOSTER_SHIFT(
        code = "XP_BOOSTER_SHIFT",
        titleRu = "Энерго-бустер смены (×1.5 XP)",
        subtitleRu = "+3 заряда форсажа: следующие 3 задачи приносят +50% опыта (×1.5 XP)",
        emoji = "⚡",
        priceCoins = 80,
        rarity = AchievementRarity.RARE,
        accentHex = 0xFF2563EB,
        minLevel = 2
    ),
    STREAK_SHIELD(
        code = "STREAK_SHIELD",
        titleRu = "Жетон «Страховка серии»",
        subtitleRu = "+1 жетон защиты серии (и мгновенное спасение серии, если она под угрозой)",
        emoji = "🛡️",
        priceCoins = 90,
        rarity = AchievementRarity.RARE,
        accentHex = 0xFFD97706,
        minLevel = 2
    ),
    REPUTATION_AMNESTY(
        code = "REPUTATION_AMNESTY",
        titleRu = "Амнистия «Чистый журнал»",
        subtitleRu = "Снимает штраф репутации (+5 к индексу надёжности, вплоть до 100/100)",
        emoji = "📜",
        priceCoins = 120,
        rarity = AchievementRarity.EPIC,
        accentHex = 0xFF10B981,
        minLevel = 4
    ),
    FREE_SKILL_RESET(
        code = "FREE_SKILL_RESET",
        titleRu = "Свиток сброса навыков без штрафа",
        subtitleRu = "Возвращает 100% вложенных очков SP без сезонного штрафа -1 SP",
        emoji = "🔄",
        priceCoins = 150,
        rarity = AchievementRarity.EPIC,
        accentHex = 0xFF0284C7,
        minLevel = 5
    ),
    EXTRA_SKILL_POINT(
        code = "EXTRA_SKILL_POINT",
        titleRu = "Дополнительное очко навыка (+1 SP)",
        subtitleRu = "Мгновенно добавляет +1 SP для прокачки дерева навыков",
        emoji = "🧠",
        priceCoins = 250,
        rarity = AchievementRarity.LEGENDARY,
        accentHex = 0xFF7C3AED,
        minLevel = 3
    );

    companion object {
        fun fromCode(code: String): ShopConsumableType? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

enum class WorkPerkType(
    val code: String,
    val titleRu: String,
    val descriptionRu: String,
    val emoji: String,
    val priceCoins: Int,
    val rarity: AchievementRarity,
    val accentHex: Long,
    val minLevel: Int = 1
) {
    ROUTE_CHOICE(
        code = "ROUTE_CHOICE",
        titleRu = "Право выбора задачи / маршрута обхода",
        descriptionRu = "Приоритетный выбор планового наряда или объекта обхода на смене",
        emoji = "🧭",
        priceCoins = 300,
        rarity = AchievementRarity.RARE,
        accentHex = 0xFF0284C7,
        minLevel = 3
    ),
    LUNCH_BONUS(
        code = "LUNCH_BONUS",
        titleRu = "+30 мин к перерыву / пятничной планёрке",
        descriptionRu = "Разовая согласованная с руководителем привилегия в безаварийную смену",
        emoji = "☕",
        priceCoins = 450,
        rarity = AchievementRarity.EPIC,
        accentHex = 0xFFD97706,
        minLevel = 5
    ),
    PREMIUM_TOOL_SIZ(
        code = "PREMIUM_TOOL_SIZ",
        titleRu = "Обновление инструмента / СИЗ вне очереди",
        descriptionRu = "Заявка на выдачу мультиметра, органайзера, фонаря или набора из резерва участка",
        emoji = "🧰",
        priceCoins = 800,
        rarity = AchievementRarity.EPIC,
        accentHex = 0xFF2563EB,
        minLevel = 7
    ),
    VACATION_PRIORITY(
        code = "VACATION_PRIORITY",
        titleRu = "Приоритетный балл в графике отпусков",
        descriptionRu = "Дополнительный весовой приоритет при согласовании дат отпуска или отгула",
        emoji = "🏖️",
        priceCoins = 1000,
        rarity = AchievementRarity.LEGENDARY,
        accentHex = 0xFF7C3AED,
        minLevel = 10
    );

    val subtitleRu: String
        get() = descriptionRu

    companion object {
        fun fromCode(code: String): WorkPerkType? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

enum class WorkPerkStatus(val code: String, val titleRu: String) {
    PENDING("PENDING", "На согласовании"),
    APPROVED("APPROVED", "Согласовано"),
    REJECTED("REJECTED", "Отклонено (возврат 💎)");

    companion object {
        fun fromCode(code: String): WorkPerkStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PENDING
    }
}

data class WorkPerkRedemption(
    val id: String,
    val perkType: WorkPerkType,
    val employeeId: String,
    val employeeName: String,
    val priceCoins: Int = perkType.priceCoins,
    val status: WorkPerkStatus = WorkPerkStatus.PENDING,
    val requestedAtMillis: Long = System.currentTimeMillis(),
    val reviewedByName: String = "",
    val reviewedAtMillis: Long? = null,
    val note: String = ""
) {
    val perkCode: String
        get() = perkType.code
    val perkTitleRu: String
        get() = perkType.titleRu
}

data class ReputationEntry(
    val id: String,
    val delta: Int,
    val resultingScore: Int,
    val reason: String,
    val createdAtMillis: Long
)

data class Reputation(
    val score: Int = 50,
    val history: List<ReputationEntry> = emptyList()
) {
    val tierTitleRu: String
        get() = when {
            score >= 90 -> "Образцовая надёжность"
            score >= 75 -> "Высокое доверие"
            score >= 55 -> "Надёжный исполнитель"
            score >= 35 -> "Требует внимания"
            else -> "Критическая зона"
        }
}

data class Streak(
    val currentDays: Int = 0,
    val bestDays: Int = 0,
    val lastActivityEpochDay: Long = 0L,
    val isAtRisk: Boolean = false,
    val recoveryUsedCount: Int = 0
)

data class Season(
    val id: String,
    val titleRu: String,
    val quarterCode: String,
    val startEpochDay: Long,
    val endEpochDay: Long,
    val isActive: Boolean = true
)

enum class LeaderboardPrivacy(val code: String, val titleRu: String) {
    SITE("SITE", "Виден всему участку"),
    GROUP("GROUP", "Только своей бригаде"),
    HIDDEN("HIDDEN", "Скрыт из рейтинга");

    companion object {
        fun fromCode(code: String): LeaderboardPrivacy =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SITE
    }
}

data class LeaderboardEntry(
    val employeeId: String,
    val employeeName: String,
    val role: CorporateRole,
    val groupId: String,
    val groupName: String,
    val rankTitle: String,
    val level: Int,
    val prestigeLevel: Int,
    val seasonXp: Int,
    val totalXp: Int,
    val reputation: Int,
    val streakDays: Int,
    val equippedTitle: String = "",
    val equippedBadgeName: String = "",
    val equippedThemeId: String = "",
    val privacy: LeaderboardPrivacy = LeaderboardPrivacy.SITE
)

data class PrestigeState(
    val prestigeLevel: Int = 0,
    val permanentXpMultiplierBonus: Double = 0.0,
    val emblemTitle: String = "Без престижа",
    val activatedAtMillis: Long? = null
)

enum class AvatarVisualStyle(val code: String, val badgeRu: String) {
    ANIME_MAGE("ANIME_MAGE", "Техномаг"),
    FANTASY_SHAMAN("FANTASY_SHAMAN", "Шаман"),
    ANIME_RANGER("ANIME_RANGER", "Укротитель"),
    ANIME_SAMURAI("ANIME_SAMURAI", "Самурай молний"),
    FANTASY_BERSERKER("FANTASY_BERSERKER", "Кузнец пламени"),
    ANIME_ALCHEMIST("ANIME_ALCHEMIST", "Охотник-алхимик"),
    ANIME_SHINOBI("ANIME_SHINOBI", "Кибер-шиноби"),
    FANTASY_PALADIN("FANTASY_PALADIN", "Рунный паладин"),
    ANIME_INQUISITOR("ANIME_INQUISITOR", "Грозовой магистр"),
    ANIME_SOVEREIGN("ANIME_SOVEREIGN", "Лорд-стратег"),
    FANTASY_KNIGHT("FANTASY_KNIGHT", "Рыцарь ордена"),
    FANTASY_WARLOCK("FANTASY_WARLOCK", "Хранитель артефактов"),
    FANTASY_ARCHMAGE("FANTASY_ARCHMAGE", "Архимаг эфира"),
    FANTASY_BOGATYR("FANTASY_BOGATYR", "Титан-богатырь"),
    ANIME_SNIPER("ANIME_SNIPER", "Неоновый снайпер"),
    ANIME_PROFESSOR("ANIME_PROFESSOR", "Профессор"),
    FANTASY_BARON("FANTASY_BARON", "Высший барон"),
    ANIME_DEMON_LORD("ANIME_DEMON_LORD", "Повелитель ночи"),
    ANIME_MECHA("ANIME_MECHA", "Меха-пилот"),
    FANTASY_VALKYRIE("FANTASY_VALKYRIE", "Небесный ястреб"),
    FANTASY_ORACLE("FANTASY_ORACLE", "Хроно-оракул"),
    ANIME_PHANTOM("ANIME_PHANTOM", "Призрачный жнец"),
    ANIME_OVERLORD("ANIME_OVERLORD", "Плазменный титан"),
    ANIME_FENRIR("ANIME_FENRIR", "Северный волк")
}

data class WorkAvatarPreset(
    val id: String,
    val titleRu: String,
    val subtitleRu: String,
    val emojiSymbol: String,
    val bgHex: Long,
    val accentHex: Long,
    val serviceTag: String,
    val visualStyle: AvatarVisualStyle = AvatarVisualStyle.ANIME_MAGE,
    val rarity: AchievementRarity = AchievementRarity.COMMON,
    val priceCoins: Int = 0,
    val minLevel: Int = 1
)

data class EmployeeRpgProfile(
    val employeeId: String,
    val totalXp: Int = 0,
    val seasonXp: Int = 0,
    val skillPointsAvailable: Int = 1,
    val skillPointsSpent: Int = 0,
    val skills: List<UserSkill> = emptyList(),
    val achievements: List<UserAchievement> = emptyList(),
    val questProgress: List<UserQuestProgress> = emptyList(),
    val inventory: UserInventory = UserInventory(),
    val reputation: Reputation = Reputation(score = 50),
    val streak: Streak = Streak(),
    val prestige: PrestigeState = PrestigeState(),
    val leaderboardPrivacy: LeaderboardPrivacy = LeaderboardPrivacy.SITE,
    val seasonSkillResetDoneForSeasonId: String = "",
    val lastEvaluatedEpochDay: Long = 0L,
    val avatarPresetId: String = "",
    val customAvatarUri: String = "",
    val avatarCoins: Int = 120,
    val unlockedAvatarIds: List<String> = emptyList(),
    val perkRedemptions: List<WorkPerkRedemption> = emptyList(),
    val peerGiftsSentCount: Int = 0,
    val peerGiftsReceivedCount: Int = 0,
    val totemContributedCoins: Int = 0
)

data class RpgWorkspaceState(
    val config: GamificationConfig = GamificationConfig(),
    val currentSeason: Season = Season(
        id = "season_2026_q4",
        titleRu = "Сезон Q4 2026: Ударная смена",
        quarterCode = "2026-Q4",
        startEpochDay = 20728L,
        endEpochDay = 20819L,
        isActive = true
    ),
    val profiles: Map<String, EmployeeRpgProfile> = emptyMap(),
    val transactions: List<XpTransaction> = emptyList(),
    val siteTotemPoolCoins: Int = 450
) {
    companion object {
        const val SITE_TOTEM_TARGET_COINS = 2000
    }

    val effectiveTotemTargetCoins: Int
        get() = config.siteTotemTargetCoins.coerceAtLeast(100)

    val isSiteTotemActive: Boolean
        get() = siteTotemPoolCoins >= effectiveTotemTargetCoins

    fun profileForEmployee(employee: com.example.data.model.CorporateEmployee): EmployeeRpgProfile {
        val canonicalId = com.example.data.model.SiteMemberDocument.canonicalMemberId(employee.id, employee.email)
        val normId = employee.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val candidates = listOf(canonicalId, employee.id, normId)
            .filter { it.isNotBlank() }
            .distinct()
            .mapNotNull { profiles[it] }
        if (candidates.isEmpty()) return EmployeeRpgProfile(employeeId = canonicalId.ifBlank { employee.id })
        val best = candidates.maxByOrNull {
            it.totalXp + it.skillPointsSpent * 100 + it.achievements.size * 50 + it.questProgress.size * 10 +
                it.unlockedAvatarIds.size * 25 + it.perkRedemptions.size * 30 +
                (if (it.customAvatarUri.isNotBlank() || it.avatarPresetId.isNotBlank()) 5 else 0)
        }!!
        val resolvedPreset = best.avatarPresetId.ifBlank {
            candidates.firstOrNull { it.avatarPresetId.isNotBlank() }?.avatarPresetId.orEmpty()
        }
        val resolvedCustomUri = best.customAvatarUri.ifBlank {
            candidates.firstOrNull { it.customAvatarUri.isNotBlank() }?.customAvatarUri.orEmpty()
        }
        val mergedUnlockedAvatars = candidates.flatMap { it.unlockedAvatarIds }.distinct()
        val mergedRedemptions = candidates.flatMap { it.perkRedemptions }.distinctBy { it.id }
        val bestCoins = candidates.maxOfOrNull { it.avatarCoins } ?: best.avatarCoins
        return best.copy(
            employeeId = canonicalId.ifBlank { employee.id },
            avatarPresetId = resolvedPreset,
            customAvatarUri = resolvedCustomUri,
            avatarCoins = bestCoins,
            unlockedAvatarIds = mergedUnlockedAvatars,
            perkRedemptions = mergedRedemptions
        )
    }

    fun profileForId(rawId: String, email: String = ""): EmployeeRpgProfile {
        val canonicalId = com.example.data.model.SiteMemberDocument.canonicalMemberId(rawId, email)
        val normId = rawId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val candidates = listOf(canonicalId, rawId, normId)
            .filter { it.isNotBlank() }
            .distinct()
            .mapNotNull { profiles[it] }
        if (candidates.isEmpty()) return EmployeeRpgProfile(employeeId = canonicalId.ifBlank { rawId })
        val best = candidates.maxByOrNull {
            it.totalXp + it.skillPointsSpent * 100 + it.achievements.size * 50 + it.questProgress.size * 10 +
                it.unlockedAvatarIds.size * 25 + it.perkRedemptions.size * 30 +
                (if (it.customAvatarUri.isNotBlank() || it.avatarPresetId.isNotBlank()) 5 else 0)
        }!!
        val resolvedPreset = best.avatarPresetId.ifBlank {
            candidates.firstOrNull { it.avatarPresetId.isNotBlank() }?.avatarPresetId.orEmpty()
        }
        val resolvedCustomUri = best.customAvatarUri.ifBlank {
            candidates.firstOrNull { it.customAvatarUri.isNotBlank() }?.customAvatarUri.orEmpty()
        }
        val mergedUnlockedAvatars = candidates.flatMap { it.unlockedAvatarIds }.distinct()
        val mergedRedemptions = candidates.flatMap { it.perkRedemptions }.distinctBy { it.id }
        val bestCoins = candidates.maxOfOrNull { it.avatarCoins } ?: best.avatarCoins
        return best.copy(
            employeeId = canonicalId.ifBlank { rawId },
            avatarPresetId = resolvedPreset,
            customAvatarUri = resolvedCustomUri,
            avatarCoins = bestCoins,
            unlockedAvatarIds = mergedUnlockedAvatars,
            perkRedemptions = mergedRedemptions
        )
    }
}

/**
 * Данные для генерации и экспорта персональной карты-удостоверения (RPG-паспорта сотрудника) в PNG.
 */
data class PersonalRpgIdCardData(
    val employeeId: String,
    val fullName: String,
    val shortName: String,
    val position: String,
    val roleTitleRu: String,
    val organizationName: String,
    val siteName: String,
    val subdivisionName: String,
    val serviceTitleRu: String,
    val level: Int,
    val totalXp: Int,
    val seasonXp: Int,
    val prestigeLevel: Int,
    val prestigeTitleRu: String,
    val statusRankTitleRu: String,
    val statusPerkRu: String,
    val equippedTitleRu: String,
    val equippedBadgeRu: String,
    val equippedFrameRu: String,
    val avatarPreset: WorkAvatarPreset,
    val reputationScore: Int,
    val streakDays: Int,
    val coinsBalance: Int,
    val unlockedAchievementsCount: Int,
    val totalAchievementsCount: Int,
    val topSkills: List<Pair<String, Int>>,
    val certificateCode: String,
    val issuedDateLabel: String
)

/**
 * Аналитика по подразделению/службе для дашборда «Узкие места участка».
 */
data class BottleneckSubdivisionStat(
    val subdivisionName: String,
    val totalTasks: Int,
    val carryoverTasksCount: Int,
    val totalCarryoverShifts: Int,
    val rejectedOrReturnedCount: Int,
    val onReviewCount: Int,
    val overdueCount: Int
) {
    val carryoverRatePercent: Int
        get() = if (totalTasks <= 0) 0 else ((carryoverTasksCount * 100.0) / totalTasks).roundToInt()
}

/**
 * Аналитика по категориям/тегам работ (где чаще всего происходят переносы и возвраты фотоотчётов).
 */
data class BottleneckCategoryStat(
    val categoryName: String,
    val totalTasks: Int,
    val carryoverCount: Int,
    val rejectionCount: Int,
    val sampleReason: String = ""
)

/**
 * Элемент очереди ожидания приёмки ИТР.
 */
data class BottleneckReviewQueueItem(
    val taskId: String,
    val taskTitle: String,
    val subdivisionName: String,
    val assigneeName: String,
    val reviewerName: String,
    val waitingDays: Long,
    val priority: TaskPriority,
    val photoCount: Int
)

/**
 * Сводный аналитический отчёт «Узкие места участка» для Руководителя и Администратора.
 */
data class SiteBottlenecksReport(
    val totalAnalyzedTasks: Int,
    val totalCarryoverTasks: Int,
    val totalCarryoverShifts: Int,
    val totalRejectedTasks: Int,
    val totalOnReviewTasks: Int,
    val staleOnReviewTasksCount: Int,
    val subdivisionStats: List<BottleneckSubdivisionStat>,
    val carryoverHotspotCategories: List<BottleneckCategoryStat>,
    val rejectionHotspotCategories: List<BottleneckCategoryStat>,
    val reviewQueueBottlenecks: List<BottleneckReviewQueueItem>,
    val recommendations: List<String>
)


