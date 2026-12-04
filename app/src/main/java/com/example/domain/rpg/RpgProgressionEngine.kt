package com.example.domain.rpg

import com.example.data.model.CorporateEmployee
import com.example.data.model.CorporateRole
import com.example.data.model.TaskDocument
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.seed.CorporateSeedData
import kotlin.math.roundToInt

data class RpgOperationResult(
    val state: RpgWorkspaceState,
    val bannerNote: String = "",
    val unlockedAchievementIds: List<String> = emptyList(),
    val completedQuestIds: List<String> = emptyList(),
    val leveledUpTo: Int? = null,
    val coinsEarnedTotal: Int = 0
)

object RpgProgressionEngine {

    val skillCatalog: List<SkillDefinition> = listOf(
        // =========================================================================
        // 1. ФИЗИЧЕСКИЙ ТРУД И ПОЛЕВОЙ МОНТАЖ (УЭСАиТМ / ОГЭ / ОГМ / ОЭН)
        // =========================================================================
        SkillDefinition(
            id = "sk_phys_montage",
            branch = SkillBranch.PROFESSIONAL,
            titleRu = "Монтаж без мата и кувалды (Шкафы САиТМ)",
            descriptionRu = "+2% к XP за физический труд: сборка шкафов автоматики, прокладка кабельных лотков и установка датчиков КИПиА",
            maxLevel = 5,
            xpBonusPercentPerLevel = 2,
            prerequisiteSkillId = null,
            serviceTitlesRu = mapOf(
                ServiceSpecialization.ASUTP_UESAITM to "Монтаж без мата и кувалды (Шкафы САиТМ)",
                ServiceSpecialization.OGE to "Укротитель силовых муфт 10 кВ (ОГЭ)",
                ServiceSpecialization.OGM to "Повелитель фланцев и шпилек М36 (ОГМ)",
                ServiceSpecialization.OEN to "Богатырь линейной задвижки (ОЭН)"
            ),
            serviceDescriptionsRu = mapOf(
                ServiceSpecialization.ASUTP_UESAITM to "+2% к XP за физический монтаж шкафов САиТМ, импульсных линий и датчиков давления",
                ServiceSpecialization.OGE to "+2% к XP за разделку бронированного силового кабеля и протяжку шин в РУ-6/10 кВ",
                ServiceSpecialization.OGM to "+2% к XP за физический демонтаж/монтаж задвижек, насосов МНА и замену торцевых уплотнений",
                ServiceSpecialization.OEN to "+2% к XP за шурфовку, ремонт изоляции трубы и работу на камерах пуска-приёма СОД"
            )
        ),
        SkillDefinition(
            id = "sk_phys_cable",
            branch = SkillBranch.PROFESSIONAL,
            titleRu = "Кабельный ниндзя (Прозвонка с закрытыми глазами)",
            descriptionRu = "+3% к XP за скоростную расшивку клеммников КИПиА и обжим НШВИ без единого КЗ",
            maxLevel = 5,
            xpBonusPercentPerLevel = 3,
            prerequisiteSkillId = "sk_phys_montage",
            serviceTitlesRu = mapOf(
                ServiceSpecialization.ASUTP_UESAITM to "Кабельный ниндзя (Прозвонка с закрытыми глазами)",
                ServiceSpecialization.OGE to "Гроза кабельных эстакад и фидеров (ОГЭ)",
                ServiceSpecialization.OGM to "Виртуоз подшипников и сальников (ОГМ)",
                ServiceSpecialization.OEN to "Мастер запасовки скребка КПП СОД (ОЭН)"
            ),
            serviceDescriptionsRu = mapOf(
                ServiceSpecialization.ASUTP_UESAITM to "+3% к XP за быструю расшивку многожильных контрольных кабелей в кроссовых шкафах АСУТП",
                ServiceSpecialization.OGE to "+3% к XP за безупречную прокладку силовых линий и подключение ячеек КРУН",
                ServiceSpecialization.OGM to "+3% к XP за переборку редукторов и маслосистем без «лишних деталей» после сборки",
                ServiceSpecialization.OEN to "+3% к XP за подготовку камер пуска-приёма СОД и опрессовку технологических трубопроводов"
            )
        ),
        SkillDefinition(
            id = "sk_phys_novice_grind",
            branch = SkillBranch.PROFESSIONAL,
            titleRu = "Подай-принеси и мастер болгарки 150 мм (Старт)",
            descriptionRu = "Юмор начального этапа (+2% к XP): таскание бухт КВВГ, резка листов металла, засыпка еврокубов песком и поиск «ведра компрессии»",
            maxLevel = 5,
            xpBonusPercentPerLevel = 2,
            prerequisiteSkillId = null,
            isHumorousOrPenaltySkill = true,
            serviceTitlesRu = mapOf(
                ServiceSpecialization.ASUTP_UESAITM to "Подай-принеси и мастер болгарки 150 мм (Старт САиТМ)",
                ServiceSpecialization.OGE to "Носитель диэлектрических бот и заземлений (Старт ОГЭ)",
                ServiceSpecialization.OGM to "Младший помощник кувалды и ключа на 46 (Старт ОГМ)",
                ServiceSpecialization.OEN to "Обходчик-марафонец с лопатой (Старт ОЭН)"
            )
        ),

        // =========================================================================
        // 2. УМСТВЕННЫЙ ТРУД: ЭЛЕКТРИКА, ЭЛЕКТРОНИКА И АСУТП
        // =========================================================================
        SkillDefinition(
            id = "sk_mind_plc",
            branch = SkillBranch.QUALITY,
            titleRu = "Заклинатель ПЛК, SCADA и Modbus",
            descriptionRu = "+2% к XP за умственный труд: диагностика контроллеров АСУТП, СДКУ, радиосвязи МПВ и пусконаладка защит",
            maxLevel = 5,
            xpBonusPercentPerLevel = 2,
            prerequisiteSkillId = null,
            serviceTitlesRu = mapOf(
                ServiceSpecialization.ASUTP_UESAITM to "Заклинатель ПЛК, SCADA и Modbus (УЭСАиТМ)",
                ServiceSpecialization.OGE to "Шаман микропроцессорной РЗА и АВР (ОГЭ)",
                ServiceSpecialization.OGM to "Аналитик вибродиагностики и термографии МНА (ОГМ)",
                ServiceSpecialization.OEN to "Повелитель гидравлических режимов МН (ОЭН)"
            ),
            serviceDescriptionsRu = mapOf(
                ServiceSpecialization.ASUTP_UESAITM to "+2% к XP за наладку ПЛК, опрос радиостанций, ССВД и маскирование защит МНА на холостом ходу",
                ServiceSpecialization.OGE to "+2% к XP за расчёт уставок релейной защиты, настройку АВР и анализ осциллограмм",
                ServiceSpecialization.OGM to "+2% к XP за спектральный анализ вибрации насосных агрегатов и диагностику торцевых уплотнений",
                ServiceSpecialization.OEN to "+2% к XP за контроль профиля давлений, расхода и герметичности магистрального нефтепровода"
            )
        ),
        SkillDefinition(
            id = "sk_mind_logic",
            branch = SkillBranch.QUALITY,
            titleRu = "Осциллограф головного мозга (Петля 4–20 мА / HART)",
            descriptionRu = "+3% к XP за поиск плавающей наводки в цепях Метранов, пожарных извещателей и датчиков уровня КНС",
            maxLevel = 5,
            xpBonusPercentPerLevel = 3,
            prerequisiteSkillId = "sk_mind_plc",
            serviceTitlesRu = mapOf(
                ServiceSpecialization.ASUTP_UESAITM to "Осциллограф головного мозга (Петля 4–20 мА / HART)",
                ServiceSpecialization.OGE to "Телепат гармоник, фазировки и cos φ (ОГЭ)",
                ServiceSpecialization.OGM to "Магистр лазерной центровки валов (ОГМ)",
                ServiceSpecialization.OEN to "Дешифратор внутритрубной дефектоскопии ВИП (ОЭН)"
            ),
            serviceDescriptionsRu = mapOf(
                ServiceSpecialization.ASUTP_UESAITM to "+3% к XP за устранение ошибок ССВД МНС, калибровку датчиков Метран и настройку токовых петель",
                ServiceSpecialization.OGE to "+3% к XP за поиск однофазных замыканий на землю и испытания изоляции повышенным напряжением",
                ServiceSpecialization.OGM to "+3% к XP за выверку соосности валов насоса и электродвигателя с точностью до 0,02 мм",
                ServiceSpecialization.OEN to "+3% к XP за точную идентификацию дефектов стенки трубы по данным дефектоскопа"
            )
        ),

        // =========================================================================
        // 3. ДОКУМЕНТАЦИЯ, СХЕМЫ И ИНЖЕНЕРНАЯ БЮРОКРАТИЯ
        // =========================================================================
        SkillDefinition(
            id = "sk_doc_bureau",
            branch = SkillBranch.TEAM,
            titleRu = "Властелин ГОСТов, ПУЭ и кабельных журналов",
            descriptionRu = "+2% к XP за работу с документацией: журналы распоряжений, сводные таблицы радиостанций, планы на месяц и письма",
            maxLevel = 5,
            xpBonusPercentPerLevel = 2,
            prerequisiteSkillId = null,
            serviceTitlesRu = mapOf(
                ServiceSpecialization.ASUTP_UESAITM to "Властелин ГОСТов, ПУЭ и кабельных журналов (САиТМ)",
                ServiceSpecialization.OGE to "Архивариус однолинейных схем и бланков переключений (ОГЭ)",
                ServiceSpecialization.OGM to "Летописец формуляров МНА и дефектных ведомостей (ОГМ)",
                ServiceSpecialization.OEN to "Хранитель паспортов РВС и градуировочных таблиц (ОЭН)"
            )
        ),
        SkillDefinition(
            id = "sk_doc_act",
            branch = SkillBranch.TEAM,
            titleRu = "Печать одобрения (Акты поверки и наряды с 1-го раза)",
            descriptionRu = "+3% к XP за подготовку графиков поверки Метранов, актов приёмки АСУТП и исполнительных схем без единого возврата",
            maxLevel = 5,
            xpBonusPercentPerLevel = 3,
            prerequisiteSkillId = "sk_doc_bureau",
            serviceTitlesRu = mapOf(
                ServiceSpecialization.ASUTP_UESAITM to "Печать одобрения (Акты поверки и схемы АСУТП с 1-го раза)",
                ServiceSpecialization.OGE to "Мастер наряда-допуска в электроустановках (ОГЭ)",
                ServiceSpecialization.OGM to "Гуру актов гидроиспытаний и ревизии арматуры (ОГМ)",
                ServiceSpecialization.OEN to "Маэстро актов пуска-приёма СОД и техкарт (ОЭН)"
            )
        ),

        // =========================================================================
        // 4. ТБ, ВЫЖИВАНИЕ И ИРОНИЧНЫЕ НАВЫКИ (ЗА КОСЯКИ, ВОЗВРАТЫ И НАЧАЛЬНЫЙ ЭТАП)
        // =========================================================================
        SkillDefinition(
            id = "sk_safe_pue",
            branch = SkillBranch.SAFETY,
            titleRu = "Выжил после 380В (Инстинкт самосохранения)",
            descriptionRu = "+2% к XP за соблюдение ПУЭ и проверку отсутствия напряжения перед тем, как лезть отвёрткой в шкаф",
            maxLevel = 5,
            xpBonusPercentPerLevel = 2,
            prerequisiteSkillId = null
        ),
        SkillDefinition(
            id = "sk_safe_humor",
            branch = SkillBranch.SAFETY,
            titleRu = "Магистр синей изоленты и стяжек",
            descriptionRu = "Тонкий инженерный юмор (+3% к XP): если держится на синей изоленте — значит по ГОСТу, но за клеммы WAGO и бирки дают бонус",
            maxLevel = 5,
            xpBonusPercentPerLevel = 3,
            prerequisiteSkillId = "sk_safe_pue",
            isHumorousOrPenaltySkill = true
        ),
        SkillDefinition(
            id = "sk_irony_excuse",
            branch = SkillBranch.SAFETY,
            titleRu = "Гуру объяснительных: «Оно само сработало!»",
            descriptionRu = "Ирония за возвраты отчётов (+1% утешительного XP): автоматически качается при отклонении отчёта или замечаниях («Это наводка в линии, а не мой косяк!»)",
            maxLevel = 5,
            xpBonusPercentPerLevel = 1,
            prerequisiteSkillId = null,
            isHumorousOrPenaltySkill = true
        ),
        SkillDefinition(
            id = "sk_irony_blame",
            branch = SkillBranch.SAFETY,
            titleRu = "Стрелочник 80-го уровня («Это смежники и магнитные бури!»)",
            descriptionRu = "Не очень тонкий юмор за переносы задач и просрочки (+1% XP): автоматически качается при переносе невыполненных объёмов на завтра",
            maxLevel = 5,
            xpBonusPercentPerLevel = 1,
            prerequisiteSkillId = null,
            isHumorousOrPenaltySkill = true
        ),

        // =========================================================================
        // 5. СПЕЦСЛУЖБЫ (УЭСАиТМ / ОГЭ / ОГМ / ОЭН) И НАДЗОР ИТР
        // =========================================================================
        SkillDefinition(
            id = "sk_spec_asutp",
            branch = SkillBranch.LEADERSHIP,
            titleRu = "Спецкурс УЭСАиТМ: Телемеханика, ССВД и МПВ",
            descriptionRu = "+2% к XP за профильные задачи участка средств автоматики и телемеханики (АСУТП, пожарная автоматика, связь)",
            maxLevel = 5,
            xpBonusPercentPerLevel = 2,
            prerequisiteSkillId = null
        ),
        SkillDefinition(
            id = "sk_spec_oge",
            branch = SkillBranch.LEADERSHIP,
            titleRu = "Спецкурс ОГЭ: Энергия трансформаторов и РУ",
            descriptionRu = "+2% к XP за задачи отдела главного энергетика (электроснабжение, АВР, ЗРУ, освещение и кабельные сети)",
            maxLevel = 5,
            xpBonusPercentPerLevel = 2,
            prerequisiteSkillId = null
        ),
        SkillDefinition(
            id = "sk_spec_ogm",
            branch = SkillBranch.LEADERSHIP,
            titleRu = "Спецкурс ОГМ: Механика МНА и запорной арматуры",
            descriptionRu = "+2% к XP за задачи отдела главного механика (насосы, приводы задвижек, КНС, откачка и механообработка)",
            maxLevel = 5,
            xpBonusPercentPerLevel = 2,
            prerequisiteSkillId = null
        ),
        SkillDefinition(
            id = "sk_spec_oen",
            branch = SkillBranch.LEADERSHIP,
            titleRu = "Спецкурс ОЭН: Эксплуатация нефтепроводов и РВС",
            descriptionRu = "+2% к XP за задачи отдела эксплуатации нефтепроводов (линейная часть, технологические трубопроводы, еврокубы и откачка)",
            maxLevel = 5,
            xpBonusPercentPerLevel = 2,
            prerequisiteSkillId = null
        ),
        SkillDefinition(
            id = "sk_lead_review",
            branch = SkillBranch.LEADERSHIP,
            titleRu = "Око Технадзора (Оперативная приёмка ИТР)",
            descriptionRu = "+2% к XP за быструю проверку фотоотчётов подчинённых и жёсткий отсев халтуры",
            maxLevel = 5,
            xpBonusPercentPerLevel = 2,
            prerequisiteSkillId = null,
            minRoleWeight = CorporateRole.ITR.hierarchyWeight
        ),
        SkillDefinition(
            id = "sk_lead_mentor",
            branch = SkillBranch.LEADERSHIP,
            titleRu = "Дедлайн-терапевт смены (Разгон спящих бригад)",
            descriptionRu = "+3% к XP за координацию участка, проведение планёрок и закрытие сменных заданий без переносов",
            maxLevel = 5,
            xpBonusPercentPerLevel = 3,
            prerequisiteSkillId = "sk_lead_review",
            minRoleWeight = CorporateRole.ITR.hierarchyWeight
        )
    )

    val achievementCatalog: List<Achievement> = listOf(
        Achievement(
            id = "ach_first_approved",
            titleRu = "Первый наряд сдан",
            descriptionRu = "Получить первое подтверждение выполненной задачи",
            rarity = AchievementRarity.COMMON,
            xpReward = 15,
            badgeItemId = "item_badge_starter"
        ),
        Achievement(
            id = "ach_streak_5",
            titleRu = "Стабильная смена (5 дней)",
            descriptionRu = "Поддерживать серию выполнения 5 дней подряд",
            rarity = AchievementRarity.COMMON,
            xpReward = 25,
            badgeItemId = "item_badge_streak5"
        ),
        Achievement(
            id = "ach_streak_10",
            titleRu = "Дисциплина 10/10",
            descriptionRu = "Серия выполнения 10 дней подряд без срывов",
            rarity = AchievementRarity.RARE,
            xpReward = 50,
            badgeItemId = "item_frame_cobalt"
        ),
        Achievement(
            id = "ach_photo_master",
            titleRu = "Эталонный фотоконтроль",
            descriptionRu = "Сдать 5 задач с обязательным фотоотчётом без замечаний",
            rarity = AchievementRarity.RARE,
            xpReward = 45,
            badgeItemId = "item_badge_lens"
        ),
        Achievement(
            id = "ach_emergency_hero",
            titleRu = "Аварийный резерв",
            descriptionRu = "Закрыть задачу с приоритетом «Аварийный» или «Критический»",
            rarity = AchievementRarity.EPIC,
            xpReward = 65,
            badgeItemId = "item_title_guardian"
        ),
        Achievement(
            id = "ach_reputation_90",
            titleRu = "Безупречная репутация",
            descriptionRu = "Достичь индекса репутации 90 и выше",
            rarity = AchievementRarity.EPIC,
            xpReward = 60,
            badgeItemId = "item_frame_gold"
        ),
        Achievement(
            id = "ach_streak_20",
            titleRu = "Железная смена (20 дней)",
            descriptionRu = "Серия 20 дней подряд на максимальном множителе ×1.5",
            rarity = AchievementRarity.LEGENDARY,
            xpReward = 120,
            badgeItemId = "item_title_legend"
        ),
        Achievement(
            id = "ach_prestige_1",
            titleRu = "Ветеран Престижа",
            descriptionRu = "Достичь максимального уровня и активировать Престиж",
            rarity = AchievementRarity.LEGENDARY,
            xpReward = 150,
            badgeItemId = "item_badge_prestige"
        )
    )

    val questCatalog: List<Quest> = listOf(
        Quest(
            id = "q_daily_2_tasks",
            titleRu = "Ударная смена",
            descriptionRu = "Завершить и подтвердить 2 задачи за текущий день",
            cadence = QuestCadence.DAILY,
            metricType = QuestMetricType.COMPLETE_TASKS,
            targetCount = 2,
            xpReward = 20,
            reputationReward = 1
        ),
        Quest(
            id = "q_daily_photo",
            titleRu = "Чистая фотофиксация",
            descriptionRu = "Сдать 1 задачу с подтверждённым фотоотчётом",
            cadence = QuestCadence.DAILY,
            metricType = QuestMetricType.PHOTO_VERIFIED_TASKS,
            targetCount = 1,
            xpReward = 15,
            reputationReward = 1
        ),
        Quest(
            id = "q_weekly_5_first_try",
            titleRu = "Без возвратов",
            descriptionRu = "Сдать 5 задач с 1-го предъявления за неделю",
            cadence = QuestCadence.WEEKLY,
            metricType = QuestMetricType.FIRST_TRY_APPROVALS,
            targetCount = 5,
            xpReward = 60,
            reputationReward = 3,
            rewardItemId = "item_badge_streak5"
        ),
        Quest(
            id = "q_weekly_high_prio",
            titleRu = "Приоритетный фронт",
            descriptionRu = "Выполнить 3 задачи с приоритетом Высокий/Критический/Аварийный",
            cadence = QuestCadence.WEEKLY,
            metricType = QuestMetricType.HIGH_OR_ABOVE_TASKS,
            targetCount = 3,
            xpReward = 70,
            reputationReward = 3
        ),
        Quest(
            id = "q_seasonal_25",
            titleRu = "Опора объекта (Сезон)",
            descriptionRu = "Выполнить и подтвердить 25 задач в течение квартального сезона",
            cadence = QuestCadence.SEASONAL,
            metricType = QuestMetricType.COMPLETE_TASKS,
            targetCount = 25,
            xpReward = 180,
            reputationReward = 5,
            rewardItemId = "item_frame_gold"
        ),
        Quest(
            id = "q_story_itr_review",
            titleRu = "Точный контроль ИТР",
            descriptionRu = "Провести приёмку 10 отчётов подчинённых без просрочек",
            cadence = QuestCadence.STORY,
            metricType = QuestMetricType.SUPERVISOR_REVIEWS,
            targetCount = 10,
            xpReward = 90,
            reputationReward = 4,
            minRoleWeight = CorporateRole.ITR.hierarchyWeight
        )
    )

    val inventoryCatalog: List<InventoryItem> = listOf(
        InventoryItem(
            id = "item_badge_starter",
            nameRu = "Знак допуска",
            descriptionRu = "Выдаётся за первый подтверждённый отчёт",
            category = InventoryItemCategory.BADGE,
            rarity = AchievementRarity.COMMON,
            accentHexLong = 0xFF10B981,
            minLevel = 1
        ),
        InventoryItem(
            id = "item_badge_streak5",
            nameRu = "Искры смены ×5",
            descriptionRu = "За серию 5 дней без срывов",
            category = InventoryItemCategory.BADGE,
            rarity = AchievementRarity.COMMON,
            accentHexLong = 0xFFF59E0B,
            minLevel = 2
        ),
        InventoryItem(
            id = "item_badge_lens",
            nameRu = "Объектив ОТК",
            descriptionRu = "За эталонную фотофиксацию работ",
            category = InventoryItemCategory.BADGE,
            rarity = AchievementRarity.RARE,
            accentHexLong = 0xFF0284C7,
            minLevel = 3
        ),
        InventoryItem(
            id = "item_frame_cobalt",
            nameRu = "Кобальтовый контур",
            descriptionRu = "Рамка профиля за 10-дневную серию",
            category = InventoryItemCategory.AVATAR_FRAME,
            rarity = AchievementRarity.RARE,
            accentHexLong = 0xFF2563EB,
            minLevel = 4
        ),
        InventoryItem(
            id = "item_frame_gold",
            nameRu = "Золотой стандарт",
            descriptionRu = "Рамка профиля за безупречную репутацию (90+)",
            category = InventoryItemCategory.AVATAR_FRAME,
            rarity = AchievementRarity.EPIC,
            accentHexLong = 0xFFD97706,
            minLevel = 5
        ),
        InventoryItem(
            id = "item_title_guardian",
            nameRu = "Ликвидатор ЧС",
            descriptionRu = "Почётный титул за выполнение аварийных задач",
            category = InventoryItemCategory.TITLE,
            rarity = AchievementRarity.EPIC,
            accentHexLong = 0xFFDC2626,
            minLevel = 6
        ),
        InventoryItem(
            id = "item_title_legend",
            nameRu = "Легенда объекта",
            descriptionRu = "Легендарный титул за серию 20 дней подряд",
            category = InventoryItemCategory.TITLE,
            rarity = AchievementRarity.LEGENDARY,
            accentHexLong = 0xFF7C3AED,
            minLevel = 8
        ),
        InventoryItem(
            id = "item_badge_prestige",
            nameRu = "Звезда Престижа",
            descriptionRu = "Отличительный знак ветерана Престижа",
            category = InventoryItemCategory.BADGE,
            rarity = AchievementRarity.LEGENDARY,
            accentHexLong = 0xFFD97706,
            minLevel = 10
        ),
        // Покупаемые в Магазине за 💎 кристаллы рамки, титулы, штампы и темы (с привязкой к уровню)
        InventoryItem(
            id = "item_frame_arc_6kv",
            nameRu = "Электрическая дуга 6 кВ",
            descriptionRu = "Неоновая рамка высоковольтного разряда вокруг 3D-аватара",
            category = InventoryItemCategory.AVATAR_FRAME,
            rarity = AchievementRarity.RARE,
            accentHexLong = 0xFF38BDF8,
            priceCoins = 140,
            minLevel = 3
        ),
        InventoryItem(
            id = "item_frame_flange_gold",
            nameRu = "Золотой фланец ВД",
            descriptionRu = "Массивная 3D-рамка высокого давления с болтами М36",
            category = InventoryItemCategory.AVATAR_FRAME,
            rarity = AchievementRarity.EPIC,
            accentHexLong = 0xFFF59E0B,
            priceCoins = 180,
            minLevel = 6
        ),
        InventoryItem(
            id = "item_frame_scada_plasma",
            nameRu = "Плазменный контур SCADA",
            descriptionRu = "Кибер-рамка оператора АСУТП с телеметрическим свечением",
            category = InventoryItemCategory.AVATAR_FRAME,
            rarity = AchievementRarity.EPIC,
            accentHexLong = 0xFFA855F7,
            priceCoins = 220,
            minLevel = 8
        ),
        InventoryItem(
            id = "item_frame_arctic_shield",
            nameRu = "Ледяной щит Заполярья",
            descriptionRu = "Кристаллическая рамка ветерана зимних обходов в -40°C",
            category = InventoryItemCategory.AVATAR_FRAME,
            rarity = AchievementRarity.LEGENDARY,
            accentHexLong = 0xFF06B6D4,
            priceCoins = 260,
            minLevel = 10
        ),
        InventoryItem(
            id = "item_title_metran_keeper",
            nameRu = "Хранитель Метранов",
            descriptionRu = "Почётный титул мастера токовых петель 4–20 мА",
            category = InventoryItemCategory.TITLE,
            rarity = AchievementRarity.RARE,
            accentHexLong = 0xFF10B981,
            priceCoins = 110,
            minLevel = 2
        ),
        InventoryItem(
            id = "item_title_ppr_legend",
            nameRu = "Легенда ППР",
            descriptionRu = "Титул специалиста, закрывающего плановый ремонт раньше графика",
            category = InventoryItemCategory.TITLE,
            rarity = AchievementRarity.RARE,
            accentHexLong = 0xFF3B82F6,
            priceCoins = 130,
            minLevel = 4
        ),
        InventoryItem(
            id = "item_title_technadzor_proof",
            nameRu = "Неприкасаемый для Технадзора",
            descriptionRu = "Эпический титул за идеальные наряды-допуски и журналы",
            category = InventoryItemCategory.TITLE,
            rarity = AchievementRarity.EPIC,
            accentHexLong = 0xFFEC4899,
            priceCoins = 150,
            minLevel = 7
        ),
        InventoryItem(
            id = "item_title_zero_accident_titan",
            nameRu = "Безаварийный титан",
            descriptionRu = "Легендарный титул за нулевой простой оборудования участка",
            category = InventoryItemCategory.TITLE,
            rarity = AchievementRarity.LEGENDARY,
            accentHexLong = 0xFFEAB308,
            priceCoins = 240,
            minLevel = 12
        ),
        InventoryItem(
            id = "item_badge_gost_stamp",
            nameRu = "Штамп: Сдано по ГОСТу",
            descriptionRu = "Личный золотой штамп качества на фотоотчётах с 1-го предъявления",
            category = InventoryItemCategory.BADGE,
            rarity = AchievementRarity.EPIC,
            accentHexLong = 0xFF14B8A6,
            priceCoins = 140,
            minLevel = 5
        ),
        InventoryItem(
            id = "item_theme_gold_leader",
            nameRu = "Золотая плашка Рейтинга",
            descriptionRu = "Выделяет вашу карточку в общем Рейтинге участка золотым свечением",
            category = InventoryItemCategory.THEME,
            rarity = AchievementRarity.LEGENDARY,
            accentHexLong = 0xFFF59E0B,
            priceCoins = 200,
            minLevel = 3
        )
    )

    val statusCatalog: List<StatusDefinition> = listOf(
        // Worker statuses
        StatusDefinition(1, CorporateRole.WORKER.hierarchyWeight, 1, "Стажёр", "Базовый допуск к нарядам"),
        StatusDefinition(2, CorporateRole.WORKER.hierarchyWeight, 3, "Рабочий", "+2% доверия при самоконтроле"),
        StatusDefinition(3, CorporateRole.WORKER.hierarchyWeight, 7, "Мастер", "Приоритет в сложных нарядах"),
        StatusDefinition(4, CorporateRole.WORKER.hierarchyWeight, 12, "Бригадир", "Старший в звене"),
        // ITR statuses
        StatusDefinition(1, CorporateRole.ITR.hierarchyWeight, 1, "Инженер", "Контроль смен и бригад"),
        StatusDefinition(2, CorporateRole.ITR.hierarchyWeight, 5, "Старший ИТР", "Расширенная координация участка"),
        StatusDefinition(3, CorporateRole.ITR.hierarchyWeight, 10, "Ведущий инженер", "Технический арбитр участка"),
        StatusDefinition(4, CorporateRole.ITR.hierarchyWeight, 15, "Главный специалист", "Высший инженерный статус"),
        // HEAD / ADMIN statuses
        StatusDefinition(1, CorporateRole.HEAD.hierarchyWeight, 1, "Руководитель", "Управление участком и приёмкой"),
        StatusDefinition(2, CorporateRole.HEAD.hierarchyWeight, 6, "Начальник участка", "Полная координация потоков"),
        StatusDefinition(3, CorporateRole.HEAD.hierarchyWeight, 12, "Руководитель проекта", "Межучастковая стратегия"),
        StatusDefinition(4, CorporateRole.HEAD.hierarchyWeight, 17, "Директор", "Высший управленческий ранг")
    )

    fun resolveUserLevel(totalXp: Int, config: GamificationConfig): UserLevel {
        val safeXp = totalXp.coerceAtLeast(0)
        var level = 1
        while (level < config.maxLevel && safeXp >= config.xpRequiredForLevel(level + 1)) {
            level++
        }
        val floorXp = config.xpRequiredForLevel(level)
        val isMax = level >= config.maxLevel
        val nextXp = if (isMax) floorXp else config.xpRequiredForLevel(level + 1)
        val progress = if (isMax || nextXp <= floorXp) {
            1f
        } else {
            ((safeXp - floorXp).toFloat() / (nextXp - floorXp).toFloat()).coerceIn(0f, 1f)
        }
        return UserLevel(
            level = level,
            totalXp = safeXp,
            currentLevelFloorXp = floorXp,
            nextLevelXp = nextXp,
            progressFraction = progress,
            isMaxLevel = isMax
        )
    }

    fun resolveUserStatus(role: CorporateRole, level: Int): UserStatus {
        val bucketWeight = when {
            role.isAdminOrHead -> CorporateRole.HEAD.hierarchyWeight
            role == CorporateRole.ITR -> CorporateRole.ITR.hierarchyWeight
            else -> CorporateRole.WORKER.hierarchyWeight
        }
        val match = statusCatalog
            .filter { it.minRoleWeight == bucketWeight && level >= it.minLevel }
            .maxByOrNull { it.minLevel }
            ?: statusCatalog.first { it.minRoleWeight == bucketWeight }
        return UserStatus(
            titleRu = match.titleRu,
            perkRu = match.perkRu,
            rankIndex = match.rankIndex
        )
    }

    fun streakMultiplierFor(streakDays: Int, config: GamificationConfig): Double = when {
        streakDays >= config.streakTier3Days -> config.streakTier3Multiplier
        streakDays >= config.streakTier2Days -> config.streakTier2Multiplier
        streakDays >= config.streakTier1Days -> config.streakTier1Multiplier
        else -> 1.0
    }

    fun resolveEmployeeServiceSpecialization(
        employee: CorporateEmployee? = null,
        task: TaskDocument? = null
    ): ServiceSpecialization {
        val combined = listOfNotNull(
            employee?.siteName,
            employee?.groupName,
            employee?.position,
            task?.geoLocation,
            task?.groupName,
            task?.title
        ).joinToString(" ").lowercase()

        return when {
            combined.contains("огэ") ||
                combined.contains("главного энергетика") ||
                combined.contains("энерго") ||
                combined.contains("зру") ||
                combined.contains("трансформатор") -> ServiceSpecialization.OGE
            combined.contains("огм") ||
                combined.contains("главного механика") ||
                combined.contains("механик") && !combined.contains("электромеханик") && !combined.contains("телемехан") -> ServiceSpecialization.OGM
            combined.contains("оэн") ||
                combined.contains("эксплуатации нефтепроводов") ||
                combined.contains("трубопровод") ||
                combined.contains("кпп сод") -> ServiceSpecialization.OEN
            else -> ServiceSpecialization.ASUTP_UESAITM
        }
    }

    /**
     * Определяет характер работ по содержанию назначенной задачи:
     * физический труд, умственный труд в электрике/электронике/АСУТП, документация, ТБ/ирония и спецслужба.
     */
    fun classifyTaskWorkNatures(task: TaskDocument): List<TaskWorkNature> {
        val text = buildString {
            append(task.title).append(' ')
            append(task.description).append(' ')
            append(task.geoLocation).append(' ')
            task.visibleTags.forEach { append(it).append(' ') }
            task.decodedSubtasks().forEach { append(it.title).append(' ') }
        }.lowercase()

        val natures = mutableSetOf<TaskWorkNature>()

        val isPhysical = listOf(
            "монтаж", "демонтаж", "отпилить", "распил", "болгарк", "перевести", "перенести",
            "отнести", "установить", "еврокуб", "песк", "песком", "лист", "металл", "шкаф",
            "крышк", "трактор", "кабел", "задвиж", "кнс", "откачк", "фгу", "проссвет", "мешк"
        ).any { text.contains(it) }
        if (isPhysical) {
            natures.add(TaskWorkNature.PHYSICAL_LABOR)
        }

        val isMentalAutomationOrElectrical = listOf(
            "асутп", "саитм", "уэсаитм", "кипиа", "датчик", "метран", "извещател", "ссвд",
            "мнс", "плк", "scada", "сигнализац", "пожарн", "радиостанц", "радиосвяз", "мпв",
            "автоматик", "телемехан", "схем", "питани", "ошибк", "устранить", "пуск", "мна",
            "холостом", "маскиров", "защит", "контроллер", "авр", "рза", "ток", "напряж"
        ).any { text.contains(it) }
        if (isMentalAutomationOrElectrical) {
            natures.add(TaskWorkNature.MENTAL_AUTOMATION_ELECTRICAL)
        }

        val isDocumentation = listOf(
            "журнал", "распечатать", "план", "таблиц", "переч", "письм", "совещани", "планерк",
            "планёрк", "акт", "поверк", "отчет", "отчёт", "паспорт", "наряд", "сводн", "график",
            "документ", "ведомост", "протокол", "согласова"
        ).any { text.contains(it) }
        if (isDocumentation) {
            natures.add(TaskWorkNature.DOCUMENTATION_AND_SCHEMES)
        }

        val isSafety = listOf(
            "защит", "пожар", "тб", "пуэ", "безопас", "исправн", "провер", "блокиров", "допуск"
        ).any { text.contains(it) }
        if (isSafety) {
            natures.add(TaskWorkNature.SAFETY_AND_IRONY)
        }

        natures.add(TaskWorkNature.SERVICE_SPECIALIZATION)
        if (natures.size == 1) {
            // Если по тексту не сработал узкий фильтр, для УЭСАиТМ по умолчанию распределяем в АСУТП/Электронику
            natures.add(TaskWorkNature.MENTAL_AUTOMATION_ELECTRICAL)
        }
        return natures.toList()
    }

    /**
     * Подбирает конкретные навыки дерева для автоматической прокачки от выполнения (или провала) задачи.
     */
    fun classifyTaskAutoSkillIds(
        task: TaskDocument,
        employee: CorporateEmployee,
        profile: EmployeeRpgProfile,
        isPoorExecution: Boolean = false,
        currentLevel: Int = 1
    ): List<String> {
        val currentSkillMap = profile.skills.associate { it.skillId to it.level }
        val resultIds = mutableListOf<String>()

        if (isPoorExecution) {
            // За плохое выполнение (возврат, просрочка, перенос) автоматически качаются ироничные навыки!
            resultIds.add("sk_irony_excuse")
            if (task.carryoverCount > 0L || task.taskStatus == TaskStatus.OVERDUE) {
                resultIds.add("sk_irony_blame")
            }
            if (currentLevel <= 4) {
                resultIds.add("sk_phys_novice_grind")
            }
            return resultIds.distinct()
        }

        val natures = classifyTaskWorkNatures(task)
        val service = resolveEmployeeServiceSpecialization(employee, task)

        if (TaskWorkNature.PHYSICAL_LABOR in natures) {
            if (currentLevel <= 3 && (currentSkillMap["sk_phys_novice_grind"] ?: 0) < 2) {
                resultIds.add("sk_phys_novice_grind")
            }
            val montageLvl = currentSkillMap["sk_phys_montage"] ?: 0
            if (montageLvl < 1) {
                resultIds.add("sk_phys_montage")
            } else {
                resultIds.add(if (montageLvl <= (currentSkillMap["sk_phys_cable"] ?: 0)) "sk_phys_montage" else "sk_phys_cable")
            }
        }

        if (TaskWorkNature.MENTAL_AUTOMATION_ELECTRICAL in natures) {
            val plcLvl = currentSkillMap["sk_mind_plc"] ?: 0
            if (plcLvl < 1) {
                resultIds.add("sk_mind_plc")
            } else {
                resultIds.add(if (plcLvl <= (currentSkillMap["sk_mind_logic"] ?: 0)) "sk_mind_plc" else "sk_mind_logic")
            }
        }

        if (TaskWorkNature.DOCUMENTATION_AND_SCHEMES in natures) {
            val docLvl = currentSkillMap["sk_doc_bureau"] ?: 0
            if (docLvl < 1) {
                resultIds.add("sk_doc_bureau")
            } else {
                resultIds.add(if (docLvl <= (currentSkillMap["sk_doc_act"] ?: 0)) "sk_doc_bureau" else "sk_doc_act")
            }
        }

        if (TaskWorkNature.SAFETY_AND_IRONY in natures) {
            val pueLvl = currentSkillMap["sk_safe_pue"] ?: 0
            if (pueLvl < 1) {
                resultIds.add("sk_safe_pue")
            } else {
                resultIds.add(if (pueLvl <= (currentSkillMap["sk_safe_humor"] ?: 0)) "sk_safe_pue" else "sk_safe_humor")
            }
        }

        // Автоматическая прокачка профильного навыка службы (УЭСАиТМ / ОГЭ / ОГМ / ОЭН)
        val specSkillId = when (service) {
            ServiceSpecialization.ASUTP_UESAITM -> "sk_spec_asutp"
            ServiceSpecialization.OGE -> "sk_spec_oge"
            ServiceSpecialization.OGM -> "sk_spec_ogm"
            ServiceSpecialization.OEN -> "sk_spec_oen"
        }
        resultIds.add(specSkillId)

        if (employee.role.hierarchyWeight >= CorporateRole.ITR.hierarchyWeight) {
            val revLvl = currentSkillMap["sk_lead_review"] ?: 0
            resultIds.add(if (revLvl < 1) "sk_lead_review" else "sk_lead_mentor")
        }

        return resultIds.distinct()
    }

    private fun autoAdvanceProfileSkills(
        profile: EmployeeRpgProfile,
        employee: CorporateEmployee,
        skillIdsToAdvance: List<String>,
        maxAutoGainCount: Int = 2
    ): Pair<EmployeeRpgProfile, List<String>> {
        val skillMap = profile.skills.associate { it.skillId to it.level }.toMutableMap()
        val advancedTitles = mutableListOf<String>()
        val service = resolveEmployeeServiceSpecialization(employee)

        for (skillId in skillIdsToAdvance) {
            if (advancedTitles.size >= maxAutoGainCount) break
            val def = skillCatalog.firstOrNull { it.id == skillId } ?: continue
            if (employee.role.hierarchyWeight < def.minRoleWeight) continue
            if (def.prerequisiteSkillId != null && (skillMap[def.prerequisiteSkillId] ?: 0) < 1) continue
            val curLvl = skillMap[skillId] ?: 0
            if (curLvl < def.maxLevel) {
                val nextLvl = curLvl + 1
                skillMap[skillId] = nextLvl
                advancedTitles.add("${def.titleForService(service)} (ур. $nextLvl)")
            }
        }

        if (advancedTitles.isEmpty()) return profile to emptyList()
        val updatedSkills = skillMap.entries.map { (k, v) -> UserSkill(skillId = k, level = v) }
        return profile.copy(skills = updatedSkills) to advancedTitles
    }

    fun skillMultiplierForTask(
        profile: EmployeeRpgProfile,
        priority: TaskPriority,
        hasPhoto: Boolean,
        firstTry: Boolean,
        isMultiAssignee: Boolean
    ): Double {
        var bonusPct = 0
        profile.skills.forEach { us ->
            if (us.level <= 0) return@forEach
            val def = skillCatalog.firstOrNull { it.id == us.skillId } ?: return@forEach
            val applies = when (def.id) {
                "sk_phys_montage", "sk_phys_cable", "sk_phys_novice_grind",
                "sk_mind_plc", "sk_mind_logic" -> true
                "sk_doc_bureau", "sk_doc_act" -> firstTry
                "sk_safe_pue", "sk_safe_humor", "sk_irony_excuse", "sk_irony_blame" -> true
                "sk_spec_asutp", "sk_spec_oge", "sk_spec_ogm", "sk_spec_oen",
                "sk_lead_review", "sk_lead_mentor" -> true
                else -> false
            }
            if (applies) {
                bonusPct += def.xpBonusPercentPerLevel * us.level
            }
        }
        return 1.0 + (bonusPct.coerceAtMost(40) / 100.0)
    }

    /**
     * Расчёт ожидаемого XP по формуле раздела 13.3:
     * XP_task = max(0, round(base(p) * (1 + bonuses - penalties) * streakMult * skillMult * prestigeMult))
     */
    fun calculateTaskXpBreakdown(
        priority: TaskPriority,
        config: GamificationConfig,
        profile: EmployeeRpgProfile,
        isOnTime: Boolean = true,
        isEarly: Boolean = false,
        hasCleanPhoto: Boolean = false,
        isOverdue: Boolean = false,
        wasRejectedBefore: Boolean = false,
        isMultiAssignee: Boolean = false,
        includeApprovalBonus: Boolean = true,
        siteTotemActive: Boolean = false
    ): Pair<Int, String> {
        val rule = config.ruleFor(priority)
        val rawBase = rule.baseXp + if (includeApprovalBonus) rule.approvalBonusXp else 0

        var bonusRate = 0.0
        val tags = mutableListOf<String>()
        tags.add("База(${priority.titleRu})=$rawBase")

        if (!isOverdue && isEarly) {
            bonusRate += config.earlyBonusRate
            tags.add("Раньше срока +${(config.earlyBonusRate * 100).roundToInt()}%")
        } else if (!isOverdue && isOnTime) {
            bonusRate += config.onTimeBonusRate
            tags.add("В срок +${(config.onTimeBonusRate * 100).roundToInt()}%")
        }
        if (hasCleanPhoto) {
            bonusRate += config.cleanPhotoBonusRate
            tags.add("Фото +${(config.cleanPhotoBonusRate * 100).roundToInt()}%")
        }

        var penaltyRate = 0.0
        if (isOverdue) {
            penaltyRate += config.overduePenaltyRate
            tags.add("Просрочка -${(config.overduePenaltyRate * 100).roundToInt()}%")
        }
        if (wasRejectedBefore) {
            penaltyRate += config.rejectedPenaltyRate
            tags.add("Возврат -${(config.rejectedPenaltyRate * 100).roundToInt()}%")
        }

        val modifierFactor = (1.0 + bonusRate - penaltyRate).coerceAtLeast(0.0)
        val streakMult = streakMultiplierFor(profile.streak.currentDays, config)
        if (streakMult > 1.0) tags.add("Серия ×$streakMult")

        val skillMult = skillMultiplierForTask(
            profile = profile,
            priority = priority,
            hasPhoto = hasCleanPhoto,
            firstTry = !wasRejectedBefore,
            isMultiAssignee = isMultiAssignee
        )
        if (skillMult > 1.0) tags.add("Навыки ×${String.format(java.util.Locale.US, "%.2f", skillMult)}")

        val prestigeMult = 1.0 + profile.prestige.permanentXpMultiplierBonus
        if (prestigeMult > 1.0) tags.add("Престиж ×${String.format(java.util.Locale.US, "%.2f", prestigeMult)}")

        val boosterMult = if (profile.inventory.xpBoosterCharges > 0) {
            tags.add("Энерго-бустер ×1.5")
            1.5
        } else {
            1.0
        }

        val totemMult = if (siteTotemActive) {
            tags.add("Тотем участка +15%")
            1.15
        } else {
            1.0
        }

        val totalXp = (rawBase * modifierFactor * streakMult * skillMult * prestigeMult * boosterMult * totemMult)
            .roundToInt()
            .coerceAtLeast(0)
        return totalXp to tags.joinToString(" • ")
    }

    fun estimateExpectedTaskXp(
        task: TaskDocument,
        state: RpgWorkspaceState,
        employeeId: String,
        currentEpochDay: Long
    ): Int {
        val profile = state.profileForId(employeeId)
        val effectivePriority = task.lockedPriorityAtCompletion ?: task.taskPriority
        val isOverdue = task.taskStatus == TaskStatus.OVERDUE || currentEpochDay > task.dueDateEpochDay || task.carryoverCount > 0L
        val isEarly = currentEpochDay < task.dueDateEpochDay && task.carryoverCount == 0L
        val hasPhoto = task.photoItems.isNotEmpty() || task.requiresPhotoReport
        return calculateTaskXpBreakdown(
            priority = effectivePriority,
            config = state.config,
            profile = profile,
            isOnTime = !isOverdue,
            isEarly = isEarly,
            hasCleanPhoto = hasPhoto,
            isOverdue = isOverdue,
            wasRejectedBefore = !task.rejectionReason.isNullOrBlank(),
            isMultiAssignee = task.allAssigneeIds.size > 1,
            includeApprovalBonus = true,
            siteTotemActive = state.isSiteTotemActive
        ).first
    }

    fun ensureProfile(state: RpgWorkspaceState, employeeId: String, email: String = ""): RpgWorkspaceState {
        if (employeeId.isBlank()) return state
        val existing = state.profileForId(employeeId, email).copy(employeeId = employeeId)
        if (state.profiles[employeeId] == existing) return state
        return state.copy(
            profiles = state.profiles + (employeeId to existing)
        )
    }

    const val SITE_PERSONNEL_STATS_UNLOCK_LEVEL = 3

    fun isSameSitePersonnel(viewer: CorporateEmployee, target: CorporateEmployee): Boolean {
        if (viewer.id == target.id) return true
        val vRawSite = viewer.siteName.trim()
        val tRawSite = target.siteName.trim()
        if (vRawSite.isNotBlank() && tRawSite.isNotBlank()) {
            if (vRawSite.equals(tRawSite, ignoreCase = true)) return true
            val vClean = com.example.data.seed.CorporateSeedData.sanitizeSiteOrLocation(
                raw = vRawSite,
                fallbackSubdivision = com.example.data.seed.CorporateSeedData.sanitizeSubdivisionName(viewer.groupName)
            )
            val tClean = com.example.data.seed.CorporateSeedData.sanitizeSiteOrLocation(
                raw = tRawSite,
                fallbackSubdivision = com.example.data.seed.CorporateSeedData.sanitizeSubdivisionName(target.groupName)
            )
            return vClean.equals(tClean, ignoreCase = true)
        }
        if (viewer.siteId.isNotBlank() && target.siteId.isNotBlank() &&
            viewer.siteId.equals(target.siteId, ignoreCase = true)
        ) {
            return true
        }
        if (viewer.groupName.isNotBlank() && target.groupName.isNotBlank() &&
            viewer.groupName.trim().equals(target.groupName.trim(), ignoreCase = true)
        ) {
            return true
        }
        return true
    }

    /**
     * Для рабочих (WORKER) и ИТР (ITR) после достижения 3-го уровня открывается функционал
     * просмотра краткой статистики персонала со своего участка. Руководителю и Администратору доступно всегда.
     */
    fun hasUnlockedSitePersonnelBriefStats(
        viewer: CorporateEmployee,
        state: RpgWorkspaceState
    ): Boolean {
        if (viewer.role.isAdminOrHead) return true
        val viewerProfile = state.profileForEmployee(viewer)
        val viewerLevel = resolveUserLevel(viewerProfile.totalXp, state.config).level
        return viewerLevel >= SITE_PERSONNEL_STATS_UNLOCK_LEVEL
    }

    /**
     * Возвращает список персонала своего участка, чью краткую статистику может просматривать сотрудник.
     * Для рабочих и ИТР до 3-го уровня возвращает только самого сотрудника;
     * начиная с 3-го уровня — весь персонал со своего участка.
     */
    fun resolveSitePersonnelForBriefStats(
        viewer: CorporateEmployee,
        availableEmployees: List<CorporateEmployee>,
        state: RpgWorkspaceState
    ): List<CorporateEmployee> {
        val allUnique = (listOf(viewer) + availableEmployees).distinctBy { it.id }
        if (viewer.role.isAdminOrHead) {
            return allUnique
        }
        if (!hasUnlockedSitePersonnelBriefStats(viewer, state)) {
            return listOf(viewer)
        }
        return allUnique.filter { target ->
            isSameSitePersonnel(viewer, target)
        }
    }

    fun canViewProgression(
        viewer: CorporateEmployee,
        target: CorporateEmployee,
        state: RpgWorkspaceState? = null
    ): Boolean {
        if (viewer.id == target.id) return true
        if (viewer.role.isAdminOrHead) return true
        if (state != null) {
            return hasUnlockedSitePersonnelBriefStats(viewer, state) && isSameSitePersonnel(viewer, target)
        }
        if (viewer.role == CorporateRole.ITR) {
            return target.role == CorporateRole.WORKER &&
                (target.groupId == viewer.groupId ||
                    target.groupName.equals(viewer.groupName, ignoreCase = true) ||
                    isSameSitePersonnel(viewer, target))
        }
        return false
    }

    fun canAdjustProgression(actor: CorporateEmployee): Boolean = actor.role.isAdminOrHead

    /**
     * Вычисляет шанс выпадения валюты (💎 Энерго-кристаллов) в зависимости от сложности (приоритета) задачи
     * и разыгрывает награду.
     * Возвращает пару: (выпавшее количество кристаллов, итоговый шанс в %).
     */
    fun rollTaskCoinDrop(
        priority: TaskPriority,
        config: GamificationConfig,
        isOnTime: Boolean = true,
        isEarly: Boolean = false,
        hasCleanPhoto: Boolean = false,
        firstTry: Boolean = true,
        deterministicRollPercent: Int? = null,
        taskSeed: String = ""
    ): Pair<Int, Int> {
        val rule = config.ruleFor(priority)
        var chance = rule.coinDropChancePercent
        if (isEarly) {
            chance += 10
        } else if (isOnTime) {
            chance += 5
        }
        if (hasCleanPhoto && firstTry) {
            chance += 8
        }
        val effectiveChance = chance.coerceIn(10, 100)
        val roll = deterministicRollPercent ?: if (taskSeed.isNotBlank()) {
            ((taskSeed.hashCode() and 0x7FFFFFFF) % 100) + 1
        } else {
            (1..100).random()
        }
        if (roll > effectiveChance) {
            return 0 to effectiveChance
        }
        val minC = rule.minCoinsReward.coerceAtLeast(5)
        val maxC = rule.maxCoinsReward.coerceAtLeast(minC)
        val amount = if (taskSeed.isNotBlank() && deterministicRollPercent == null) {
            val span = (maxC - minC + 1).coerceAtLeast(1)
            minC + (((taskSeed.reversed().hashCode() and 0x7FFFFFFF) % span))
        } else if (deterministicRollPercent != null) {
            (minC + maxC) / 2
        } else {
            (minC..maxC).random()
        }
        return amount to effectiveChance
    }

    /**
     * Начисление XP и шанс получения валюты (💎 кристаллов) за завершение/подтверждение задачи
     * с защитой идемпотентности (taskId + type) и фиксацией приоритета на момент выполнения.
     */
    fun recordTaskCompletionOrApproval(
        state: RpgWorkspaceState,
        task: TaskDocument,
        assignees: List<CorporateEmployee>,
        supervisor: CorporateEmployee?,
        currentEpochDay: Long,
        isApprovalStep: Boolean
    ): RpgOperationResult {
        var working = state
        val effectivePriority = task.lockedPriorityAtCompletion ?: task.taskPriority
        val txType = if (isApprovalStep) XpTransactionType.SUPERVISOR_APPROVAL else XpTransactionType.TASK_COMPLETION
        val nowMillis = System.currentTimeMillis()
        val isOverdue = task.carryoverCount > 0L || currentEpochDay > task.dueDateEpochDay
        val isEarly = !isOverdue && currentEpochDay < task.dueDateEpochDay
        val hasPhoto = task.photoItems.isNotEmpty()
        val wasRejected = !task.rejectionReason.isNullOrBlank()
        val firstTry = !wasRejected && task.carryoverCount == 0L
        val isMulti = assignees.size > 1

        val allUnlocked = mutableListOf<String>()
        val allQuests = mutableListOf<String>()
        var latestLevelUp: Int? = null
        var totalCoinsDropped = 0
        val notes = mutableListOf<String>()

        assignees.forEach { emp ->
            working = ensureProfile(working, emp.id)
            val idempKey = "${task.id}_${txType.code}_${emp.id}"
            val alreadyProcessed = working.transactions.any {
                it.idempotencyKey == idempKey && !it.isRolledBack
            }
            if (!alreadyProcessed) {
                val profile = working.profiles.getValue(emp.id)
                val oldLevel = resolveUserLevel(profile.totalXp, working.config).level

                val hadBooster = profile.inventory.xpBoosterCharges > 0
                val (xpEarned, multSummary) = calculateTaskXpBreakdown(
                    priority = effectivePriority,
                    config = working.config,
                    profile = profile,
                    isOnTime = !isOverdue,
                    isEarly = isEarly,
                    hasCleanPhoto = hasPhoto,
                    isOverdue = isOverdue,
                    wasRejectedBefore = wasRejected,
                    isMultiAssignee = isMulti,
                    includeApprovalBonus = isApprovalStep || !task.requiresApproval,
                    siteTotemActive = working.isSiteTotemActive
                )

                val (coinsEarned, dropChancePct) = rollTaskCoinDrop(
                    priority = effectivePriority,
                    config = working.config,
                    isOnTime = !isOverdue,
                    isEarly = isEarly,
                    hasCleanPhoto = hasPhoto,
                    firstTry = firstTry,
                    taskSeed = "${task.id}_${emp.id}_${txType.code}_$nowMillis"
                )
                totalCoinsDropped += coinsEarned

                val repDelta = when {
                    wasRejected -> 1
                    isOverdue -> 0
                    firstTry && (effectivePriority == TaskPriority.CRITICAL || effectivePriority == TaskPriority.EMERGENCY) -> 3
                    firstTry -> 2
                    else -> 1
                }

                val updatedStreak = advanceStreak(profile.streak, currentEpochDay)
                val autoSkillTargets = classifyTaskAutoSkillIds(
                    task = task,
                    employee = emp,
                    profile = profile,
                    isPoorExecution = isOverdue || wasRejected,
                    currentLevel = oldLevel
                )
                val (profileWithAutoSkills, autoAdvancedLabels) = autoAdvanceProfileSkills(
                    profile = profile,
                    employee = emp,
                    skillIdsToAdvance = autoSkillTargets,
                    maxAutoGainCount = 2
                )
                val workNaturesSummary = classifyTaskWorkNatures(task)
                    .filter { it != TaskWorkNature.SERVICE_SPECIALIZATION }
                    .joinToString(", ") { it.titleRu.substringBefore(":") }
                val autoSkillNote = if (autoAdvancedLabels.isNotEmpty()) {
                    " • Авто-прокачка (${workNaturesSummary.ifBlank { "АСУТП" }}): ${autoAdvancedLabels.joinToString(", ")}"
                } else {
                    " • Профиль задачи: ${workNaturesSummary.ifBlank { "АСУТП" }}"
                }
                val coinSummaryNote = if (coinsEarned > 0) {
                    " • Дроп валюты: +$coinsEarned 💎 (шанс $dropChancePct%)"
                } else {
                    ""
                }

                val tx = XpTransaction(
                    id = "xp_${nowMillis}_${emp.id.take(6)}_${(100..999).random()}",
                    employeeId = emp.id,
                    employeeName = emp.shortName,
                    taskId = task.id,
                    taskTitle = task.title,
                    type = txType,
                    xpDelta = xpEarned,
                    reputationDelta = repDelta,
                    coinsDelta = coinsEarned,
                    priorityAtCompletion = effectivePriority,
                    appliedMultipliersSummary = "$multSummary$autoSkillNote$coinSummaryNote",
                    reason = "${txType.titleRu}: ${task.title}",
                    actorId = supervisor?.id ?: emp.id,
                    actorName = supervisor?.shortName ?: emp.shortName,
                    idempotencyKey = idempKey,
                    createdAtMillis = nowMillis
                )

                working = working.copy(profiles = working.profiles + (emp.id to profileWithAutoSkills))
                working = applyTransactionToProfile(working, emp.id, tx)
                val postTxProf = working.profiles.getValue(emp.id)
                val nextInv = if (hadBooster) {
                    postTxProf.inventory.copy(
                        xpBoosterCharges = (postTxProf.inventory.xpBoosterCharges - 1).coerceAtLeast(0)
                    )
                } else {
                    postTxProf.inventory
                }
                val afterTxProfile = postTxProf.copy(
                    streak = updatedStreak,
                    inventory = nextInv
                )
                working = working.copy(profiles = working.profiles + (emp.id to afterTxProfile))

                // Update Quests (anti-fraud: track countedTaskIds per periodKey)
                val questResult = updateQuestsForTaskApproval(
                    state = working,
                    employee = emp,
                    task = task,
                    priority = effectivePriority,
                    hasPhoto = hasPhoto,
                    firstTry = firstTry,
                    currentEpochDay = currentEpochDay,
                    isSupervisorAction = false
                )
                working = questResult.first
                allQuests.addAll(questResult.second)

                // Check Achievements
                val achResult = evaluateAchievements(
                    state = working,
                    employee = emp,
                    priority = effectivePriority,
                    hasPhoto = hasPhoto,
                    firstTry = firstTry
                )
                working = achResult.first
                allUnlocked.addAll(achResult.second)

                val finalProfile = working.profiles.getValue(emp.id)
                val newLevel = resolveUserLevel(finalProfile.totalXp, working.config).level
                if (newLevel > oldLevel) {
                    val gainedSp = newLevel - oldLevel
                    val leveledProfile = finalProfile.copy(
                        skillPointsAvailable = finalProfile.skillPointsAvailable + gainedSp
                    )
                    working = working.copy(profiles = working.profiles + (emp.id to leveledProfile))
                    latestLevelUp = newLevel
                }
                val skillBannerPart = if (autoAdvancedLabels.isNotEmpty()) " [Навык: ${autoAdvancedLabels.first()}]" else ""
                val coinBannerPart = if (coinsEarned > 0) " • +$coinsEarned 💎" else ""
                notes.add("${emp.shortName}: +$xpEarned XP$coinBannerPart$skillBannerPart")
            }
        }

        // Supervisor review XP & quest when supervisor approves someone else's task
        if (isApprovalStep && supervisor != null && assignees.none { it.id == supervisor.id }) {
            working = ensureProfile(working, supervisor.id)
            val supIdempKey = "${task.id}_REVIEWER_APPROVAL_${supervisor.id}"
            if (working.transactions.none { it.idempotencyKey == supIdempKey && !it.isRolledBack }) {
                val supProfile = working.profiles.getValue(supervisor.id)
                val oldSupLevel = resolveUserLevel(supProfile.totalXp, working.config).level
                val reviewXp = (5 + effectivePriority.weight * 2 +
                    (supProfile.skills.firstOrNull { it.skillId == "sk_lead_review" }?.level ?: 0) * 2)
                val (supCoins, _) = rollTaskCoinDrop(
                    priority = effectivePriority,
                    config = working.config,
                    isOnTime = !isOverdue,
                    isEarly = isEarly,
                    hasCleanPhoto = hasPhoto,
                    firstTry = firstTry,
                    taskSeed = "${task.id}_sup_${supervisor.id}_$nowMillis"
                )
                val scaledSupCoins = (supCoins / 2).coerceAtLeast(if (supCoins > 0) 10 else 0)
                totalCoinsDropped += scaledSupCoins
                val supTx = XpTransaction(
                    id = "xp_${nowMillis}_sup_${(100..999).random()}",
                    employeeId = supervisor.id,
                    employeeName = supervisor.shortName,
                    taskId = task.id,
                    taskTitle = task.title,
                    type = XpTransactionType.SUPERVISOR_APPROVAL,
                    xpDelta = reviewXp,
                    reputationDelta = 1,
                    coinsDelta = scaledSupCoins,
                    priorityAtCompletion = effectivePriority,
                    appliedMultipliersSummary = "Приёмка работы ($effectivePriority)" +
                        if (scaledSupCoins > 0) " • +$scaledSupCoins 💎" else "",
                    reason = "Контроль и подтверждение: ${task.title}",
                    actorId = supervisor.id,
                    actorName = supervisor.shortName,
                    idempotencyKey = supIdempKey,
                    createdAtMillis = nowMillis
                )
                working = applyTransactionToProfile(working, supervisor.id, supTx)
                val supQuestRes = updateQuestsForTaskApproval(
                    state = working,
                    employee = supervisor,
                    task = task,
                    priority = effectivePriority,
                    hasPhoto = hasPhoto,
                    firstTry = firstTry,
                    currentEpochDay = currentEpochDay,
                    isSupervisorAction = true
                )
                working = supQuestRes.first
                allQuests.addAll(supQuestRes.second)

                val supAfter = working.profiles.getValue(supervisor.id)
                val newSupLevel = resolveUserLevel(supAfter.totalXp, working.config).level
                if (newSupLevel > oldSupLevel) {
                    working = working.copy(
                        profiles = working.profiles + (supervisor.id to supAfter.copy(
                            skillPointsAvailable = supAfter.skillPointsAvailable + (newSupLevel - oldSupLevel)
                        ))
                    )
                }
            }
        }

        return RpgOperationResult(
            state = working,
            bannerNote = if (notes.isNotEmpty()) notes.joinToString(", ") else "",
            unlockedAchievementIds = allUnlocked.distinct(),
            completedQuestIds = allQuests.distinct(),
            leveledUpTo = latestLevelUp,
            coinsEarnedTotal = totalCoinsDropped
        )
    }

    /**
     * Отклонение отчёта: откатываем незафиксированные награды за задачу (если были выданы) + штраф репутации и небольшой штраф XP.
     */
    fun recordTaskRejection(
        state: RpgWorkspaceState,
        task: TaskDocument,
        assignees: List<CorporateEmployee>,
        supervisor: CorporateEmployee,
        reason: String
    ): RpgOperationResult {
        var working = rollbackTaskRewardsInternal(
            state = state,
            taskId = task.id,
            rollbackType = XpTransactionType.ROLLBACK_REJECTION,
            actor = supervisor,
            reason = "Возврат на доработку: $reason"
        )
        val nowMillis = System.currentTimeMillis()
        assignees.forEach { emp ->
            working = ensureProfile(working, emp.id)
            val idempKey = "${task.id}_REJECT_PENALTY_${emp.id}_${task.revisionTimestamp}"
            if (working.transactions.none { it.idempotencyKey == idempKey }) {
                val curProfile = working.profiles.getValue(emp.id)
                val curLevel = resolveUserLevel(curProfile.totalXp, working.config).level
                val (profileWithIrony, ironyUpgraded) = autoAdvanceProfileSkills(
                    profile = curProfile,
                    employee = emp,
                    skillIdsToAdvance = listOf("sk_irony_excuse", if (curLevel <= 3) "sk_phys_novice_grind" else "sk_irony_blame"),
                    maxAutoGainCount = 1
                )
                working = working.copy(profiles = working.profiles + (emp.id to profileWithIrony))
                val ironyNote = if (ironyUpgraded.isNotEmpty()) " • Ироничный навык: ${ironyUpgraded.first()}" else ""
                val base = working.config.ruleFor(task.taskPriority).baseXp
                val xpPenalty = -(base * working.config.rejectedPenaltyRate).roundToInt().coerceAtLeast(2)
                val tx = XpTransaction(
                    id = "xp_${nowMillis}_rej_${(100..999).random()}",
                    employeeId = emp.id,
                    employeeName = emp.shortName,
                    taskId = task.id,
                    taskTitle = task.title,
                    type = XpTransactionType.REJECTION_PENALTY,
                    xpDelta = xpPenalty,
                    reputationDelta = -4,
                    priorityAtCompletion = task.taskPriority,
                    appliedMultipliersSummary = "Штраф за возврат$ironyNote",
                    reason = "Отклонено: $reason",
                    actorId = supervisor.id,
                    actorName = supervisor.shortName,
                    idempotencyKey = idempKey,
                    createdAtMillis = nowMillis
                )
                working = applyTransactionToProfile(working, emp.id, tx)
            }
        }
        return RpgOperationResult(state = working, bannerNote = "Репутация скорректирована (-4), прокачан ироничный навык за возврат")
    }

    /**
     * Полный откат начисленного XP и квестовых зачётов при отмене или удалении задачи (анти-абуз).
     */
    fun rollbackTaskOnCancellationOrDelete(
        state: RpgWorkspaceState,
        task: TaskDocument,
        actor: CorporateEmployee,
        reason: String
    ): RpgOperationResult {
        val next = rollbackTaskRewardsInternal(
            state = state,
            taskId = task.id,
            rollbackType = XpTransactionType.ROLLBACK_CANCELLATION,
            actor = actor,
            reason = reason
        )
        return RpgOperationResult(state = next, bannerNote = "Транзакции XP по задаче откачены")
    }

    private fun rollbackTaskRewardsInternal(
        state: RpgWorkspaceState,
        taskId: String,
        rollbackType: XpTransactionType,
        actor: CorporateEmployee,
        reason: String
    ): RpgWorkspaceState {
        var working = state
        val nowMillis = System.currentTimeMillis()
        val eligibleToRollback = working.transactions.filter {
            it.taskId == taskId &&
                !it.isRolledBack &&
                (it.type == XpTransactionType.TASK_COMPLETION || it.type == XpTransactionType.SUPERVISOR_APPROVAL)
        }
        eligibleToRollback.forEach { origTx ->
            val markedList = working.transactions.map {
                if (it.id == origTx.id) it.copy(isRolledBack = true) else it
            }
            working = working.copy(transactions = markedList)
            val rollbackTx = XpTransaction(
                id = "xp_${nowMillis}_rb_${(100..999).random()}",
                employeeId = origTx.employeeId,
                employeeName = origTx.employeeName,
                taskId = taskId,
                taskTitle = origTx.taskTitle,
                type = rollbackType,
                xpDelta = -origTx.xpDelta,
                reputationDelta = -origTx.reputationDelta,
                coinsDelta = -origTx.coinsDelta,
                priorityAtCompletion = origTx.priorityAtCompletion,
                appliedMultipliersSummary = "Откат #${origTx.id.takeLast(6)}",
                reason = reason,
                actorId = actor.id,
                actorName = actor.shortName,
                idempotencyKey = "${origTx.id}_ROLLED_BACK",
                createdAtMillis = nowMillis
            )
            working = applyTransactionToProfile(working, origTx.employeeId, rollbackTx)
        }

        // Anti-fraud: remove taskId from unrewarded or tracked quest progress
        val updatedProfiles = working.profiles.mapValues { (_, profile) ->
            val cleanedQuests = profile.questProgress.map { qp ->
                if (taskId in qp.countedTaskIds && !qp.rewarded) {
                    val remaining = qp.countedTaskIds.filterNot { it == taskId }
                    qp.copy(
                        countedTaskIds = remaining,
                        currentCount = remaining.size
                    )
                } else {
                    qp
                }
            }
            profile.copy(questProgress = cleanedQuests)
        }
        return working.copy(profiles = updatedProfiles)
    }

    fun processCarryoverPenalties(
        state: RpgWorkspaceState,
        movedTasks: List<TaskDocument>,
        employees: List<CorporateEmployee>,
        currentEpochDay: Long
    ): RpgWorkspaceState {
        var working = state
        val affectedEmpIds = mutableSetOf<String>()
        movedTasks.forEach { t ->
            t.allAssigneeIds.forEach { if (it.isNotBlank()) affectedEmpIds.add(it) }
        }
        val nowMillis = System.currentTimeMillis()
        affectedEmpIds.forEach { empId ->
            val emp = employees.firstOrNull { it.id == empId }
            working = ensureProfile(working, empId)
            val idempKey = "CARRYOVER_RISK_${empId}_$currentEpochDay"
            if (working.transactions.none { it.idempotencyKey == idempKey }) {
                val prof = working.profiles.getValue(empId)
                val fallbackEmp = emp ?: CorporateEmployee(
                    id = empId,
                    fullName = empId,
                    shortName = empId,
                    position = "Инженер по КИПиА",
                    role = CorporateRole.WORKER,
                    groupId = "grp_1",
                    groupName = "ЛПДС \"Быково\"",
                    siteId = "site_1",
                    siteName = "УЭСАиТМ",
                    supervisorId = null,
                    phone = "",
                    email = ""
                )
                val (profWithBlameSkill, blameUpgraded) = autoAdvanceProfileSkills(
                    profile = prof,
                    employee = fallbackEmp,
                    skillIdsToAdvance = listOf("sk_irony_blame", "sk_irony_excuse"),
                    maxAutoGainCount = 1
                )
                working = working.copy(profiles = working.profiles + (empId to profWithBlameSkill))
                val ironySummary = if (blameUpgraded.isNotEmpty()) " • Ирония: ${blameUpgraded.first()}" else ""
                val riskedStreak = if (profWithBlameSkill.streak.currentDays > 0) profWithBlameSkill.streak.copy(isAtRisk = true) else profWithBlameSkill.streak
                val tx = XpTransaction(
                    id = "xp_${nowMillis}_ovd_${(100..999).random()}",
                    employeeId = empId,
                    employeeName = emp?.shortName ?: empId,
                    type = XpTransactionType.OVERDUE_PENALTY,
                    xpDelta = 0,
                    reputationDelta = -2,
                    appliedMultipliersSummary = "Перенос невыполненных задач$ironySummary",
                    reason = "Автоперенос незакрытых задач на следующий день",
                    idempotencyKey = idempKey,
                    createdAtMillis = nowMillis
                )
                working = applyTransactionToProfile(working, empId, tx)
                val afterProf = working.profiles.getValue(empId).copy(streak = riskedStreak)
                working = working.copy(profiles = working.profiles + (empId to afterProf))
            }
        }
        return working
    }

    fun upgradeSkill(
        state: RpgWorkspaceState,
        employee: CorporateEmployee,
        skillId: String
    ): Result<RpgWorkspaceState> {
        val def = skillCatalog.firstOrNull { it.id == skillId }
            ?: return Result.failure(IllegalArgumentException("Навык не найден"))
        if (employee.role.hierarchyWeight < def.minRoleWeight) {
            return Result.failure(IllegalStateException("Навык доступен с роли ИТР и выше"))
        }
        var working = ensureProfile(state, employee.id)
        val profile = working.profiles.getValue(employee.id)
        if (profile.skillPointsAvailable <= 0) {
            return Result.failure(IllegalStateException("Недостаточно очков навыков (SP)"))
        }
        if (def.prerequisiteSkillId != null) {
            val prereqLevel = profile.skills.firstOrNull { it.skillId == def.prerequisiteSkillId }?.level ?: 0
            if (prereqLevel < 1) {
                val prereqName = skillCatalog.firstOrNull { it.id == def.prerequisiteSkillId }?.titleRu ?: def.prerequisiteSkillId
                return Result.failure(IllegalStateException("Сначала изучите базовый навык: «$prereqName»"))
            }
        }
        val currentLevel = profile.skills.firstOrNull { it.skillId == skillId }?.level ?: 0
        if (currentLevel >= def.maxLevel) {
            return Result.failure(IllegalStateException("Навык уже развит до максимального уровня (${def.maxLevel})"))
        }
        val updatedSkills = profile.skills.filterNot { it.skillId == skillId } + UserSkill(skillId, currentLevel + 1)
        val updatedProfile = profile.copy(
            skillPointsAvailable = profile.skillPointsAvailable - 1,
            skillPointsSpent = profile.skillPointsSpent + 1,
            skills = updatedSkills
        )
        working = working.copy(profiles = working.profiles + (employee.id to updatedProfile))
        return Result.success(working)
    }

    fun resetSkillsForSeason(
        state: RpgWorkspaceState,
        employee: CorporateEmployee
    ): Result<RpgWorkspaceState> {
        var working = ensureProfile(state, employee.id)
        val profile = working.profiles.getValue(employee.id)
        if (profile.seasonSkillResetDoneForSeasonId == working.currentSeason.id) {
            return Result.failure(IllegalStateException("Сброс навыков уже использован в текущем сезоне"))
        }
        if (profile.skillPointsSpent <= 0) {
            return Result.failure(IllegalStateException("Нет распределённых очков навыков для сброса"))
        }
        val penalty = working.config.seasonalResetSpPenalty.coerceAtLeast(0)
        val refunded = (profile.skillPointsSpent - penalty).coerceAtLeast(0)
        val updatedProfile = profile.copy(
            skillPointsAvailable = profile.skillPointsAvailable + refunded,
            skillPointsSpent = 0,
            skills = emptyList(),
            seasonSkillResetDoneForSeasonId = working.currentSeason.id
        )
        val tx = XpTransaction(
            id = "xp_${System.currentTimeMillis()}_skreset",
            employeeId = employee.id,
            employeeName = employee.shortName,
            type = XpTransactionType.SEASON_RESET,
            xpDelta = 0,
            reason = "Сезонный сброс навыков (штраф: -$penalty SP, возвращено: $refunded SP)",
            actorId = employee.id,
            actorName = employee.shortName
        )
        working = working.copy(
            profiles = working.profiles + (employee.id to updatedProfile),
            transactions = (listOf(tx) + working.transactions).take(400)
        )
        return Result.success(working)
    }

    fun useStreakRecovery(
        state: RpgWorkspaceState,
        employee: CorporateEmployee,
        currentEpochDay: Long
    ): Result<RpgWorkspaceState> {
        var working = ensureProfile(state, employee.id)
        val profile = working.profiles.getValue(employee.id)
        if (profile.inventory.streakRecoveryTokens <= 0) {
            return Result.failure(IllegalStateException("Нет доступных жетонов восстановления серии"))
        }
        if (!profile.streak.isAtRisk && profile.streak.currentDays > 0) {
            return Result.failure(IllegalStateException("Серия не находится под угрозой сброса"))
        }
        val restoredStreak = profile.streak.copy(
            isAtRisk = false,
            lastActivityEpochDay = currentEpochDay,
            recoveryUsedCount = profile.streak.recoveryUsedCount + 1
        )
        val updatedProfile = profile.copy(
            streak = restoredStreak,
            inventory = profile.inventory.copy(streakRecoveryTokens = profile.inventory.streakRecoveryTokens - 1)
        )
        return Result.success(working.copy(profiles = working.profiles + (employee.id to updatedProfile)))
    }

    fun equipInventoryItem(
        state: RpgWorkspaceState,
        employeeId: String,
        itemId: String
    ): RpgWorkspaceState {
        val working = ensureProfile(state, employeeId)
        val profile = working.profiles.getValue(employeeId)
        if (itemId !in profile.inventory.ownedItemIds) return working
        val item = inventoryCatalog.firstOrNull { it.id == itemId } ?: return working
        val nextInv = when (item.category) {
            InventoryItemCategory.BADGE -> profile.inventory.copy(
                equippedBadgeId = if (profile.inventory.equippedBadgeId == itemId) null else itemId
            )
            InventoryItemCategory.AVATAR_FRAME -> profile.inventory.copy(
                equippedFrameId = if (profile.inventory.equippedFrameId == itemId) null else itemId
            )
            InventoryItemCategory.TITLE -> profile.inventory.copy(
                equippedTitleId = if (profile.inventory.equippedTitleId == itemId) null else itemId
            )
            InventoryItemCategory.THEME -> profile.inventory.copy(
                equippedThemeId = if (profile.inventory.equippedThemeId == itemId) null else itemId
            )
        }
        return working.copy(profiles = working.profiles + (employeeId to profile.copy(inventory = nextInv)))
    }

    fun activatePrestige(
        state: RpgWorkspaceState,
        employee: CorporateEmployee
    ): Result<RpgWorkspaceState> {
        var working = ensureProfile(state, employee.id)
        val profile = working.profiles.getValue(employee.id)
        val levelInfo = resolveUserLevel(profile.totalXp, working.config)
        if (!levelInfo.isMaxLevel) {
            return Result.failure(IllegalStateException("Престиж открывается на максимальном ${working.config.maxLevel} уровне"))
        }
        val nextPrestigeLevel = profile.prestige.prestigeLevel + 1
        val nextBonus = nextPrestigeLevel * working.config.prestigePermanentBonusPerLevel
        val emblem = "Престиж $nextPrestigeLevel"
        val updatedInv = profile.inventory.copy(
            ownedItemIds = (profile.inventory.ownedItemIds + "item_badge_prestige").distinct(),
            streakRecoveryTokens = profile.inventory.streakRecoveryTokens + 1
        )
        val resetProfile = profile.copy(
            totalXp = 0,
            skillPointsAvailable = 2,
            skillPointsSpent = 0,
            skills = emptyList(),
            inventory = updatedInv,
            prestige = PrestigeState(
                prestigeLevel = nextPrestigeLevel,
                permanentXpMultiplierBonus = nextBonus,
                emblemTitle = emblem,
                activatedAtMillis = System.currentTimeMillis()
            )
        )
        val tx = XpTransaction(
            id = "xp_${System.currentTimeMillis()}_prestige",
            employeeId = employee.id,
            employeeName = employee.shortName,
            type = XpTransactionType.PRESTIGE_RESET,
            xpDelta = 0,
            reason = "Активирован $emblem (+${(nextBonus * 100).roundToInt()}% постоянного XP)",
            actorId = employee.id,
            actorName = employee.shortName
        )
        working = working.copy(
            profiles = working.profiles + (employee.id to resetProfile),
            transactions = (listOf(tx) + working.transactions).take(400)
        )
        val achRes = evaluateAchievements(working, employee, TaskPriority.MEDIUM, hasPhoto = false, firstTry = true)
        return Result.success(achRes.first)
    }

    fun adjustManually(
        state: RpgWorkspaceState,
        actor: CorporateEmployee,
        target: CorporateEmployee,
        xpDelta: Int,
        reputationDelta: Int,
        reason: String
    ): Result<RpgWorkspaceState> {
        if (!canAdjustProgression(actor)) {
            return Result.failure(IllegalAccessException("Ручная корректировка XP доступна только Руководителю или Администратору"))
        }
        val cleanReason = reason.trim()
        if (cleanReason.isBlank()) {
            return Result.failure(IllegalArgumentException("Укажите обязательную причину корректировки"))
        }
        var working = ensureProfile(state, target.id)
        val profile = working.profiles.getValue(target.id)
        val oldLevel = resolveUserLevel(profile.totalXp, working.config).level
        val tx = XpTransaction(
            id = "xp_${System.currentTimeMillis()}_manual_${(100..999).random()}",
            employeeId = target.id,
            employeeName = target.shortName,
            type = XpTransactionType.MANUAL_ADJUSTMENT,
            xpDelta = xpDelta,
            reputationDelta = reputationDelta,
            appliedMultipliersSummary = "Ручная правка",
            reason = cleanReason,
            actorId = actor.id,
            actorName = actor.shortName,
            createdAtMillis = System.currentTimeMillis()
        )
        working = applyTransactionToProfile(working, target.id, tx)
        val updated = working.profiles.getValue(target.id)
        val newLevel = resolveUserLevel(updated.totalXp, working.config).level
        if (newLevel > oldLevel) {
            working = working.copy(
                profiles = working.profiles + (target.id to updated.copy(
                    skillPointsAvailable = updated.skillPointsAvailable + (newLevel - oldLevel)
                ))
            )
        }
        return Result.success(working)
    }

    val workAvatarCatalog: List<WorkAvatarPreset> = listOf(
        WorkAvatarPreset(
            id = "av_blue_tape",
            titleRu = "Повелитель синей изоленты",
            subtitleRu = "Держит 40 атмосфер и шкаф ШУ на одном витке",
            emojiSymbol = "🌀",
            bgHex = 0xFF1E3A8A,
            accentHex = 0xFF3B82F6,
            serviceTag = "УЭСАиТМ",
            visualStyle = AvatarVisualStyle.ANIME_MAGE,
            rarity = AchievementRarity.COMMON,
            priceCoins = 0,
            minLevel = 1
        ),
        WorkAvatarPreset(
            id = "av_plc_shaman",
            titleRu = "Шаман ПЛК и бубна",
            subtitleRu = "Перезагружает контроллер взглядом без остановки МН",
            emojiSymbol = "🥁",
            bgHex = 0xFF3B0764,
            accentHex = 0xFFA855F7,
            serviceTag = "АСУТП",
            visualStyle = AvatarVisualStyle.FANTASY_SHAMAN,
            rarity = AchievementRarity.EPIC,
            priceCoins = 220,
            minLevel = 3
        ),
        WorkAvatarPreset(
            id = "av_metran_tamer",
            titleRu = "Укротитель Метрана 4–20 мА",
            subtitleRu = "Слышит токовую петлю на расстоянии трёх задвижек",
            emojiSymbol = "📟",
            bgHex = 0xFF064E3B,
            accentHex = 0xFF10B981,
            serviceTag = "КИПиА",
            visualStyle = AvatarVisualStyle.ANIME_RANGER,
            rarity = AchievementRarity.RARE,
            priceCoins = 120,
            minLevel = 3
        ),
        WorkAvatarPreset(
            id = "av_wago_guru",
            titleRu = "Гуру клеммников WAGO",
            subtitleRu = "Расключает клеммную коробку в темноте одной левой",
            emojiSymbol = "⚡",
            bgHex = 0xFF7C2D12,
            accentHex = 0xFFF97316,
            serviceTag = "УЭСАиТМ",
            visualStyle = AvatarVisualStyle.ANIME_SAMURAI,
            rarity = AchievementRarity.COMMON,
            priceCoins = 0,
            minLevel = 1
        ),
        WorkAvatarPreset(
            id = "av_grinder_master",
            titleRu = "Магистр болгарки 150 мм",
            subtitleRu = "Искры летят строго по ГОСТу и огневому наряду",
            emojiSymbol = "⚙️",
            bgHex = 0xFF7F1D1D,
            accentHex = 0xFFEF4444,
            serviceTag = "ОГМ",
            visualStyle = AvatarVisualStyle.FANTASY_BERSERKER,
            rarity = AchievementRarity.COMMON,
            priceCoins = 0,
            minLevel = 1
        ),
        WorkAvatarPreset(
            id = "av_compression_hunter",
            titleRu = "Охотник за ведром компрессии",
            subtitleRu = "Принёс два полных ведра и клиренс в придачу",
            emojiSymbol = "🪣",
            bgHex = 0xFF14532D,
            accentHex = 0xFF22C55E,
            serviceTag = "ОГМ",
            visualStyle = AvatarVisualStyle.ANIME_ALCHEMIST,
            rarity = AchievementRarity.COMMON,
            priceCoins = 60,
            minLevel = 2
        ),
        WorkAvatarPreset(
            id = "av_cable_ninja",
            titleRu = "Кабельный ниндзя КВВГ",
            subtitleRu = "Протянул 500 метров брони по эстакаде до обеда",
            emojiSymbol = "🥷",
            bgHex = 0xFF0F172A,
            accentHex = 0xFF38BDF8,
            serviceTag = "УЭСАиТМ",
            visualStyle = AvatarVisualStyle.ANIME_SHINOBI,
            rarity = AchievementRarity.RARE,
            priceCoins = 120,
            minLevel = 3
        ),
        WorkAvatarPreset(
            id = "av_valve_whisperer",
            titleRu = "Заклинатель задвижек МНА",
            subtitleRu = "Задвижка открывается на 100% от одного доброго слова",
            emojiSymbol = "🔧",
            bgHex = 0xFF1E293B,
            accentHex = 0xFF60A5FA,
            serviceTag = "ОГМ",
            visualStyle = AvatarVisualStyle.FANTASY_PALADIN,
            rarity = AchievementRarity.COMMON,
            priceCoins = 60,
            minLevel = 2
        ),
        WorkAvatarPreset(
            id = "av_spark_inspector",
            titleRu = "Инспектор искры в землю",
            subtitleRu = "Заземлил даже кофейный аппарат в операторной",
            emojiSymbol = "🌩️",
            bgHex = 0xFF713F12,
            accentHex = 0xFFEAB308,
            serviceTag = "ОГЭ",
            visualStyle = AvatarVisualStyle.ANIME_INQUISITOR,
            rarity = AchievementRarity.COMMON,
            priceCoins = 60,
            minLevel = 2
        ),
        WorkAvatarPreset(
            id = "av_journal_lord",
            titleRu = "Властелин журнала распоряжений",
            subtitleRu = "Подписи ровные, чернила вечные, замечаний ноль",
            emojiSymbol = "📋",
            bgHex = 0xFF1E3A8A,
            accentHex = 0xFF818CF8,
            serviceTag = "ИТР",
            visualStyle = AvatarVisualStyle.ANIME_SOVEREIGN,
            rarity = AchievementRarity.RARE,
            priceCoins = 120,
            minLevel = 4
        ),
        WorkAvatarPreset(
            id = "av_multimeter_knight",
            titleRu = "Рыцарь мультиметра и паяльника",
            subtitleRu = "Вычисляет плавающую наводку с первого замера",
            emojiSymbol = "🔌",
            bgHex = 0xFF134E4A,
            accentHex = 0xFF2DD4BF,
            serviceTag = "КИПиА",
            visualStyle = AvatarVisualStyle.FANTASY_KNIGHT,
            rarity = AchievementRarity.COMMON,
            priceCoins = 60,
            minLevel = 2
        ),
        WorkAvatarPreset(
            id = "av_zip_guardian",
            titleRu = "Хранитель священного ЗИПа",
            subtitleRu = "Найдёт резервный датчик, снятый с производства в 1998-м",
            emojiSymbol = "🧰",
            bgHex = 0xFF4C1D95,
            accentHex = 0xFFC084FC,
            serviceTag = "ЗИП",
            visualStyle = AvatarVisualStyle.FANTASY_WARLOCK,
            rarity = AchievementRarity.RARE,
            priceCoins = 120,
            minLevel = 4
        ),
        WorkAvatarPreset(
            id = "av_scheme_archmage",
            titleRu = "Архимаг однолинейных схем",
            subtitleRu = "Читает релейную защиту без очков и переводчика",
            emojiSymbol = "📐",
            bgHex = 0xFF164E63,
            accentHex = 0xFF22D3EE,
            serviceTag = "ОГЭ",
            visualStyle = AvatarVisualStyle.FANTASY_ARCHMAGE,
            rarity = AchievementRarity.EPIC,
            priceCoins = 220,
            minLevel = 6
        ),
        WorkAvatarPreset(
            id = "av_flange_bogatyr",
            titleRu = "Богатырь фланцев М36",
            subtitleRu = "Динамометрический ключ просит у него пощады",
            emojiSymbol = "🔩",
            bgHex = 0xFF334155,
            accentHex = 0xFF94A3B8,
            serviceTag = "ОГМ",
            visualStyle = AvatarVisualStyle.FANTASY_BOGATYR,
            rarity = AchievementRarity.COMMON,
            priceCoins = 60,
            minLevel = 2
        ),
        WorkAvatarPreset(
            id = "av_photo_sniper",
            titleRu = "Снайпер фотофиксации",
            subtitleRu = "Ракурс «До и После» такой, что приёмка жмёт 100% за секунду",
            emojiSymbol = "📸",
            bgHex = 0xFF831843,
            accentHex = 0xFFF472B6,
            serviceTag = "Контроль",
            visualStyle = AvatarVisualStyle.ANIME_SNIPER,
            rarity = AchievementRarity.RARE,
            priceCoins = 120,
            minLevel = 5
        ),
        WorkAvatarPreset(
            id = "av_helmet_professor",
            titleRu = "Профессор каски и ремешка",
            subtitleRu = "Подбородочный ремешок застёгнут даже во сне",
            emojiSymbol = "👷",
            bgHex = 0xFF78350F,
            accentHex = 0xFFF59E0B,
            serviceTag = "ТБ",
            visualStyle = AvatarVisualStyle.ANIME_PROFESSOR,
            rarity = AchievementRarity.COMMON,
            priceCoins = 0,
            minLevel = 1
        ),
        WorkAvatarPreset(
            id = "av_cathode_baron",
            titleRu = "Барон катодной защиты",
            subtitleRu = "Потенциал трубы под контролем, коррозия в панике",
            emojiSymbol = "🛡️",
            bgHex = 0xFF065F46,
            accentHex = 0xFF34D399,
            serviceTag = "ОЭН",
            visualStyle = AvatarVisualStyle.FANTASY_BARON,
            rarity = AchievementRarity.EPIC,
            priceCoins = 220,
            minLevel = 6
        ),
        WorkAvatarPreset(
            id = "av_night_briefing_legend",
            titleRu = "Легенда утренней планёрки",
            subtitleRu = "Сдал смену за 30 секунд без единого вопроса",
            emojiSymbol = "☕",
            bgHex = 0xFF3F2E21,
            accentHex = 0xFFD97706,
            serviceTag = "Смена",
            visualStyle = AvatarVisualStyle.ANIME_DEMON_LORD,
            rarity = AchievementRarity.COMMON,
            priceCoins = 60,
            minLevel = 2
        ),
        WorkAvatarPreset(
            id = "av_cyber_fitter",
            titleRu = "Кибер-слесарь 6 разряда",
            subtitleRu = "Кувалда с лазерным прицелом и HART-модемом",
            emojiSymbol = "🤖",
            bgHex = 0xFF1E1B4B,
            accentHex = 0xFF6366F1,
            serviceTag = "КИПиА",
            visualStyle = AvatarVisualStyle.ANIME_MECHA,
            rarity = AchievementRarity.LEGENDARY,
            priceCoins = 350,
            minLevel = 9
        ),
        WorkAvatarPreset(
            id = "av_estacada_hawk",
            titleRu = "Ястреб кабельных эстакад",
            subtitleRu = "Видит незатянутый сальник с высоты птичьего полёта",
            emojiSymbol = "🦅",
            bgHex = 0xFF0C4A6E,
            accentHex = 0xFF38BDF8,
            serviceTag = "УЭСАиТМ",
            visualStyle = AvatarVisualStyle.FANTASY_VALKYRIE,
            rarity = AchievementRarity.RARE,
            priceCoins = 120,
            minLevel = 5
        ),
        WorkAvatarPreset(
            id = "av_manometer_oracle",
            titleRu = "Оракул контактного манометра",
            subtitleRu = "Предсказывает давление в коллекторе точнее SCADA",
            emojiSymbol = "🧭",
            bgHex = 0xFF115E59,
            accentHex = 0xFF14B8A6,
            serviceTag = "КИПиА",
            visualStyle = AvatarVisualStyle.FANTASY_ORACLE,
            rarity = AchievementRarity.EPIC,
            priceCoins = 220,
            minLevel = 7
        ),
        WorkAvatarPreset(
            id = "av_deadline_therapist",
            titleRu = "Дедлайн-терапевт участка",
            subtitleRu = "Закрывает срочный наряд за 5 минут до конца смены",
            emojiSymbol = "⏱️",
            bgHex = 0xFF581C87,
            accentHex = 0xFFD8B4FE,
            serviceTag = "Смена",
            visualStyle = AvatarVisualStyle.ANIME_PHANTOM,
            rarity = AchievementRarity.EPIC,
            priceCoins = 220,
            minLevel = 8
        ),
        WorkAvatarPreset(
            id = "av_megger_lord",
            titleRu = "Повелитель мегаомметра 2500 В",
            subtitleRu = "Сопротивление изоляции стремится к бесконечности",
            emojiSymbol = "🔋",
            bgHex = 0xFF14532D,
            accentHex = 0xFF4ADE80,
            serviceTag = "ОГЭ",
            visualStyle = AvatarVisualStyle.ANIME_OVERLORD,
            rarity = AchievementRarity.LEGENDARY,
            priceCoins = 350,
            minLevel = 10
        ),
        WorkAvatarPreset(
            id = "av_arctic_shift_wolf",
            titleRu = "Полярный волк зимнего обхода",
            subtitleRu = "В -35°C отогревает импульсную трубку одним взглядом",
            emojiSymbol = "🐺",
            bgHex = 0xFF1E293B,
            accentHex = 0xFF7DD3FC,
            serviceTag = "Обход",
            visualStyle = AvatarVisualStyle.ANIME_FENRIR,
            rarity = AchievementRarity.LEGENDARY,
            priceCoins = 350,
            minLevel = 12
        )
    )

    data class LevelUnlockTierSummary(
        val level: Int,
        val xpRequired: Int,
        val isReached: Boolean,
        val unlockDescriptions: List<String>
    )

    fun isLevelRequirementMet(
        profile: EmployeeRpgProfile,
        config: GamificationConfig,
        minLevel: Int
    ): Boolean {
        val currentLevel = resolveUserLevel(profile.totalXp, config).level
        return currentLevel >= minLevel.coerceAtLeast(1)
    }

    /**
     * Формирует дорожную карту открытий по уровням (от 1 до 12+), чтобы сотрудник видел,
     * какие 3D-аватары, титулы, рамки, бустеры и привилегии открываются за накопление опыта (XP).
     */
    fun buildLevelUnlockRoadmap(
        currentTotalXp: Int,
        config: GamificationConfig = GamificationConfig()
    ): List<LevelUnlockTierSummary> {
        val currentLevel = resolveUserLevel(currentTotalXp, config).level
        val allLevels = (
            workAvatarCatalog.map { it.minLevel } +
                inventoryCatalog.map { it.minLevel } +
                ShopConsumableType.entries.map { it.minLevel } +
                WorkPerkType.entries.map { it.minLevel }
            ).distinct().sorted()

        return allLevels.map { lvl ->
            val items = mutableListOf<String>()
            if (lvl == 3) {
                items.add("📊 Доступ к сводке персонала своего участка")
            }
            workAvatarCatalog.filter { it.minLevel == lvl }.forEach { av ->
                items.add("🎭 Аватар: ${av.titleRu}")
            }
            ShopConsumableType.entries.filter { it.minLevel == lvl }.forEach { cons ->
                items.add("${cons.emoji} Бустер: ${cons.titleRu}")
            }
            inventoryCatalog.filter { it.minLevel == lvl && config.priceForInventoryItem(it) > 0 }.forEach { inv ->
                items.add("✨ ${inv.category.titleRu}: ${inv.nameRu}")
            }
            WorkPerkType.entries.filter { it.minLevel == lvl }.forEach { perk ->
                items.add("${perk.emoji} Привилегия: ${perk.titleRu}")
            }
            LevelUnlockTierSummary(
                level = lvl,
                xpRequired = config.xpRequiredForLevel(lvl),
                isReached = currentLevel >= lvl,
                unlockDescriptions = items
            )
        }
    }

    fun resolveAvatarPreset(presetId: String): WorkAvatarPreset? {
        if (presetId.isBlank()) return null
        return workAvatarCatalog.firstOrNull { it.id == presetId }
    }

    fun defaultAvatarPresetForEmployee(employee: CorporateEmployee): WorkAvatarPreset {
        val hash = (employee.id.ifBlank { employee.fullName }.hashCode() and 0x7FFFFFFF)
        return workAvatarCatalog[hash % workAvatarCatalog.size]
    }

    fun resolveAvatarPresetForEmployee(
        employee: CorporateEmployee,
        profile: EmployeeRpgProfile
    ): WorkAvatarPreset {
        resolveAvatarPreset(profile.avatarPresetId)?.let { return it }
        return defaultAvatarPresetForEmployee(employee)
    }

    /**
     * Проверяет, открыт ли аватар у сотрудника:
     * бесплатные стартовые образы (priceCoins == 0 с учётом настроек администратора), дефолтный образ сотрудника,
     * уже надетый или купленный за кристаллы (в списке unlockedAvatarIds).
     */
    fun isAvatarUnlocked(
        employee: CorporateEmployee,
        profile: EmployeeRpgProfile,
        presetId: String,
        config: GamificationConfig = GamificationConfig()
    ): Boolean {
        val preset = resolveAvatarPreset(presetId) ?: return false
        if (config.priceForAvatar(preset) <= 0) return true
        if (presetId in profile.unlockedAvatarIds) return true
        if (profile.avatarPresetId == presetId) return true
        if (defaultAvatarPresetForEmployee(employee).id == presetId) return true
        return false
    }

    fun canEditShopPrices(actor: CorporateEmployee): Boolean =
        actor.role == CorporateRole.ADMIN

    /**
     * Изменение стоимости любого предмета инвентаря, 3D-аватара, бустера, привилегии или командной механики администратором.
     */
    fun updateSingleShopPriceByAdmin(
        state: RpgWorkspaceState,
        actor: CorporateEmployee,
        categoryKey: String,
        itemId: String,
        newPriceCoins: Int
    ): Result<Pair<RpgWorkspaceState, String>> {
        if (!canEditShopPrices(actor)) {
            return Result.failure(IllegalAccessException("Редактирование стоимости доступно только Администратору"))
        }
        val cleanPrice = newPriceCoins.coerceIn(0, 50_000)
        val cfg = state.config
        val (updatedConfig, label) = when (categoryKey.uppercase()) {
            "AVATAR" -> {
                val preset = resolveAvatarPreset(itemId)
                    ?: return Result.failure(IllegalArgumentException("Аватар не найден"))
                cfg.copy(customAvatarPrices = cfg.customAvatarPrices + (preset.id to cleanPrice)) to
                    "Аватар «${preset.titleRu}»: $cleanPrice 💎"
            }
            "INVENTORY" -> {
                val item = inventoryCatalog.firstOrNull { it.id == itemId }
                    ?: return Result.failure(IllegalArgumentException("Предмет инвентаря не найден"))
                cfg.copy(customInventoryPrices = cfg.customInventoryPrices + (item.id to cleanPrice)) to
                    "Предмет «${item.nameRu}»: $cleanPrice 💎"
            }
            "CONSUMABLE" -> {
                val cons = ShopConsumableType.fromCode(itemId)
                    ?: return Result.failure(IllegalArgumentException("Бустер/расходник не найден"))
                cfg.copy(customConsumablePrices = cfg.customConsumablePrices + (cons.code to cleanPrice)) to
                    "Расходник «${cons.titleRu}»: $cleanPrice 💎"
            }
            "PERK" -> {
                val perk = WorkPerkType.fromCode(itemId)
                    ?: return Result.failure(IllegalArgumentException("Привилегия не найдена"))
                cfg.copy(customWorkPerkPrices = cfg.customWorkPerkPrices + (perk.code to cleanPrice)) to
                    "Привилегия «${perk.titleRu}»: $cleanPrice 💎"
            }
            "PEER_GIFT" -> {
                cfg.copy(peerGiftPriceCoins = cleanPrice.coerceAtLeast(1)) to
                    "Поддержка напарника: ${cleanPrice.coerceAtLeast(1)} 💎"
            }
            "TOTEM_STEP" -> {
                cfg.copy(siteTotemStepCoins = cleanPrice.coerceAtLeast(10)) to
                    "Шаг вклада в Бригадный тотем: ${cleanPrice.coerceAtLeast(10)} 💎"
            }
            "TOTEM_TARGET" -> {
                cfg.copy(siteTotemTargetCoins = cleanPrice.coerceAtLeast(100)) to
                    "Цель Бригадного тотема участка: ${cleanPrice.coerceAtLeast(100)} 💎"
            }
            "MYSTERY_BOX" -> {
                cfg.copy(mysteryBoxPriceCoins = cleanPrice.coerceAtLeast(1)) to
                    "Ящик ЗИП инженера: ${cleanPrice.coerceAtLeast(1)} 💎"
            }
            else -> return Result.failure(IllegalArgumentException("Неизвестная категория цены: $categoryKey"))
        }
        return Result.success(
            state.copy(config = updatedConfig) to "Обновлена стоимость — $label"
        )
    }

    /**
     * Сброс всех изменённых цен магазина и инвентаря к значениям по умолчанию (Администратор).
     */
    fun resetAllShopPricesByAdmin(
        state: RpgWorkspaceState,
        actor: CorporateEmployee
    ): Result<Pair<RpgWorkspaceState, String>> {
        if (!canEditShopPrices(actor)) {
            return Result.failure(IllegalAccessException("Сброс цен доступен только Администратору"))
        }
        val resetConfig = state.config.copy(
            customAvatarPrices = emptyMap(),
            customInventoryPrices = emptyMap(),
            customConsumablePrices = emptyMap(),
            customWorkPerkPrices = emptyMap(),
            peerGiftPriceCoins = 50,
            siteTotemStepCoins = 100,
            siteTotemTargetCoins = RpgWorkspaceState.SITE_TOTEM_TARGET_COINS,
            mysteryBoxPriceCoins = 100
        )
        return Result.success(
            state.copy(config = resetConfig) to "Все цены магазина, аватаров и инвентаря сброшены к стандартным значениям"
        )
    }

    fun setEmployeeAvatar(
        state: RpgWorkspaceState,
        employeeId: String,
        avatarPresetId: String,
        customAvatarUri: String,
        email: String = ""
    ): RpgWorkspaceState {
        val canonicalId = com.example.data.model.SiteMemberDocument.canonicalMemberId(employeeId, email)
        val normId = employeeId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val keys = listOf(canonicalId, employeeId, normId).filter { it.isNotBlank() }.distinct()
        var working = state
        val cleanPreset = avatarPresetId.trim()
        keys.forEach { key ->
            working = ensureProfile(working, key)
            val prof = working.profiles.getValue(key)
            val updatedUnlocked = if (cleanPreset.isNotBlank()) {
                (prof.unlockedAvatarIds + cleanPreset).distinct()
            } else {
                prof.unlockedAvatarIds
            }
            working = working.copy(
                profiles = working.profiles + (key to prof.copy(
                    avatarPresetId = cleanPreset,
                    customAvatarUri = customAvatarUri.trim(),
                    unlockedAvatarIds = updatedUnlocked
                ))
            )
        }
        return working
    }

    /**
     * Покупка (если образ закрыт) или выбор (если уже открыт) фэнтези/аниме аватара за валюту (💎 кристаллы),
     * получаемую за выполнение задач, с проверкой требуемого уровня сотрудника.
     */
    fun purchaseOrSelectAvatar(
        state: RpgWorkspaceState,
        employee: CorporateEmployee,
        avatarPresetId: String,
        customAvatarUri: String = "",
        email: String = ""
    ): Result<Pair<RpgWorkspaceState, String>> {
        val cleanCustom = customAvatarUri.trim()
        val effectiveEmail = email.ifBlank { employee.email }
        if (cleanCustom.isNotBlank()) {
            val next = setEmployeeAvatar(state, employee.id, avatarPresetId, cleanCustom, effectiveEmail)
            return Result.success(next to "Установлено личное фото профиля")
        }

        val preset = resolveAvatarPreset(avatarPresetId)
            ?: return Result.failure(IllegalArgumentException("Образ не найден"))
        val currentProfile = state.profileForEmployee(employee)
        val alreadyUnlocked = isAvatarUnlocked(employee, currentProfile, preset.id, state.config)

        if (alreadyUnlocked) {
            val next = setEmployeeAvatar(state, employee.id, preset.id, "", effectiveEmail)
            return Result.success(next to "Выбран образ: «${preset.titleRu}»")
        }

        val currentLevel = resolveUserLevel(currentProfile.totalXp, state.config).level
        if (currentLevel < preset.minLevel) {
            val neededXp = (state.config.xpRequiredForLevel(preset.minLevel) - currentProfile.totalXp).coerceAtLeast(1)
            return Result.failure(
                IllegalStateException(
                    "Образ «${preset.titleRu}» открывается с ${preset.minLevel}-го уровня (ваш уровень: $currentLevel, нужно ещё $neededXp XP). Выполняйте задания для повышения уровня!"
                )
            )
        }

        val price = state.config.priceForAvatar(preset)
        if (currentProfile.avatarCoins < price) {
            val deficit = price - currentProfile.avatarCoins
            return Result.failure(
                IllegalStateException(
                    "Недостаточно кристаллов для покупки «${preset.titleRu}»: нужно $price 💎 (не хватает $deficit 💎). Выполняйте задания высокой сложности для получения валюты!"
                )
            )
        }

        val canonicalId = com.example.data.model.SiteMemberDocument.canonicalMemberId(employee.id, effectiveEmail)
        val normId = employee.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val keys = listOf(canonicalId, employee.id, normId).filter { it.isNotBlank() }.distinct()
        val newBalance = (currentProfile.avatarCoins - price).coerceAtLeast(0)
        val newUnlocked = (currentProfile.unlockedAvatarIds + preset.id).distinct()

        var working = state
        keys.forEach { key ->
            working = ensureProfile(working, key)
            val prof = working.profiles.getValue(key)
            working = working.copy(
                profiles = working.profiles + (key to prof.copy(
                    avatarPresetId = preset.id,
                    customAvatarUri = "",
                    avatarCoins = newBalance,
                    unlockedAvatarIds = (prof.unlockedAvatarIds + newUnlocked).distinct()
                ))
            )
        }

        val purchaseTx = XpTransaction(
            id = "xp_${System.currentTimeMillis()}_avbuy_${preset.id.takeLast(6)}",
            employeeId = employee.id,
            employeeName = employee.shortName,
            taskTitle = preset.titleRu,
            type = XpTransactionType.AVATAR_PURCHASE,
            xpDelta = 0,
            reputationDelta = 0,
            coinsDelta = -price,
            appliedMultipliersSummary = "${preset.visualStyle.badgeRu} • -${price} 💎",
            reason = "Куплен аватар «${preset.titleRu}» за $price 💎",
            actorId = employee.id,
            actorName = employee.shortName
        )
        working = working.copy(
            transactions = (listOf(purchaseTx) + working.transactions).take(400)
        )
        return Result.success(
            working to "Куплен и надет новый образ «${preset.titleRu}» (-$price 💎, остаток: $newBalance 💎)"
        )
    }

    /**
     * Покупка предмета инвентаря за 💎 кристаллы (рамки, титулы, штампы, золотая тема) или его экипировка, если уже открыт.
     */
    fun purchaseOrEquipInventoryItem(
        state: RpgWorkspaceState,
        employee: CorporateEmployee,
        itemId: String
    ): Result<Pair<RpgWorkspaceState, String>> {
        val item = inventoryCatalog.firstOrNull { it.id == itemId }
            ?: return Result.failure(IllegalArgumentException("Предмет не найден"))
        var working = ensureProfile(state, employee.id, employee.email)
        val profile = working.profileForEmployee(employee)

        if (itemId in profile.inventory.ownedItemIds) {
            working = equipInventoryItem(working, employee.id, itemId)
            return Result.success(working to "Экипировка обновлена: «${item.nameRu}»")
        }

        val itemPrice = working.config.priceForInventoryItem(item)
        if (itemPrice <= 0 && item.id !in working.config.customInventoryPrices) {
            return Result.failure(
                IllegalStateException("Предмет «${item.nameRu}» открывается за выполнение достижений или квестов (${item.descriptionRu})")
            )
        }

        val currentLevel = resolveUserLevel(profile.totalXp, working.config).level
        if (currentLevel < item.minLevel) {
            val neededXp = (working.config.xpRequiredForLevel(item.minLevel) - profile.totalXp).coerceAtLeast(1)
            return Result.failure(
                IllegalStateException(
                    "Предмет «${item.nameRu}» доступен с ${item.minLevel}-го уровня (ваш уровень: $currentLevel, нужно ещё $neededXp XP)"
                )
            )
        }

        if (profile.avatarCoins < itemPrice) {
            val deficit = itemPrice - profile.avatarCoins
            return Result.failure(
                IllegalStateException("Недостаточно кристаллов для «${item.nameRu}»: нужно $itemPrice 💎 (не хватает $deficit 💎)")
            )
        }

        val nextCoins = (profile.avatarCoins - itemPrice).coerceAtLeast(0)
        val nextOwned = (profile.inventory.ownedItemIds + item.id).distinct()
        val updatedInv = when (item.category) {
            InventoryItemCategory.BADGE -> profile.inventory.copy(ownedItemIds = nextOwned, equippedBadgeId = item.id)
            InventoryItemCategory.AVATAR_FRAME -> profile.inventory.copy(ownedItemIds = nextOwned, equippedFrameId = item.id)
            InventoryItemCategory.TITLE -> profile.inventory.copy(ownedItemIds = nextOwned, equippedTitleId = item.id)
            InventoryItemCategory.THEME -> profile.inventory.copy(ownedItemIds = nextOwned, equippedThemeId = item.id)
        }
        val updatedProfile = profile.copy(
            avatarCoins = nextCoins,
            inventory = updatedInv
        )
        working = working.copy(profiles = working.profiles + (employee.id to updatedProfile))
        val tx = XpTransaction(
            id = "xp_${System.currentTimeMillis()}_itembuy_${item.id.takeLast(6)}",
            employeeId = employee.id,
            employeeName = employee.shortName,
            taskTitle = item.nameRu,
            type = XpTransactionType.SHOP_PURCHASE,
            coinsDelta = -itemPrice,
            appliedMultipliersSummary = "${item.category.titleRu} • -$itemPrice 💎",
            reason = "Куплен и надет предмет «${item.nameRu}» за $itemPrice 💎",
            actorId = employee.id,
            actorName = employee.shortName
        )
        working = working.copy(transactions = (listOf(tx) + working.transactions).take(400))
        return Result.success(
            working to "Куплен и надет предмет «${item.nameRu}» (-$itemPrice 💎, остаток: $nextCoins 💎)"
        )
    }

    /**
     * Покупка цифровых расходников, бустеров и страховок за 💎 кристаллы (с проверкой уровня).
     */
    fun purchaseShopConsumable(
        state: RpgWorkspaceState,
        employee: CorporateEmployee,
        consumable: ShopConsumableType
    ): Result<Pair<RpgWorkspaceState, String>> {
        var working = ensureProfile(state, employee.id, employee.email)
        val profile = working.profileForEmployee(employee)
        val currentLevel = resolveUserLevel(profile.totalXp, working.config).level
        if (currentLevel < consumable.minLevel) {
            val neededXp = (working.config.xpRequiredForLevel(consumable.minLevel) - profile.totalXp).coerceAtLeast(1)
            return Result.failure(
                IllegalStateException(
                    "Бустер «${consumable.titleRu}» открывается с ${consumable.minLevel}-го уровня (ваш уровень: $currentLevel, нужно ещё $neededXp XP)"
                )
            )
        }

        val price = working.config.priceForConsumable(consumable)

        if (profile.avatarCoins < price) {
            val deficit = price - profile.avatarCoins
            return Result.failure(
                IllegalStateException("Недостаточно кристаллов для «${consumable.titleRu}»: нужно $price 💎 (не хватает $deficit 💎)")
            )
        }

        if (consumable == ShopConsumableType.FREE_SKILL_RESET && profile.skillPointsSpent <= 0) {
            return Result.failure(
                IllegalStateException("У вас нет распределённых очков навыков (SP) для сброса")
            )
        }

        val nextCoins = (profile.avatarCoins - price).coerceAtLeast(0)
        val nowMillis = System.currentTimeMillis()

        val (updatedProfile, effectText, repDelta) = when (consumable) {
            ShopConsumableType.XP_BOOSTER_SHIFT -> {
                val nextCharges = profile.inventory.xpBoosterCharges + 3
                Triple(
                    profile.copy(
                        avatarCoins = nextCoins,
                        inventory = profile.inventory.copy(xpBoosterCharges = nextCharges)
                    ),
                    "Активирован Энерго-бустер смены (×1.5 XP на 3 задачи, всего зарядов: $nextCharges)",
                    0
                )
            }
            ShopConsumableType.STREAK_SHIELD -> {
                val rescuedNow = profile.streak.isAtRisk
                val nextStreak = if (rescuedNow) profile.streak.copy(isAtRisk = false) else profile.streak
                val nextTokens = if (rescuedNow) profile.inventory.streakRecoveryTokens else profile.inventory.streakRecoveryTokens + 1
                val msg = if (rescuedNow) {
                    "Серия из ${profile.streak.currentDays} дн. мгновенно спасена от сброса!"
                } else {
                    "Добавлен +1 жетон страховки серии (всего: $nextTokens шт.)"
                }
                Triple(
                    profile.copy(
                        avatarCoins = nextCoins,
                        streak = nextStreak,
                        inventory = profile.inventory.copy(streakRecoveryTokens = nextTokens)
                    ),
                    msg,
                    0
                )
            }
            ShopConsumableType.REPUTATION_AMNESTY -> {
                val oldScore = profile.reputation.score
                val newScore = (oldScore + 5).coerceIn(0, 100)
                val repEntry = ReputationEntry(
                    id = "rep_amnesty_$nowMillis",
                    delta = 5,
                    resultingScore = newScore,
                    reason = "Амнистия «Чистый журнал» (+5 к индексу репутации)",
                    createdAtMillis = nowMillis
                )
                Triple(
                    profile.copy(
                        avatarCoins = nextCoins,
                        reputation = profile.reputation.copy(
                            score = newScore,
                            history = (listOf(repEntry) + profile.reputation.history).take(30)
                        )
                    ),
                    "Индекс репутации повышен до $newScore/100 (+5)",
                    5
                )
            }
            ShopConsumableType.FREE_SKILL_RESET -> {
                val refundedSp = profile.skillPointsSpent
                Triple(
                    profile.copy(
                        avatarCoins = nextCoins,
                        skillPointsAvailable = profile.skillPointsAvailable + refundedSp,
                        skillPointsSpent = 0,
                        skills = emptyList()
                    ),
                    "Все навыки сброшены без штрафа! Возвращено $refundedSp SP",
                    0
                )
            }
            ShopConsumableType.EXTRA_SKILL_POINT -> {
                val nextSp = profile.skillPointsAvailable + 1
                Triple(
                    profile.copy(
                        avatarCoins = nextCoins,
                        skillPointsAvailable = nextSp
                    ),
                    "Получено +1 дополнительное очко навыка (доступно: $nextSp SP)",
                    0
                )
            }
        }

        val tx = XpTransaction(
            id = "xp_${nowMillis}_cons_${consumable.name.take(6)}",
            employeeId = employee.id,
            employeeName = employee.shortName,
            taskTitle = consumable.titleRu,
            type = XpTransactionType.SHOP_PURCHASE,
            xpDelta = 0,
            reputationDelta = repDelta,
            coinsDelta = -price,
            appliedMultipliersSummary = "-$price 💎",
            reason = "${consumable.titleRu}: $effectText",
            actorId = employee.id,
            actorName = employee.shortName,
            createdAtMillis = nowMillis
        )

        working = working.copy(
            profiles = working.profiles + (employee.id to updatedProfile),
            transactions = (listOf(tx) + working.transactions).take(400)
        )
        return Result.success(working to "$effectText (-$price 💎, остаток: $nextCoins 💎)")
    }

    /**
     * Покупка купона реальной производственной привилегии («Биржа бонусов участка») с проверкой уровня.
     */
    fun redeemWorkPerk(
        state: RpgWorkspaceState,
        employee: CorporateEmployee,
        perk: WorkPerkType
    ): Result<Pair<RpgWorkspaceState, String>> {
        var working = ensureProfile(state, employee.id, employee.email)
        val profile = working.profileForEmployee(employee)
        val currentLevel = resolveUserLevel(profile.totalXp, working.config).level
        if (currentLevel < perk.minLevel) {
            val neededXp = (working.config.xpRequiredForLevel(perk.minLevel) - profile.totalXp).coerceAtLeast(1)
            return Result.failure(
                IllegalStateException(
                    "Привилегия «${perk.titleRu}» доступна с ${perk.minLevel}-го уровня (ваш уровень: $currentLevel, нужно ещё $neededXp XP)"
                )
            )
        }

        val price = working.config.priceForWorkPerk(perk)

        if (profile.avatarCoins < price) {
            val deficit = price - profile.avatarCoins
            return Result.failure(
                IllegalStateException("Недостаточно кристаллов для «${perk.titleRu}»: нужно $price 💎 (не хватает $deficit 💎)")
            )
        }

        val nowMillis = System.currentTimeMillis()
        val nextCoins = (profile.avatarCoins - price).coerceAtLeast(0)
        val coupon = WorkPerkRedemption(
            id = "perk_${nowMillis}_${(100..999).random()}",
            employeeId = employee.id,
            employeeName = employee.fullName,
            perkType = perk,
            priceCoins = price,
            status = WorkPerkStatus.PENDING,
            requestedAtMillis = nowMillis
        )
        val updatedProfile = profile.copy(
            avatarCoins = nextCoins,
            perkRedemptions = (listOf(coupon) + profile.perkRedemptions).take(40)
        )
        val tx = XpTransaction(
            id = "xp_${nowMillis}_perk_${perk.name.take(6)}",
            employeeId = employee.id,
            employeeName = employee.shortName,
            taskTitle = perk.titleRu,
            type = XpTransactionType.SHOP_PURCHASE,
            coinsDelta = -price,
            appliedMultipliersSummary = "Купон участка • -$price 💎",
            reason = "Оформлена заявка на привилегию «${perk.titleRu}»",
            actorId = employee.id,
            actorName = employee.shortName,
            createdAtMillis = nowMillis
        )
        working = working.copy(
            profiles = working.profiles + (employee.id to updatedProfile),
            transactions = (listOf(tx) + working.transactions).take(400)
        )
        return Result.success(
            working to "Заявка на «${perk.titleRu}» отправлена руководителю на согласование (-$price 💎)"
        )
    }

    /**
     * Согласование или отклонение (с полным возвратом 💎 кристаллов) купона производственной привилегии руководителем/ИТР.
     */
    fun reviewWorkPerkRedemption(
        state: RpgWorkspaceState,
        reviewer: CorporateEmployee,
        targetEmployeeId: String,
        redemptionId: String,
        approve: Boolean,
        note: String = ""
    ): Result<Pair<RpgWorkspaceState, String>> {
        if (!reviewer.role.isSupervisor) {
            return Result.failure(IllegalAccessException("Согласование производственных купонов доступно ИТР и Руководителю"))
        }
        var working = ensureProfile(state, targetEmployeeId)
        val profile = working.profiles.getValue(targetEmployeeId)
        val targetRedemption = profile.perkRedemptions.firstOrNull { it.id == redemptionId }
            ?: return Result.failure(IllegalArgumentException("Купон привилегии не найден"))

        if (targetRedemption.status != WorkPerkStatus.PENDING) {
            return Result.failure(IllegalStateException("Купон уже обработан (${targetRedemption.status.titleRu})"))
        }

        val nowMillis = System.currentTimeMillis()
        val nextStatus = if (approve) WorkPerkStatus.APPROVED else WorkPerkStatus.REJECTED
        val updatedRedemption = targetRedemption.copy(
            status = nextStatus,
            reviewedByName = reviewer.shortName,
            reviewedAtMillis = nowMillis,
            note = note.trim()
        )
        val updatedList = profile.perkRedemptions.map { if (it.id == redemptionId) updatedRedemption else it }
        val refundedCoins = if (approve) 0 else targetRedemption.priceCoins
        val updatedProfile = profile.copy(
            avatarCoins = (profile.avatarCoins + refundedCoins).coerceAtLeast(0),
            perkRedemptions = updatedList
        )

        val tx = XpTransaction(
            id = "xp_${nowMillis}_perkrvw_${redemptionId.takeLast(5)}",
            employeeId = targetEmployeeId,
            employeeName = targetRedemption.employeeName,
            taskTitle = targetRedemption.perkType.titleRu,
            type = XpTransactionType.SHOP_PURCHASE,
            coinsDelta = refundedCoins,
            appliedMultipliersSummary = nextStatus.titleRu + if (refundedCoins > 0) " • Возврат +$refundedCoins 💎" else "",
            reason = if (approve) {
                "Согласован купон «${targetRedemption.perkType.titleRu}» (${reviewer.shortName})"
            } else {
                "Отклонён купон «${targetRedemption.perkType.titleRu}» с возвратом $refundedCoins 💎 (${reviewer.shortName})"
            },
            actorId = reviewer.id,
            actorName = reviewer.shortName,
            createdAtMillis = nowMillis
        )

        working = working.copy(
            profiles = working.profiles + (targetEmployeeId to updatedProfile),
            transactions = (listOf(tx) + working.transactions).take(400)
        )
        val banner = if (approve) {
            "Купон «${targetRedemption.perkType.titleRu}» для ${targetRedemption.employeeName} согласован!"
        } else {
            "Купон отклонён, сотруднику возвращено ${targetRedemption.priceCoins} 💎"
        }
        return Result.success(working to banner)
    }

    /**
     * Командное взаимодействие «Поддержка напарника»:
     * Отправитель тратит кристаллы, коллега получает +30 XP, +2 к репутации и +15 💎.
     */
    fun sendPeerSupportGift(
        state: RpgWorkspaceState,
        sender: CorporateEmployee,
        recipient: CorporateEmployee,
        message: String = "Респект за помощь на смене!"
    ): Result<Pair<RpgWorkspaceState, String>> {
        if (sender.id == recipient.id) {
            return Result.failure(IllegalArgumentException("Выберите коллегу для отправки подарка"))
        }
        val cost = state.config.peerGiftPriceCoins.coerceAtLeast(0)
        var working = ensureProfile(ensureProfile(state, sender.id, sender.email), recipient.id, recipient.email)
        val senderProfile = working.profileForEmployee(sender)
        if (senderProfile.avatarCoins < cost) {
            return Result.failure(
                IllegalStateException("Недостаточно кристаллов для поддержки напарника: нужно $cost 💎 (баланс: ${senderProfile.avatarCoins} 💎)")
            )
        }

        val nowMillis = System.currentTimeMillis()
        val updatedSender = senderProfile.copy(
            avatarCoins = (senderProfile.avatarCoins - cost).coerceAtLeast(0),
            peerGiftsSentCount = senderProfile.peerGiftsSentCount + 1
        )
        working = working.copy(profiles = working.profiles + (sender.id to updatedSender))

        val senderTx = XpTransaction(
            id = "xp_${nowMillis}_giftsend_${recipient.id.take(5)}",
            employeeId = sender.id,
            employeeName = sender.shortName,
            taskTitle = "Поддержка: ${recipient.shortName}",
            type = XpTransactionType.TEAM_GIFT,
            xpDelta = 10,
            reputationDelta = 1,
            coinsDelta = 0,
            appliedMultipliersSummary = "Командный дух • -$cost 💎",
            reason = "Отправлен кофе и респект коллеге ${recipient.shortName}: «$message»",
            actorId = sender.id,
            actorName = sender.shortName,
            createdAtMillis = nowMillis
        )
        working = applyTransactionToProfile(working, sender.id, senderTx)

        val recipientBefore = working.profiles.getValue(recipient.id)
        val oldRecipientLevel = resolveUserLevel(recipientBefore.totalXp, working.config).level
        val recipientTx = XpTransaction(
            id = "xp_${nowMillis}_giftrecv_${sender.id.take(5)}",
            employeeId = recipient.id,
            employeeName = recipient.shortName,
            taskTitle = "Подарок от ${sender.shortName}",
            type = XpTransactionType.TEAM_GIFT,
            xpDelta = 30,
            reputationDelta = 2,
            coinsDelta = 15,
            appliedMultipliersSummary = "Поддержка напарника +30 XP • +15 💎",
            reason = "Респект на смене от ${sender.shortName}: «$message»",
            actorId = sender.id,
            actorName = sender.shortName,
            createdAtMillis = nowMillis
        )
        working = applyTransactionToProfile(working, recipient.id, recipientTx)
        val recipientAfter = working.profiles.getValue(recipient.id)
        val newRecipientLevel = resolveUserLevel(recipientAfter.totalXp, working.config).level
        val gainedSp = (newRecipientLevel - oldRecipientLevel).coerceAtLeast(0)
        val updatedRecipient = recipientAfter.copy(
            peerGiftsReceivedCount = recipientAfter.peerGiftsReceivedCount + 1,
            skillPointsAvailable = recipientAfter.skillPointsAvailable + gainedSp
        )
        working = working.copy(profiles = working.profiles + (recipient.id to updatedRecipient))

        return Result.success(
            working to "Отправлена поддержка для ${recipient.shortName} (+30 XP, +2 репутации и +15 💎 коллеге; вам +10 XP)!"
        )
    }

    /**
     * Вклад в «Бригадный тотем участка».
     * Даёт сотруднику +15 XP и +1 к репутации сразу, а при достижении целевого пула включает +15% XP всему участку.
     */
    fun contributeToSiteTotem(
        state: RpgWorkspaceState,
        employee: CorporateEmployee,
        amountCoins: Int = state.config.siteTotemStepCoins
    ): Result<Pair<RpgWorkspaceState, String>> {
        val cleanAmount = amountCoins.coerceAtLeast(10)
        var working = ensureProfile(state, employee.id, employee.email)
        val profile = working.profileForEmployee(employee)
        if (profile.avatarCoins < cleanAmount) {
            return Result.failure(
                IllegalStateException("Недостаточно кристаллов для вклада в Тотем участка: нужно $cleanAmount 💎 (баланс: ${profile.avatarCoins} 💎)")
            )
        }

        val nowMillis = System.currentTimeMillis()
        val oldLevel = resolveUserLevel(profile.totalXp, working.config).level
        val nextPool = working.siteTotemPoolCoins + cleanAmount
        val targetPool = working.effectiveTotemTargetCoins
        val updatedProfile = profile.copy(
            totemContributedCoins = profile.totemContributedCoins + cleanAmount
        )
        working = working.copy(
            siteTotemPoolCoins = nextPool,
            profiles = working.profiles + (employee.id to updatedProfile)
        )
        val tx = XpTransaction(
            id = "xp_${nowMillis}_totem_${employee.id.take(5)}",
            employeeId = employee.id,
            employeeName = employee.shortName,
            taskTitle = "Бригадный тотем участка",
            type = XpTransactionType.TOTEM_CONTRIBUTION,
            xpDelta = 15,
            reputationDelta = 1,
            coinsDelta = -cleanAmount,
            appliedMultipliersSummary = "Пул участка: $nextPool/$targetPool 💎",
            reason = "Вклад $cleanAmount 💎 в Бригадный тотем участка",
            actorId = employee.id,
            actorName = employee.shortName,
            createdAtMillis = nowMillis
        )
        working = applyTransactionToProfile(working, employee.id, tx)
        val afterProf = working.profiles.getValue(employee.id)
        val newLevel = resolveUserLevel(afterProf.totalXp, working.config).level
        if (newLevel > oldLevel) {
            working = working.copy(
                profiles = working.profiles + (employee.id to afterProf.copy(
                    skillPointsAvailable = afterProf.skillPointsAvailable + (newLevel - oldLevel)
                ))
            )
        }

        val statusMsg = if (working.isSiteTotemActive) {
            "Бригадный тотем участка АКТИВИРОВАН ($nextPool/$targetPool 💎)! Весь участок получает +15% XP!"
        } else {
            "Внесено $cleanAmount 💎 в Тотем участка ($nextPool/$targetPool 💎). Вам начислено +15 XP и +1 репутации!"
        }
        return Result.success(working to statusMsg)
    }

    /**
     * «Ящик ЗИП инженера» (Кейс-рулетка):
     * Гарантированный приз: редкий/эпический/легендарный 3D-аватар, рамка/титул/тема, +1 SP, бустеры или джекпот 180 💎.
     */
    fun openEngineerMysteryBox(
        state: RpgWorkspaceState,
        employee: CorporateEmployee,
        deterministicSeed: String = ""
    ): Result<Pair<RpgWorkspaceState, String>> {
        val boxPrice = state.config.mysteryBoxPriceCoins.coerceAtLeast(0)
        var working = ensureProfile(state, employee.id, employee.email)
        val profile = working.profileForEmployee(employee)
        if (profile.avatarCoins < boxPrice) {
            val deficit = boxPrice - profile.avatarCoins
            return Result.failure(
                IllegalStateException("Для открытия «Ящика ЗИП инженера» нужно $boxPrice 💎 (не хватает $deficit 💎)")
            )
        }

        val nowMillis = System.currentTimeMillis()
        val seedStr = deterministicSeed.ifBlank { "${employee.id}_${profile.avatarCoins}_${working.transactions.size}_$nowMillis" }
        val roll = ((seedStr.hashCode() and 0x7FFFFFFF) % 100) + 1

        val currentLevel = resolveUserLevel(profile.totalXp, working.config).level
        val unownedAvatars = workAvatarCatalog.filter {
            it.minLevel <= currentLevel &&
                working.config.priceForAvatar(it) > 0 &&
                !isAvatarUnlocked(employee, profile, it.id, working.config)
        }
        val unownedItems = inventoryCatalog.filter {
            it.minLevel <= currentLevel &&
                working.config.priceForInventoryItem(it) > 0 &&
                it.id !in profile.inventory.ownedItemIds
        }

        val nextCoinsBase = (profile.avatarCoins - boxPrice).coerceAtLeast(0)
        var prizeDescription = ""
        var netCoinsDelta = -boxPrice
        var updatedProfile = profile.copy(avatarCoins = nextCoinsBase)

        when {
            roll <= 32 && unownedAvatars.isNotEmpty() -> {
                val wonAvatar = unownedAvatars[(seedStr.reversed().hashCode() and 0x7FFFFFFF) % unownedAvatars.size]
                updatedProfile = updatedProfile.copy(
                    avatarPresetId = wonAvatar.id,
                    customAvatarUri = "",
                    unlockedAvatarIds = (updatedProfile.unlockedAvatarIds + wonAvatar.id).distinct()
                )
                val avValue = working.config.priceForAvatar(wonAvatar)
                prizeDescription = "Выпал 3D-аватар «${wonAvatar.titleRu}» (${wonAvatar.rarity.titleRu}, ценность $avValue 💎)!"
            }
            roll <= 62 && unownedItems.isNotEmpty() -> {
                val wonItem = unownedItems[(seedStr.reversed().hashCode() and 0x7FFFFFFF) % unownedItems.size]
                val nextOwned = (updatedProfile.inventory.ownedItemIds + wonItem.id).distinct()
                val nextInv = when (wonItem.category) {
                    InventoryItemCategory.BADGE -> updatedProfile.inventory.copy(ownedItemIds = nextOwned, equippedBadgeId = wonItem.id)
                    InventoryItemCategory.AVATAR_FRAME -> updatedProfile.inventory.copy(ownedItemIds = nextOwned, equippedFrameId = wonItem.id)
                    InventoryItemCategory.TITLE -> updatedProfile.inventory.copy(ownedItemIds = nextOwned, equippedTitleId = wonItem.id)
                    InventoryItemCategory.THEME -> updatedProfile.inventory.copy(ownedItemIds = nextOwned, equippedThemeId = wonItem.id)
                }
                updatedProfile = updatedProfile.copy(inventory = nextInv)
                val itemValue = working.config.priceForInventoryItem(wonItem)
                prizeDescription = "Выпал предмет «${wonItem.nameRu}» (${wonItem.category.titleRu}, ценность $itemValue 💎)!"
            }
            roll <= 78 -> {
                updatedProfile = updatedProfile.copy(
                    skillPointsAvailable = updatedProfile.skillPointsAvailable + 1,
                    inventory = updatedProfile.inventory.copy(
                        xpBoosterCharges = updatedProfile.inventory.xpBoosterCharges + 2
                    )
                )
                prizeDescription = "Выпал редкий комплект: +1 Очко навыка (SP) и +2 заряда Энерго-бустера ×1.5 XP!"
            }
            roll <= 90 -> {
                updatedProfile = updatedProfile.copy(
                    inventory = updatedProfile.inventory.copy(
                        xpBoosterCharges = updatedProfile.inventory.xpBoosterCharges + 3,
                        streakRecoveryTokens = updatedProfile.inventory.streakRecoveryTokens + 1
                    )
                )
                prizeDescription = "Выпал комплект смены: +3 заряда Энерго-бустера ×1.5 XP и +1 Жетон страховки серии!"
            }
            else -> {
                val jackpot = (boxPrice + 80).coerceAtLeast(180)
                netCoinsDelta = jackpot - boxPrice
                updatedProfile = updatedProfile.copy(
                    avatarCoins = (nextCoinsBase + jackpot).coerceAtLeast(0)
                )
                prizeDescription = "Кристальный ДЖЕКПОТ ЗИПа: выпало +$jackpot 💎 (чистая прибыль +${jackpot - boxPrice} 💎)!"
            }
        }

        val tx = XpTransaction(
            id = "xp_${nowMillis}_zipbox_${(100..999).random()}",
            employeeId = employee.id,
            employeeName = employee.shortName,
            taskTitle = "Ящик ЗИП инженера",
            type = XpTransactionType.MYSTERY_BOX,
            xpDelta = 5,
            coinsDelta = netCoinsDelta,
            appliedMultipliersSummary = "Рулетка ЗИП • +5 XP",
            reason = "Открыт Ящик ЗИП инженера: $prizeDescription",
            actorId = employee.id,
            actorName = employee.shortName,
            createdAtMillis = nowMillis
        )
        working = working.copy(
            profiles = working.profiles + (employee.id to updatedProfile.copy(
                totalXp = updatedProfile.totalXp + 5,
                seasonXp = updatedProfile.seasonXp + 5
            )),
            transactions = (listOf(tx) + working.transactions).take(400)
        )
        return Result.success(working to "Ящик ЗИП открыт! $prizeDescription")
    }

    fun setLeaderboardPrivacy(
        state: RpgWorkspaceState,
        employeeId: String,
        privacy: LeaderboardPrivacy
    ): RpgWorkspaceState {
        val working = ensureProfile(state, employeeId)
        val prof = working.profiles.getValue(employeeId)
        return working.copy(profiles = working.profiles + (employeeId to prof.copy(leaderboardPrivacy = privacy)))
    }

    fun buildLeaderboard(
        state: RpgWorkspaceState,
        viewer: CorporateEmployee,
        employees: List<CorporateEmployee>
    ): List<LeaderboardEntry> {
        return employees.mapNotNull { emp ->
            val prof = state.profileForEmployee(emp)
            val isSelf = emp.id == viewer.id
            val isSameGroup = emp.groupId == viewer.groupId ||
                emp.groupName.equals(viewer.groupName, ignoreCase = true)
            val visible = when {
                isSelf -> true
                viewer.role.isAdminOrHead -> true
                prof.leaderboardPrivacy == LeaderboardPrivacy.HIDDEN -> false
                prof.leaderboardPrivacy == LeaderboardPrivacy.GROUP -> isSameGroup
                else -> true
            }
            if (!visible) return@mapNotNull null
            val lvl = resolveUserLevel(prof.totalXp, state.config)
            val status = resolveUserStatus(emp.role, lvl.level)
            val titleName = prof.inventory.equippedTitleId?.let { id ->
                inventoryCatalog.firstOrNull { it.id == id }?.nameRu.orEmpty()
            }.orEmpty()
            val badgeName = prof.inventory.equippedBadgeId?.let { id ->
                inventoryCatalog.firstOrNull { it.id == id }?.nameRu.orEmpty()
            }.orEmpty()
            LeaderboardEntry(
                employeeId = emp.id,
                employeeName = emp.fullName,
                role = emp.role,
                groupId = emp.groupId,
                groupName = emp.groupName,
                rankTitle = status.titleRu,
                level = lvl.level,
                prestigeLevel = prof.prestige.prestigeLevel,
                seasonXp = prof.seasonXp,
                totalXp = prof.totalXp,
                reputation = prof.reputation.score,
                streakDays = prof.streak.currentDays,
                equippedTitle = titleName,
                equippedBadgeName = badgeName,
                equippedThemeId = prof.inventory.equippedThemeId.orEmpty(),
                privacy = prof.leaderboardPrivacy
            )
        }.sortedWith(
            compareByDescending<LeaderboardEntry> { it.seasonXp }
                .thenByDescending { it.totalXp }
                .thenByDescending { it.reputation }
        )
    }

    private fun applyTransactionToProfile(
        state: RpgWorkspaceState,
        employeeId: String,
        tx: XpTransaction
    ): RpgWorkspaceState {
        val working = ensureProfile(state, employeeId)
        val profile = working.profiles.getValue(employeeId)
        val nextTotalXp = (profile.totalXp + tx.xpDelta).coerceAtLeast(0)
        val nextSeasonXp = (profile.seasonXp + tx.xpDelta).coerceAtLeast(0)
        val nextRepScore = (profile.reputation.score + tx.reputationDelta).coerceIn(0, 100)
        val nextCoins = (profile.avatarCoins + tx.coinsDelta).coerceAtLeast(0)
        val updatedRepHistory = if (tx.reputationDelta != 0) {
            (listOf(
                ReputationEntry(
                    id = "rep_${tx.id}",
                    delta = tx.reputationDelta,
                    resultingScore = nextRepScore,
                    reason = tx.reason,
                    createdAtMillis = tx.createdAtMillis
                )
            ) + profile.reputation.history).take(30)
        } else {
            profile.reputation.history
        }
        val nextProfile = profile.copy(
            totalXp = nextTotalXp,
            seasonXp = nextSeasonXp,
            avatarCoins = nextCoins,
            reputation = Reputation(score = nextRepScore, history = updatedRepHistory)
        )
        return working.copy(
            profiles = working.profiles + (employeeId to nextProfile),
            transactions = (listOf(tx) + working.transactions).take(400)
        )
    }

    private fun advanceStreak(streak: Streak, epochDay: Long): Streak {
        if (streak.lastActivityEpochDay == epochDay && streak.currentDays > 0) {
            return streak.copy(isAtRisk = false)
        }
        val nextDays = when {
            streak.lastActivityEpochDay == 0L -> 1
            epochDay - streak.lastActivityEpochDay <= 1L -> streak.currentDays + 1
            else -> 1
        }
        return streak.copy(
            currentDays = nextDays,
            bestDays = maxOf(streak.bestDays, nextDays),
            lastActivityEpochDay = epochDay,
            isAtRisk = false
        )
    }

    private fun updateQuestsForTaskApproval(
        state: RpgWorkspaceState,
        employee: CorporateEmployee,
        task: TaskDocument,
        priority: TaskPriority,
        hasPhoto: Boolean,
        firstTry: Boolean,
        currentEpochDay: Long,
        isSupervisorAction: Boolean
    ): Pair<RpgWorkspaceState, List<String>> {
        var working = ensureProfile(state, employee.id)
        var profile = working.profiles.getValue(employee.id)
        val completedIds = mutableListOf<String>()
        val nowMillis = System.currentTimeMillis()
        val weekNum = currentEpochDay / 7L

        val nextProgressList = profile.questProgress.toMutableList()
        effectiveQuestCatalog(working.config).filter { employee.role.hierarchyWeight >= it.minRoleWeight }.forEach { quest ->
            val periodKey = when (quest.cadence) {
                QuestCadence.DAILY -> "D_$currentEpochDay"
                QuestCadence.WEEKLY -> "W_$weekNum"
                QuestCadence.SEASONAL -> "S_${working.currentSeason.id}"
                QuestCadence.STORY -> "STORY"
            }
            val metricMatches = when (quest.metricType) {
                QuestMetricType.COMPLETE_TASKS -> !isSupervisorAction
                QuestMetricType.PHOTO_VERIFIED_TASKS -> !isSupervisorAction && hasPhoto
                QuestMetricType.FIRST_TRY_APPROVALS -> !isSupervisorAction && firstTry
                QuestMetricType.HIGH_OR_ABOVE_TASKS -> !isSupervisorAction && priority.weight >= TaskPriority.HIGH.weight
                QuestMetricType.SUPERVISOR_REVIEWS -> isSupervisorAction
            }
            if (!metricMatches) return@forEach

            val existingIdx = nextProgressList.indexOfFirst { it.questId == quest.id && it.periodKey == periodKey }
            val currentQp = if (existingIdx >= 0) {
                nextProgressList[existingIdx]
            } else {
                UserQuestProgress(questId = quest.id, periodKey = periodKey)
            }
            if (task.id in currentQp.countedTaskIds || currentQp.rewarded) return@forEach

            val updatedIds = currentQp.countedTaskIds + task.id
            val nextCount = updatedIds.size
            val justCompleted = nextCount >= quest.targetCount
            val updatedQp = currentQp.copy(
                countedTaskIds = updatedIds,
                currentCount = nextCount,
                completedAtMillis = if (justCompleted) nowMillis else currentQp.completedAtMillis,
                rewarded = justCompleted
            )
            if (existingIdx >= 0) nextProgressList[existingIdx] = updatedQp else nextProgressList.add(updatedQp)

            if (justCompleted) {
                completedIds.add(quest.id)
                val qTx = XpTransaction(
                    id = "xp_${nowMillis}_q_${quest.id.take(6)}",
                    employeeId = employee.id,
                    employeeName = employee.shortName,
                    taskId = task.id,
                    taskTitle = quest.titleRu,
                    type = XpTransactionType.QUEST_REWARD,
                    xpDelta = quest.xpReward,
                    reputationDelta = quest.reputationReward,
                    coinsDelta = quest.coinsReward,
                    appliedMultipliersSummary = quest.cadence.titleRu,
                    reason = "Завершён квест «${quest.titleRu}»",
                    actorId = employee.id,
                    actorName = employee.shortName,
                    idempotencyKey = "QUEST_${quest.id}_${periodKey}_${employee.id}",
                    createdAtMillis = nowMillis
                )
                working = applyTransactionToProfile(working, employee.id, qTx)
                profile = working.profiles.getValue(employee.id)
                if (quest.rewardItemId.isNotBlank() && quest.rewardItemId !in profile.inventory.ownedItemIds) {
                    profile = profile.copy(
                        inventory = profile.inventory.copy(
                            ownedItemIds = (profile.inventory.ownedItemIds + quest.rewardItemId).distinct()
                        )
                    )
                    working = working.copy(profiles = working.profiles + (employee.id to profile))
                }
            }
        }
        profile = working.profiles.getValue(employee.id).copy(questProgress = nextProgressList)
        working = working.copy(profiles = working.profiles + (employee.id to profile))
        return working to completedIds
    }

    /**
     * Полный каталог активных квестов: базовые производственные + созданные Администратором/Руководителем.
     */
    fun effectiveQuestCatalog(config: GamificationConfig): List<Quest> =
        (questCatalog + config.customQuests).distinctBy { it.id }

    /**
     * Конструктор квестов для Администратора / Руководителя: создание или обновление пользовательского квеста.
     */
    fun createOrUpdateCustomQuestByAdmin(
        state: RpgWorkspaceState,
        actor: CorporateEmployee,
        questId: String = "",
        titleRu: String,
        descriptionRu: String,
        cadence: QuestCadence,
        metricType: QuestMetricType,
        targetCount: Int,
        xpReward: Int,
        coinsReward: Int = 0,
        reputationReward: Int = 2,
        minRoleWeight: Int = CorporateRole.WORKER.hierarchyWeight
    ): Pair<RpgWorkspaceState, String> {
        if (!actor.role.isAdmin && actor.role != CorporateRole.HEAD) {
            return state to "Конструктор квестов доступен только Администратору или Руководителю участка"
        }
        val cleanTitle = titleRu.trim()
        if (cleanTitle.isBlank()) {
            return state to "Укажите название квеста"
        }
        val resolvedId = questId.trim().ifBlank { "q_custom_${System.currentTimeMillis()}" }
        val newQuest = Quest(
            id = resolvedId,
            titleRu = cleanTitle,
            descriptionRu = descriptionRu.trim().ifBlank { "Производственное задание участка: $cleanTitle" },
            cadence = cadence,
            metricType = metricType,
            targetCount = targetCount.coerceIn(1, 500),
            xpReward = xpReward.coerceIn(5, 5000),
            coinsReward = coinsReward.coerceIn(0, 2000),
            reputationReward = reputationReward.coerceIn(0, 25),
            minRoleWeight = minRoleWeight,
            isCustomAdminQuest = true
        )
        val existingList = state.config.customQuests.toMutableList()
        val idx = existingList.indexOfFirst { it.id == resolvedId }
        if (idx >= 0) {
            existingList[idx] = newQuest
        } else {
            existingList.add(0, newQuest)
        }
        val updatedState = state.copy(
            config = state.config.copy(customQuests = existingList)
        )
        return updatedState to "Квест «$cleanTitle» (${cadence.titleRu}, цель: ${newQuest.targetCount}) сохранён в каталоге участка"
    }

    /**
     * Удаление пользовательского квеста Администратором / Руководителем.
     */
    fun deleteCustomQuestByAdmin(
        state: RpgWorkspaceState,
        actor: CorporateEmployee,
        questId: String
    ): Pair<RpgWorkspaceState, String> {
        if (!actor.role.isAdmin && actor.role != CorporateRole.HEAD) {
            return state to "Удаление квестов доступно только Администратору или Руководителю участка"
        }
        val existing = state.config.customQuests.firstOrNull { it.id == questId }
            ?: return state to "Пользовательский квест не найден"
        val updatedList = state.config.customQuests.filterNot { it.id == questId }
        return state.copy(
            config = state.config.copy(customQuests = updatedList)
        ) to "Квест «${existing.titleRu}» удалён"
    }

    /**
     * Формирует полную модель персональной карты-удостоверения (RPG-паспорта сотрудника) для предпросмотра и экспорта в PNG.
     */
    fun buildPersonalRpgIdCardData(
        employee: CorporateEmployee,
        state: RpgWorkspaceState,
        organizationName: String = CorporateSeedData.DEFAULT_ORG_NAME
    ): PersonalRpgIdCardData {
        val profile = state.profileForEmployee(employee)
        val userLevel = resolveUserLevel(profile.totalXp, state.config)
        val status = resolveUserStatus(employee.role, userLevel.level)
        val service = resolveEmployeeServiceSpecialization(employee)
        val preset = resolveAvatarPresetForEmployee(employee, profile)
        val equippedTitle = inventoryCatalog
            .firstOrNull { it.id == profile.inventory.equippedTitleId }
            ?.nameRu
            ?: status.titleRu
        val equippedBadge = inventoryCatalog
            .firstOrNull { it.id == profile.inventory.equippedBadgeId }
            ?.nameRu
            ?: "Штамп ОТК / ГОСТ"
        val equippedFrame = inventoryCatalog
            .firstOrNull { it.id == profile.inventory.equippedThemeId }
            ?.nameRu
            ?: "Базовая рамка участка"

        val topSkills = profile.skills
            .filter { it.level > 0 }
            .sortedByDescending { it.level }
            .take(3)
            .mapNotNull { us ->
                val def = skillCatalog.firstOrNull { it.id == us.skillId } ?: return@mapNotNull null
                def.titleForService(service) to us.level
            }
            .ifEmpty {
                listOf(
                    "Производственная дисциплина" to 1,
                    "Технический регламент ${service.shortTitleRu}" to 1
                )
            }

        val codeSuffix = employee.id.filter { it.isLetterOrDigit() }.takeLast(4).uppercase().padStart(4, '0')
        val certCode = "ЛПДС-${service.code.take(3).uppercase()}-L${userLevel.level.toString().padStart(2, '0')}-$codeSuffix"
        val today = java.time.LocalDate.now()
        val issuedDate = "%02d.%02d.%04d".format(today.dayOfMonth, today.monthValue, today.year)

        return PersonalRpgIdCardData(
            employeeId = employee.id,
            fullName = employee.fullName.ifBlank { employee.shortName },
            shortName = employee.shortName,
            position = employee.position.ifBlank { employee.role.titleRu },
            roleTitleRu = employee.role.titleRu,
            organizationName = organizationName.ifBlank { CorporateSeedData.DEFAULT_ORG_NAME },
            siteName = employee.siteName.ifBlank { CorporateSeedData.DEFAULT_SITE_NAME },
            subdivisionName = employee.groupName.ifBlank { service.shortTitleRu },
            serviceTitleRu = service.shortTitleRu,
            level = userLevel.level,
            totalXp = profile.totalXp,
            seasonXp = profile.seasonXp,
            prestigeLevel = profile.prestige.prestigeLevel,
            prestigeTitleRu = profile.prestige.emblemTitle,
            statusRankTitleRu = status.titleRu,
            statusPerkRu = status.perkRu,
            equippedTitleRu = equippedTitle,
            equippedBadgeRu = equippedBadge,
            equippedFrameRu = equippedFrame,
            avatarPreset = preset,
            reputationScore = profile.reputation.score,
            streakDays = profile.streak.currentDays,
            coinsBalance = profile.avatarCoins,
            unlockedAchievementsCount = profile.achievements.size,
            totalAchievementsCount = achievementCatalog.size,
            topSkills = topSkills,
            certificateCode = certCode,
            issuedDateLabel = issuedDate
        )
    }

    /**
     * Автоматический расчёт дашборда «Узкие места участка» для Руководителя и Администратора:
     * - какие подразделения и категории работ чаще всего дают переносы (`carryoverCount > 0`),
     * - по каким видам задач чаще отклоняются фотоотчёты (`REJECTED` / `!rejectionReason.isNullOrBlank()`),
     * - где накапливается очередь приёмки у ИТР (`ON_REVIEW`).
     */
    fun analyzeSiteBottlenecks(
        tasks: List<TaskDocument>,
        employees: List<CorporateEmployee>,
        state: RpgWorkspaceState,
        currentEpochDay: Long
    ): SiteBottlenecksReport {
        val activeTasks = tasks.filter { it.taskStatus != TaskStatus.CANCELLED }
        val employeesById = employees.associateBy { it.id }

        val rejectionTxByTaskId = state.transactions
            .filter { it.type == XpTransactionType.REJECTION_PENALTY && it.taskId.isNotBlank() }
            .groupBy { it.taskId }

        fun isTaskRejectedOrReturned(task: TaskDocument): Boolean =
            task.taskStatus == TaskStatus.REJECTED ||
                !task.rejectionReason.isNullOrBlank() ||
                rejectionTxByTaskId.containsKey(task.id)

        fun resolveSubdivisionName(task: TaskDocument): String {
            val assigneeSub = employeesById[task.assigneeId]?.groupName?.trim().orEmpty()
            if (assigneeSub.isNotBlank()) return assigneeSub
            val groupSub = task.groupName.trim()
            if (groupSub.isNotBlank()) return groupSub
            return "Общий производственный участок"
        }

        fun isCarryoverTask(task: TaskDocument): Boolean =
            task.carryoverCount > 0L

        fun resolveCarryoverShifts(task: TaskDocument): Int =
            task.carryoverCount.toInt().coerceAtLeast(0)

        val subdivisionStats = activeTasks
            .groupBy { resolveSubdivisionName(it) }
            .map { (subName, subTasks) ->
                val carryoverTasks = subTasks.filter { isCarryoverTask(it) }
                val totalShifts = subTasks.sumOf { resolveCarryoverShifts(it) }
                val rejectedCount = subTasks.count { isTaskRejectedOrReturned(it) }
                val onReviewCount = subTasks.count { it.taskStatus == TaskStatus.ON_REVIEW }
                val overdueCount = subTasks.count {
                    !it.taskStatus.isTerminalOrDone && it.dueDateEpochDay < currentEpochDay
                }
                BottleneckSubdivisionStat(
                    subdivisionName = subName,
                    totalTasks = subTasks.size,
                    carryoverTasksCount = carryoverTasks.size,
                    totalCarryoverShifts = totalShifts,
                    rejectedOrReturnedCount = rejectedCount,
                    onReviewCount = onReviewCount,
                    overdueCount = overdueCount
                )
            }
            .sortedWith(
                compareByDescending<BottleneckSubdivisionStat> { it.totalCarryoverShifts }
                    .thenByDescending { it.rejectedOrReturnedCount }
                    .thenByDescending { it.onReviewCount }
            )

        val categoryNamesAll = activeTasks.flatMap { task ->
            val tags = task.visibleTags.map { it.trim() }.filter { it.isNotBlank() }
            if (tags.isNotEmpty()) tags else listOf(inferTaskCategoryLabel(task))
        }.distinct()

        val categoryStats = categoryNamesAll.map { category ->
            val matching = activeTasks.filter { task ->
                val tags = task.visibleTags.map { it.trim() }.filter { it.isNotBlank() }
                if (tags.isNotEmpty()) category in tags else inferTaskCategoryLabel(task) == category
            }
            val carryCount = matching.count { isCarryoverTask(it) }
            val rejTasks = matching.filter { isTaskRejectedOrReturned(it) }
            val sampleReason = rejTasks
                .mapNotNull { it.rejectionReason?.takeIf { r -> r.isNotBlank() } }
                .firstOrNull()
                ?: ""
            BottleneckCategoryStat(
                categoryName = category,
                totalTasks = matching.size,
                carryoverCount = carryCount,
                rejectionCount = rejTasks.size,
                sampleReason = sampleReason
            )
        }

        val carryoverHotspots = categoryStats
            .filter { it.carryoverCount > 0 }
            .sortedWith(compareByDescending<BottleneckCategoryStat> { it.carryoverCount }.thenByDescending { it.totalTasks })
            .take(6)

        val rejectionHotspots = categoryStats
            .filter { it.rejectionCount > 0 }
            .sortedWith(compareByDescending<BottleneckCategoryStat> { it.rejectionCount }.thenByDescending { it.totalTasks })
            .take(6)

        val reviewQueue = activeTasks
            .filter { it.taskStatus == TaskStatus.ON_REVIEW }
            .map { task ->
                val waitingDays = (currentEpochDay - task.dueDateEpochDay).coerceAtLeast(0L)
                val creatorShort = employeesById[task.creatorId]?.shortName
                val reviewer = if (!creatorShort.isNullOrBlank()) {
                    creatorShort
                } else {
                    task.approvedByName?.takeIf { it.isNotBlank() } ?: "Дежурный ИТР участка"
                }
                BottleneckReviewQueueItem(
                    taskId = task.id,
                    taskTitle = task.title,
                    subdivisionName = resolveSubdivisionName(task),
                    assigneeName = task.assigneeName.ifBlank { "Исполнитель" },
                    reviewerName = reviewer,
                    waitingDays = waitingDays,
                    priority = task.taskPriority,
                    photoCount = task.photoItems.size
                )
            }
            .sortedWith(
                compareByDescending<BottleneckReviewQueueItem> { it.waitingDays }
                    .thenByDescending { it.priority.weight }
            )

        val totalCarryoverTasks = activeTasks.count { isCarryoverTask(it) }
        val totalCarryoverShifts = activeTasks.sumOf { resolveCarryoverShifts(it) }
        val totalRejectedTasks = activeTasks.count { isTaskRejectedOrReturned(it) }
        val staleOnReviewCount = reviewQueue.count { it.waitingDays >= 1L }

        val recommendations = buildList {
            val topCarrySub = subdivisionStats.firstOrNull { it.carryoverTasksCount > 0 }
            if (topCarrySub != null) {
                add(
                    "Подразделение «${topCarrySub.subdivisionName}» имеет ${topCarrySub.carryoverTasksCount} перенесённых задач " +
                        "(${topCarrySub.carryoverRatePercent}% от плана, всего сдвигов: ${topCarrySub.totalCarryoverShifts}). " +
                        "Проверьте обеспеченность ЗИП и допуски перед выдачей сменного задания."
                )
            }
            val topRejCat = rejectionHotspots.firstOrNull()
            if (topRejCat != null) {
                val reasonSuffix = if (topRejCat.sampleReason.isNotBlank()) " Типовое замечание: «${topRejCat.sampleReason}»." else ""
                add(
                    "По категории «${topRejCat.categoryName}» зафиксировано ${topRejCat.rejectionCount} возвратов фотоотчётов.$reasonSuffix " +
                        "Рекомендуется использовать режим фотофиксации с отметками [ДО] и [ПОСЛЕ]."
                )
            }
            if (reviewQueue.isNotEmpty()) {
                val topWait = reviewQueue.first()
                add(
                    "В очереди на приёмке ИТР находится ${reviewQueue.size} задач (из них ожидают ≥1 сут.: $staleOnReviewCount). " +
                        "Дольше всего ждёт проверки: «${topWait.taskTitle}» (${topWait.assigneeName} → ${topWait.reviewerName})."
                )
            }
            if (isEmpty()) {
                add("Критических узких мест по переносам, возвратам фотоотчётов и очереди приёмки ИТР на текущий день не выявлено.")
            }
        }

        return SiteBottlenecksReport(
            totalAnalyzedTasks = activeTasks.size,
            totalCarryoverTasks = totalCarryoverTasks,
            totalCarryoverShifts = totalCarryoverShifts,
            totalRejectedTasks = totalRejectedTasks,
            totalOnReviewTasks = reviewQueue.size,
            staleOnReviewTasksCount = staleOnReviewCount,
            subdivisionStats = subdivisionStats,
            carryoverHotspotCategories = carryoverHotspots,
            rejectionHotspotCategories = rejectionHotspots,
            reviewQueueBottlenecks = reviewQueue,
            recommendations = recommendations
        )
    }

    private fun inferTaskCategoryLabel(task: TaskDocument): String {
        val text = "${task.title} ${task.description}".lowercase()
        return when {
            text.contains("шкаф") || text.contains("шу-") || text.contains("клемм") -> "Шкафы САиТМ и клеммники"
            text.contains("датчик") || text.contains("метран") || text.contains("кипиа") || text.contains("4-20") -> "КИПиА и датчики"
            text.contains("задвижк") || text.contains("мна") || text.contains("насос") || text.contains("сальник") -> "Насосные агрегаты и арматура"
            text.contains("кабел") || text.contains("эстакад") || text.contains("ввод") || text.contains("лоток") -> "Кабельные трассы и эстакады"
            text.contains("схем") || text.contains("акт") || text.contains("журнал") || text.contains("протокол") -> "Исполнительная документация"
            else -> "Общепроизводственные работы"
        }
    }

    private fun evaluateAchievements(
        state: RpgWorkspaceState,
        employee: CorporateEmployee,
        priority: TaskPriority,
        hasPhoto: Boolean,
        firstTry: Boolean
    ): Pair<RpgWorkspaceState, List<String>> {
        var working = ensureProfile(state, employee.id)
        var profile = working.profiles.getValue(employee.id)
        val unlockedNow = mutableListOf<String>()
        val nowMillis = System.currentTimeMillis()
        val alreadyOwned = profile.achievements.map { it.achievementId }.toSet()

        val approvedTxCount = working.transactions.count {
            it.employeeId == employee.id &&
                !it.isRolledBack &&
                (it.type == XpTransactionType.TASK_COMPLETION || it.type == XpTransactionType.SUPERVISOR_APPROVAL) &&
                it.xpDelta > 0
        }
        val photoTxCount = working.transactions.count {
            it.employeeId == employee.id &&
                !it.isRolledBack &&
                it.appliedMultipliersSummary.contains("Фото")
        }

        val candidates = mutableListOf<String>()
        if (approvedTxCount >= 1) candidates.add("ach_first_approved")
        if (profile.streak.currentDays >= 5) candidates.add("ach_streak_5")
        if (profile.streak.currentDays >= 10) candidates.add("ach_streak_10")
        if (profile.streak.currentDays >= 20) candidates.add("ach_streak_20")
        if (photoTxCount >= 5 || (hasPhoto && firstTry && approvedTxCount >= 5)) candidates.add("ach_photo_master")
        if (priority == TaskPriority.CRITICAL || priority == TaskPriority.EMERGENCY) candidates.add("ach_emergency_hero")
        if (profile.reputation.score >= 90) candidates.add("ach_reputation_90")
        if (profile.prestige.prestigeLevel >= 1) candidates.add("ach_prestige_1")

        candidates.filter { it !in alreadyOwned }.forEach { achId ->
            val achDef = achievementCatalog.firstOrNull { it.id == achId } ?: return@forEach
            unlockedNow.add(achId)
            val newAch = UserAchievement(
                achievementId = achId,
                unlockedAtMillis = nowMillis,
                progressNote = "Открыто"
            )
            val ownedItems = if (achDef.badgeItemId.isNotBlank()) {
                (profile.inventory.ownedItemIds + achDef.badgeItemId).distinct()
            } else {
                profile.inventory.ownedItemIds
            }
            profile = profile.copy(
                achievements = profile.achievements + newAch,
                inventory = profile.inventory.copy(ownedItemIds = ownedItems)
            )
            working = working.copy(profiles = working.profiles + (employee.id to profile))
            val achTx = XpTransaction(
                id = "xp_${nowMillis}_ach_${achId.takeLast(5)}",
                employeeId = employee.id,
                employeeName = employee.shortName,
                taskTitle = achDef.titleRu,
                type = XpTransactionType.ACHIEVEMENT_BONUS,
                xpDelta = achDef.xpReward,
                reputationDelta = 2,
                appliedMultipliersSummary = achDef.rarity.titleRu,
                reason = "Достижение «${achDef.titleRu}»",
                actorId = employee.id,
                actorName = employee.shortName,
                idempotencyKey = "ACH_${achId}_${employee.id}",
                createdAtMillis = nowMillis
            )
            working = applyTransactionToProfile(working, employee.id, achTx)
            profile = working.profiles.getValue(employee.id)
        }
        return working to unlockedNow
    }
}
