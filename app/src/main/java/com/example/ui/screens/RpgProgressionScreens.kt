package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Canvas
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.CorporateEmployee
import com.example.data.model.CorporateRole
import com.example.data.model.TaskPriority
import com.example.data.seed.CorporateSeedData
import com.example.domain.rpg.Achievement
import com.example.domain.rpg.EmployeeRpgProfile
import com.example.domain.rpg.GamificationConfig
import com.example.domain.rpg.InventoryItem
import com.example.domain.rpg.InventoryItemCategory
import com.example.domain.rpg.LeaderboardPrivacy
import com.example.domain.rpg.Quest
import com.example.domain.rpg.QuestCadence
import com.example.domain.rpg.RpgProgressionEngine
import com.example.domain.rpg.RpgWorkspaceState
import com.example.domain.rpg.ServiceSpecialization
import com.example.domain.rpg.SkillBranch
import com.example.domain.rpg.UserLevel
import com.example.domain.rpg.UserStatus
import com.example.domain.rpg.WorkAvatarPreset
import com.example.domain.rpg.XpTransaction
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Сохраняет выбранное пользователем фото аватара во внутреннее хранилище приложения,
 * масштабируя до 512x512 для мгновенной загрузки без лишнего расхода памяти.
 */
fun saveCustomAvatarPhotoToInternalStorage(
    context: Context,
    sourceUri: Uri,
    employeeId: String
): String? {
    return runCatching {
        val dir = File(context.filesDir, "avatars")
        if (!dir.exists()) dir.mkdirs()
        val safeId = employeeId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "user" }
        val targetFile = File(dir, "avatar_${safeId}_${System.currentTimeMillis()}.jpg")

        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            val original = BitmapFactory.decodeStream(input) ?: return null
            val maxDim = 512
            val ratio = minOf(
                maxDim.toFloat() / original.width.coerceAtLeast(1),
                maxDim.toFloat() / original.height.coerceAtLeast(1),
                1f
            )
            val w = (original.width * ratio).roundToInt().coerceAtLeast(1)
            val h = (original.height * ratio).roundToInt().coerceAtLeast(1)
            val scaled = if (w != original.width || h != original.height) {
                Bitmap.createScaledBitmap(original, w, h, true)
            } else {
                original
            }
            FileOutputStream(targetFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
        } ?: return null

        // Удаляем старые файлы аватаров этого сотрудника
        dir.listFiles()?.forEach { f ->
            if (f.name.startsWith("avatar_${safeId}_") && f.absolutePath != targetFile.absolutePath) {
                runCatching { f.delete() }
            }
        }
        targetFile.absolutePath
    }.getOrNull()
}

/**
 * Современный живой иллюстративный портрет-аватар сотрудника с учётом статуса (роли и ранга/уровня)
 * и выбранного производственного образа из 24 пресетов участка.
 */
@Composable
fun ModernWorkAvatarPortrait(
    preset: WorkAvatarPreset,
    role: CorporateRole,
    level: Int,
    modifier: Modifier = Modifier
) {
    val status = remember(role, level) {
        RpgProgressionEngine.resolveUserStatus(role, level)
    }
    val accentColor = remember(preset.accentHex) { Color(preset.accentHex) }
    val bgColor = remember(preset.bgHex) { Color(preset.bgHex) }

    // Статусный цвет погон, каски и ауры в зависимости от роли и ранга (1..4)
    val statusTrimColor = remember(role, status.rankIndex) {
        when {
            role.isAdminOrHead -> Color(0xFFFFD54F) // Золотой командирский кант
            role == CorporateRole.ITR -> Color(0xFF38BDF8) // Кибер-голубой инженерный кант
            status.rankIndex >= 3 -> Color(0xFFF59E0B) // Янтарный кант Мастера/Бригадира
            else -> Color(0xFF34D399) // Изумрудный кант специалиста
        }
    }

    val isCyberOrTech = remember(preset.id) {
        preset.id in setOf(
            "av_plc_shaman",
            "av_metran_tamer",
            "av_cyber_fitter",
            "av_multimeter_knight",
            "av_scheme_archmage",
            "av_manometer_oracle",
            "av_deadline_therapist",
            "av_photo_sniper"
        )
    }
    val isNinjaOrArctic = remember(preset.id) {
        preset.id in setOf("av_cable_ninja", "av_arctic_shift_wolf", "av_estacada_hawk")
    }
    val isExecutiveLook = remember(role, preset.id) {
        role.isAdminOrHead || preset.id in setOf("av_journal_lord", "av_cathode_baron", "av_night_briefing_legend")
    }

    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        bgColor,
                        accentColor.copy(alpha = 0.55f),
                        Color(0xFF0F172A)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f

            // 1. Живое неоновое свечение и технологические дуги статуса на фоне
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.45f),
                        statusTrimColor.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(cx, h * 0.42f),
                    radius = w * 0.52f
                ),
                radius = w * 0.52f,
                center = Offset(cx, h * 0.42f)
            )

            // Статусное внутреннее кольцо-радар
            drawArc(
                color = statusTrimColor.copy(alpha = 0.35f),
                startAngle = -145f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(w * 0.10f, h * 0.10f),
                size = Size(w * 0.80f, h * 0.80f),
                style = Stroke(width = w * 0.028f, cap = StrokeCap.Round)
            )
            drawArc(
                color = accentColor.copy(alpha = 0.42f),
                startAngle = -15f,
                sweepAngle = 65f,
                useCenter = false,
                topLeft = Offset(w * 0.10f, h * 0.10f),
                size = Size(w * 0.80f, h * 0.80f),
                style = Stroke(width = w * 0.025f, cap = StrokeCap.Round)
            )

            // 2. Плечи и современная спецовка / китель по статусу
            val coatColor = when {
                isExecutiveLook -> Color(0xFF1E293B)
                role == CorporateRole.ITR -> Color(0xFF172554)
                else -> Color(0xFF1E3A8A)
            }
            val shouldersPath = Path().apply {
                moveTo(w * 0.14f, h * 1.02f)
                cubicTo(
                    w * 0.16f, h * 0.72f,
                    w * 0.32f, h * 0.67f,
                    cx, h * 0.67f
                )
                cubicTo(
                    w * 0.68f, h * 0.67f,
                    w * 0.84f, h * 0.72f,
                    w * 0.86f, h * 1.02f
                )
                close()
            }
            drawPath(path = shouldersPath, color = coatColor)

            // Светоотражающие сигнальные полосы / лацканы на форме
            drawLine(
                color = accentColor.copy(alpha = 0.9f),
                start = Offset(w * 0.31f, h * 0.74f),
                end = Offset(w * 0.36f, h * 0.98f),
                strokeWidth = w * 0.042f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = accentColor.copy(alpha = 0.9f),
                start = Offset(w * 0.69f, h * 0.74f),
                end = Offset(w * 0.64f, h * 0.98f),
                strokeWidth = w * 0.042f,
                cap = StrokeCap.Round
            )

            // V-образный воротник и галстук/молния по статусу
            val collarPath = Path().apply {
                moveTo(w * 0.40f, h * 0.68f)
                lineTo(cx, h * 0.84f)
                lineTo(w * 0.60f, h * 0.68f)
                close()
            }
            drawPath(
                path = collarPath,
                color = if (isExecutiveLook) Color(0xFFF8FAFC) else accentColor.copy(alpha = 0.35f)
            )
            if (isExecutiveLook) {
                // Галстук руководителя / главного специалиста
                drawLine(
                    color = statusTrimColor,
                    start = Offset(cx, h * 0.73f),
                    end = Offset(cx, h * 0.88f),
                    strokeWidth = w * 0.045f,
                    cap = StrokeCap.Round
                )
            }

            // Погоны статуса (лычки по рангу 1..4) на плечах
            val rankBars = status.rankIndex.coerceIn(1, 4)
            for (i in 0 until rankBars) {
                val offsetStep = i * (w * 0.036f)
                // Левый погон
                drawCircle(
                    color = statusTrimColor,
                    radius = w * 0.017f,
                    center = Offset(w * 0.25f + offsetStep, h * 0.75f - (i * h * 0.008f))
                )
                // Правый погон
                drawCircle(
                    color = statusTrimColor,
                    radius = w * 0.017f,
                    center = Offset(w * 0.75f - offsetStep, h * 0.75f - (i * h * 0.008f))
                )
            }

            // 3. Шея и голова персонажа
            val skinBase = Color(0xFFFED7AA)
            val skinShadow = Color(0xFFFDBA74)
            drawRoundRect(
                color = skinShadow,
                topLeft = Offset(cx - w * 0.08f, h * 0.57f),
                size = Size(w * 0.16f, h * 0.15f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
            )

            // Уши / гарнитура связи
            drawCircle(
                color = skinShadow,
                radius = w * 0.048f,
                center = Offset(cx - w * 0.21f, h * 0.46f)
            )
            drawCircle(
                color = skinShadow,
                radius = w * 0.048f,
                center = Offset(cx + w * 0.21f, h * 0.46f)
            )

            // Овал лица с мягким градиентом
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(skinBase, skinShadow),
                    startY = h * 0.28f,
                    endY = h * 0.64f
                ),
                topLeft = Offset(cx - w * 0.20f, h * 0.28f),
                size = Size(w * 0.40f, h * 0.35f),
                cornerRadius = CornerRadius(w * 0.18f, w * 0.18f)
            )

            // 4. Выразительное лицо: визор / кибер-очки / живые глаза и уверенная улыбка
            if (isNinjaOrArctic) {
                // Балаклава ниндзя КВВГ или полярный бафф зимнего обхода
                val maskPath = Path().apply {
                    moveTo(cx - w * 0.20f, h * 0.48f)
                    lineTo(cx + w * 0.20f, h * 0.48f)
                    lineTo(cx + w * 0.17f, h * 0.64f)
                    quadraticBezierTo(cx, h * 0.68f, cx - w * 0.17f, h * 0.64f)
                    close()
                }
                drawPath(
                    path = maskPath,
                    color = if (preset.id == "av_arctic_shift_wolf") Color(0xFF0284C7) else Color(0xFF0F172A)
                )
            } else {
                // Уверенная живая улыбка специалиста
                drawArc(
                    color = Color(0xFF7C2D12),
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(cx - w * 0.075f, h * 0.50f),
                    size = Size(w * 0.15f, h * 0.075f),
                    style = Stroke(width = w * 0.024f, cap = StrokeCap.Round)
                )
            }

            if (isCyberOrTech || role == CorporateRole.ITR) {
                // Современный светящийся AR-визор / тактические очки КИПиА и АСУТП
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            accentColor,
                            Color(0xFF38BDF8),
                            statusTrimColor
                        )
                    ),
                    topLeft = Offset(cx - w * 0.18f, h * 0.39f),
                    size = Size(w * 0.36f, h * 0.105f),
                    cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(cx - w * 0.18f, h * 0.39f),
                    size = Size(w * 0.36f, h * 0.105f),
                    cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
                    style = Stroke(width = w * 0.016f)
                )
                // Блик на визоре
                drawLine(
                    color = Color.White.copy(alpha = 0.8f),
                    start = Offset(cx - w * 0.12f, h * 0.42f),
                    end = Offset(cx - w * 0.03f, h * 0.42f),
                    strokeWidth = w * 0.02f,
                    cap = StrokeCap.Round
                )
            } else {
                // Живые глаза с бликами и бровями
                val leftEyeX = cx - w * 0.085f
                val rightEyeX = cx + w * 0.085f
                val eyeY = h * 0.445f

                drawCircle(color = Color(0xFF0F172A), radius = w * 0.030f, center = Offset(leftEyeX, eyeY))
                drawCircle(color = Color(0xFF0F172A), radius = w * 0.030f, center = Offset(rightEyeX, eyeY))
                // Живые блики в глазах
                drawCircle(
                    color = Color.White,
                    radius = w * 0.011f,
                    center = Offset(leftEyeX - w * 0.008f, eyeY - h * 0.008f)
                )
                drawCircle(
                    color = Color.White,
                    radius = w * 0.011f,
                    center = Offset(rightEyeX - w * 0.008f, eyeY - h * 0.008f)
                )
                // Выразительные брови
                drawLine(
                    color = Color(0xFF451A03),
                    start = Offset(leftEyeX - w * 0.04f, eyeY - h * 0.045f),
                    end = Offset(leftEyeX + w * 0.035f, eyeY - h * 0.052f),
                    strokeWidth = w * 0.022f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF451A03),
                    start = Offset(rightEyeX - w * 0.035f, eyeY - h * 0.052f),
                    end = Offset(rightEyeX + w * 0.04f, eyeY - h * 0.045f),
                    strokeWidth = w * 0.022f,
                    cap = StrokeCap.Round
                )

                if (isExecutiveLook) {
                    // Стильная статусная оправа очков руководителя
                    drawCircle(
                        color = statusTrimColor,
                        radius = w * 0.058f,
                        center = Offset(leftEyeX, eyeY),
                        style = Stroke(width = w * 0.016f)
                    )
                    drawCircle(
                        color = statusTrimColor,
                        radius = w * 0.058f,
                        center = Offset(rightEyeX, eyeY),
                        style = Stroke(width = w * 0.016f)
                    )
                    drawLine(
                        color = statusTrimColor,
                        start = Offset(leftEyeX + w * 0.055f, eyeY),
                        end = Offset(rightEyeX - w * 0.055f, eyeY),
                        strokeWidth = w * 0.015f
                    )
                }
            }

            // 5. Современная каска по статусу (Белая с золотой эмблемой у ИТР/Руководителей, яркая профильная у специалистов)
            val helmetMainColor = when {
                role.isAdminOrHead -> Color(0xFFF8FAFC) // Белая командирская каска
                role == CorporateRole.ITR -> Color(0xFFE2E8F0) // Светло-серебристая инженерная каска ИТР
                else -> accentColor // Яркая профильная каска специалиста
            }
            val helmetDomePath = Path().apply {
                moveTo(cx - w * 0.23f, h * 0.35f)
                cubicTo(
                    cx - w * 0.23f, h * 0.14f,
                    cx + w * 0.23f, h * 0.14f,
                    cx + w * 0.23f, h * 0.35f
                )
                close()
            }
            drawPath(path = helmetDomePath, color = helmetMainColor)

            // Центральное ребро жёсткости на каске
            drawRoundRect(
                color = statusTrimColor,
                topLeft = Offset(cx - w * 0.045f, h * 0.16f),
                size = Size(w * 0.09f, h * 0.15f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )

            // Козырёк каски
            drawRoundRect(
                color = statusTrimColor,
                topLeft = Offset(cx - w * 0.26f, h * 0.32f),
                size = Size(w * 0.52f, h * 0.055f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )

            // Налобный светодиодный фонарь / индикатор статуса на каске
            drawCircle(
                color = Color(0xFF0F172A),
                radius = w * 0.046f,
                center = Offset(cx, h * 0.28f)
            )
            drawCircle(
                color = if (role.isAdminOrHead) Color(0xFFFFD54F) else Color(0xFF38BDF8),
                radius = w * 0.028f,
                center = Offset(cx, h * 0.28f)
            )
        }

        // Крупный живой символ специализации в левом нижнем углу портрета
        Surface(
            shape = CircleShape,
            color = Color(0xFF0F172A).copy(alpha = 0.88f),
            border = BorderStroke(1.2.dp, statusTrimColor),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(2.dp)
                .size(22.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = preset.emojiSymbol,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Универсальный компонент аватара сотрудника с поддержкой:
 * 1) Собственного фото из галереи (через Photo Picker)
 * 2) 24 живых современных производственных образов с визуализацией статуса
 * 3) Бейджа уровня прямо на аватаре (в правом нижнем углу)
 */
@Composable
fun EmployeeAvatarWithLevelBadge(
    employee: CorporateEmployee,
    profile: EmployeeRpgProfile,
    level: Int,
    avatarSize: Dp = 68.dp,
    emojiFontSize: TextUnit = 28.sp,
    showLevelBadge: Boolean = true,
    showEditHintBadge: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val preset = remember(employee.id, profile.avatarPresetId) {
        RpgProgressionEngine.resolveAvatarPresetForEmployee(employee, profile)
    }
    val equippedFrame = remember(profile.inventory.equippedFrameId) {
        profile.inventory.equippedFrameId?.let { id ->
            RpgProgressionEngine.inventoryCatalog.firstOrNull { it.id == id }
        }
    }
    val ringColor = equippedFrame?.let { Color(it.accentHexLong) } ?: Color(preset.accentHex)
    val customPhotoFile = remember(profile.customAvatarUri) {
        profile.customAvatarUri.takeIf { it.isNotBlank() }?.let { path ->
            val file = File(path.removePrefix("file://"))
            if (file.exists() && file.length() > 0L) file else null
        }
    }

    Box(
        modifier = modifier
            .size(avatarSize + 6.dp)
            .let { base ->
                if (onClick != null) {
                    base
                        .clip(CircleShape)
                        .clickable { onClick() }
                } else {
                    base
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            border = BorderStroke(2.2.dp, ringColor),
            color = Color(preset.bgHex),
            modifier = Modifier.size(avatarSize)
        ) {
            if (customPhotoFile != null) {
                AsyncImage(
                    model = customPhotoFile,
                    contentDescription = "Аватар ${employee.shortName}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            } else {
                ModernWorkAvatarPortrait(
                    preset = preset,
                    role = employee.role,
                    level = level,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
        }

        if (showLevelBadge) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .testTag("avatar_level_badge_${employee.id}")
            ) {
                Text(
                    text = "$level",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        } else if (showEditHintBadge) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .size(22.dp)
                    .align(Alignment.BottomEnd)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Сменить аватар",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

/**
 * Диалог выбора аватара: загрузка собственного фото через системный Photo Picker (без разрешений)
 * или выбор одного из 24 живых производственных образов участка.
 */
@Composable
fun WorkAvatarPickerDialog(
    employee: CorporateEmployee,
    profile: EmployeeRpgProfile,
    onSelectAvatar: (avatarPresetId: String, customAvatarUri: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val currentPreset = remember(employee.id, profile.avatarPresetId) {
        RpgProgressionEngine.resolveAvatarPresetForEmployee(employee, profile)
    }
    val userLevel = remember(profile.totalXp) {
        RpgProgressionEngine.resolveUserLevel(profile.totalXp, GamificationConfig()).level
    }
    val userStatus = remember(employee.role, userLevel) {
        RpgProgressionEngine.resolveUserStatus(employee.role, userLevel)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedPath = saveCustomAvatarPhotoToInternalStorage(context, uri, employee.id)
            if (!savedPath.isNullOrBlank()) {
                onSelectAvatar(profile.avatarPresetId.ifBlank { currentPreset.id }, savedPath)
                onDismiss()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .padding(vertical = 16.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Аватар и производственный образ",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Статус: ${userStatus.titleRu} (ур. $userLevel) • Загрузите своё фото или выберите один из 24 образов",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Кнопки загрузки своего фото и сброса к образу
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("avatar_picker_upload_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddAPhoto,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Своё фото", style = MaterialTheme.typography.labelLarge)
                    }

                    if (profile.customAvatarUri.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                onSelectAvatar(currentPreset.id, "")
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("avatar_picker_clear_photo_button")
                        ) {
                            Text("Убрать фото", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                // Список 24 живых производственных аватаров (без избыточных фильтров, с полными названиями)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(RpgProgressionEngine.workAvatarCatalog, key = { it.id }) { preset ->
                        val isSelected = profile.customAvatarUri.isBlank() && currentPreset.id == preset.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                Color(preset.accentHex).copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color(preset.accentHex) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectAvatar(preset.id, "")
                                    onDismiss()
                                }
                                .testTag("avatar_preset_item_${preset.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(preset.bgHex),
                                    border = BorderStroke(2.dp, Color(preset.accentHex)),
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    ModernWorkAvatarPortrait(
                                        preset = preset,
                                        role = employee.role,
                                        level = userLevel,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = preset.titleRu,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = preset.subtitleRu,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Выбрано",
                                        tint = Color(preset.accentHex),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть")
            }
        }
    )
}

/**
 * Главный экран «Прогресс» (РПГ и Рейтинг), разбитый на 3 независимых внутренних таба:
 * - Таб 1 «Мой прогресс»: Личная карточка, серия, репутация (со сворачиваемой историей), мои квесты и достижения.
 * - Таб 2 «Рейтинг»: Компактный список сотрудников участка с фильтрами, Топ-3 / Показать всех, лог XP.
 * - Таб 3 «Инвентарь и Навыки»: Сетка предметов (2 колонки, LazyVerticalGrid) и дерево навыков.
 * Каждый таб скроллится независимо.
 */
@Composable
fun RpgProgressionScreen(
    activeEmployee: CorporateEmployee,
    availableEmployees: List<CorporateEmployee>,
    rpgState: RpgWorkspaceState,
    currentEpochDay: Long,
    onUpgradeSkill: (String) -> Unit,
    onResetSkillsForSeason: () -> Unit,
    onEquipInventoryItem: (String) -> Unit,
    onUseStreakRecovery: () -> Unit,
    onActivatePrestige: () -> Unit,
    onSetLeaderboardPrivacy: (LeaderboardPrivacy) -> Unit,
    onAdjustEmployeeRpg: (CorporateEmployee, Int, Int, String) -> Unit,
    onUpdateAvatar: (String, String) -> Unit = { _, _ -> }
) {
    val viewerProfile = remember(rpgState, activeEmployee) {
        rpgState.profileForEmployee(activeEmployee)
    }
    val viewerLevel = remember(viewerProfile.totalXp, rpgState.config) {
        RpgProgressionEngine.resolveUserLevel(viewerProfile.totalXp, rpgState.config)
    }
    val siteStatsUnlocked = remember(activeEmployee, rpgState) {
        RpgProgressionEngine.hasUnlockedSitePersonnelBriefStats(activeEmployee, rpgState)
    }
    val visibleEmployees = remember(activeEmployee, availableEmployees, rpgState) {
        RpgProgressionEngine.resolveSitePersonnelForBriefStats(activeEmployee, availableEmployees, rpgState)
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Мой прогресс, 1 = Рейтинг, 2 = Инвентарь и Навыки
    var inspectedEmployeeId by remember(activeEmployee.id) { mutableStateOf(activeEmployee.id) }
    val targetEmployee = remember(inspectedEmployeeId, visibleEmployees, activeEmployee) {
        visibleEmployees.firstOrNull { it.id == inspectedEmployeeId } ?: activeEmployee
    }
    val isSelf = targetEmployee.id == activeEmployee.id
    val profile = remember(rpgState, targetEmployee) {
        rpgState.profileForEmployee(targetEmployee)
    }
    val userLevel = remember(profile.totalXp, rpgState.config) {
        RpgProgressionEngine.resolveUserLevel(profile.totalXp, rpgState.config)
    }
    val userStatus = remember(targetEmployee.role, userLevel.level) {
        RpgProgressionEngine.resolveUserStatus(targetEmployee.role, userLevel.level)
    }

    var adjustTarget by remember { mutableStateOf<CorporateEmployee?>(null) }
    var showPrestigeConfirm by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showAvatarPicker by remember { mutableStateOf(false) }
    var showFullProfileDetailsDialog by remember { mutableStateOf(false) }

    val tabTitles = listOf("Мой прогресс", "Рейтинг", "Инвентарь и Навыки")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("rpg_progression_screen_list")
    ) {
        // Верхняя панель с 3 внутренними табами
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Если просматриваем чужой профиль из рейтинга — компактная плашка возврата к своему профилю
                if (!isSelf) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { inspectedEmployeeId = activeEmployee.id }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Обзор профиля: ${targetEmployee.shortName}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Вернуться к себе ›",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rpg_internal_tab_row")
                ) {
                    tabTitles.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("rpg_subtab_$index")
                        )
                    }
                }
            }
        }

        // Независимый скролл для каждого из 3 табов
        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            when (selectedTab) {
                0 -> RpgMyProgressTabContent(
                    targetEmployee = targetEmployee,
                    isSelf = isSelf,
                    canAdjust = RpgProgressionEngine.canAdjustProgression(activeEmployee),
                    profile = profile,
                    level = userLevel,
                    status = userStatus,
                    rpgState = rpgState,
                    currentEpochDay = currentEpochDay,
                    onOpenAvatarPicker = { if (isSelf) showAvatarPicker = true },
                    onOpenProfileDetails = { showFullProfileDetailsDialog = true },
                    onJumpToSkillsTab = { selectedTab = 2 },
                    onRequestAdjust = { adjustTarget = targetEmployee },
                    onRequestPrestige = { showPrestigeConfirm = true },
                    onUseStreakRecovery = onUseStreakRecovery
                )

                1 -> RpgRatingTabContent(
                    viewer = activeEmployee,
                    viewerLevel = viewerLevel,
                    targetEmployee = targetEmployee,
                    siteStatsUnlocked = siteStatsUnlocked,
                    siteEmployees = visibleEmployees,
                    allAvailableEmployees = availableEmployees,
                    profile = profile,
                    rpgState = rpgState,
                    isSelf = isSelf,
                    onSelectEmployee = { empId ->
                        inspectedEmployeeId = empId
                    },
                    onInspectEmployeeInProgressTab = { empId ->
                        inspectedEmployeeId = empId
                        selectedTab = 0
                    },
                    onRequestAdjust = { emp -> adjustTarget = emp },
                    onSetPrivacy = onSetLeaderboardPrivacy
                )

                2 -> RpgInventoryAndSkillsGridTabContent(
                    targetEmployee = targetEmployee,
                    profile = profile,
                    userLevel = userLevel.level,
                    rpgState = rpgState,
                    isSelf = isSelf,
                    onOpenAvatarPicker = { if (isSelf) showAvatarPicker = true },
                    onEquipItem = onEquipInventoryItem,
                    onUpgradeSkill = onUpgradeSkill,
                    onRequestReset = { showResetConfirm = true }
                )
            }
        }
    }

    if (showAvatarPicker) {
        WorkAvatarPickerDialog(
            employee = activeEmployee,
            profile = viewerProfile,
            onSelectAvatar = onUpdateAvatar,
            onDismiss = { showAvatarPicker = false }
        )
    }

    if (showFullProfileDetailsDialog) {
        EmployeeFullOrganizationDetailDialog(
            employee = targetEmployee,
            profile = profile,
            level = userLevel,
            status = userStatus,
            seasonTitle = rpgState.currentSeason.titleRu,
            onOpenAvatarPicker = {
                showFullProfileDetailsDialog = false
                if (isSelf) showAvatarPicker = true
            },
            onDismiss = { showFullProfileDetailsDialog = false }
        )
    }

    adjustTarget?.let { target ->
        ManualRpgAdjustDialog(
            targetEmployee = target,
            onDismiss = { adjustTarget = null },
            onConfirm = { xpDelta, repDelta, reason ->
                onAdjustEmployeeRpg(target, xpDelta, repDelta, reason)
                adjustTarget = null
            }
        )
    }

    if (showPrestigeConfirm) {
        AlertDialog(
            onDismissRequest = { showPrestigeConfirm = false },
            title = { Text("Активация Престижа") },
            text = {
                val bonusPct = ((profile.prestige.prestigeLevel + 1) *
                    rpgState.config.prestigePermanentBonusPerLevel * 100).roundToInt()
                Text(
                    "Вы достигли максимального ${rpgState.config.maxLevel} уровня! Переход на Престиж обнулит текущий уровень до 1, но выдаст эмблему Престиж ${profile.prestige.prestigeLevel + 1}, +2 SP и постоянный множитель XP +$bonusPct%."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPrestigeConfirm = false
                        onActivatePrestige()
                    },
                    modifier = Modifier.testTag("confirm_prestige_button")
                ) {
                    Text("Активировать")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrestigeConfirm = false }) { Text("Отмена") }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Сезонный сброс навыков") },
            text = {
                val penalty = rpgState.config.seasonalResetSpPenalty
                Text(
                    "Сброс доступен 1 раз за сезон (${rpgState.currentSeason.titleRu}). Будут сброшены все изученные навыки со штрафом -$penalty SP. Продолжить?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetSkillsForSeason()
                    },
                    modifier = Modifier.testTag("confirm_skill_reset_button")
                ) {
                    Text("Сбросить")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Отмена") }
            }
        )
    }
}

/**
 * Встраиваемый контент прогрессии (для совместимости с другими экранами).
 */
@Composable
fun RpgProgressionHubContent(
    activeEmployee: CorporateEmployee,
    availableEmployees: List<CorporateEmployee>,
    rpgState: RpgWorkspaceState,
    currentEpochDay: Long,
    onUpgradeSkill: (String) -> Unit,
    onResetSkillsForSeason: () -> Unit,
    onEquipInventoryItem: (String) -> Unit,
    onUseStreakRecovery: () -> Unit,
    onActivatePrestige: () -> Unit,
    onSetLeaderboardPrivacy: (LeaderboardPrivacy) -> Unit,
    onAdjustEmployeeRpg: (CorporateEmployee, Int, Int, String) -> Unit,
    onUpdateAvatar: (String, String) -> Unit = { _, _ -> }
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 560.dp, max = 920.dp)
            .testTag("rpg_progression_hub")
    ) {
        RpgProgressionScreen(
            activeEmployee = activeEmployee,
            availableEmployees = availableEmployees,
            rpgState = rpgState,
            currentEpochDay = currentEpochDay,
            onUpgradeSkill = onUpgradeSkill,
            onResetSkillsForSeason = onResetSkillsForSeason,
            onEquipInventoryItem = onEquipInventoryItem,
            onUseStreakRecovery = onUseStreakRecovery,
            onActivatePrestige = onActivatePrestige,
            onSetLeaderboardPrivacy = onSetLeaderboardPrivacy,
            onAdjustEmployeeRpg = onAdjustEmployeeRpg,
            onUpdateAvatar = onUpdateAvatar
        )
    }
}

/**
 * ТАБ 1: «Мой прогресс»
 * - Личная карточка (крупный аватар с бейджем уровня, должность 1 строкой, контрастный прогресс-бар XP,
 *   яркая акцентная кнопка SP, мелкий серый текст бонуса ранга с иконкой (i))
 * - Серия и Репутация (две равные карточки-плитки с крупными цифрами)
 * - Сворачиваемая «История репутации» (Expandable Card) с иконками действий и семантическими цветами +3/-2
 * - Активные квесты и достижения
 */
@Composable
private fun RpgMyProgressTabContent(
    targetEmployee: CorporateEmployee,
    isSelf: Boolean,
    canAdjust: Boolean,
    profile: EmployeeRpgProfile,
    level: UserLevel,
    status: UserStatus,
    rpgState: RpgWorkspaceState,
    currentEpochDay: Long,
    onOpenAvatarPicker: () -> Unit,
    onOpenProfileDetails: () -> Unit,
    onJumpToSkillsTab: () -> Unit,
    onRequestAdjust: () -> Unit,
    onRequestPrestige: () -> Unit,
    onUseStreakRecovery: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("rpg_tab_my_progress_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            RpgHeroSummaryCard(
                targetEmployee = targetEmployee,
                isSelf = isSelf,
                canAdjust = canAdjust,
                profile = profile,
                level = level,
                status = status,
                config = rpgState.config,
                onOpenAvatarPicker = onOpenAvatarPicker,
                onOpenProfileDetails = onOpenProfileDetails,
                onClickSpButton = onJumpToSkillsTab,
                onRequestAdjust = onRequestAdjust,
                onRequestPrestige = onRequestPrestige
            )
        }

        item {
            RpgReputationAndStreakSection(
                profile = profile,
                config = rpgState.config,
                isSelf = isSelf,
                onUseStreakRecovery = onUseStreakRecovery
            )
        }

        item {
            RpgQuestsAndAchievementsSection(
                targetEmployee = targetEmployee,
                profile = profile,
                rpgState = rpgState,
                currentEpochDay = currentEpochDay
            )
        }
    }
}

/**
 * Обновлённая карточка профиля (Таб 1 «Мой прогресс»):
 * - Крупный аватар (68.dp) с бейджем уровня прямо на аватаре
 * - Имя: titleMedium (Bold)
 * - Должность и участок сокращены до одной строки (bodyMedium), полное название ООО... вынесено в детальный профиль
 * - Контрастный прогресс-бар XP
 * - Яркая акцентная кнопка с очками навыков (SP), переключающая на вкладку «Инвентарь и Навыки»
 * - Мелкий серый текст бонуса ранга с иконкой информации (i)
 */
@Composable
private fun RpgHeroSummaryCard(
    targetEmployee: CorporateEmployee,
    isSelf: Boolean,
    canAdjust: Boolean,
    profile: EmployeeRpgProfile,
    level: UserLevel,
    status: UserStatus,
    config: GamificationConfig,
    onOpenAvatarPicker: () -> Unit,
    onOpenProfileDetails: () -> Unit,
    onClickSpButton: () -> Unit,
    onRequestAdjust: () -> Unit,
    onRequestPrestige: () -> Unit
) {
    val cleanSub = remember(targetEmployee.groupName) {
        CorporateSeedData.sanitizeSubdivisionName(targetEmployee.groupName)
    }
    val cleanPos = remember(targetEmployee.position, targetEmployee.role) {
        CorporateSeedData.sanitizePositionName(targetEmployee.position, targetEmployee.role)
    }
    val cleanSite = remember(targetEmployee.siteName, cleanSub) {
        CorporateSeedData.sanitizeSiteOrLocation(
            raw = targetEmployee.siteName,
            fallbackSubdivision = cleanSub
        )
    }
    val avatarPreset = remember(targetEmployee.id, profile.avatarPresetId) {
        RpgProgressionEngine.resolveAvatarPresetForEmployee(targetEmployee, profile)
    }
    val equippedTitle = remember(profile.inventory.equippedTitleId) {
        profile.inventory.equippedTitleId?.let { id ->
            RpgProgressionEngine.inventoryCatalog.firstOrNull { it.id == id }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rpg_hero_profile_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Крупный аватар с бейджем уровня прямо на аватаре
                EmployeeAvatarWithLevelBadge(
                    employee = targetEmployee,
                    profile = profile,
                    level = level.level,
                    avatarSize = 68.dp,
                    emojiFontSize = 30.sp,
                    showLevelBadge = true,
                    onClick = if (isSelf) onOpenAvatarPicker else onOpenProfileDetails,
                    modifier = Modifier.testTag("rpg_hero_avatar")
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = targetEmployee.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Статус + роль + престиж
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RoleStatusBadgeChip(
                            role = targetEmployee.role,
                            customLabel = "${status.titleRu} • ${targetEmployee.role.shortTitleRu}"
                        )
                        if (profile.prestige.prestigeLevel > 0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFD97706).copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = profile.prestige.emblemTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFB45309),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // Должность и участок строго одной строкой
                    Text(
                        text = "$cleanPos • $cleanSite",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("rpg_hero_single_line_position")
                    )

                    // Образ аватара / экипированный титул + кнопка детального профиля
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = equippedTitle?.nameRu ?: "«${avatarPreset.titleRu}»",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isSelf) {
                            Text(
                                text = "• Изменить образ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onOpenAvatarPicker() }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Яркая акцентная кликабельная кнопка очков навыков (SP)
                Surface(
                    onClick = onClickSpButton,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 2.dp,
                    modifier = Modifier.testTag("rpg_sp_accent_button")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${profile.skillPointsAvailable} SP",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Text(
                            text = "навыки ›",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            // Контрастный блок прогресс-бара XP
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (level.isMaxLevel) {
                            "Макс. уровень ${level.level}/${config.maxLevel}"
                        } else {
                            "Уровень ${level.level} → ${level.level + 1}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (level.isMaxLevel) {
                            "${level.totalXp} XP • Сезон: ${profile.seasonXp}"
                        } else {
                            "${level.totalXp} / ${level.nextLevelXp} XP (Сезон: ${profile.seasonXp})"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Высококонтрастный прогресс-бар
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(6.dp)
                        )
                ) {
                    LinearProgressIndicator(
                        progress = { level.progressFraction.coerceIn(0.03f, 1f) },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.Transparent
                    )
                }

                // Мелкий серый текст бонуса ранга с иконкой информации (i)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenProfileDetails() }
                        .padding(vertical = 2.dp)
                        .testTag("rpg_rank_bonus_info_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Информация о профиле и бонусе ранга",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Бонус ранга: ${status.perkRu}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Реквизиты ›",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (canAdjust || (isSelf && level.isMaxLevel)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isSelf && level.isMaxLevel) {
                        Button(
                            onClick = onRequestPrestige,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("rpg_prestige_button")
                        ) {
                            Icon(Icons.Default.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Престиж")
                        }
                    }
                    if (canAdjust) {
                        OutlinedButton(
                            onClick = onRequestAdjust,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("rpg_manual_adjust_button")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Корректировка XP/Реп.")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Диалог детальной информации о профиле сотрудника (куда вынесено полное название организации ООО...,
 * подразделение, участок и подробности ранга, чтобы не перегружать карточку).
 */
@Composable
private fun EmployeeFullOrganizationDetailDialog(
    employee: CorporateEmployee,
    profile: EmployeeRpgProfile,
    level: UserLevel,
    status: UserStatus,
    seasonTitle: String,
    onOpenAvatarPicker: () -> Unit,
    onDismiss: () -> Unit
) {
    val cleanSub = CorporateSeedData.sanitizeSubdivisionName(employee.groupName)
    val cleanPos = CorporateSeedData.sanitizePositionName(employee.position, employee.role)
    val cleanSite = CorporateSeedData.sanitizeSiteOrLocation(employee.siteName, cleanSub)
    val preset = RpgProgressionEngine.resolveAvatarPresetForEmployee(employee, profile)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EmployeeAvatarWithLevelBadge(
                    employee = employee,
                    profile = profile,
                    level = level.level,
                    avatarSize = 52.dp,
                    emojiFontSize = 22.sp
                )
                Column {
                    Text(
                        text = employee.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Образ: «${preset.titleRu}»",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Организация: ${CorporateSeedData.DEFAULT_ORG_NAME}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Подразделение: $cleanSub",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Участок / служба: $cleanSite",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Должность: $cleanPos (${employee.role.titleRu})",
                    style = MaterialTheme.typography.bodyMedium
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Ранг: ${status.titleRu} (Уровень ${level.level})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Бонус ранга: ${status.perkRu}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Текущий сезон: $seasonTitle",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenAvatarPicker) {
                Text("Сменить аватар")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть")
            }
        }
    )
}

/**
 * Рефакторинг блока «Репутация и Серия»:
 * - Две равные карточки-плитки («Серия» и «Репутация») с акцентом на крупных цифрах (1 дн., 65/100)
 *   и мелкими серыми подписями («Рекорд: 1 дн.», «Надёжный исполнитель»).
 * - Сворачиваемый блок «История репутации» (Expandable Card) с кнопкой «Показать историю (N)»,
 *   иконками действий, серым текстом и семантическими цветами зеленый/красный только для цифр +3/-2.
 */
@Composable
private fun RpgReputationAndStreakSection(
    profile: EmployeeRpgProfile,
    config: GamificationConfig,
    isSelf: Boolean,
    onUseStreakRecovery: () -> Unit
) {
    val streakMult = RpgProgressionEngine.streakMultiplierFor(profile.streak.currentDays, config)
    val repColor = when {
        profile.reputation.score >= 75 -> Color(0xFF16A34A)
        profile.reputation.score >= 45 -> MaterialTheme.colorScheme.primary
        else -> Color(0xFFDC2626)
    }
    var isHistoryExpanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Две равные карточки-плитки: Серия и Репутация
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Плитка 1: Серия
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (profile.streak.isAtRisk) Color(0xFFD97706) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("rpg_streak_tile")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = "Серия",
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Серия",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${profile.streak.currentDays} дн.",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (profile.streak.isAtRisk) {
                            "Риск сброса! Рекорд: ${profile.streak.bestDays} дн."
                        } else {
                            "Рекорд: ${profile.streak.bestDays} дн. • ×$streakMult"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (profile.streak.isAtRisk) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Плитка 2: Репутация
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .weight(1f)
                    .testTag("rpg_reputation_tile")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Репутация",
                            tint = repColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Репутация",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${profile.reputation.score}/100",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = profile.reputation.tierTitleRu,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (isSelf && profile.streak.isAtRisk && profile.inventory.streakRecoveryTokens > 0) {
            Button(
                onClick = onUseStreakRecovery,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("rpg_recover_streak_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Восстановить серию (-1 жетон, доступно: ${profile.inventory.streakRecoveryTokens})")
            }
        }

        // Сворачиваемый блок «История репутации» (Expandable Card)
        if (profile.reputation.history.isNotEmpty()) {
            val historyCount = profile.reputation.history.size
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rpg_reputation_history_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { isHistoryExpanded = !isHistoryExpanded }
                            .testTag("rpg_reputation_history_toggle"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isHistoryExpanded) {
                                    "Скрыть историю ($historyCount)"
                                } else {
                                    "Показать историю ($historyCount)"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = if (isHistoryExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isHistoryExpanded) "Свернуть" else "Развернуть",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = isHistoryExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            profile.reputation.history.take(12).forEach { entry ->
                                val isPositive = entry.delta >= 0
                                val deltaStr = if (isPositive) "+${entry.delta}" else "${entry.delta}"
                                val deltaClr = if (isPositive) Color(0xFF16A34A) else Color(0xFFDC2626)
                                val reasonLower = entry.reason.lowercase()
                                val actionIcon: ImageVector = when {
                                    reasonLower.contains("квест") -> Icons.Default.AutoAwesome
                                    reasonLower.contains("достиж") -> Icons.Default.EmojiEvents
                                    reasonLower.contains("отклон") || reasonLower.contains("перенос") || entry.delta < 0 ->
                                        Icons.Default.ReportProblem
                                    reasonLower.contains("подтверж") || reasonLower.contains("приёмк") ->
                                        Icons.Default.Verified
                                    else -> Icons.Default.CheckCircle
                                }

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
                                            imageVector = actionIcon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = entry.reason.ifBlank { "Изменение репутации" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = deltaStr,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = deltaClr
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
 * Секция активных квестов и достижений (внутри Таба 1 «Мой прогресс»).
 */
@Composable
private fun RpgQuestsAndAchievementsSection(
    targetEmployee: CorporateEmployee,
    profile: EmployeeRpgProfile,
    rpgState: RpgWorkspaceState,
    currentEpochDay: Long
) {
    val weekNum = currentEpochDay / 7L
    val availableQuests = remember(targetEmployee.role) {
        RpgProgressionEngine.questCatalog.filter {
            targetEmployee.role.hierarchyWeight >= it.minRoleWeight
        }
    }
    var showAllAchievements by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Карточка: Мои квесты
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Мои квесты",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                availableQuests.forEach { quest ->
                    val periodKey = when (quest.cadence) {
                        QuestCadence.DAILY -> "D_$currentEpochDay"
                        QuestCadence.WEEKLY -> "W_$weekNum"
                        QuestCadence.SEASONAL -> "S_${rpgState.currentSeason.id}"
                        QuestCadence.STORY -> "STORY"
                    }
                    val qp = profile.questProgress.firstOrNull { it.questId == quest.id && it.periodKey == periodKey }
                    val curCount = (qp?.currentCount ?: 0).coerceAtMost(quest.targetCount)
                    val done = qp?.rewarded == true
                    QuestRowCard(quest = quest, currentCount = curCount, done = done)
                }
            }
        }

        // Карточка: Достижения
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            val unlockedMap = profile.achievements.associateBy { it.achievementId }
            val allAchievements = RpgProgressionEngine.achievementCatalog
            val displayedAchievements = if (showAllAchievements) allAchievements else allAchievements.take(4)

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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Достижения (${unlockedMap.size}/${allAchievements.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (allAchievements.size > 4) {
                        TextButton(onClick = { showAllAchievements = !showAllAchievements }) {
                            Text(
                                text = if (showAllAchievements) "Свернуть" else "Показать все",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                displayedAchievements.forEach { ach ->
                    AchievementRowCard(
                        achievement = ach,
                        unlocked = unlockedMap.containsKey(ach.id)
                    )
                }
            }
        }
    }
}

/**
 * ТАБ 2: «Рейтинг»
 * - Список сотрудников участка с фильтрами (Все, Руководители/ИТР, Рабочие)
 * - Компактные карточки сотрудников без лишних цветных рамок:
 *   Аватар с бейджем уровня, Имя (titleMedium Bold) + цветной бейдж (Chip) «Руководитель» / «ИТР» рядом с именем,
 *   Должность одной строкой (bodyMedium), компактный прогресс-бар XP и кол-во SP.
 * - По умолчанию отображается Топ-3, остальные скрыты за кнопку «Показать всех (N)».
 * - Сохранено правило открытия краткой статистики персонала участка после получения 3-го уровня для рабочих и ИТР.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RpgRatingTabContent(
    viewer: CorporateEmployee,
    viewerLevel: UserLevel,
    targetEmployee: CorporateEmployee,
    siteStatsUnlocked: Boolean,
    siteEmployees: List<CorporateEmployee>,
    allAvailableEmployees: List<CorporateEmployee>,
    profile: EmployeeRpgProfile,
    rpgState: RpgWorkspaceState,
    isSelf: Boolean,
    onSelectEmployee: (String) -> Unit,
    onInspectEmployeeInProgressTab: (String) -> Unit,
    onRequestAdjust: (CorporateEmployee) -> Unit,
    onSetPrivacy: (LeaderboardPrivacy) -> Unit
) {
    val cleanSub = remember(viewer.groupName) {
        CorporateSeedData.sanitizeSubdivisionName(viewer.groupName)
    }
    val cleanSite = remember(viewer.siteName, cleanSub) {
        CorporateSeedData.sanitizeSiteOrLocation(
            raw = viewer.siteName,
            fallbackSubdivision = cleanSub
        )
    }
    val unlockLvl = RpgProgressionEngine.SITE_PERSONNEL_STATS_UNLOCK_LEVEL
    val xpForLevel3 = remember(rpgState.config) {
        rpgState.config.xpRequiredForLevel(unlockLvl)
    }

    var roleFilter by remember { mutableIntStateOf(0) } // 0 = Все, 1 = Руководители и ИТР, 2 = Рабочие
    var showAllEmployees by remember { mutableStateOf(false) }
    var isXpLogExpanded by remember { mutableStateOf(false) }

    val sortedSiteEmployees = remember(siteEmployees, rpgState, roleFilter) {
        siteEmployees
            .filter { emp ->
                when (roleFilter) {
                    1 -> emp.role != CorporateRole.WORKER
                    2 -> emp.role == CorporateRole.WORKER
                    else -> true
                }
            }
            .sortedWith(
                compareByDescending<CorporateEmployee> { emp ->
                    rpgState.profileForEmployee(emp).totalXp
                }.thenBy { it.fullName }
            )
    }

    val displayedEmployees = remember(sortedSiteEmployees, showAllEmployees) {
        if (showAllEmployees || sortedSiteEmployees.size <= 3) {
            sortedSiteEmployees
        } else {
            sortedSiteEmployees.take(3)
        }
    }

    val empTransactions = remember(rpgState.transactions, targetEmployee.id, targetEmployee.email) {
        val canonicalId = com.example.data.model.SiteMemberDocument.canonicalMemberId(targetEmployee.id, targetEmployee.email)
        val normId = targetEmployee.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val validIds = setOf(targetEmployee.id, canonicalId, normId)
        rpgState.transactions.filter { it.employeeId in validIds }.take(20)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("rpg_tab_rating_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Заголовок участка, фильтры и проверка 3-го уровня для рабочих и ИТР
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rpg_site_personnel_stats_section")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rpg_site_personnel_stats_header"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (siteStatsUnlocked) Icons.Default.Groups else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (siteStatsUnlocked) MaterialTheme.colorScheme.primary else Color(0xFFD97706),
                                modifier = Modifier.size(22.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Рейтинг участка ($cleanSite)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (siteStatsUnlocked) {
                                        "${rpgState.currentSeason.titleRu} • Участников: ${siteEmployees.size}"
                                    } else {
                                        "Краткая статистика коллег открывается с $unlockLvl-го уровня"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (siteStatsUnlocked) {
                                Color(0xFF16A34A).copy(alpha = 0.14f)
                            } else {
                                Color(0xFFD97706).copy(alpha = 0.14f)
                            }
                        ) {
                            Text(
                                text = if (siteStatsUnlocked) {
                                    "Ур.${viewerLevel.level}"
                                } else {
                                    "Ур.${viewerLevel.level}/$unlockLvl"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (siteStatsUnlocked) Color(0xFF16A34A) else Color(0xFFB45309),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (!siteStatsUnlocked) {
                        val remainingXp = (xpForLevel3 - viewerLevel.totalXp).coerceAtLeast(0)
                        val progressTo3 = if (xpForLevel3 <= 0) 1f else (viewerLevel.totalXp.toFloat() / xpForLevel3.toFloat()).coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Прогресс до $unlockLvl-го уровня",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${viewerLevel.totalXp} / $xpForLevel3 XP (осталось $remainingXp XP)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progressTo3 },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = Color(0xFFD97706),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Text(
                                text = "После получения $unlockLvl-го уровня для рабочих и ИТР открывается краткая статистика и рейтинг персонала своего участка ($cleanSite).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        // Фильтры списка сотрудников участка
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val filterLabels = listOf(
                                "Все (${siteEmployees.size})",
                                "ИТР и Руководители",
                                "Рабочие"
                            )
                            filterLabels.forEachIndexed { idx, label ->
                                FilterChip(
                                    selected = roleFilter == idx,
                                    onClick = { roleFilter = idx },
                                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                    modifier = Modifier.testTag("rpg_rating_filter_$idx")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Компактные карточки сотрудников (Топ-3 по умолчанию + кнопка «Показать всех»)
        if (siteStatsUnlocked) {
            items(displayedEmployees, key = { it.id }) { emp ->
                val rankIndex = sortedSiteEmployees.indexOfFirst { it.id == emp.id } + 1
                val empProfile = rpgState.profileForEmployee(emp)
                val empLevel = RpgProgressionEngine.resolveUserLevel(empProfile.totalXp, rpgState.config)
                val empStatus = RpgProgressionEngine.resolveUserStatus(emp.role, empLevel.level)
                val canAdjustEmp = RpgProgressionEngine.canAdjustProgression(viewer)

                CompactEmployeeRatingCard(
                    rankPosition = rankIndex,
                    employee = emp,
                    isSelf = emp.id == viewer.id,
                    isSelected = emp.id == targetEmployee.id,
                    profile = empProfile,
                    level = empLevel,
                    status = empStatus,
                    canAdjust = canAdjustEmp,
                    onClick = {
                        onSelectEmployee(emp.id)
                        onInspectEmployeeInProgressTab(emp.id)
                    },
                    onRequestAdjust = { onRequestAdjust(emp) }
                )
            }

            if (sortedSiteEmployees.size > 3) {
                item {
                    OutlinedButton(
                        onClick = { showAllEmployees = !showAllEmployees },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("rpg_rating_show_all_button")
                    ) {
                        Icon(
                            imageVector = if (showAllEmployees) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (showAllEmployees) {
                                "Показать только Топ-3"
                            } else {
                                "Показать всех (${sortedSiteEmployees.size})"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Настройки приватности и сворачиваемый Журнал транзакций XP
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isSelf) {
                        Text(
                            text = "Приватность в рейтинге участка:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LeaderboardPrivacy.entries.forEach { priv ->
                                FilterChip(
                                    selected = profile.leaderboardPrivacy == priv,
                                    onClick = { onSetPrivacy(priv) },
                                    label = { Text(priv.titleRu, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("rpg_privacy_${priv.code}")
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { isXpLogExpanded = !isXpLogExpanded }
                            .testTag("rpg_xp_log_toggle"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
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
                                text = "Журнал начислений XP (${empTransactions.size})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = if (isXpLogExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = isXpLogExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (empTransactions.isEmpty()) {
                                Text(
                                    text = "Пока нет начислений XP. Завершите или подтвердите задачу, чтобы получить опыт.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                empTransactions.forEach { tx ->
                                    XpTransactionRow(tx = tx)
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
 * Компактная карточка сотрудника для Таба «Рейтинг»:
 * - Убраны тяжелые цветные обводки вокруг карточек
 * - Оставлены только: Аватар с уровнем, Имя (titleMedium Bold), цветной бейдж статуса («Руководитель» и др.) рядом с именем,
 *   Должность одной строкой (bodyMedium), Компактный прогресс-бар XP и кол-во SP.
 */
@Composable
private fun CompactEmployeeRatingCard(
    rankPosition: Int,
    employee: CorporateEmployee,
    isSelf: Boolean,
    isSelected: Boolean,
    profile: EmployeeRpgProfile,
    level: UserLevel,
    status: UserStatus,
    canAdjust: Boolean,
    onClick: () -> Unit,
    onRequestAdjust: () -> Unit
) {
    val cleanSub = remember(employee.groupName) {
        CorporateSeedData.sanitizeSubdivisionName(employee.groupName)
    }
    val cleanPos = remember(employee.position, employee.role) {
        CorporateSeedData.sanitizePositionName(employee.position, employee.role)
    }
    val cleanSite = remember(employee.siteName, cleanSub) {
        CorporateSeedData.sanitizeSiteOrLocation(
            raw = employee.siteName,
            fallbackSubdivision = cleanSub
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelf) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .testTag("rpg_site_card_${employee.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Аватар с бейджем уровня прямо на нём
                EmployeeAvatarWithLevelBadge(
                    employee = employee,
                    profile = profile,
                    level = level.level,
                    avatarSize = 52.dp,
                    emojiFontSize = 23.sp,
                    showLevelBadge = true
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    // Имя + цветной бейдж статуса (Руководитель / Старший ИТР / Рабочий) рядом с именем
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "#$rankPosition ${employee.shortName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        RoleStatusBadgeChip(
                            role = employee.role,
                            customLabel = if (employee.role.isAdminOrHead) "Руководитель" else status.titleRu
                        )
                    }

                    // Должность и участок строго одной строкой
                    Text(
                        text = "$cleanPos • $cleanSite",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Компактный бейдж количества SP
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${profile.skillPointsAvailable} SP",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    if (canAdjust) {
                        IconButton(
                            onClick = onRequestAdjust,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Корректировка XP",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Компактный прогресс-бар XP
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LinearProgressIndicator(
                    progress = { level.progressFraction.coerceIn(0.03f, 1f) },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                )
                Text(
                    text = "${level.totalXp}/${level.nextLevelXp} XP",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/**
 * Цветной бейдж (Chip) для выделения статуса сотрудника («Руководитель», «ИТР», «Рабочий») рядом с именем
 * вместо тяжелых цветных рамок вокруг всей карточки.
 */
@Composable
private fun RoleStatusBadgeChip(
    role: CorporateRole,
    customLabel: String
) {
    val (bgColor, textColor) = when (role) {
        CorporateRole.ADMIN, CorporateRole.HEAD ->
            Color(0xFFD97706).copy(alpha = 0.16f) to Color(0xFFD97706)
        CorporateRole.ITR ->
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) to MaterialTheme.colorScheme.primary
        CorporateRole.WORKER ->
            Color(0xFF16A34A).copy(alpha = 0.14f) to Color(0xFF16A34A)
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor
    ) {
        Text(
            text = customLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/**
 * ТАБ 3: «Инвентарь и Навыки»
 * - Инвентарь переведён в сетку LazyVerticalGrid с 2 колонками.
 * - Карточка предмета: визуальная иконка предмета, чистое название БЕЗ дублирования типа (просто «Знак допуска»),
 *   короткое условие получения, кнопка «Надеть»/«Снять» или иконка замка.
 * - Закрытые (заблокированные) предметы полупрозрачные (opacity 0.5f); условие получения для них раскрывается по клику.
 * - Ниже в этом же табе расположено дерево навыков (5 веток) с фильтрацией по службам.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RpgInventoryAndSkillsGridTabContent(
    targetEmployee: CorporateEmployee,
    profile: EmployeeRpgProfile,
    userLevel: Int,
    rpgState: RpgWorkspaceState,
    isSelf: Boolean,
    onOpenAvatarPicker: () -> Unit,
    onEquipItem: (String) -> Unit,
    onUpgradeSkill: (String) -> Unit,
    onRequestReset: () -> Unit
) {
    val defaultService = remember(targetEmployee) {
        RpgProgressionEngine.resolveEmployeeServiceSpecialization(targetEmployee)
    }
    var selectedService by remember(defaultService) { mutableStateOf(defaultService) }
    var revealedLockedItemIds by remember { mutableStateOf(setOf<String>()) }

    val canResetThisSeason = isSelf &&
        profile.skillPointsSpent > 0 &&
        profile.seasonSkillResetDoneForSeasonId != rpgState.currentSeason.id

    val avatarPreset = remember(targetEmployee.id, profile.avatarPresetId) {
        RpgProgressionEngine.resolveAvatarPresetForEmployee(targetEmployee, profile)
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxSize()
            .testTag("rpg_tab_inventory_skills_grid"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Карточка выбора аватара (фото или 24 смешных производственных образа)
        item(span = { GridItemSpan(2) }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    EmployeeAvatarWithLevelBadge(
                        employee = targetEmployee,
                        profile = profile,
                        level = userLevel,
                        avatarSize = 56.dp,
                        emojiFontSize = 24.sp,
                        showLevelBadge = true,
                        onClick = if (isSelf) onOpenAvatarPicker else null
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (profile.customAvatarUri.isNotBlank()) {
                                "Установлено личное фото"
                            } else {
                                "Образ: «${avatarPreset.titleRu}»"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = avatarPreset.subtitleRu,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSelf) {
                        OutlinedButton(
                            onClick = onOpenAvatarPicker,
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("rpg_open_avatar_picker_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Face,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Образ", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Заголовок сетки инвентаря
        item(span = { GridItemSpan(2) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Инвентарь (${profile.inventory.ownedItemIds.size}/${RpgProgressionEngine.inventoryCatalog.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Нажмите на закрытый предмет для условия",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Сетка предметов инвентаря (2 колонки)
        items(
            items = RpgProgressionEngine.inventoryCatalog,
            key = { it.id }
        ) { item ->
            val owned = item.id in profile.inventory.ownedItemIds
            val equipped = when (item.category) {
                InventoryItemCategory.BADGE -> profile.inventory.equippedBadgeId == item.id
                InventoryItemCategory.AVATAR_FRAME -> profile.inventory.equippedFrameId == item.id
                InventoryItemCategory.TITLE -> profile.inventory.equippedTitleId == item.id
                InventoryItemCategory.THEME -> false
            }
            val showLockedCondition = item.id in revealedLockedItemIds

            InventoryGridItemCard(
                item = item,
                owned = owned,
                equipped = equipped,
                isSelf = isSelf,
                showLockedCondition = showLockedCondition,
                onToggleRevealCondition = {
                    revealedLockedItemIds = if (showLockedCondition) {
                        revealedLockedItemIds - item.id
                    } else {
                        revealedLockedItemIds + item.id
                    }
                },
                onEquip = { onEquipItem(item.id) }
            )
        }

        // Шапка дерева навыков (на всю ширину 2 колонок)
        item(span = { GridItemSpan(2) }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Дерево навыков (Доступно: ${profile.skillPointsAvailable} SP)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Авто-прокачка от характера задач + ручное улучшение за SP",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelf) {
                            OutlinedButton(
                                onClick = onRequestReset,
                                enabled = canResetThisSeason,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("rpg_reset_skills_button")
                            ) {
                                Text(
                                    text = if (profile.seasonSkillResetDoneForSeasonId == rpgState.currentSeason.id) {
                                        "Сброс исп."
                                    } else {
                                        "Сброс (-${rpgState.config.seasonalResetSpPenalty} SP)"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ServiceSpecialization.entries.forEach { svc ->
                            FilterChip(
                                selected = selectedService == svc,
                                onClick = { selectedService = svc },
                                label = { Text(svc.shortTitleRu, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("rpg_service_chip_${svc.code}")
                            )
                        }
                    }
                    Text(
                        text = "${selectedService.fullTitleRu}: ${selectedService.descriptionRu}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 5 веток навыков (каждая ветка занимает 2 колонки)
        items(
            items = SkillBranch.entries,
            key = { it.code },
            span = { GridItemSpan(2) }
        ) { branch ->
            val branchSkills = remember(branch) {
                RpgProgressionEngine.skillCatalog.filter { it.branch == branch }
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = branch.titleRu,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = branch.subtitleRu,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    branchSkills.forEach { def ->
                        val currentLvl = profile.skills.firstOrNull { it.skillId == def.id }?.level ?: 0
                        val prereqOk = def.prerequisiteSkillId == null ||
                            (profile.skills.firstOrNull { it.skillId == def.prerequisiteSkillId }?.level ?: 0) >= 1
                        val roleOk = targetEmployee.role.hierarchyWeight >= def.minRoleWeight
                        val canUpgrade = isSelf &&
                            profile.skillPointsAvailable > 0 &&
                            currentLvl < def.maxLevel &&
                            prereqOk &&
                            roleOk
                        val resolvedTitle = def.titleForService(selectedService)
                        val resolvedDesc = def.descriptionForService(selectedService)

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (def.isHumorousOrPenaltySkill) {
                                Color(0xFFD97706).copy(alpha = 0.08f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$resolvedTitle ($currentLvl/${def.maxLevel})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (def.isHumorousOrPenaltySkill) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color(0xFFD97706).copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = "Ирония / Авто",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFFB45309),
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = resolvedDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!roleOk) {
                                        Text(
                                            text = "Требуется роль ИТР и выше",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFDC2626)
                                        )
                                    } else if (!prereqOk && def.prerequisiteSkillId != null) {
                                        val reqTitle = RpgProgressionEngine.skillCatalog
                                            .firstOrNull { it.id == def.prerequisiteSkillId }
                                            ?.titleForService(selectedService)
                                            ?: def.prerequisiteSkillId
                                        Text(
                                            text = "Требуется базовый навык: $reqTitle",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFD97706)
                                        )
                                    }
                                }
                                if (isSelf) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = { onUpgradeSkill(def.id) },
                                        enabled = canUpgrade,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 42.dp)
                                            .testTag("rpg_upgrade_${def.id}")
                                    ) {
                                        Text(
                                            text = if (currentLvl >= def.maxLevel) "Макс" else "+1 ур.",
                                            style = MaterialTheme.typography.labelMedium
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

/**
 * Карточка предмета в 2-колоночной сетке инвентаря (LazyVerticalGrid):
 * - Визуальная иконка предмета
 * - Чистое название БЕЗ дублирования типа (только `item.nameRu`, например «Знак допуска»)
 * - Полупрозрачность (alpha = 0.5f) для закрытых предметов и показ условия получения по клику
 * - Кнопка «Надеть» / «Снять» или иконка замка
 */
@Composable
private fun InventoryGridItemCard(
    item: InventoryItem,
    owned: Boolean,
    equipped: Boolean,
    isSelf: Boolean,
    showLockedCondition: Boolean,
    onToggleRevealCondition: () -> Unit,
    onEquip: () -> Unit
) {
    val itemAccent = Color(item.accentHexLong)
    val itemIcon: ImageVector = when (item.category) {
        InventoryItemCategory.BADGE -> Icons.Default.MilitaryTech
        InventoryItemCategory.AVATAR_FRAME -> Icons.Default.Shield
        InventoryItemCategory.TITLE -> Icons.Default.WorkspacePremium
        InventoryItemCategory.THEME -> Icons.Default.Badge
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (owned) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            width = if (equipped) 2.dp else 1.dp,
            color = if (equipped) itemAccent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (owned) 1f else 0.5f)
            .clip(RoundedCornerShape(16.dp))
            .clickable {
                if (owned && isSelf) {
                    onEquip()
                } else {
                    onToggleRevealCondition()
                }
            }
            .testTag("rpg_inventory_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (owned) itemAccent.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = itemIcon,
                        contentDescription = item.nameRu,
                        tint = if (owned) itemAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (!owned) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Заблокировано",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                } else if (equipped) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = itemAccent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "Надето",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = itemAccent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Название предмета без дублирования категории («Знак допуска» вместо «Знак допуска • Значок»)
            Text(
                text = item.nameRu,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Короткое условие получения (для открытых всегда видно, для закрытых — по клику)
            Text(
                text = if (owned || showLockedCondition) {
                    item.descriptionRu
                } else {
                    "Нажмите, чтобы узнать условие"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.heightIn(min = 32.dp)
            )

            if (owned && isSelf) {
                OutlinedButton(
                    onClick = onEquip,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .testTag("rpg_equip_${item.id}")
                ) {
                    Text(
                        text = if (equipped) "Снять" else "Надеть",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun QuestRowCard(
    quest: Quest,
    currentCount: Int,
    done: Boolean
) {
    val fraction = (currentCount.toFloat() / quest.targetCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (done) Color(0xFF16A34A).copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${quest.cadence.titleRu}: ${quest.titleRu}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (done) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Выполнено",
                        tint = Color(0xFF16A34A),
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = "+${quest.xpReward} XP",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                text = quest.descriptionRu,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (done) Color(0xFF16A34A) else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surface
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "$currentCount/${quest.targetCount}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun AchievementRowCard(
    achievement: Achievement,
    unlocked: Boolean
) {
    val rarityColor = Color(achievement.rarity.hexColor)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (unlocked) rarityColor.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, if (unlocked) rarityColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (unlocked) 1f else 0.65f)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (unlocked) Icons.Default.MilitaryTech else Icons.Default.Lock,
                contentDescription = null,
                tint = if (unlocked) rarityColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = achievement.titleRu,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = rarityColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = achievement.rarity.titleRu,
                            style = MaterialTheme.typography.labelSmall,
                            color = rarityColor,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = achievement.descriptionRu,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "+${achievement.xpReward} XP",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (unlocked) rarityColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun XpTransactionRow(tx: XpTransaction) {
    val timeText = remember(tx.createdAtMillis) {
        SimpleDateFormat("dd.MM HH:mm", Locale.forLanguageTag("ru-RU")).format(Date(tx.createdAtMillis))
    }
    val xpColor = when {
        tx.isRolledBack -> MaterialTheme.colorScheme.onSurfaceVariant
        tx.xpDelta > 0 -> Color(0xFF16A34A)
        tx.xpDelta < 0 -> Color(0xFFDC2626)
        else -> MaterialTheme.colorScheme.onSurface
    }
    val xpSign = if (tx.xpDelta > 0) "+${tx.xpDelta}" else "${tx.xpDelta}"

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tx.type.titleRu + if (tx.isRolledBack) " [ОТКАЧЕНО]" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "$xpSign XP",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = xpColor
                )
            }
            if (tx.reason.isNotBlank()) {
                Text(
                    text = tx.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val metaParts = listOfNotNull(
                timeText,
                tx.priorityAtCompletion?.let { "Приоритет: ${it.titleRu}" },
                tx.appliedMultipliersSummary.takeIf { it.isNotBlank() },
                if (tx.reputationDelta != 0) "Реп: ${if (tx.reputationDelta > 0) "+${tx.reputationDelta}" else tx.reputationDelta}" else null
            )
            Text(
                text = metaParts.joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminGamificationSection(
    activeEmployee: CorporateEmployee,
    availableEmployees: List<CorporateEmployee>,
    rpgState: RpgWorkspaceState,
    onUpdateGamificationConfig: (GamificationConfig) -> Unit,
    onAdjustEmployeeRpg: (CorporateEmployee, Int, Int, String) -> Unit
) {
    if (!RpgProgressionEngine.canAdjustProgression(activeEmployee)) return

    var expanded by remember { mutableStateOf(false) }
    var adjustTarget by remember { mutableStateOf<CorporateEmployee?>(null) }

    val cfg = rpgState.config
    var xpLow by remember(cfg) { mutableStateOf(cfg.ruleFor(TaskPriority.LOW).baseXp.toString()) }
    var xpMedium by remember(cfg) { mutableStateOf(cfg.ruleFor(TaskPriority.MEDIUM).baseXp.toString()) }
    var xpHigh by remember(cfg) { mutableStateOf(cfg.ruleFor(TaskPriority.HIGH).baseXp.toString()) }
    var xpCritical by remember(cfg) { mutableStateOf(cfg.ruleFor(TaskPriority.CRITICAL).baseXp.toString()) }
    var xpEmergency by remember(cfg) { mutableStateOf(cfg.ruleFor(TaskPriority.EMERGENCY).baseXp.toString()) }
    var maxLevelText by remember(cfg) { mutableStateOf(cfg.maxLevel.toString()) }
    var overduePenaltyPct by remember(cfg) { mutableStateOf((cfg.overduePenaltyRate * 100).roundToInt().toString()) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .testTag("admin_gamification_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "Геймификация и правила XP (Админ)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Веса приоритетов (вкл. Аварийный), штрафы и ручная коррекция",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null
                )
            }

            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Базовый XP за задачу по приоритетам:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = xpLow,
                        onValueChange = { xpLow = it.filter { c -> c.isDigit() } },
                        label = { Text("Низк.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = xpMedium,
                        onValueChange = { xpMedium = it.filter { c -> c.isDigit() } },
                        label = { Text("Сред.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = xpHigh,
                        onValueChange = { xpHigh = it.filter { c -> c.isDigit() } },
                        label = { Text("Выс.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = xpCritical,
                        onValueChange = { xpCritical = it.filter { c -> c.isDigit() } },
                        label = { Text("Крит.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = xpEmergency,
                        onValueChange = { xpEmergency = it.filter { c -> c.isDigit() } },
                        label = { Text("Авар.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxLevelText,
                        onValueChange = { maxLevelText = it.filter { c -> c.isDigit() } },
                        label = { Text("Макс.ур") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = overduePenaltyPct,
                        onValueChange = { overduePenaltyPct = it.filter { c -> c.isDigit() } },
                        label = { Text("Штраф%") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        val nextRules = cfg.priorityRules.toMutableMap()
                        nextRules[TaskPriority.LOW] = cfg.ruleFor(TaskPriority.LOW).copy(baseXp = xpLow.toIntOrNull()?.coerceAtLeast(1) ?: 5)
                        nextRules[TaskPriority.MEDIUM] = cfg.ruleFor(TaskPriority.MEDIUM).copy(baseXp = xpMedium.toIntOrNull()?.coerceAtLeast(1) ?: 10)
                        nextRules[TaskPriority.HIGH] = cfg.ruleFor(TaskPriority.HIGH).copy(baseXp = xpHigh.toIntOrNull()?.coerceAtLeast(1) ?: 20)
                        nextRules[TaskPriority.CRITICAL] = cfg.ruleFor(TaskPriority.CRITICAL).copy(baseXp = xpCritical.toIntOrNull()?.coerceAtLeast(1) ?: 35)
                        nextRules[TaskPriority.EMERGENCY] = cfg.ruleFor(TaskPriority.EMERGENCY).copy(baseXp = xpEmergency.toIntOrNull()?.coerceAtLeast(1) ?: 50)
                        val updatedCfg = cfg.copy(
                            priorityRules = nextRules,
                            maxLevel = maxLevelText.toIntOrNull()?.coerceIn(5, 50) ?: cfg.maxLevel,
                            overduePenaltyRate = ((overduePenaltyPct.toIntOrNull() ?: 50).coerceIn(0, 90)) / 100.0
                        )
                        onUpdateGamificationConfig(updatedCfg)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_save_gamification_config_button")
                ) {
                    Text("Сохранить правила XP")
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Ручная корректировка XP / Репутации сотрудника:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableEmployees.forEach { emp ->
                        OutlinedButton(
                            onClick = { adjustTarget = emp },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("admin_adjust_emp_${emp.id}")
                        ) {
                            Text(emp.shortName, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    adjustTarget?.let { target ->
        ManualRpgAdjustDialog(
            targetEmployee = target,
            onDismiss = { adjustTarget = null },
            onConfirm = { xpDelta, repDelta, reason ->
                onAdjustEmployeeRpg(target, xpDelta, repDelta, reason)
                adjustTarget = null
            }
        )
    }
}

@Composable
fun ManualRpgAdjustDialog(
    targetEmployee: CorporateEmployee,
    onDismiss: () -> Unit,
    onConfirm: (xpDelta: Int, reputationDelta: Int, reason: String) -> Unit
) {
    var xpDeltaText by remember { mutableStateOf("25") }
    var repDeltaText by remember { mutableStateOf("0") }
    var reason by remember { mutableStateOf("") }

    val parsedXp = xpDeltaText.trim().toIntOrNull()
    val parsedRep = repDeltaText.trim().toIntOrNull()
    val canSubmit = parsedXp != null && parsedRep != null && reason.trim().isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Корректировка: ${targetEmployee.shortName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Изменение фиксируется в журнале аудита и транзакций XP.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = xpDeltaText,
                        onValueChange = { xpDeltaText = it },
                        label = { Text("XP (+/-)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adjust_xp_input")
                    )
                    OutlinedTextField(
                        value = repDeltaText,
                        onValueChange = { repDeltaText = it },
                        label = { Text("Репутация (+/-)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adjust_rep_input")
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Причина (обязательно) *") },
                    placeholder = { Text("Например: премия за ликвидацию аварии") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adjust_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (canSubmit) {
                        onConfirm(parsedXp!!, parsedRep!!, reason.trim())
                    }
                },
                enabled = canSubmit,
                modifier = Modifier.testTag("confirm_adjust_rpg_button")
            ) {
                Text("Применить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}
