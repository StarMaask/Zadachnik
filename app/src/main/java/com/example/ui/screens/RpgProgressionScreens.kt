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
import com.example.domain.rpg.AchievementRarity
import com.example.domain.rpg.AvatarVisualStyle
import com.example.domain.rpg.EmployeeRpgProfile
import com.example.domain.rpg.GamificationConfig
import com.example.domain.rpg.InventoryItem
import com.example.domain.rpg.InventoryItemCategory
import com.example.domain.rpg.LeaderboardPrivacy
import com.example.domain.rpg.PriorityXpRule
import com.example.domain.rpg.Quest
import com.example.domain.rpg.QuestCadence
import com.example.domain.rpg.RpgProgressionEngine
import com.example.domain.rpg.RpgWorkspaceState
import com.example.domain.rpg.ServiceSpecialization
import com.example.domain.rpg.ShopConsumableType
import com.example.domain.rpg.SkillBranch
import com.example.domain.rpg.UserLevel
import com.example.domain.rpg.UserStatus
import com.example.domain.rpg.WorkAvatarPreset
import com.example.domain.rpg.WorkPerkRedemption
import com.example.domain.rpg.WorkPerkStatus
import com.example.domain.rpg.WorkPerkType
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
 * Уникальный живой фэнтези/аниме портрет-аватар сотрудника:
 * каждый из 24 образов имеет собственный архетип персонажа (причёска, рога/корона/шлем/уши волка/шляпа мага/меха-антенны,
 * аниме-глаза с бликами, плащ/доспехи и стихийная аура), а статус сотрудника добавляет ранговые звёзды на воротнике.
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
    val style = preset.visualStyle

    // Ранговый цвет статусных звёзд
    val statusTrimColor = remember(role, status.rankIndex) {
        when {
            role.isAdminOrHead -> Color(0xFFFFD54F)
            role == CorporateRole.ITR -> Color(0xFF38BDF8)
            status.rankIndex >= 3 -> Color(0xFFF59E0B)
            else -> Color(0xFF34D399)
        }
    }

    Box(
        modifier = modifier
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.80f),
                        bgColor,
                        Color(0xFF060911)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f

            // =========================================================================
            // 1. 3D ОБЪЁМНОЕ СТУДИЙНОЕ ОСВЕЩЕНИЕ И СТИХИЙНАЯ АУРА НА ФОНЕ
            // =========================================================================
            // Задний контровой 3D свет (Rim Backlight) за головой и плечами
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.35f),
                        accentColor.copy(alpha = 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(cx, h * 0.40f),
                    radius = w * 0.46f
                ),
                radius = w * 0.46f,
                center = Offset(cx, h * 0.40f)
            )

            when (style) {
                AvatarVisualStyle.ANIME_MAGE,
                AvatarVisualStyle.FANTASY_ARCHMAGE,
                AvatarVisualStyle.FANTASY_ORACLE,
                AvatarVisualStyle.FANTASY_WARLOCK -> {
                    // 3D светящийся магический рунический круг с мягким свечением (Bloom)
                    drawCircle(
                        color = accentColor.copy(alpha = 0.25f),
                        radius = w * 0.43f,
                        center = Offset(cx, h * 0.42f),
                        style = Stroke(width = w * 0.055f)
                    )
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(accentColor, Color.White, accentColor, statusTrimColor, accentColor),
                            center = Offset(cx, h * 0.42f)
                        ),
                        radius = w * 0.42f,
                        center = Offset(cx, h * 0.42f),
                        style = Stroke(width = w * 0.020f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.45f),
                        radius = w * 0.35f,
                        center = Offset(cx, h * 0.42f),
                        style = Stroke(width = w * 0.012f)
                    )
                    // 3D объёмные сферы маны с бликами
                    val spheres = listOf(
                        Offset(w * 0.16f, h * 0.24f) to w * 0.042f,
                        Offset(w * 0.84f, h * 0.24f) to w * 0.046f,
                        Offset(w * 0.14f, h * 0.57f) to w * 0.036f,
                        Offset(w * 0.86f, h * 0.57f) to w * 0.036f
                    )
                    spheres.forEach { (pos, rad) ->
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White, accentColor, Color.Transparent),
                                center = pos,
                                radius = rad
                            ),
                            radius = rad,
                            center = pos
                        )
                    }
                }

                AvatarVisualStyle.ANIME_SAMURAI,
                AvatarVisualStyle.ANIME_INQUISITOR,
                AvatarVisualStyle.ANIME_OVERLORD -> {
                    // 3D плазменные молнии с цветным ореолом и белым раскалённым ядром
                    val bolt1 = Path().apply {
                        moveTo(w * 0.17f, h * 0.15f)
                        lineTo(w * 0.26f, h * 0.29f)
                        lineTo(w * 0.18f, h * 0.33f)
                        lineTo(w * 0.28f, h * 0.50f)
                    }
                    val bolt2 = Path().apply {
                        moveTo(w * 0.83f, h * 0.15f)
                        lineTo(w * 0.74f, h * 0.29f)
                        lineTo(w * 0.82f, h * 0.33f)
                        lineTo(w * 0.72f, h * 0.50f)
                    }
                    drawPath(bolt1, color = accentColor.copy(alpha = 0.55f), style = Stroke(width = w * 0.065f, cap = StrokeCap.Round))
                    drawPath(bolt2, color = accentColor.copy(alpha = 0.55f), style = Stroke(width = w * 0.065f, cap = StrokeCap.Round))
                    drawPath(bolt1, color = Color(0xFFFEF08A), style = Stroke(width = w * 0.024f, cap = StrokeCap.Round))
                    drawPath(bolt2, color = Color(0xFFFEF08A), style = Stroke(width = w * 0.024f, cap = StrokeCap.Round))
                }

                AvatarVisualStyle.FANTASY_VALKYRIE -> {
                    // 3D многослойные перьевые крылья Валькирии с объёмным градиентом
                    for (layer in 0..2) {
                        val spread = layer * 0.04f
                        val leftWing = Path().apply {
                            moveTo(cx - w * 0.14f, h * (0.64f - spread))
                            cubicTo(w * 0.01f, h * (0.46f - spread), w * 0.02f, h * (0.18f + spread), w * (0.19f + spread), h * (0.14f + spread))
                            cubicTo(w * 0.24f, h * 0.32f, w * 0.26f, h * 0.48f, cx - w * 0.09f, h * 0.68f)
                            close()
                        }
                        val rightWing = Path().apply {
                            moveTo(cx + w * 0.14f, h * (0.64f - spread))
                            cubicTo(w * 0.99f, h * (0.46f - spread), w * 0.98f, h * (0.18f + spread), w * (0.81f - spread), h * (0.14f + spread))
                            cubicTo(w * 0.76f, h * 0.32f, w * 0.74f, h * 0.48f, cx + w * 0.09f, h * 0.68f)
                            close()
                        }
                        val wingBrush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White,
                                Color(0xFFBAE6FD),
                                Color(0xFF0284C7).copy(alpha = 0.85f)
                            )
                        )
                        drawPath(leftWing, brush = wingBrush)
                        drawPath(rightWing, brush = wingBrush)
                    }
                }

                else -> {
                    // 3D энергетическое кольцо вокруг персонажа
                    drawArc(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.7f), accentColor.copy(alpha = 0.6f), Color.Transparent)
                        ),
                        startAngle = -155f,
                        sweepAngle = 130f,
                        useCenter = false,
                        topLeft = Offset(w * 0.08f, h * 0.08f),
                        size = Size(w * 0.84f, h * 0.84f),
                        style = Stroke(width = w * 0.028f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = statusTrimColor.copy(alpha = 0.55f),
                        startAngle = -15f,
                        sweepAngle = 75f,
                        useCenter = false,
                        topLeft = Offset(w * 0.08f, h * 0.08f),
                        size = Size(w * 0.84f, h * 0.84f),
                        style = Stroke(width = w * 0.024f, cap = StrokeCap.Round)
                    )
                }
            }

            // =========================================================================
            // 2. 3D ДОСПЕХИ, МАНТИЯ, НАПЛЕЧНИКИ И КОСТЮМ (С ОБЪЁМНЫМ ШЕЙДИНГОМ)
            // =========================================================================
            val (armorLight, armorMid, armorDark) = when (style) {
                AvatarVisualStyle.FANTASY_PALADIN,
                AvatarVisualStyle.FANTASY_KNIGHT,
                AvatarVisualStyle.FANTASY_BOGATYR -> Triple(Color(0xFFE2E8F0), Color(0xFF64748B), Color(0xFF1E293B))
                AvatarVisualStyle.FANTASY_BARON,
                AvatarVisualStyle.ANIME_DEMON_LORD,
                AvatarVisualStyle.ANIME_SOVEREIGN -> Triple(Color(0xFF4338CA), Color(0xFF1E1B4B), Color(0xFF090D16))
                AvatarVisualStyle.ANIME_SHINOBI -> Triple(Color(0xFF334155), Color(0xFF0F172A), Color(0xFF020617))
                AvatarVisualStyle.ANIME_MECHA -> Triple(Color(0xFF60A5FA), Color(0xFF1E3A8A), Color(0xFF0F172A))
                else -> Triple(accentColor.copy(alpha = 0.9f), bgColor, Color(0xFF090D16))
            }

            // 3D высокий воротник плаща/мантии с внутренней тенью и золотым/неоновым кантом
            if (style in setOf(
                    AvatarVisualStyle.ANIME_MAGE,
                    AvatarVisualStyle.FANTASY_BARON,
                    AvatarVisualStyle.ANIME_DEMON_LORD,
                    AvatarVisualStyle.FANTASY_WARLOCK,
                    AvatarVisualStyle.FANTASY_ARCHMAGE,
                    AvatarVisualStyle.ANIME_PHANTOM
                )
            ) {
                val capeCollar = Path().apply {
                    moveTo(w * 0.16f, h * 0.78f)
                    cubicTo(w * 0.12f, h * 0.62f, w * 0.09f, h * 0.50f, w * 0.13f, h * 0.45f)
                    lineTo(w * 0.31f, h * 0.61f)
                    lineTo(w * 0.69f, h * 0.61f)
                    lineTo(w * 0.87f, h * 0.45f)
                    cubicTo(w * 0.91f, h * 0.50f, w * 0.88f, h * 0.62f, w * 0.84f, h * 0.78f)
                    close()
                }
                drawPath(
                    path = capeCollar,
                    brush = Brush.verticalGradient(
                        colors = listOf(armorMid, armorDark, Color(0xFF020617)),
                        startY = h * 0.45f,
                        endY = h * 0.78f
                    )
                )
                drawPath(
                    path = capeCollar,
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.7f), accentColor, statusTrimColor)
                    ),
                    style = Stroke(width = w * 0.020f)
                )
            }

            // 3D скульптурный торс и кираса (с цилиндрическим источником света слева-сверху)
            val shouldersPath = Path().apply {
                moveTo(w * 0.10f, h * 1.02f)
                cubicTo(w * 0.12f, h * 0.71f, w * 0.28f, h * 0.65f, cx, h * 0.65f)
                cubicTo(w * 0.72f, h * 0.65f, w * 0.88f, h * 0.71f, w * 0.90f, h * 1.02f)
                close()
            }
            drawPath(
                path = shouldersPath,
                brush = Brush.radialGradient(
                    colors = listOf(armorLight, armorMid, armorDark),
                    center = Offset(cx - w * 0.14f, h * 0.74f),
                    radius = w * 0.65f
                )
            )
            // 3D V-образный нагрудный рельеф доспеха/кителя
            val chestPlate = Path().apply {
                moveTo(cx - w * 0.18f, h * 0.67f)
                lineTo(cx, h * 0.94f)
                lineTo(cx + w * 0.18f, h * 0.67f)
            }
            drawPath(
                path = chestPlate,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.45f), accentColor.copy(alpha = 0.7f))
                ),
                style = Stroke(width = w * 0.018f, cap = StrokeCap.Round)
            )

            // 3D кованые наплечники (паульдроны) с металлическим бликом или объёмный мех Фенрира
            if (style in setOf(
                    AvatarVisualStyle.FANTASY_PALADIN,
                    AvatarVisualStyle.FANTASY_KNIGHT,
                    AvatarVisualStyle.FANTASY_BOGATYR,
                    AvatarVisualStyle.FANTASY_BERSERKER,
                    AvatarVisualStyle.ANIME_MECHA
                )
            ) {
                val pauldronBrushLeft = Brush.linearGradient(
                    colors = listOf(Color.White, accentColor, armorDark),
                    start = Offset(w * 0.10f, h * 0.66f),
                    end = Offset(w * 0.32f, h * 0.86f)
                )
                val pauldronBrushRight = Brush.linearGradient(
                    colors = listOf(accentColor, armorMid, armorDark),
                    start = Offset(w * 0.68f, h * 0.66f),
                    end = Offset(w * 0.90f, h * 0.86f)
                )
                drawRoundRect(
                    brush = pauldronBrushLeft,
                    topLeft = Offset(w * 0.09f, h * 0.67f),
                    size = Size(w * 0.22f, h * 0.17f),
                    cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
                )
                drawRoundRect(
                    brush = pauldronBrushRight,
                    topLeft = Offset(w * 0.69f, h * 0.67f),
                    size = Size(w * 0.22f, h * 0.17f),
                    cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
                )
                // Золотая окантовка наплечников
                drawRoundRect(
                    color = statusTrimColor.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.09f, h * 0.67f),
                    size = Size(w * 0.22f, h * 0.17f),
                    cornerRadius = CornerRadius(w * 0.07f, w * 0.07f),
                    style = Stroke(width = w * 0.015f)
                )
                drawRoundRect(
                    color = statusTrimColor.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.69f, h * 0.67f),
                    size = Size(w * 0.22f, h * 0.17f),
                    cornerRadius = CornerRadius(w * 0.07f, w * 0.07f),
                    style = Stroke(width = w * 0.015f)
                )
            } else if (style == AvatarVisualStyle.ANIME_FENRIR) {
                // 3D объёмный северный меховой воротник с тенями между прядями
                for (i in -3..3) {
                    val furCenter = Offset(cx + i * (w * 0.078f), h * 0.72f + kotlin.math.abs(i) * (h * 0.014f))
                    val furRad = w * 0.068f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, Color(0xFFCBD5E1), Color(0xFF475569)),
                            center = Offset(furCenter.x - w * 0.015f, furCenter.y - h * 0.015f),
                            radius = furRad
                        ),
                        radius = furRad,
                        center = furCenter
                    )
                }
            }

            // 3D гранёный энергетический кристалл в оправе на груди
            val gemCenter = Offset(cx, h * 0.80f)
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFACC15), Color(0xFF78350F)),
                    start = Offset(cx - w * 0.06f, h * 0.74f),
                    end = Offset(cx + w * 0.06f, h * 0.86f)
                ),
                radius = w * 0.068f,
                center = gemCenter
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, accentColor, Color(0xFF0F172A)),
                    center = Offset(gemCenter.x - w * 0.015f, gemCenter.y - h * 0.015f),
                    radius = w * 0.052f
                ),
                radius = w * 0.048f,
                center = gemCenter
            )
            // Блик на кристалле
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = w * 0.014f,
                center = Offset(gemCenter.x - w * 0.016f, gemCenter.y - h * 0.016f)
            )

            // 3D выпуклые ранговые звёзды статуса сотрудника на плечах (1..4)
            val rankBars = status.rankIndex.coerceIn(1, 4)
            for (i in 0 until rankBars) {
                val step = i * (w * 0.036f)
                val leftStar = Offset(w * 0.23f + step, h * 0.76f)
                val rightStar = Offset(w * 0.77f - step, h * 0.76f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, statusTrimColor, Color(0xFF78350F)),
                        center = Offset(leftStar.x - w * 0.005f, leftStar.y - h * 0.005f),
                        radius = w * 0.022f
                    ),
                    radius = w * 0.017f,
                    center = leftStar
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, statusTrimColor, Color(0xFF78350F)),
                        center = Offset(rightStar.x - w * 0.005f, rightStar.y - h * 0.005f),
                        radius = w * 0.022f
                    ),
                    radius = w * 0.017f,
                    center = rightStar
                )
            }

            // =========================================================================
            // 3. 3D ГОЛОВА, ЛИЦО С SUBSURFACE SCATTERING ИЛИ 3D БОЕВОЙ ШЛЕМ
            // =========================================================================
            if (style == AvatarVisualStyle.FANTASY_KNIGHT) {
                // 3D кованый шлем Рыцаря ордена с хромированным градиентом, фасками и неоновым Т-визором
                val helmPath = Path().apply {
                    moveTo(cx - w * 0.22f, h * 0.25f)
                    cubicTo(cx - w * 0.23f, h * 0.11f, cx + w * 0.23f, h * 0.11f, cx + w * 0.22f, h * 0.25f)
                    lineTo(cx + w * 0.20f, h * 0.56f)
                    lineTo(cx, h * 0.67f)
                    lineTo(cx - w * 0.20f, h * 0.56f)
                    close()
                }
                // Тень под шлемом
                drawCircle(
                    color = Color.Black.copy(alpha = 0.45f),
                    radius = w * 0.18f,
                    center = Offset(cx, h * 0.62f)
                )
                drawPath(
                    path = helmPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF475569),
                            Color(0xFFF8FAFC),
                            Color(0xFF94A3B8),
                            Color(0xFF1E293B)
                        ),
                        start = Offset(cx - w * 0.22f, h * 0.20f),
                        end = Offset(cx + w * 0.22f, h * 0.58f)
                    )
                )
                // Центральное 3D ребро жёсткости шлема и золотая крестовина
                drawLine(
                    brush = Brush.verticalGradient(colors = listOf(Color.White, Color(0xFFFACC15), Color(0xFF94A3B8))),
                    start = Offset(cx, h * 0.14f),
                    end = Offset(cx, h * 0.66f),
                    strokeWidth = w * 0.024f
                )
                drawPath(
                    path = helmPath,
                    brush = Brush.linearGradient(colors = listOf(Color.White, accentColor, Color(0xFF0F172A))),
                    style = Stroke(width = w * 0.022f)
                )
                // Утопленная ниша Т-визора
                drawRoundRect(
                    color = Color(0xFF020617),
                    topLeft = Offset(cx - w * 0.16f, h * 0.365f),
                    size = Size(w * 0.32f, h * 0.072f),
                    cornerRadius = CornerRadius(w * 0.025f, w * 0.025f)
                )
                drawRoundRect(
                    color = Color(0xFF020617),
                    topLeft = Offset(cx - w * 0.032f, h * 0.365f),
                    size = Size(w * 0.064f, h * 0.23f),
                    cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
                )
                // Светящийся 3D неоновый визор с белым ядром
                drawRoundRect(
                    brush = Brush.verticalGradient(colors = listOf(Color.White, accentColor, accentColor.copy(alpha = 0.4f))),
                    topLeft = Offset(cx - w * 0.14f, h * 0.382f),
                    size = Size(w * 0.28f, h * 0.038f),
                    cornerRadius = CornerRadius(w * 0.015f, w * 0.015f)
                )
                // 3D объёмный рыцарский плюмаж
                val plume = Path().apply {
                    moveTo(cx, h * 0.15f)
                    cubicTo(cx + w * 0.04f, h * 0.01f, cx + w * 0.30f, h * 0.05f, cx + w * 0.25f, h * 0.23f)
                    cubicTo(cx + w * 0.16f, h * 0.18f, cx + w * 0.08f, h * 0.18f, cx, h * 0.15f)
                    close()
                }
                drawPath(
                    path = plume,
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White, accentColor, Color(0xFF1E1B4B)),
                        start = Offset(cx, h * 0.04f),
                        end = Offset(cx + w * 0.26f, h * 0.23f)
                    )
                )
            } else if (style == AvatarVisualStyle.ANIME_MECHA) {
                // 3D титановый шлем Аниме-Меха (Gundam 3D Render) с фасками, турбинами и светящейся оптикой
                drawCircle(
                    color = Color.Black.copy(alpha = 0.45f),
                    radius = w * 0.18f,
                    center = Offset(cx, h * 0.62f)
                )
                // Боковые наушники-турбины меха
                drawRoundRect(
                    brush = Brush.verticalGradient(colors = listOf(Color(0xFF94A3B8), Color(0xFF1E293B))),
                    topLeft = Offset(cx - w * 0.27f, h * 0.33f),
                    size = Size(w * 0.07f, h * 0.18f),
                    cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(colors = listOf(Color(0xFF94A3B8), Color(0xFF1E293B))),
                    topLeft = Offset(cx + w * 0.20f, h * 0.33f),
                    size = Size(w * 0.07f, h * 0.18f),
                    cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
                )
                val mechaHead = Path().apply {
                    moveTo(cx - w * 0.22f, h * 0.26f)
                    lineTo(cx, h * 0.15f)
                    lineTo(cx + w * 0.22f, h * 0.26f)
                    lineTo(cx + w * 0.20f, h * 0.56f)
                    lineTo(cx, h * 0.66f)
                    lineTo(cx - w * 0.20f, h * 0.56f)
                    close()
                }
                drawPath(
                    path = mechaHead,
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White, Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF334155)),
                        start = Offset(cx - w * 0.18f, h * 0.18f),
                        end = Offset(cx + w * 0.20f, h * 0.64f)
                    )
                )
                drawPath(
                    path = mechaHead,
                    brush = Brush.linearGradient(colors = listOf(Color.White, accentColor, Color(0xFF1E293B))),
                    style = Stroke(width = w * 0.020f)
                )
                // Утопленная маска визора меха
                drawRoundRect(
                    color = Color(0xFF020617),
                    topLeft = Offset(cx - w * 0.17f, h * 0.355f),
                    size = Size(w * 0.34f, h * 0.115f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
                )
                // 3D светящиеся сенсоры глаз с бликом
                val eyeBrush = Brush.radialGradient(
                    colors = listOf(Color.White, Color(0xFF38BDF8), Color(0xFF0284C7)),
                    center = Offset(cx - w * 0.085f, h * 0.41f),
                    radius = w * 0.07f
                )
                drawRoundRect(
                    brush = eyeBrush,
                    topLeft = Offset(cx - w * 0.135f, h * 0.385f),
                    size = Size(w * 0.095f, h * 0.052f),
                    cornerRadius = CornerRadius(w * 0.012f, w * 0.012f)
                )
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, Color(0xFF38BDF8), Color(0xFF0284C7)),
                        center = Offset(cx + w * 0.085f, h * 0.41f),
                        radius = w * 0.07f
                    ),
                    topLeft = Offset(cx + w * 0.040f, h * 0.385f),
                    size = Size(w * 0.095f, h * 0.052f),
                    cornerRadius = CornerRadius(w * 0.012f, w * 0.012f)
                )
                // 3D бронированная лицевая маска с воздухозаборниками и красным щитком подбородка
                drawRoundRect(
                    brush = Brush.verticalGradient(colors = listOf(Color(0xFFF87171), Color(0xFFDC2626), Color(0xFF7F1D1D))),
                    topLeft = Offset(cx - w * 0.065f, h * 0.535f),
                    size = Size(w * 0.13f, h * 0.09f),
                    cornerRadius = CornerRadius(w * 0.022f, w * 0.022f)
                )
                // 3D золотая V-антенна с металлическим градиентом
                val vFin = Path().apply {
                    moveTo(cx, h * 0.31f)
                    lineTo(cx - w * 0.29f, h * 0.09f)
                    lineTo(cx - w * 0.22f, h * 0.07f)
                    lineTo(cx, h * 0.24f)
                    lineTo(cx + w * 0.22f, h * 0.07f)
                    lineTo(cx + w * 0.29f, h * 0.09f)
                    close()
                }
                drawPath(
                    path = vFin,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFB45309))
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, Color(0xFFEF4444), Color(0xFF7F1D1D)),
                        center = Offset(cx - w * 0.01f, h * 0.27f),
                        radius = w * 0.045f
                    ),
                    radius = w * 0.038f,
                    center = Offset(cx, h * 0.28f)
                )
            } else {
                // =========================================================================
                // 3D АНИМЕ/ФЭНТЕЗИ ЛИЦО С SUBSURFACE SCATTERING, ОБЪЁМНЫМ НОСОМ, ГУБАМИ И ГЛАЗАМИ
                // =========================================================================
                val isPaleNoble = style in setOf(
                    AvatarVisualStyle.ANIME_DEMON_LORD,
                    AvatarVisualStyle.FANTASY_WARLOCK,
                    AvatarVisualStyle.FANTASY_BARON,
                    AvatarVisualStyle.ANIME_PHANTOM
                )
                val skinHighlight = if (isPaleNoble) Color(0xFFFFFFFF) else Color(0xFFFFF7ED)
                val skinMid = if (isPaleNoble) Color(0xFFE2E8F0) else Color(0xFFFED7AA)
                val skinShadow = if (isPaleNoble) Color(0xFF94A3B8) else Color(0xFFEA580C).copy(alpha = 0.42f)
                val skinDeepShadow = if (isPaleNoble) Color(0xFF64748B) else Color(0xFFC2410C)

                // 3D цилиндрическая шея с падающей тенью от подбородка (Ambient Occlusion)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(skinDeepShadow, skinMid, skinHighlight, skinMid, skinDeepShadow),
                        startX = cx - w * 0.08f,
                        endX = cx + w * 0.08f
                    ),
                    topLeft = Offset(cx - w * 0.075f, h * 0.55f),
                    size = Size(w * 0.15f, h * 0.15f),
                    cornerRadius = CornerRadius(w * 0.045f, w * 0.045f)
                )
                // Падающая тень под подбородком
                drawArc(
                    color = Color.Black.copy(alpha = 0.28f),
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(cx - w * 0.075f, h * 0.56f),
                    size = Size(w * 0.15f, h * 0.08f)
                )

                // 3D уши (эльфийские заострённые или человеческие с объёмной раковиной и серьгой-каффом)
                val isPointedEars = style in setOf(
                    AvatarVisualStyle.FANTASY_SHAMAN,
                    AvatarVisualStyle.FANTASY_ARCHMAGE,
                    AvatarVisualStyle.FANTASY_BARON,
                    AvatarVisualStyle.ANIME_DEMON_LORD,
                    AvatarVisualStyle.FANTASY_WARLOCK,
                    AvatarVisualStyle.FANTASY_ORACLE
                )
                if (isPointedEars) {
                    val leftEar = Path().apply {
                        moveTo(cx - w * 0.18f, h * 0.40f)
                        cubicTo(cx - w * 0.26f, h * 0.36f, cx - w * 0.33f, h * 0.35f, cx - w * 0.34f, h * 0.36f)
                        cubicTo(cx - w * 0.31f, h * 0.44f, cx - w * 0.24f, h * 0.48f, cx - w * 0.18f, h * 0.50f)
                        close()
                    }
                    val rightEar = Path().apply {
                        moveTo(cx + w * 0.18f, h * 0.40f)
                        cubicTo(cx + w * 0.26f, h * 0.36f, cx + w * 0.33f, h * 0.35f, cx + w * 0.34f, h * 0.36f)
                        cubicTo(cx + w * 0.31f, h * 0.44f, cx + w * 0.24f, h * 0.48f, cx + w * 0.18f, h * 0.50f)
                        close()
                    }
                    val earBrush = Brush.verticalGradient(colors = listOf(skinHighlight, skinMid, skinDeepShadow))
                    drawPath(leftEar, brush = earBrush)
                    drawPath(rightEar, brush = earBrush)
                    // Внутренняя 3D тень ушной раковины и золотое кольцо
                    drawLine(
                        color = skinDeepShadow.copy(alpha = 0.6f),
                        start = Offset(cx - w * 0.20f, h * 0.44f),
                        end = Offset(cx - w * 0.29f, h * 0.39f),
                        strokeWidth = w * 0.016f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = skinDeepShadow.copy(alpha = 0.6f),
                        start = Offset(cx + w * 0.20f, h * 0.44f),
                        end = Offset(cx + w * 0.29f, h * 0.39f),
                        strokeWidth = w * 0.016f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = Color(0xFFFACC15), radius = w * 0.018f, center = Offset(cx - w * 0.25f, h * 0.46f))
                } else {
                    val leftEarCenter = Offset(cx - w * 0.205f, h * 0.45f)
                    val rightEarCenter = Offset(cx + w * 0.205f, h * 0.45f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(skinHighlight, skinMid, skinDeepShadow),
                            center = leftEarCenter,
                            radius = w * 0.048f
                        ),
                        radius = w * 0.045f,
                        center = leftEarCenter
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(skinHighlight, skinMid, skinDeepShadow),
                            center = rightEarCenter,
                            radius = w * 0.048f
                        ),
                        radius = w * 0.045f,
                        center = rightEarCenter
                    )
                    drawCircle(
                        color = skinDeepShadow.copy(alpha = 0.45f),
                        radius = w * 0.022f,
                        center = leftEarCenter
                    )
                    drawCircle(
                        color = skinDeepShadow.copy(alpha = 0.45f),
                        radius = w * 0.022f,
                        center = rightEarCenter
                    )
                }

                // 3D скульптурный контур лица (с ключевым 3D светом на левой скуле и лбу и мягкой тенью справа)
                val facePath = Path().apply {
                    moveTo(cx - w * 0.205f, h * 0.32f)
                    cubicTo(cx - w * 0.205f, h * 0.21f, cx + w * 0.205f, h * 0.21f, cx + w * 0.205f, h * 0.32f)
                    lineTo(cx + w * 0.195f, h * 0.48f)
                    cubicTo(cx + w * 0.165f, h * 0.565f, cx + w * 0.065f, h * 0.625f, cx, h * 0.635f)
                    cubicTo(cx - w * 0.065f, h * 0.625f, cx - w * 0.165f, h * 0.565f, cx - w * 0.195f, h * 0.48f)
                    close()
                }
                // Базовый 3D Subsurface Scattering шейдер кожи
                drawPath(
                    path = facePath,
                    brush = Brush.radialGradient(
                        colors = listOf(
                            skinHighlight,
                            skinMid,
                            skinDeepShadow.copy(alpha = 0.78f)
                        ),
                        center = Offset(cx - w * 0.06f, h * 0.37f),
                        radius = w * 0.34f
                    )
                )
                // Тёплый 3D румянец Subsurface Scattering на скулах
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(skinShadow, Color.Transparent),
                        center = Offset(cx - w * 0.11f, h * 0.49f),
                        radius = w * 0.075f
                    ),
                    radius = w * 0.075f,
                    center = Offset(cx - w * 0.11f, h * 0.49f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(skinShadow, Color.Transparent),
                        center = Offset(cx + w * 0.11f, h * 0.49f),
                        radius = w * 0.075f
                    ),
                    radius = w * 0.075f,
                    center = Offset(cx + w * 0.11f, h * 0.49f)
                )
                // 3D контровой блик (Rim Light) по линии челюсти и подбородка
                drawPath(
                    path = facePath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.65f),
                            Color.Transparent,
                            accentColor.copy(alpha = 0.55f)
                        ),
                        start = Offset(cx - w * 0.20f, h * 0.30f),
                        end = Offset(cx + w * 0.20f, h * 0.63f)
                    ),
                    style = Stroke(width = w * 0.012f)
                )

                // 3D скульптурная спинка и кончик носа (боковая тень + объёмный блик)
                val noseShadowPath = Path().apply {
                    moveTo(cx + w * 0.004f, h * 0.43f)
                    lineTo(cx + w * 0.026f, h * 0.495f)
                    lineTo(cx - w * 0.004f, h * 0.505f)
                    close()
                }
                drawPath(noseShadowPath, color = skinDeepShadow.copy(alpha = 0.42f))
                drawLine(
                    color = Color.White.copy(alpha = 0.78f),
                    start = Offset(cx - w * 0.004f, h * 0.435f),
                    end = Offset(cx - w * 0.006f, h * 0.492f),
                    strokeWidth = w * 0.013f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = w * 0.009f,
                    center = Offset(cx - w * 0.005f, h * 0.495f)
                )

                // =========================================================================
                // 4. ДЕТАЛИЗИРОВАННЫЕ 3D АНИМЕ И ФЭНТЕЗИ ГЛАЗА С МНОГОСЛОЙНОЙ РАДУЖКОЙ
                // =========================================================================
                val leftEyeX = cx - w * 0.090f
                val rightEyeX = cx + w * 0.090f
                val eyeY = h * 0.442f

                val draw3DAnimeEye: (Float, Float, Color, Boolean) -> Unit = { ex, ey, irisColor, isWink ->
                    // 3D бровь с объёмным градиентом
                    val browPath = Path().apply {
                        moveTo(ex - w * 0.058f, ey - h * 0.056f)
                        quadraticTo(ex, ey - h * 0.072f, ex + w * 0.056f, ey - h * 0.052f)
                    }
                    drawPath(
                        path = browPath,
                        color = Color(0xFF0F172A).copy(alpha = 0.85f),
                        style = Stroke(width = w * 0.018f, cap = StrokeCap.Round)
                    )

                    if (isWink) {
                        drawArc(
                            color = Color(0xFF0F172A),
                            startAngle = 195f,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset(ex - w * 0.048f, ey - h * 0.02f),
                            size = Size(w * 0.096f, h * 0.055f),
                            style = Stroke(width = w * 0.024f, cap = StrokeCap.Round)
                        )
                    } else {
                        // Мягкая тень глазницы над верхним веком
                        drawArc(
                            color = skinDeepShadow.copy(alpha = 0.38f),
                            startAngle = 190f,
                            sweepAngle = 160f,
                            useCenter = false,
                            topLeft = Offset(ex - w * 0.056f, ey - h * 0.048f),
                            size = Size(w * 0.112f, h * 0.065f),
                            style = Stroke(width = w * 0.014f, cap = StrokeCap.Round)
                        )
                        // 3D сферический белок глаза (с тенью от ресниц сверху)
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFFCBD5E1), Color.White, Color(0xFFF8FAFC)),
                                startY = ey - h * 0.040f,
                                endY = ey + h * 0.040f
                            ),
                            topLeft = Offset(ex - w * 0.052f, ey - h * 0.040f),
                            size = Size(w * 0.104f, h * 0.080f),
                            cornerRadius = CornerRadius(w * 0.036f, w * 0.036f)
                        )
                        // Тёмное лимбальное кольцо радужки (3D глубина)
                        drawCircle(
                            color = Color(0xFF090D16),
                            radius = w * 0.039f,
                            center = Offset(ex, ey)
                        )
                        // 3D многослойная радужка (глубокая тень сверху -> яркое свечение снизу)
                        drawCircle(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF0F172A),
                                    irisColor,
                                    Color.White.copy(alpha = 0.9f)
                                ),
                                startY = ey - h * 0.036f,
                                endY = ey + h * 0.038f
                            ),
                            radius = w * 0.035f,
                            center = Offset(ex, ey)
                        )
                        // Внутреннее сияние радужки вокруг зрачка
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.55f), irisColor, Color.Transparent),
                                center = Offset(ex, ey + h * 0.010f),
                                radius = w * 0.032f
                            ),
                            radius = w * 0.032f,
                            center = Offset(ex, ey)
                        )
                        // Глубокий 3D зрачок
                        drawCircle(
                            color = Color(0xFF020617),
                            radius = w * 0.017f,
                            center = Offset(ex, ey)
                        )
                        // 3-точечные стеклянные 3D блики на линзе глаза
                        drawCircle(
                            color = Color.White,
                            radius = w * 0.014f,
                            center = Offset(ex - w * 0.014f, ey - h * 0.013f)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.92f),
                            radius = w * 0.008f,
                            center = Offset(ex + w * 0.013f, ey + h * 0.013f)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.75f),
                            radius = w * 0.005f,
                            center = Offset(ex + w * 0.014f, ey - h * 0.012f)
                        )
                        // Скульптурная верхняя 3D ресница с изгибом
                        val lashPath = Path().apply {
                            moveTo(ex - w * 0.055f, ey - h * 0.026f)
                            quadraticTo(ex, ey - h * 0.050f, ex + w * 0.056f, ey - h * 0.028f)
                        }
                        drawPath(
                            path = lashPath,
                            color = Color(0xFF090D16),
                            style = Stroke(width = w * 0.024f, cap = StrokeCap.Round)
                        )
                        // Нижний 3D блик века (Tear-line)
                        drawLine(
                            color = Color.White.copy(alpha = 0.55f),
                            start = Offset(ex - w * 0.032f, ey + h * 0.039f),
                            end = Offset(ex + w * 0.032f, ey + h * 0.039f),
                            strokeWidth = w * 0.008f,
                            cap = StrokeCap.Round
                        )
                    }
                }

                if (style == AvatarVisualStyle.ANIME_PHANTOM) {
                    // 3D рельефная фарфоровая маска Призрачного жнеца с тенями и золотым кантом
                    val dominoMask = Path().apply {
                        moveTo(cx - w * 0.21f, h * 0.37f)
                        lineTo(cx, h * 0.415f)
                        lineTo(cx + w * 0.21f, h * 0.37f)
                        lineTo(cx + w * 0.185f, h * 0.495f)
                        lineTo(cx, h * 0.46f)
                        lineTo(cx - w * 0.185f, h * 0.495f)
                        close()
                    }
                    drawPath(
                        path = dominoMask,
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White, Color(0xFFE2E8F0), Color(0xFF94A3B8)),
                            start = Offset(cx - w * 0.20f, h * 0.37f),
                            end = Offset(cx + w * 0.20f, h * 0.50f)
                        )
                    )
                    drawPath(dominoMask, color = accentColor, style = Stroke(width = w * 0.016f))
                }

                val eyeIrisColor = when (style) {
                    AvatarVisualStyle.FANTASY_BERSERKER,
                    AvatarVisualStyle.ANIME_DEMON_LORD,
                    AvatarVisualStyle.ANIME_SHINOBI -> Color(0xFFEF4444)
                    AvatarVisualStyle.ANIME_INQUISITOR,
                    AvatarVisualStyle.ANIME_SAMURAI,
                    AvatarVisualStyle.ANIME_SOVEREIGN -> Color(0xFFF59E0B)
                    else -> accentColor
                }

                val winkLeft = style == AvatarVisualStyle.ANIME_ALCHEMIST
                val winkRight = style == AvatarVisualStyle.ANIME_SNIPER
                draw3DAnimeEye(leftEyeX, eyeY, eyeIrisColor, winkLeft)
                draw3DAnimeEye(rightEyeX, eyeY, eyeIrisColor, winkRight)

                // 3D голографический прицел Снайпера
                if (style == AvatarVisualStyle.ANIME_SNIPER) {
                    drawCircle(
                        color = Color(0xFFF43F5E).copy(alpha = 0.30f),
                        radius = w * 0.066f,
                        center = Offset(leftEyeX, eyeY)
                    )
                    drawCircle(
                        color = Color(0xFFF43F5E),
                        radius = w * 0.064f,
                        center = Offset(leftEyeX, eyeY),
                        style = Stroke(width = w * 0.018f)
                    )
                    drawLine(
                        color = Color(0xFFF43F5E),
                        start = Offset(leftEyeX - w * 0.082f, eyeY),
                        end = Offset(leftEyeX + w * 0.082f, eyeY),
                        strokeWidth = w * 0.014f
                    )
                    drawLine(
                        color = Color(0xFFF43F5E),
                        start = Offset(leftEyeX, eyeY - h * 0.082f),
                        end = Offset(leftEyeX, eyeY + h * 0.082f),
                        strokeWidth = w * 0.014f
                    )
                }

                // 3D очки с полупрозрачными линзами и диагональным стеклянным бликом
                if (style == AvatarVisualStyle.ANIME_SOVEREIGN || style == AvatarVisualStyle.ANIME_PROFESSOR) {
                    val lensGlassBrush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.40f), Color.Transparent, Color.White.copy(alpha = 0.20f))
                    )
                    drawRoundRect(
                        brush = lensGlassBrush,
                        topLeft = Offset(leftEyeX - w * 0.062f, eyeY - h * 0.046f),
                        size = Size(w * 0.124f, h * 0.092f),
                        cornerRadius = CornerRadius(w * 0.022f, w * 0.022f)
                    )
                    drawRoundRect(
                        brush = lensGlassBrush,
                        topLeft = Offset(rightEyeX - w * 0.062f, eyeY - h * 0.046f),
                        size = Size(w * 0.124f, h * 0.092f),
                        cornerRadius = CornerRadius(w * 0.022f, w * 0.022f)
                    )
                    drawRoundRect(
                        color = Color(0xFFFACC15),
                        topLeft = Offset(leftEyeX - w * 0.062f, eyeY - h * 0.046f),
                        size = Size(w * 0.124f, h * 0.092f),
                        cornerRadius = CornerRadius(w * 0.022f, w * 0.022f),
                        style = Stroke(width = w * 0.018f)
                    )
                    drawRoundRect(
                        color = Color(0xFFFACC15),
                        topLeft = Offset(rightEyeX - w * 0.062f, eyeY - h * 0.046f),
                        size = Size(w * 0.124f, h * 0.092f),
                        cornerRadius = CornerRadius(w * 0.022f, w * 0.022f),
                        style = Stroke(width = w * 0.018f)
                    )
                    drawLine(
                        color = Color(0xFFFACC15),
                        start = Offset(leftEyeX + w * 0.062f, eyeY),
                        end = Offset(rightEyeX - w * 0.062f, eyeY),
                        strokeWidth = w * 0.018f
                    )
                }

                // Светящиеся рунические татуировки Шамана на скулах
                if (style == AvatarVisualStyle.FANTASY_SHAMAN) {
                    drawLine(
                        color = accentColor,
                        start = Offset(leftEyeX - w * 0.042f, eyeY + h * 0.055f),
                        end = Offset(leftEyeX + w * 0.022f, eyeY + h * 0.075f),
                        strokeWidth = w * 0.022f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = accentColor,
                        start = Offset(rightEyeX + w * 0.042f, eyeY + h * 0.055f),
                        end = Offset(rightEyeX - w * 0.022f, eyeY + h * 0.075f),
                        strokeWidth = w * 0.022f,
                        cap = StrokeCap.Round
                    )
                }

                // 3D нижняя часть лица: рельефная маска шиноби / 3D борода / объёмные губы с бликом
                when (style) {
                    AvatarVisualStyle.ANIME_SHINOBI -> {
                        val ninjaMask = Path().apply {
                            moveTo(cx - w * 0.195f, h * 0.485f)
                            lineTo(cx + w * 0.195f, h * 0.485f)
                            lineTo(cx + w * 0.155f, h * 0.615f)
                            lineTo(cx, h * 0.645f)
                            lineTo(cx - w * 0.155f, h * 0.615f)
                            close()
                        }
                        drawPath(
                            path = ninjaMask,
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFF020617), Color(0xFF334155), Color(0xFF0F172A), Color(0xFF020617))
                            )
                        )
                        drawLine(
                            brush = Brush.horizontalGradient(colors = listOf(Color.Transparent, accentColor, Color.White, accentColor, Color.Transparent)),
                            start = Offset(cx - w * 0.19f, h * 0.485f),
                            end = Offset(cx + w * 0.19f, h * 0.485f),
                            strokeWidth = w * 0.018f
                        )
                    }

                    AvatarVisualStyle.FANTASY_PALADIN,
                    AvatarVisualStyle.FANTASY_BOGATYR -> {
                        // 3D многослойная объёмная борода Паладина и Богатыря с прядями и усами
                        val (beardLight, beardMid, beardDark) = if (style == AvatarVisualStyle.FANTASY_PALADIN) {
                            Triple(Color.White, Color(0xFFCBD5E1), Color(0xFF475569))
                        } else {
                            Triple(Color(0xFFD97706), Color(0xFF78350F), Color(0xFF451A03))
                        }
                        val beardPath = Path().apply {
                            moveTo(cx - w * 0.195f, h * 0.485f)
                            quadraticTo(cx, h * 0.535f, cx + w * 0.195f, h * 0.485f)
                            cubicTo(cx + w * 0.19f, h * 0.62f, cx + w * 0.11f, h * 0.70f, cx, h * 0.73f)
                            cubicTo(cx - w * 0.11f, h * 0.70f, cx - w * 0.19f, h * 0.62f, cx - w * 0.195f, h * 0.485f)
                            close()
                        }
                        drawPath(
                            path = beardPath,
                            brush = Brush.radialGradient(
                                colors = listOf(beardLight, beardMid, beardDark),
                                center = Offset(cx - w * 0.04f, h * 0.57f),
                                radius = w * 0.25f
                            )
                        )
                        // 3D пышные усы с центральной ложбинкой
                        val mustache = Path().apply {
                            moveTo(cx, h * 0.515f)
                            cubicTo(cx - w * 0.06f, h * 0.495f, cx - w * 0.13f, h * 0.53f, cx - w * 0.16f, h * 0.56f)
                            cubicTo(cx - w * 0.10f, h * 0.565f, cx - w * 0.04f, h * 0.55f, cx, h * 0.535f)
                            cubicTo(cx + w * 0.04f, h * 0.55f, cx + w * 0.10f, h * 0.565f, cx + w * 0.16f, h * 0.56f)
                            cubicTo(cx + w * 0.13f, h * 0.53f, cx + w * 0.06f, h * 0.495f, cx, h * 0.515f)
                            close()
                        }
                        drawPath(
                            path = mustache,
                            brush = Brush.verticalGradient(colors = listOf(beardLight, beardDark))
                        )
                    }

                    AvatarVisualStyle.FANTASY_BARON,
                    AvatarVisualStyle.ANIME_DEMON_LORD,
                    AvatarVisualStyle.ANIME_FENRIR,
                    AvatarVisualStyle.FANTASY_BERSERKER -> {
                        // 3D объёмные губы с ухмылкой, бликом на нижней губе и 3D клыком
                        drawArc(
                            color = skinDeepShadow.copy(alpha = 0.55f),
                            startAngle = 15f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(cx - w * 0.072f, h * 0.525f),
                            size = Size(w * 0.144f, h * 0.058f),
                            style = Stroke(width = w * 0.024f, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = Color(0xFF451A03),
                            startAngle = 10f,
                            sweepAngle = 145f,
                            useCenter = false,
                            topLeft = Offset(cx - w * 0.075f, h * 0.512f),
                            size = Size(w * 0.15f, h * 0.062f),
                            style = Stroke(width = w * 0.020f, cap = StrokeCap.Round)
                        )
                        val fang = Path().apply {
                            moveTo(cx + w * 0.028f, h * 0.548f)
                            lineTo(cx + w * 0.048f, h * 0.592f)
                            lineTo(cx + w * 0.068f, h * 0.544f)
                            close()
                        }
                        drawPath(
                            path = fang,
                            brush = Brush.verticalGradient(colors = listOf(Color(0xFFCBD5E1), Color.White))
                        )
                    }

                    else -> {
                        // 3D объёмная улыбка с мягким бликом на нижней губе
                        drawArc(
                            color = Color.White.copy(alpha = 0.55f),
                            startAngle = 35f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = Offset(cx - w * 0.052f, h * 0.534f),
                            size = Size(w * 0.104f, h * 0.048f),
                            style = Stroke(width = w * 0.018f, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = Color(0xFF7C2D12),
                            startAngle = 15f,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset(cx - w * 0.068f, h * 0.514f),
                            size = Size(w * 0.136f, h * 0.060f),
                            style = Stroke(width = w * 0.021f, cap = StrokeCap.Round)
                        )
                    }
                }

                // =========================================================================
                // 5. 3D ОБЪЁМНЫЕ ПРИЧЁСКИ (С ANGEL-RING БЛИКОМ) И ФЭНТЕЗИ ГОЛОВНЫЕ УБОРЫ
                // =========================================================================
                // Падающая тень от чёлки/головного убора на верхнюю часть лба (3D Ambient Occlusion)
                drawArc(
                    color = Color.Black.copy(alpha = 0.24f),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(cx - w * 0.20f, h * 0.25f),
                    size = Size(w * 0.40f, h * 0.14f)
                )

                when (style) {
                    AvatarVisualStyle.ANIME_MAGE,
                    AvatarVisualStyle.ANIME_SAMURAI,
                    AvatarVisualStyle.ANIME_SHINOBI,
                    AvatarVisualStyle.ANIME_INQUISITOR,
                    AvatarVisualStyle.ANIME_OVERLORD -> {
                        // 3D многослойная аниме-причёска с градиентом от тёмных корней к сияющим кончикам и анизотропным бликом
                        val (hairHighlight, hairMid, hairDark) = when (style) {
                            AvatarVisualStyle.ANIME_MAGE -> Triple(Color(0xFF93C5FD), Color(0xFF2563EB), Color(0xFF1E3A8A))
                            AvatarVisualStyle.ANIME_SAMURAI -> Triple(Color(0xFFFED7AA), Color(0xFFF97316), Color(0xFF7C2D12))
                            AvatarVisualStyle.ANIME_SHINOBI -> Triple(Color.White, Color(0xFFCBD5E1), Color(0xFF475569))
                            AvatarVisualStyle.ANIME_INQUISITOR -> Triple(Color(0xFFFEF08A), Color(0xFFEAB308), Color(0xFF713F12))
                            else -> Triple(Color(0xFFBBF7D0), Color(0xFF22C55E), Color(0xFF14532D))
                        }
                        val spikyHair = Path().apply {
                            moveTo(cx - w * 0.22f, h * 0.39f)
                            lineTo(cx - w * 0.33f, h * 0.25f)
                            lineTo(cx - w * 0.20f, h * 0.24f)
                            lineTo(cx - w * 0.26f, h * 0.09f)
                            lineTo(cx - w * 0.10f, h * 0.18f)
                            lineTo(cx, h * 0.04f)
                            lineTo(cx + w * 0.10f, h * 0.18f)
                            lineTo(cx + w * 0.26f, h * 0.09f)
                            lineTo(cx + w * 0.20f, h * 0.24f)
                            lineTo(cx + w * 0.33f, h * 0.25f)
                            lineTo(cx + w * 0.22f, h * 0.39f)
                            // Объёмные пряди чёлки
                            lineTo(cx + w * 0.13f, h * 0.29f)
                            lineTo(cx + w * 0.05f, h * 0.38f)
                            lineTo(cx - w * 0.04f, h * 0.28f)
                            lineTo(cx - w * 0.13f, h * 0.37f)
                            close()
                        }
                        drawPath(
                            path = spikyHair,
                            brush = Brush.radialGradient(
                                colors = listOf(hairHighlight, hairMid, hairDark),
                                center = Offset(cx - w * 0.06f, h * 0.19f),
                                radius = w * 0.34f
                            )
                        )
                        // Анизотропный 3D блик волос (Anime Angel-Ring Sheen)
                        drawArc(
                            color = Color.White.copy(alpha = 0.55f),
                            startAngle = 200f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(cx - w * 0.16f, h * 0.17f),
                            size = Size(w * 0.32f, h * 0.14f),
                            style = Stroke(width = w * 0.022f, cap = StrokeCap.Round)
                        )

                        // 3D металлическая пластина протектора шиноби / хатимаки самурая
                        if (style == AvatarVisualStyle.ANIME_SHINOBI || style == AvatarVisualStyle.ANIME_SAMURAI) {
                            val bandColor1 = if (style == AvatarVisualStyle.ANIME_SHINOBI) Color(0xFF334155) else Color(0xFFEF4444)
                            val bandColor2 = if (style == AvatarVisualStyle.ANIME_SHINOBI) Color(0xFF0F172A) else Color(0xFF7F1D1D)
                            drawRoundRect(
                                brush = Brush.verticalGradient(colors = listOf(bandColor1, bandColor2)),
                                topLeft = Offset(cx - w * 0.21f, h * 0.285f),
                                size = Size(w * 0.42f, h * 0.068f),
                                cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
                            )
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color.White, Color(0xFFCBD5E1), Color(0xFF64748B))
                                ),
                                topLeft = Offset(cx - w * 0.095f, h * 0.296f),
                                size = Size(w * 0.19f, h * 0.046f),
                                cornerRadius = CornerRadius(w * 0.012f, w * 0.012f)
                            )
                        }
                    }

                    AvatarVisualStyle.FANTASY_SHAMAN,
                    AvatarVisualStyle.ANIME_DEMON_LORD,
                    AvatarVisualStyle.FANTASY_BERSERKER -> {
                        // 3D причёска + скульптурные изогнутые рога с объёмным цилиндрическим градиентом
                        val (hairLight, hairMid, hairDark) = when (style) {
                            AvatarVisualStyle.FANTASY_SHAMAN -> Triple(Color(0xFFC084FC), Color(0xFF6B21A8), Color(0xFF3B0764))
                            AvatarVisualStyle.ANIME_DEMON_LORD -> Triple(Color(0xFF818CF8), Color(0xFF312E81), Color(0xFF0F172A))
                            else -> Triple(Color(0xFFF87171), Color(0xFFB91C1C), Color(0xFF450A0A))
                        }
                        drawArc(
                            brush = Brush.radialGradient(
                                colors = listOf(hairLight, hairMid, hairDark),
                                center = Offset(cx - w * 0.06f, h * 0.22f),
                                radius = w * 0.28f
                            ),
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = true,
                            topLeft = Offset(cx - w * 0.22f, h * 0.15f),
                            size = Size(w * 0.44f, h * 0.36f)
                        )
                        val leftHorn = Path().apply {
                            moveTo(cx - w * 0.14f, h * 0.26f)
                            cubicTo(cx - w * 0.35f, h * 0.22f, cx - w * 0.37f, h * 0.05f, cx - w * 0.19f, h * 0.05f)
                            cubicTo(cx - w * 0.24f, h * 0.14f, cx - w * 0.20f, h * 0.20f, cx - w * 0.08f, h * 0.22f)
                            close()
                        }
                        val rightHorn = Path().apply {
                            moveTo(cx + w * 0.14f, h * 0.26f)
                            cubicTo(cx + w * 0.35f, h * 0.22f, cx + w * 0.37f, h * 0.05f, cx + w * 0.19f, h * 0.05f)
                            cubicTo(cx + w * 0.24f, h * 0.14f, cx + w * 0.20f, h * 0.20f, cx + w * 0.08f, h * 0.22f)
                            close()
                        }
                        val hornBrush = if (style == AvatarVisualStyle.ANIME_DEMON_LORD) {
                            Brush.verticalGradient(colors = listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFF78350F)))
                        } else {
                            Brush.verticalGradient(colors = listOf(Color.White, Color(0xFFCBD5E1), Color(0xFF475569)))
                        }
                        drawPath(leftHorn, brush = hornBrush)
                        drawPath(rightHorn, brush = hornBrush)
                        // 3D рунный кристалл в золотой диадеме на лбу
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White, accentColor, Color(0xFF0F172A)),
                                center = Offset(cx - w * 0.01f, h * 0.26f),
                                radius = w * 0.05f
                            ),
                            radius = w * 0.044f,
                            center = Offset(cx, h * 0.27f)
                        )
                    }

                    AvatarVisualStyle.FANTASY_WARLOCK,
                    AvatarVisualStyle.ANIME_ALCHEMIST -> {
                        // 3D коническая шляпа Мага / Алхимика со складками ткани и кованой золотой пряжкой
                        val (hatLight, hatMid, hatDark) = if (style == AvatarVisualStyle.FANTASY_WARLOCK) {
                            Triple(Color(0xFF8B5CF6), Color(0xFF4C1D95), Color(0xFF1E1B4B))
                        } else {
                            Triple(Color(0xFF34D399), Color(0xFF065F46), Color(0xFF022C22))
                        }
                        val hatCone = Path().apply {
                            moveTo(cx - w * 0.21f, h * 0.31f)
                            cubicTo(cx - w * 0.12f, h * 0.14f, cx + w * 0.02f, h * 0.06f, cx + w * 0.08f, h * 0.03f)
                            lineTo(cx + w * 0.26f, h * 0.08f)
                            cubicTo(cx + w * 0.18f, h * 0.14f, cx + w * 0.19f, h * 0.22f, cx + w * 0.21f, h * 0.31f)
                            close()
                        }
                        drawPath(
                            path = hatCone,
                            brush = Brush.linearGradient(
                                colors = listOf(hatLight, hatMid, hatDark),
                                start = Offset(cx - w * 0.18f, h * 0.08f),
                                end = Offset(cx + w * 0.22f, h * 0.31f)
                            )
                        )
                        // 3D золотая лента с пряжкой
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFFB45309), Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFF78350F))
                            ),
                            topLeft = Offset(cx - w * 0.195f, h * 0.245f),
                            size = Size(w * 0.39f, h * 0.045f),
                            cornerRadius = CornerRadius(w * 0.012f, w * 0.012f)
                        )
                        // 3D изогнутые широкие поля шляпы с бликом
                        drawRoundRect(
                            brush = Brush.verticalGradient(colors = listOf(hatLight, hatMid, hatDark)),
                            topLeft = Offset(cx - w * 0.33f, h * 0.28f),
                            size = Size(w * 0.66f, h * 0.068f),
                            cornerRadius = CornerRadius(w * 0.034f, w * 0.034f)
                        )
                    }

                    AvatarVisualStyle.ANIME_SOVEREIGN,
                    AvatarVisualStyle.FANTASY_BARON,
                    AvatarVisualStyle.ANIME_RANGER,
                    AvatarVisualStyle.FANTASY_PALADIN -> {
                        // 3D объёмная причёска + кованая золотая корона с гранёными самоцветами
                        val (hairLight, hairMid, hairDark) = when (style) {
                            AvatarVisualStyle.ANIME_RANGER -> Triple(Color(0xFF6EE7B7), Color(0xFF059669), Color(0xFF064E3B))
                            AvatarVisualStyle.FANTASY_BARON,
                            AvatarVisualStyle.FANTASY_PALADIN -> Triple(Color.White, Color(0xFFCBD5E1), Color(0xFF475569))
                            else -> Triple(Color(0xFF818CF8), Color(0xFF312E81), Color(0xFF1E1B4B))
                        }
                        drawArc(
                            brush = Brush.radialGradient(
                                colors = listOf(hairLight, hairMid, hairDark),
                                center = Offset(cx - w * 0.06f, h * 0.22f),
                                radius = w * 0.26f
                            ),
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = true,
                            topLeft = Offset(cx - w * 0.22f, h * 0.16f),
                            size = Size(w * 0.44f, h * 0.34f)
                        )
                        val crown = Path().apply {
                            moveTo(cx - w * 0.185f, h * 0.295f)
                            lineTo(cx - w * 0.205f, h * 0.135f)
                            lineTo(cx - w * 0.09f, h * 0.22f)
                            lineTo(cx, h * 0.09f)
                            lineTo(cx + w * 0.09f, h * 0.22f)
                            lineTo(cx + w * 0.205f, h * 0.135f)
                            lineTo(cx + w * 0.185f, h * 0.295f)
                            close()
                        }
                        drawPath(
                            path = crown,
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFB45309), Color(0xFFFEF08A)),
                                start = Offset(cx - w * 0.20f, h * 0.10f),
                                end = Offset(cx + w * 0.20f, h * 0.29f)
                            )
                        )
                        drawPath(crown, color = Color(0xFF78350F), style = Stroke(width = w * 0.010f))
                        // 3D гранёный рубин/сапфир в центре короны
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White, accentColor, Color(0xFF0F172A)),
                                center = Offset(cx - w * 0.008f, h * 0.22f),
                                radius = w * 0.036f
                            ),
                            radius = w * 0.032f,
                            center = Offset(cx, h * 0.23f)
                        )
                    }

                    AvatarVisualStyle.FANTASY_BOGATYR -> {
                        // 3D стальной богатырский шелом с зеркальным бликом, золотым ободом и наносником
                        val shelom = Path().apply {
                            moveTo(cx - w * 0.225f, h * 0.34f)
                            cubicTo(cx - w * 0.205f, h * 0.15f, cx - w * 0.04f, h * 0.11f, cx, h * 0.03f)
                            cubicTo(cx + w * 0.04f, h * 0.11f, cx + w * 0.205f, h * 0.15f, cx + w * 0.225f, h * 0.34f)
                            close()
                        }
                        drawPath(
                            path = shelom,
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF475569), Color.White, Color(0xFF94A3B8), Color(0xFF1E293B)),
                                start = Offset(cx - w * 0.20f, h * 0.15f),
                                end = Offset(cx + w * 0.20f, h * 0.34f)
                            )
                        )
                        // Золотой чеканный венец и наносник шелома
                        val goldBrush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFFB45309), Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFF78350F))
                        )
                        drawRoundRect(
                            brush = goldBrush,
                            topLeft = Offset(cx - w * 0.235f, h * 0.305f),
                            size = Size(w * 0.47f, h * 0.048f),
                            cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
                        )
                        drawRoundRect(
                            brush = goldBrush,
                            topLeft = Offset(cx - w * 0.024f, h * 0.305f),
                            size = Size(w * 0.048f, h * 0.155f),
                            cornerRadius = CornerRadius(w * 0.015f, w * 0.015f)
                        )
                    }

                    AvatarVisualStyle.ANIME_FENRIR,
                    AvatarVisualStyle.ANIME_SNIPER -> {
                        // 3D пушистые ушки Северного волка (Фенрира) / кибер-снайпера с объёмной шерстью
                        val (hairLight, hairMid, hairDark) = if (style == AvatarVisualStyle.ANIME_FENRIR) {
                            Triple(Color.White, Color(0xFFBAE6FD), Color(0xFF0284C7))
                        } else {
                            Triple(Color(0xFFFBCFE8), Color(0xFFEC4899), Color(0xFF831843))
                        }
                        drawArc(
                            brush = Brush.radialGradient(
                                colors = listOf(hairLight, hairMid, hairDark),
                                center = Offset(cx - w * 0.05f, h * 0.22f),
                                radius = w * 0.26f
                            ),
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = true,
                            topLeft = Offset(cx - w * 0.22f, h * 0.17f),
                            size = Size(w * 0.44f, h * 0.32f)
                        )
                        val leftWolfEar = Path().apply {
                            moveTo(cx - w * 0.22f, h * 0.29f)
                            lineTo(cx - w * 0.27f, h * 0.05f)
                            lineTo(cx - w * 0.06f, h * 0.22f)
                            close()
                        }
                        val rightWolfEar = Path().apply {
                            moveTo(cx + w * 0.22f, h * 0.29f)
                            lineTo(cx + w * 0.27f, h * 0.05f)
                            lineTo(cx + w * 0.06f, h * 0.22f)
                            close()
                        }
                        val earOuterBrush = Brush.verticalGradient(colors = listOf(hairLight, hairMid, hairDark))
                        drawPath(leftWolfEar, brush = earOuterBrush)
                        drawPath(rightWolfEar, brush = earOuterBrush)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFDA4AF), Color(0xFF1E293B)),
                                center = Offset(cx - w * 0.17f, h * 0.18f),
                                radius = w * 0.045f
                            ),
                            radius = w * 0.036f,
                            center = Offset(cx - w * 0.17f, h * 0.18f)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFDA4AF), Color(0xFF1E293B)),
                                center = Offset(cx + w * 0.17f, h * 0.18f),
                                radius = w * 0.045f
                            ),
                            radius = w * 0.036f,
                            center = Offset(cx + w * 0.17f, h * 0.18f)
                        )
                    }

                    AvatarVisualStyle.ANIME_PROFESSOR,
                    AvatarVisualStyle.ANIME_PHANTOM -> {
                        // 3D атласный цилиндр с объёмным бликом и выпуклыми латунными гогглами со стеклянными линзами
                        val (hatLight, hatMid, hatDark) = if (style == AvatarVisualStyle.ANIME_PROFESSOR) {
                            Triple(Color(0xFFD97706), Color(0xFF78350F), Color(0xFF271206))
                        } else {
                            Triple(Color(0xFF9333EA), Color(0xFF3B0764), Color(0xFF090D16))
                        }
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(hatDark, hatLight, hatMid, hatDark),
                                startX = cx - w * 0.18f,
                                endX = cx + w * 0.18f
                            ),
                            topLeft = Offset(cx - w * 0.185f, h * 0.075f),
                            size = Size(w * 0.37f, h * 0.24f),
                            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(colors = listOf(hatLight, hatDark)),
                            topLeft = Offset(cx - w * 0.29f, h * 0.285f),
                            size = Size(w * 0.58f, h * 0.058f),
                            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
                        )
                        // 3D латунные гогглы с выпуклыми стеклянными линзами
                        val leftGoggle = Offset(cx - w * 0.078f, h * 0.235f)
                        val rightGoggle = Offset(cx + w * 0.078f, h * 0.235f)
                        listOf(leftGoggle, rightGoggle).forEach { gc ->
                            drawCircle(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color(0xFFFEF08A), Color(0xFFD97706), Color(0xFF78350F))
                                ),
                                radius = w * 0.064f,
                                center = gc
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.White, Color(0xFF38BDF8), Color(0xFF0369A1)),
                                    center = Offset(gc.x - w * 0.015f, gc.y - h * 0.015f),
                                    radius = w * 0.048f
                                ),
                                radius = w * 0.042f,
                                center = gc
                            )
                        }
                    }

                    else -> {
                        // 3D скульптурный капюшон Архимага / Оракула / Валькирии с объёмными складками и самоцветом
                        val hoodPath = Path().apply {
                            moveTo(cx - w * 0.255f, h * 0.42f)
                            cubicTo(cx - w * 0.265f, h * 0.13f, cx - w * 0.08f, h * 0.07f, cx, h * 0.04f)
                            cubicTo(cx + w * 0.08f, h * 0.07f, cx + w * 0.265f, h * 0.13f, cx + w * 0.255f, h * 0.42f)
                            cubicTo(cx + w * 0.16f, h * 0.25f, cx - w * 0.16f, h * 0.25f, cx - w * 0.255f, h * 0.42f)
                            close()
                        }
                        drawPath(
                            path = hoodPath,
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.85f), accentColor, bgColor),
                                center = Offset(cx - w * 0.07f, h * 0.14f),
                                radius = w * 0.34f
                            )
                        )
                        drawPath(
                            path = hoodPath,
                            color = Color(0xFFFACC15).copy(alpha = 0.8f),
                            style = Stroke(width = w * 0.014f)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White, Color(0xFFFACC15), Color(0xFFB45309)),
                                center = Offset(cx - w * 0.01f, h * 0.21f),
                                radius = w * 0.05f
                            ),
                            radius = w * 0.044f,
                            center = Offset(cx, h * 0.22f)
                        )
                    }
                }
            }
        }

        // Символ специализации в левом нижнем углу портрета
        Surface(
            shape = CircleShape,
            color = Color(0xFF0F172A).copy(alpha = 0.90f),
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
 * 2) 24 живых 3D-стилизованных производственных образов с визуализацией статуса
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
 * Единый Магазин и Биржа бонусов участка за внутреннюю валюту (💎 Энерго-кристаллы):
 * Вкладка 0: «3D-Аватары» (своё фото или 24 3D-образа)
 * Вкладка 1: «Бустеры и ЗИП» (Ящик ЗИП инженера за 100 💎 + 5 цифровых расходников и страховок)
 * Вкладка 2: «Привилегии» (Биржа реальных производственных купонов участка + согласование для ИТР/Руководителя)
 * Вкладка 3: «Команда и Статус» (Бригадный тотем участка +15% XP, Кофе/респект напарнику за 50 💎, Рамки/Титулы/Темы)
 */
@Composable
fun WorkAvatarPickerDialog(
    employee: CorporateEmployee,
    profile: EmployeeRpgProfile,
    rpgState: RpgWorkspaceState = RpgWorkspaceState(),
    siteEmployees: List<CorporateEmployee> = emptyList(),
    initialShopTab: Int = 0,
    onSelectAvatar: (avatarPresetId: String, customAvatarUri: String) -> Unit,
    onBuyConsumable: (ShopConsumableType) -> Unit = {},
    onBuyOrEquipItem: (String) -> Unit = {},
    onRequestWorkPerk: (WorkPerkType) -> Unit = {},
    onReviewWorkPerk: (targetEmployeeId: String, redemptionId: String, approve: Boolean) -> Unit = { _, _, _ -> },
    onSendPeerGift: (CorporateEmployee) -> Unit = {},
    onContributeSiteTotem: (Int) -> Unit = {},
    onOpenMysteryBox: () -> Unit = {},
    onAdminUpdateShopPrice: (categoryKey: String, itemId: String, newPriceCoins: Int) -> Unit = { _, _, _ -> },
    onAdminResetShopPrices: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val currentPreset = remember(employee.id, profile.avatarPresetId) {
        RpgProgressionEngine.resolveAvatarPresetForEmployee(employee, profile)
    }
    val userLevel = remember(profile.totalXp, rpgState.config) {
        RpgProgressionEngine.resolveUserLevel(profile.totalXp, rpgState.config).level
    }
    val userStatus = remember(employee.role, userLevel) {
        RpgProgressionEngine.resolveUserStatus(employee.role, userLevel)
    }
    val isAdmin = remember(employee) {
        RpgProgressionEngine.canEditShopPrices(employee)
    }
    var selectedShopTab by remember(initialShopTab) { mutableIntStateOf(initialShopTab.coerceIn(0, 3)) }
    var showDropRatesHelp by remember { mutableStateOf(false) }
    var feedbackNotice by remember { mutableStateOf<String?>(null) }
    var showAdminPriceEditor by remember { mutableStateOf(false) }
    var quickEditPriceTarget by remember { mutableStateOf<AdminQuickPriceTarget?>(null) }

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

    val shopTabTitles = listOf("3D-Аватары", "Бустеры и ЗИП", "Привилегии", "Команда и Статус")

    val allPendingPerksForSupervisor = remember(rpgState.profiles, employee.role) {
        if (!employee.role.isSupervisor) {
            emptyList()
        } else {
            rpgState.profiles.values
                .flatMap { p -> p.perkRedemptions }
                .filter { it.status == WorkPerkStatus.PENDING }
                .sortedByDescending { it.requestedAtMillis }
        }
    }

    val purchasableCatalogItems = remember(rpgState.config.customInventoryPrices) {
        RpgProgressionEngine.inventoryCatalog.filter { item ->
            rpgState.config.priceForInventoryItem(item) > 0 || item.priceCoins > 0
        }
    }

    val colleaguesForGift = remember(siteEmployees, employee.id) {
        siteEmployees.filter { it.id != employee.id }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.95f)
            .padding(vertical = 10.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Магазин и Биржа бонусов (💎)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (isAdmin) {
                        OutlinedButton(
                            onClick = { showAdminPriceEditor = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .testTag("admin_open_shop_price_editor_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Цены (Админ)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                // Плашка баланса кристаллов и кнопки шансов выпадения за задачи
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDropRatesHelp = !showDropRatesHelp }
                        .testTag("avatar_shop_currency_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                Text(text = "💎", fontSize = 18.sp)
                                Column {
                                    Text(
                                        text = "Баланс: ${profile.avatarCoins} кристаллов",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Статус: ${userStatus.titleRu} (ур. $userLevel) • Бустер: ${profile.inventory.xpBoosterCharges} зар.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                            ) {
                                Text(
                                    text = if (showDropRatesHelp) "Скрыть шансы ▲" else "Шанс дропа ▼",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        AnimatedVisibility(visible = showDropRatesHelp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Шанс получения валюты (💎) за выполнение заданий по сложности:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                TaskPriority.entries.forEach { prio ->
                                    val chance = PriorityXpRule.defaultCoinDropChance(prio)
                                    val minC = PriorityXpRule.defaultMinCoins(prio)
                                    val maxC = PriorityXpRule.defaultMaxCoins(prio)
                                    Text(
                                        text = "• ${prio.titleRu}: шанс $chance% → +$minC..$maxC 💎 (+бонус за фото и срок)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Горизонтальные вкладки категорий магазина
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    shopTabTitles.forEachIndexed { idx, tabTitle ->
                        FilterChip(
                            selected = selectedShopTab == idx,
                            onClick = {
                                selectedShopTab = idx
                                feedbackNotice = null
                            },
                            label = {
                                Text(
                                    text = tabTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selectedShopTab == idx) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("crystal_shop_tab_$idx")
                        )
                    }
                }

                feedbackNotice?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedShopTab) {
                    0 -> {
                        // ВКЛАДКА 0: 3D-АВАТАРЫ И СВОЁ ФОТО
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

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(RpgProgressionEngine.workAvatarCatalog, key = { it.id }) { preset ->
                                val effectivePrice = rpgState.config.priceForAvatar(preset)
                                val isSelected = profile.customAvatarUri.isBlank() && currentPreset.id == preset.id
                                val isUnlocked = RpgProgressionEngine.isAvatarUnlocked(employee, profile, preset.id, rpgState.config)
                                val isLevelMet = userLevel >= preset.minLevel
                                val canAfford = profile.avatarCoins >= effectivePrice
                                val rarityColor = Color(preset.rarity.hexColor)

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) {
                                        Color(preset.accentHex).copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = when {
                                            isSelected -> Color(preset.accentHex)
                                            isUnlocked -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                            else -> rarityColor.copy(alpha = 0.45f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            when {
                                                isUnlocked -> {
                                                    feedbackNotice = null
                                                    onSelectAvatar(preset.id, "")
                                                    onDismiss()
                                                }
                                                !isLevelMet -> {
                                                    val neededXp = (rpgState.config.xpRequiredForLevel(preset.minLevel) - profile.totalXp).coerceAtLeast(1)
                                                    feedbackNotice =
                                                        "🔒 Образ «${preset.titleRu}» открывается с ${preset.minLevel}-го уровня (ваш уровень: $userLevel, нужно ещё $neededXp XP). Выполняйте рабочие задачи для повышения уровня!"
                                                }
                                                canAfford -> {
                                                    feedbackNotice = null
                                                    onSelectAvatar(preset.id, "")
                                                    onDismiss()
                                                }
                                                else -> {
                                                    val deficit = (effectivePrice - profile.avatarCoins).coerceAtLeast(1)
                                                    feedbackNotice =
                                                        "Не хватает $deficit 💎 для покупки «${preset.titleRu}» (цена: $effectivePrice 💎). Выполняйте задания для дропа валюты!"
                                                }
                                            }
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
                                            border = BorderStroke(2.2.dp, Color(preset.accentHex)),
                                            modifier = Modifier.size(64.dp)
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
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = rarityColor.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        text = "${preset.rarity.titleRu} • ${preset.visualStyle.badgeRu}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = rarityColor,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = if (isUnlocked || isLevelMet) {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                    } else {
                                                        Color(0xFFDC2626).copy(alpha = 0.14f)
                                                    }
                                                ) {
                                                    Text(
                                                        text = if (isUnlocked || isLevelMet) {
                                                            "Ур. ${preset.minLevel}+"
                                                        } else {
                                                            "🔒 С ${preset.minLevel} ур."
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isUnlocked || isLevelMet) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            Color(0xFFDC2626)
                                                        },
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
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

                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            when {
                                                isSelected -> {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.CheckCircle,
                                                            contentDescription = "Выбрано",
                                                            tint = Color(preset.accentHex),
                                                            modifier = Modifier.size(22.dp)
                                                        )
                                                        Text(
                                                            text = "Надето",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(preset.accentHex),
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    }
                                                }

                                                isUnlocked -> {
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = MaterialTheme.colorScheme.secondaryContainer
                                                    ) {
                                                        Text(
                                                            text = "Выбрать",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                        )
                                                    }
                                                }

                                                !isLevelMet -> {
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                                        border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.45f))
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                            horizontalAlignment = Alignment.CenterHorizontally
                                                        ) {
                                                            Text(
                                                                text = "🔒 С ${preset.minLevel} ур.",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                color = Color(0xFFDC2626)
                                                            )
                                                            Text(
                                                                text = "💎 $effectivePrice",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                }

                                                else -> {
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = if (canAfford) {
                                                            Color(preset.accentHex)
                                                        } else {
                                                            MaterialTheme.colorScheme.surfaceVariant
                                                        },
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (canAfford) Color(preset.accentHex) else MaterialTheme.colorScheme.outlineVariant
                                                        )
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                            horizontalAlignment = Alignment.CenterHorizontally
                                                        ) {
                                                            Text(
                                                                text = "💎 $effectivePrice",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                color = if (canAfford) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                            Text(
                                                                text = if (canAfford) "Купить" else "Закрыто",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                color = if (canAfford) Color.White.copy(alpha = 0.92f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            if (isAdmin) {
                                                Surface(
                                                    onClick = {
                                                        quickEditPriceTarget = AdminQuickPriceTarget(
                                                            categoryKey = "AVATAR",
                                                            itemId = preset.id,
                                                            titleRu = "3D-Аватар: ${preset.titleRu}",
                                                            currentPrice = effectivePrice
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                                    modifier = Modifier.testTag("admin_edit_avatar_price_${preset.id}")
                                                ) {
                                                    Text(
                                                        text = "✏️ $effectivePrice 💎",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // ВКЛАДКА 1: БУСТЕРЫ, СТРАХОВКИ И «ЯЩИК ЗИП ИНЖЕНЕРА»
                        val boxPrice = rpgState.config.mysteryBoxPriceCoins.coerceAtLeast(1)
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                val canOpenBox = profile.avatarCoins >= boxPrice
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color(0xFF4C1D95).copy(alpha = 0.14f),
                                    border = BorderStroke(1.5.dp, Color(0xFFA855F7)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(text = "🧰", fontSize = 28.sp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Ящик ЗИП инженера (Кейс-рулетка)",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                                Text(
                                                    text = "Гарантированный приз по вашему уровню ($userLevel ур.): 3D-аватар, 3D-рамка или титул, +1 SP, комплект бустеров ×1.5 XP или джекпот 180 💎!",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (isAdmin) {
                                                Surface(
                                                    onClick = {
                                                        quickEditPriceTarget = AdminQuickPriceTarget(
                                                            categoryKey = "MYSTERY_BOX",
                                                            itemId = "mystery_box",
                                                            titleRu = "Ящик ЗИП инженера",
                                                            currentPrice = boxPrice
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                                ) {
                                                    Text(
                                                        text = "✏️ $boxPrice 💎",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                onOpenMysteryBox()
                                                feedbackNotice = "Ящик ЗИП открыт! Проверьте уведомление сверху и баланс."
                                            },
                                            enabled = canOpenBox,
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 46.dp)
                                                .testTag("shop_open_mystery_box_button")
                                        ) {
                                            Text(
                                                text = if (canOpenBox) {
                                                    "Открыть Ящик ЗИП за $boxPrice 💎"
                                                } else {
                                                    "Нужно $boxPrice 💎 (не хватает ${(boxPrice - profile.avatarCoins).coerceAtLeast(1)} 💎)"
                                                },
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            items(ShopConsumableType.entries, key = { it.code }) { cons ->
                                val effectivePrice = rpgState.config.priceForConsumable(cons)
                                val isLevelMet = userLevel >= cons.minLevel
                                val canAfford = profile.avatarCoins >= effectivePrice
                                val currentCountLabel = when (cons) {
                                    ShopConsumableType.XP_BOOSTER_SHIFT -> "Активно зарядов: ${profile.inventory.xpBoosterCharges}"
                                    ShopConsumableType.STREAK_SHIELD -> "В запасе жетонов: ${profile.inventory.streakRecoveryTokens}"
                                    ShopConsumableType.REPUTATION_AMNESTY -> "Текущая репутация: ${profile.reputation.score}/100"
                                    ShopConsumableType.FREE_SKILL_RESET -> "Вложено очков: ${profile.skillPointsSpent} SP"
                                    ShopConsumableType.EXTRA_SKILL_POINT -> "Доступно сейчас: ${profile.skillPointsAvailable} SP"
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isLevelMet) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                        else Color(0xFFDC2626).copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(text = cons.emoji, fontSize = 26.sp)
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = cons.titleRu,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = if (isLevelMet) {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                    } else {
                                                        Color(0xFFDC2626).copy(alpha = 0.14f)
                                                    }
                                                ) {
                                                    Text(
                                                        text = if (isLevelMet) "Ур. ${cons.minLevel}+" else "🔒 С ${cons.minLevel} ур.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isLevelMet) MaterialTheme.colorScheme.primary else Color(0xFFDC2626),
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = cons.subtitleRu,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = if (isLevelMet) {
                                                    currentCountLabel
                                                } else {
                                                    val neededXp = (rpgState.config.xpRequiredForLevel(cons.minLevel) - profile.totalXp).coerceAtLeast(1)
                                                    "🔒 Откроется на ${cons.minLevel}-м уровне (нужно ещё $neededXp XP)"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isLevelMet) MaterialTheme.colorScheme.primary else Color(0xFFDC2626)
                                            )
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    onBuyConsumable(cons)
                                                    feedbackNotice = "Приобретено: «${cons.titleRu}» (-$effectivePrice 💎)"
                                                },
                                                enabled = canAfford && isLevelMet,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 42.dp)
                                                    .testTag("shop_buy_consumable_${cons.code}")
                                            ) {
                                                Text(
                                                    text = if (isLevelMet) "💎 $effectivePrice" else "🔒 С ${cons.minLevel} ур.",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                            if (isAdmin) {
                                                Surface(
                                                    onClick = {
                                                        quickEditPriceTarget = AdminQuickPriceTarget(
                                                            categoryKey = "CONSUMABLE",
                                                            itemId = cons.code,
                                                            titleRu = cons.titleRu,
                                                            currentPrice = effectivePrice
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                ) {
                                                    Text(
                                                        text = "✏️ Цена",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // ВКЛАДКА 2: БИРЖА ПРОИЗВОДСТВЕННЫХ ПРИВИЛЕГИЙ УЧАСТКА + СОГЛАСОВАНИЕ КУПОНОВ
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (employee.role.isSupervisor && allPendingPerksForSupervisor.isNotEmpty()) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color(0xFFD97706).copy(alpha = 0.14f),
                                        border = BorderStroke(1.2.dp, Color(0xFFD97706)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "Заявки сотрудников на согласование (${allPendingPerksForSupervisor.size}):",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFB45309)
                                            )
                                            allPendingPerksForSupervisor.forEach { coupon ->
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.surface,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(10.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "${coupon.perkType.emoji} ${coupon.perkType.titleRu} (${coupon.priceCoins} 💎)",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = "Сотрудник: ${coupon.employeeName}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Row(
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Button(
                                                                onClick = {
                                                                    onReviewWorkPerk(coupon.employeeId, coupon.id, true)
                                                                    feedbackNotice = "Купон согласован!"
                                                                },
                                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .heightIn(min = 40.dp)
                                                                    .testTag("approve_perk_${coupon.id}")
                                                            ) {
                                                                Text("Согласовать", style = MaterialTheme.typography.labelMedium)
                                                            }
                                                            OutlinedButton(
                                                                onClick = {
                                                                    onReviewWorkPerk(coupon.employeeId, coupon.id, false)
                                                                    feedbackNotice = "Купон отклонён, сотруднику возвращено ${coupon.priceCoins} 💎"
                                                                },
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .heightIn(min = 40.dp)
                                                                    .testTag("reject_perk_${coupon.id}")
                                                            ) {
                                                                Text("Вернуть 💎", style = MaterialTheme.typography.labelMedium)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            items(WorkPerkType.entries, key = { it.code }) { perk ->
                                val effectivePrice = rpgState.config.priceForWorkPerk(perk)
                                val isLevelMet = userLevel >= perk.minLevel
                                val canAfford = profile.avatarCoins >= effectivePrice
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isLevelMet) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                        else Color(0xFFDC2626).copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(text = perk.emoji, fontSize = 26.sp)
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = perk.titleRu,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = if (isLevelMet) {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                    } else {
                                                        Color(0xFFDC2626).copy(alpha = 0.14f)
                                                    }
                                                ) {
                                                    Text(
                                                        text = if (isLevelMet) "Ур. ${perk.minLevel}+" else "🔒 С ${perk.minLevel} ур.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isLevelMet) MaterialTheme.colorScheme.primary else Color(0xFFDC2626),
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = perk.subtitleRu,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (!isLevelMet) {
                                                val neededXp = (rpgState.config.xpRequiredForLevel(perk.minLevel) - profile.totalXp).coerceAtLeast(1)
                                                Text(
                                                    text = "🔒 Доступно с ${perk.minLevel}-го уровня (нужно ещё $neededXp XP)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFFDC2626)
                                                )
                                            }
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    onRequestWorkPerk(perk)
                                                    feedbackNotice = "Заявка на «${perk.titleRu}» оформлена (-$effectivePrice 💎)"
                                                },
                                                enabled = canAfford && isLevelMet,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 42.dp)
                                                    .testTag("shop_redeem_perk_${perk.code}")
                                            ) {
                                                Text(
                                                    text = if (isLevelMet) "💎 $effectivePrice" else "🔒 С ${perk.minLevel} ур.",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                            if (isAdmin) {
                                                Surface(
                                                    onClick = {
                                                        quickEditPriceTarget = AdminQuickPriceTarget(
                                                            categoryKey = "PERK",
                                                            itemId = perk.code,
                                                            titleRu = perk.titleRu,
                                                            currentPrice = effectivePrice
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                ) {
                                                    Text(
                                                        text = "✏️ Цена",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (profile.perkRedemptions.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Мои купоны привилегий (${profile.perkRedemptions.size}):",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                                items(profile.perkRedemptions, key = { it.id }) { coupon ->
                                    val statusColor = when (coupon.status) {
                                        WorkPerkStatus.APPROVED -> Color(0xFF16A34A)
                                        WorkPerkStatus.REJECTED -> Color(0xFFDC2626)
                                        WorkPerkStatus.PENDING -> Color(0xFFD97706)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = statusColor.copy(alpha = 0.10f),
                                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${coupon.perkType.emoji} ${coupon.perkType.titleRu}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = coupon.status.titleRu +
                                                        if (coupon.reviewedByName.isNotBlank()) " • ${coupon.reviewedByName}" else "",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = statusColor,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            Text(
                                                text = "${coupon.priceCoins} 💎",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = statusColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        // ВКЛАДКА 3: КОМАНДНЫЙ ТОТЕМ УЧАСТКА, ПОДДЕРЖКА НАПАРНИКА И ВИЗУАЛЬНЫЙ СТАТУС
                        val totemStep = rpgState.config.siteTotemStepCoins.coerceAtLeast(10)
                        val peerGiftCost = rpgState.config.peerGiftPriceCoins.coerceAtLeast(1)
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // 1. Бригадный тотем участка
                            item {
                                val pool = rpgState.siteTotemPoolCoins
                                val target = rpgState.effectiveTotemTargetCoins
                                val progress = (pool.toFloat() / target.toFloat()).coerceIn(0f, 1f)
                                val isActive = rpgState.isSiteTotemActive
                                val canContribute = profile.avatarCoins >= totemStep

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isActive) {
                                        Color(0xFF16A34A).copy(alpha = 0.14f)
                                    } else {
                                        Color(0xFFD97706).copy(alpha = 0.12f)
                                    },
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (isActive) Color(0xFF16A34A) else Color(0xFFD97706)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(text = "🔥", fontSize = 26.sp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (isActive) {
                                                        "Бригадный тотем АКТИВЕН (+15% XP участку!)"
                                                    } else {
                                                        "Бригадный тотем участка (+15% XP всем)"
                                                    },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                                Text(
                                                    text = "Собрано бригадой: $pool / $target 💎 • Ваш вклад: ${profile.totemContributedCoins} 💎",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (isAdmin) {
                                                Surface(
                                                    onClick = {
                                                        quickEditPriceTarget = AdminQuickPriceTarget(
                                                            categoryKey = "TOTEM_STEP",
                                                            itemId = "totem_step",
                                                            titleRu = "Шаг взноса в Тотем участка",
                                                            currentPrice = totemStep
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        text = "✏️ $totemStep 💎",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(9.dp)
                                                .clip(RoundedCornerShape(5.dp)),
                                            color = if (isActive) Color(0xFF16A34A) else Color(0xFFD97706),
                                            trackColor = MaterialTheme.colorScheme.surface
                                        )
                                        Button(
                                            onClick = {
                                                onContributeSiteTotem(totemStep)
                                                feedbackNotice = "Внесено $totemStep 💎 в Тотем участка (+XP и +1 Репутации)!"
                                            },
                                            enabled = canContribute,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isActive) Color(0xFF16A34A) else Color(0xFFD97706)
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 44.dp)
                                                .testTag("shop_contribute_totem_button")
                                        ) {
                                            Text(
                                                text = "Внести $totemStep 💎 в Тотем (+15 XP, +1 Реп.)",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            // 2. Поддержка напарника («Кофе и респект на смене»)
                            if (colleaguesForGift.isNotEmpty()) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Поддержка напарника ($peerGiftCost 💎 → коллеге +30 XP, +2 Реп. и +15 💎):",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isAdmin) {
                                            Surface(
                                                onClick = {
                                                    quickEditPriceTarget = AdminQuickPriceTarget(
                                                        categoryKey = "PEER_GIFT",
                                                        itemId = "peer_gift",
                                                        titleRu = "Поддержка напарника (Кофе и респект)",
                                                        currentPrice = peerGiftCost
                                                    )
                                                },
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "✏️ $peerGiftCost 💎",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                items(colleaguesForGift.take(8), key = { "gift_${it.id}" }) { colleague ->
                                    val canGift = profile.avatarCoins >= peerGiftCost
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(text = "☕", fontSize = 22.sp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = colleague.shortName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = CorporateSeedData.sanitizePositionName(colleague.position, colleague.role),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Button(
                                                onClick = {
                                                    onSendPeerGift(colleague)
                                                    feedbackNotice = "Отправлена поддержка для ${colleague.shortName} (-$peerGiftCost 💎)!"
                                                },
                                                enabled = canGift,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 38.dp)
                                                    .testTag("shop_peer_gift_${colleague.id}")
                                            ) {
                                                Text(
                                                    text = "☕ $peerGiftCost 💎",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. Визуальный статус за кристаллы (3D-рамки, титулы, штамп ГОСТ, Золотая плашка Рейтинга)
                            item {
                                Text(
                                    text = "Статусные 3D-рамки, Титулы, Штамп ГОСТ и Золотая плашка:",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(purchasableCatalogItems, key = { "shop_item_${it.id}" }) { item ->
                                val effectivePrice = rpgState.config.priceForInventoryItem(item)
                                val owned = item.id in profile.inventory.ownedItemIds
                                val isLevelMet = userLevel >= item.minLevel
                                val equipped = when (item.category) {
                                    InventoryItemCategory.BADGE -> profile.inventory.equippedBadgeId == item.id
                                    InventoryItemCategory.AVATAR_FRAME -> profile.inventory.equippedFrameId == item.id
                                    InventoryItemCategory.TITLE -> profile.inventory.equippedTitleId == item.id
                                    InventoryItemCategory.THEME -> profile.inventory.equippedThemeId == item.id
                                }
                                val canAfford = profile.avatarCoins >= effectivePrice
                                val accent = Color(item.accentHexLong)

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (equipped) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(
                                        width = if (equipped) 2.dp else 1.dp,
                                        color = when {
                                            equipped -> accent
                                            !owned && !isLevelMet -> Color(0xFFDC2626).copy(alpha = 0.4f)
                                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${item.category.titleRu} • ${item.rarity.titleRu}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = accent,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = if (owned || isLevelMet) {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                    } else {
                                                        Color(0xFFDC2626).copy(alpha = 0.14f)
                                                    }
                                                ) {
                                                    Text(
                                                        text = if (owned || isLevelMet) "Ур. ${item.minLevel}+" else "🔒 С ${item.minLevel} ур.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (owned || isLevelMet) MaterialTheme.colorScheme.primary else Color(0xFFDC2626),
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = item.nameRu,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = item.descriptionRu,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    onBuyOrEquipItem(item.id)
                                                    feedbackNotice = if (owned) {
                                                        "Экипировка обновлена: «${item.nameRu}»"
                                                    } else {
                                                        "Куплено и надето: «${item.nameRu}» (-$effectivePrice 💎)"
                                                    }
                                                },
                                                enabled = owned || (isLevelMet && canAfford),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 40.dp)
                                                    .testTag("shop_buy_item_${item.id}")
                                            ) {
                                                Text(
                                                    text = when {
                                                        equipped -> "Снять"
                                                        owned -> "Надеть"
                                                        !isLevelMet -> "🔒 С ${item.minLevel} ур."
                                                        else -> "💎 $effectivePrice"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                            if (isAdmin) {
                                                Surface(
                                                    onClick = {
                                                        quickEditPriceTarget = AdminQuickPriceTarget(
                                                            categoryKey = "INVENTORY",
                                                            itemId = item.id,
                                                            titleRu = item.nameRu,
                                                            currentPrice = effectivePrice
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                ) {
                                                    Text(
                                                        text = "✏️ $effectivePrice 💎",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть")
            }
        }
    )

    quickEditPriceTarget?.let { target ->
        AdminQuickSinglePriceDialog(
            target = target,
            onDismiss = { quickEditPriceTarget = null },
            onSave = { newPrice ->
                onAdminUpdateShopPrice(target.categoryKey, target.itemId, newPrice)
                feedbackNotice = "Цена «${target.titleRu}» обновлена: $newPrice 💎"
                quickEditPriceTarget = null
            }
        )
    }

    if (showAdminPriceEditor) {
        AdminShopPriceEditorDialog(
            config = rpgState.config,
            onUpdatePrice = { catKey, id, price ->
                onAdminUpdateShopPrice(catKey, id, price)
            },
            onResetAllPrices = {
                onAdminResetShopPrices()
                feedbackNotice = "Все цены магазина сброшены по умолчанию"
            },
            onDismiss = { showAdminPriceEditor = false }
        )
    }
}

private data class AdminQuickPriceTarget(
    val categoryKey: String,
    val itemId: String,
    val titleRu: String,
    val currentPrice: Int
)

@Composable
private fun AdminQuickSinglePriceDialog(
    target: AdminQuickPriceTarget,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var priceText by remember(target) { mutableStateOf(target.currentPrice.toString()) }
    val parsed = priceText.trim().toIntOrNull()
    val isValid = parsed != null && parsed in 0..50_000

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Изменить стоимость (💎)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = target.titleRu,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Стоимость в кристаллах (💎)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_quick_price_input")
                )
                Text(
                    text = "Укажите 0 💎, чтобы сделать предмет бесплатным (или выдаваемым только за достижение).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsed != null) onSave(parsed) },
                enabled = isValid,
                modifier = Modifier.testTag("admin_quick_price_save_button")
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

/**
 * Полноценный редактор цен для Администратора:
 * Позволяет редактировать стоимость инвентаря, 3D-аватаров, бустеров/расходников, привилегий и командных бонусов.
 */
@Composable
fun AdminShopPriceEditorDialog(
    config: GamificationConfig,
    onUpdatePrice: (categoryKey: String, itemId: String, newPriceCoins: Int) -> Unit,
    onResetAllPrices: () -> Unit,
    onDismiss: () -> Unit
) {
    var editorTab by remember { mutableIntStateOf(0) }
    var editTarget by remember { mutableStateOf<AdminQuickPriceTarget?>(null) }
    var savedBanner by remember { mutableStateOf<String?>(null) }

    val tabLabels = listOf(
        "Инвентарь",
        "3D-Аватары",
        "Бустеры и ЗИП",
        "Привилегии и Команда"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.95f)
            .padding(vertical = 12.dp)
            .testTag("admin_shop_price_editor_dialog"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Управление ценами (Администратор)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            onResetAllPrices()
                            savedBanner = "Все цены возвращены к заводским значениям"
                        },
                        modifier = Modifier.testTag("admin_reset_all_prices_button")
                    ) {
                        Text("Сбросить всё", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tabLabels.forEachIndexed { idx, title ->
                        FilterChip(
                            selected = editorTab == idx,
                            onClick = { editorTab = idx },
                            label = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (editorTab == idx) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("admin_price_tab_$idx")
                        )
                    }
                }
                savedBanner?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF16A34A).copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF16A34A),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (editorTab) {
                    0 -> {
                        // Инвентарь (все предметы: титулы, рамки, значки, темы)
                        items(RpgProgressionEngine.inventoryCatalog, key = { "adm_inv_${it.id}" }) { item ->
                            val price = config.priceForInventoryItem(item)
                            AdminPriceRowItem(
                                title = item.nameRu,
                                subtitle = "${item.category.titleRu} • ${item.rarity.titleRu} (базовая: ${item.priceCoins} 💎)",
                                currentPrice = price,
                                testTag = "admin_price_row_inv_${item.id}",
                                onClickEdit = {
                                    editTarget = AdminQuickPriceTarget(
                                        categoryKey = "INVENTORY",
                                        itemId = item.id,
                                        titleRu = "${item.category.titleRu}: ${item.nameRu}",
                                        currentPrice = price
                                    )
                                }
                            )
                        }
                    }

                    1 -> {
                        // 3D-Аватары
                        items(RpgProgressionEngine.workAvatarCatalog, key = { "adm_av_${it.id}" }) { preset ->
                            val price = config.priceForAvatar(preset)
                            AdminPriceRowItem(
                                title = preset.titleRu,
                                subtitle = "${preset.rarity.titleRu} • ${preset.visualStyle.badgeRu} (базовая: ${preset.priceCoins} 💎)",
                                currentPrice = price,
                                testTag = "admin_price_row_avatar_${preset.id}",
                                onClickEdit = {
                                    editTarget = AdminQuickPriceTarget(
                                        categoryKey = "AVATAR",
                                        itemId = preset.id,
                                        titleRu = "3D-Аватар: ${preset.titleRu}",
                                        currentPrice = price
                                    )
                                }
                            )
                        }
                    }

                    2 -> {
                        // Ящик ЗИП + Бустеры и расходники
                        item {
                            AdminPriceRowItem(
                                title = "🧰 Ящик ЗИП инженера (Кейс-рулетка)",
                                subtitle = "Беспроигрышная рулетка с 3D-аватарами, рамками, SP и бустерами (базовая: 100 💎)",
                                currentPrice = config.mysteryBoxPriceCoins,
                                testTag = "admin_price_row_mystery_box",
                                onClickEdit = {
                                    editTarget = AdminQuickPriceTarget(
                                        categoryKey = "MYSTERY_BOX",
                                        itemId = "mystery_box",
                                        titleRu = "Ящик ЗИП инженера",
                                        currentPrice = config.mysteryBoxPriceCoins
                                    )
                                }
                            )
                        }
                        items(ShopConsumableType.entries, key = { "adm_cons_${it.code}" }) { cons ->
                            val price = config.priceForConsumable(cons)
                            AdminPriceRowItem(
                                title = "${cons.emoji} ${cons.titleRu}",
                                subtitle = "${cons.subtitleRu} (базовая: ${cons.priceCoins} 💎)",
                                currentPrice = price,
                                testTag = "admin_price_row_cons_${cons.code}",
                                onClickEdit = {
                                    editTarget = AdminQuickPriceTarget(
                                        categoryKey = "CONSUMABLE",
                                        itemId = cons.code,
                                        titleRu = cons.titleRu,
                                        currentPrice = price
                                    )
                                }
                            )
                        }
                    }

                    3 -> {
                        // Привилегии, Подарок напарнику, Тотем участка
                        items(WorkPerkType.entries, key = { "adm_perk_${it.code}" }) { perk ->
                            val price = config.priceForWorkPerk(perk)
                            AdminPriceRowItem(
                                title = "${perk.emoji} ${perk.titleRu}",
                                subtitle = "${perk.subtitleRu} (базовая: ${perk.priceCoins} 💎)",
                                currentPrice = price,
                                testTag = "admin_price_row_perk_${perk.code}",
                                onClickEdit = {
                                    editTarget = AdminQuickPriceTarget(
                                        categoryKey = "PERK",
                                        itemId = perk.code,
                                        titleRu = perk.titleRu,
                                        currentPrice = price
                                    )
                                }
                            )
                        }
                        item {
                            AdminPriceRowItem(
                                title = "☕ Поддержка напарника («Кофе и респект»)",
                                subtitle = "Стоимость отправки бонуса коллеге в Рейтинге и Магазине (базовая: 50 💎)",
                                currentPrice = config.peerGiftPriceCoins,
                                testTag = "admin_price_row_peer_gift",
                                onClickEdit = {
                                    editTarget = AdminQuickPriceTarget(
                                        categoryKey = "PEER_GIFT",
                                        itemId = "peer_gift",
                                        titleRu = "Поддержка напарника",
                                        currentPrice = config.peerGiftPriceCoins
                                    )
                                }
                            )
                        }
                        item {
                            AdminPriceRowItem(
                                title = "🔥 Шаг взноса в Бригадный тотем участка",
                                subtitle = "Разовый взнос сотрудника в общий котёл участка (базовая: 100 💎)",
                                currentPrice = config.siteTotemStepCoins,
                                testTag = "admin_price_row_totem_step",
                                onClickEdit = {
                                    editTarget = AdminQuickPriceTarget(
                                        categoryKey = "TOTEM_STEP",
                                        itemId = "totem_step",
                                        titleRu = "Шаг взноса в Бригадный тотем",
                                        currentPrice = config.siteTotemStepCoins
                                    )
                                }
                            )
                        }
                        item {
                            AdminPriceRowItem(
                                title = "🎯 Цель сбора Бригадного тотема (+15% XP)",
                                subtitle = "Общая сумма кристаллов для активации баффа участка (базовая: 2000 💎)",
                                currentPrice = config.siteTotemTargetCoins,
                                testTag = "admin_price_row_totem_target",
                                onClickEdit = {
                                    editTarget = AdminQuickPriceTarget(
                                        categoryKey = "TOTEM_TARGET",
                                        itemId = "totem_target",
                                        titleRu = "Цель сбора Бригадного тотема",
                                        currentPrice = config.siteTotemTargetCoins
                                    )
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Готово")
            }
        }
    )

    editTarget?.let { target ->
        AdminQuickSinglePriceDialog(
            target = target,
            onDismiss = { editTarget = null },
            onSave = { newPrice ->
                onUpdatePrice(target.categoryKey, target.itemId, newPrice)
                savedBanner = "Обновлено: «${target.titleRu}» → $newPrice 💎"
                editTarget = null
            }
        )
    }
}

@Composable
private fun AdminPriceRowItem(
    title: String,
    subtitle: String,
    currentPrice: Int,
    testTag: String,
    onClickEdit: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClickEdit() }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onClickEdit,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Text(
                    text = "✏️ 💎 $currentPrice",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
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
    onUpdateAvatar: (String, String) -> Unit = { _, _ -> },
    onBuyShopConsumable: (ShopConsumableType) -> Unit = {},
    onRequestWorkPerk: (WorkPerkType) -> Unit = {},
    onReviewWorkPerk: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onSendPeerGift: (CorporateEmployee) -> Unit = {},
    onContributeSiteTotem: (Int) -> Unit = {},
    onOpenMysteryBox: () -> Unit = {},
    onAdminUpdateShopPrice: (String, String, Int) -> Unit = { _, _, _ -> },
    onAdminResetShopPrices: () -> Unit = {},
    onAdminCreateCustomQuest: (
        titleRu: String,
        descriptionRu: String,
        cadence: QuestCadence,
        metricType: com.example.domain.rpg.QuestMetricType,
        targetCount: Int,
        xpReward: Int,
        coinsReward: Int,
        reputationReward: Int,
        minRoleWeight: Int
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onAdminDeleteCustomQuest: (String) -> Unit = {}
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
    var initialShopDialogTab by remember { mutableIntStateOf(0) }
    var showFullProfileDetailsDialog by remember { mutableStateOf(false) }
    var showAdminPriceEditorFromScreen by remember { mutableStateOf(false) }
    var showPersonalIdCardDialog by remember { mutableStateOf(false) }
    var showAdminQuestConstructorDialog by remember { mutableStateOf(false) }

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
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 14.sp,
                                    maxLines = 2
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
                    onOpenAvatarPicker = {
                        if (isSelf) {
                            initialShopDialogTab = 0
                            showAvatarPicker = true
                        }
                    },
                    onOpenCrystalShopTab = { tabIdx ->
                        if (isSelf) {
                            initialShopDialogTab = tabIdx
                            showAvatarPicker = true
                        }
                    },
                    onOpenProfileDetails = { showFullProfileDetailsDialog = true },
                    onOpenPersonalIdCard = { showPersonalIdCardDialog = true },
                    onOpenQuestConstructor = if (activeEmployee.role.isAdmin || activeEmployee.role == CorporateRole.HEAD) {
                        { showAdminQuestConstructorDialog = true }
                    } else {
                        null
                    },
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
                    onSetPrivacy = onSetLeaderboardPrivacy,
                    onSendPeerGift = onSendPeerGift,
                    onContributeSiteTotem = onContributeSiteTotem
                )

                2 -> RpgInventoryAndSkillsGridTabContent(
                    viewer = activeEmployee,
                    targetEmployee = targetEmployee,
                    profile = profile,
                    userLevel = userLevel.level,
                    rpgState = rpgState,
                    isSelf = isSelf,
                    onOpenAvatarPicker = {
                        if (isSelf) {
                            initialShopDialogTab = 0
                            showAvatarPicker = true
                        }
                    },
                    onOpenCrystalShopTab = { tabIdx ->
                        if (isSelf) {
                            initialShopDialogTab = tabIdx
                            showAvatarPicker = true
                        }
                    },
                    onOpenAdminPriceEditor = { showAdminPriceEditorFromScreen = true },
                    onAdminUpdateShopPrice = onAdminUpdateShopPrice,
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
            rpgState = rpgState,
            siteEmployees = visibleEmployees,
            initialShopTab = initialShopDialogTab,
            onSelectAvatar = onUpdateAvatar,
            onBuyConsumable = onBuyShopConsumable,
            onBuyOrEquipItem = onEquipInventoryItem,
            onRequestWorkPerk = onRequestWorkPerk,
            onReviewWorkPerk = onReviewWorkPerk,
            onSendPeerGift = onSendPeerGift,
            onContributeSiteTotem = onContributeSiteTotem,
            onOpenMysteryBox = onOpenMysteryBox,
            onAdminUpdateShopPrice = onAdminUpdateShopPrice,
            onAdminResetShopPrices = onAdminResetShopPrices,
            onDismiss = { showAvatarPicker = false }
        )
    }

    if (showAdminPriceEditorFromScreen) {
        AdminShopPriceEditorDialog(
            config = rpgState.config,
            onUpdatePrice = onAdminUpdateShopPrice,
            onResetAllPrices = onAdminResetShopPrices,
            onDismiss = { showAdminPriceEditorFromScreen = false }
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
                if (isSelf) {
                    initialShopDialogTab = 0
                    showAvatarPicker = true
                }
            },
            onDismiss = { showFullProfileDetailsDialog = false }
        )
    }

    if (showPersonalIdCardDialog) {
        val idCardData = remember(targetEmployee, rpgState) {
            RpgProgressionEngine.buildPersonalRpgIdCardData(
                employee = targetEmployee,
                state = rpgState
            )
        }
        com.example.ui.components.PersonalRpgIdCardDialog(
            cardData = idCardData,
            onDismiss = { showPersonalIdCardDialog = false }
        )
    }

    if (showAdminQuestConstructorDialog) {
        com.example.ui.components.AdminQuestConstructorDialog(
            customQuests = rpgState.config.customQuests,
            onSaveCustomQuest = onAdminCreateCustomQuest,
            onDeleteCustomQuest = onAdminDeleteCustomQuest,
            onDismiss = { showAdminQuestConstructorDialog = false }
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
    onUpdateAvatar: (String, String) -> Unit = { _, _ -> },
    onBuyShopConsumable: (ShopConsumableType) -> Unit = {},
    onRequestWorkPerk: (WorkPerkType) -> Unit = {},
    onReviewWorkPerk: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onSendPeerGift: (CorporateEmployee) -> Unit = {},
    onContributeSiteTotem: (Int) -> Unit = {},
    onOpenMysteryBox: () -> Unit = {},
    onAdminUpdateShopPrice: (String, String, Int) -> Unit = { _, _, _ -> },
    onAdminResetShopPrices: () -> Unit = {}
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
            onUpdateAvatar = onUpdateAvatar,
            onBuyShopConsumable = onBuyShopConsumable,
            onRequestWorkPerk = onRequestWorkPerk,
            onReviewWorkPerk = onReviewWorkPerk,
            onSendPeerGift = onSendPeerGift,
            onContributeSiteTotem = onContributeSiteTotem,
            onOpenMysteryBox = onOpenMysteryBox,
            onAdminUpdateShopPrice = onAdminUpdateShopPrice,
            onAdminResetShopPrices = onAdminResetShopPrices
        )
    }
}

/**
 * ТАБ 1: «Мой прогресс»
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
    onOpenCrystalShopTab: (Int) -> Unit = {},
    onOpenProfileDetails: () -> Unit,
    onOpenPersonalIdCard: () -> Unit = {},
    onOpenQuestConstructor: (() -> Unit)? = null,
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
                onOpenCrystalShopTab = onOpenCrystalShopTab,
                onOpenProfileDetails = onOpenProfileDetails,
                onOpenPersonalIdCard = onOpenPersonalIdCard,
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
                currentEpochDay = currentEpochDay,
                onOpenQuestConstructor = onOpenQuestConstructor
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
    onOpenCrystalShopTab: (Int) -> Unit = {},
    onOpenProfileDetails: () -> Unit,
    onOpenPersonalIdCard: () -> Unit = {},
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

                    // Образ аватара / экипированный титул + баланс кристаллов и магазин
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
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF59E0B).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = isSelf) { onOpenCrystalShopTab(1) }
                                .testTag("rpg_hero_coins_badge")
                        ) {
                            Text(
                                text = if (isSelf) "💎 ${profile.avatarCoins} • Магазин ›" else "💎 ${profile.avatarCoins}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFD97706),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        if (profile.inventory.xpBoosterCharges > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF16A34A).copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "⚡ ×1.5 (${profile.inventory.xpBoosterCharges})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF16A34A),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenPersonalIdCard,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .testTag("rpg_open_personal_id_card_button")
                ) {
                    Text(
                        text = "🪪 Карта-удостоверение (PNG)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isSelf && level.isMaxLevel) {
                    Button(
                        onClick = onRequestPrestige,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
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
                            .heightIn(min = 44.dp)
                            .testTag("rpg_manual_adjust_button")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Корр. XP", maxLines = 1)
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
    currentEpochDay: Long,
    onOpenQuestConstructor: (() -> Unit)? = null
) {
    val weekNum = currentEpochDay / 7L
    val availableQuests = remember(targetEmployee.role, rpgState.config.customQuests) {
        RpgProgressionEngine.effectiveQuestCatalog(rpgState.config).filter {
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
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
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
                            text = "Мои квесты (${availableQuests.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (onOpenQuestConstructor != null) {
                        OutlinedButton(
                            onClick = onOpenQuestConstructor,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("open_admin_quest_constructor_button")
                        ) {
                            Text(
                                text = "+ Конструктор квестов",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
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
    onSetPrivacy: (LeaderboardPrivacy) -> Unit,
    onSendPeerGift: (CorporateEmployee) -> Unit = {},
    onContributeSiteTotem: (Int) -> Unit = {}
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
                val peerGiftCost = rpgState.config.peerGiftPriceCoins.coerceAtLeast(1)
                val viewerCoins = rpgState.profileForEmployee(viewer).avatarCoins

                CompactEmployeeRatingCard(
                    rankPosition = rankIndex,
                    employee = emp,
                    isSelf = emp.id == viewer.id,
                    isSelected = emp.id == targetEmployee.id,
                    profile = empProfile,
                    level = empLevel,
                    status = empStatus,
                    peerGiftCostCoins = peerGiftCost,
                    canAdjust = canAdjustEmp,
                    canSendPeerGift = emp.id != viewer.id && viewerCoins >= peerGiftCost,
                    onClick = {
                        onSelectEmployee(emp.id)
                        onInspectEmployeeInProgressTab(emp.id)
                    },
                    onRequestAdjust = { onRequestAdjust(emp) },
                    onSendPeerGift = { onSendPeerGift(emp) }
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
 * - Аватар с уровнем, Имя (titleMedium Bold), цветной бейдж статуса («Руководитель» и др.) рядом с именем,
 *   Должность одной строкой (bodyMedium), Компактный прогресс-бар XP и кол-во SP.
 * - Для всех сотрудников на карточке отображаются заработанные, купленные, надетые и применённые предметы,
 *   титулы, 3D-образы, рамки, значки, темы, активные бустеры, купоны привилегий и статусы.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactEmployeeRatingCard(
    rankPosition: Int,
    employee: CorporateEmployee,
    isSelf: Boolean,
    isSelected: Boolean,
    profile: EmployeeRpgProfile,
    level: UserLevel,
    status: UserStatus,
    peerGiftCostCoins: Int = 50,
    canAdjust: Boolean,
    canSendPeerGift: Boolean = false,
    onClick: () -> Unit,
    onRequestAdjust: () -> Unit,
    onSendPeerGift: () -> Unit = {}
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

    val avatarPreset = remember(employee.id, profile.avatarPresetId) {
        RpgProgressionEngine.resolveAvatarPresetForEmployee(employee, profile)
    }
    val equippedTitle = remember(profile.inventory.equippedTitleId) {
        profile.inventory.equippedTitleId?.let { id ->
            RpgProgressionEngine.inventoryCatalog.firstOrNull { it.id == id }
        }
    }
    val equippedBadge = remember(profile.inventory.equippedBadgeId) {
        profile.inventory.equippedBadgeId?.let { id ->
            RpgProgressionEngine.inventoryCatalog.firstOrNull { it.id == id }
        }
    }
    val equippedFrame = remember(profile.inventory.equippedFrameId) {
        profile.inventory.equippedFrameId?.let { id ->
            RpgProgressionEngine.inventoryCatalog.firstOrNull { it.id == id }
        }
    }
    val equippedTheme = remember(profile.inventory.equippedThemeId) {
        profile.inventory.equippedThemeId?.let { id ->
            RpgProgressionEngine.inventoryCatalog.firstOrNull { it.id == id }
        }
    }
    val activePerks = remember(profile.perkRedemptions) {
        profile.perkRedemptions.filter { it.status == WorkPerkStatus.APPROVED || it.status == WorkPerkStatus.PENDING }
    }

    val hasGoldenTheme = profile.inventory.equippedThemeId == "item_theme_gold_leader"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = when {
            hasGoldenTheme -> Color(0xFFF59E0B).copy(alpha = 0.10f)
            isSelf -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
            else -> MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (hasGoldenTheme) 1.5.dp else 1.dp,
            color = if (hasGoldenTheme) {
                Color(0xFFD97706).copy(alpha = 0.7f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            }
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

                // Компактный бейдж количества SP + кнопка поддержки напарника
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isSelf) {
                            Surface(
                                onClick = onSendPeerGift,
                                enabled = canSendPeerGift,
                                shape = RoundedCornerShape(8.dp),
                                color = if (canSendPeerGift) {
                                    Color(0xFFD97706).copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                },
                                modifier = Modifier.testTag("rpg_peer_gift_rating_${employee.id}")
                            ) {
                                Text(
                                    text = "☕ $peerGiftCostCoins 💎",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (canSendPeerGift) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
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
            }

            // Витрина надетых, применённых и заработанных предметов, титулов, образов и статусов сотрудника
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rpg_rating_card_loadout_${employee.id}"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // 1. Надетый Титул (если есть) + 3D-образ аватара
                if (equippedTitle != null) {
                    RatingStatusMiniChip(
                        text = "👑 Титул: «${equippedTitle.nameRu}»",
                        accentColor = Color(equippedTitle.accentHexLong)
                    )
                }
                RatingStatusMiniChip(
                    text = if (profile.customAvatarUri.isNotBlank()) {
                        "📸 Личное фото • «${avatarPreset.titleRu}»"
                    } else {
                        "🎭 Образ: «${avatarPreset.titleRu}»"
                    },
                    accentColor = Color(avatarPreset.accentHex)
                )

                // 2. Надетый Значок / Штамп
                if (equippedBadge != null) {
                    RatingStatusMiniChip(
                        text = "🎖 ${equippedBadge.nameRu}",
                        accentColor = Color(equippedBadge.accentHexLong)
                    )
                }

                // 3. Надетая 3D-рамка аватара
                if (equippedFrame != null) {
                    RatingStatusMiniChip(
                        text = "🛡 Рамка: ${equippedFrame.nameRu}",
                        accentColor = Color(equippedFrame.accentHexLong)
                    )
                }

                // 4. Надетая тема карточки (Золотая плашка и др.)
                if (equippedTheme != null) {
                    RatingStatusMiniChip(
                        text = "✨ ${equippedTheme.nameRu}",
                        accentColor = Color(equippedTheme.accentHexLong)
                    )
                }

                // 5. Престиж (если активирован)
                if (profile.prestige.prestigeLevel > 0) {
                    RatingStatusMiniChip(
                        text = "★ ${profile.prestige.emblemTitle.ifBlank { "Престиж ${profile.prestige.prestigeLevel}" }}",
                        accentColor = Color(0xFFD97706)
                    )
                }

                // 6. Применённый бустер опыта ×1.5 XP
                if (profile.inventory.xpBoosterCharges > 0) {
                    RatingStatusMiniChip(
                        text = "⚡ Бустер ×1.5 XP (${profile.inventory.xpBoosterCharges} зар.)",
                        accentColor = Color(0xFF7C3AED)
                    )
                }

                // 7. Купленные / согласованные производственные привилегии
                activePerks.take(2).forEach { coupon ->
                    val perkColor = if (coupon.status == WorkPerkStatus.APPROVED) Color(0xFF16A34A) else Color(0xFFD97706)
                    RatingStatusMiniChip(
                        text = "${coupon.perkType.emoji} ${coupon.perkType.titleRu}",
                        accentColor = perkColor
                    )
                }

                // 8. Серия без просрочек и уровень Репутации
                if (profile.streak.currentDays > 0) {
                    RatingStatusMiniChip(
                        text = "🔥 Серия ${profile.streak.currentDays} дн.",
                        accentColor = Color(0xFFEA580C)
                    )
                }
                RatingStatusMiniChip(
                    text = "🛡 Репутация ${profile.reputation.score}/100 • ${profile.reputation.tierTitleRu}",
                    accentColor = Color(0xFF0284C7)
                )

                // 9. Сводка заработанной и купленной коллекции (предметы, ачивки, вклад в Тотем)
                val unlockedAvatarsCount = profile.unlockedAvatarIds.size.coerceAtLeast(1)
                val ownedItemsCount = profile.inventory.ownedItemIds.size
                val achievementsCount = profile.achievements.size
                RatingStatusMiniChip(
                    text = "🎒 Предметов: $ownedItemsCount • Образов: $unlockedAvatarsCount • 🏆 Ачивок: $achievementsCount",
                    accentColor = MaterialTheme.colorScheme.primary
                )
                if (profile.totemContributedCoins > 0) {
                    RatingStatusMiniChip(
                        text = "🔥 Вклад в Тотем: ${profile.totemContributedCoins} 💎",
                        accentColor = Color(0xFFD97706)
                    )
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

@Composable
private fun RatingStatusMiniChip(
    text: String,
    accentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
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
 * - Карточка предмета: визуальная иконка предмета, полное название БЕЗ обрезки и полное описание условия/эффекта,
 *   кнопка «Надеть»/«Снять»/«Купить» или иконка замка.
 * - Для Администратора доступна кнопка «⚙️ Цены (Админ)» и быстрое редактирование цены любого предмета.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RpgInventoryAndSkillsGridTabContent(
    viewer: CorporateEmployee,
    targetEmployee: CorporateEmployee,
    profile: EmployeeRpgProfile,
    userLevel: Int,
    rpgState: RpgWorkspaceState,
    isSelf: Boolean,
    onOpenAvatarPicker: () -> Unit,
    onOpenCrystalShopTab: (Int) -> Unit = {},
    onOpenAdminPriceEditor: () -> Unit = {},
    onAdminUpdateShopPrice: (String, String, Int) -> Unit = { _, _, _ -> },
    onEquipItem: (String) -> Unit,
    onUpgradeSkill: (String) -> Unit,
    onRequestReset: () -> Unit
) {
    val defaultService = remember(targetEmployee) {
        RpgProgressionEngine.resolveEmployeeServiceSpecialization(targetEmployee)
    }
    var selectedService by remember(defaultService) { mutableStateOf(defaultService) }
    var revealedLockedItemIds by remember { mutableStateOf(setOf<String>()) }
    var quickEditInventoryTarget by remember { mutableStateOf<AdminQuickPriceTarget?>(null) }
    var showLevelRoadmap by remember { mutableStateOf(false) }

    val isAdmin = remember(viewer) {
        RpgProgressionEngine.canEditShopPrices(viewer)
    }

    val levelRoadmap = remember(profile.totalXp, rpgState.config) {
        RpgProgressionEngine.buildLevelUnlockRoadmap(profile.totalXp, rpgState.config)
    }

    val nextUnlockTier = remember(levelRoadmap, userLevel) {
        levelRoadmap.firstOrNull { !it.isReached && it.level > userLevel }
    }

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
        // Карточка выбора аватара и Магазина / Биржи бонусов за 💎 кристаллы
        item(span = { GridItemSpan(2) }) {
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
                                Text("3D-Образы", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    if (isSelf) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = { onOpenCrystalShopTab(1) },
                                label = { Text("⚡ Бустеры и Ящик ЗИП") },
                                modifier = Modifier.testTag("rpg_open_shop_boosters_chip")
                            )
                            FilterChip(
                                selected = false,
                                onClick = { onOpenCrystalShopTab(2) },
                                label = { Text("🎟 Биржа привилегий") },
                                modifier = Modifier.testTag("rpg_open_shop_perks_chip")
                            )
                            FilterChip(
                                selected = false,
                                onClick = { onOpenCrystalShopTab(3) },
                                label = { Text("🔥 Тотем и Статус") },
                                modifier = Modifier.testTag("rpg_open_shop_team_chip")
                            )
                            if (isAdmin) {
                                FilterChip(
                                    selected = false,
                                    onClick = onOpenAdminPriceEditor,
                                    label = { Text("⚙️ Цены (Админ)") },
                                    modifier = Modifier.testTag("rpg_open_admin_price_editor_chip")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Дорожная карта открытий по уровням (стимул зарабатывать опыт XP)
        item(span = { GridItemSpan(2) }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showLevelRoadmap = !showLevelRoadmap }
                    .testTag("rpg_level_unlock_roadmap_card")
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
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "🎯 Карта открытий по уровням (Ур. $userLevel • ${profile.totalXp} XP)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (nextUnlockTier != null) {
                                    val needed = (nextUnlockTier.xpRequired - profile.totalXp).coerceAtLeast(1)
                                    "На ${nextUnlockTier.level}-м уровне (ещё $needed XP): ${nextUnlockTier.unlockDescriptions.take(2).joinToString(", ")}"
                                } else {
                                    "Все уровневые ступени инвентаря, аватаров и привилегий открыты!"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                        ) {
                            Text(
                                text = if (showLevelRoadmap) "Свернуть ▲" else "Все уровни ▼",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = showLevelRoadmap) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            levelRoadmap.forEach { tier ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (tier.isReached) {
                                        Color(0xFF16A34A).copy(alpha = 0.10f)
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (tier.isReached) Color(0xFF16A34A).copy(alpha = 0.45f)
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (tier.isReached) {
                                                    "✅ Уровень ${tier.level} (открыто)"
                                                } else {
                                                    "🔒 Уровень ${tier.level} (требуется ${tier.xpRequired} XP)"
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (tier.isReached) Color(0xFF15803D) else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (!tier.isReached) {
                                                val diff = (tier.xpRequired - profile.totalXp).coerceAtLeast(1)
                                                Text(
                                                    text = "Ещё $diff XP",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFDC2626)
                                                )
                                            }
                                        }
                                        tier.unlockDescriptions.forEach { desc ->
                                            Text(
                                                text = "• $desc",
                                                style = MaterialTheme.typography.bodySmall,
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "💎 ${profile.avatarCoins} кристаллов",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFD97706)
                    )
                    if (isAdmin) {
                        Surface(
                            onClick = onOpenAdminPriceEditor,
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            modifier = Modifier.testTag("rpg_inventory_admin_prices_button")
                        ) {
                            Text(
                                text = "⚙️ Цены",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Сетка предметов инвентаря (2 колонки)
        items(
            items = RpgProgressionEngine.inventoryCatalog,
            key = { it.id }
        ) { item ->
            val effectivePrice = rpgState.config.priceForInventoryItem(item)
            val owned = item.id in profile.inventory.ownedItemIds
            val equipped = when (item.category) {
                InventoryItemCategory.BADGE -> profile.inventory.equippedBadgeId == item.id
                InventoryItemCategory.AVATAR_FRAME -> profile.inventory.equippedFrameId == item.id
                InventoryItemCategory.TITLE -> profile.inventory.equippedTitleId == item.id
                InventoryItemCategory.THEME -> profile.inventory.equippedThemeId == item.id
            }
            val showLockedCondition = item.id in revealedLockedItemIds

            InventoryGridItemCard(
                item = item,
                userLevel = userLevel,
                effectivePriceCoins = effectivePrice,
                owned = owned,
                equipped = equipped,
                isSelf = isSelf,
                isAdmin = isAdmin,
                canAffordPurchase = profile.avatarCoins >= effectivePrice && effectivePrice > 0,
                showLockedCondition = showLockedCondition,
                onToggleRevealCondition = {
                    revealedLockedItemIds = if (showLockedCondition) {
                        revealedLockedItemIds - item.id
                    } else {
                        revealedLockedItemIds + item.id
                    }
                },
                onEquip = { onEquipItem(item.id) },
                onAdminEditPrice = {
                    quickEditInventoryTarget = AdminQuickPriceTarget(
                        categoryKey = "INVENTORY",
                        itemId = item.id,
                        titleRu = "${item.category.titleRu}: ${item.nameRu}",
                        currentPrice = effectivePrice
                    )
                }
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

    quickEditInventoryTarget?.let { target ->
        AdminQuickSinglePriceDialog(
            target = target,
            onDismiss = { quickEditInventoryTarget = null },
            onSave = { newPrice ->
                onAdminUpdateShopPrice(target.categoryKey, target.itemId, newPrice)
                quickEditInventoryTarget = null
            }
        )
    }
}

/**
 * Карточка предмета в 2-колоночной сетке инвентаря (LazyVerticalGrid):
 * - Визуальная иконка предмета + бейдж требуемого уровня (`Ур. X+` / `🔒 С X ур.`)
 * - Полное название `item.nameRu` и полное описание `item.descriptionRu` БЕЗ обрезки (`maxLines` снят),
 *   чтобы весь текст предмета был виден на карточке полностью.
 * - Для Администратора — кнопка быстрого изменения цены прямо на карточке.
 */
@Composable
private fun InventoryGridItemCard(
    item: InventoryItem,
    userLevel: Int = 1,
    effectivePriceCoins: Int = item.priceCoins,
    owned: Boolean,
    equipped: Boolean,
    isSelf: Boolean,
    isAdmin: Boolean = false,
    canAffordPurchase: Boolean = false,
    showLockedCondition: Boolean,
    onToggleRevealCondition: () -> Unit,
    onEquip: () -> Unit,
    onAdminEditPrice: () -> Unit = {}
) {
    val itemAccent = Color(item.accentHexLong)
    val itemIcon: ImageVector = when (item.category) {
        InventoryItemCategory.BADGE -> Icons.Default.MilitaryTech
        InventoryItemCategory.AVATAR_FRAME -> Icons.Default.Shield
        InventoryItemCategory.TITLE -> Icons.Default.WorkspacePremium
        InventoryItemCategory.THEME -> Icons.Default.Badge
    }
    val isPurchasableWithCoins = !owned && effectivePriceCoins > 0
    val isLevelMet = userLevel >= item.minLevel

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (owned) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            width = if (equipped) 2.dp else 1.dp,
            color = when {
                equipped -> itemAccent
                !owned && !isLevelMet -> Color(0xFFDC2626).copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (owned) 1f else if (isPurchasableWithCoins && isLevelMet) 0.92f else 0.72f)
            .clip(RoundedCornerShape(16.dp))
            .clickable {
                if (owned && isSelf) {
                    onEquip()
                } else if (isPurchasableWithCoins && isSelf && isLevelMet && canAffordPurchase) {
                    onEquip()
                } else {
                    onToggleRevealCondition()
                }
            }
            .testTag("rpg_inventory_card_${item.id}")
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
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (owned || isPurchasableWithCoins) itemAccent.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = itemIcon,
                        contentDescription = item.nameRu,
                        tint = if (owned || isPurchasableWithCoins) itemAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (owned || isLevelMet) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        } else {
                            Color(0xFFDC2626).copy(alpha = 0.14f)
                        }
                    ) {
                        Text(
                            text = if (owned || isLevelMet) "Ур. ${item.minLevel}+" else "🔒 С ${item.minLevel} ур.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (owned || isLevelMet) MaterialTheme.colorScheme.primary else Color(0xFFDC2626),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    if (!owned) {
                        if (isPurchasableWithCoins) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFD97706).copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "💎 $effectivePriceCoins",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFD97706),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Заблокировано",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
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

                    if (isAdmin) {
                        Surface(
                            onClick = onAdminEditPrice,
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            modifier = Modifier.testTag("admin_edit_inv_price_${item.id}")
                        ) {
                            Text(
                                text = "✏️",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Полное название предмета без обрезки
            Text(
                text = item.nameRu,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Полное описание предмета и условия получения (всегда видно полностью без многоточия)
            Text(
                text = item.descriptionRu,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!owned && !isLevelMet) {
                Text(
                    text = "🔒 Доступно для получения с ${item.minLevel}-го уровня (сейчас: $userLevel ур.)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFDC2626)
                )
            }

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
            } else if (isPurchasableWithCoins && isSelf) {
                Button(
                    onClick = onEquip,
                    enabled = isLevelMet && canAffordPurchase,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .testTag("rpg_buy_item_${item.id}")
                ) {
                    Text(
                        text = if (isLevelMet) {
                            "Купить • 💎 $effectivePriceCoins"
                        } else {
                            "🔒 С ${item.minLevel} ур. • 💎 $effectivePriceCoins"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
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
                    val rewardLabel = if (quest.coinsReward > 0) {
                        "+${quest.xpReward} XP • +${quest.coinsReward} 💎"
                    } else {
                        "+${quest.xpReward} XP"
                    }
                    Text(
                        text = rewardLabel,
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
