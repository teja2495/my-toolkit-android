package com.tk.myapp.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.tk.myapp.feature.imagepdf.ImagePdfViewModel
import com.tk.myapp.feature.imagepdf.PdfPage
import com.tk.myapp.feature.imagepdf.PdfSaveState
import com.tk.myapp.ui.components.common.Segment
import com.tk.myapp.ui.components.common.SegmentRow
import com.tk.myapp.ui.components.common.SegmentedSection
import com.tk.myapp.ui.components.common.ShapeIcon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun ImageShareFlow(
    viewModel: ImagePdfViewModel,
    connectedMac: String?,
    onSendToMac: () -> Unit,
    onOpenPdf: (Uri) -> Unit,
    onFinish: () -> Unit
) {
    AnimatedContent(
        targetState = viewModel.showArrange,
        transitionSpec = {
            (fadeIn() + slideInVertically { it / 12 }) togetherWith fadeOut()
        },
        label = "imageShareStage"
    ) { arranging ->
        if (arranging) {
            ArrangePdfScreen(
                viewModel = viewModel,
                onBack = { viewModel.showArrange = false },
                onOpenPdf = onOpenPdf,
                onFinish = onFinish
            )
        } else {
            ImageShareChoiceSheet(
                viewModel = viewModel,
                connectedMac = connectedMac,
                onSendToMac = onSendToMac,
                onCreatePdf = { viewModel.showArrange = true },
                onDismiss = onFinish
            )
        }
    }
}

// region Choice sheet

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImageShareChoiceSheet(
    viewModel: ImagePdfViewModel,
    connectedMac: String?,
    onSendToMac: () -> Unit,
    onCreatePdf: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val count = viewModel.pages.size

    fun hideThen(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { action() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ImageStackPreview(viewModel)
            Spacer(Modifier.height(20.dp))
            Text(
                text = if (count == 1) "Share image" else "Share $count images",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.height(24.dp))
            SegmentedSection(
                items = listOf(
                    { shape ->
                        Segment(
                            shape = shape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { hideThen(onSendToMac) }
                        ) {
                            SegmentRow(
                                headline = "Send to Mac",
                                supporting = connectedMac?.let { "Connected to $it" }
                                    ?: "Your Mac isn't connected right now",
                                leading = {
                                    ShapeIcon(
                                        icon = Icons.Rounded.LaptopMac,
                                        polygon = MaterialShapes.Cookie9Sided,
                                        container = MaterialTheme.colorScheme.primaryContainer,
                                        content = MaterialTheme.colorScheme.onPrimaryContainer,
                                        size = 48.dp
                                    )
                                },
                                trailing = { ChevronIcon() }
                            )
                        }
                    },
                    { shape ->
                        Segment(
                            shape = shape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { hideThen(onCreatePdf) }
                        ) {
                            SegmentRow(
                                headline = "Create PDF",
                                leading = {
                                    ShapeIcon(
                                        icon = Icons.Rounded.PictureAsPdf,
                                        polygon = MaterialShapes.Clover4Leaf,
                                        container = MaterialTheme.colorScheme.tertiaryContainer,
                                        content = MaterialTheme.colorScheme.onTertiaryContainer,
                                        size = 48.dp
                                    )
                                },
                                trailing = { ChevronIcon() }
                            )
                        }
                    }
                )
            )
        }
    }
}

@Composable
private fun ChevronIcon() {
    Icon(
        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Up to three thumbnails fanned out like a hand of cards, with a "+N" chip for the rest. */
@Composable
private fun ImageStackPreview(viewModel: ImagePdfViewModel) {
    val shown = viewModel.pages.take(3)
    val extra = viewModel.pages.size - shown.size
    val angles = when (shown.size) {
        1 -> listOf(0f)
        2 -> listOf(-7f, 7f)
        else -> listOf(-10f, 0f, 10f)
    }
    val shifts = when (shown.size) {
        1 -> listOf(0)
        2 -> listOf(-22, 22)
        else -> listOf(-40, 0, 40)
    }
    Box(
        modifier = Modifier
            .padding(top = 8.dp)
            .height(132.dp)
            .width(220.dp),
        contentAlignment = Alignment.Center
    ) {
        shown.forEachIndexed { index, page ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shadowElevation = 6.dp,
                border = BorderStroke(3.dp, MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .offset(x = shifts[index].dp, y = if (angles[index] == 0f) (-4).dp else 4.dp)
                    .rotate(angles[index])
                    .size(width = 92.dp, height = 116.dp)
            ) {
                PageThumbnail(viewModel.thumbnails[page.id], ContentScale.Crop)
            }
        }
        if (extra > 0) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 8.dp)
            ) {
                Text(
                    "+$extra",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun PageThumbnail(bitmap: Bitmap?, contentScale: ContentScale, modifier: Modifier = Modifier) {
    if (bitmap != null) {
        val image = remember(bitmap) { bitmap.asImageBitmap() }
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = contentScale,
            modifier = modifier.fillMaxSize()
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

// endregion

// region Arrange + save

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArrangePdfScreen(
    viewModel: ImagePdfViewModel,
    onBack: () -> Unit,
    onOpenPdf: (Uri) -> Unit,
    onFinish: () -> Unit
) {
    val saveState = viewModel.saveState
    val saving = saveState is PdfSaveState.Saving
    val count = viewModel.pages.size
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val edgePx = with(LocalDensity.current) { 72.dp.toPx() }
    val reorder = remember(gridState) {
        GridReorderState(
            gridState = gridState,
            scope = scope,
            edgePx = edgePx,
            indexOfKey = { key -> viewModel.pages.indexOfFirst { it.id == key } },
            onMove = { from, to ->
                viewModel.move(from, to)
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        )
    }

    BackHandler(enabled = !saving, onBack = onBack)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Create PDF", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            if (count == 1) "1 page" else "$count pages",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !saving) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (viewModel.isReordered && !saving) {
                        TextButton(onClick = viewModel::resetOrder) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset order")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            SaveBar(
                fileName = viewModel.fileName,
                onFileNameChange = { viewModel.fileName = it },
                saveState = saveState,
                onSave = viewModel::save
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 150.dp),
                state = gridState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(viewModel.pages, key = { _, page -> page.id }) { index, page ->
                    val dragging = reorder.draggingKey == page.id
                    val scale by animateFloatAsState(if (dragging) 1.06f else 1f, label = "pageScale")
                    val itemModifier = if (dragging) {
                        Modifier
                            .zIndex(1f)
                            .graphicsLayer {
                                translationX = reorder.offset.x
                                translationY = reorder.offset.y
                                scaleX = scale
                                scaleY = scale
                            }
                    } else {
                        Modifier.animateItem()
                    }
                    PageCard(
                        page = page,
                        pageNumber = index + 1,
                        thumbnail = viewModel.thumbnails[page.id],
                        dragging = dragging,
                        canRemove = count > 1 && !saving,
                        onRemove = { viewModel.remove(page) },
                        modifier = itemModifier.pointerInput(page.id, saving, count) {
                            if (saving || count < 2) return@pointerInput
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    reorder.start(page.id)
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    reorder.drag(amount)
                                },
                                onDragEnd = reorder::end,
                                onDragCancel = reorder::end
                            )
                        }
                    )
                }
            }
        }
    }

    when (saveState) {
        is PdfSaveState.Saved -> AlertDialog(
            onDismissRequest = onFinish,
            icon = {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = { Text("PDF saved") },
            text = {
                Text(
                    "${saveState.filename} is in your Downloads folder.",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = { Button(onClick = { onOpenPdf(saveState.uri) }) { Text("Open") } },
            dismissButton = { TextButton(onClick = onFinish) { Text("Done") } }
        )
        is PdfSaveState.Failed -> AlertDialog(
            onDismissRequest = viewModel::dismissError,
            title = { Text("Couldn't save the PDF") },
            text = { Text(saveState.message) },
            confirmButton = { TextButton(onClick = viewModel::dismissError) { Text("OK") } }
        )
        else -> Unit
    }
}

@Composable
private fun PageCard(
    page: PdfPage,
    pageNumber: Int,
    thumbnail: Bitmap?,
    dragging: Boolean,
    canRemove: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val elevation by animateDpAsState(if (dragging) 16.dp else 1.dp, label = "pageElevation")
    Box(modifier = modifier.aspectRatio(0.74f)) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = if (dragging) {
                MaterialTheme.colorScheme.surfaceContainerHighest
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            shadowElevation = elevation,
            border = if (dragging) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
            modifier = Modifier.fillMaxSize()
        ) {
            // The inset image on a tonal card reads as a sheet of paper.
            PageThumbnail(
                bitmap = thumbnail,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        }
        Surface(
            shape = CircleShape,
            color = if (dragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
            contentColor = if (dragging) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    "$pageNumber",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Icon(
            Icons.Rounded.DragIndicator,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .size(22.dp)
        )
        if (canRemove) {
            FilledTonalIconButton(
                onClick = onRemove,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f)
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(32.dp)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove page $pageNumber", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun SaveBar(
    fileName: String,
    onFileNameChange: (String) -> Unit,
    saveState: PdfSaveState,
    onSave: () -> Unit
) {
    val saving = saveState is PdfSaveState.Saving
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = fileName,
                onValueChange = onFileNameChange,
                label = { Text("File name") },
                suffix = { Text(".pdf") },
                singleLine = true,
                enabled = !saving,
                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = onSave,
                enabled = !saving,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    disabledContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                if (saveState is PdfSaveState.Saving) {
                    CircularProgressIndicator(
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Creating PDF… ${saveState.done} of ${saveState.total}",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Save to Downloads", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/**
 * Drag-to-reorder for a lazy grid. The dragged card follows the finger; when its center enters
 * another card, the two swap places and the offset is corrected so the card stays under the finger.
 */
private class GridReorderState(
    private val gridState: LazyGridState,
    private val scope: CoroutineScope,
    private val edgePx: Float,
    private val indexOfKey: (Any) -> Int,
    private val onMove: (from: Int, to: Int) -> Unit
) {
    var draggingKey by mutableStateOf<Any?>(null)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    private var settleJob: Job? = null
    private var scrollJob: Job? = null

    fun start(key: Any) {
        settleJob?.cancel()
        draggingKey = key
        offset = Offset.Zero
    }

    fun drag(delta: Offset) {
        val key = draggingKey ?: return
        offset += delta
        val layout = gridState.layoutInfo
        val dragged = layout.visibleItemsInfo.firstOrNull { it.key == key } ?: return
        // Wait until the grid has laid out the previous move before looking for the next one.
        if (dragged.index != indexOfKey(key)) return

        val center = Offset(
            dragged.offset.x + offset.x + dragged.size.width / 2f,
            dragged.offset.y + offset.y + dragged.size.height / 2f
        )
        val target = layout.visibleItemsInfo.firstOrNull { item ->
            item.key != key &&
                center.x >= item.offset.x && center.x <= item.offset.x + item.size.width &&
                center.y >= item.offset.y && center.y <= item.offset.y + item.size.height
        }
        if (target != null) {
            val firstIndex = gridState.firstVisibleItemIndex
            val firstOffset = gridState.firstVisibleItemScrollOffset
            onMove(dragged.index, target.index)
            offset += Offset(
                (dragged.offset.x - target.offset.x).toFloat(),
                (dragged.offset.y - target.offset.y).toFloat()
            )
            // A lazy grid keeps its first visible item anchored; stop it scrolling along with the move.
            if (dragged.index == firstIndex || target.index == firstIndex) {
                scope.launch { gridState.scrollToItem(firstIndex, firstOffset) }
            }
            return
        }

        val top = dragged.offset.y + offset.y
        val bottom = top + dragged.size.height
        val scroll = when {
            bottom > layout.viewportEndOffset - edgePx -> (bottom - (layout.viewportEndOffset - edgePx)) / 4f
            top < layout.viewportStartOffset + edgePx -> (top - (layout.viewportStartOffset + edgePx)) / 4f
            else -> 0f
        }
        if (scroll != 0f && scrollJob?.isActive != true) {
            scrollJob = scope.launch {
                val consumed = gridState.scrollBy(scroll)
                offset += Offset(0f, consumed)
            }
        }
    }

    fun end() {
        scrollJob?.cancel()
        val from = offset
        settleJob = scope.launch {
            Animatable(from, Offset.VectorConverter).animateTo(
                Offset.Zero,
                spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
            ) { offset = value }
            draggingKey = null
        }
    }
}

// endregion
