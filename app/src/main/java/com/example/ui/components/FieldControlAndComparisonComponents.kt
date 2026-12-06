package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.data.model.SubtaskItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.model.CorporateEmployee
import com.example.data.model.EquipmentDefectEntry
import com.example.data.model.EquipmentDefectStatus
import com.example.data.model.PhotoReportItem
import com.example.data.model.PhotoReportStage
import com.example.data.model.TaskDocument
import com.example.data.model.TaskPriority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Интерактивный диалог сравнения фотографий «До / После» (шторка-слайдер 0..100% + режим 50/50 рядом)
 * для визуальной приёмки качества выполненных работ Рабочими, ИТР, Руководителем и Администратором.
 */
@Composable
fun BeforeAfterPhotoComparisonDialog(
    photos: List<PhotoReportItem>,
    taskTitle: String,
    initialBeforePhotoId: String? = null,
    initialAfterPhotoId: String? = null,
    canEditTags: Boolean = false,
    onUpdatePhotoStage: (photoId: String, stage: PhotoReportStage) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val defaultPair = remember(photos) { PhotoReportItem.resolveDefaultComparisonPair(photos) }

    var beforePhotoId by remember(photos, initialBeforePhotoId) {
        mutableStateOf(
            initialBeforePhotoId
                ?: defaultPair?.first?.id
                ?: photos.firstOrNull()?.id.orEmpty()
        )
    }
    var afterPhotoId by remember(photos, initialAfterPhotoId) {
        mutableStateOf(
            initialAfterPhotoId
                ?: defaultPair?.second?.id
                ?: photos.lastOrNull()?.id.orEmpty()
        )
    }

    val beforePhoto = remember(photos, beforePhotoId) {
        photos.firstOrNull { it.id == beforePhotoId } ?: photos.firstOrNull()
    }
    val afterPhoto = remember(photos, afterPhotoId) {
        photos.firstOrNull { it.id == afterPhotoId } ?: photos.lastOrNull()
    }

    var sliderPosition by remember { mutableFloatStateOf(0.5f) }
    var isSideBySideMode by remember { mutableStateOf(false) }

    var beforeBitmap by remember(beforePhoto?.id, beforePhoto?.uriString) { mutableStateOf<Bitmap?>(null) }
    var afterBitmap by remember(afterPhoto?.id, afterPhoto?.uriString) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(beforePhoto?.id, beforePhoto?.uriString, taskTitle) {
        val p = beforePhoto ?: return@LaunchedEffect
        beforeBitmap = withContext(Dispatchers.IO) {
            PhotoCaptureUtils.loadOriginalBitmapFromUriOrPath(
                uriOrPath = p.uriString,
                fallbackComment = p.comment,
                fallbackAuthor = p.authorName,
                fallbackTime = p.capturedAtText,
                fallbackGps = p.gpsCoords,
                fallbackTaskTitle = "$taskTitle (ДО)",
                context = context,
                photoId = p.id
            ).bitmap
        }
    }

    LaunchedEffect(afterPhoto?.id, afterPhoto?.uriString, taskTitle) {
        val p = afterPhoto ?: return@LaunchedEffect
        afterBitmap = withContext(Dispatchers.IO) {
            PhotoCaptureUtils.loadOriginalBitmapFromUriOrPath(
                uriOrPath = p.uriString,
                fallbackComment = p.comment,
                fallbackAuthor = p.authorName,
                fallbackTime = p.capturedAtText,
                fallbackGps = p.gpsCoords,
                fallbackTaskTitle = "$taskTitle (ПОСЛЕ)",
                context = context,
                photoId = p.id
            ).bitmap
        }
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
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .fillMaxHeight(0.86f)
                    .testTag("before_after_comparison_dialog"),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF0F172A),
                contentColor = Color.White
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                // Header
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
                        Icon(
                            imageVector = Icons.Default.Compare,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8)
                        )
                        Column {
                            Text(
                                text = "Сравнение «До / После»",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            if (taskTitle.isNotBlank()) {
                                Text(
                                    text = taskTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                val tmp = beforePhotoId
                                beforePhotoId = afterPhotoId
                                afterPhotoId = tmp
                            },
                            border = BorderStroke(1.dp, Color(0xFF475569)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("swap_before_after_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = "Поменять местами До и После",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Поменять",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE2E8F0)
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(42.dp)
                                .background(Color(0xFF1E293B), CircleShape)
                                .testTag("close_before_after_dialog_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Закрыть сравнение",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Mode switch chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !isSideBySideMode,
                        onClick = { isSideBySideMode = false },
                        label = { Text("Интерактивная шторка (${(sliderPosition * 100).roundToInt()}%)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF0284C7),
                            selectedLabelColor = Color.White,
                            containerColor = Color(0xFF1E293B),
                            labelColor = Color(0xFFCBD5E1)
                        ),
                        modifier = Modifier.testTag("comparison_mode_curtain_chip")
                    )
                    FilterChip(
                        selected = isSideBySideMode,
                        onClick = { isSideBySideMode = true },
                        label = { Text("Рядом 50 / 50") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF0284C7),
                            selectedLabelColor = Color.White,
                            containerColor = Color(0xFF1E293B),
                            labelColor = Color(0xFFCBD5E1)
                        ),
                        modifier = Modifier.testTag("comparison_mode_side_by_side_chip")
                    )
                }

                // Main comparison viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF020617))
                        .border(1.dp, Color(0xFF334155), RoundedCornerShape(16.dp))
                ) {
                    val bmpBefore = beforeBitmap
                    val bmpAfter = afterBitmap

                    if (bmpBefore != null && bmpAfter != null) {
                        if (!isSideBySideMode) {
                            var canvasWidthPx by remember { mutableFloatStateOf(1f) }
                            val beforeImg = remember(bmpBefore) { bmpBefore.asImageBitmap() }
                            val afterImg = remember(bmpAfter) { bmpAfter.asImageBitmap() }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onSizeChanged { sz ->
                                        canvasWidthPx = sz.width.toFloat().coerceAtLeast(1f)
                                    }
                                    .pointerInput(Unit) {
                                        detectHorizontalDragGestures { change, dragAmount ->
                                            change.consume()
                                            val deltaFraction = dragAmount / canvasWidthPx
                                            sliderPosition = (sliderPosition + deltaFraction).coerceIn(0.05f, 0.95f)
                                        }
                                    }
                                    .testTag("before_after_curtain_canvas")
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width.roundToInt().coerceAtLeast(1)
                                    val h = size.height.roundToInt().coerceAtLeast(1)
                                    val dstSize = IntSize(w, h)

                                    // Draw full AFTER photo as background
                                    drawImage(
                                        image = afterImg,
                                        srcOffset = IntOffset.Zero,
                                        srcSize = IntSize(afterImg.width, afterImg.height),
                                        dstOffset = IntOffset.Zero,
                                        dstSize = dstSize
                                    )

                                    // Draw clipped BEFORE photo on the left side up to sliderPosition
                                    val splitX = size.width * sliderPosition
                                    clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                                        drawImage(
                                            image = beforeImg,
                                            srcOffset = IntOffset.Zero,
                                            srcSize = IntSize(beforeImg.width, beforeImg.height),
                                            dstOffset = IntOffset.Zero,
                                            dstSize = dstSize
                                        )
                                    }

                                    // Vertical divider line & handle
                                    drawLine(
                                        color = Color(0xFF38BDF8),
                                        start = Offset(splitX, 0f),
                                        end = Offset(splitX, size.height),
                                        strokeWidth = 3.dp.toPx()
                                    )
                                    drawCircle(
                                        color = Color(0xFF0284C7),
                                        radius = 18.dp.toPx(),
                                        center = Offset(splitX, size.height / 2f)
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = 7.dp.toPx(),
                                        center = Offset(splitX, size.height / 2f)
                                    )
                                }

                                // Top left "ДО" badge
                                Surface(
                                    color = Color(0xFFD97706).copy(alpha = 0.92f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = "ДО РАБОТ",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }

                                // Top right "ПОСЛЕ" badge
                                Surface(
                                    color = Color(0xFF16A34A).copy(alpha = 0.92f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = "ПОСЛЕ РАБОТ",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        } else {
                            // 50 / 50 side-by-side mode
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.5.dp, Color(0xFFD97706), RoundedCornerShape(12.dp))
                                ) {
                                    Image(
                                        bitmap = bmpBefore.asImageBitmap(),
                                        contentDescription = "Фото ДО работ",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        color = Color(0xFFD97706).copy(alpha = 0.92f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            text = "ДО • ${beforePhoto?.capturedAtText.orEmpty()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.5.dp, Color(0xFF16A34A), RoundedCornerShape(12.dp))
                                ) {
                                    Image(
                                        bitmap = bmpAfter.asImageBitmap(),
                                        contentDescription = "Фото ПОСЛЕ работ",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        color = Color(0xFF16A34A).copy(alpha = 0.92f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            text = "ПОСЛЕ • ${afterPhoto?.capturedAtText.orEmpty()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Подготовка кадров «До / После»...",
                                color = Color(0xFF94A3B8),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                // Slider bar for curtain mode
                if (!isSideBySideMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "ДО",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFF59E0B)
                        )
                        Slider(
                            value = sliderPosition,
                            onValueChange = { sliderPosition = it.coerceIn(0.05f, 0.95f) },
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFF38BDF8),
                                activeTrackColor = Color(0xFFF59E0B),
                                inactiveTrackColor = Color(0xFF22C55E)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("before_after_curtain_slider")
                        )
                        Text(
                            text = "ПОСЛЕ",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF22C55E)
                        )
                    }
                }

                // Selector of which photo is ДО and which is ПОСЛЕ
                Surface(
                    color = Color(0xFF1E293B),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Кадр «ДО»: ${beforePhoto?.cleanCommentWithoutStagePrefix?.ifBlank { "Фото #${photos.indexOf(beforePhoto) + 1}" }.orEmpty()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFBBF24),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (canEditTags && beforePhoto != null && beforePhoto.detectedStage != PhotoReportStage.BEFORE) {
                                Text(
                                    text = "Закрепить [ДО]",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF38BDF8),
                                    modifier = Modifier
                                        .clickable { onUpdatePhotoStage(beforePhoto.id, PhotoReportStage.BEFORE) }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            photos.forEachIndexed { idx, item ->
                                val selected = item.id == beforePhoto?.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { beforePhotoId = item.id },
                                    label = {
                                        Text(
                                            text = "ДО #${idx + 1} (${item.detectedStage.shortBadgeRu})",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFFD97706),
                                        selectedLabelColor = Color.White,
                                        containerColor = Color(0xFF0F172A),
                                        labelColor = Color(0xFFCBD5E1)
                                    )
                                )
                            }
                        }

                        HorizontalDivider(color = Color(0xFF334155))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Кадр «ПОСЛЕ»: ${afterPhoto?.cleanCommentWithoutStagePrefix?.ifBlank { "Фото #${photos.indexOf(afterPhoto) + 1}" }.orEmpty()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF4ADE80),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (canEditTags && afterPhoto != null && afterPhoto.detectedStage != PhotoReportStage.AFTER) {
                                Text(
                                    text = "Закрепить [ПОСЛЕ]",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF38BDF8),
                                    modifier = Modifier
                                        .clickable { onUpdatePhotoStage(afterPhoto.id, PhotoReportStage.AFTER) }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            photos.forEachIndexed { idx, item ->
                                val selected = item.id == afterPhoto?.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { afterPhotoId = item.id },
                                    label = {
                                        Text(
                                            text = "ПОСЛЕ #${idx + 1} (${item.detectedStage.shortBadgeRu})",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF16A34A),
                                        selectedLabelColor = Color.White,
                                        containerColor = Color(0xFF0F172A),
                                        labelColor = Color(0xFFCBD5E1)
                                    )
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
 * Полоса миниатюр фотографий дефекта или задания с кнопкой полноэкранного просмотра (зум, панорамирование, сохранение).
 */
@Composable
fun DefectPhotoThumbnailsRow(
    photos: List<PhotoReportItem>,
    titleForViewer: String,
    authorForViewer: String,
    onOpenPhotoPreview: (PhotoReportItem) -> Unit,
    onRemovePhoto: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    if (photos.isEmpty()) return

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📸 Фотофиксация дефекта (${photos.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedButton(
                    onClick = { onOpenPhotoPreview(photos.first()) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    border = BorderStroke(1.dp, Color(0xFF0284C7)),
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .testTag("view_defect_photos_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "Просмотреть фото",
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Просмотреть фото",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0284C7)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                photos.forEachIndexed { index, item ->
                    var thumbBitmap by remember(item.id, item.uriString) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(item.id, item.uriString) {
                        thumbBitmap = withContext(Dispatchers.IO) {
                            PhotoCaptureUtils.loadBitmapFromUriOrPath(
                                uriOrPath = item.uriString,
                                fallbackComment = item.comment,
                                fallbackAuthor = item.authorName.ifBlank { authorForViewer },
                                fallbackTime = item.capturedAtText,
                                fallbackGps = item.gpsCoords,
                                fallbackTaskTitle = titleForViewer,
                                context = context,
                                photoId = item.id
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(width = 106.dp, height = 82.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0F172A))
                            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .clickable { onOpenPhotoPreview(item) }
                            .testTag("defect_photo_thumb_$index")
                    ) {
                        val bmp = thumbBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Фото дефекта #${index + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Фото #${index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }

                        Surface(
                            color = Color(0xCC0F172A),
                            shape = RoundedCornerShape(bottomEnd = 8.dp),
                            modifier = Modifier.align(Alignment.TopStart)
                        ) {
                            Text(
                                text = "#${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        if (onRemovePhoto != null) {
                            IconButton(
                                onClick = { onRemovePhoto(item.id) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(24.dp)
                                    .background(Color(0xCC991B1B), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Удалить фото",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Диалог быстрой фиксации дефекта и требуемого ЗИП с фотофиксацией (камера/галерея),
 * полноэкранным просмотром фото и отправкой задания на «Доску заданий участка» по умолчанию.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickReportDefectDialog(
    currentUser: CorporateEmployee,
    sourceTask: TaskDocument? = null,
    availableSites: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSaveDefect: (
        equipmentNode: String,
        serviceTag: String,
        title: String,
        description: String,
        requiredZip: String,
        priority: TaskPriority,
        sendToBoardImmediately: Boolean,
        photoItems: List<String>,
        checklistItems: List<String>
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val serviceOptions = remember(availableSites, currentUser.siteName) {
        val cleaned = availableSites
            .map { it.trim() }
            .filter { it.isNotBlank() && it !in com.example.data.local.LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
            .distinct()
        cleaned.ifEmpty {
            val fallbackSite = currentUser.siteName.trim()
                .takeIf { it.isNotBlank() && it !in com.example.data.local.LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
                ?: "УЭСАиТМ"
            listOf(fallbackSite)
        }
    }

    var equipmentNode by remember(sourceTask) {
        mutableStateOf(
            sourceTask?.geoLocation?.takeIf { it.isNotBlank() && it !in com.example.data.local.LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
                ?: sourceTask?.visibleTags?.firstOrNull { it.isNotBlank() && it !in com.example.data.local.LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
                ?: ""
        )
    }
    var selectedService by remember(currentUser, serviceOptions) {
        val defaultSrv = serviceOptions.firstOrNull {
            currentUser.siteName.equals(it, ignoreCase = true) ||
                currentUser.groupName.equals(it, ignoreCase = true)
        } ?: serviceOptions.firstOrNull() ?: "УЭСАиТМ"
        mutableStateOf(defaultSrv)
    }
    var defectTitle by remember(sourceTask) {
        mutableStateOf(
            if (sourceTask != null) "Замечание при обходе: ${sourceTask.title.take(45)}" else ""
        )
    }
    var defectDescription by remember { mutableStateOf("") }
    var requiredZip by remember { mutableStateOf("") }
    var selectedPriority by remember { mutableStateOf(TaskPriority.HIGH) }

    // Опциональный чек-лист работ по устранению дефекта (создаётся только если пользователь добавил пункты)
    var draftChecklistItems by remember { mutableStateOf<List<SubtaskItem>>(emptyList()) }
    var draftChecklistTitle by remember { mutableStateOf("") }
    var draftChecklistVolume by remember { mutableStateOf("1") }
    var draftChecklistUnit by remember { mutableStateOf("шт") }

    val buildEncodedChecklist: () -> List<String> = {
        val allItems = buildList {
            addAll(draftChecklistItems)
            if (draftChecklistTitle.isNotBlank()) {
                val vol = (draftChecklistVolume.replace(",", ".").toDoubleOrNull() ?: 1.0).coerceAtLeast(0.1)
                add(
                    SubtaskItem(
                        id = "def_sub_${System.currentTimeMillis()}_${size + 1}",
                        title = draftChecklistTitle.trim(),
                        isDone = false,
                        targetVolume = vol,
                        completedVolume = 0.0,
                        unit = draftChecklistUnit.trim().ifBlank { "шт" }
                    )
                )
            }
        }
        allItems.map { it.encode() }
    }

    var capturedPhotos by remember { mutableStateOf<List<PhotoReportItem>>(emptyList()) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var photoStatusMessage by remember { mutableStateOf<String?>(null) }
    var pendingCameraTempFile by remember { mutableStateOf<File?>(null) }
    var selectedPhotoForPreview by remember { mutableStateOf<PhotoReportItem?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedFile = pendingCameraTempFile
        pendingCameraTempFile = null
        if (success && capturedFile != null && capturedFile.exists() && capturedFile.length() > 0L) {
            isProcessingPhoto = true
            photoStatusMessage = null
            val nodeTitle = equipmentNode.trim().ifBlank { "Дефект оборудования" }
            val commentText = "[ДО] Фотофиксация дефекта: ${defectTitle.trim().ifBlank { nodeTitle }}"
            val gpsLabel = currentUser.siteName.ifBlank { selectedService }
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    PhotoCaptureUtils.saveCameraFileWithStamp(
                        context = context,
                        capturedFile = capturedFile,
                        taskTitle = "Дефект: $nodeTitle",
                        authorName = currentUser.shortName.ifBlank { currentUser.fullName },
                        gpsCoords = gpsLabel,
                        comment = commentText
                    )
                }
                isProcessingPhoto = false
                if (savedPath != null) {
                    val newItem = PhotoReportItem(
                        id = "def_ph_${System.currentTimeMillis()}_${capturedPhotos.size + 1}",
                        uriString = savedPath,
                        authorId = currentUser.id,
                        authorName = currentUser.shortName.ifBlank { currentUser.fullName },
                        capturedAtText = PhotoCaptureUtils.nowStampText(),
                        gpsCoords = gpsLabel,
                        comment = commentText
                    )
                    capturedPhotos = capturedPhotos + newItem
                } else {
                    photoStatusMessage = "Не удалось обработать снимок с камеры"
                }
            }
        } else {
            runCatching { capturedFile?.delete() }
        }
    }

    val openNativeCamera: () -> Unit = {
        runCatching {
            val tempFile = PhotoCaptureUtils.createTempCameraCaptureFile(context)
            val uri = PhotoCaptureUtils.getFileProviderUri(context, tempFile)
            pendingCameraTempFile = tempFile
            photoStatusMessage = null
            cameraLauncher.launch(uri)
        }.onFailure {
            pendingCameraTempFile = null
            photoStatusMessage = "Не удалось запустить камеру устройства"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            openNativeCamera()
        } else {
            photoStatusMessage = "Разрешите доступ к камере или выберите фото дефекта из галереи"
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        if (uris.isNotEmpty()) {
            isProcessingPhoto = true
            photoStatusMessage = null
            val nodeTitle = equipmentNode.trim().ifBlank { "Дефект оборудования" }
            val gpsLabel = currentUser.siteName.ifBlank { selectedService }
            val authorLabel = currentUser.shortName.ifBlank { currentUser.fullName }
            val baseTitle = defectTitle.trim().ifBlank { nodeTitle }
            scope.launch {
                val addedItems = withContext(Dispatchers.IO) {
                    uris.mapIndexedNotNull { idx, uri ->
                        val commentText = "[ДО] Фотофиксация дефекта #${capturedPhotos.size + idx + 1}: $baseTitle"
                        val savedPath = PhotoCaptureUtils.savePickedUriWithStamp(
                            context = context,
                            contentUri = uri,
                            taskTitle = "Дефект: $nodeTitle",
                            authorName = authorLabel,
                            gpsCoords = gpsLabel,
                            comment = commentText
                        )
                        savedPath?.let {
                            PhotoReportItem(
                                id = "def_ph_${System.currentTimeMillis()}_${capturedPhotos.size + idx + 1}",
                                uriString = it,
                                authorId = currentUser.id,
                                authorName = authorLabel,
                                capturedAtText = PhotoCaptureUtils.nowStampText(),
                                gpsCoords = gpsLabel,
                                comment = commentText
                            )
                        }
                    }
                }
                isProcessingPhoto = false
                if (addedItems.isNotEmpty()) {
                    capturedPhotos = capturedPhotos + addedItems
                } else {
                    photoStatusMessage = "Не удалось загрузить выбранное изображение"
                }
            }
        }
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
                    .widthIn(max = 560.dp)
                    .fillMaxHeight(0.86f)
                    .testTag("quick_report_defect_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Фиксированная шапка диалога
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
                            Icon(
                                imageVector = Icons.Default.Build,
                                contentDescription = null,
                                tint = Color(0xFFD97706)
                            )
                            Column {
                                Text(
                                    text = "Зафиксировать дефект и ЗИП",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Фотофиксация и отправка на Доску заданий участка",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Закрыть")
                        }
                    }

                    // Прокручиваемая область с полями ввода, фотофиксацией и чек-листом
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = equipmentNode,
                            onValueChange = { equipmentNode = it },
                            label = { Text("Узел / агрегат / шкаф / датчик") },
                            placeholder = { Text("Введите наименование узла или агрегата") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("defect_node_input")
                        )

                        if (serviceOptions.size > 1) {
                            Text(
                                text = "Участок / служба эксплуатации:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                serviceOptions.forEach { srv ->
                                    FilterChip(
                                        selected = selectedService == srv,
                                        onClick = { selectedService = srv },
                                        label = { Text(srv) }
                                    )
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Участок эксплуатации:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = selectedService,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = defectTitle,
                            onValueChange = { defectTitle = it },
                            label = { Text("Суть дефекта / неисправности") },
                            placeholder = { Text("Краткое описание выявленной неисправности") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("defect_title_input")
                        )

                        // Блок фотофиксации дефекта (Камера + Галерея + Просмотр фото)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Фотофиксация дефекта:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            focusManager.clearFocus()
                                            val hasCamPerm = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.CAMERA
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (hasCamPerm) {
                                                openNativeCamera()
                                            } else {
                                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                        },
                                        enabled = !isProcessingPhoto,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 42.dp)
                                            .testTag("defect_capture_camera_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = "Сделать фото дефекта",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isProcessingPhoto) "Обработка..." else "Сделать фото",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            focusManager.clearFocus()
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        enabled = !isProcessingPhoto,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 42.dp)
                                            .testTag("defect_pick_gallery_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PhotoLibrary,
                                            contentDescription = "Выбрать фото из галереи",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Из галереи",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                photoStatusMessage?.let { msg ->
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                if (capturedPhotos.isNotEmpty()) {
                                    DefectPhotoThumbnailsRow(
                                        photos = capturedPhotos,
                                        titleForViewer = defectTitle.ifBlank { equipmentNode.ifBlank { "Фото дефекта" } },
                                        authorForViewer = currentUser.fullName,
                                        onOpenPhotoPreview = { photo -> selectedPhotoForPreview = photo },
                                        onRemovePhoto = { removeId ->
                                            capturedPhotos = capturedPhotos.filterNot { it.id == removeId }
                                        }
                                    )
                                }
                            }
                        }

                        // Блок создания чек-листа работ (опционально)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Чек-лист работ по устранению (опционально):",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (draftChecklistItems.isNotEmpty()) {
                                        Text(
                                            text = "Пунктов: ${draftChecklistItems.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = draftChecklistTitle,
                                        onValueChange = { draftChecklistTitle = it },
                                        label = { Text("Пункт чек-листа") },
                                        placeholder = { Text("Например: Заменить уплотнение") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("defect_checklist_item_input")
                                    )
                                    OutlinedTextField(
                                        value = draftChecklistVolume,
                                        onValueChange = { draftChecklistVolume = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                        label = { Text("Кол-во") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .width(74.dp)
                                            .testTag("defect_checklist_volume_input")
                                    )
                                    FilledIconButton(
                                        onClick = {
                                            if (draftChecklistTitle.isNotBlank()) {
                                                val vol = (draftChecklistVolume.replace(",", ".").toDoubleOrNull() ?: 1.0).coerceAtLeast(0.1)
                                                val item = SubtaskItem(
                                                    id = "def_sub_${System.currentTimeMillis()}_${draftChecklistItems.size + 1}",
                                                    title = draftChecklistTitle.trim(),
                                                    isDone = false,
                                                    targetVolume = vol,
                                                    completedVolume = 0.0,
                                                    unit = draftChecklistUnit.trim().ifBlank { "шт" }
                                                )
                                                draftChecklistItems = draftChecklistItems + item
                                                draftChecklistTitle = ""
                                                draftChecklistVolume = "1"
                                            }
                                        },
                                        enabled = draftChecklistTitle.isNotBlank(),
                                        modifier = Modifier
                                            .size(44.dp)
                                            .testTag("add_defect_checklist_item_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Добавить пункт чек-листа"
                                        )
                                    }
                                }

                                if (draftChecklistItems.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        draftChecklistItems.forEachIndexed { idx, item ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "${idx + 1}. ${item.title} (${SubtaskItem.formatVolumeNumber(item.effectiveTargetVolume)} ${item.effectiveUnit})",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Medium,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            draftChecklistItems = draftChecklistItems.filterNot { it.id == item.id }
                                                        },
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
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = requiredZip,
                            onValueChange = { requiredZip = it },
                            label = { Text("Требуемый ЗИП и расходные материалы") },
                            placeholder = { Text("Перечень деталей и материалов для устранения") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("defect_zip_input")
                        )

                        OutlinedTextField(
                            value = defectDescription,
                            onValueChange = { defectDescription = it },
                            label = { Text("Подробности осмотра и рекомендации") },
                            minLines = 2,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("defect_description_input")
                        )

                        Text(
                            text = "Приоритет устранения:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TaskPriority.entries.forEach { prio ->
                                FilterChip(
                                    selected = selectedPriority == prio,
                                    onClick = { selectedPriority = prio },
                                    label = { Text(prio.titleRu, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Закреплённая панель кнопок (всегда внутри карточки и выше системной панели телефона)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                if (defectTitle.isNotBlank() && equipmentNode.isNotBlank()) {
                                    onSaveDefect(
                                        equipmentNode.trim(),
                                        selectedService,
                                        defectTitle.trim(),
                                        defectDescription.trim(),
                                        requiredZip.trim(),
                                        selectedPriority,
                                        true,
                                        capturedPhotos.map { it.encode() },
                                        buildEncodedChecklist()
                                    )
                                }
                            },
                            enabled = defectTitle.isNotBlank() && equipmentNode.isNotBlank() && !isProcessingPhoto,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                                .testTag("save_defect_and_plan_tomorrow_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Assignment,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Отправить на Доску заданий ($selectedService)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                focusManager.clearFocus()
                                if (defectTitle.isNotBlank() && equipmentNode.isNotBlank()) {
                                    onSaveDefect(
                                        equipmentNode.trim(),
                                        selectedService,
                                        defectTitle.trim(),
                                        defectDescription.trim(),
                                        requiredZip.trim(),
                                        selectedPriority,
                                        false,
                                        capturedPhotos.map { it.encode() },
                                        buildEncodedChecklist()
                                    )
                                }
                            },
                            enabled = defectTitle.isNotBlank() && equipmentNode.isNotBlank() && !isProcessingPhoto,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                                .testTag("save_defect_to_journal_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Только записать в Журнал дефектов",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    selectedPhotoForPreview?.let { previewItem ->
        FullScreenPhotoDialog(
            photo = previewItem,
            allPhotos = capturedPhotos,
            task = null,
            taskTitle = defectTitle.ifBlank { "Дефект: $equipmentNode" },
            preparedByName = currentUser.fullName,
            canDelete = true,
            onDismiss = { selectedPhotoForPreview = null },
            onDelete = { deleteId ->
                val remaining = capturedPhotos.filterNot { it.id == deleteId }
                capturedPhotos = remaining
                selectedPhotoForPreview = remaining.firstOrNull()
            }
        )
    }
}

/**
 * Полный диалог «Журнал дефектов и ЗИП по оборудованию» с просмотром прикреплённых фотографий,
 * отправкой дефекта на «Доску заданий участка» и функцией Администратора для назначения в план работ.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EquipmentDefectJournalDialog(
    defects: List<EquipmentDefectEntry>,
    currentUser: CorporateEmployee,
    employees: List<CorporateEmployee>,
    availableSites: List<String> = emptyList(),
    onCreateDefectClick: () -> Unit,
    onSendDefectToTaskBoard: (defect: EquipmentDefectEntry) -> Unit = {},
    onConvertDefectToTomorrowTask: (defect: EquipmentDefectEntry, assignee: CorporateEmployee) -> Unit,
    onMarkDefectResolved: (defectId: String) -> Unit,
    onDeleteDefect: (defectId: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedStatusFilter by remember { mutableStateOf<EquipmentDefectStatus?>(null) }
    var selectedServiceFilter by remember { mutableStateOf("ВСЕ") }
    var selectedAssigneeIndex by remember(employees) {
        val defaultIdx = employees.indexOfFirst { it.id == currentUser.id }.coerceAtLeast(0)
        mutableIntStateOf(defaultIdx)
    }
    var previewPhotoState by remember {
        mutableStateOf<Pair<PhotoReportItem, List<PhotoReportItem>>?>(null)
    }
    var previewDefectTitle by remember { mutableStateOf("") }

    val configuredServices = remember(availableSites, defects) {
        (availableSites + defects.map { it.serviceTag })
            .map { it.trim() }
            .filter { it.isNotBlank() && it !in com.example.data.local.LocalWorkspaceStore.AUTO_DEFAULT_SUBDIVISIONS }
            .distinct()
    }

    val targetAssignee = employees.getOrElse(selectedAssigneeIndex) { currentUser }

    val filteredDefects = remember(defects, selectedStatusFilter, selectedServiceFilter) {
        defects.filter { entry ->
            val statusOk = selectedStatusFilter == null || entry.status == selectedStatusFilter
            val serviceOk = selectedServiceFilter == "ВСЕ" || entry.serviceTag.equals(selectedServiceFilter, ignoreCase = true)
            statusOk && serviceOk
        }.sortedByDescending { it.createdAtMillis }
    }

    val openCount = remember(defects) { defects.count { it.status == EquipmentDefectStatus.OPEN } }
    val onBoardCount = remember(defects) { defects.count { it.status == EquipmentDefectStatus.ON_BOARD } }
    val inPlanCount = remember(defects) { defects.count { it.status == EquipmentDefectStatus.IN_PLAN } }
    val resolvedCount = remember(defects) { defects.count { it.status == EquipmentDefectStatus.RESOLVED } }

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
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .fillMaxHeight(0.86f)
                    .testTag("equipment_defect_journal_dialog"),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Header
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
                                color = Color(0xFFFFF7ED),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFFFDBA74))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Build,
                                    contentDescription = null,
                                    tint = Color(0xFFEA580C),
                                    modifier = Modifier
                                        .padding(7.dp)
                                        .size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Журнал дефектов и ЗИП",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Открыто: $openCount • На доске: $onBoardCount • В плане: $inPlanCount • Устранено: $resolvedCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("close_defect_journal_button")
                        ) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Закрыть")
                        }
                    }

                    // Top action button: add new defect
                    Button(
                        onClick = onCreateDefectClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .testTag("add_new_defect_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Зафиксировать новый дефект (с фото)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Target assignee selector for Admin/Head direct scheduling into work plan (compact single row)
                    if (currentUser.role.isAdminOrHead && employees.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "В план:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            employees.forEachIndexed { idx, emp ->
                                FilterChip(
                                    selected = idx == selectedAssigneeIndex,
                                    onClick = { selectedAssigneeIndex = idx },
                                    label = {
                                        Text(
                                            text = "${emp.shortName} (${emp.role.titleRu})",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Status & Service filter chips (only actual configured sections if > 1)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedStatusFilter == null,
                            onClick = { selectedStatusFilter = null },
                            label = { Text("Все (${defects.size})") }
                        )
                        EquipmentDefectStatus.entries.forEach { st ->
                            FilterChip(
                                selected = selectedStatusFilter == st,
                                onClick = { selectedStatusFilter = st },
                                label = { Text(st.titleRu) }
                            )
                        }
                        if (currentUser.role.isAdminOrHead && configuredServices.size > 1) {
                            (listOf("ВСЕ") + configuredServices).forEach { srv ->
                                FilterChip(
                                    selected = selectedServiceFilter == srv,
                                    onClick = { selectedServiceFilter = srv },
                                    label = { Text(if (srv == "ВСЕ") "Все участки" else srv) }
                                )
                            }
                        }
                    }

                    if (filteredDefects.isEmpty()) {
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
                                    imageVector = Icons.Default.Build,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "В журнале нет зафиксированных дефектов",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Нажмите кнопку «Зафиксировать новый дефект» выше, чтобы добавить замечание по оборудованию и отправить его на Доску заданий участка.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        // Defect cards list
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                        items(filteredDefects, key = { it.id }) { defect ->
                            val statusColor = when (defect.status) {
                                EquipmentDefectStatus.OPEN -> Color(0xFFDC2626)
                                EquipmentDefectStatus.ON_BOARD -> Color(0xFFD97706)
                                EquipmentDefectStatus.IN_PLAN -> Color(0xFF0284C7)
                                EquipmentDefectStatus.RESOLVED -> Color(0xFF16A34A)
                            }
                            val defectPhotos = remember(defect.photoItems, defect.photoUri) {
                                defect.decodedPhotos()
                            }
                            val defectChecklist = remember(defect.checklistItems) {
                                defect.decodedChecklist()
                            }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("defect_card_${defect.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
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
                                                color = statusColor.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = defect.status.titleRu,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = statusColor,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            Surface(
                                                color = Color(0xFF1E293B),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = defect.serviceTag,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "Приоритет: ${defect.priorityEnum.titleRu}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }

                                        if (currentUser.role.isAdminOrHead) {
                                            IconButton(
                                                onClick = { onDeleteDefect(defect.id) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Удалить запись дефекта",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Equipment node badge
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = Color(0xFFD97706),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = defect.equipmentNode,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFB45309)
                                        )
                                    }

                                    Text(
                                        text = defect.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold
                                    )

                                    if (defect.description.isNotBlank()) {
                                        Text(
                                            text = defect.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (defectChecklist.isNotEmpty()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "Чек-лист работ (${defectChecklist.size}):",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                defectChecklist.forEachIndexed { idx, item ->
                                                    Text(
                                                        text = "${idx + 1}. ${item.title} (${SubtaskItem.formatVolumeNumber(item.effectiveTargetVolume)} ${item.effectiveUnit})",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (defectPhotos.isNotEmpty()) {
                                        DefectPhotoThumbnailsRow(
                                            photos = defectPhotos,
                                            titleForViewer = "Дефект [${defect.equipmentNode}]: ${defect.title}",
                                            authorForViewer = defect.reportedByName.ifBlank { currentUser.fullName },
                                            onOpenPhotoPreview = { item ->
                                                previewDefectTitle = "Дефект [${defect.equipmentNode}]: ${defect.title}"
                                                previewPhotoState = item to defectPhotos
                                            }
                                        )
                                    }

                                    if (defect.requiredZip.isNotBlank()) {
                                        Surface(
                                            color = Color(0xFFF0F9FF),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, Color(0xFFBAE6FD)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text(
                                                    text = "🧰 Требуемый ЗИП и материалы:",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFF0369A1)
                                                )
                                                Text(
                                                    text = defect.requiredZip,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color(0xFF0C4A6E),
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = "Зафиксировал: ${defect.reportedByName.ifBlank { "Сотрудник участка" }}" +
                                            if (defect.sourceTaskTitle.isNotBlank()) " • при выполнении «${defect.sourceTaskTitle}»" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    // Action buttons: Send to Task Board (default), Admin direct to Plan, and Admin Mark Resolved
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (defect.status == EquipmentDefectStatus.OPEN) {
                                                Button(
                                                    onClick = { onSendDefectToTaskBoard(defect) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                                                    modifier = Modifier
                                                        .weight(1.3f)
                                                        .heightIn(min = 44.dp)
                                                        .testTag("send_defect_to_board_${defect.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Assignment,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "На Доску заданий (${defect.serviceTag})",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }

                                            if (currentUser.role.isAdminOrHead && defect.status != EquipmentDefectStatus.RESOLVED) {
                                                OutlinedButton(
                                                    onClick = { onMarkDefectResolved(defect.id) },
                                                    border = BorderStroke(1.dp, Color(0xFF16A34A)),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 44.dp)
                                                        .testTag("resolve_defect_button_${defect.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = null,
                                                        tint = Color(0xFF16A34A),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "Устранено",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = Color(0xFF15803D),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }

                                        if (currentUser.role.isAdminOrHead &&
                                            (defect.status == EquipmentDefectStatus.OPEN || defect.status == EquipmentDefectStatus.ON_BOARD)
                                        ) {
                                            OutlinedButton(
                                                onClick = { onConvertDefectToTomorrowTask(defect, targetAssignee) },
                                                border = BorderStroke(1.dp, Color(0xFF0284C7)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 42.dp)
                                                    .testTag("convert_defect_to_tomorrow_task_${defect.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Event,
                                                    contentDescription = null,
                                                    tint = Color(0xFF0284C7),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Определить в план работ (${targetAssignee.shortName})",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF0284C7),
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
            }
        }
    }

    previewPhotoState?.let { (activeItem, allItems) ->
        FullScreenPhotoDialog(
            photo = activeItem,
            allPhotos = allItems,
            task = null,
            taskTitle = previewDefectTitle,
            preparedByName = currentUser.fullName,
            canDelete = false,
            onDismiss = { previewPhotoState = null },
            onDelete = {}
        )
    }
}
