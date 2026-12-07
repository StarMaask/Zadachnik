package com.example

import com.example.data.model.CorporateEmployee
import com.example.data.model.CorporateRole
import com.example.data.model.ExportFormat
import com.example.data.model.RecurrenceRule
import com.example.data.model.ReportTemplateDocument
import com.example.data.model.ReportType
import com.example.data.model.SheetLayout
import com.example.data.model.SiteMemberDocument
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskDocument
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.repository.EzhednevnikRepository
import com.example.data.seed.CorporateSeedData
import com.example.domain.reporting.ReportDocumentGenerator
import com.example.domain.rpg.EmployeeRpgProfile
import com.example.domain.rpg.GamificationConfig
import com.example.domain.rpg.LeaderboardPrivacy
import com.example.domain.rpg.PrestigeState
import com.example.domain.rpg.RpgProgressionEngine
import com.example.domain.rpg.RpgWorkspaceState
import com.example.domain.rpg.Streak
import com.example.domain.rpg.UserSkill
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `role hierarchy permissions enforce HEAD over ITR over WORKER`() {
        val head = CorporateRole.HEAD
        val itr = CorporateRole.ITR
        val worker = CorporateRole.WORKER

        // Assignment permissions
        assertTrue(head.canAssignTo(CorporateRole.HEAD))
        assertTrue(head.canAssignTo(CorporateRole.ITR))
        assertTrue(head.canAssignTo(CorporateRole.WORKER))

        assertFalse(itr.canAssignTo(CorporateRole.HEAD))
        assertTrue(itr.canAssignTo(CorporateRole.ITR))
        assertTrue(itr.canAssignTo(CorporateRole.WORKER))

        assertFalse(worker.canAssignTo(CorporateRole.HEAD))
        assertFalse(worker.canAssignTo(CorporateRole.ITR))
        assertTrue(worker.canAssignTo(CorporateRole.WORKER))

        // Approval permissions
        assertTrue(head.canApproveReportOf(CorporateRole.ITR))
        assertTrue(head.canApproveReportOf(CorporateRole.WORKER))
        assertTrue(itr.canApproveReportOf(CorporateRole.WORKER))
        assertFalse(itr.canApproveReportOf(CorporateRole.ITR))
        assertFalse(worker.canApproveReportOf(CorporateRole.WORKER))

        // Consolidated report permissions
        assertTrue(head.canExportConsolidatedPersonnelReport())
        assertTrue(itr.canExportConsolidatedPersonnelReport())
        assertFalse(worker.canExportConsolidatedPersonnelReport())
    }

    @Test
    fun `report preview in SPLIT_SHEETS creates two distinct sheets for Plan and Report`() {
        val today = CorporateSeedData.BASE_EPOCH_DAY
        val tasks = CorporateSeedData.buildInitialTasks(userId = "test_user_1")
        val headActor = CorporateSeedData.findEmployee("emp_head_1")
        val template = CorporateSeedData.buildInitialReportTemplates(userId = "test_user_1").first()

        val preview = ReportDocumentGenerator.buildPreview(
            actor = headActor,
            template = template,
            allTasks = tasks,
            currentEpochDay = today,
            overrideLayout = SheetLayout.SPLIT_SHEETS,
            overrideFormat = ExportFormat.XLSX
        )

        assertEquals(2, preview.sheets.size)
        assertTrue(preview.sheets[0].sheetTitle.contains("План", ignoreCase = true))
        assertTrue(
            preview.sheets[1].sheetTitle.contains("Отчет", ignoreCase = true) ||
                preview.sheets[1].sheetTitle.contains("Отчёт", ignoreCase = true)
        )

        // Single-sheet mode must explicitly contain two separate sections on one sheet:
        // Section 1 = Daily Fact Report, Section 2 = Next-Day Plan
        val singleSheetPreview = ReportDocumentGenerator.buildPreview(
            actor = headActor,
            template = template,
            allTasks = tasks,
            currentEpochDay = today,
            overrideLayout = SheetLayout.SINGLE_SHEET,
            overrideFormat = ExportFormat.PDF
        )
        assertEquals(1, singleSheetPreview.sheets.size)
        assertEquals(2, singleSheetPreview.sheets[0].sections.size)
        assertTrue(singleSheetPreview.sheets[0].sections[0].bannerTitle.contains("ОТЧЁТ ЗА ТЕКУЩИЙ ДЕНЬ"))
        assertTrue(singleSheetPreview.sheets[0].sections[1].bannerTitle.contains("ПЛАН РАБОТ НА СЛЕДУЮЩИЙ ДЕНЬ"))
    }

    @Test
    fun `task volume tracking enforces 100 percent completion and reports unfinished volume`() {
        val subPartial = SubtaskItem(
            id = "sub_1",
            title = "Отгрузка песка",
            isDone = false,
            targetVolume = 100.0,
            completedVolume = 60.0,
            unit = "кг"
        )
        val encoded = subPartial.encode()
        val decoded = SubtaskItem.decode(encoded)

        assertEquals(60, decoded.progressPercent)
        assertFalse(decoded.isDone)

        val taskPartial = TaskDocument(
            id = "task_vol_1",
            userId = "u1",
            title = "Заготовка смеси",
            assigneeId = "emp_head_1",
            assigneeName = "Иванов И.И.",
            dueDateEpochDay = CorporateSeedData.BASE_EPOCH_DAY,
            subtaskItems = listOf(encoded)
        ).withUpdatedVolume(100.0, 60.0, "кг")

        assertFalse(taskPartial.isVolumeCompleted100Percent())
        assertEquals(60, taskPartial.completionPercent())
        val partialReportText = taskPartial.formatVolumeSummaryForReport()
        assertTrue(partialReportText.contains("Не до конца"))
        assertTrue(partialReportText.contains("60 из 100 кг"))

        val subDone = subPartial.copy(isDone = true, completedVolume = 100.0)
        val taskCompleted = taskPartial
            .copy(subtaskItems = listOf(subDone.encode()))
            .withUpdatedVolume(100.0, 100.0, "кг")
        assertTrue(taskCompleted.isVolumeCompleted100Percent())
        assertEquals(100, taskCompleted.completionPercent())
        assertTrue(taskCompleted.formatVolumeSummaryForReport().contains("Выполнено: 100 из 100 кг (100%)"))
    }

    @Test
    fun `report preview supports export with photos and without photos`() {
        val today = CorporateSeedData.BASE_EPOCH_DAY
        val headActor = CorporateSeedData.findEmployee("emp_head_1")
        val template = CorporateSeedData.buildInitialReportTemplates(userId = "test_user_1").first()
        val sampleTask = TaskDocument(
            id = "t_rep_1",
            userId = "test_user_1",
            title = "Монтаж кабельных лотков",
            assigneeId = headActor.id,
            assigneeName = headActor.shortName,
            groupId = headActor.groupId,
            groupName = headActor.groupName,
            dueDateEpochDay = today,
            requiresPhotoReport = true,
            minPhotoCount = 3L,
            photoItems = listOf("p1|file:///tmp/photo1.jpg|emp_head_1|Иванов|2026-11-10|55.75|Шкаф")
        ).withUpdatedVolume(50.0, 35.0, "шт")

        val previewWithPhotos = ReportDocumentGenerator.buildPreview(
            actor = headActor,
            template = template,
            allTasks = listOf(sampleTask),
            currentEpochDay = today,
            includePhotos = true
        )
        assertTrue(previewWithPhotos.includePhotos)
        assertEquals(1, previewWithPhotos.attachedPhotos.size)

        val previewWithoutPhotos = ReportDocumentGenerator.buildPreview(
            actor = headActor,
            template = template,
            allTasks = listOf(sampleTask),
            currentEpochDay = today,
            includePhotos = false
        )
        assertFalse(previewWithoutPhotos.includePhotos)
        assertTrue(previewWithoutPhotos.attachedPhotos.isEmpty())
    }

    @Test
    fun `daily report uses current date title and employee metadata encodes cleanly`() {
        val today = CorporateSeedData.BASE_EPOCH_DAY
        val dateText = ReportDocumentGenerator.formatEpochDay(today)
        val templates = CorporateSeedData.buildInitialReportTemplates(userId = "test_user_1", dateLabel = dateText)
        val firstTemplate = templates.first()

        assertEquals("Отчет за текущий день ($dateText)", firstTemplate.name)
        assertFalse(firstTemplate.name.contains("Суточный рапорт", ignoreCase = true))

        // Legacy template name normalization
        val legacyTemplate = firstTemplate.copy(name = "Суточный рапорт + План на завтра (2 листа)")
        val normalizedTitle = ReportDocumentGenerator.resolveTemplateDisplayName(legacyTemplate, today)
        assertEquals("Отчет за текущий день ($dateText)", normalizedTitle)

        // Employee metadata encoding within 100 chars for Firestore security rules
        val draftMember = com.example.data.model.SiteMemberDocument(
            id = "emp_test_1",
            memberId = "emp_test_1",
            email = "worker@site.ru",
            fullName = "Петров Пётр Петрович",
            role = "WORKER",
            position = "Электромонтажник 5 разряда",
            groupId = "grp_1",
            groupName = "ЛПДС \"Быково\"",
            personnelNumber = "ТН-0452",
            siteName = "УЭСАиТМ",
            phone = "+79991234567"
        )
        val encodedApprovedBy = draftMember.encodeApprovedByForFirestore(approverName = "Ковалёв Д.С.")
        assertTrue(encodedApprovedBy.length <= 100)

        val decodedMember = draftMember.copy(
            personnelNumber = "",
            siteName = "",
            phone = "",
            approvedByName = encodedApprovedBy
        )
        assertEquals("ТН-0452", decodedMember.effectivePersonnelNumber)
        assertEquals("УЭСАиТМ", decodedMember.effectiveSiteName)
        assertEquals("+79991234567", decodedMember.effectivePhone)

        // Updating employee card fields overwrites previous metadata cleanly
        val updatedApprovedBy = decodedMember.encodeApprovedByForFirestore(
            approverName = "Ковалёв Д.С.",
            explicitPersonnelNumber = "ТН-0999",
            explicitSiteName = "Участок №2 — ПТО",
            explicitPhone = "+79005554433"
        )
        val editedMember = decodedMember.copy(
            fullName = "Петров Пётр Сергеевич",
            position = "Мастер участка",
            personnelNumber = "ТН-0999",
            siteName = "Участок №2 — ПТО",
            phone = "+79005554433",
            approvedByName = updatedApprovedBy
        )
        val corpEmp = editedMember.toCorporateEmployee()
        assertEquals("Петров Пётр Сергеевич", corpEmp.fullName)
        assertEquals("Мастер участка", corpEmp.position)
        assertEquals("ТН-0999", corpEmp.personnelNumber)
        assertEquals("Участок №2 — ПТО", corpEmp.siteName)
        assertEquals("+79005554433", corpEmp.phone)
    }

    @Test
    fun `checklist items specify volume per item and report outputs concrete completed volume`() {
        val today = CorporateSeedData.BASE_EPOCH_DAY
        val headActor = CorporateSeedData.findEmployee("emp_head_1")
        val template = CorporateSeedData.buildInitialReportTemplates(userId = "test_user_1").first()

        val item1 = SubtaskItem.parseFromRawLine("Монтаж лотка : 50 п.м.", index = 1)
            .copy(completedVolume = 35.0, isDone = false)
        val item2 = SubtaskItem.parseFromRawLine("Установка коробок : 20 шт", index = 2)
            .copy(completedVolume = 20.0, isDone = true)

        assertEquals(50.0, item1.effectiveTargetVolume, 0.001)
        assertEquals(35.0, item1.effectiveCompletedVolume, 0.001)
        assertEquals("п.м.", item1.effectiveUnit)
        assertEquals(70, item1.progressPercent)

        assertEquals(20.0, item2.effectiveTargetVolume, 0.001)
        assertEquals(20.0, item2.effectiveCompletedVolume, 0.001)
        assertEquals("шт", item2.effectiveUnit)
        assertEquals(100, item2.progressPercent)

        val taskWithPerItemVolumes = TaskDocument(
            id = "task_per_item_vol",
            userId = "test_user_1",
            title = "Электромонтаж кабельной трассы",
            assigneeId = headActor.id,
            assigneeName = headActor.shortName,
            groupId = headActor.groupId,
            groupName = headActor.groupName,
            dueDateEpochDay = today,
            subtaskItems = listOf(item1.encode(), item2.encode())
        )

        val breakdown = taskWithPerItemVolumes.formatChecklistBreakdownForReport()
        assertEquals(2, breakdown.size)
        assertTrue(breakdown[0].contains("Монтаж лотка: выполнено 35 из 50 п.м. (70%, ост. 15 п.м.)"))
        assertTrue(breakdown[1].contains("Установка коробок: выполнено 20 из 20 шт (100%)"))

        val preview = ReportDocumentGenerator.buildPreview(
            actor = headActor,
            template = template,
            allTasks = listOf(taskWithPerItemVolumes),
            currentEpochDay = today
        )
        val factSheet = preview.sheets.last()
        assertEquals(1, factSheet.rows.size)
        val row = factSheet.rows.first()
        assertEquals(2, row.checklistBreakdown.size)
        assertTrue(row.volumeInfo.contains("35 из 50 п.м."))
        assertTrue(row.volumeInfo.contains("20 из 20 шт"))
        assertTrue(preview.summaryText.contains("Монтаж лотка: выполнено 35 из 50 п.м."))
    }

    @Test
    fun `administrator role has full permissions and checklist strips duplicate sub_vol_main item`() {
        val admin = CorporateRole.ADMIN
        assertTrue(admin.isAdmin)
        assertTrue(admin.isAdminOrHead)
        assertTrue(admin.canAssignTo(CorporateRole.ADMIN))
        assertTrue(admin.canAssignTo(CorporateRole.HEAD))
        assertTrue(admin.canAssignTo(CorporateRole.ITR))
        assertTrue(admin.canAssignTo(CorporateRole.WORKER))
        assertTrue(admin.canApproveReportOf(CorporateRole.HEAD))
        assertTrue(admin.canApproveReportOf(CorporateRole.ITR))
        assertTrue(admin.canApproveReportOf(CorporateRole.WORKER))
        assertTrue(admin.canExportConsolidatedPersonnelReport())
        assertTrue(admin.canManageTemplatesAndGroups())

        // Verify SHA-256 hash matching for root admin without storing plaintext credentials in app
        assertTrue(SiteMemberDocument.isRootAdminEmail("m241185m@gmail.com"))
        assertFalse(SiteMemberDocument.isRootAdminEmail("other@gmail.com"))

        // Verify duplicate task-title item (sub_vol_main) is stripped and total volume equals sum of real items
        val legacyDuplicate = SubtaskItem(
            id = "sub_vol_main",
            title = "защита",
            isDone = true,
            targetVolume = 10.0,
            completedVolume = 10.0,
            unit = "шт"
        ).encode()
        val realItem1 = SubtaskItem(
            id = "sub_1",
            title = "взять мешки",
            isDone = true,
            targetVolume = 150.0,
            completedVolume = 150.0,
            unit = "шт"
        ).encode()
        val realItem2 = SubtaskItem(
            id = "sub_2",
            title = "заполнить песком",
            isDone = false,
            targetVolume = 150.0,
            completedVolume = 0.0,
            unit = "шт"
        ).encode()
        val realItem3 = SubtaskItem(
            id = "sub_3",
            title = "уложить",
            isDone = false,
            targetVolume = 150.0,
            completedVolume = 0.0,
            unit = "шт"
        ).encode()

        val task = TaskDocument(
            id = "task_zashita",
            userId = "u1",
            title = "защита",
            assigneeId = "emp_1",
            assigneeName = "Maks Star",
            dueDateEpochDay = CorporateSeedData.BASE_EPOCH_DAY,
            targetVolume = 460.0,
            completedVolume = 160.0,
            subtaskItems = listOf(legacyDuplicate, realItem1, realItem2, realItem3)
        )

        val decoded = task.decodedSubtasks()
        assertEquals(3, decoded.size)
        assertFalse(decoded.any { it.title == "защита" || it.id == "sub_vol_main" })
        assertEquals(450.0, task.effectiveTargetVolume, 0.001)
        assertEquals(150.0, task.effectiveCompletedVolume, 0.001)
    }

    @Test
    fun `canonicalMemberId isolates pending user and administrator accounts even with shared device uid`() {
        val sharedFirebaseUid = "firebase_uid_shared_device_123"
        val pendingUserId = SiteMemberDocument.canonicalMemberId(sharedFirebaseUid, "starmaksai@gmail.com")
        val adminUserId = SiteMemberDocument.canonicalMemberId(sharedFirebaseUid, "m241185m@gmail.com")

        assertEquals("usr_starmaksai_gmail_com", pendingUserId)
        assertEquals("usr_m241185m_gmail_com", adminUserId)
        assertFalse(pendingUserId == adminUserId)

        val pendingMember = SiteMemberDocument(
            id = pendingUserId,
            memberId = pendingUserId,
            email = "starmaksai@gmail.com",
            fullName = "StarMaks",
            position = "Электромеханик",
            role = "PENDING",
            approvalStatus = "PENDING",
            groupId = "grp_monolith",
            groupName = "ЛПДС \"Быково\"",
            siteName = "УЭСАиТМ"
        ).let { draft ->
            draft.copy(
                approvedByName = draft.encodeApprovedByForFirestore(
                    approverName = "Заявка",
                    explicitSiteName = "УЭСАиТМ",
                    isAdminRole = false
                )
            )
        }

        assertTrue(pendingMember.isPendingRole)
        assertFalse(pendingMember.isRejected)
        assertEquals("УЭСАиТМ", pendingMember.effectiveSiteName)
        assertEquals("ЛПДС \"Быково\"", pendingMember.groupName)
    }

    @Test
    fun `home screen persona visibility restricts worker to worker mode, itr to worker and itr, and head or admin to all`() {
        val workerModes = com.example.ui.components.PersonaUiMode.allowedModesForRole(CorporateRole.WORKER)
        assertEquals(listOf(com.example.ui.components.PersonaUiMode.WORKER), workerModes)

        val itrModes = com.example.ui.components.PersonaUiMode.allowedModesForRole(CorporateRole.ITR)
        assertEquals(
            listOf(
                com.example.ui.components.PersonaUiMode.WORKER,
                com.example.ui.components.PersonaUiMode.ITR
            ),
            itrModes
        )

        val headModes = com.example.ui.components.PersonaUiMode.allowedModesForRole(CorporateRole.HEAD)
        assertEquals(
            listOf(
                com.example.ui.components.PersonaUiMode.WORKER,
                com.example.ui.components.PersonaUiMode.ITR,
                com.example.ui.components.PersonaUiMode.DIRECTOR
            ),
            headModes
        )

        val adminModes = com.example.ui.components.PersonaUiMode.allowedModesForRole(CorporateRole.ADMIN)
        assertEquals(
            listOf(
                com.example.ui.components.PersonaUiMode.WORKER,
                com.example.ui.components.PersonaUiMode.ITR,
                com.example.ui.components.PersonaUiMode.DIRECTOR
            ),
            adminModes
        )
    }

    @Test
    fun `formatEpochDay and currentDeviceEpochDay match exact LocalDate calendar day without drift`() {
        // 20769L == 2026-11-12
        val nov12Epoch = java.time.LocalDate.of(2026, 11, 12).toEpochDay()
        assertEquals(20769L, nov12Epoch)
        assertEquals("12.11.2026", ReportDocumentGenerator.formatEpochDay(nov12Epoch))

        // 20768L == 2026-11-11
        val nov11Epoch = java.time.LocalDate.of(2026, 11, 11).toEpochDay()
        assertEquals(20768L, nov11Epoch)
        assertEquals("11.11.2026", ReportDocumentGenerator.formatEpochDay(nov11Epoch))

        // Verify currentDeviceEpochDay matches formatted LocalDate.ofEpochDay
        val todayEpoch = CorporateSeedData.currentDeviceEpochDay()
        val expectedDate = java.time.LocalDate.ofEpochDay(todayEpoch)
        val expectedText = String.format(
            java.util.Locale.US,
            "%02d.%02d.%04d",
            expectedDate.dayOfMonth,
            expectedDate.monthValue,
            expectedDate.year
        )
        assertEquals(expectedText, ReportDocumentGenerator.formatEpochDay(todayEpoch))
    }

    @Test
    fun `PhotoReportItem encode and decode preserves full Base64 JPEG payload across devices`() {
        val sampleB64 = "A".repeat(28500)
        val combinedUri = "/data/user/0/com.aistudio.ezhednevnik/files/task_photos/cam_123.jpg#b64=$sampleB64"
        val item = com.example.data.model.PhotoReportItem(
            id = "ph_test_1",
            uriString = combinedUri,
            authorId = "emp_1",
            authorName = "Плиткин Д.",
            capturedAtText = "13.11 16:16",
            gpsCoords = "Участок №1 — ПГС и Инженер",
            comment = "Фотофиксация СМР #1"
        )
        val encoded = item.encode()
        val decoded = com.example.data.model.PhotoReportItem.decode(encoded)
        assertEquals("ph_test_1", decoded.id)
        assertEquals(combinedUri, decoded.uriString)
        assertTrue(decoded.uriString.contains("#b64="))
        assertEquals(sampleB64, decoded.uriString.substringAfter("#b64="))
        assertEquals("Плиткин Д.", decoded.authorName)
        assertEquals("Фотофиксация #1", decoded.comment)
        assertEquals("УЭСАиТМ", decoded.gpsCoords)

        val baseTask = com.example.data.model.TaskDocument(id = "t_rev_1", title = "Проверка ревизии")
        val revTask = baseTask.withUpdatedRevision(1700000000123L)
        assertEquals(1700000000123L, revTask.revisionTimestamp)
        assertTrue(revTask.visibleTags.none { it.startsWith("__rev__|") })
    }

    @Test
    fun `task approval hierarchy enforces ITR approves WORKER and HEAD or ADMIN approves ITR and WORKER`() {
        val workerEmp = com.example.data.model.CorporateEmployee(
            id = "emp_w1",
            fullName = "Сидоров А.В.",
            shortName = "Сидоров А.В.",
            position = "Электромонтажник",
            role = CorporateRole.WORKER,
            groupId = "grp_1",
            groupName = "ЛПДС Быково",
            siteId = "site_1",
            siteName = "УЭСАиТМ",
            supervisorId = "emp_itr1",
            phone = "+79001112233",
            email = "worker@site.ru"
        )
        val itrEmp = com.example.data.model.CorporateEmployee(
            id = "emp_itr1",
            fullName = "Плиткин Д.А.",
            shortName = "Плиткин Д.А.",
            position = "Инженер ПТО",
            role = CorporateRole.ITR,
            groupId = "grp_1",
            groupName = "ЛПДС Быково",
            siteId = "site_1",
            siteName = "УЭСАиТМ",
            supervisorId = "emp_head1",
            phone = "+79002223344",
            email = "itr@site.ru"
        )
        val headEmp = com.example.data.model.CorporateEmployee(
            id = "emp_head1",
            fullName = "Ковалёв Д.С.",
            shortName = "Ковалёв Д.С.",
            position = "Начальник участка",
            role = CorporateRole.HEAD,
            groupId = "grp_1",
            groupName = "ЛПДС Быково",
            siteId = "site_1",
            siteName = "УЭСАиТМ",
            supervisorId = null,
            phone = "+79003334455",
            email = "head@site.ru"
        )
        val adminEmp = com.example.data.model.CorporateEmployee(
            id = "emp_admin1",
            fullName = "Старшинов М.Ю.",
            shortName = "Старшинов М.Ю.",
            position = "Администратор",
            role = CorporateRole.ADMIN,
            groupId = "grp_1",
            groupName = "ЛПДС Быково",
            siteId = "site_1",
            siteName = "УЭСАиТМ",
            supervisorId = null,
            phone = "+79004445566",
            email = "admin@site.ru"
        )
        val allEmployees = listOf(workerEmp, itrEmp, headEmp, adminEmp)

        val workerTask = TaskDocument(
            id = "task_worker_1",
            userId = "u1",
            title = "Монтаж заземления",
            assigneeId = workerEmp.id,
            assigneeName = workerEmp.shortName
        )
        val itrTask = TaskDocument(
            id = "task_itr_1",
            userId = "u1",
            title = "Составить план на декабрь 2026",
            assigneeId = itrEmp.id,
            assigneeName = itrEmp.shortName
        )

        // WORKER task: approved by ITR, HEAD, ADMIN; NOT by WORKER
        assertFalse(workerTask.canBeApprovedBy(workerEmp, allEmployees))
        assertTrue(workerTask.canBeApprovedBy(itrEmp, allEmployees))
        assertTrue(workerTask.canBeApprovedBy(headEmp, allEmployees))
        assertTrue(workerTask.canBeApprovedBy(adminEmp, allEmployees))

        // ITR task: approved ONLY by HEAD or ADMIN; NOT by ITR or WORKER
        assertFalse(itrTask.canBeApprovedBy(workerEmp, allEmployees))
        assertFalse(itrTask.canBeApprovedBy(itrEmp, allEmployees))
        assertTrue(itrTask.canBeApprovedBy(headEmp, allEmployees))
        assertTrue(itrTask.canBeApprovedBy(adminEmp, allEmployees))

        // Default SiteMemberDocument has empty subdivision and site fields until selected
        val freshMember = SiteMemberDocument(id = "usr_new", memberId = "usr_new", email = "new@site.ru")
        assertEquals("", freshMember.groupName)
        assertEquals("", freshMember.effectiveSiteName)
    }

    @Test
    fun `task report notification evaluator notifies supervisor on completion with photo and suppresses self actions`() {
        val workerEmp = com.example.data.model.CorporateEmployee(
            id = "emp_w1",
            fullName = "Сидоров А.В.",
            shortName = "Сидоров А.В.",
            position = "Электромонтажник",
            role = CorporateRole.WORKER,
            groupId = "grp_1",
            groupName = "ЛПДС Быково",
            siteId = "site_1",
            siteName = "УЭСАиТМ",
            supervisorId = "emp_itr1",
            phone = "+79001112233",
            email = "worker@site.ru"
        )
        val headEmp = com.example.data.model.CorporateEmployee(
            id = "emp_head1",
            fullName = "Ковалёв Д.С.",
            shortName = "Ковалёв Д.С.",
            position = "Начальник участка",
            role = CorporateRole.HEAD,
            groupId = "grp_1",
            groupName = "ЛПДС Быково",
            siteId = "site_1",
            siteName = "УЭСАиТМ",
            supervisorId = null,
            phone = "+79003334455",
            email = "head@site.ru"
        )
        val employees = listOf(workerEmp, headEmp)

        val submittedReportTask = TaskDocument(
            id = "task_rep_notif_1",
            userId = "u1",
            title = "Монтаж шкафа",
            creatorId = headEmp.id,
            creatorName = headEmp.fullName,
            assigneeId = workerEmp.id,
            assigneeName = workerEmp.shortName,
            status = com.example.data.model.TaskStatus.ON_REVIEW.code,
            photoItems = listOf("ph1|/tmp/p1.jpg#b64=AAA|emp_w1|Сидоров А.В.|14.11 15:00|Участок|Фото шкафа"),
            historyItems = listOf(
                com.example.data.model.StatusHistoryEntry(
                    timestampText = "14.11 15:00",
                    actorName = workerEmp.shortName,
                    statusCode = com.example.data.model.TaskStatus.ON_REVIEW.code,
                    note = "Выполнено и передано на проверку"
                ).encode()
            )
        )

        // Supervisor receives notification with photo count on ON_REVIEW
        val headEval = com.example.ui.viewmodel.EzhednevnikViewModel.computePendingTaskNotifications(
            tasks = listOf(submittedReportTask),
            currentEmployee = headEmp,
            employees = employees,
            seenEventKeys = emptySet(),
            isBaselineReady = false
        )
        assertEquals(1, headEval.eventsToNotify.size)
        assertEquals(
            com.example.ui.viewmodel.EzhednevnikViewModel.TaskNotificationType.REPORT_SUBMITTED,
            headEval.eventsToNotify.first().type
        )
        assertTrue(headEval.eventsToNotify.first().title.contains("фото", ignoreCase = true))
        assertTrue(headEval.eventsToNotify.first().body.contains("Фото: 1 шт."))

        // Re-running with seen keys suppresses duplicate notification
        val headRepeatEval = com.example.ui.viewmodel.EzhednevnikViewModel.computePendingTaskNotifications(
            tasks = listOf(submittedReportTask),
            currentEmployee = headEmp,
            employees = employees,
            seenEventKeys = headEval.keysToMarkSeen,
            isBaselineReady = true
        )
        assertTrue(headRepeatEval.eventsToNotify.isEmpty())

        // Worker who submitted it does NOT get self-notification
        val workerSelfEval = com.example.ui.viewmodel.EzhednevnikViewModel.computePendingTaskNotifications(
            tasks = listOf(submittedReportTask),
            currentEmployee = workerEmp,
            employees = employees,
            seenEventKeys = emptySet(),
            isBaselineReady = true
        )
        assertTrue(workerSelfEval.eventsToNotify.isEmpty())

        // Supervisor rejects -> Worker receives rejection notification with reason
        val rejectedTask = submittedReportTask.copy(
            status = com.example.data.model.TaskStatus.REJECTED.code,
            rejectionReason = "Не видно маркировку кабеля",
            historyItems = submittedReportTask.historyItems + com.example.data.model.StatusHistoryEntry(
                timestampText = "14.11 15:10",
                actorName = headEmp.shortName,
                statusCode = com.example.data.model.TaskStatus.REJECTED.code,
                note = "Отклонено: Не видно маркировку кабеля"
            ).encode()
        )
        val workerRejectEval = com.example.ui.viewmodel.EzhednevnikViewModel.computePendingTaskNotifications(
            tasks = listOf(rejectedTask),
            currentEmployee = workerEmp,
            employees = employees,
            seenEventKeys = emptySet(),
            isBaselineReady = true
        )
        assertEquals(1, workerRejectEval.eventsToNotify.size)
        assertEquals(
            com.example.ui.viewmodel.EzhednevnikViewModel.TaskNotificationType.TASK_REJECTED,
            workerRejectEval.eventsToNotify.first().type
        )
        assertTrue(workerRejectEval.eventsToNotify.first().body.contains("Не видно маркировку кабеля"))
    }

    @Test
    fun `role updates clear sticky admin flag and report formatting matches org subdivision site and signature rules`() {
        // 1. No "прораб" anywhere in role or persona titles
        CorporateRole.entries.forEach { role ->
            assertFalse(role.titleRu.contains("прораб", ignoreCase = true))
            assertFalse(role.shortTitleRu.contains("прораб", ignoreCase = true))
            assertFalse(role.badgeDescription.contains("прораб", ignoreCase = true))
        }
        com.example.ui.components.PersonaUiMode.entries.forEach { mode ->
            assertFalse(mode.titleRu.contains("прораб", ignoreCase = true))
            assertFalse(mode.subtitleRu.contains("прораб", ignoreCase = true))
        }

        // 2. Role change WORKER <-> ITR and demoting ADMIN clears sticky adm=1
        val adminMember = SiteMemberDocument(
            id = "usr_smu",
            memberId = "usr_smu",
            email = "smu@site.ru",
            fullName = "СМЮ",
            position = "Электромеханик по САиПТО",
            role = CorporateRole.ADMIN.code,
            approvalStatus = "APPROVED",
            groupId = "grp_1",
            groupName = "ЛПДС \"Быково\"",
            siteName = "УЭСАиТМ"
        ).let { m ->
            m.copy(approvedByName = m.encodeApprovedByForFirestore(approverName = "Админ", isAdminRole = true))
        }
        assertEquals(CorporateRole.ADMIN, adminMember.parsedRoleOrNull)

        val demotedToItr = adminMember.copy(
            role = CorporateRole.ITR.code,
            approvedByName = adminMember.copy(role = CorporateRole.ITR.code)
                .encodeApprovedByForFirestore(approverName = "Админ")
        )
        assertEquals(CorporateRole.ITR, demotedToItr.parsedRoleOrNull)

        val demotedToWorker = demotedToItr.copy(
            role = CorporateRole.WORKER.code,
            approvedByName = demotedToItr.copy(role = CorporateRole.WORKER.code)
                .encodeApprovedByForFirestore(approverName = "Админ")
        )
        assertEquals(CorporateRole.WORKER, demotedToWorker.parsedRoleOrNull)

        // 3. Report org header and prepared-by signature format
        val orgHeader = ReportDocumentGenerator.formatOrgHeader(
            organizationName = "ООО «Транснефть-Балтика»",
            subdivisionName = "ЛПДС \"Быково\"",
            siteName = "УЭСАиТМ"
        )
        assertEquals("ООО «Транснефть-Балтика», ЛПДС \"Быково\", УЭСАиТМ", orgHeader)

        val itrActor = com.example.data.model.CorporateEmployee(
            id = "emp_itr",
            fullName = "Плиткин Д.А.",
            shortName = "Плиткин Д.А.",
            position = "Инженер по КИПиА",
            role = CorporateRole.ITR,
            groupId = "grp_1",
            groupName = "ЛПДС \"Быково\"",
            siteId = "site_1",
            siteName = "УЭСАиТМ",
            supervisorId = null,
            phone = "",
            email = "itr@site.ru"
        )
        val sig = ReportDocumentGenerator.formatPreparedBySignature(itrActor)
        assertEquals("____________________ (подпись), Плиткин Д.А., Инженер по КИПиА, Участок: УЭСАиТМ", sig)

        // 4. Aspect-fit bounds preserve aspect ratio for both portrait and landscape photos
        val portraitFit = ReportDocumentGenerator.computeAspectFitBounds(
            srcWidth = 900,
            srcHeight = 1600,
            frameLeft = 0f,
            frameTop = 0f,
            frameRight = 240f,
            frameBottom = 160f
        )
        val fitWidthP = portraitFit.right - portraitFit.left
        val fitHeightP = portraitFit.bottom - portraitFit.top
        assertEquals(160f, fitHeightP, 0.5f)
        assertEquals(90f, fitWidthP, 0.5f)

        val landscapeFit = ReportDocumentGenerator.computeAspectFitBounds(
            srcWidth = 1600,
            srcHeight = 900,
            frameLeft = 0f,
            frameTop = 0f,
            frameRight = 240f,
            frameBottom = 180f
        )
        val fitWidthL = landscapeFit.right - landscapeFit.left
        val fitHeightL = landscapeFit.bottom - landscapeFit.top
        assertEquals(240f, fitWidthL, 0.5f)
        assertEquals(135f, fitHeightL, 0.5f)

        // 5. ITR relevance includes workers on ITR's site and excludes workers on a different site
        val workerSameSite = com.example.data.model.CorporateEmployee(
            id = "emp_w_same",
            fullName = "СМЮ",
            shortName = "СМЮ",
            position = "Электромеханик",
            role = CorporateRole.WORKER,
            groupId = "grp_other",
            groupName = "Другое подразделение",
            siteId = "site_1",
            siteName = "УЭСАиТМ",
            supervisorId = null,
            phone = "",
            email = "w1@site.ru"
        )
        val workerOtherSite = workerSameSite.copy(
            id = "emp_w_other",
            fullName = "Другой Р.",
            shortName = "Другой Р.",
            siteName = "НПС-2"
        )
        val allEmps = listOf(itrActor, workerSameSite, workerOtherSite)

        val taskWorkerSameSite = TaskDocument(
            id = "t_same",
            title = "Монтаж датчика",
            assigneeId = workerSameSite.id,
            assigneeName = workerSameSite.fullName,
            groupId = workerSameSite.groupId,
            groupName = workerSameSite.groupName,
            geoLocation = "УЭСАиТМ"
        )
        val taskWorkerOtherSite = TaskDocument(
            id = "t_other",
            title = "Монтаж на другом объекте",
            assigneeId = workerOtherSite.id,
            assigneeName = workerOtherSite.fullName,
            groupId = workerOtherSite.groupId,
            groupName = workerOtherSite.groupName,
            geoLocation = "НПС-2"
        )
        assertTrue(taskWorkerSameSite.isRelevantToItr(itrActor, allEmps))
        assertFalse(taskWorkerOtherSite.isRelevantToItr(itrActor, allEmps))
    }

    @Test
    fun `admin sees all cross-subdivision tasks while site matching and mixed ITR-Worker tasks behave accurately`() {
        val today = CorporateSeedData.BASE_EPOCH_DAY
        val admin = CorporateEmployee(
            id = "emp_admin_1",
            fullName = "Старшинов Максим Юрьевич",
            shortName = "Старшинов М.Ю.",
            position = "Начальник",
            role = CorporateRole.ADMIN,
            groupId = "grp_uesaitm",
            groupName = "УЭСАиТМ",
            siteId = "site_bykovo",
            siteName = "ЛПДС \"Быково\"",
            supervisorId = null,
            phone = "",
            email = "admin@company.ru"
        )
        val itr = CorporateEmployee(
            id = "emp_itr_bykovo",
            fullName = "Плиткин Д.А.",
            shortName = "Плиткин Д.А.",
            position = "Инженер по КИПиА",
            role = CorporateRole.ITR,
            groupId = "grp_uesaitm",
            groupName = "УЭСАиТМ",
            siteId = "site_bykovo",
            siteName = "ЛПДС \"Быково\"",
            supervisorId = admin.id,
            phone = "",
            email = "plitkin@company.ru"
        )
        val otherItr = CorporateEmployee(
            id = "emp_itr_other_sub",
            fullName = "Соколов В.П.",
            shortName = "Соколов В.П.",
            position = "Инженер-энергетик",
            role = CorporateRole.ITR,
            groupId = "grp_energo",
            groupName = "Энергослужба",
            siteId = "site_bykovo",
            siteName = "ЛПДС \"Быково\"",
            supervisorId = admin.id,
            phone = "",
            email = "sokolov@company.ru"
        )
        val workerBykovo = CorporateEmployee(
            id = "emp_worker_bykovo",
            fullName = "СМЮ",
            shortName = "СМЮ",
            position = "Электромеханик",
            role = CorporateRole.WORKER,
            groupId = "grp_uesaitm",
            groupName = "УЭСАиТМ",
            siteId = "site_bykovo",
            siteName = "ЛПДС \"Быково\"",
            supervisorId = itr.id,
            phone = "",
            email = "smyu@company.ru"
        )
        val workerEnergo = workerBykovo.copy(
            id = "emp_worker_energo",
            fullName = "Волков А.С.",
            shortName = "Волков А.С.",
            groupId = "grp_energo",
            groupName = "Энергослужба",
            siteId = "site_bykovo",
            siteName = "ЛПДС \"Быково\"",
            supervisorId = otherItr.id,
            email = "volkov@company.ru"
        )
        val workerNps2 = workerBykovo.copy(
            id = "emp_worker_nps2",
            fullName = "Петров К.Н.",
            shortName = "Петров К.Н.",
            groupId = "grp_remote",
            groupName = "Линейный участок",
            siteId = "site_nps2",
            siteName = "НПС-2",
            supervisorId = null,
            email = "petrov@company.ru"
        )
        val allEmployees = listOf(admin, itr, otherItr, workerBykovo, workerEnergo, workerNps2)

        // 1. Task has custom zone geoLocation="УЭСАиТМ" while assignee belongs to site "ЛПДС \"Быково\""
        val taskWithZoneGeo = TaskDocument(
            id = "t_zone_geo",
            title = "Проверка датчиков давления",
            creatorId = itr.id,
            creatorName = itr.shortName,
            assigneeId = workerBykovo.id,
            assigneeName = workerBykovo.shortName,
            groupId = "grp_uesaitm",
            groupName = "УЭСАиТМ",
            siteId = "site_bykovo",
            geoLocation = "УЭСАиТМ",
            status = TaskStatus.IN_PROGRESS.code,
            dueDateEpochDay = today
        )
        val taskOtherSite = TaskDocument(
            id = "t_nps2",
            title = "Ревизия задвижки на НПС-2",
            creatorId = admin.id,
            creatorName = admin.shortName,
            assigneeId = workerNps2.id,
            assigneeName = workerNps2.shortName,
            groupId = "grp_remote",
            groupName = "Линейный участок",
            siteId = "site_nps2",
            geoLocation = "НПС-2",
            status = TaskStatus.NEW.code,
            dueDateEpochDay = today
        )
        assertTrue(taskWithZoneGeo.belongsToSite("ЛПДС \"Быково\"", "site_bykovo", allEmployees))
        assertFalse(taskOtherSite.belongsToSite("ЛПДС \"Быково\"", "site_bykovo", allEmployees))

        // 2. Mixed multi-assignee (ITR + WORKER) created by another engineer in Энергослужба
        val taskMixedAssignees = TaskDocument(
            id = "t_mixed",
            title = "Совместная наладка щита",
            creatorId = otherItr.id,
            creatorName = otherItr.shortName,
            groupId = "grp_energo",
            groupName = "Энергослужба",
            siteId = "site_bykovo",
            geoLocation = "Щитовая №2",
            status = TaskStatus.ON_REVIEW.code,
            dueDateEpochDay = today
        ).withUpdatedAssignees(
            ids = listOf(otherItr.id, workerEnergo.id),
            names = listOf(otherItr.shortName, workerEnergo.shortName)
        )
        assertTrue(taskMixedAssignees.hasWorkerAssignee(allEmployees, itr))
        assertFalse(taskMixedAssignees.canBeApprovedBy(itr, allEmployees))
        assertTrue(taskMixedAssignees.canBeApprovedBy(admin, allEmployees))
        assertTrue(taskMixedAssignees.isRelevantToItr(itr, allEmployees))

        val allTasks = listOf(taskWithZoneGeo, taskMixedAssignees, taskOtherSite)

        // 3. Statistics for ADMIN include all 3 tasks and both custom subdivisions
        val adminStats = EzhednevnikRepository.computeRoleScopedStatistics(
            actor = admin,
            allTasks = allTasks,
            customEmployees = allEmployees
        )
        assertEquals(3, adminStats.totalAssigned)
        assertTrue(adminStats.groupStats.any { it.groupName == "УЭСАиТМ" && it.totalTasks == 1 })
        assertTrue(adminStats.groupStats.any { it.groupName == "Энергослужба" && it.totalTasks == 1 })
        assertTrue(adminStats.groupStats.any { it.groupName == "Линейный участок" && it.totalTasks == 1 })

        // WORKER sees only their own assigned tasks
        val workerStats = EzhednevnikRepository.computeRoleScopedStatistics(
            actor = workerBykovo,
            allTasks = allTasks,
            customEmployees = allEmployees
        )
        assertEquals(1, workerStats.totalAssigned)

        // ITR sees tasks on their site (taskWithZoneGeo + taskMixedAssignees), excluding НПС-2
        val itrStats = EzhednevnikRepository.computeRoleScopedStatistics(
            actor = itr,
            allTasks = allTasks,
            customEmployees = allEmployees
        )
        assertEquals(2, itrStats.totalAssigned)

        // 4. Consolidated report preview for ADMIN includes all 3 cross-subdivision tasks
        val template = CorporateSeedData.buildInitialReportTemplates(userId = admin.id).first()
        val adminPreview = ReportDocumentGenerator.buildPreview(
            actor = admin,
            template = template,
            allTasks = allTasks,
            currentEpochDay = today,
            overrideLayout = SheetLayout.SINGLE_SHEET,
            overrideFormat = ExportFormat.PDF,
            allEmployees = allEmployees
        )
        val allPreviewRows = adminPreview.sheets.flatMap { it.sections }.flatMap { it.rows }
        assertTrue(allPreviewRows.any { it.taskTitle.contains("Проверка датчиков") })
        assertTrue(allPreviewRows.any { it.taskTitle.contains("Совместная наладка щита") })
        assertTrue(allPreviewRows.any { it.taskTitle.contains("Ревизия задвижки на НПС-2") })
    }

    @Test
    fun `multi-assignee subdivision matching, live name resolution, and employee update propagation`() {
        val plitkin = CorporateEmployee(
            id = "usr_plitkin",
            fullName = "Плиткин Д.А.",
            shortName = "Плиткин Д.А.",
            position = "инженер по КИПиА",
            role = CorporateRole.ITR,
            groupId = "grp_uesaitm",
            groupName = "УЭСАиТМ",
            siteId = "site_bykovo",
            siteName = "ЛПДС \"Быково\"",
            supervisorId = null,
            phone = "",
            email = "plitkin@company.ru"
        )
        val smyuOld = CorporateEmployee(
            id = "usr_starmaks",
            fullName = "StarMaks",
            shortName = "StarMaks",
            position = "Электромеханик по САиПТО",
            role = CorporateRole.ITR,
            groupId = "grp_default",
            groupName = "Основное подразделение",
            siteId = "site_bykovo",
            siteName = "ЛПДС \"Быково\"",
            supervisorId = null,
            phone = "",
            email = "starmaks@company.ru"
        )
        val smyuUpdated = smyuOld.copy(
            fullName = "СМЮ",
            shortName = "СМЮ",
            groupId = "grp_uesaitm",
            groupName = "УЭСАиТМ"
        )
        val otherSubdivisionWorker = CorporateEmployee(
            id = "usr_other",
            fullName = "Иванов И.И.",
            shortName = "Иванов И.И.",
            position = "Слесарь",
            role = CorporateRole.WORKER,
            groupId = "grp_energo",
            groupName = "Энергослужба",
            siteId = "site_bykovo",
            siteName = "ЛПДС \"Быково\"",
            supervisorId = null,
            phone = "",
            email = "ivanov@company.ru"
        )
        val updatedEmployees = listOf(plitkin, smyuUpdated, otherSubdivisionWorker)

        // Task created when assignee had outdated subdivision & old name StarMaks
        val multiAssigneeTask = TaskDocument(
            id = "task_bolgarka",
            title = "взять на работу 150-ю болгарку",
            creatorId = smyuOld.id,
            creatorName = smyuOld.fullName,
            groupId = "grp_default",
            groupName = "Основное подразделение",
            siteId = "site_bykovo",
            geoLocation = "ЛПДС \"Быково\""
        ).withUpdatedAssignees(
            ids = listOf(plitkin.id, smyuOld.id),
            names = listOf(plitkin.fullName, smyuOld.fullName)
        )

        // 1. Live display name resolves stale StarMaks -> СМЮ
        assertEquals("Плиткин Д.А., СМЮ", multiAssigneeTask.resolveDisplayAssigneeName(updatedEmployees))
        assertEquals(listOf("Плиткин Д.А.", "СМЮ"), multiAssigneeTask.resolveDisplayAssigneeNames(updatedEmployees))

        // 2. Subdivision matching finds the task in Admin/ITR brigade "УЭСАиТМ" via current employee membership
        assertFalse(multiAssigneeTask.belongsToSubdivision("УЭСАиТМ", "grp_uesaitm"))
        assertTrue(multiAssigneeTask.belongsToSubdivision("УЭСАиТМ", "grp_uesaitm", updatedEmployees))
        assertFalse(multiAssigneeTask.belongsToSubdivision("Энергослужба", "grp_energo", updatedEmployees))

        // 3. Employee update propagation updates secondary assignee & creator inside __asgn__ and fields
        val propagatedTask = multiAssigneeTask.withReplacedEmployeeDetails(
            oldEmployee = smyuOld,
            newMemberKey = smyuUpdated.id,
            newFullName = "СМЮ",
            newGroupId = "grp_uesaitm",
            newGroupName = "УЭСАиТМ"
        )
        assertNotNull(propagatedTask)
        assertEquals("Плиткин Д.А., СМЮ", propagatedTask!!.assigneeName)
        assertEquals(listOf(plitkin.id, smyuUpdated.id), propagatedTask.allAssigneeIds)
        assertEquals(listOf("Плиткин Д.А.", "СМЮ"), propagatedTask.allAssigneeNames)
        assertEquals("СМЮ", propagatedTask.creatorName)
        assertTrue(propagatedTask.revisionTimestamp > 0L)
    }

    @Test
    fun `recurrence rules generate accurate calendar epoch days and preserve visible tags`() {
        // 2026-11-16 is a Monday
        val mondayEpoch = LocalDate.of(2026, 11, 16).toEpochDay()
        val fridayEpoch = LocalDate.of(2026, 11, 20).toEpochDay()
        val saturdayEpoch = LocalDate.of(2026, 11, 21).toEpochDay()

        assertEquals(listOf(mondayEpoch), RecurrenceRule.NONE.generateOccurrenceEpochDays(mondayEpoch))

        val dailyDays = RecurrenceRule.DAILY.generateOccurrenceEpochDays(mondayEpoch)
        assertEquals(30, dailyDays.size)
        assertEquals(mondayEpoch, dailyDays.first())
        assertEquals(mondayEpoch + 29L, dailyDays.last())

        val weekdayDays = RecurrenceRule.WEEKDAYS.generateOccurrenceEpochDays(fridayEpoch)
        assertTrue(weekdayDays.isNotEmpty())
        assertEquals(fridayEpoch, weekdayDays.first())
        assertFalse(weekdayDays.any { day ->
            val dow = LocalDate.ofEpochDay(day).dayOfWeek
            dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY
        })
        assertEquals(mondayEpoch + 7L, RecurrenceRule.WEEKDAYS.nextOccurrenceEpochDay(fridayEpoch))
        assertEquals(mondayEpoch + 7L, RecurrenceRule.WEEKDAYS.nextOccurrenceEpochDay(saturdayEpoch))

        val fromSaturdayWeekdays = RecurrenceRule.WEEKDAYS.generateOccurrenceEpochDays(saturdayEpoch)
        assertEquals(mondayEpoch + 7L, fromSaturdayWeekdays.first())

        val weeklyDays = RecurrenceRule.WEEKLY.generateOccurrenceEpochDays(mondayEpoch)
        assertEquals(12, weeklyDays.size)
        assertEquals(mondayEpoch + 7L, weeklyDays[1])
        assertEquals(mondayEpoch + 77L, weeklyDays.last())

        val monthlyDays = RecurrenceRule.MONTHLY.generateOccurrenceEpochDays(mondayEpoch)
        assertEquals(6, monthlyDays.size)
        assertEquals(LocalDate.of(2026, 12, 16).toEpochDay(), monthlyDays[1])
        assertEquals(LocalDate.of(2027, 4, 16).toEpochDay(), monthlyDays.last())

        val taggedTask = TaskDocument(
            id = "task_series_1",
            title = "Планёрка в 16:00",
            tags = listOf("__asgn__|emp_1|Иванов", "Кирпичная кладка")
        ).withRecurrenceSeries(seriesId = "ser_abc123", rule = RecurrenceRule.WEEKDAYS)

        assertEquals("ser_abc123", taggedTask.recurrenceSeriesId)
        assertEquals(RecurrenceRule.WEEKDAYS, taggedTask.recurrence)
        assertEquals(listOf("Кирпичная кладка"), taggedTask.visibleTags)
        assertTrue(taggedTask.tags.any { it.startsWith("__asgn__|") })
    }

    @Test
    fun `task edit and delete permissions allow creator and ADMIN while restricting others and archived`() {
        val admin = CorporateEmployee(
            id = "usr_admin",
            fullName = "Старшинов М.Ю.",
            shortName = "Старшинов М.Ю.",
            position = "Администратор",
            role = CorporateRole.ADMIN,
            groupId = "grp_uesaitm",
            groupName = "УЭСАиТМ",
            siteId = "site_bykovo",
            siteName = "ЛПДС Быково",
            supervisorId = null,
            phone = "",
            email = "admin@company.ru"
        )
        val creatorItr = CorporateEmployee(
            id = "emp_itr_creator",
            fullName = "Плиткин Д.А.",
            shortName = "Плиткин Д.А.",
            position = "Инженер",
            role = CorporateRole.ITR,
            groupId = "grp_uesaitm",
            groupName = "УЭСАиТМ",
            siteId = "site_bykovo",
            siteName = "ЛПДС Быково",
            supervisorId = null,
            phone = "",
            email = "plitkin@company.ru"
        )
        val creatorItrCanonicalAlias = creatorItr.copy(id = "usr_plitkin_canonical")
        val otherItr = creatorItr.copy(
            id = "emp_itr_other",
            fullName = "Другой ИТР",
            shortName = "Другой ИТР",
            email = "other_itr@company.ru"
        )
        val otherHead = creatorItr.copy(
            id = "emp_head_other",
            fullName = "Руководитель",
            shortName = "Руководитель",
            role = CorporateRole.HEAD,
            email = "head@company.ru"
        )
        val assignedWorker = creatorItr.copy(
            id = "emp_worker",
            fullName = "Рабочий",
            shortName = "Рабочий",
            role = CorporateRole.WORKER,
            email = "worker@company.ru"
        )

        val task = TaskDocument(
            id = "task_edit_perm",
            title = "Проверка оборудования",
            creatorId = creatorItr.id,
            creatorName = creatorItr.fullName,
            assigneeId = assignedWorker.id,
            assigneeName = assignedWorker.fullName,
            status = TaskStatus.IN_PROGRESS.name
        )

        assertTrue(task.canBeEditedBy(admin))
        assertTrue(task.canBeDeletedBy(admin))
        assertTrue(task.canBeEditedBy(creatorItr))
        assertTrue(task.canBeDeletedBy(creatorItr))
        assertTrue(task.canBeEditedBy(creatorItrCanonicalAlias))

        assertFalse(task.canBeEditedBy(otherItr))
        assertFalse(task.canBeDeletedBy(otherItr))
        assertFalse(task.canBeEditedBy(otherHead))
        assertFalse(task.canBeDeletedBy(otherHead))
        assertFalse(task.canBeEditedBy(assignedWorker))
        assertFalse(task.canBeDeletedBy(assignedWorker))

        val archivedTask = task.copy(status = TaskStatus.ARCHIVED.name)
        assertFalse(archivedTask.canBeEditedBy(admin))
        assertFalse(archivedTask.canBeEditedBy(creatorItr))
        assertTrue(archivedTask.canBeDeletedBy(admin))
        assertTrue(archivedTask.canBeDeletedBy(creatorItr))
    }

    @Test
    fun `rpg xp calculation covers all 5 priorities including EMERGENCY, multipliers, idempotency and priority lock`() {
        val worker = CorporateSeedData.findEmployee("emp_worker_1")
        val itr = CorporateSeedData.findEmployee("emp_itr_1")
        val today = CorporateSeedData.BASE_EPOCH_DAY
        val config = GamificationConfig()

        // 1. All 5 priority base XP scale monotonically up to EMERGENCY (50)
        assertEquals(5, config.ruleFor(TaskPriority.LOW).baseXp)
        assertEquals(10, config.ruleFor(TaskPriority.MEDIUM).baseXp)
        assertEquals(20, config.ruleFor(TaskPriority.HIGH).baseXp)
        assertEquals(35, config.ruleFor(TaskPriority.CRITICAL).baseXp)
        assertEquals(50, config.ruleFor(TaskPriority.EMERGENCY).baseXp)

        // 2. Floor at 0 when massive penalty applied
        val zeroFloorProfile = EmployeeRpgProfile(employeeId = worker.id)
        val harshConfig = config.copy(overduePenaltyRate = 0.80, rejectedPenaltyRate = 0.50)
        val (flooredXp, _) = RpgProgressionEngine.calculateTaskXpBreakdown(
            priority = TaskPriority.LOW,
            config = harshConfig,
            profile = zeroFloorProfile,
            isOnTime = false,
            isOverdue = true,
            wasRejectedBefore = true
        )
        assertEquals(0, flooredXp)

        // 3. Priority-at-completion lock prevents post-completion tampering
        val emergencyTask = TaskDocument(
            id = "task_emerg_lock",
            title = "Ликвидация прорыва",
            creatorId = itr.id,
            creatorName = itr.shortName,
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            priority = TaskPriority.EMERGENCY.code,
            dueDateEpochDay = today,
            requiresPhotoReport = true,
            photoItems = listOf("ph1|/tmp/p.jpg|${worker.id}|Иванов|12:00|Участок|Фото")
        ).withLockedCompletionPriority()

        assertEquals(TaskPriority.EMERGENCY, emergencyTask.lockedPriorityAtCompletion)
        assertTrue(emergencyTask.visibleTags.none { it.startsWith("__xplock__|") })

        // Even if someone tries to mutate task.priority to LOW after completion, lockedPriorityAtCompletion preserves EMERGENCY
        val tamperedTask = emergencyTask.copy(priority = TaskPriority.LOW.code)
        val approvalRes = RpgProgressionEngine.recordTaskCompletionOrApproval(
            state = RpgWorkspaceState(config = config),
            task = tamperedTask,
            assignees = listOf(worker),
            supervisor = itr,
            currentEpochDay = today,
            isApprovalStep = true
        )
        val workerProf = approvalRes.state.profiles.getValue(worker.id)
        // Expected includes base(50+20)=70 * (1+0.2+0.1)=91 + ach_first_approved(15) + ach_emergency_hero(65) = 171
        assertTrue(workerProf.totalXp >= 91)
        assertTrue(approvalRes.unlockedAchievementIds.contains("ach_emergency_hero"))

        // 4. Idempotency: calling again with same task+type+employee must not double-grant XP
        val repeatRes = RpgProgressionEngine.recordTaskCompletionOrApproval(
            state = approvalRes.state,
            task = tamperedTask,
            assignees = listOf(worker),
            supervisor = itr,
            currentEpochDay = today,
            isApprovalStep = true
        )
        assertEquals(workerProf.totalXp, repeatRes.state.profiles.getValue(worker.id).totalXp)
    }

    @Test
    fun `rpg cancellation rollback, rejection penalty, carryover streak risk and recovery work end to end`() {
        val worker = CorporateSeedData.findEmployee("emp_worker_1")
        val itr = CorporateSeedData.findEmployee("emp_itr_1")
        val today = CorporateSeedData.BASE_EPOCH_DAY

        val task = TaskDocument(
            id = "task_rb_1",
            title = "Монтаж задвижки",
            creatorId = itr.id,
            creatorName = itr.shortName,
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            priority = TaskPriority.HIGH.code,
            dueDateEpochDay = today
        )

        // Complete task -> gains XP & quest count
        val completeRes = RpgProgressionEngine.recordTaskCompletionOrApproval(
            state = RpgWorkspaceState(),
            task = task,
            assignees = listOf(worker),
            supervisor = null,
            currentEpochDay = today,
            isApprovalStep = false
        )
        val xpAfterComplete = completeRes.state.profiles.getValue(worker.id).totalXp
        assertTrue(xpAfterComplete > 0)
        assertTrue(completeRes.state.profiles.getValue(worker.id).questProgress.any { task.id in it.countedTaskIds })

        // Cancel task -> rolls back completion XP and removes task from unrewarded quest progress
        val cancelRes = RpgProgressionEngine.rollbackTaskOnCancellationOrDelete(
            state = completeRes.state,
            task = task,
            actor = itr,
            reason = "Отмена наряда"
        )
        val rolledBackTx = cancelRes.state.transactions.first { it.taskId == task.id && it.type.code == "TASK_COMPLETION" }
        assertTrue(rolledBackTx.isRolledBack)
        assertFalse(cancelRes.state.profiles.getValue(worker.id).questProgress.any { task.id in it.countedTaskIds })

        // Carryover puts active streak at risk & reduces reputation by 2, recovery token clears risk
        var stateWithStreak = cancelRes.state.copy(
            profiles = mapOf(
                worker.id to cancelRes.state.profiles.getValue(worker.id).copy(
                    streak = Streak(currentDays = 6, bestDays = 6, lastActivityEpochDay = today - 1L, isAtRisk = false),
                    reputation = com.example.domain.rpg.Reputation(score = 60)
                )
            )
        )
        stateWithStreak = RpgProgressionEngine.processCarryoverPenalties(
            state = stateWithStreak,
            movedTasks = listOf(task),
            employees = listOf(worker, itr),
            currentEpochDay = today
        )
        val riskedProf = stateWithStreak.profiles.getValue(worker.id)
        assertTrue(riskedProf.streak.isAtRisk)
        assertEquals(58, riskedProf.reputation.score)

        val recoveredState = RpgProgressionEngine.useStreakRecovery(stateWithStreak, worker, today).getOrThrow()
        val recoveredProf = recoveredState.profiles.getValue(worker.id)
        assertFalse(recoveredProf.streak.isAtRisk)
        assertEquals(0, recoveredProf.inventory.streakRecoveryTokens)
    }

    @Test
    fun `rpg skill prerequisites, seasonal reset, prestige activation, privacy and manual RBAC enforcement`() {
        val worker = CorporateSeedData.findEmployee("emp_worker_1")
        val itr = CorporateSeedData.findEmployee("emp_itr_1")
        val head = CorporateSeedData.findEmployee("emp_head_1")

        // 1. Prerequisite & role enforcement in skill tree
        var state = RpgWorkspaceState(
            profiles = mapOf(
                worker.id to EmployeeRpgProfile(employeeId = worker.id, skillPointsAvailable = 5, totalXp = 300)
            )
        )
        // Worker cannot unlock tier-2 skill before tier-1 prerequisite
        assertTrue(RpgProgressionEngine.upgradeSkill(state, worker, "sk_prof_emergency").isFailure)
        // Worker cannot unlock ITR-only Leadership skill
        assertTrue(RpgProgressionEngine.upgradeSkill(state, worker, "sk_lead_review").isFailure)
        // Unlock tier-1 then tier-2 works
        state = RpgProgressionEngine.upgradeSkill(state, worker, "sk_phys_montage").getOrThrow()
        state = RpgProgressionEngine.upgradeSkill(state, worker, "sk_phys_cable").getOrThrow()
        assertEquals(3, state.profiles.getValue(worker.id).skillPointsAvailable)
        assertEquals(2, state.profiles.getValue(worker.id).skillPointsSpent)

        // 2. Seasonal reset refunds (spent - penalty) once per season
        state = RpgProgressionEngine.resetSkillsForSeason(state, worker).getOrThrow()
        assertEquals(3 + (2 - state.config.seasonalResetSpPenalty), state.profiles.getValue(worker.id).skillPointsAvailable)
        assertTrue(RpgProgressionEngine.resetSkillsForSeason(state, worker).isFailure)

        // 3. Manual adjustment RBAC: WORKER & ITR denied; HEAD allowed with non-blank reason
        assertTrue(RpgProgressionEngine.adjustManually(state, worker, worker, 50, 5, "Самопремия").isFailure)
        assertTrue(RpgProgressionEngine.adjustManually(state, itr, worker, 50, 5, "Бонус").isFailure)
        assertTrue(RpgProgressionEngine.adjustManually(state, head, worker, 50, 5, "   ").isFailure)
        state = RpgProgressionEngine.adjustManually(state, head, worker, 100, 10, "Премия за безаварийность").getOrThrow()
        assertEquals(400, state.profiles.getValue(worker.id).totalXp)

        // 4. Prestige requires max level; resets XP to 0 and grants permanent bonus
        val maxXp = state.config.xpRequiredForLevel(state.config.maxLevel)
        state = state.copy(
            profiles = state.profiles + (
                worker.id to state.profiles.getValue(worker.id).copy(totalXp = maxXp)
            )
        )
        state = RpgProgressionEngine.activatePrestige(state, worker).getOrThrow()
        val prestigeProf = state.profiles.getValue(worker.id)
        assertEquals(1, prestigeProf.prestige.prestigeLevel)
        assertEquals(0.05, prestigeProf.prestige.permanentXpMultiplierBonus, 0.001)
        assertTrue(prestigeProf.achievements.any { it.achievementId == "ach_prestige_1" })
        assertEquals(150, prestigeProf.totalXp)
        assertTrue(prestigeProf.totalXp < maxXp)

        // 5. Leaderboard privacy hides HIDDEN worker from peers while HEAD/ADMIN still sees
        state = RpgProgressionEngine.setLeaderboardPrivacy(state, worker.id, LeaderboardPrivacy.HIDDEN)
        val boardForItr = RpgProgressionEngine.buildLeaderboard(state, itr, listOf(worker, itr, head))
        val boardForHead = RpgProgressionEngine.buildLeaderboard(state, head, listOf(worker, itr, head))
        assertFalse(boardForItr.any { it.employeeId == worker.id })
        assertTrue(boardForHead.any { it.employeeId == worker.id })
    }

    @Test
    fun `priority distribution and gamification summary reports generate accurate previews`() {
        val today = CorporateSeedData.BASE_EPOCH_DAY
        val head = CorporateSeedData.findEmployee("emp_head_1")
        val worker = CorporateSeedData.findEmployee("emp_worker_1")
        val emergTask = TaskDocument(
            id = "t_rep_emerg",
            title = "Аварийный ремонт АВР",
            creatorId = head.id,
            creatorName = head.shortName,
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            priority = TaskPriority.EMERGENCY.code,
            status = TaskStatus.APPROVED.code,
            dueDateEpochDay = today
        )

        val prioTpl = ReportTemplateDocument(
            id = "tpl_prio_test",
            name = "Распределение по приоритетам",
            reportType = ReportType.PRIORITY_DISTRIBUTION.code,
            sheetLayout = SheetLayout.SINGLE_SHEET.code,
            exportFormat = ExportFormat.PDF.code
        )
        val prioPreview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = prioTpl,
            allTasks = listOf(emergTask),
            currentEpochDay = today
        )
        val prioRows = prioPreview.sheets.first().rows
        assertEquals(5, prioRows.size)
        assertTrue(prioRows.any { it.priorityLabel == "Аварийный" && it.taskTitle.contains("Задач: 1") })

        val rpgState = RpgProgressionEngine.recordTaskCompletionOrApproval(
            state = RpgWorkspaceState(),
            task = emergTask,
            assignees = listOf(worker),
            supervisor = head,
            currentEpochDay = today,
            isApprovalStep = true
        ).state

        val gamifTpl = ReportTemplateDocument(
            id = "tpl_gamif_test",
            name = "Сводка прогрессии и XP",
            reportType = ReportType.GAMIFICATION_SUMMARY.code,
            sheetLayout = SheetLayout.SINGLE_SHEET.code,
            exportFormat = ExportFormat.XLSX.code
        )
        val gamifPreview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = gamifTpl,
            allTasks = listOf(emergTask),
            currentEpochDay = today,
            rpgState = rpgState
        )
        assertTrue(gamifPreview.sheets.first().rows.isNotEmpty())
        assertTrue(gamifPreview.summaryText.contains("XP"))
    }

    @Test
    fun `daily report and next day plan strictly scope tasks and photos to selected day without leaking past period`() {
        val today = LocalDate.of(2026, 11, 16).toEpochDay()
        val head = CorporateSeedData.findEmployee("emp_head_1")
        val worker = CorporateSeedData.findEmployee("emp_worker_1")

        fun makePhoto(id: String, comment: String) = com.example.data.model.PhotoReportItem(
            id = id,
            uriString = "stamp://$id",
            authorId = worker.id,
            authorName = worker.shortName,
            capturedAtText = "12:00",
            gpsCoords = "Участок №1",
            comment = comment
        ).encode()

        val pastApproved3DaysAgo = TaskDocument(
            id = "t_past_13",
            title = "Составить план на декабрь (13.11)",
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            groupId = worker.groupId,
            groupName = worker.groupName,
            status = TaskStatus.APPROVED.code,
            dueDateEpochDay = today - 3L,
            photoItems = listOf(makePhoto("ph_13_1", "Фото 13.11 #1"), makePhoto("ph_13_2", "Фото 13.11 #2"))
        )
        val pastUncarried2DaysAgo = TaskDocument(
            id = "t_past_14",
            title = "Старая задача (14.11)",
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            groupId = worker.groupId,
            groupName = worker.groupName,
            status = TaskStatus.CANCELLED.code,
            dueDateEpochDay = today - 2L,
            photoItems = listOf(makePhoto("ph_14_1", "Фото 14.11 #1"))
        )
        val pastApprovedYesterday = TaskDocument(
            id = "t_past_15",
            title = "Взять болгарку (15.11)",
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            groupId = worker.groupId,
            groupName = worker.groupName,
            status = TaskStatus.APPROVED.code,
            dueDateEpochDay = today - 1L,
            photoItems = listOf(makePhoto("ph_15_1", "Фото 15.11 #1"))
        )
        val todayApproved = TaskDocument(
            id = "t_today_done",
            title = "Планёрка сегодня (16.11)",
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            groupId = worker.groupId,
            groupName = worker.groupName,
            status = TaskStatus.APPROVED.code,
            dueDateEpochDay = today,
            photoItems = listOf(makePhoto("ph_16_done", "Фото 16.11 выполнено"))
        )
        val todayInProgress = TaskDocument(
            id = "t_today_active",
            title = "Заполнение еврокубов сегодня (16.11)",
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            groupId = worker.groupId,
            groupName = worker.groupName,
            status = TaskStatus.IN_PROGRESS.code,
            dueDateEpochDay = today,
            photoItems = listOf(makePhoto("ph_16_active", "Фото 16.11 в работе"))
        ).withUpdatedVolume(12.0, 4.0, "шт")
        val tomorrowPlan = TaskDocument(
            id = "t_tomorrow_17",
            title = "План на завтра (17.11)",
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            groupId = worker.groupId,
            groupName = worker.groupName,
            status = TaskStatus.NEW.code,
            dueDateEpochDay = today + 1L
        )
        val distantFuture = TaskDocument(
            id = "t_future_21",
            title = "Дальний план (21.11)",
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            groupId = worker.groupId,
            groupName = worker.groupName,
            status = TaskStatus.NEW.code,
            dueDateEpochDay = today + 5L,
            photoItems = listOf(makePhoto("ph_21_1", "Фото 21.11"))
        )

        val allTasks = listOf(
            pastApproved3DaysAgo,
            pastUncarried2DaysAgo,
            pastApprovedYesterday,
            todayApproved,
            todayInProgress,
            tomorrowPlan,
            distantFuture
        )

        val dailyTemplate = ReportTemplateDocument(
            id = "tpl_daily",
            name = "Отчет за текущий день",
            reportType = ReportType.DAILY_REPORT.code,
            sheetLayout = SheetLayout.SINGLE_SHEET.code,
            exportFormat = ExportFormat.PDF.code
        )

        val dailyPreview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = dailyTemplate,
            allTasks = allTasks,
            currentEpochDay = today,
            overrideLayout = SheetLayout.SINGLE_SHEET,
            includePhotos = true
        )

        val sections = dailyPreview.sheets.single().sections
        assertEquals(2, sections.size)

        val factRows = sections[0].rows
        assertEquals(2, factRows.size)
        assertTrue(factRows.all { it.deadlineLabel.startsWith("16.11.2026") })
        assertFalse(factRows.any { it.taskTitle.contains("13.11") || it.taskTitle.contains("14.11") || it.taskTitle.contains("15.11") })

        val planRows = sections[1].rows
        assertEquals(2, planRows.size)
        assertTrue(planRows.any { it.taskTitle == "План на завтра (17.11)" })
        assertTrue(planRows.any { it.taskTitle == "Заполнение еврокубов сегодня (16.11)" })
        assertFalse(planRows.any { it.taskTitle.contains("21.11") || it.taskTitle.contains("14.11") })

        assertEquals(2, dailyPreview.attachedPhotos.size)
        assertTrue(dailyPreview.attachedPhotos.all { it.photo.id.startsWith("ph_16_") })

        // Verify SPLIT_SHEETS mode also isolates daily fact & photos to 16.11.2026
        val splitPreview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = dailyTemplate,
            allTasks = allTasks,
            currentEpochDay = today,
            overrideLayout = SheetLayout.SPLIT_SHEETS,
            includePhotos = true
        )
        assertEquals(2, splitPreview.sheets[1].rows.size)
        assertEquals(2, splitPreview.sheets[0].rows.size)
        assertEquals(2, splitPreview.attachedPhotos.size)

        // Selecting yesterday (15.11.2026) exports strictly yesterday's fact & photo
        val yesterdayPreview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = dailyTemplate,
            allTasks = allTasks,
            currentEpochDay = today - 1L,
            overrideLayout = SheetLayout.SINGLE_SHEET,
            includePhotos = true
        )
        val yesterdayFactRows = yesterdayPreview.sheets.single().sections[0].rows
        assertEquals(1, yesterdayFactRows.size)
        assertEquals("Взять болгарку (15.11)", yesterdayFactRows.single().taskTitle)
        assertEquals(1, yesterdayPreview.attachedPhotos.size)
        assertEquals("ph_15_1", yesterdayPreview.attachedPhotos.single().photo.id)

        // Multi-day PERIOD_REPORT still aggregates across the period
        val periodTemplate = dailyTemplate.copy(
            id = "tpl_period",
            name = "Отчёт за произвольный период",
            reportType = ReportType.PERIOD_REPORT.code
        )
        val periodPreview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = periodTemplate,
            allTasks = allTasks,
            currentEpochDay = today,
            overrideLayout = SheetLayout.SINGLE_SHEET,
            includePhotos = true
        )
        assertEquals(7, periodPreview.sheets.single().sections[0].rows.size)
        assertEquals(7, periodPreview.attachedPhotos.size)
    }

    @Test
    fun `report only, plan only, and combined 1-page modes with date and range filtering work accurately for 17_11_2026`() {
        val nov17 = LocalDate.of(2026, 11, 17).toEpochDay()
        val nov18 = nov17 + 1L
        val head = CorporateSeedData.findEmployee("emp_head_1")
        val worker = CorporateSeedData.findEmployee("emp_worker_1")

        val taskNov17WithMixedDatePhotos = TaskDocument(
            id = "t_17_mixed_photos",
            title = "Распечатать журнал для работ по распоряжению",
            creatorId = head.id,
            creatorName = head.shortName,
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            groupId = worker.groupId,
            groupName = "Бригада №1 • Монолит и ЖБК",
            geoLocation = "Участок №1 — ПГС и Инженер",
            status = TaskStatus.APPROVED.code,
            dueDateEpochDay = nov17,
            photoItems = listOf(
                com.example.data.model.PhotoReportItem(
                    id = "ph_old_13",
                    uriString = "stamp://ph_old_13",
                    authorId = worker.id,
                    authorName = worker.shortName,
                    capturedAtText = "13.11 16:16",
                    gpsCoords = "Участок №1 — ПГС и Инженер",
                    comment = "Старое фото 13.11"
                ).encode(),
                com.example.data.model.PhotoReportItem(
                    id = "ph_old_14",
                    uriString = "stamp://ph_old_14",
                    authorId = worker.id,
                    authorName = worker.shortName,
                    capturedAtText = "14.11 14:13",
                    gpsCoords = "Участок №1 — ПГС и Инженерные сети",
                    comment = "Старое фото 14.11"
                ).encode(),
                com.example.data.model.PhotoReportItem(
                    id = "ph_today_17",
                    uriString = "stamp://ph_today_17",
                    authorId = head.id,
                    authorName = head.shortName,
                    capturedAtText = "17.11 11:29",
                    gpsCoords = "Участок №1 — ПГС и Инженер",
                    comment = "Актуальное фото 17.11"
                ).encode()
            )
        )

        val taskNov17Carryover = TaskDocument(
            id = "t_17_carry",
            title = "Продолжаем заполнение еврокубов",
            creatorId = head.id,
            creatorName = head.shortName,
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            groupId = worker.groupId,
            groupName = worker.groupName,
            geoLocation = "Участок №1 — ПГС и Инженерные сети",
            status = TaskStatus.IN_PROGRESS.code,
            dueDateEpochDay = nov17
        )

        val taskNov18Planned = TaskDocument(
            id = "t_18_plan",
            title = "Плановый обход оборудования 18.11",
            creatorId = head.id,
            creatorName = head.shortName,
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            groupId = worker.groupId,
            groupName = worker.groupName,
            geoLocation = "УЭСАиТМ",
            status = TaskStatus.NEW.code,
            dueDateEpochDay = nov18
        )

        val allTasks = listOf(taskNov17WithMixedDatePhotos, taskNov17Carryover, taskNov18Planned)

        // 1. Report-only for current day (17.11.2026)
        val dailyTpl = ReportTemplateDocument(
            id = "tpl_daily_only",
            name = "Отчет за текущий день",
            reportType = ReportType.DAILY_REPORT.code,
            sheetLayout = SheetLayout.SINGLE_SHEET.code,
            exportFormat = ExportFormat.PDF.code
        )
        val reportOnlyPreview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = dailyTpl,
            allTasks = allTasks,
            currentEpochDay = nov17,
            overrideLayout = SheetLayout.SINGLE_SHEET,
            includePhotos = true,
            startEpochDay = nov17,
            endEpochDay = nov17,
            contentScope = com.example.domain.reporting.ReportContentScope.REPORT_ONLY
        )
        assertEquals(1, reportOnlyPreview.sheets.size)
        assertEquals(1, reportOnlyPreview.sheets.single().sections.size)
        val reportRows = reportOnlyPreview.sheets.single().sections.single().rows
        assertEquals(2, reportRows.size)
        assertTrue(reportRows.none { it.commentSummary.contains("Участок №1") || it.groupName.contains("Бригада №1") })
        assertTrue(reportRows.all { it.groupName == "ЛПДС \"Быково\"" })
        // Only the photo taken on 17.11 is included; 13.11 and 14.11 photos are filtered out
        assertEquals(1, reportOnlyPreview.attachedPhotos.size)
        assertEquals("ph_today_17", reportOnlyPreview.attachedPhotos.single().photo.id)
        assertFalse(reportOnlyPreview.attachedPhotos.single().photo.gpsCoords.contains("Участок №1"))

        // 2. Plan-only for next day (18.11.2026)
        val planTpl = ReportTemplateDocument(
            id = "tpl_plan_only",
            name = "План работ на следующий день",
            reportType = ReportType.NEXT_DAY_PLAN.code,
            sheetLayout = SheetLayout.SINGLE_SHEET.code,
            exportFormat = ExportFormat.PDF.code
        )
        val planOnlyPreview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = planTpl,
            allTasks = allTasks,
            currentEpochDay = nov17,
            overrideLayout = SheetLayout.SINGLE_SHEET,
            includePhotos = false,
            startEpochDay = nov18,
            endEpochDay = nov18,
            contentScope = com.example.domain.reporting.ReportContentScope.PLAN_ONLY
        )
        assertEquals(1, planOnlyPreview.sheets.size)
        assertEquals(1, planOnlyPreview.sheets.single().sections.size)
        val planOnlyRows = planOnlyPreview.sheets.single().sections.single().rows
        assertEquals(2, planOnlyRows.size)
        assertTrue(planOnlyRows.any { it.taskTitle == "Плановый обход оборудования 18.11" })
        assertTrue(planOnlyRows.any { it.taskTitle == "Продолжаем заполнение еврокубов" })
        assertTrue(planOnlyPreview.attachedPhotos.isEmpty())

        // 3. Combined daily report (17.11.2026) + next day plan (18.11.2026) on 1 page
        val combinedTpl = ReportTemplateDocument(
            id = "tpl_combined_1p",
            name = "Отчет за текущий день и план работ на следующий день (на 1 странице)",
            reportType = ReportType.COMBINED_DAILY_AND_PLAN.code,
            sheetLayout = SheetLayout.SINGLE_SHEET.code,
            exportFormat = ExportFormat.PDF.code
        )
        val combinedPreview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = combinedTpl,
            allTasks = allTasks,
            currentEpochDay = nov17,
            overrideLayout = SheetLayout.SINGLE_SHEET,
            includePhotos = true,
            startEpochDay = nov17,
            endEpochDay = nov17,
            contentScope = com.example.domain.reporting.ReportContentScope.COMBINED_REPORT_AND_PLAN
        )
        assertEquals(1, combinedPreview.sheets.size)
        assertEquals(2, combinedPreview.sheets.single().sections.size)
        assertEquals(2, combinedPreview.sheets.single().sections[0].rows.size)
        assertEquals(2, combinedPreview.sheets.single().sections[1].rows.size)
        assertEquals(1, combinedPreview.attachedPhotos.size)
    }

    @Test
    fun `task assignment and completion notifications fire reliably for assignee and creator`() {
        val head = CorporateSeedData.findEmployee("emp_head_1")
        val worker = CorporateSeedData.findEmployee("emp_worker_1")
        val assignedTask = TaskDocument(
            id = "t_notif_1",
            title = "Проверить радиосвязь на МПВ",
            creatorId = head.id,
            creatorName = head.shortName,
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            status = TaskStatus.NEW.code,
            dueDateEpochDay = CorporateSeedData.BASE_EPOCH_DAY
        )

        // Worker receives TASK_ASSIGNED even before baseline is marked ready
        val workerPending = com.example.ui.viewmodel.EzhednevnikViewModel.computePendingTaskNotifications(
            tasks = listOf(assignedTask),
            currentEmployee = worker,
            employees = CorporateSeedData.employees,
            seenEventKeys = emptySet(),
            isBaselineReady = false
        )
        assertEquals(1, workerPending.eventsToNotify.size)
        assertEquals(
            com.example.ui.viewmodel.EzhednevnikViewModel.TaskNotificationType.TASK_ASSIGNED,
            workerPending.eventsToNotify.single().type
        )

        // When worker submits report, supervisor/creator receives REPORT_SUBMITTED
        val reviewTask = assignedTask.copy(status = TaskStatus.ON_REVIEW.code)
        val headPending = com.example.ui.viewmodel.EzhednevnikViewModel.computePendingTaskNotifications(
            tasks = listOf(reviewTask),
            currentEmployee = head,
            employees = CorporateSeedData.employees,
            seenEventKeys = emptySet(),
            isBaselineReady = false
        )
        assertEquals(1, headPending.eventsToNotify.size)
        assertEquals(
            com.example.ui.viewmodel.EzhednevnikViewModel.TaskNotificationType.REPORT_SUBMITTED,
            headPending.eventsToNotify.single().type
        )
    }

    @Test
    fun `wrapTextToLines wraps long report cells across multiple lines without cutting off text`() {
        val dummyPaint = android.graphics.Paint()
        val longTaskTitle = "Распечатать журнал для работ по распоряжению и подключить пожарную сигнализацию в ССВД МНС-2"
        val wrappedTitle = ReportDocumentGenerator.wrapTextToLines(longTaskTitle, dummyPaint, 174f)
        assertTrue(wrappedTitle.size >= 2)
        assertEquals(longTaskTitle, wrappedTitle.joinToString(" "))

        val multiAssignees = "Плиткин Д.А., Старшинов М.Ю., Бойцов Д.С., Большаков В.Н., Дорохов С.Н."
        val wrappedAssignees = ReportDocumentGenerator.wrapTextToLines(multiAssignees, dummyPaint, 94f)
        assertTrue(wrappedAssignees.size >= 2)
        assertEquals(multiAssignees, wrappedAssignees.joinToString(" "))

        val longVolume = "Не до конца: 0 из 12 шт (0%, ост. 12 шт) [Чек-лист: 0/4 п.]"
        val wrappedVolume = ReportDocumentGenerator.wrapTextToLines(longVolume, dummyPaint, 148f)
        assertTrue(wrappedVolume.size >= 2)
        assertEquals(longVolume, wrappedVolume.joinToString(" "))
    }

    @Test
    fun `report orders confirmed tasks first and outputs metadata in exact Organization Subdivision Position Site order`() {
        val today = LocalDate.of(2026, 11, 17).toEpochDay()
        val head = CorporateEmployee(
            id = "emp_head_star",
            fullName = "Старшинов Максим Юрьевич",
            shortName = "Старшинов М.Ю.",
            position = "Начальник",
            role = CorporateRole.HEAD,
            groupId = "grp_1",
            groupName = "ЛПДС \"Быково\"",
            siteId = "site_1",
            siteName = "УЭСАиТМ",
            supervisorId = null,
            phone = "",
            email = "head@transneft.ru"
        )
        val worker = CorporateSeedData.findEmployee("emp_worker_1")

        // Mixed tasks: NEW first, then APPROVED, then IN_PROGRESS, then APPROVED
        val mixedTasks = listOf(
            TaskDocument(
                id = "t_unconf_new",
                title = "Отнести листы металла в кроссовую",
                assigneeId = worker.id,
                assigneeName = "Бойцов Д.С.",
                groupId = head.groupId,
                groupName = head.groupName,
                geoLocation = "УЭСАиТМ",
                status = TaskStatus.NEW.code,
                dueDateEpochDay = today
            ),
            TaskDocument(
                id = "t_conf_1",
                title = "Планерка в 16:00",
                assigneeId = worker.id,
                assigneeName = "Плиткин Д.А.",
                groupId = head.groupId,
                groupName = head.groupName,
                geoLocation = "УЭСАиТМ",
                status = TaskStatus.APPROVED.code,
                approvedByName = head.fullName,
                dueDateEpochDay = today
            ),
            TaskDocument(
                id = "t_unconf_prog",
                title = "Заполнение песком еврокубов",
                assigneeId = worker.id,
                assigneeName = "Абрамов А.А.",
                groupId = head.groupId,
                groupName = head.groupName,
                geoLocation = "УЭСАиТМ",
                status = TaskStatus.IN_PROGRESS.code,
                dueDateEpochDay = today
            ),
            TaskDocument(
                id = "t_conf_2",
                title = "Пуск МНА-2 на холостом ходу. Маскирование защит",
                assigneeId = worker.id,
                assigneeName = "Старшинов М.Ю.",
                groupId = head.groupId,
                groupName = head.groupName,
                geoLocation = "УЭСАиТМ",
                status = TaskStatus.APPROVED.code,
                approvedByName = head.fullName,
                dueDateEpochDay = today
            )
        )

        val tpl = ReportTemplateDocument(
            id = "tpl_order_test",
            name = "Отчет за текущий день",
            reportType = ReportType.DAILY_REPORT.code,
            sheetLayout = SheetLayout.SINGLE_SHEET.code,
            exportFormat = ExportFormat.PDF.code
        )

        val preview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = tpl,
            allTasks = mixedTasks,
            currentEpochDay = today,
            contentScope = com.example.domain.reporting.ReportContentScope.REPORT_ONLY,
            allEmployees = listOf(head, worker)
        )

        // 1. Metadata strictly follows: Организация, Подразделение, Должность, Участок
        assertEquals(
            "ООО «Транснефть-Балтика», ЛПДС \"Быково\", Начальник, Участок: УЭСАиТМ — Старшинов Максим Юрьевич",
            preview.preparedByLabel
        )
        assertTrue(preview.signatureBlock.first().contains("ООО «Транснефть-Балтика», ЛПДС \"Быково\", Начальник, Участок: УЭСАиТМ"))

        // 2. Confirmed reports ALWAYS come first (rows 0 and 1), uncompleted/unconfirmed come after (rows 2 and 3)
        val rows = preview.sheets.single().sections.single().rows
        assertEquals(4, rows.size)
        assertTrue(ReportDocumentGenerator.isConfirmedReportRow(rows[0]))
        assertTrue(ReportDocumentGenerator.isConfirmedReportRow(rows[1]))
        assertFalse(ReportDocumentGenerator.isConfirmedReportRow(rows[2]))
        assertFalse(ReportDocumentGenerator.isConfirmedReportRow(rows[3]))
        assertTrue(preview.summaryText.contains("ЧАСТЬ 1. ПОДТВЕРЖДЁННЫЕ ОТЧЁТЫ (2 поз.)"))
        assertTrue(preview.summaryText.contains("ЧАСТЬ 2. НЕВЫПОЛНЕННЫЕ И НЕПОДТВЕРЖДЁННЫЕ ЗАДАЧИ (2 поз.)"))
    }

    @Test
    fun `rpg automatically distributes skill experience by task work nature, handles humorous skills on rejection and adapts names for ASUTP OGE OGM OEN`() {
        val today = CorporateSeedData.BASE_EPOCH_DAY
        val asutpWorker = CorporateEmployee(
            id = "emp_asutp_1",
            fullName = "Плиткин Дмитрий Александрович",
            shortName = "Плиткин Д.А.",
            position = "Инженер по КИПиА",
            role = CorporateRole.WORKER,
            groupId = "grp_1",
            groupName = "ЛПДС \"Быково\"",
            siteId = "site_1",
            siteName = "УЭСАиТМ",
            supervisorId = null,
            phone = "",
            email = "kip@site.ru"
        )
        val head = CorporateSeedData.findEmployee("emp_head_1")

        // 1. Physical + Mental ASUTP + Documentation task automatically levels matching skill branches
        val complexAsutpTask = TaskDocument(
            id = "t_auto_skill_1",
            title = "Монтаж шкафа ССВД МНС-2, наладка ПЛК SCADA и заполнение кабельного журнала",
            description = "Взять болгарку 150мм, подключить датчик Метран 4-20мА и оформить акт поверки",
            assigneeId = asutpWorker.id,
            assigneeName = asutpWorker.shortName,
            groupId = asutpWorker.groupId,
            groupName = asutpWorker.groupName,
            geoLocation = "УЭСАиТМ",
            priority = TaskPriority.HIGH.code,
            dueDateEpochDay = today
        )

        val natures = RpgProgressionEngine.classifyTaskWorkNatures(complexAsutpTask)
        assertTrue(com.example.domain.rpg.TaskWorkNature.PHYSICAL_LABOR in natures)
        assertTrue(com.example.domain.rpg.TaskWorkNature.MENTAL_AUTOMATION_ELECTRICAL in natures)
        assertTrue(com.example.domain.rpg.TaskWorkNature.DOCUMENTATION_AND_SCHEMES in natures)

        var state = RpgWorkspaceState()
        val compRes = RpgProgressionEngine.recordTaskCompletionOrApproval(
            state = state,
            task = complexAsutpTask,
            assignees = listOf(asutpWorker),
            supervisor = head,
            currentEpochDay = today,
            isApprovalStep = true
        )
        state = compRes.state
        val profAfterGoodTask = state.profiles.getValue(asutpWorker.id)
        assertTrue("Skills should auto-advance without manual SP spend", profAfterGoodTask.skills.sumOf { it.level } >= 1)

        // 2. Poor execution (rejection & carryover) automatically advances humorous skills
        val rejectedRes = RpgProgressionEngine.recordTaskRejection(
            state = state,
            task = complexAsutpTask,
            assignees = listOf(asutpWorker),
            supervisor = head,
            reason = "Синяя изолента вместо клемм WAGO"
        )
        state = rejectedRes.state
        val profAfterReject = state.profiles.getValue(asutpWorker.id)
        assertTrue(
            "Humorous excuse skill must auto-advance on task rejection",
            (profAfterReject.skills.firstOrNull { it.skillId == "sk_irony_excuse" }?.level ?: 0) >= 1
        )

        state = RpgProgressionEngine.processCarryoverPenalties(
            state = state,
            movedTasks = listOf(complexAsutpTask),
            employees = listOf(asutpWorker, head),
            currentEpochDay = today + 1L
        )
        val profAfterCarryover = state.profiles.getValue(asutpWorker.id)
        assertTrue(
            "Humorous blame skill must auto-advance on task carryover",
            (profAfterCarryover.skills.firstOrNull { it.skillId == "sk_irony_blame" }?.level ?: 0) >= 1
        )

        // 3. Service specialization skill naming adapts across УЭСАиТМ (АСУТП), ОГЭ, ОГМ, ОЭН
        val plcSkill = RpgProgressionEngine.skillCatalog.first { it.id == "sk_mind_plc" }
        assertTrue(plcSkill.titleForService(com.example.domain.rpg.ServiceSpecialization.ASUTP_UESAITM).contains("ПЛК"))
        assertTrue(plcSkill.titleForService(com.example.domain.rpg.ServiceSpecialization.OGE).contains("РЗА"))
        assertTrue(plcSkill.titleForService(com.example.domain.rpg.ServiceSpecialization.OGM).contains("МНА"))
        assertTrue(plcSkill.titleForService(com.example.domain.rpg.ServiceSpecialization.OEN).contains("МН"))
    }

    @Test
    fun `unreported assigned tasks carry over after 23_59 and appear in fact, plan, and carryover reports`() {
        val yesterday = LocalDate.of(2026, 11, 29).toEpochDay()
        val today = yesterday + 1L
        val tomorrow = today + 1L
        val head = CorporateSeedData.findEmployee("emp_head_1")
        val worker = CorporateSeedData.findEmployee("emp_worker_1")

        // Assigned task (NEW) not reported by 23:59 yesterday
        val assignedYesterday = TaskDocument(
            id = "t_carry_assigned",
            title = "Проверка датчиков давления на МПВ",
            creatorId = head.id,
            creatorName = head.shortName,
            assigneeId = worker.id,
            assigneeName = worker.shortName,
            groupId = worker.groupId,
            groupName = worker.groupName,
            status = TaskStatus.NEW.code,
            dueDateEpochDay = yesterday,
            originalDueDateEpochDay = yesterday,
            carryoverCount = 0L
        ).withUpdatedVolume(10.0, 3.0, "шт")

        assertTrue(assignedYesterday.shouldAutoCarryOverToToday(today))
        val carriedToToday = assignedYesterday.carryOverToDay(
            targetEpochDay = today,
            timestampText = "30.11 00:01"
        )
        assertEquals(today, carriedToToday.dueDateEpochDay)
        assertEquals(yesterday, carriedToToday.originalDueDateEpochDay)
        assertEquals(1L, carriedToToday.carryoverCount)
        assertTrue(carriedToToday.revisionTimestamp > 0L)

        // Task carried over from today to tomorrow via end-of-day carryover
        val carriedToTomorrow = carriedToToday.carryOverToDay(
            targetEpochDay = tomorrow,
            timestampText = "30.11 23:59"
        )
        assertEquals(tomorrow, carriedToTomorrow.dueDateEpochDay)
        assertEquals(yesterday, carriedToTomorrow.originalDueDateEpochDay)
        assertEquals(2L, carriedToTomorrow.carryoverCount)

        // 1. Carried-over task to today appears in Today's Daily Report and Tomorrow's Plan
        val combinedTpl = ReportTemplateDocument(
            id = "tpl_combined_carry",
            name = "Отчет за текущий день и план работ на следующий день",
            reportType = ReportType.COMBINED_DAILY_AND_PLAN.code,
            sheetLayout = SheetLayout.SINGLE_SHEET.code,
            exportFormat = ExportFormat.PDF.code
        )
        val todayPreview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = combinedTpl,
            allTasks = listOf(carriedToToday),
            currentEpochDay = today,
            startEpochDay = today,
            endEpochDay = today,
            contentScope = com.example.domain.reporting.ReportContentScope.COMBINED_REPORT_AND_PLAN
        )
        val factRows = todayPreview.sheets.single().sections[0].rows
        val planRows = todayPreview.sheets.single().sections[1].rows
        assertEquals(1, factRows.size)
        assertTrue(factRows.single().carryoverInfo.contains("Перенос ×1"))
        assertEquals(1, planRows.size)
        assertEquals("ПЕРЕНОС В ПЛАН", planRows.single().rowTypeBadge)
        assertTrue(planRows.single().planVolumeLabel.contains("Остаток: 7 из 10 шт"))

        // 2. Even after task is carried over to tomorrow, it still appears in Today's Fact Report, Tomorrow's Plan, and Overdue/Carryover report
        val afterCarryPreview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = combinedTpl,
            allTasks = listOf(carriedToTomorrow),
            currentEpochDay = today,
            startEpochDay = today,
            endEpochDay = today,
            contentScope = com.example.domain.reporting.ReportContentScope.COMBINED_REPORT_AND_PLAN
        )
        assertEquals(1, afterCarryPreview.sheets.single().sections[0].rows.size)
        assertEquals(1, afterCarryPreview.sheets.single().sections[1].rows.size)
        assertEquals("ПЕРЕНОС В ПЛАН", afterCarryPreview.sheets.single().sections[1].rows.single().rowTypeBadge)

        val overdueTpl = combinedTpl.copy(
            id = "tpl_overdue_carry",
            reportType = ReportType.OVERDUE_CARRYOVER.code
        )
        val overduePreview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = overdueTpl,
            allTasks = listOf(carriedToTomorrow),
            currentEpochDay = today,
            startEpochDay = today,
            endEpochDay = today,
            contentScope = com.example.domain.reporting.ReportContentScope.REPORT_ONLY
        )
        assertEquals(1, overduePreview.sheets.single().sections.single().rows.size)

        // 3. Even if an active task from an earlier day has not yet had carryoverCount incremented,
        // it still appears in today's report (Block 1) and tomorrow's plan (Block 2)
        val rawUncarriedPreview = ReportDocumentGenerator.buildPreview(
            actor = head,
            template = combinedTpl,
            allTasks = listOf(assignedYesterday),
            currentEpochDay = today,
            startEpochDay = today,
            endEpochDay = today,
            contentScope = com.example.domain.reporting.ReportContentScope.COMBINED_REPORT_AND_PLAN
        )
        assertEquals(1, rawUncarriedPreview.sheets.single().sections[0].rows.size)
        assertTrue(rawUncarriedPreview.sheets.single().sections[0].rows.single().carryoverInfo.contains("Перенос ×1"))
        assertEquals(1, rawUncarriedPreview.sheets.single().sections[1].rows.size)
        assertEquals("ПЕРЕНОС В ПЛАН", rawUncarriedPreview.sheets.single().sections[1].rows.single().rowTypeBadge)
    }

    @Test
    fun `task time range formatting supports start and end time as well as single deadline`() {
        val rangeVal = TaskDocument.formatTimeRangeValue("08:00", "17:30")
        assertEquals("08:00–17:30", rangeVal)
        assertTrue("Firestore rule requires deadlineTime <= 16 chars", rangeVal.length <= 16)

        val rangeTask = TaskDocument(
            id = "task_range_1",
            title = "Монтаж шкафа управления",
            deadlineTime = rangeVal
        )
        assertEquals("08:00", rangeTask.parsedStartTime)
        assertEquals("17:30", rangeTask.parsedEndTime)
        assertEquals("с 08:00 до 17:30", rangeTask.formattedTimeLabel())

        val deadlineOnlyVal = TaskDocument.formatTimeRangeValue("", "18:00")
        assertEquals("18:00", deadlineOnlyVal)
        val deadlineOnlyTask = rangeTask.copy(deadlineTime = deadlineOnlyVal)
        assertEquals("", deadlineOnlyTask.parsedStartTime)
        assertEquals("18:00", deadlineOnlyTask.parsedEndTime)
        assertEquals("до 18:00", deadlineOnlyTask.formattedTimeLabel())
    }

    @Test
    fun `multi-device report submission ON_REVIEW and approval APPROVED sync accurately across devices`() {
        val baseTask = TaskDocument(
            id = "task_sync_approval_1",
            title = "Проверка обогрева шкафов",
            status = TaskStatus.IN_PROGRESS.code,
            assigneeId = "emp_w1",
            assigneeName = "Плиткин Д.А."
        ).withUpdatedRevision(1_000L)

        // 1. Worker submits report (ON_REVIEW) to cloud at t=1500, while supervisor's phone had a local carryover bump at t=2000
        val remoteSubmittedOnReview = baseTask.copy(
            status = TaskStatus.ON_REVIEW.code,
            photoItems = listOf("ph1|/tmp/p1.jpg|emp_w1|Плиткин Д.А.|30.11 16:00|УЭСАиТМ|Фото #1")
        ).withUpdatedRevision(1_500L)
        val localStaleInProgressWithLaterCarryoverRev = baseTask.copy(
            status = TaskStatus.IN_PROGRESS.code,
            carryoverCount = 1L
        ).withUpdatedRevision(2_000L)

        val mergedForSupervisor = com.example.ui.viewmodel.EzhednevnikViewModel.resolveMergedTaskRevision(
            remoteTask = remoteSubmittedOnReview,
            localTask = localStaleInProgressWithLaterCarryoverRev,
            isLocalPendingCloudSync = false,
            mergedPhotos = remoteSubmittedOnReview.photoItems
        )
        assertEquals(TaskStatus.ON_REVIEW, mergedForSupervisor.taskStatus)
        assertEquals(1, mergedForSupervisor.photoItems.size)

        // 2. Supervisor approves task (APPROVED) in cloud. Even if worker's local task had a slightly higher clock timestamp,
        // the worker's device (with isLocalPendingCloudSync = false) immediately transitions from ON_REVIEW to APPROVED.
        val remoteApproved = remoteSubmittedOnReview.copy(
            status = TaskStatus.APPROVED.code,
            rejectionReason = null
        ).withUpdatedRevision(2_500L)
        val workerLocalOnReviewWithClockSkew = remoteSubmittedOnReview.copy(
            status = TaskStatus.ON_REVIEW.code
        ).withUpdatedRevision(3_000L)

        val mergedForWorker = com.example.ui.viewmodel.EzhednevnikViewModel.resolveMergedTaskRevision(
            remoteTask = remoteApproved,
            localTask = workerLocalOnReviewWithClockSkew,
            isLocalPendingCloudSync = false,
            mergedPhotos = remoteApproved.photoItems
        )
        assertEquals(TaskStatus.APPROVED, mergedForWorker.taskStatus)

        // 3. Supervisor rejects task (REJECTED) in cloud -> worker's device transitions from ON_REVIEW to REJECTED
        val remoteRejected = remoteSubmittedOnReview.copy(
            status = TaskStatus.REJECTED.code,
            rejectionReason = "Добавить фото клеммника"
        ).withUpdatedRevision(2_600L)

        val mergedRejectedForWorker = com.example.ui.viewmodel.EzhednevnikViewModel.resolveMergedTaskRevision(
            remoteTask = remoteRejected,
            localTask = workerLocalOnReviewWithClockSkew,
            isLocalPendingCloudSync = false,
            mergedPhotos = remoteRejected.photoItems
        )
        assertEquals(TaskStatus.REJECTED, mergedRejectedForWorker.taskStatus)
        assertEquals("Добавить фото клеммника", mergedRejectedForWorker.rejectionReason)
    }

    @Test
    fun `rpg tab is a dedicated destination and reaching level 3 unlocks brief site personnel statistics for workers and itr`() {
        // 1. Dedicated Progress (RPG & Rating) tab and unified Reports tab exist in MainNavDestination
        val rpgTab = com.example.ui.screens.MainNavDestination.RPG
        assertEquals("rpg", rpgTab.route)
        assertEquals("Прогресс", rpgTab.titleRu)
        assertEquals("Отчеты", com.example.ui.screens.MainNavDestination.STATS.titleRu)

        val workerSameSite = CorporateEmployee(
            id = "emp_w_uesaitm",
            fullName = "Дорохов Сергей Николаевич",
            shortName = "Дорохов С.Н.",
            position = "Электромеханик",
            role = CorporateRole.WORKER,
            groupId = "grp_1",
            groupName = "ЛПДС \"Быково\"",
            siteId = "site_1",
            siteName = "УЭСАиТМ",
            supervisorId = "emp_itr_uesaitm",
            phone = "",
            email = "dorohov@site.ru"
        )
        val itrSameSite = CorporateEmployee(
            id = "emp_itr_uesaitm",
            fullName = "Плиткин Дмитрий Александрович",
            shortName = "Плиткин Д.А.",
            position = "инженер по КИПиА",
            role = CorporateRole.ITR,
            groupId = "grp_1",
            groupName = "ЛПДС \"Быково\"",
            siteId = "site_1",
            siteName = "УЭСАиТМ",
            supervisorId = null,
            phone = "",
            email = "plitkin@site.ru"
        )
        val workerOtherSite = workerSameSite.copy(
            id = "emp_w_nps2",
            fullName = "Петров К.Н.",
            shortName = "Петров К.Н.",
            siteName = "НПС-2",
            email = "petrov@site.ru"
        )
        val allEmployees = listOf(workerSameSite, itrSameSite, workerOtherSite)

        val config = GamificationConfig()
        val level3MinXp = config.xpRequiredForLevel(3)

        // 2. At Level 1 / Level 2 (below Level 3), Worker and ITR only see themselves
        val lowLevelState = RpgWorkspaceState(
            config = config,
            profiles = mapOf(
                workerSameSite.id to EmployeeRpgProfile(employeeId = workerSameSite.id, totalXp = level3MinXp - 10),
                itrSameSite.id to EmployeeRpgProfile(employeeId = itrSameSite.id, totalXp = 20)
            )
        )
        assertFalse(RpgProgressionEngine.hasUnlockedSitePersonnelBriefStats(workerSameSite, lowLevelState))
        assertFalse(RpgProgressionEngine.hasUnlockedSitePersonnelBriefStats(itrSameSite, lowLevelState))
        assertEquals(
            listOf(workerSameSite.id),
            RpgProgressionEngine.resolveSitePersonnelForBriefStats(workerSameSite, allEmployees, lowLevelState).map { it.id }
        )
        assertEquals(
            listOf(itrSameSite.id),
            RpgProgressionEngine.resolveSitePersonnelForBriefStats(itrSameSite, allEmployees, lowLevelState).map { it.id }
        )

        // 3. Upon reaching Level 3+, both Worker and ITR unlock brief statistics for personnel on their site (УЭСАиТМ), excluding НПС-2
        val level3PlusState = RpgWorkspaceState(
            config = config,
            profiles = mapOf(
                workerSameSite.id to EmployeeRpgProfile(employeeId = workerSameSite.id, totalXp = level3MinXp),
                itrSameSite.id to EmployeeRpgProfile(employeeId = itrSameSite.id, totalXp = 887, seasonXp = 887, skillPointsAvailable = 5)
            )
        )
        assertTrue(RpgProgressionEngine.hasUnlockedSitePersonnelBriefStats(workerSameSite, level3PlusState))
        assertTrue(RpgProgressionEngine.hasUnlockedSitePersonnelBriefStats(itrSameSite, level3PlusState))

        val workerSitePersonnel = RpgProgressionEngine.resolveSitePersonnelForBriefStats(
            viewer = workerSameSite,
            availableEmployees = allEmployees,
            state = level3PlusState
        )
        assertEquals(setOf(workerSameSite.id, itrSameSite.id), workerSitePersonnel.map { it.id }.toSet())
        assertFalse(workerSitePersonnel.any { it.id == workerOtherSite.id })

        val itrSitePersonnel = RpgProgressionEngine.resolveSitePersonnelForBriefStats(
            viewer = itrSameSite,
            availableEmployees = allEmployees,
            state = level3PlusState
        )
        assertEquals(setOf(workerSameSite.id, itrSameSite.id), itrSitePersonnel.map { it.id }.toSet())
        assertFalse(itrSitePersonnel.any { it.id == workerOtherSite.id })

        // Verify Plitkin at 887 XP resolves to Level 5 ("Старший ИТР", "Расширенная координация участка") matching the screenshot
        val plitkinLevel = RpgProgressionEngine.resolveUserLevel(887, config)
        val plitkinStatus = RpgProgressionEngine.resolveUserStatus(CorporateRole.ITR, plitkinLevel.level)
        assertEquals(5, plitkinLevel.level)
        assertEquals(1269, plitkinLevel.nextLevelXp)
        assertEquals("Старший ИТР", plitkinStatus.titleRu)
        assertEquals("Расширенная координация участка", plitkinStatus.perkRu)

        // 4. Verify 24 funny work-specific preset avatars and custom photo persistence
        assertEquals(24, RpgProgressionEngine.workAvatarCatalog.size)
        val afterPreset = RpgProgressionEngine.setEmployeeAvatar(
            state = level3PlusState,
            employeeId = itrSameSite.id,
            avatarPresetId = "av_metran_tamer",
            customAvatarUri = "/data/user/0/com.example/files/avatars/avatar_plitkin.jpg",
            email = itrSameSite.email
        )
        val updatedProfile = afterPreset.profileForEmployee(itrSameSite)
        assertEquals("av_metran_tamer", updatedProfile.avatarPresetId)
        assertEquals("/data/user/0/com.example/files/avatars/avatar_plitkin.jpg", updatedProfile.customAvatarUri)
        assertEquals(
            "Укротитель Метрана 4–20 мА",
            RpgProgressionEngine.resolveAvatarPresetForEmployee(itrSameSite, updatedProfile).titleRu
        )

        val mergedState = com.example.data.local.LocalWorkspaceStore.mergeRpgWorkspaceStates(afterPreset, level3PlusState)
        val restoredProfile = mergedState.profileForEmployee(itrSameSite)
        assertEquals("av_metran_tamer", restoredProfile.avatarPresetId)
        assertEquals("/data/user/0/com.example/files/avatars/avatar_plitkin.jpg", restoredProfile.customAvatarUri)

        // 5. Verify all 24 avatars have distinct visual styles without "Аниме"/"Фэнтези" label prefixes and tiered shop prices
        val distinctStyles = RpgProgressionEngine.workAvatarCatalog.map { it.visualStyle }.toSet()
        assertEquals(24, distinctStyles.size)
        assertTrue(RpgProgressionEngine.workAvatarCatalog.none {
            it.visualStyle.badgeRu.contains("Аниме", ignoreCase = true) ||
                it.visualStyle.badgeRu.contains("Фэнтези", ignoreCase = true) ||
                it.visualStyle.badgeRu.contains("Фентези", ignoreCase = true)
        })
        val freeStarters = RpgProgressionEngine.workAvatarCatalog.filter { it.priceCoins == 0 }
        assertEquals(4, freeStarters.size)

        // 6. Verify task difficulty coin drop chance and avatar shop purchase flow
        val (emergencyCoins, emergencyChancePct) = RpgProgressionEngine.rollTaskCoinDrop(
            priority = TaskPriority.EMERGENCY,
            config = config,
            isOnTime = true,
            isEarly = false,
            hasCleanPhoto = true,
            firstTry = true,
            taskSeed = "task_emerg_coin_1"
        )
        assertEquals(100, emergencyChancePct)
        assertTrue(emergencyCoins in 140..200)

        // Purchasing a locked avatar deducts crystals and unlocks it; insufficient crystals prevents purchase
        val lockedEpicPreset = RpgProgressionEngine.workAvatarCatalog.first { it.id == "av_plc_shaman" }
        assertEquals(220, lockedEpicPreset.priceCoins)

        val poorProfile = level3PlusState.profileForEmployee(workerSameSite).copy(
            avatarCoins = 50,
            unlockedAvatarIds = emptyList()
        )
        val poorState = level3PlusState.copy(
            profiles = level3PlusState.profiles + (workerSameSite.id to poorProfile)
        )
        val failedPurchase = RpgProgressionEngine.purchaseOrSelectAvatar(
            state = poorState,
            employee = workerSameSite,
            avatarPresetId = lockedEpicPreset.id,
            customAvatarUri = ""
        )
        assertTrue(failedPurchase.isFailure)
        assertFalse(RpgProgressionEngine.isAvatarUnlocked(workerSameSite, poorState.profileForEmployee(workerSameSite), lockedEpicPreset.id))

        val richProfile = level3PlusState.profileForEmployee(workerSameSite).copy(
            avatarCoins = 300,
            unlockedAvatarIds = emptyList()
        )
        val richState = level3PlusState.copy(
            profiles = level3PlusState.profiles + (workerSameSite.id to richProfile)
        )
        val successPurchase = RpgProgressionEngine.purchaseOrSelectAvatar(
            state = richState,
            employee = workerSameSite,
            avatarPresetId = lockedEpicPreset.id,
            customAvatarUri = ""
        )
        assertTrue(successPurchase.isSuccess)
        val (updatedRichState, _) = successPurchase.getOrThrow()
        val afterPurchaseProfile = updatedRichState.profileForEmployee(workerSameSite)
        assertTrue(RpgProgressionEngine.isAvatarUnlocked(workerSameSite, afterPurchaseProfile, lockedEpicPreset.id))
        assertEquals(lockedEpicPreset.id, afterPurchaseProfile.avatarPresetId)
        assertEquals(80, afterPurchaseProfile.avatarCoins)

        // 7. Verify all new crystal economy features: consumables, status items, work perks, peer gifts, site totem, and mystery box
        val crystalSeedProfile = afterPurchaseProfile.copy(avatarCoins = 2500)
        var economyState = updatedRichState.copy(
            profiles = updatedRichState.profiles + (workerSameSite.id to crystalSeedProfile)
        )

        // 7a. Consumable: XP Booster (+3 charges for 80 crystals) & Extra Skill Point (+1 SP for 250 crystals)
        val (afterBoosterState, _) = RpgProgressionEngine.purchaseShopConsumable(
            state = economyState,
            employee = workerSameSite,
            consumable = com.example.domain.rpg.ShopConsumableType.XP_BOOSTER_SHIFT
        ).getOrThrow()
        assertEquals(3, afterBoosterState.profileForEmployee(workerSameSite).inventory.xpBoosterCharges)
        assertEquals(2420, afterBoosterState.profileForEmployee(workerSameSite).avatarCoins)

        val spBefore = afterBoosterState.profileForEmployee(workerSameSite).skillPointsAvailable
        val (afterSpState, _) = RpgProgressionEngine.purchaseShopConsumable(
            state = afterBoosterState,
            employee = workerSameSite,
            consumable = com.example.domain.rpg.ShopConsumableType.EXTRA_SKILL_POINT
        ).getOrThrow()
        assertEquals(spBefore + 1, afterSpState.profileForEmployee(workerSameSite).skillPointsAvailable)
        assertEquals(2170, afterSpState.profileForEmployee(workerSameSite).avatarCoins)

        // 7b. Purchasing and equipping visual status item (Golden Leaderboard Theme for 200 crystals)
        val (afterThemeState, _) = RpgProgressionEngine.purchaseOrEquipInventoryItem(
            state = afterSpState,
            employee = workerSameSite,
            itemId = "item_theme_gold_leader"
        ).getOrThrow()
        val themeProfile = afterThemeState.profileForEmployee(workerSameSite)
        assertTrue("item_theme_gold_leader" in themeProfile.inventory.ownedItemIds)
        assertEquals("item_theme_gold_leader", themeProfile.inventory.equippedThemeId)
        assertEquals(1970, themeProfile.avatarCoins)

        // 7c. Redeeming a Real Work Perk coupon (ROUTE_CHOICE for 300 crystals) and Supervisor Rejection refunding 100%
        val (afterPerkState, _) = RpgProgressionEngine.redeemWorkPerk(
            state = afterThemeState,
            employee = workerSameSite,
            perk = com.example.domain.rpg.WorkPerkType.ROUTE_CHOICE
        ).getOrThrow()
        val perkProfile = afterPerkState.profileForEmployee(workerSameSite)
        assertEquals(1670, perkProfile.avatarCoins)
        assertEquals(1, perkProfile.perkRedemptions.size)
        val redemption = perkProfile.perkRedemptions.first()
        assertEquals(com.example.domain.rpg.WorkPerkStatus.PENDING, redemption.status)

        val (afterRejectPerkState, _) = RpgProgressionEngine.reviewWorkPerkRedemption(
            state = afterPerkState,
            reviewer = itrSameSite,
            targetEmployeeId = workerSameSite.id,
            redemptionId = redemption.id,
            approve = false
        ).getOrThrow()
        val refundedProfile = afterRejectPerkState.profileForEmployee(workerSameSite)
        assertEquals(1970, refundedProfile.avatarCoins)
        assertEquals(
            com.example.domain.rpg.WorkPerkStatus.REJECTED,
            refundedProfile.perkRedemptions.first().status
        )

        // 7d. Peer Support Gift (50 crystals -> colleague gets +30 XP, +2 Rep, +15 crystals)
        val colleagueBefore = afterRejectPerkState.profileForEmployee(itrSameSite)
        val (afterGiftState, _) = RpgProgressionEngine.sendPeerSupportGift(
            state = afterRejectPerkState,
            sender = workerSameSite,
            recipient = itrSameSite
        ).getOrThrow()
        val senderAfter = afterGiftState.profileForEmployee(workerSameSite)
        val colleagueAfter = afterGiftState.profileForEmployee(itrSameSite)
        assertEquals(1920, senderAfter.avatarCoins)
        assertEquals(1, senderAfter.peerGiftsSentCount)
        assertEquals(colleagueBefore.totalXp + 30, colleagueAfter.totalXp)
        assertEquals(colleagueBefore.avatarCoins + 15, colleagueAfter.avatarCoins)
        assertEquals(1, colleagueAfter.peerGiftsReceivedCount)

        // 7e. Site Totem contribution (100 crystals) and Engineer Mystery Box (100 crystals)
        val totemBefore = afterGiftState.siteTotemPoolCoins
        val (afterTotemState, _) = RpgProgressionEngine.contributeToSiteTotem(
            state = afterGiftState,
            employee = workerSameSite,
            amountCoins = 100
        ).getOrThrow()
        assertEquals(totemBefore + 100, afterTotemState.siteTotemPoolCoins)
        assertEquals(1820, afterTotemState.profileForEmployee(workerSameSite).avatarCoins)

        val (afterBoxState, boxMsg) = RpgProgressionEngine.openEngineerMysteryBox(
            state = afterTotemState,
            employee = workerSameSite
        ).getOrThrow()
        assertTrue(boxMsg.contains("Ящик ЗИП открыт"))
        assertTrue(afterBoxState.profileForEmployee(workerSameSite).avatarCoins >= 1720)

        // 8. Verify "Кандидат на премию / Доску почёта ЛПДС" is removed from WorkPerkType
        assertEquals(4, com.example.domain.rpg.WorkPerkType.entries.size)
        assertTrue(com.example.domain.rpg.WorkPerkType.entries.none {
            it.titleRu.contains("Кандидат на премию", ignoreCase = true) ||
                it.titleRu.contains("Доску почета", ignoreCase = true) ||
                it.titleRu.contains("Доску почёта", ignoreCase = true)
        })

        // 9. Verify Administrator price editing for inventory, avatars, boosters, perks, mystery box, peer gift, and totem
        val adminActor = itrSameSite.copy(
            id = "emp_admin_uesaitm",
            fullName = "Старшинов Максим Юрьевич",
            shortName = "Старшинов М.Ю.",
            role = CorporateRole.ADMIN
        )
        assertFalse(RpgProgressionEngine.canEditShopPrices(workerSameSite))
        assertFalse(RpgProgressionEngine.canEditShopPrices(itrSameSite))
        assertTrue(RpgProgressionEngine.canEditShopPrices(adminActor))

        val nonAdminAttempt = RpgProgressionEngine.updateSingleShopPriceByAdmin(
            state = afterBoxState,
            actor = itrSameSite,
            categoryKey = "INVENTORY",
            itemId = "item_title_metran_keeper",
            newPriceCoins = 55
        )
        assertTrue(nonAdminAttempt.isFailure)

        var pricedState = RpgProgressionEngine.updateSingleShopPriceByAdmin(
            state = afterBoxState,
            actor = adminActor,
            categoryKey = "INVENTORY",
            itemId = "item_title_metran_keeper",
            newPriceCoins = 55
        ).getOrThrow().first
        pricedState = RpgProgressionEngine.updateSingleShopPriceByAdmin(
            state = pricedState,
            actor = adminActor,
            categoryKey = "AVATAR",
            itemId = "av_plc_shaman",
            newPriceCoins = 199
        ).getOrThrow().first
        pricedState = RpgProgressionEngine.updateSingleShopPriceByAdmin(
            state = pricedState,
            actor = adminActor,
            categoryKey = "CONSUMABLE",
            itemId = com.example.domain.rpg.ShopConsumableType.XP_BOOSTER_SHIFT.code,
            newPriceCoins = 45
        ).getOrThrow().first
        pricedState = RpgProgressionEngine.updateSingleShopPriceByAdmin(
            state = pricedState,
            actor = adminActor,
            categoryKey = "PERK",
            itemId = com.example.domain.rpg.WorkPerkType.ROUTE_CHOICE.code,
            newPriceCoins = 180
        ).getOrThrow().first
        pricedState = RpgProgressionEngine.updateSingleShopPriceByAdmin(
            state = pricedState,
            actor = adminActor,
            categoryKey = "MYSTERY_BOX",
            itemId = "mystery_box",
            newPriceCoins = 75
        ).getOrThrow().first
        pricedState = RpgProgressionEngine.updateSingleShopPriceByAdmin(
            state = pricedState,
            actor = adminActor,
            categoryKey = "PEER_GIFT",
            itemId = "peer_gift",
            newPriceCoins = 35
        ).getOrThrow().first

        val metranItem = RpgProgressionEngine.inventoryCatalog.first { it.id == "item_title_metran_keeper" }
        val plcShamanAvatar = RpgProgressionEngine.workAvatarCatalog.first { it.id == "av_plc_shaman" }
        assertEquals(55, pricedState.config.priceForInventoryItem(metranItem))
        assertEquals(199, pricedState.config.priceForAvatar(plcShamanAvatar))
        assertEquals(45, pricedState.config.priceForConsumable(com.example.domain.rpg.ShopConsumableType.XP_BOOSTER_SHIFT))
        assertEquals(180, pricedState.config.priceForWorkPerk(com.example.domain.rpg.WorkPerkType.ROUTE_CHOICE))
        assertEquals(75, pricedState.config.mysteryBoxPriceCoins)
        assertEquals(35, pricedState.config.peerGiftPriceCoins)

        // Buying inventory item uses the custom admin price (55 crystals instead of default 110)
        val cleanProfileForCustomBuy = pricedState.profileForEmployee(workerSameSite).let { p ->
            p.copy(inventory = p.inventory.copy(ownedItemIds = p.inventory.ownedItemIds - "item_title_metran_keeper"))
        }
        val stateForCustomBuy = pricedState.copy(
            profiles = pricedState.profiles + (workerSameSite.id to cleanProfileForCustomBuy)
        )
        val coinsBeforeCustomBuy = cleanProfileForCustomBuy.avatarCoins
        val (afterCustomBuyState, _) = RpgProgressionEngine.purchaseOrEquipInventoryItem(
            state = stateForCustomBuy,
            employee = workerSameSite,
            itemId = "item_title_metran_keeper"
        ).getOrThrow()
        assertEquals(coinsBeforeCustomBuy - 55, afterCustomBuyState.profileForEmployee(workerSameSite).avatarCoins)

        // Resetting all prices restores defaults
        val (resetState, _) = RpgProgressionEngine.resetAllShopPricesByAdmin(
            state = afterCustomBuyState,
            actor = adminActor
        ).getOrThrow()
        assertEquals(110, resetState.config.priceForInventoryItem(metranItem))
        assertEquals(220, resetState.config.priceForAvatar(plcShamanAvatar))
        assertEquals(80, resetState.config.priceForConsumable(com.example.domain.rpg.ShopConsumableType.XP_BOOSTER_SHIFT))
        assertEquals(100, resetState.config.mysteryBoxPriceCoins)
        assertEquals(50, resetState.config.peerGiftPriceCoins)

        // 10. Verify level-gated access to avatars, inventory statuses/frames/titles, boosters, and work perks
        val roadmapAtLevel3 = RpgProgressionEngine.buildLevelUnlockRoadmap(
            currentTotalXp = resetState.profileForEmployee(workerSameSite).totalXp,
            config = resetState.config
        )
        assertTrue(roadmapAtLevel3.size >= 8)
        assertTrue(roadmapAtLevel3.first { it.level == 3 }.isReached)
        assertFalse(roadmapAtLevel3.first { it.level == 10 }.isReached)

        // Even with 5000 crystals, Level 3 worker cannot buy Level 10 avatar, Level 8 frame, Level 4 consumable, or Level 10 perk
        val richLowLevelProfile = resetState.profileForEmployee(workerSameSite).copy(
            totalXp = level3MinXp,
            avatarCoins = 5000
        )
        val richLowLevelState = resetState.copy(
            profiles = resetState.profiles + (workerSameSite.id to richLowLevelProfile)
        )

        val lockedHighLevelAvatarAttempt = RpgProgressionEngine.purchaseOrSelectAvatar(
            state = richLowLevelState,
            employee = workerSameSite,
            avatarPresetId = "av_megger_lord" // minLevel = 10
        )
        assertTrue(lockedHighLevelAvatarAttempt.isFailure)
        assertTrue(lockedHighLevelAvatarAttempt.exceptionOrNull()?.message?.contains("10-го уровня") == true)

        val lockedHighLevelItemAttempt = RpgProgressionEngine.purchaseOrEquipInventoryItem(
            state = richLowLevelState,
            employee = workerSameSite,
            itemId = "item_frame_scada_plasma" // minLevel = 8
        )
        assertTrue(lockedHighLevelItemAttempt.isFailure)
        assertTrue(lockedHighLevelItemAttempt.exceptionOrNull()?.message?.contains("8-го уровня") == true)

        val lockedHighLevelConsumableAttempt = RpgProgressionEngine.purchaseShopConsumable(
            state = richLowLevelState,
            employee = workerSameSite,
            consumable = com.example.domain.rpg.ShopConsumableType.REPUTATION_AMNESTY // minLevel = 4
        )
        assertTrue(lockedHighLevelConsumableAttempt.isFailure)
        assertTrue(lockedHighLevelConsumableAttempt.exceptionOrNull()?.message?.contains("4-го уровня") == true)

        val lockedHighLevelPerkAttempt = RpgProgressionEngine.redeemWorkPerk(
            state = richLowLevelState,
            employee = workerSameSite,
            perk = com.example.domain.rpg.WorkPerkType.VACATION_PRIORITY // minLevel = 10
        )
        assertTrue(lockedHighLevelPerkAttempt.isFailure)
        assertTrue(lockedHighLevelPerkAttempt.exceptionOrNull()?.message?.contains("10-го уровня") == true)

        // Upon earning XP to reach Level 10, all Level <= 10 items become unlocked for purchase
        val level10Xp = resetState.config.xpRequiredForLevel(10)
        val level10Profile = richLowLevelProfile.copy(totalXp = level10Xp)
        var level10State = richLowLevelState.copy(
            profiles = richLowLevelState.profiles + (workerSameSite.id to level10Profile)
        )

        level10State = RpgProgressionEngine.purchaseOrSelectAvatar(
            state = level10State,
            employee = workerSameSite,
            avatarPresetId = "av_megger_lord"
        ).getOrThrow().first
        assertEquals("av_megger_lord", level10State.profileForEmployee(workerSameSite).avatarPresetId)

        level10State = RpgProgressionEngine.purchaseOrEquipInventoryItem(
            state = level10State,
            employee = workerSameSite,
            itemId = "item_frame_scada_plasma"
        ).getOrThrow().first
        assertEquals("item_frame_scada_plasma", level10State.profileForEmployee(workerSameSite).inventory.equippedFrameId)

        level10State = RpgProgressionEngine.purchaseShopConsumable(
            state = level10State,
            employee = workerSameSite,
            consumable = com.example.domain.rpg.ShopConsumableType.REPUTATION_AMNESTY
        ).getOrThrow().first

        level10State = RpgProgressionEngine.redeemWorkPerk(
            state = level10State,
            employee = workerSameSite,
            perk = com.example.domain.rpg.WorkPerkType.VACATION_PRIORITY
        ).getOrThrow().first
        assertTrue(level10State.profileForEmployee(workerSameSite).perkRedemptions.any {
            it.perkType == com.example.domain.rpg.WorkPerkType.VACATION_PRIORITY
        })
    }

    @Test
    fun `before after photo comparison tags and equipment defect journal 1-click tomorrow task conversion work`() {
        val beforeComment = com.example.data.model.PhotoReportItem.formatCommentWithStage(
            rawComment = "Окисленная клемма X4:12",
            stage = com.example.data.model.PhotoReportStage.BEFORE,
            fallbackIndex = 1
        )
        val afterComment = com.example.data.model.PhotoReportItem.formatCommentWithStage(
            rawComment = "Переобжатый НШВИ и новая клемма WAGO",
            stage = com.example.data.model.PhotoReportStage.AFTER,
            fallbackIndex = 2
        )

        val photo1 = com.example.data.model.PhotoReportItem(
            id = "ph_before_1",
            uriString = "file:///tmp/before.jpg",
            authorId = "emp_worker_1",
            authorName = "Морозов А.В.",
            capturedAtText = "10:15",
            gpsCoords = "ШУ-3",
            comment = beforeComment
        )
        val photo2 = com.example.data.model.PhotoReportItem(
            id = "ph_after_2",
            uriString = "file:///tmp/after.jpg",
            authorId = "emp_worker_1",
            authorName = "Морозов А.В.",
            capturedAtText = "14:40",
            gpsCoords = "ШУ-3",
            comment = afterComment
        )

        assertEquals(com.example.data.model.PhotoReportStage.BEFORE, photo1.detectedStage)
        assertEquals(com.example.data.model.PhotoReportStage.AFTER, photo2.detectedStage)
        assertEquals("Окисленная клемма X4:12", photo1.cleanCommentWithoutStagePrefix)

        val pair = com.example.data.model.PhotoReportItem.resolveDefaultComparisonPair(listOf(photo1, photo2))
        assertNotNull(pair)
        assertEquals("ph_before_1", pair!!.first.id)
        assertEquals("ph_after_2", pair.second.id)

        // Equipment Defect & ZIP Journal and 1-click tomorrow task conversion
        val worker = CorporateSeedData.findEmployee("emp_worker_1")
        val defect = com.example.data.model.EquipmentDefectEntry(
            id = "def_test_1",
            equipmentNode = "ШУ-3 • Клеммник X4",
            serviceTag = "УЭСАиТМ",
            title = "Нагрев клеммы X4:12",
            description = "Требуется замена клеммы и переобжим проводника",
            requiredZip = "Клемма WAGO 2.5 мм² — 2 шт., НШВИ 1.5 — 4 шт.",
            priority = TaskPriority.HIGH.code,
            status = com.example.data.model.EquipmentDefectStatus.OPEN,
            reportedById = worker.id,
            reportedByName = worker.shortName,
            reportedEpochDay = CorporateSeedData.BASE_EPOCH_DAY
        )

        val seedDefects = com.example.data.local.LocalWorkspaceStore.buildDefaultSeedDefects()
        assertTrue(seedDefects.isEmpty())
        assertEquals("ШУ-3 • Клеммник X4", defect.equipmentNode)
        assertEquals(TaskPriority.HIGH, defect.priorityEnum)

        val tomorrowDay = CorporateSeedData.BASE_EPOCH_DAY + 1L
        val draftWithoutChecklist = defect.toScheduledTaskDraft(
            targetEpochDay = tomorrowDay,
            assignee = worker,
            siteName = worker.siteName
        )
        assertEquals(tomorrowDay, draftWithoutChecklist.dueDateEpochDay)
        assertTrue(draftWithoutChecklist.title.contains("ШУ-3 • Клеммник X4"))
        assertTrue(draftWithoutChecklist.description.contains("Клемма WAGO 2.5 мм²"))
        assertTrue(draftWithoutChecklist.subtasks.isEmpty())

        val userChecklistItem = com.example.data.model.SubtaskItem(
            id = "def_sub_1",
            title = "Заменить клемму WAGO 2.5 мм²",
            isDone = false,
            targetVolume = 2.0,
            completedVolume = 0.0,
            unit = "шт"
        ).encode()
        val defectWithChecklist = defect.copy(checklistItems = listOf(userChecklistItem))
        val draftWithChecklist = defectWithChecklist.toTaskBoardDraft(
            targetEpochDay = tomorrowDay,
            overrideSiteName = worker.siteName
        )
        assertEquals(1, draftWithChecklist.subtasks.size)
        assertEquals("Заменить клемму WAGO 2.5 мм²", defectWithChecklist.decodedChecklist().first().title)
    }

    @Test
    fun `personal rpg id card builder custom quest constructor and site bottlenecks analytics work`() {
        val admin = CorporateSeedData.employees.first { it.role.isAdmin || it.role == CorporateRole.HEAD }
        val worker = CorporateSeedData.findEmployee("emp_worker_1")
        val today = CorporateSeedData.BASE_EPOCH_DAY

        var state = RpgWorkspaceState(
            profiles = mapOf(
                worker.id to EmployeeRpgProfile(employeeId = worker.id, totalXp = 320, avatarCoins = 200)
            )
        )

        // 1. Personal RPG ID Card data generation
        val cardData = RpgProgressionEngine.buildPersonalRpgIdCardData(
            employee = worker,
            state = state,
            organizationName = CorporateSeedData.DEFAULT_ORG_NAME
        )
        assertEquals(worker.id, cardData.employeeId)
        assertTrue(cardData.certificateCode.startsWith("ЛПДС-"))
        assertTrue(cardData.level >= 1)
        assertTrue(cardData.topSkills.isNotEmpty())

        // 2. Admin Quest Constructor creates custom quest with crystal reward and merges cleanly across workspace states
        val (stateWithQuest, createMsg) = RpgProgressionEngine.createOrUpdateCustomQuestByAdmin(
            state = state,
            actor = admin,
            questId = "q_custom_shu_revision",
            titleRu = "Закрыть 2 задачи по ревизии ШУ с фотоотчётом",
            descriptionRu = "Ревизия шкафов управления с обязательным приложением фото ДО/ПОСЛЕ",
            cadence = com.example.domain.rpg.QuestCadence.WEEKLY,
            metricType = com.example.domain.rpg.QuestMetricType.PHOTO_VERIFIED_TASKS,
            targetCount = 2,
            xpReward = 100,
            coinsReward = 150,
            reputationReward = 3
        )
        state = stateWithQuest
        assertTrue(createMsg.contains("сохранён"))
        assertEquals(1, state.config.customQuests.size)

        val mergedRpg = com.example.data.local.LocalWorkspaceStore.mergeRpgWorkspaceStates(
            local = state,
            remote = RpgWorkspaceState()
        )
        assertEquals(1, mergedRpg.config.customQuests.size)
        assertEquals(150, mergedRpg.config.customQuests.first().coinsReward)

        // Completing 2 photo-verified tasks triggers the custom quest and awards +150 crystals and +100 XP
        val coinsBefore = state.profileForEmployee(worker).avatarCoins
        for (i in 1..2) {
            val photoTask = TaskDocument(
                id = "t_custom_q_$i",
                userId = "u1",
                title = "Ревизия ШУ-$i",
                assigneeId = worker.id,
                assigneeName = worker.shortName,
                dueDateEpochDay = today,
                status = TaskStatus.APPROVED.code,
                priority = TaskPriority.HIGH.code,
                requiresPhotoReport = true,
                photoItems = listOf("ph_$i|file:///tmp/p$i.jpg|${worker.id}|${worker.shortName}|12:00|ШУ-$i|[ПОСЛЕ] Готово")
            )
            state = RpgProgressionEngine.recordTaskCompletionOrApproval(
                state = state,
                task = photoTask,
                assignees = listOf(worker),
                supervisor = admin,
                currentEpochDay = today,
                isApprovalStep = true
            ).state
        }
        val workerProfAfter = state.profileForEmployee(worker)
        assertTrue(workerProfAfter.questProgress.any { q -> q.questId == "q_custom_shu_revision" && q.rewarded })
        assertTrue(workerProfAfter.avatarCoins >= coinsBefore + 150)

        // 3. Site Bottlenecks Analytics Dashboard identifies carryovers, photo rejections, and ITR review queue
        val bottleneckTasks = listOf(
            TaskDocument(
                id = "tb_carry_1",
                userId = "u1",
                title = "Ревизия ШУ-3 и клеммников",
                assigneeId = worker.id,
                assigneeName = worker.shortName,
                groupName = worker.groupName,
                dueDateEpochDay = today,
                carryoverCount = 2,
                originalDueDateEpochDay = today - 2L,
                status = TaskStatus.IN_PROGRESS.code,
                tags = listOf("Шкафы САиТМ")
            ),
            TaskDocument(
                id = "tb_rej_2",
                userId = "u1",
                title = "Калибровка датчика Метран-150",
                assigneeId = worker.id,
                assigneeName = worker.shortName,
                groupName = worker.groupName,
                dueDateEpochDay = today,
                status = TaskStatus.REJECTED.code,
                rejectionReason = "Не видна пломба и маркировка кабельного ввода на фото",
                tags = listOf("КИПиА и датчики")
            ),
            TaskDocument(
                id = "tb_rev_3",
                userId = "u1",
                title = "Проверка цепей АВР",
                assigneeId = worker.id,
                assigneeName = worker.shortName,
                groupName = worker.groupName,
                dueDateEpochDay = today - 2L,
                status = TaskStatus.ON_REVIEW.code,
                priority = TaskPriority.CRITICAL.code
            )
        )

        val report = RpgProgressionEngine.analyzeSiteBottlenecks(
            tasks = bottleneckTasks,
            employees = CorporateSeedData.employees,
            state = state,
            currentEpochDay = today
        )
        assertEquals(3, report.totalAnalyzedTasks)
        assertEquals(1, report.totalCarryoverTasks)
        assertEquals(2, report.totalCarryoverShifts)
        assertEquals(1, report.totalRejectedTasks)
        assertEquals(1, report.totalOnReviewTasks)
        assertEquals(1, report.staleOnReviewTasksCount)
        assertTrue(report.recommendations.isNotEmpty())
    }

    @Test
    fun `defect photo capture task board routing employee self claim and admin plan assignment work`() {
        val today = CorporateSeedData.BASE_EPOCH_DAY
        val todayFullDate = com.example.domain.reporting.ReportDocumentGenerator.formatEpochDay(today)
        val todayShortDate = todayFullDate.take(5)
        val photo1 = com.example.data.model.PhotoReportItem(
            id = "def_ph_1",
            uriString = "file:///tmp/defect_photo_1.jpg#b64=QUJDREVGRw==",
            authorId = "emp_worker_1",
            authorName = "Волков А.С.",
            capturedAtText = "$todayShortDate 09:15",
            gpsCoords = "ШУ-3 • УЭСАиТМ",
            comment = "[ДО] Ослабление клеммного ряда X2"
        ).encode()
        val photo2 = com.example.data.model.PhotoReportItem(
            id = "def_ph_2",
            uriString = "file:///tmp/defect_photo_2.jpg#b64=SElKS0xNTg==",
            authorId = "emp_worker_1",
            authorName = "Волков А.С.",
            capturedAtText = "$todayShortDate 09:16",
            gpsCoords = "ШУ-3 • УЭСАиТМ",
            comment = "[ДО] Повреждение бирки кабеля"
        ).encode()

        val defect = com.example.data.model.EquipmentDefectEntry(
            id = "def_test_board_1",
            equipmentNode = "ШУ-3 • Клеммный ряд X2",
            serviceTag = "УЭСАиТМ",
            siteName = "ЛПДС \"Быково\"",
            title = "Нагрев клеммы X2:14 и нарушение маркировки",
            description = "Обнаружено при тепловизионном осмотре",
            requiredZip = "Клемма WAGO 2.5 мм² — 2 шт., бирка У-134 — 1 шт.",
            priority = TaskPriority.HIGH.code,
            status = com.example.data.model.EquipmentDefectStatus.ON_BOARD,
            reportedById = "emp_worker_1",
            reportedByName = "Волков А.С.",
            reportedEpochDay = today,
            photoUri = "file:///tmp/defect_photo_1.jpg#b64=QUJDREVGRw==",
            photoItems = listOf(photo1, photo2),
            createdAtText = "$todayShortDate 09:16"
        )

        // 1. Defect decodes all attached photos for full-screen viewer
        val decodedDefectPhotos = defect.decodedPhotos()
        assertEquals(2, decodedDefectPhotos.size)
        assertEquals("def_ph_1", decodedDefectPhotos[0].id)
        assertEquals("def_ph_2", decodedDefectPhotos[1].id)
        assertTrue(decodedDefectPhotos[0].uriString.contains("#b64="))

        // 2. Converting defect to Task Board draft sets placeOnTaskBoard=true, target subdivision, and carries photos
        val boardDraft = defect.toTaskBoardDraft(targetEpochDay = today)
        assertTrue(boardDraft.placeOnTaskBoard)
        assertEquals("УЭСАиТМ", boardDraft.targetBoardSubdivision)
        assertEquals(2, boardDraft.photoItems.size)

        // 3. Constructing a Task Board TaskDocument marks it as isTaskBoardItem and excludes it from auto-carryover
        val boardTask = TaskDocument(
            id = "task_board_101",
            userId = "u1",
            title = boardDraft.title,
            description = boardDraft.description,
            creatorId = "emp_worker_1",
            creatorName = "Волков А.С.",
            assigneeId = TaskDocument.UNASSIGNED_BOARD_ASSIGNEE_ID,
            assigneeName = "Свободно на доске (УЭСАиТМ)",
            groupId = "grp_1",
            groupName = "УЭСАиТМ",
            siteId = "site_1",
            priority = boardDraft.priority.code,
            status = TaskStatus.NEW.code,
            dueDateEpochDay = today - 1L,
            tags = listOf(TaskDocument.buildBoardTag("УЭСАиТМ")) + boardDraft.tags,
            photoItems = boardDraft.photoItems,
            geoLocation = "ЛПДС \"Быково\""
        )
        assertTrue(boardTask.isTaskBoardItem)
        assertEquals("УЭСАиТМ", boardTask.boardTargetSiteLabel)
        assertFalse(boardTask.shouldAutoCarryOverToToday(today))
        assertEquals(2, boardTask.decodedPhotos().size)

        // 4. Section matching: employee from УЭСАиТМ can claim the task; employee from another section (ОГМ on НПС-2) cannot; Admin can see all
        val empUesaitm = CorporateEmployee(
            id = "emp_u1",
            fullName = "Сидоров А.В.",
            shortName = "Сидоров А.В.",
            position = "Электромонтажник",
            role = CorporateRole.WORKER,
            groupId = "grp_u",
            groupName = "УЭСАиТМ",
            siteId = "site_1",
            siteName = "ЛПДС \"Быково\"",
            supervisorId = null,
            phone = "",
            email = "u1@site.ru"
        )
        val empOtherSection = CorporateEmployee(
            id = "emp_ogm_nps2",
            fullName = "Механиков И.П.",
            shortName = "Механиков И.П.",
            position = "Слесарь ОГМ",
            role = CorporateRole.WORKER,
            groupId = "grp_ogm",
            groupName = "ОГМ",
            siteId = "site_2",
            siteName = "НПС-2",
            supervisorId = null,
            phone = "",
            email = "ogm@site.ru"
        )
        val empAdmin = CorporateEmployee(
            id = "emp_adm",
            fullName = "Старшинов М.Ю.",
            shortName = "Старшинов М.Ю.",
            position = "Администратор",
            role = CorporateRole.ADMIN,
            groupId = "grp_adm",
            groupName = "Управление",
            siteId = "site_1",
            siteName = "ЛПДС \"Быково\"",
            supervisorId = null,
            phone = "",
            email = "admin@site.ru"
        )
        val allEmps = listOf(empUesaitm, empOtherSection, empAdmin)

        assertTrue(boardTask.isAvailableOnBoardForEmployee(empUesaitm, allEmps))
        assertFalse(boardTask.isAvailableOnBoardForEmployee(empOtherSection, allEmps))
        assertTrue(boardTask.isAvailableOnBoardForEmployee(empAdmin, allEmps))

        // 4b. Deleting a Task Board item is restricted to Admin/Head (even creator Worker/ITR cannot delete from board)
        val empCreatorWorker = empUesaitm.copy(id = "emp_worker_1")
        val empItr = empUesaitm.copy(id = "emp_itr_u1", role = CorporateRole.ITR)
        assertTrue(boardTask.canBeDeletedBy(empAdmin))
        assertFalse(boardTask.canBeDeletedBy(empCreatorWorker))
        assertFalse(boardTask.canBeDeletedBy(empItr))

        // 5. Claiming from board removes board tag, assigns employee, and transitions to IN_PROGRESS
        val claimedTask = boardTask
            .withoutTaskBoardTag()
            .copy(
                assigneeId = empUesaitm.id,
                assigneeName = empUesaitm.fullName,
                status = TaskStatus.IN_PROGRESS.code
            )
            .withUpdatedAssignees(listOf(empUesaitm.id), listOf(empUesaitm.fullName))

        assertFalse(claimedTask.isTaskBoardItem)
        assertEquals(empUesaitm.id, claimedTask.assigneeId)
        assertEquals(TaskStatus.IN_PROGRESS, claimedTask.taskStatus)
        assertTrue(claimedTask.isAssignedToEmployee(empUesaitm))

        // 6. Admin assigning board task to work plan removes board tag, schedules date, and assigns chosen executor
        val adminScheduledTask = boardTask
            .withoutTaskBoardTag()
            .copy(
                assigneeId = empUesaitm.id,
                assigneeName = empUesaitm.fullName,
                dueDateEpochDay = today + 1L,
                deadlineTime = "08:00–17:00",
                status = TaskStatus.NEW.code
            )
            .withUpdatedAssignees(listOf(empUesaitm.id), listOf(empUesaitm.fullName))

        assertFalse(adminScheduledTask.isTaskBoardItem)
        assertEquals(today + 1L, adminScheduledTask.dueDateEpochDay)
        assertEquals(empUesaitm.id, adminScheduledTask.assigneeId)
        assertEquals(2, adminScheduledTask.decodedPhotos().size)
        assertTrue(adminScheduledTask.decodedPhotos().all { it.detectedStage == com.example.data.model.PhotoReportStage.BEFORE })
        assertTrue(adminScheduledTask.needsAfterPhotoForDefectReport)
        assertFalse(adminScheduledTask.hasEnoughPhotos())

        // 7. Repeat photographing upon defect elimination adds [ПОСЛЕ] photo -> completes photo requirement & includes ДО + ПОСЛЕ in report
        val afterPhoto = com.example.data.model.PhotoReportItem(
            id = "ph_def_after_1",
            uriString = "/tmp/defect_after_1.jpg",
            authorId = empUesaitm.id,
            authorName = empUesaitm.fullName,
            capturedAtText = "$todayFullDate 15:40",
            gpsCoords = "ЛПДС \"Быково\"",
            comment = com.example.data.model.PhotoReportItem.formatCommentWithStage(
                rawComment = "Датчик ПД-100П заменён, герметичность восстановлена",
                stage = com.example.data.model.PhotoReportStage.AFTER
            )
        ).encode()

        val completedDefectTask = adminScheduledTask.copy(
            dueDateEpochDay = today,
            status = TaskStatus.APPROVED.code,
            photoItems = adminScheduledTask.photoItems + afterPhoto
        )
        assertFalse(completedDefectTask.needsAfterPhotoForDefectReport)
        assertTrue(completedDefectTask.hasBeforePhoto)
        assertTrue(completedDefectTask.hasAfterPhoto)
        assertTrue(completedDefectTask.hasEnoughPhotos())

        val dailyTemplate = ReportTemplateDocument(
            id = "tpl_daily_def",
            name = "Отчет за текущий день",
            reportType = ReportType.DAILY_REPORT.code,
            sheetLayout = SheetLayout.SINGLE_SHEET.code,
            exportFormat = ExportFormat.PDF.code
        )
        val preview = com.example.domain.reporting.ReportDocumentGenerator.buildPreview(
            actor = empUesaitm,
            template = dailyTemplate,
            allTasks = listOf(completedDefectTask),
            allEmployees = allEmps,
            currentEpochDay = today,
            overrideLayout = SheetLayout.SINGLE_SHEET,
            includePhotos = true,
            contentScope = com.example.domain.reporting.ReportContentScope.REPORT_ONLY
        )
        assertEquals(3, preview.attachedPhotos.size)
        assertEquals(com.example.data.model.PhotoReportStage.BEFORE, preview.attachedPhotos.first().photo.detectedStage)
        assertEquals(com.example.data.model.PhotoReportStage.AFTER, preview.attachedPhotos.last().photo.detectedStage)
        val factRow = preview.sheets.single().sections.first().rows.first()
        assertTrue(factRow.photoInfo.contains("ДО и ПОСЛЕ"))
    }
}






