package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.data.model.CorporateRole
import com.example.domain.rpg.PersonalRpgIdCardData
import com.example.domain.rpg.Quest
import com.example.domain.rpg.QuestCadence
import com.example.domain.rpg.QuestMetricType
import com.example.domain.rpg.SiteBottlenecksReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Генератор PNG-изображения высокой чёткости «Персональная карта-удостоверение (RPG-паспорт сотрудника)»
 * для сохранения в галерею/загрузки и отправки в рабочие чаты (Telegram / WhatsApp / MAX).
 */
object PersonalRpgIdCardPngExporter {

    fun renderIdCardBitmap(data: PersonalRpgIdCardData): Bitmap {
        val width = 1080
        val height = 680
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                width.toFloat(),
                height.toFloat(),
                intArrayOf(0xFF0F172A.toInt(), 0xFF1E293B.toInt(), 0xFF0B1120.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 36f, 36f, bgPaint)

        // Metallic frame border matching avatar accent
        val accentColor = (data.avatarPreset.accentHex or 0xFF000000L).toInt()
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = accentColor
        }
        canvas.drawRoundRect(RectF(12f, 12f, width - 12f, height - 12f), 30f, 30f, borderPaint)

        // Top header bar
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E3A8A.toInt()
        }
        canvas.drawRoundRect(RectF(24f, 24f, width - 24f, 118f), 20f, 20f, headerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF93C5FD.toInt()
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText("УДОСТОВЕРЕНИЕ ПРОИЗВОДСТВЕННОГО РАНГА • RPG-ПАСПОРТ", 48f, 66f, titlePaint)
        canvas.drawText(
            "${data.organizationName.take(44)} • ${data.siteName.take(36)}",
            48f,
            98f,
            subtitlePaint
        )

        // Certificate number on the right of header
        val certPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFDE047.toInt()
            textSize = 20f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(data.certificateCode, width - 44f, 66f, certPaint)
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = 17f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Выдано: ${data.issuedDateLabel}", width - 44f, 96f, datePaint)

        // Left Avatar Emblem Card
        val avatarBox = RectF(40f, 142f, 310f, 442f)
        val avatarBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (data.avatarPreset.bgHex or 0xFF000000L).toInt()
        }
        canvas.drawRoundRect(avatarBox, 26f, 26f, avatarBgPaint)
        canvas.drawRoundRect(avatarBox, 26f, 26f, borderPaint)

        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 96f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(data.avatarPreset.emojiSymbol, avatarBox.centerX(), avatarBox.centerY() - 10f, emojiPaint)

        val styleBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF8FAFC.toInt()
            textSize = 21f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(data.avatarPreset.titleRu.take(18), avatarBox.centerX(), avatarBox.bottom - 56f, styleBadgePaint)

        val lvlChipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
        }
        val lvlRect = RectF(avatarBox.left + 26f, avatarBox.bottom - 44f, avatarBox.right - 26f, avatarBox.bottom - 10f)
        canvas.drawRoundRect(lvlRect, 14f, 14f, lvlChipPaint)
        val lvlTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt()
            textSize = 20f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            "УРОВЕНЬ ${data.level} • ${data.totalXp} XP",
            lvlRect.centerX(),
            lvlRect.centerY() + 7f,
            lvlTextPaint
        )

        // Employee main details on the right
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(data.fullName.take(32), 340f, 182f, namePaint)

        val rolePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF38BDF8.toInt()
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("${data.position.take(28)} • ${data.serviceTitleRu}", 340f, 218f, rolePaint)

        // Status Rank & Equipped Title box
        val rankBox = RectF(340f, 236f, width - 40f, 336f)
        val rankBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF172554.toInt()
        }
        canvas.drawRoundRect(rankBox, 18f, 18f, rankBoxPaint)

        val rankLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFACC15.toInt()
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Ранг: ${data.statusRankTitleRu.take(34)}", 360f, 274f, rankLabelPaint)

        val titleEquippedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE2E8F0.toInt()
            textSize = 20f
        }
        canvas.drawText(
            "Титул: «${data.equippedTitleRu.take(24)}» • Знак: ${data.equippedBadgeRu.take(22)}",
            360f,
            312f,
            titleEquippedPaint
        )

        // Metrics row (Reputation, Streak, Crystals, Achievements)
        val metricBoxYTop = 352f
        val metricBoxYBottom = 442f
        val metrics = listOf(
            "РЕПУТАЦИЯ" to "${data.reputationScore} / 100",
            "УДАРНАЯ СЕРИЯ" to "${data.streakDays} дн.",
            "КРИСТАЛЛЫ" to "💎 ${data.coinsBalance}",
            "ДОСТИЖЕНИЯ" to "${data.unlockedAchievementsCount}/${data.totalAchievementsCount}"
        )
        val boxWidth = ((width - 40f) - 340f - 36f) / 4f
        val metricBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E293B.toInt() }
        val metricHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF94A3B8.toInt()
            textSize = 15f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metricValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF8FAFC.toInt()
            textSize = 24f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        metrics.forEachIndexed { idx, (label, value) ->
            val left = 340f + idx * (boxWidth + 12f)
            val rect = RectF(left, metricBoxYTop, left + boxWidth, metricBoxYBottom)
            canvas.drawRoundRect(rect, 14f, 14f, metricBgPaint)
            canvas.drawText(label, rect.centerX(), rect.top + 32f, metricHeaderPaint)
            canvas.drawText(value, rect.centerX(), rect.bottom - 20f, metricValuePaint)
        }

        // Bottom section: Top skills & ГОСТ Quality Stamp
        val bottomBox = RectF(40f, 464f, width - 40f, height - 34f)
        val bottomBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F172A.toInt() }
        canvas.drawRoundRect(bottomBox, 20f, 20f, bottomBgPaint)
        val subtleStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = 0xFF334155.toInt()
        }
        canvas.drawRoundRect(bottomBox, 20f, 20f, subtleStroke)

        val skillHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF38BDF8.toInt()
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("КЛЮЧЕВЫЕ ПРОИЗВОДСТВЕННЫЕ КОМПЕТЕНЦИИ:", 64f, 502f, skillHeaderPaint)

        val skillItemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE2E8F0.toInt()
            textSize = 20f
        }
        data.topSkills.take(3).forEachIndexed { index, (skillTitle, skillLvl) ->
            canvas.drawText(
                "• ${skillTitle.take(42)} (Ур. $skillLvl/5)",
                64f,
                538f + index * 32f,
                skillItemPaint
            )
        }

        // Official ГОСТ / ОТК Stamp on the bottom right
        val stampRect = RectF(width - 330f, 488f, width - 64f, height - 54f)
        val stampBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = 0xFF22C55E.toInt()
        }
        canvas.drawRoundRect(stampRect, 16f, 16f, stampBorderPaint)
        val stampTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF4ADE80.toInt()
            textSize = 20f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val stampSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF86EFAC.toInt()
            textSize = 16f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("ПРОВЕРЕНО ОТК • ГОСТ", stampRect.centerX(), stampRect.top + 38f, stampTitlePaint)
        canvas.drawText(data.equippedBadgeRu.take(22), stampRect.centerX(), stampRect.top + 68f, stampSubPaint)
        canvas.drawText("Подпись ИТР подтверждена", stampRect.centerX(), stampRect.top + 96f, stampSubPaint)

        return bitmap
    }

    fun shareIdCardPng(context: Context, data: PersonalRpgIdCardData): Boolean {
        return runCatching {
            val bitmap = renderIdCardBitmap(data)
            val safeCode = data.certificateCode.replace(Regex("[^a-zA-Z0-9А-Яа-я_\\-]"), "_")
            val outFile = File(context.cacheDir, "RPG_Passport_$safeCode.png")
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Персональное удостоверение сотрудника: ${data.fullName} (${data.statusRankTitleRu}, Уровень ${data.level})"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Поделиться картой-удостоверением").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun saveIdCardToDownloads(context: Context, data: PersonalRpgIdCardData): String {
        return runCatching {
            val bitmap = renderIdCardBitmap(data)
            val safeCode = data.certificateCode.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            val fileName = "Udostoverenie_${safeCode}_${System.currentTimeMillis() % 10000}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "image/png")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Не удалось создать файл в Загрузках")
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                "Карта-удостоверение сохранена в Загрузки ($fileName)"
            } else {
                val outFile = File(context.cacheDir, fileName)
                FileOutputStream(outFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                "Карта-удостоверение сохранена (${outFile.name})"
            }
        }.getOrElse { "Не удалось сохранить PNG: ${it.message}" }
    }
}

/**
 * Диалог предпросмотра и экспорта «Персональной карты-удостоверения (RPG-паспорта сотрудника)» в PNG.
 */
@Composable
fun PersonalRpgIdCardDialog(
    cardData: PersonalRpgIdCardData,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val previewBitmap = remember(cardData) {
        PersonalRpgIdCardPngExporter.renderIdCardBitmap(cardData)
    }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .testTag("personal_rpg_id_card_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF0F172A),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        Icon(
                            imageVector = Icons.Default.Badge,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8)
                        )
                        Column {
                            Text(
                                text = "Персональная карта-удостоверение",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "Экспорт RPG-паспорта сотрудника в PNG для мессенджеров и печати",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_rpg_id_card_dialog_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Закрыть",
                            tint = Color.White
                        )
                    }
                }

                // Rendered high-res PNG preview
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Предпросмотр карты-удостоверения ${cardData.fullName}",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.5.dp, Color(0xFF38BDF8), RoundedCornerShape(16.dp))
                        .testTag("personal_rpg_id_card_bitmap_preview")
                )

                if (!statusNotice.isNullOrBlank()) {
                    Surface(
                        color = Color(0xFF065F46),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusNotice.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFD1FAE5),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val msg = withContext(Dispatchers.IO) {
                                    PersonalRpgIdCardPngExporter.saveIdCardToDownloads(context, cardData)
                                }
                                statusNotice = msg
                            }
                        },
                        border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("save_rpg_id_card_png_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Сохранить PNG",
                            color = Color(0xFFE0F2FE),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = {
                            val ok = PersonalRpgIdCardPngExporter.shareIdCardPng(context, cardData)
                            if (!ok) {
                                statusNotice = "Не удалось открыть меню отправки PNG"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        modifier = Modifier
                            .weight(1.1f)
                            .heightIn(min = 48.dp)
                            .testTag("share_rpg_id_card_png_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Поделиться в чат",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Диалог «Конструктор квестов для Администратора и Руководителя»:
 * создание собственных производственных заданий (например: «Закрыть 5 задач по ревизии ШУ с фотоотчётом — награда 150 💎 и +100 XP»).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminQuestConstructorDialog(
    customQuests: List<Quest>,
    onSaveCustomQuest: (
        titleRu: String,
        descriptionRu: String,
        cadence: QuestCadence,
        metricType: QuestMetricType,
        targetCount: Int,
        xpReward: Int,
        coinsReward: Int,
        reputationReward: Int,
        minRoleWeight: Int
    ) -> Unit,
    onDeleteCustomQuest: (questId: String) -> Unit,
    onDismiss: () -> Unit
) {
    var titleText by remember { mutableStateOf("") }
    var descriptionText by remember { mutableStateOf("") }
    var selectedCadence by remember { mutableStateOf(QuestCadence.WEEKLY) }
    var selectedMetric by remember { mutableStateOf(QuestMetricType.PHOTO_VERIFIED_TASKS) }
    var targetCountText by remember { mutableStateOf("5") }
    var xpRewardText by remember { mutableStateOf("100") }
    var coinsRewardText by remember { mutableStateOf("150") }
    var reputationRewardText by remember { mutableStateOf("3") }
    var forSupervisorsOnly by remember { mutableStateOf(false) }

    val presets = remember {
        listOf(
            Triple(
                "Ревизия шкафов ШУ с фотофиксацией",
                "Закрыть 5 задач по ревизии шкафов управления и клеммников с обязательным фотоотчётом",
                QuestMetricType.PHOTO_VERIFIED_TASKS
            ),
            Triple(
                "Образцовая сдача без единого возврата",
                "Сдать 4 производственные задачи с первого раза без замечаний ИТР",
                QuestMetricType.FIRST_TRY_APPROVALS
            ),
            Triple(
                "Ударное устранение приоритетных заявок",
                "Выполнить 3 задачи высокого, критического или аварийного приоритета за неделю",
                QuestMetricType.HIGH_OR_ABOVE_TASKS
            )
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .testTag("admin_quest_constructor_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Конструктор квестов участка",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Создавайте целевые производственные задания с наградой в кристаллах 💎 и XP",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_quest_constructor_button")
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Закрыть")
                    }
                }

                Text(
                    text = "Готовые шаблоны производственных квестов:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { (pTitle, pDesc, pMetric) ->
                        FilterChip(
                            selected = titleText == pTitle,
                            onClick = {
                                titleText = pTitle
                                descriptionText = pDesc
                                selectedMetric = pMetric
                                targetCountText = "5"
                                xpRewardText = "100"
                                coinsRewardText = "150"
                            },
                            label = { Text(pTitle, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("Название квеста") },
                    placeholder = { Text("Напр.: Закрыть 5 задач по ревизии ШУ с фотоотчётом") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_quest_title_input")
                )

                OutlinedTextField(
                    value = descriptionText,
                    onValueChange = { descriptionText = it },
                    label = { Text("Описание условий выполнения") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_quest_desc_input")
                )

                Text(
                    text = "Периодичность квеста:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuestCadence.entries.forEach { cad ->
                        FilterChip(
                            selected = selectedCadence == cad,
                            onClick = { selectedCadence = cad },
                            label = { Text(cad.titleRu) }
                        )
                    }
                }

                Text(
                    text = "Тип проверяемого показателя:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    QuestMetricType.entries.forEach { metric ->
                        FilterChip(
                            selected = selectedMetric == metric,
                            onClick = {
                                selectedMetric = metric
                                forSupervisorsOnly = (metric == QuestMetricType.SUPERVISOR_REVIEWS)
                            },
                            label = { Text(metric.titleRu, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = targetCountText,
                        onValueChange = { targetCountText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Цель (кол-во задач)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_quest_target_input")
                    )
                    OutlinedTextField(
                        value = xpRewardText,
                        onValueChange = { xpRewardText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Награда XP") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_quest_xp_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = coinsRewardText,
                        onValueChange = { coinsRewardText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Кристаллы 💎") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_quest_coins_input")
                    )
                    OutlinedTextField(
                        value = reputationRewardText,
                        onValueChange = { reputationRewardText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Репутация (+)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        val target = targetCountText.toIntOrNull()?.coerceIn(1, 500) ?: 5
                        val xp = xpRewardText.toIntOrNull()?.coerceIn(5, 5000) ?: 100
                        val coins = coinsRewardText.toIntOrNull()?.coerceIn(0, 2000) ?: 150
                        val rep = reputationRewardText.toIntOrNull()?.coerceIn(0, 25) ?: 2
                        val minRole = if (forSupervisorsOnly || selectedMetric == QuestMetricType.SUPERVISOR_REVIEWS) {
                            CorporateRole.ITR.hierarchyWeight
                        } else {
                            CorporateRole.WORKER.hierarchyWeight
                        }
                        onSaveCustomQuest(
                            titleText.trim(),
                            descriptionText.trim(),
                            selectedCadence,
                            selectedMetric,
                            target,
                            xp,
                            coins,
                            rep,
                            minRole
                        )
                        titleText = ""
                        descriptionText = ""
                    },
                    enabled = titleText.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("create_custom_quest_submit_button")
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Опубликовать квест для сотрудников участка", fontWeight = FontWeight.Bold)
                }

                if (customQuests.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "Активные пользовательские квесты Администратора (${customQuests.size}):",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    customQuests.forEach { q ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = q.titleRu,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${q.cadence.titleRu} • Цель: ${q.targetCount} • Награда: +${q.xpReward} XP" +
                                            if (q.coinsReward > 0) " и +${q.coinsReward} 💎" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteCustomQuest(q.id) },
                                    modifier = Modifier.testTag("delete_custom_quest_${q.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Удалить квест",
                                        tint = Color(0xFFDC2626)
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
 * Компактная аналитическая карточка-сводка «Узкие места участка» для размещения в разделе аналитики Руководителя/Администратора.
 */
@Composable
fun SiteBottlenecksSummaryCard(
    report: SiteBottlenecksReport,
    onOpenFullReport: () -> Unit,
    onOpenQuestConstructor: (() -> Unit)? = null
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("site_bottlenecks_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        color = Color(0xFF1E293B),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Analytics,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Дашборд «Узкие места участка»",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "Автоматическая диагностика переносов, возвратов фото и очереди ИТР",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }

            // 3 KPI badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BottleneckKpiPill(
                    title = "Переносы",
                    value = "${report.totalCarryoverTasks} задач",
                    subtitle = "Сдвигов: ${report.totalCarryoverShifts}",
                    accentColor = Color(0xFFF59E0B),
                    modifier = Modifier.weight(1f)
                )
                BottleneckKpiPill(
                    title = "Возвраты фото",
                    value = "${report.totalRejectedTasks}",
                    subtitle = "Замечания ОТК/ИТР",
                    accentColor = Color(0xFFEF4444),
                    modifier = Modifier.weight(1f)
                )
                BottleneckKpiPill(
                    title = "Очередь ИТР",
                    value = "${report.totalOnReviewTasks}",
                    subtitle = "Ждут ≥1 дн: ${report.staleOnReviewTasksCount}",
                    accentColor = Color(0xFF38BDF8),
                    modifier = Modifier.weight(1f)
                )
            }

            // Key recommendation preview
            report.recommendations.firstOrNull()?.let { rec ->
                Surface(
                    color = Color(0xFF1E293B),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = rec,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFE2E8F0)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenFullReport,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .testTag("open_bottlenecks_dashboard_button")
                ) {
                    Text(
                        text = "Открыть полный анализ",
                        fontWeight = FontWeight.Bold
                    )
                }

                if (onOpenQuestConstructor != null) {
                    OutlinedButton(
                        onClick = onOpenQuestConstructor,
                        border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .testTag("open_quest_constructor_from_stats_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Конструктор квестов",
                            color = Color(0xFFE0F2FE),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottleneckKpiPill(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF1E293B),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF94A3B8)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFCBD5E1),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Полноэкранный диалог «Узкие места участка» с детализацией по подразделениям, категориям переносов,
 * причинам отклонения фотоотчётов и очереди ожидания приёмки у ИТР.
 */
@Composable
fun SiteBottlenecksDashboardDialog(
    report: SiteBottlenecksReport,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .testTag("site_bottlenecks_dashboard_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Аналитика: Узкие места участка",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Проанализировано задач: ${report.totalAnalyzedTasks} • Переносов: ${report.totalCarryoverTasks} • Возвратов: ${report.totalRejectedTasks}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_bottlenecks_dashboard_button")
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Закрыть")
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Section 1: Recommendations
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "⚡ Оперативные выводы и рекомендации для Руководителя:",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF92400E)
                                )
                                report.recommendations.forEach { rec ->
                                    Text(
                                        text = "• $rec",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF78350F)
                                    )
                                }
                            }
                        }
                    }

                    // Section 2: Subdivision carryover & rejection breakdown
                    item {
                        Text(
                            text = "1. Подразделения и службы с наибольшим числом переносов",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    items(report.subdivisionStats, key = { it.subdivisionName }) { sub ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = sub.subdivisionName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "Переносы: ${sub.carryoverRatePercent}% (${sub.carryoverTasksCount}/${sub.totalTasks})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (sub.carryoverTasksCount > 0) Color(0xFFD97706) else Color(0xFF16A34A)
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (sub.carryoverRatePercent / 100f).coerceIn(0f, 1f) },
                                    color = if (sub.carryoverRatePercent >= 30) Color(0xFFDC2626) else Color(0xFFF59E0B),
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                                Text(
                                    text = "Всего сдвигов сроков: ${sub.totalCarryoverShifts} • Возвратов фото: ${sub.rejectedOrReturnedCount} • На приёмке ИТР: ${sub.onReviewCount} • Просрочено: ${sub.overdueCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Section 3: Categories with photo rejections & carryovers
                    item {
                        Text(
                            text = "2. Виды работ с возвратами фотоотчётов и срывами сроков",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    val combinedHotspots = (report.rejectionHotspotCategories + report.carryoverHotspotCategories)
                        .distinctBy { it.categoryName }
                    if (combinedHotspots.isEmpty()) {
                        item {
                            Text(
                                text = "По текущим категориям работ возвратов и переносов не зафиксировано.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(combinedHotspots, key = { "cat_${it.categoryName}" }) { cat ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color(0xFFFECACA)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = cat.categoryName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "Задач: ${cat.totalTasks} • Возвратов фотоотчётов: ${cat.rejectionCount} • Переносов: ${cat.carryoverCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFB91C1C),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (cat.sampleReason.isNotBlank()) {
                                        Text(
                                            text = "Типовая причина: «${cat.sampleReason}»",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Section 4: ITR Review Queue Bottlenecks
                    item {
                        Text(
                            text = "3. Очередь приёмки у ИТР (ожидают проверки: ${report.reviewQueueBottlenecks.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    if (report.reviewQueueBottlenecks.isEmpty()) {
                        item {
                            Text(
                                text = "Очередь приёмки ИТР пуста — все сданные задачи проверены вовремя.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF15803D)
                            )
                        }
                    } else {
                        items(report.reviewQueueBottlenecks, key = { "rev_${it.taskId}" }) { item ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (item.waitingDays >= 1L) Color(0xFFF59E0B) else Color(0xFFBAE6FD)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.taskTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${item.subdivisionName} • Сдал: ${item.assigneeName} • Проверяющий: ${item.reviewerName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Приоритет: ${item.priority.titleRu} • Фото: ${item.photoCount} шт.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF0369A1)
                                        )
                                    }
                                    Surface(
                                        color = if (item.waitingDays >= 1L) Color(0xFFFEF3C7) else Color(0xFFE0F2FE),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = if (item.waitingDays == 0L) "Сегодня" else "Ждёт ${item.waitingDays} дн.",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (item.waitingDays >= 1L) Color(0xFFB45309) else Color(0xFF0369A1),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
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
}
