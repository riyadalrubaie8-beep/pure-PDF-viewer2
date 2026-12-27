package com.example.purepdfviewer.feature.viewer

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt
// Reviewed by maooaz2014-creator.
@Composable
fun PdfViewerScreen(
    uri: Uri,
    onBack: () -> Unit,
    onOpenNewPdf: (Uri) -> Unit = {}
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val coroutineScope = rememberCoroutineScope()

    var pdfRenderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var fileDescriptor by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageAspectRatios by remember { mutableStateOf<FloatArray?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    // Menu and Dialog states
    var menuExpanded by remember { mutableStateOf(false) }
    var showGoToPageDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }

    val fileName = remember(uri) { getFileName(context, uri) }
    val fileSize = remember(uri) { getFormattedFileSize(context, uri) }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { newUri: Uri? ->
        if (newUri != null) {
            val cachedUri = copyUriToCache(context, newUri)
            onOpenNewPdf(cachedUri)
        }
    }

    LaunchedEffect(uri) {
        withContext(Dispatchers.IO) {
            try {
                if (uri.scheme == "content") {
                    try {
                        context.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    } catch (_: Exception) {
                    }
                }

                val pfd: ParcelFileDescriptor? = if (uri.scheme == "file" && uri.path != null) {
                    val file = File(uri.path!!)
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                } else {
                    context.contentResolver.openFileDescriptor(uri, "r")
                }

                if (pfd != null) {
                    val renderer = PdfRenderer(pfd)
                    fileDescriptor = pfd
                    pdfRenderer = renderer
                    pageCount = renderer.pageCount
                    val ratios = FloatArray(renderer.pageCount)
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            ratios[i] = page.height.toFloat() / page.width.toFloat()
                        }
                    }
                    pageAspectRatios = ratios
                } else {
                    errorMessage = "Unable to open document file descriptor."
                }
            } catch (e: SecurityException) {
                errorMessage = "Permission denied reading PDF document. Please select the file using Open menu."
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Failed to open or render PDF document."
            } finally {
                isLoading = false
            }
        }
    }

    DisposableEffect(uri) {
        onDispose {
            try {
                pdfRenderer?.close()
                fileDescriptor?.close()
            } catch (_: Exception) {
            }
        }
    }

    // High performance Memory Cache for PDF Pages
    val screenWidthPx = context.resources.displayMetrics.widthPixels
    val pageCache = remember(pdfRenderer) {
        pdfRenderer?.let { PdfPageCache(it, screenWidthPx) }
    }

    val pagerState = rememberPagerState(pageCount = { pageCount })
    val currentPage by remember {
        derivedStateOf {
            if (pageCount > 0) (pagerState.currentPage + 1).coerceAtMost(pageCount) else 0
        }
    }

    // Controls visibility toggle on screen tap
    var controlsVisible by remember { mutableStateOf(true) }

    // Scrollbar and Floating Page Indicator state
    var isDraggingScrollbar by remember { mutableStateOf(false) }
    var showPageIndicator by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.isScrollInProgress, isDraggingScrollbar) {
        if (pagerState.isScrollInProgress || isDraggingScrollbar) {
            showPageIndicator = true
        } else {
            delay(1500)
            showPageIndicator = false
        }
    }

    Scaffold(
        containerColor = Color(0xFFE5E5E7)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                isLoading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = Color(0xFF4A3B5C))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Opening PDF document...",
                            fontSize = 14.sp,
                            color = Color.Gray
                        )
                    }
                }

                errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "Error",
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Error Opening PDF",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = errorMessage ?: "Unknown error",
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(onClick = onBack) {
                            Text("Go Back")
                        }
                    }
                }

                pdfRenderer != null && pageCount > 0 && pageCache != null && pageAspectRatios != null -> {
                    val ratios = pageAspectRatios!!

                    var scale by remember { mutableFloatStateOf(1f) }
                    var offsetX by remember { mutableFloatStateOf(0f) }
                    var offsetY by remember { mutableFloatStateOf(0f) }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(1f, 4.5f)
                                    scale = newScale
                                    if (scale > 1f) {
                                        val maxX = (size.width * (scale - 1f)) / 2f
                                        val maxY = (size.height * (scale - 1f)) / 2f
                                        offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                                        offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                                    } else {
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                }
                            }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (scale > 1.2f) {
                                            scale = 1f
                                            offsetX = 0f
                                            offsetY = 0f
                                        } else {
                                            scale = 2.5f
                                        }
                                    },
                                    onTap = {
                                        controlsVisible = !controlsVisible
                                    }
                                )
                            }
                    ) {
                        // PDF Pages Vertical Pager (Slide by slide, zero overlap/crossfade during scrollbar drag, normal touch swipe kept)
                        VerticalPager(
                            state = pagerState,
                            userScrollEnabled = (scale <= 1.05f),
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offsetX
                                    translationY = offsetY
                                }
                        ) { pageIndex ->
                            PdfPageItem(
                                pageCache = pageCache,
                                pageIndex = pageIndex,
                                aspectRatio = ratios.getOrElse(pageIndex) { 1.414f },
                                isFastScrolling = isDraggingScrollbar || pagerState.isScrollInProgress
                            )
                        }

                        // Floating Reset Zoom Button
                        AnimatedVisibility(
                            visible = scale > 1.05f,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Surface(
                                onClick = {
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                },
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xEE4A3B5C),
                                contentColor = Color.White,
                                shadowElevation = 6.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ZoomOut,
                                        contentDescription = "Reset Zoom",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${(scale * 100).roundToInt()}% (Reset)",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Smooth Touch-Draggable Vertical Scrollbar with Detached Page Number Bubble
                        AnimatedVisibility(
                            visible = controlsVisible || isDraggingScrollbar || pagerState.isScrollInProgress,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            var trackHeightPx by remember { mutableFloatStateOf(1f) }
                            var dragProgress by remember { mutableStateOf<Float?>(null) }
                            var scrollJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

                            val scrollProgress = dragProgress ?: remember(currentPage, pageCount) {
                                if (pageCount > 1) {
                                    ((currentPage - 1).toFloat() / (pageCount - 1)).coerceIn(0f, 1f)
                                } else 0f
                            }

                            val thumbHeightDp = 36.dp
                            val trackHeightDp = trackHeightPx / density
                            val maxOffsetDp = (trackHeightDp - thumbHeightDp.value).coerceAtLeast(0f)
                            val thumbOffsetDp = (scrollProgress * maxOffsetDp).dp

                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(160.dp) // Wide enough to hold both the separated bubble and thumb
                                    .padding(top = 80.dp, bottom = 16.dp) // Starts below top menu button area (عدم تجاوز القائمة)
                                    .onGloballyPositioned { coordinates ->
                                        trackHeightPx = coordinates.size.height.toFloat()
                                    }
                                    .pointerInput(pageCount) {
                                        detectVerticalDragGestures(
                                            onDragStart = { offset ->
                                                isDraggingScrollbar = true
                                                val fraction = (offset.y / trackHeightPx).coerceIn(0f, 1f)
                                                dragProgress = fraction
                                                val targetIndex = (fraction * (pageCount - 1)).roundToInt()
                                                scrollJob?.cancel()
                                                scrollJob = coroutineScope.launch {
                                                    pagerState.scrollToPage(targetIndex)
                                                }
                                            },
                                            onDragEnd = {
                                                isDraggingScrollbar = false
                                                dragProgress = null
                                            },
                                            onDragCancel = {
                                                isDraggingScrollbar = false
                                                dragProgress = null
                                            },
                                            onVerticalDrag = { change, _ ->
                                                change.consume()
                                                isDraggingScrollbar = true
                                                if (pageCount > 1 && trackHeightPx > 0) {
                                                    val fraction = (change.position.y / trackHeightPx).coerceIn(0f, 1f)
                                                    dragProgress = fraction
                                                    val targetIndex = (fraction * (pageCount - 1)).roundToInt()
                                                    scrollJob?.cancel()
                                                    scrollJob = coroutineScope.launch {
                                                        pagerState.scrollToPage(targetIndex)
                                                    }
                                                }
                                            }
                                        )
                                    }
                                    .pointerInput(pageCount) {
                                        detectTapGestures { offset ->
                                            if (pageCount > 1 && trackHeightPx > 0) {
                                                val fraction = (offset.y / trackHeightPx).coerceIn(0f, 1f)
                                                dragProgress = fraction
                                                val targetIndex = (fraction * (pageCount - 1)).roundToInt()
                                                scrollJob?.cancel()
                                                scrollJob = coroutineScope.launch {
                                                    // Smooth glide like hand swipe on track tap
                                                    pagerState.animateScrollToPage(targetIndex)
                                                }
                                            }
                                        }
                                    }
                            ) {
                                // Solid Vertical Track Line on Edge
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(end = 16.dp)
                                        .fillMaxHeight()
                                        .width(3.dp)
                                        .background(Color(0xFF4A3B5C).copy(alpha = 0.7f), CircleShape)
                                )

                                // Thumb and Detached Page Number Bubble moving vertically together
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(y = thumbOffsetDp)
                                        .padding(end = 4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        // Detached Page Number Bubble with clear margin/Spacer from the thumb
                                        AnimatedVisibility(
                                            visible = showPageIndicator || isDraggingScrollbar || pagerState.isScrollInProgress,
                                            enter = fadeIn(),
                                            exit = fadeOut()
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = Color(0xEE2D2B30),
                                                contentColor = Color.White,
                                                shadowElevation = 8.dp
                                            ) {
                                                Text(
                                                    text = "$currentPage / $pageCount",
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                                )
                                            }
                                        }

                                        // Clear Spacer / margin between bubble and thumb
                                        Spacer(modifier = Modifier.width(16.dp))

                                        // Compact Scrollbar Thumb
                                        DocumentScrollThumb(isDragging = isDraggingScrollbar)
                                    }
                                }
                            }
                        }

                        // Top Back Button & Floating Menu Button Overlay (Hides on tap)
                        AnimatedVisibility(
                            visible = controlsVisible,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier.align(Alignment.TopCenter)
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Floating Top Menu Button (Lavender rounded square)
                                    Box {
                                        Surface(
                                            onClick = { menuExpanded = true },
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color(0xFFE8E2F3),
                                            shadowElevation = 4.dp,
                                            modifier = Modifier.size(56.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Menu,
                                                    contentDescription = "Menu",
                                                    tint = Color(0xFF4A3B5C)
                                                )
                                            }
                                        }

                                        DropdownMenu(
                                            expanded = menuExpanded,
                                            onDismissRequest = { menuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Open...") },
                                                leadingIcon = {
                                                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    pdfPickerLauncher.launch(arrayOf("application/pdf"))
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Go to page...") },
                                                leadingIcon = {
                                                    Icon(Icons.Default.FormatListNumbered, contentDescription = null)
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    showGoToPageDialog = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("PDF Information") },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Info, contentDescription = null)
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    showInfoDialog = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Share PDF") },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Share, contentDescription = null)
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    sharePdf(context, uri, fileName)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Open in another app") },
                                                leadingIcon = {
                                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    openPdfExternally(context, uri)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Help") },
                                                leadingIcon = {
                                                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null)
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    showHelpDialog = true
                                                }
                                            )
                                        }
                                    }

                                    // Top Back Button
                                    Surface(
                                        onClick = onBack,
                                        shape = CircleShape,
                                        color = Color(0xDDFFFFFF),
                                        shadowElevation = 4.dp,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Back",
                                                tint = Color(0xFF2D2B30)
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

    // Go to Page Dialog
    if (showGoToPageDialog) {
        GoToPageDialog(
            currentPage = currentPage,
            totalPages = pageCount,
            onDismiss = { showGoToPageDialog = false },
            onConfirm = { targetPage ->
                showGoToPageDialog = false
                coroutineScope.launch {
                    pagerState.scrollToPage((targetPage - 1).coerceIn(0, pageCount - 1))
                }
            }
        )
    }

    // PDF Information Dialog
    if (showInfoDialog) {
        PdfInfoDialog(
            fileName = fileName,
            totalPages = pageCount,
            fileSize = fileSize,
            uri = uri,
            onDismiss = { showInfoDialog = false }
        )
    }

    // Help Dialog
    if (showHelpDialog) {
        HelpDialog(onDismiss = { showHelpDialog = false })
    }
}

class PdfPageCache(
    private val pdfRenderer: PdfRenderer,
    private val screenWidthPx: Int
) {
    private val maxMemory = (Runtime.getRuntime().maxMemory() / 1024).toInt()
    private val cacheSize = (maxMemory / 8).coerceAtLeast(1024 * 16) // 1/8th of app memory pool

    private val cache = object : LruCache<Int, Bitmap>(cacheSize) {
        override fun sizeOf(key: Int, bitmap: Bitmap): Int {
            return bitmap.byteCount / 1024
        }
    }

    fun getBitmap(pageIndex: Int): Bitmap? {
        return cache.get(pageIndex)
    }

    fun loadPageBitmap(pageIndex: Int): Bitmap? {
        val cached = cache.get(pageIndex)
        if (cached != null) return cached

        return synchronized(pdfRenderer) {
            try {
                val page = pdfRenderer.openPage(pageIndex)
                val scale = (screenWidthPx.toFloat() / page.width.toFloat()).coerceAtLeast(1.0f)
                val width = (page.width * scale).toInt().coerceAtLeast(1)
                val height = (page.height * scale).toInt().coerceAtLeast(1)

                val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.drawColor(android.graphics.Color.WHITE)

                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()

                cache.put(pageIndex, bmp)
                bmp
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }
}

@Composable
private fun DocumentScrollThumb(
    isDragging: Boolean,
    modifier: Modifier = Modifier
) {
    val baseColor = if (isDragging) Color(0xFF4A3B5C) else Color(0xFF757575)
    val foldColor = Color(0xFFBDBDBD)
//scoller
    Canvas(modifier = modifier.size(28.dp, 36.dp)) {
        val w = size.width
        val h = size.height
        val fold = 8.dp.toPx()

        val docPath = Path().apply {
            moveTo(0f, 0f)
            lineTo(w - fold, 0f)
            lineTo(w, fold)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(docPath, color = baseColor)

        val foldPath = Path().apply {
            moveTo(w - fold, 0f)
            lineTo(w - fold, fold)
            lineTo(w, fold)
            close()
        }
        drawPath(foldPath, color = foldColor)
    }
}

@Composable
private fun PdfPageItem(
    pageCache: PdfPageCache,
    pageIndex: Int,
    aspectRatio: Float,
    isFastScrolling: Boolean
) {
    var bitmap by remember(pageIndex) { mutableStateOf(pageCache.getBitmap(pageIndex)) }

    LaunchedEffect(pageIndex, isFastScrolling) {
        if (bitmap == null && !isFastScrolling) {
            withContext(Dispatchers.IO) {
                val loaded = pageCache.loadPageBitmap(pageIndex)
                bitmap = loaded
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .padding(vertical = 8.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                shadowElevation = 4.dp,
                color = Color.White
            ) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "Page ${pageIndex + 1}",
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White, RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!isFastScrolling) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(36.dp),
                        color = Color(0xFF4A3B5C)
                    )
                } else {
                    Text(
                        text = "Page ${pageIndex + 1}",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}
//display
@Composable
private fun GoToPageDialog(
    currentPage: Int,
    totalPages: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var inputText by remember { mutableStateOf(currentPage.toString()) }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go to Page", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(
                    text = "Enter page number between 1 and $totalPages:",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = inputText,
                    onValueChange = {
                        inputText = it
                        isError = false
                    },
                    isError = isError,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text("Page number") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (isError) {
                    Text(
                        text = "Invalid page number",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val page = inputText.toIntOrNull()
                    if (page != null && page in 1..totalPages) {
                        onConfirm(page)
                    } else {
                        isError = true
                    }
                }
            ) {
                Text("Go")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun PdfInfoDialog(
    fileName: String,
    totalPages: Int,
    fileSize: String,
    uri: Uri,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PDF Information", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoRow(label = "File Name", value = fileName)
                InfoRow(label = "Total Pages", value = totalPages.toString())
                InfoRow(label = "File Size", value = fileSize)
                InfoRow(label = "File Type", value = "PDF Document (application/pdf)")
                InfoRow(
                    label = "Location",
                    value = uri.path ?: uri.toString()
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HelpDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Help & Usage", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HelpItem(
                    title = "Scrolling",
                    description = "Swipe up or down anywhere on the screen to scroll through PDF pages."
                )
                HelpItem(
                    title = "Fast Scrollbar",
                    description = "Touch and drag the document-shaped scrollbar thumb on the side to navigate quickly across pages."
                )
                HelpItem(
                    title = "Go to Page",
                    description = "Select 'Go to page...' from the menu to enter a specific page number and jump directly."
                )
                HelpItem(
                    title = "Open & Share",
                    description = "Use the Share or Open options in the menu to share the PDF or open it in another app."
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Got it")
            }
        }
    )
}

@Composable
private fun HelpItem(title: String, description: String) {
    Column {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF4A3B5C)
        )
        Text(
            text = description,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun copyUriToCache(context: Context, uri: Uri): Uri {
    return try {
        try {
            val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, takeFlags)
        } catch (_: Exception) {
        }

        val inputStream = context.contentResolver.openInputStream(uri)
        if (inputStream != null) {
            val cacheFile = File(context.cacheDir, "current_pdf.pdf")
            cacheFile.outputStream().use { output ->
                inputStream.copyTo(output)
            }
            inputStream.close()
            Uri.fromFile(cacheFile)
        } else {
            uri
        }
    } catch (e: Exception) {
        e.printStackTrace()
        uri
    }
}

private fun sharePdf(context: Context, uri: Uri, fileName: String) {
    try {
        val shareUri = getShareableUri(context, uri)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share PDF Document"))
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

private fun openPdfExternally(context: Context, uri: Uri) {
    try {
        val openUri = getShareableUri(context, uri)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(openUri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(viewIntent, "Open PDF with"))
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

private fun getShareableUri(context: Context, uri: Uri): Uri {
    return if (uri.scheme == "file" && uri.path != null) {
        val file = File(uri.path!!)
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    } else {
        uri
    }
}

private fun getFileName(context: Context, uri: Uri): String {
    var result: String? = null
    if (uri.scheme == "content") {
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1) {
                        result = cursor.getString(nameIndex)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }
    if (result == null) {
        result = uri.path
        val cut = result?.lastIndexOf('/') ?: -1
        if (cut != -1) {
            result = result?.substring(cut + 1)
        }
    }
    return result ?: "PDF Document"
}

private fun getFormattedFileSize(context: Context, uri: Uri): String {
    var sizeBytes: Long = 0
    if (uri.scheme == "file" && uri.path != null) {
        sizeBytes = File(uri.path!!).length()
    } else if (uri.scheme == "content") {
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex != -1 && cursor.moveToFirst()) {
                    sizeBytes = cursor.getLong(sizeIndex)
                }
            }
        } catch (_: Exception) {
        }
    }

    if (sizeBytes <= 0) return "Unknown"
    val kb = sizeBytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format("%.2f MB", mb)
        kb >= 1.0 -> String.format("%.1f KB", kb)
        else -> "$sizeBytes Bytes"
    }
}
