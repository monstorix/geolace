package io.github.monstorix.geolace.ui

import android.Manifest
import androidx.annotation.StringRes
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.monstorix.geolace.R
import io.github.monstorix.geolace.data.AppSettings
import io.github.monstorix.geolace.data.DrawingRepository
import io.github.monstorix.geolace.data.OneHandedMode
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.GeneratorMath
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.geometry.Palettes
import io.github.monstorix.geolace.io.GallerySaver
import io.github.monstorix.geolace.model.GeneratorSpec
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.InkLineCap
import io.github.monstorix.geolace.model.InkLineJoin
import io.github.monstorix.geolace.model.MAX_GENERATOR_OFFSET
import io.github.monstorix.geolace.model.MAX_GENERATOR_SCALE
import io.github.monstorix.geolace.model.MIN_GENERATOR_SCALE
import io.github.monstorix.geolace.model.PalettePrefs
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.render.ComposeScene
import io.github.monstorix.geolace.render.InkRenderer
import io.github.monstorix.geolace.render.drawPreparedShapes
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.round
import kotlin.math.roundToInt

private const val SAVE_NOTICE_IDLE_DELAY_MS = 1400L
private const val SAVE_NOTICE_VISIBLE_MS = 1100L
private const val SAVE_NOTICE_COOLDOWN_MS = 6000L

@Composable
fun EditorScreen(
    repository: DrawingRepository,
    id: String,
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onBack: () -> Unit
) {
    val controller = remember(id) { EditorController(repository, id, settings) }
    val leaveScope = rememberCoroutineScope()
    var leaving by remember { mutableStateOf(false) }
    fun leaveEditor() {
        if (leaving) return
        if (controller.cameraMode) {
            controller.exitCameraMode()
            return
        }
        leaving = true
        leaveScope.launch {
            controller.discardPristine()
            onBack()
        }
    }
    BackHandler { leaveEditor() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) controller.saveNow()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.close()
        }
    }

    val loaded = controller.loaded
    val error = controller.error
    if (!loaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else if (error != null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(error)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onBack) { Text(stringResource(R.string.editor_go_back)) }
        }
    } else {
        EditorContent(
            controller = controller,
            onBack = { leaveEditor() },
            oneHandedMode = settings.oneHandedMode,
            showToolbar = settings.showToolbar,
            onShowToolbarChange = { onSettingsChange(settings.copy(showToolbar = it)) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorContent(
    controller: EditorController,
    onBack: () -> Unit,
    oneHandedMode: OneHandedMode,
    showToolbar: Boolean,
    onShowToolbarChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showPalette by remember { mutableStateOf(false) }
    var restorePaletteFocus by remember { mutableStateOf(false) }
    val paletteButtonFocus = remember { FocusRequester() }
    var menuOpen by remember { mutableStateOf(false) }
    var showTitleDialog by remember { mutableStateOf(false) }
    var titleDraft by remember { mutableStateOf("") }
    var savedNoticeVisible by remember { mutableStateOf(false) }
    var lastSavedNoticeAt by remember { mutableLongStateOf(0L) }
    val saveEvent = controller.saveEvent
    val saveFailed = saveEvent?.success == false
    val hasPending = controller.pendingPoints.isNotEmpty()
    val hasSelection = controller.selectedIndices.isNotEmpty()
    val canvasLight = Color(controller.bgColor).luminance() > 0.5f
    SystemBarIconAppearance(
        lightStatusBars = if (controller.cameraMode) canvasLight else null,
        lightNavigationBars = if (controller.cameraMode || !showToolbar) canvasLight else null
    )
    LaunchedEffect(hasPending, hasSelection, controller.cameraMode, showPalette) {
        if (hasPending || hasSelection || controller.cameraMode || showPalette) {
            savedNoticeVisible = false
        }
    }
    LaunchedEffect(saveEvent) {
        if (saveEvent?.success == true) {
            savedNoticeVisible = false
            delay(SAVE_NOTICE_IDLE_DELAY_MS)
            if (controller.pendingPoints.isEmpty() &&
                controller.selectedIndices.isEmpty() &&
                !controller.cameraMode &&
                !showPalette
            ) {
                val now = SystemClock.uptimeMillis()
                if (now - lastSavedNoticeAt >= SAVE_NOTICE_COOLDOWN_MS) {
                    lastSavedNoticeAt = now
                    savedNoticeVisible = true
                    delay(SAVE_NOTICE_VISIBLE_MS)
                    savedNoticeVisible = false
                }
            }
        } else if (saveEvent != null) {
            savedNoticeVisible = false
        }
    }

    fun closePalette() {
        if (showPalette) {
            showPalette = false
            restorePaletteFocus = true
        }
    }

    LaunchedEffect(showPalette) {
        if (!showPalette && restorePaletteFocus) {
            restorePaletteFocus = false
            withFrameNanos { }
            runCatching { paletteButtonFocus.requestFocus() }
        }
    }

    BackHandler(enabled = showPalette) { closePalette() }

    val gmmLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            val file = controller.currentFile()
            scope.launch {
                val bytes = withContext(Dispatchers.Default) {
                    runCatching { controller.gmmBytes(file) }.getOrNull()
                }
                if (bytes != null) {
                    writeBytes(context, uri, bytes, R.string.saved_drawing)
                } else {
                    Toast.makeText(context, context.getString(R.string.could_not_export), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val svgLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/svg+xml")
    ) { uri ->
        if (uri != null) {
            val file = controller.currentFile()
            scope.launch {
                val bytes = withContext(Dispatchers.Default) {
                    runCatching { controller.svgBytes(file) }.getOrNull()
                }
                if (bytes != null) {
                    writeBytes(context, uri, bytes, R.string.saved_svg)
                } else {
                    Toast.makeText(context, context.getString(R.string.could_not_export), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val pngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            val file = controller.currentFile()
            scope.launch {
                val bytes = withContext(Dispatchers.Default) {
                    runCatching { controller.pngBytes(file) }.getOrNull()
                }
                if (bytes != null) {
                    writeBytes(context, uri, bytes, R.string.saved_png)
                } else {
                    Toast.makeText(context, context.getString(R.string.could_not_export), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    var captureInProgress by remember { mutableStateOf(false) }

    fun saveViewportToGallery() {
        if (captureInProgress) return
        val frame = controller.captureFrame()
        if (frame == null) {
            Toast.makeText(context, context.getString(R.string.could_not_capture), Toast.LENGTH_SHORT).show()
            return
        }
        captureInProgress = true
        scope.launch {
            val bytes = withContext(Dispatchers.Default) {
                runCatching { controller.viewportPngBytes(frame) }.getOrNull()
            }
            if (bytes == null) {
                captureInProgress = false
                Toast.makeText(context, context.getString(R.string.could_not_capture), Toast.LENGTH_SHORT).show()
                return@launch
            }
            val saved = withContext(Dispatchers.IO) {
                runCatching { GallerySaver.save(context, bytes) }
            }
            captureInProgress = false
            Toast.makeText(
                context,
                if (saved.isSuccess) context.getString(R.string.screenshot_saved) else context.getString(R.string.could_not_save_screenshot),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            saveViewportToGallery()
        } else {
            Toast.makeText(context, context.getString(R.string.storage_permission_required), Toast.LENGTH_SHORT).show()
        }
    }

    fun onCaptureClick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            saveViewportToGallery()
        } else {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    fun share(kind: String) {
        val file = controller.currentFile()
        val title = controller.title
        scope.launch {
            val bytes = withContext(Dispatchers.Default) {
                runCatching {
                    when (kind) {
                        "gmm" -> controller.gmmBytes(file)
                        "svg" -> controller.svgBytes(file)
                        else -> controller.pngBytes(file)
                    }
                }.getOrNull()
            }
            if (bytes == null || bytes.isEmpty()) {
                Toast.makeText(context, context.getString(R.string.could_not_export), Toast.LENGTH_LONG).show()
                return@launch
            }
            val (name, mime) = when (kind) {
                "gmm" -> safeTitle(context, title, "gmm") to "application/octet-stream"
                "svg" -> safeTitle(context, title, "svg") to "image/svg+xml"
                else -> safeTitle(context, title, "png") to "image/png"
            }
            runCatching { shareBytes(context, bytes, name, mime) }
                .onFailure { Toast.makeText(context, context.getString(R.string.sharing_failed), Toast.LENGTH_LONG).show() }
        }
    }

    Scaffold(
        topBar = {
            if (!controller.cameraMode) {
                TopAppBar(
                    modifier = if (showPalette) Modifier.clearAndSetSemantics {} else Modifier,
                    navigationIcon = {
                        IconButton(onClick = { if (showPalette) closePalette() else onBack() }) {
                            Icon(
                                painterResource(R.drawable.ic_back),
                                contentDescription = stringResource(R.string.cd_back),
                                modifier = Modifier.mirrorInRtl()
                            )
                        }
                    },
                    title = {
                        Text(
                            controller.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(enabled = !showPalette) {
                                titleDraft = controller.title
                                showTitleDialog = true
                            }
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { controller.undo() },
                            enabled = controller.canUndo && !showPalette
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_undo),
                                contentDescription = stringResource(R.string.cd_undo),
                                modifier = Modifier.mirrorInRtl()
                            )
                        }
                        IconButton(
                            onClick = { controller.redo() },
                            enabled = controller.canRedo && !showPalette
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_redo),
                                contentDescription = stringResource(R.string.cd_redo),
                                modifier = Modifier.mirrorInRtl()
                            )
                        }
                        IconButton(
                            onClick = {
                                menuOpen = false
                                if (showPalette) closePalette() else showPalette = true
                            },
                            modifier = Modifier.focusRequester(paletteButtonFocus)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painterResource(R.drawable.ic_palette),
                                    contentDescription = stringResource(R.string.cd_colors)
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(controller.color))
                                        .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                )
                            }
                        }
                        Box {
                            IconButton(
                                onClick = {
                                    showPalette = false
                                    menuOpen = true
                                }
                            ) {
                                Icon(painterResource(R.drawable.ic_share), contentDescription = stringResource(R.string.cd_export_or_share))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                ExportMenuHeader(stringResource(R.string.menu_section_export))
                                DropdownMenuItem(
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_save), contentDescription = null) },
                                    text = { Text(stringResource(R.string.menu_save_copy)) },
                                    onClick = {
                                        menuOpen = false
                                        gmmLauncher.launch(safeTitle(context, controller.title, "gmm"))
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_file), contentDescription = null) },
                                    text = { Text(stringResource(R.string.menu_export_svg)) },
                                    onClick = {
                                        menuOpen = false
                                        svgLauncher.launch(safeTitle(context, controller.title, "svg"))
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_image), contentDescription = null) },
                                    text = { Text(stringResource(R.string.menu_export_png)) },
                                    onClick = {
                                        menuOpen = false
                                        pngLauncher.launch(safeTitle(context, controller.title, "png"))
                                    }
                                )
                                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                ExportMenuHeader(stringResource(R.string.menu_section_share))
                                DropdownMenuItem(
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_share), contentDescription = null) },
                                    text = { Text(stringResource(R.string.menu_share_gmm)) },
                                    onClick = { menuOpen = false; share("gmm") }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_share), contentDescription = null) },
                                    text = { Text(stringResource(R.string.menu_share_svg)) },
                                    onClick = { menuOpen = false; share("svg") }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_share), contentDescription = null) },
                                    text = { Text(stringResource(R.string.menu_share_png)) },
                                    onClick = { menuOpen = false; share("png") }
                                )
                            }
                        }
                    }
                )
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
            val paletteWidth = if (isLargeText()) {
                minOf(maxWidth * 0.94f, 440.dp)
            } else {
                minOf(maxWidth * 0.82f, 320.dp)
            }
            val backgroundSemantics =
                if (showPalette) Modifier.clearAndSetSemantics {} else Modifier
            DrawingCanvas(controller, Modifier.fillMaxSize().then(backgroundSemantics))
            if (!controller.cameraMode && controller.maxZoomReached) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            shape = GeolaceControlShape
                        )
                        .then(backgroundSemantics)
                )
            }
            val selectedCount = controller.selectedIndices.size
            if (!controller.cameraMode &&
                (selectedCount > 0 || controller.maxZoomReached)
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .then(backgroundSemantics),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (selectedCount > 0) {
                        val hint = when {
                            selectedCount > 1 -> stringResource(R.string.selection_multi_hint, selectedCount)
                            controller.selectedVertex != null -> stringResource(R.string.point_selected_hint)
                            else -> stringResource(R.string.selection_point_hint)
                        }
                        CanvasHint(hint)
                    }
                    if (controller.maxZoomReached) {
                        CanvasHint(stringResource(R.string.zoom_max_hint))
                    }
                }
            }
            if (!controller.cameraMode && !showPalette) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .then(backgroundSemantics)
                ) {
                    val controlsAlignment = when (oneHandedMode) {
                        OneHandedMode.LEFT -> Alignment.Start
                        OneHandedMode.RIGHT -> Alignment.End
                        OneHandedMode.OFF -> Alignment.CenterHorizontally
                    }
                    val floatingAlignment = when (oneHandedMode) {
                        OneHandedMode.LEFT -> Alignment.BottomStart
                        OneHandedMode.RIGHT -> Alignment.BottomEnd
                        OneHandedMode.OFF -> Alignment.BottomCenter
                    }
                    AnimatedVisibility(
                        visible = showToolbar,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        EditorControls(
                            controller = controller,
                            horizontalAlignment = controlsAlignment,
                            onHideToolbar = { onShowToolbarChange(false) }
                        )
                    }
                    if (!showToolbar) {
                        FilledTonalIconButton(
                            onClick = { onShowToolbarChange(true) },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .align(floatingAlignment)
                                .navigationBarsPadding()
                                .padding(12.dp)
                                .size(40.dp)
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_chevron_down),
                                contentDescription = stringResource(R.string.cd_show_toolbar),
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(180f)
                            )
                        }
                    }
                }
            }
            if (showPalette) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                        .clickable { closePalette() }
                        .clearAndSetSemantics {}
                )
            }
            AnimatedVisibility(
                visible = showPalette,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(vertical = 8.dp),
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut()
            ) {
                Surface(
                    modifier = Modifier.width(paletteWidth),
                    shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 3.dp,
                    shadowElevation = 12.dp
                ) {
                    PaletteSheet(
                        controller = controller,
                        onClose = { closePalette() }
                    )
                }
            }
            AnimatedVisibility(
                visible = controller.cameraMode,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(24.dp)
                    .navigationBarsPadding()
                    .then(backgroundSemantics),
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                FloatingActionButton(onClick = { onCaptureClick() }) {
                    if (captureInProgress) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            painterResource(R.drawable.ic_camera),
                            contentDescription = stringResource(R.string.cd_take_screenshot)
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = controller.cameraMode,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .then(backgroundSemantics),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                FilledTonalIconButton(
                    onClick = { controller.exitCameraMode() },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.ic_clear),
                        contentDescription = stringResource(R.string.cd_exit_camera_mode),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            AnimatedVisibility(
                visible = saveFailed || savedNoticeVisible,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp)
                    .then(backgroundSemantics),
                enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { -it / 2 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 }
            ) {
                if (saveFailed) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.errorContainer,
                        tonalElevation = 2.dp,
                        shadowElevation = 3.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.save_failed),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            TextButton(onClick = { controller.saveNow() }) {
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 2.dp,
                        shadowElevation = 3.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.saved_drawing),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTitleDialog) {
        AlertDialog(
            onDismissRequest = { showTitleDialog = false },
            title = { Text(stringResource(R.string.rename_drawing)) },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    controller.renameTitle(titleDraft)
                    showTitleDialog = false
                }) { Text(stringResource(R.string.action_rename)) }
            },
            dismissButton = {
                TextButton(onClick = { showTitleDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun ExportMenuHeader(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun CanvasHint(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        shadowElevation = 3.dp
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun DrawingCanvas(controller: EditorController, modifier: Modifier = Modifier) {
    val shapes = controller.shapes
    val bgColor = controller.bgColor
    val centerX = controller.centerX
    val centerY = controller.centerY
    val halfHeight = controller.halfHeight
    val color = controller.color
    val pending = controller.pendingPoints
    val previewArc = controller.previewArcOutline()
    val selectedIndices = controller.selectedIndices
    val selectedVertex = controller.selectedVertex
    val cameraMode = controller.cameraMode
    val inkPending = controller.inkPending
    val inkType = controller.inkType
    val inkStyle = controller.activeInkStyle()
    val tool = controller.tool
    val geometryGenerator = controller.geometryGenerator()
    val density = LocalDensity.current.density
    val canvasDescription = stringResource(R.string.cd_drawing_canvas)
    val shapeCache = remember { HashMap<GeoShape, ComposeScene.PreparedShape>() }
    val preparedShapes = remember(shapes) {
        val nextCache = HashMap<GeoShape, ComposeScene.PreparedShape>(shapes.size)
        val list = shapes.map { shape ->
            val entry = shapeCache[shape] ?: ComposeScene.prepareShape(shape)
            nextCache[shape] = entry
            entry
        }
        shapeCache.clear()
        shapeCache.putAll(nextCache)
        list
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .background(Color(bgColor))
            .semantics { contentDescription = canvasDescription }
            .onSizeChanged { controller.onViewportChanged(it.width, it.height, density) }
            .pointerInput(controller.id, tool) {
                detectTapGestures(
                    onTap = { controller.onTapScreen(it.x, it.y) },
                    onLongPress = { controller.onLongPressScreen(it.x, it.y) }
                )
            }
            .pointerInput(controller.id, tool) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    controller.onTransform(centroid, pan, zoom)
                }
            }
            .pointerInput(controller.id, tool, selectedIndices) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val arcDrag = controller.onArcDragStart(down.position.x, down.position.y)
                    val shapeDrag = !arcDrag &&
                        controller.beginSelectedDrag(down.position.x, down.position.y)
                    if (!arcDrag && !shapeDrag) {
                        return@awaitEachGesture
                    }
                    var dragging = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (!dragging &&
                            (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                        ) {
                            dragging = true
                        }
                        if (dragging) {
                            change.consume()
                            if (arcDrag) {
                                controller.onArcDragMove(change.position.x, change.position.y)
                            } else {
                                controller.onSelectedDragMove(change.position.x, change.position.y)
                            }
                        }
                    }
                    if (arcDrag) controller.onArcDragEnd() else controller.endSelectedDrag()
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val safeHalf = halfHeight.coerceAtLeast(0.001f)
            val upp = 2f * safeHalf / size.height.coerceAtLeast(1f)
            val pxPerWorld = size.height.coerceAtLeast(1f) / (2f * safeHalf)
            val s = size.height / (2f * safeHalf)
            val gridSpacingWorld = controller.gridSpacing()
            val selectionAccent = Color(0xFF1E88E5)
            val pointSizePx = round(1.6f * density) * 4f
            val gridDiameterPx = round(1.6f * density).coerceAtLeast(1f)
            val overlayCache = HashMap<Long, Color>()
            fun adaptive(background: Color, targetContrast: Float, minAlpha: Float): Color {
                val key = (background.toArgb().toLong() shl 32) or
                    ((targetContrast * 1000f).roundToInt().toLong() shl 16) or
                    (minAlpha * 1000f).roundToInt().toLong()
                return overlayCache.getOrPut(key) {
                    CanvasContrast.adaptiveColor(
                        background,
                        targetContrast = targetContrast,
                        minAlpha = minAlpha
                    )
                }
            }
            fun surfaceColorAt(wx: Float, wy: Float): Color {
                for (i in preparedShapes.indices.reversed()) {
                    val entry = preparedShapes[i]
                    val shape = entry.shape
                    val bounds = entry.bounds ?: continue
                    if (wx < bounds.minX || wx > bounds.maxX ||
                        wy < bounds.minY || wy > bounds.maxY
                    ) continue
                    if (!GeoMath.shapeContains(shape, wx, wy)) continue
                    return if (shape.shapeType == ShapeType.STROKE) {
                        shape.stroke?.style?.color?.let { Color(it) } ?: Color(shape.color)
                    } else {
                        Color(shape.color)
                    }
                }
                return Color(bgColor)
            }
            fun geometryVariants(points: List<Pair<Float, Float>>): List<List<Pair<Float, Float>>> {
                if (!geometryGenerator.isActive) return listOf(points)
                val generated = points.map { point ->
                    val (x, y) = GeneratorMath.transformPoint(point.first, point.second, geometryGenerator)
                    x to y
                }
                return listOf(points, generated)
            }
                    translate(left = size.width / 2f, top = size.height / 2f) {
                        scale(scaleX = s, scaleY = -s, pivot = Offset.Zero) {
                            translate(left = -centerX, top = -centerY) {
                                drawPreparedShapes(preparedShapes, pxPerWorld)
                        if (!cameraMode && gridSpacingWorld > 0f) {
                            val spacingPx = gridSpacingWorld * pxPerWorld
                            if (spacingPx >= 2f) {
                                val left = centerX - (size.width / 2f) * upp
                                val right = centerX + (size.width / 2f) * upp
                                val bottom = centerY - (size.height / 2f) * upp
                                val top = centerY + (size.height / 2f) * upp
                                val i0 = ceil(left / gridSpacingWorld).toInt()
                                val i1 = floor(right / gridSpacingWorld).toInt()
                                val j0 = ceil(bottom / gridSpacingWorld).toInt()
                                val j1 = floor(top / gridSpacingWorld).toInt()
                                val radius = (gridDiameterPx * 0.5f) / pxPerWorld
                                for (i in i0..i1) {
                                    val wx = i * gridSpacingWorld
                                    for (j in j0..j1) {
                                        val wy = j * gridSpacingWorld
                                        drawCircle(
                                            adaptive(
                                                surfaceColorAt(wx, wy),
                                                targetContrast = 4.5f,
                                                minAlpha = 0.45f
                                            ),
                                            radius = radius,
                                            center = Offset(wx, wy)
                                        )
                                    }
                                }
                            }
                        }
                        if (!cameraMode) {
                            for (index in selectedIndices.sorted()) {
                                val entry = preparedShapes.getOrNull(index) ?: continue
                                val shape = entry.shape
                                val bounds = entry.bounds
                                val path = entry.path
                                val stroke = shape.stroke
                                if (shape.shapeType == ShapeType.STROKE && stroke != null) {
                                    val style = stroke.style
                                    if (InkRules.isFilled(stroke)) {
                                        drawPath(path, selectionAccent.copy(alpha = 0.18f))
                                    }
                                    val width = InkRules.previewThickness(style.thickness, pxPerWorld)
                                    drawPath(
                                        path,
                                        selectionAccent.copy(alpha = 0.24f),
                                        style = Stroke(
                                            width = width + 10f * upp,
                                            cap = InkRenderer.composeCap(style.lineCap),
                                            join = InkRenderer.composeJoin(style.lineJoin)
                                        )
                                    )
                                    drawPath(
                                        path,
                                        selectionAccent,
                                        style = Stroke(
                                            width = 3f * upp,
                                            pathEffect = PathEffect.dashPathEffect(
                                                floatArrayOf(10f * upp, 6f * upp)
                                            )
                                        )
                                    )
                                } else {
                                    if (shape.fill) {
                                        drawPath(path, selectionAccent.copy(alpha = 0.18f))
                                    }
                                    drawPath(
                                        path,
                                        Color(bgColor),
                                        style = Stroke(width = 6f * upp)
                                    )
                                    drawPath(
                                        path,
                                        selectionAccent,
                                        style = Stroke(
                                            width = 3f * upp,
                                            pathEffect = PathEffect.dashPathEffect(
                                                floatArrayOf(10f * upp, 6f * upp)
                                            )
                                        )
                                    )
                                }
                                bounds?.let {
                                    val pad = 8f * upp
                                    val topLeft = Offset(it.minX - pad, it.minY - pad)
                                    val boxSize = Size(
                                        (it.maxX - it.minX) + pad * 2f,
                                        (it.maxY - it.minY) + pad * 2f
                                    )
                                    drawRect(
                                        color = selectionAccent.copy(alpha = 0.75f),
                                        topLeft = topLeft,
                                        size = boxSize,
                                        style = Stroke(
                                            width = 2f * upp,
                                            pathEffect = PathEffect.dashPathEffect(
                                                floatArrayOf(6f * upp, 5f * upp)
                                            )
                                        )
                                    )
                                }
                            }
                            if (selectedIndices.size == 1) {
                                val shape = shapes.getOrNull(selectedIndices.first())
                                if (shape != null) {
                                    val pointHalf = 4f * density * upp
                                    val haloHalf = pointHalf + 1.5f * upp
                                    controller.editablePoints(shape).forEachIndexed { pointIndex, point ->
                                        val background = surfaceColorAt(point.first, point.second)
                                        val selected = pointIndex == selectedVertex
                                        drawRect(
                                            color = adaptive(
                                                background,
                                                targetContrast = 4.5f,
                                                minAlpha = 0.85f
                                            ),
                                            topLeft = Offset(
                                                point.first - haloHalf,
                                                point.second - haloHalf
                                            ),
                                            size = Size(haloHalf * 2f, haloHalf * 2f)
                                        )
                                        drawRect(
                                            color = if (selected) selectionAccent else background,
                                            topLeft = Offset(
                                                point.first - pointHalf,
                                                point.second - pointHalf
                                            ),
                                            size = Size(pointHalf * 2f, pointHalf * 2f),
                                            style = if (selected) {
                                                androidx.compose.ui.graphics.drawscope.Fill
                                            } else {
                                                Stroke(width = 1.5f * upp)
                                            }
                                        )
                                        if (selected) {
                                            val innerHalf = pointHalf * 0.35f
                                            drawRect(
                                                color = Color.White,
                                                topLeft = Offset(
                                                    point.first - innerHalf,
                                                    point.second - innerHalf
                                                ),
                                                size = Size(innerHalf * 2f, innerHalf * 2f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (!cameraMode && pending.size > 1) {
                            val last = pending.last()
                            val pendingColor = adaptive(
                                surfaceColorAt(last.first, last.second),
                                targetContrast = 3f,
                                minAlpha = 0.55f
                            )
                            for (variant in geometryVariants(pending)) {
                                val path = Path()
                                val first = variant[0]
                                path.moveTo(first.first, first.second)
                                for (i in 1 until variant.size) {
                                    val point = variant[i]
                                    path.lineTo(point.first, point.second)
                                }
                                drawPath(path, pendingColor, style = Stroke(width = 2f * upp))
                            }
                        }
                        if (!cameraMode && previewArc.size > 1) {
                            val firstPoint = previewArc[0]
                            val arcColor = adaptive(
                                surfaceColorAt(firstPoint.first, firstPoint.second),
                                targetContrast = 3f,
                                minAlpha = 0.55f
                            )
                            for (variant in geometryVariants(previewArc)) {
                                val path = Path()
                                val first = variant[0]
                                path.moveTo(first.first, first.second)
                                for (i in 1 until variant.size) {
                                    val point = variant[i]
                                    path.lineTo(point.first, point.second)
                                }
                                drawPath(path, arcColor, style = Stroke(width = 2f * upp))
                            }
                        }
                        val halfSide = pointSizePx * 0.5f / pxPerWorld
                        val hasArcPreview = previewArc.isNotEmpty()
                        if (!cameraMode) {
                            geometryVariants(pending).forEachIndexed { variant, variantPoints ->
                                variantPoints.forEachIndexed { index, p ->
                                    val background = surfaceColorAt(p.first, p.second)
                                    val colored = hasArcPreview && index >= pending.size - 2
                                    if (colored) {
                                        val haloHalf = halfSide + 1.5f * upp
                                        drawRect(
                                            color = adaptive(
                                                background,
                                                targetContrast = 4.5f,
                                                minAlpha = 0.85f
                                            ),
                                            topLeft = Offset(p.first - haloHalf, p.second - haloHalf),
                                            size = Size(haloHalf * 2f, haloHalf * 2f)
                                        )
                                    }
                                    val pointColor = if (colored) {
                                        Color(color)
                                    } else {
                                        adaptive(
                                            background,
                                            targetContrast = 4.5f,
                                            minAlpha = if (variant == 0) 0.75f else 0.55f
                                        )
                                    }
                                    drawRect(
                                        color = pointColor,
                                        topLeft = Offset(p.first - halfSide, p.second - halfSide),
                                        size = Size(halfSide * 2f, halfSide * 2f)
                                    )
                                }
                            }
                        }
                        if (!cameraMode && tool == Tool.INK && inkPending.isNotEmpty()) {
                            val vertexColor = Color(inkStyle.color)
                            val canClose = controller.canCloseInkPending()
                            if (inkType != InkSegmentType.CLOSE) {
                                drawPath(
                                    InkRenderer.composePreview(
                                        inkType,
                                        inkPending,
                                        inkStyle
                                    ),
                                    vertexColor,
                                    style = Stroke(width = 2f * upp)
                                )
                            }
                            if (canClose) {
                                val firstPoint = inkPending.first()
                                val lastPoint = inkPending.last()
                                val closePath = Path().apply {
                                    moveTo(lastPoint.x, lastPoint.y)
                                    lineTo(firstPoint.x, firstPoint.y)
                                }
                                drawPath(
                                    closePath,
                                    adaptive(
                                        surfaceColorAt(firstPoint.x, firstPoint.y),
                                        targetContrast = 3f,
                                        minAlpha = 0.55f
                                    ),
                                    style = Stroke(
                                        width = 1.6f * upp,
                                        pathEffect = PathEffect.dashPathEffect(
                                            floatArrayOf(8f * upp, 6f * upp)
                                        )
                                    )
                                )
                            }
                            val pendingHalf = 3.5f * density * upp
                            inkPending.forEach { point ->
                                val haloHalf = pendingHalf + 1.5f * upp
                                drawRect(
                                    color = adaptive(
                                        surfaceColorAt(point.x, point.y),
                                        targetContrast = 4.5f,
                                        minAlpha = 0.85f
                                    ),
                                    topLeft = Offset(point.x - haloHalf, point.y - haloHalf),
                                    size = Size(haloHalf * 2f, haloHalf * 2f)
                                )
                                drawRect(
                                    color = vertexColor,
                                    topLeft = Offset(point.x - pendingHalf, point.y - pendingHalf),
                                    size = Size(pendingHalf * 2f, pendingHalf * 2f)
                                )
                            }
                            if (canClose) {
                                val firstPoint = inkPending.first()
                                val ringCenter = Offset(firstPoint.x, firstPoint.y)
                                val ringRadius = pendingHalf * 2.35f
                                drawCircle(
                                    color = surfaceColorAt(firstPoint.x, firstPoint.y),
                                    radius = ringRadius,
                                    center = ringCenter,
                                    style = Stroke(width = 3.2f * upp)
                                )
                                drawCircle(
                                    color = selectionAccent,
                                    radius = ringRadius,
                                    center = ringCenter,
                                    style = Stroke(width = 1.6f * upp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class InlinePanel {
    Thickness,
    Style,
    GeneratorDraw,
    GeneratorInk
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun EditorControls(
    controller: EditorController,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    onHideToolbar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activePanel by remember { mutableStateOf<InlinePanel?>(null) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val hasPending = controller.pendingPoints.isNotEmpty() || controller.inkPending.isNotEmpty()
    val hasSelection = controller.selectedIndices.isNotEmpty()
    val hasClipboard = controller.hasClipboard
    val hasContextActions = hasPending || hasSelection
    LaunchedEffect(hasPending, hasSelection) {
        // A panel is a one-shot adjustment surface. Once the user starts a
        // shape or selects an object it is hidden by context actions and
        // must stay closed when that context ends, rather than popping back
        // over the canvas and interrupting continuous drawing.
        if (hasPending || hasSelection) activePanel = null
    }
    val visiblePanel = when (activePanel) {
        InlinePanel.Thickness -> if (
            controller.tool == Tool.INK ||
            (controller.tool == Tool.DRAW && !controller.fillClosedShapes)
        ) activePanel else null
        InlinePanel.Style -> if (controller.tool == Tool.INK) activePanel else null
        InlinePanel.GeneratorDraw -> if (controller.tool == Tool.DRAW) activePanel else null
        InlinePanel.GeneratorInk -> if (controller.tool == Tool.INK) activePanel else null
        null -> null
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            AnimatedContent(
                targetState = if (!hasContextActions) visiblePanel else null,
                transitionSpec = {
                    val enter = expandVertically(
                        animationSpec = tween(180),
                        expandFrom = Alignment.Bottom,
                        clip = false
                    ) + fadeIn(tween(180))
                    val exit = shrinkVertically(
                        animationSpec = tween(180),
                        shrinkTowards = Alignment.Bottom,
                        clip = false
                    ) + fadeOut(tween(180))
                    (enter togetherWith exit).using(SizeTransform(clip = false))
                },
                label = "inspectorTray"
            ) { panel ->
                if (panel != null) {
                    key(panel) {
                        InspectorTray {
                            when (panel) {
                                InlinePanel.Thickness -> ThicknessControls(
                                    thickness = controller.activeInkStyle().thickness,
                                    maxThickness = controller.thicknessLimit(),
                                    pixelWidth = controller.thicknessPixels(controller.activeInkStyle().thickness),
                                    onThicknessChange = { controller.chooseInkThickness(it) },
                                    onThicknessStep = { controller.stepInkThickness(it) }
                                )
                                InlinePanel.Style -> InkStyleControls(
                                    lineCap = controller.activeInkStyle().lineCap,
                                    lineJoin = controller.activeInkStyle().lineJoin,
                                    onCap = { controller.chooseInkLineCap(it) },
                                    onJoin = { controller.chooseInkLineJoin(it) }
                                )
                                InlinePanel.GeneratorDraw -> GeneratorControls(
                                    spec = controller.geometryGenerator(),
                                    onSpecChange = { controller.chooseGeometryGenerator(it) },
                                    onDismiss = { activePanel = null }
                                )
                                InlinePanel.GeneratorInk -> GeneratorControls(
                                    spec = controller.inkGenerator(),
                                    onSpecChange = { controller.chooseInkGenerator(it) },
                                    onDismiss = { activePanel = null }
                                )
                            }
                        }
                    }
                }
            }
            AnimatedContent(
                targetState = hasContextActions,
                transitionSpec = {
                    val enter = expandVertically(
                        animationSpec = tween(180),
                        expandFrom = Alignment.Bottom,
                        clip = false
                    ) + fadeIn(tween(180))
                    val exit = shrinkVertically(
                        animationSpec = tween(180),
                        shrinkTowards = Alignment.Bottom,
                        clip = false
                    ) + fadeOut(tween(180))
                    (enter togetherWith exit).using(SizeTransform(clip = false))
                },
                label = "editorOptions"
            ) { contextActions ->
                if (contextActions) {
                    ContextActionShelf(
                        controller = controller,
                        hasPending = hasPending,
                        hasSelection = hasSelection,
                        hasClipboard = hasClipboard,
                        horizontalAlignment = horizontalAlignment,
                        showMoreMenu = showMoreMenu,
                        onShowMoreMenuChange = { showMoreMenu = it }
                    )
                } else {
                    ToolOptions(
                        controller = controller,
                        activePanel = activePanel,
                        onPanelChange = { activePanel = it },
                        horizontalAlignment = horizontalAlignment
                    )
                }
            }
            if (hasContextActions || controller.tool == Tool.DRAW || controller.tool == Tool.INK) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            }
            ToolRail(
                controller = controller,
                horizontalAlignment = horizontalAlignment,
                onHideToolbar = onHideToolbar
            ) { tool ->
                activePanel = null
                controller.chooseTool(tool)
            }
        }
    }
}

@Composable
private fun InspectorTray(content: @Composable () -> Unit) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val maxHeight = (screenHeight * 0.30f).coerceIn(140.dp, 340.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 2.dp),
        shape = GeolaceMediaShape,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .verticalScroll(rememberScrollState())
        ) {
            content()
        }
    }
}

@Composable
private fun ToolRail(
    controller: EditorController,
    horizontalAlignment: Alignment.Horizontal,
    onHideToolbar: () -> Unit,
    onChooseTool: (Tool) -> Unit
) {
    val tools = listOf(
        Triple(Tool.DRAW, R.drawable.ic_edit, R.string.tool_draw),
        Triple(Tool.INK, R.drawable.ic_ink, R.string.tool_ink),
        Triple(Tool.FILL, R.drawable.ic_fill, R.string.tool_fill),
        Triple(Tool.PICK, R.drawable.ic_pick, R.string.tool_pick),
        Triple(Tool.ERASE, R.drawable.ic_eraser, R.string.tool_erase)
    )
    val mirrorForRightHand = horizontalAlignment == Alignment.End
    val groupAlignment = when (horizontalAlignment) {
        Alignment.Start -> Alignment.CenterStart
        Alignment.End -> Alignment.CenterEnd
        else -> Alignment.Center
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = groupAlignment
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (mirrorForRightHand) {
                HideToolbarButton(onHideToolbar)
            }
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tools.forEach { (tool, iconRes, labelRes) ->
                    ToolButton(
                        iconRes = iconRes,
                        label = stringResource(labelRes),
                        selected = controller.tool == tool,
                        onClick = { onChooseTool(tool) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (!mirrorForRightHand) {
                HideToolbarButton(onHideToolbar)
            }
        }
    }
}

@Composable
private fun HideToolbarButton(onHideToolbar: () -> Unit) {
    IconButton(
        onClick = onHideToolbar,
        modifier = Modifier.size(48.dp)
    ) {
        Icon(
            painterResource(R.drawable.ic_chevron_down),
            contentDescription = stringResource(R.string.cd_hide_toolbar),
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ToolButton(
    iconRes: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(GeolaceControlShape)
            .background(containerColor)
            .semantics { contentDescription = label }
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Button
            )
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(21.dp),
            tint = contentColor
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = if (isLargeText()) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun ToolOptions(
    controller: EditorController,
    activePanel: InlinePanel?,
    onPanelChange: (InlinePanel?) -> Unit,
    horizontalAlignment: Alignment.Horizontal
) {
    val tool = controller.tool
    if (tool != Tool.DRAW && tool != Tool.INK) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (tool == Tool.INK) {
            InkTypeSelector(controller)
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, horizontalAlignment),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FillModeChip(controller)
            if (tool == Tool.INK || !controller.fillClosedShapes) {
                PanelChip(
                    label = stringResource(
                        R.string.thickness_chip_value,
                        controller.activeInkStyle().thickness.roundToInt()
                    ),
                    iconRes = R.drawable.ic_stroke,
                    selected = activePanel == InlinePanel.Thickness,
                    contentDescription = stringResource(
                        R.string.cd_width_chip,
                        controller.activeInkStyle().thickness.roundToInt()
                    ),
                    onClick = {
                        onPanelChange(
                            if (activePanel == InlinePanel.Thickness) null else InlinePanel.Thickness
                        )
                    }
                )
            }
            if (tool == Tool.DRAW) {
                PanelChip(
                    label = stringResource(R.string.generator_chip),
                    iconRes = R.drawable.ic_generator,
                    selected = activePanel == InlinePanel.GeneratorDraw,
                    badge = controller.geometryGenerator().isActive,
                    onClick = {
                        onPanelChange(
                            if (activePanel == InlinePanel.GeneratorDraw) null else InlinePanel.GeneratorDraw
                        )
                    }
                )
            } else {
                PanelChip(
                    label = stringResource(R.string.generator_chip),
                    iconRes = R.drawable.ic_generator,
                    selected = activePanel == InlinePanel.GeneratorInk,
                    badge = controller.inkGenerator().isActive,
                    onClick = {
                        onPanelChange(
                            if (activePanel == InlinePanel.GeneratorInk) null else InlinePanel.GeneratorInk
                        )
                    }
                )
                PanelChip(
                    label = stringResource(R.string.ink_style_chip),
                    selected = activePanel == InlinePanel.Style,
                    onClick = {
                        onPanelChange(
                            if (activePanel == InlinePanel.Style) null else InlinePanel.Style
                        )
                    }
                )
            }
            if (controller.hasClipboard) {
                PanelChip(
                    label = stringResource(R.string.action_paste),
                    iconRes = R.drawable.ic_paste,
                    onClick = { controller.pasteClipboard() }
                )
            }
        }
    }
}

@Composable
private fun InkTypeSelector(controller: EditorController) {
    val types = listOf(
        Triple(InkSegmentType.LINE, R.drawable.ic_line, R.string.ink_line),
        Triple(InkSegmentType.ARC_C, R.drawable.ic_arc, R.string.ink_arc),
        Triple(InkSegmentType.BEZIER, R.drawable.ic_curve, R.string.ink_curve)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(GeolaceControlShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        types.forEach { (type, iconRes, labelRes) ->
            val selected = controller.inkType == type
            val contentColor = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .clip(GeolaceControlShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    )
                    .selectable(
                        selected = selected,
                        onClick = { controller.chooseInkType(type) },
                        role = Role.RadioButton
                    )
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = contentColor
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    stringResource(labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = if (isLargeText()) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun ContextActionShelf(
    controller: EditorController,
    hasPending: Boolean,
    hasSelection: Boolean,
    hasClipboard: Boolean,
    horizontalAlignment: Alignment.Horizontal,
    showMoreMenu: Boolean,
    onShowMoreMenuChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (controller.canCloseInkPending()) {
            Text(
                text = stringResource(
                    if (controller.fillClosedShapes) {
                        R.string.ink_close_fill_hint
                    } else {
                        R.string.ink_close_outline_hint
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        if (hasPending) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, horizontalAlignment),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (hasPending) {
                    ActionLabelButton(
                        iconRes = R.drawable.ic_check,
                        label = stringResource(R.string.action_finish),
                        enabled = controller.canFinishPending(),
                        emphasized = true,
                        onClick = { controller.finishPending() }
                    )
                    ActionLabelButton(
                        iconRes = R.drawable.ic_clear,
                        label = stringResource(R.string.action_clear_points),
                        onClick = { controller.cancelPending() }
                    )
                }
            }
        }
        if (hasSelection) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val oneRow = maxWidth >= 460.dp
                if (oneRow) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, horizontalAlignment),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SelectionTransformActions(controller)
                        SelectionObjectActions(
                            controller = controller,
                            hasClipboard = hasClipboard,
                            showMoreMenu = showMoreMenu,
                            onShowMoreMenuChange = onShowMoreMenuChange
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, horizontalAlignment),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SelectionTransformActions(controller)
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, horizontalAlignment),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SelectionObjectActions(
                                controller = controller,
                                hasClipboard = hasClipboard,
                                showMoreMenu = showMoreMenu,
                                onShowMoreMenuChange = onShowMoreMenuChange
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionTransformActions(controller: EditorController) {
    ActionIconButton(
        iconRes = R.drawable.ic_rotate_left,
        description = stringResource(R.string.action_rotate_left),
        onClick = { controller.rotateSelected(clockwise = false) }
    )
    ActionIconButton(
        iconRes = R.drawable.ic_rotate_right,
        description = stringResource(R.string.action_rotate_right),
        onClick = { controller.rotateSelected(clockwise = true) }
    )
    ActionIconButton(
        iconRes = R.drawable.ic_flip_horizontal,
        description = stringResource(R.string.action_flip_horizontal),
        onClick = { controller.flipSelectedHorizontal() }
    )
    ActionIconButton(
        iconRes = R.drawable.ic_flip_vertical,
        description = stringResource(R.string.action_flip_vertical),
        onClick = { controller.flipSelectedVertical() }
    )
}

@Composable
private fun SelectionObjectActions(
    controller: EditorController,
    hasClipboard: Boolean,
    showMoreMenu: Boolean,
    onShowMoreMenuChange: (Boolean) -> Unit
) {
    ActionIconButton(
        iconRes = R.drawable.ic_copy,
        description = stringResource(R.string.action_copy),
        onClick = { controller.copySelected() }
    )
    if (hasClipboard) {
        PasteAction(controller)
    }
    ActionIconButton(
        iconRes = R.drawable.ic_duplicate,
        description = stringResource(R.string.action_duplicate),
        onClick = { controller.duplicateSelected() }
    )
    ActionIconButton(
        iconRes = R.drawable.ic_delete,
        description = stringResource(R.string.action_delete),
        destructive = true,
        onClick = { controller.deleteSelected() }
    )
    Box {
        ActionIconButton(
            iconRes = R.drawable.ic_more,
            description = stringResource(R.string.action_more),
            onClick = { onShowMoreMenuChange(true) }
        )
        DropdownMenu(
            expanded = showMoreMenu,
            onDismissRequest = { onShowMoreMenuChange(false) }
        ) {
            if (controller.selectedIndices.size == 1 &&
                controller.selectedVertex != null
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_delete_point)) },
                    leadingIcon = {
                        Icon(
                            painterResource(R.drawable.ic_clear),
                            contentDescription = null
                        )
                    },
                    onClick = {
                        onShowMoreMenuChange(false)
                        controller.deleteSelectedPoint()
                    }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_cut)) },
                leadingIcon = {
                    Icon(
                        painterResource(R.drawable.ic_cut),
                        contentDescription = null
                    )
                },
                onClick = {
                    onShowMoreMenuChange(false)
                    controller.cutSelected()
                }
            )
            if (controller.selectedIndices.size == 1) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_to_back)) },
                    leadingIcon = {
                        Icon(
                            painterResource(R.drawable.send_to_back),
                            contentDescription = null
                        )
                    },
                    onClick = {
                        onShowMoreMenuChange(false)
                        controller.sendToBack()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_backward)) },
                    leadingIcon = {
                        Icon(
                            painterResource(R.drawable.send_backward),
                            contentDescription = null
                        )
                    },
                    onClick = {
                        onShowMoreMenuChange(false)
                        controller.sendBackward()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_forward)) },
                    leadingIcon = {
                        Icon(
                            painterResource(R.drawable.bring_forward),
                            contentDescription = null
                        )
                    },
                    onClick = {
                        onShowMoreMenuChange(false)
                        controller.bringForward()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_to_front)) },
                    leadingIcon = {
                        Icon(
                            painterResource(R.drawable.bring_to_front),
                            contentDescription = null
                        )
                    },
                    onClick = {
                        onShowMoreMenuChange(false)
                        controller.bringToFront()
                    }
                )
            }
        }
    }
}

@Composable
private fun PasteAction(controller: EditorController) {
    ActionIconButton(
        iconRes = R.drawable.ic_paste,
        description = stringResource(R.string.action_paste),
        onClick = { controller.pasteClipboard() }
    )
}

@Composable
private fun PanelChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconRes: Int? = null,
    selected: Boolean = false,
    badge: Boolean = false,
    contentDescription: String? = null,
    role: Role = Role.Button
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val descriptionModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(GeolaceControlShape)
            .background(containerColor)
            .then(descriptionModifier)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = role
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (iconRes != null) {
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = contentColor
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = if (isLargeText()) 2 else 1
        )
        if (badge) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (selected) contentColor else MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun FillModeChip(controller: EditorController) {
    val filled = controller.fillClosedShapes
    PanelChip(
        label = stringResource(if (filled) R.string.fill_mode_filled else R.string.fill_mode_outline),
        iconRes = if (filled) R.drawable.ic_filled else R.drawable.ic_outline,
        selected = filled,
        onClick = { controller.chooseClosedFill(!filled) }
    )
}

@Composable
private fun InkStyleControls(
    lineCap: InkLineCap,
    lineJoin: InkLineJoin,
    onCap: (InkLineCap) -> Unit,
    onJoin: (InkLineJoin) -> Unit
) {
    val labelWidth = if (isLargeText()) 64.dp else 40.dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                stringResource(R.string.ink_cap_section),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(labelWidth)
            )
            InkLineCap.entries.forEach { cap ->
                val label = inkCapLabel(cap)
                PanelChip(
                    label = label,
                    selected = lineCap == cap,
                    contentDescription = stringResource(R.string.ink_cap_label, label),
                    onClick = { onCap(cap) },
                    role = Role.RadioButton
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                stringResource(R.string.ink_join_section),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(labelWidth)
            )
            InkLineJoin.entries.forEach { join ->
                val label = inkJoinLabel(join)
                PanelChip(
                    label = label,
                    selected = lineJoin == join,
                    contentDescription = stringResource(R.string.ink_join_label, label),
                    onClick = { onJoin(join) },
                    role = Role.RadioButton
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun GeneratorControls(
    spec: GeneratorSpec,
    onSpecChange: (GeneratorSpec) -> Unit,
    onDismiss: (() -> Unit)? = null
) {
    val normalized = spec.normalized()
    val offsetLimit = minOf(MAX_GENERATOR_OFFSET, 500f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                (0..3).forEach { style ->
                    PanelChip(
                        label = inkMirrorLabel(style),
                        selected = normalized.mirrorStyle == style,
                        onClick = { onSpecChange(normalized.copy(mirrorStyle = style)) },
                        role = Role.RadioButton
                    )
                }
            }
            CompactTextAction(
                label = stringResource(R.string.generator_reset),
                onClick = { onSpecChange(GeneratorSpec()) }
            )
            if (onDismiss != null) {
                CompactTextAction(
                    label = stringResource(R.string.generator_done),
                    onClick = onDismiss
                )
            }
        }
        val rotationSlider: @Composable (Modifier) -> Unit = { sliderModifier ->
            GeneratorSliderRow(
                label = stringResource(R.string.generator_rotation),
                value = normalized.rotation,
                valueRange = 0f..359f,
                valueText = stringResource(
                    R.string.generator_rotation_value,
                    normalized.rotation.roundToInt()
                ),
                modifier = sliderModifier
            ) {
                onSpecChange(normalized.copy(rotation = it.roundToInt().toFloat()))
            }
        }
        val scaleSlider: @Composable (Modifier) -> Unit = { sliderModifier ->
            GeneratorSliderRow(
                label = stringResource(R.string.generator_scale),
                value = normalized.scale,
                valueRange = MIN_GENERATOR_SCALE..MAX_GENERATOR_SCALE,
                valueText = stringResource(R.string.generator_scale_value, normalized.scale),
                modifier = sliderModifier
            ) {
                val rounded = (it * 20f).roundToInt() / 20f
                onSpecChange(normalized.copy(scale = rounded))
            }
        }
        val offsetXSlider: @Composable (Modifier) -> Unit = { sliderModifier ->
            GeneratorSliderRow(
                label = stringResource(R.string.generator_offset_x),
                value = normalized.offsetX,
                valueRange = -offsetLimit..offsetLimit,
                valueText = stringResource(
                    R.string.generator_offset_value,
                    normalized.offsetX.roundToInt()
                ),
                modifier = sliderModifier
            ) {
                onSpecChange(normalized.copy(offsetX = it.roundToInt().toFloat()))
            }
        }
        val offsetYSlider: @Composable (Modifier) -> Unit = { sliderModifier ->
            GeneratorSliderRow(
                label = stringResource(R.string.generator_offset_y),
                value = normalized.offsetY,
                valueRange = -offsetLimit..offsetLimit,
                valueText = stringResource(
                    R.string.generator_offset_value,
                    normalized.offsetY.roundToInt()
                ),
                modifier = sliderModifier
            ) {
                onSpecChange(normalized.copy(offsetY = it.roundToInt().toFloat()))
            }
        }
        if (isLargeText()) {
            rotationSlider(Modifier.fillMaxWidth())
            scaleSlider(Modifier.fillMaxWidth())
            offsetXSlider(Modifier.fillMaxWidth())
            offsetYSlider(Modifier.fillMaxWidth())
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rotationSlider(Modifier.weight(1f))
                scaleSlider(Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                offsetXSlider(Modifier.weight(1f))
                offsetYSlider(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CompactTextAction(label: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 40.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = if (isLargeText()) 2 else 1
        )
    }
}

@Composable
private fun GeneratorSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    modifier: Modifier = Modifier,
    onChange: (Float) -> Unit
) {
    Column(modifier = modifier.padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (isLargeText()) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                valueText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = if (isLargeText()) 2 else 1
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = valueRange,
            colors = geolaceSliderColors(),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ThicknessControls(
    thickness: Float,
    maxThickness: Float,
    pixelWidth: Float,
    onThicknessChange: (Float) -> Unit,
    onThicknessStep: (Int) -> Unit
) {
    val limit = remember { maxOf(maxThickness, thickness, 1f) }
    val maxValue = limit.roundToInt().coerceAtLeast(1)
    val current = thickness.roundToInt().coerceIn(1, maxValue)
    val logMax = ln(limit)
    val sliderValue = if (logMax > 0f) (ln(current.toFloat()) / logMax).coerceIn(0f, 1f) else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.stroke_thickness, current),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                modifier = Modifier.weight(1f)
            )
            Text(
                stringResource(R.string.thickness_pixels, pixelWidth),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                textAlign = TextAlign.End
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ThicknessStepButton(
                label = "−5",
                description = stringResource(R.string.thickness_decrease_five)
            ) { onThicknessStep(-5) }
            ThicknessStepButton(
                label = "−1",
                description = stringResource(R.string.thickness_decrease_one)
            ) { onThicknessStep(-1) }
            ThicknessStepButton(
                label = "+1",
                description = stringResource(R.string.thickness_increase_one)
            ) { onThicknessStep(1) }
            ThicknessStepButton(
                label = "+5",
                description = stringResource(R.string.thickness_increase_five)
            ) { onThicknessStep(5) }
            Slider(
                value = sliderValue,
                onValueChange = { fraction ->
                    val raw = if (logMax > 0f) exp(fraction * logMax) else 1f
                    onThicknessChange(
                        raw.roundToInt().coerceIn(1, maxValue).toFloat()
                    )
                },
                valueRange = 0f..1f,
                colors = geolaceSliderColors(),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ThicknessStepButton(
    label: String,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(44.dp)
            .widthIn(min = 44.dp)
            .clip(GeolaceControlShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .semantics { contentDescription = description }
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

@Composable
private fun ActionLabelButton(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    emphasized: Boolean = false
) {
    val modifier = Modifier.heightIn(min = 44.dp)
    val contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
    if (emphasized) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            shape = GeolaceControlShape,
            contentPadding = contentPadding
        ) {
            ActionLabelContent(iconRes, label)
        }
    } else {
        FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            shape = GeolaceControlShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = contentPadding
        ) {
            ActionLabelContent(iconRes, label)
        }
    }
}

@Composable
private fun ActionLabelContent(iconRes: Int, label: String) {
    Icon(
        painterResource(iconRes),
        contentDescription = null,
        modifier = Modifier.size(18.dp)
    )
    Spacer(Modifier.width(6.dp))
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        maxLines = if (isLargeText()) 2 else 1,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun ActionIconButton(
    iconRes: Int,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    destructive: Boolean = false
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        shape = GeolaceControlShape,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = when {
                emphasized -> MaterialTheme.colorScheme.primary
                destructive -> Color.Transparent
                else -> MaterialTheme.colorScheme.surfaceContainerHighest
            },
            contentColor = when {
                emphasized -> MaterialTheme.colorScheme.onPrimary
                destructive -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurface
            }
        ),
        modifier = Modifier.size(44.dp)
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = description,
            modifier = Modifier.size(20.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PaletteSchemePicker(
    label: String,
    description: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    entries: List<Pair<Int, Int>>,
    onSelect: (Int) -> Unit
) {
    Box {
        AssistChip(
            onClick = { onExpandedChange(true) },
            label = {
                Text(
                    label,
                    maxLines = if (isLargeText()) 2 else 1,
                    modifier = Modifier.clearAndSetSemantics {}
                )
            },
            trailingIcon = {
                Icon(
                    painterResource(R.drawable.ic_chevron_down),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            modifier = Modifier.semantics { contentDescription = description }
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) }
        ) {
            entries.forEach { (value, labelRes) ->
                DropdownMenuItem(
                    text = { Text(stringResource(labelRes)) },
                    onClick = { onSelect(value) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PaletteSheet(
    controller: EditorController,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null
) {
    val groupNames = stringArrayResource(R.array.palette_group_names)
    var familyIndex by remember {
        val initial = if (controller.palette == PalettePrefs()) {
            Palettes.groups.indexOfFirst { it.contains(controller.color) }
                .takeIf { it >= 0 } ?: 0
        } else {
            controller.palette.hue.coerceIn(0, Palettes.groups.lastIndex)
        }
        mutableStateOf(initial)
    }
    var schemeMenu by remember { mutableStateOf(false) }
    var customExpanded by remember { mutableStateOf(false) }
    val closeFocusRequester = remember { FocusRequester() }
    var hsv by remember {
        mutableStateOf(FloatArray(3).also { android.graphics.Color.colorToHSV(controller.color, it) })
    }
    val currentHex = hexColor(controller.color)
    val scheme = controller.palette.scheme.coerceIn(0, Palettes.TONES_SCHEME)
    val withNeutrals = controller.palette.withNeutrals
    val graphite = familyIndex == Palettes.groups.lastIndex
    val selectionCount = controller.selectedIndices.size
    val schemeDesc = stringResource(R.string.palette_scheme_label)
    val currentColorLabel = stringResource(R.string.palette_current_color)
    val customToggleDesc = stringResource(R.string.palette_custom_title)
    val customToggleState = stringResource(
        if (customExpanded) R.string.palette_custom_expanded else R.string.palette_custom_collapsed
    )
    val legacySchemeLabels = listOf(
        R.string.palette_scheme_open_hues,
        R.string.palette_scheme_analogous,
        R.string.palette_scheme_monochrome,
        R.string.palette_scheme_complement,
        R.string.palette_scheme_split_complement,
        R.string.palette_scheme_rectangle,
        R.string.palette_scheme_triad,
        R.string.palette_scheme_square
    )
    val schemeEntries = listOf(Palettes.TONES_SCHEME to R.string.palette_scheme_tones) +
        legacySchemeLabels.mapIndexed { index, label -> index to label }
    val schemeLabel = when (scheme) {
        Palettes.TONES_SCHEME -> R.string.palette_scheme_tones
        else -> legacySchemeLabels[scheme.coerceIn(0, legacySchemeLabels.lastIndex)]
    }
    val schemeLabelText = stringResource(schemeLabel)
    val schemePickerDesc = "$schemeDesc: $schemeLabelText"
    val baseShades = Palettes.schemeColors(scheme, familyIndex, withNeutrals).distinct()
    val currentInBase = baseShades.contains(controller.color)
    val shades = if (currentInBase) baseShades else listOf(controller.color) + baseShades
    val familyName = groupNames.getOrElse(familyIndex) { "" }

    fun selectSwatch(argb: Int, applyToSelection: Boolean = true) {
        controller.chooseColor(argb, applyToSelection)
        hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(argb, it) }
    }

    LaunchedEffect(Unit) {
        if (onClose != null) {
            withFrameNanos { }
            runCatching { closeFocusRequester.requestFocus() }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        val largeText = isLargeText()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.palette_colors),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(controller.color))
                        .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
                if (!largeText) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        currentHex,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier
                            .weight(1f)
                            .clearAndSetSemantics {
                                contentDescription = "$currentColorLabel $currentHex"
                            }
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (onClose != null) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .focusRequester(closeFocusRequester)
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_clear),
                            contentDescription = stringResource(R.string.action_close),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (largeText) {
                Text(
                    "$currentColorLabel $currentHex",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (selectionCount > 0) {
            Spacer(Modifier.height(6.dp))
            Box(Modifier.padding(horizontal = 16.dp)) {
                Text(
                    stringResource(R.string.palette_selection_hint, selectionCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 12.dp, bottom = 16.dp)
        ) {
        if (controller.recentColors.size > 1) {
            Text(
                stringResource(R.string.palette_recent),
                style = MaterialTheme.typography.titleSmall
            )
            LazyRow(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(controller.recentColors) { _, color ->
                    ColorSwatch(
                        color = color,
                        selected = controller.color == color,
                        modifier = Modifier.size(44.dp),
                        description = "${stringResource(R.string.palette_recent)} · ${hexColor(color)}"
                    ) { selectSwatch(color) }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(8.dp))
        if (isLargeText()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.palette_standard),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (!graphite) {
                    Spacer(Modifier.height(6.dp))
                    PaletteSchemePicker(
                        label = stringResource(R.string.palette_scheme_chip, stringResource(schemeLabel)),
                        description = schemePickerDesc,
                        expanded = schemeMenu,
                        onExpandedChange = { schemeMenu = it },
                        entries = schemeEntries,
                        onSelect = { value ->
                            schemeMenu = false
                            controller.choosePalette(controller.palette.copy(scheme = value))
                        }
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.palette_standard),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (!graphite) {
                    PaletteSchemePicker(
                        label = stringResource(R.string.palette_scheme_chip, stringResource(schemeLabel)),
                        description = schemePickerDesc,
                        expanded = schemeMenu,
                        onExpandedChange = { schemeMenu = it },
                        entries = schemeEntries,
                        onSelect = { value ->
                            schemeMenu = false
                            controller.choosePalette(controller.palette.copy(scheme = value))
                        }
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.palette_family_strip),
            style = MaterialTheme.typography.titleSmall
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(groupNames) { index, name ->
                val selected = familyIndex == index
                val ramp = Palettes.groups[index]
                val swatchColor = Color(ramp[ramp.size / 3])
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = name }
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton
                        ) {
                            familyIndex = index
                            val isGraphite = index == Palettes.groups.lastIndex
                            controller.choosePalette(
                                controller.palette.copy(
                                    hue = index,
                                    scheme = if (isGraphite) {
                                        Palettes.TONES_SCHEME
                                    } else {
                                        controller.palette.scheme
                                    }
                                )
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                },
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                tint = if (swatchColor.luminance() > 0.55f) Color.Black else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
        if (!graphite && scheme != Palettes.TONES_SCHEME) {
            FilterChip(
                selected = withNeutrals,
                onClick = { controller.choosePalette(controller.palette.copy(withNeutrals = !withNeutrals)) },
                label = { Text(stringResource(R.string.palette_include_neutrals)) },
                shape = GeolaceControlShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                leadingIcon = if (withNeutrals) {
                    {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    null
                },
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.palette_shades),
            style = MaterialTheme.typography.titleSmall
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val colWidth = (maxWidth - 24.dp) / 4
            val rows = (shades.size + 3) / 4
            val gridHeight = colWidth * rows.toFloat() +
                8.dp * (rows - 1).coerceAtLeast(0).toFloat() + 16.dp
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.fillMaxWidth().height(gridHeight),
                contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                userScrollEnabled = false
            ) {
                itemsIndexed(shades, key = { _, color -> color }) { index, color ->
                    val description = if (!currentInBase && index == 0) {
                        stringResource(
                            R.string.palette_swatch_description,
                            stringResource(R.string.palette_current_color),
                            stringResource(R.string.palette_custom_title),
                            hexColor(color)
                        )
                    } else {
                        val shadeNumber = index + 1 - if (currentInBase) 0 else 1
                        stringResource(
                            R.string.palette_swatch_description,
                            familyName,
                            stringResource(R.string.palette_shade_number, shadeNumber),
                            hexColor(color)
                        )
                    }
                    ColorSwatch(
                        color = color,
                        selected = controller.color == color,
                        modifier = Modifier.fillMaxWidth(),
                        description = description
                    ) { selectSwatch(color) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(GeolaceControlShape)
                .semantics {
                    contentDescription = customToggleDesc
                    stateDescription = "$currentHex, $customToggleState"
                }
                .clickable {
                    if (!customExpanded) {
                        hsv = FloatArray(3).also {
                            android.graphics.Color.colorToHSV(controller.color, it)
                        }
                    }
                    customExpanded = !customExpanded
                }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.palette_custom_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics {}
            )
            Text(
                currentHex,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clearAndSetSemantics {}
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                painterResource(R.drawable.ic_chevron_down),
                contentDescription = null,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(if (customExpanded) 180f else 0f)
            )
        }
        if (customExpanded) {
            Column(Modifier.padding(top = 6.dp)) {
                Text(
                    stringResource(R.string.palette_custom_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                ColorSlider(
                    label = stringResource(R.string.palette_hue),
                    value = hsv[0],
                    valueRange = 0f..360f,
                    valueText = "${hsv[0].roundToInt()}\u00b0"
                ) { value ->
                    hsv = floatArrayOf(value, hsv[1], hsv[2])
                    controller.chooseColor(
                        android.graphics.Color.HSVToColor(hsv),
                        applyToSelection = false
                    )
                }
                ColorSlider(
                    label = stringResource(R.string.palette_saturation),
                    value = hsv[1],
                    valueRange = 0f..1f,
                    valueText = "${(hsv[1] * 100).roundToInt()}%"
                ) { value ->
                    hsv = floatArrayOf(hsv[0], value, hsv[2])
                    controller.chooseColor(
                        android.graphics.Color.HSVToColor(hsv),
                        applyToSelection = false
                    )
                }
                ColorSlider(
                    label = stringResource(R.string.palette_brightness),
                    value = hsv[2],
                    valueRange = 0f..1f,
                    valueText = "${(hsv[2] * 100).roundToInt()}%"
                ) { value ->
                    hsv = floatArrayOf(hsv[0], hsv[1], value)
                    controller.chooseColor(
                        android.graphics.Color.HSVToColor(hsv),
                        applyToSelection = false
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.palette_tones),
                    style = MaterialTheme.typography.titleSmall
                )
                LazyRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(Palettes.tonalScale(hsv[0], hsv[1])) { index, color ->
                        ColorSwatch(
                            color = color,
                            selected = controller.color == color,
                            modifier = Modifier.size(44.dp),
                            description = stringResource(
                                R.string.palette_swatch_description,
                                stringResource(R.string.palette_tones),
                                stringResource(R.string.palette_shade_number, index + 1),
                                hexColor(color)
                            )
                        ) {
                            selectSwatch(color, applyToSelection = false)
                        }
                    }
                }
                if (selectionCount > 0) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { controller.applyCurrentColorToSelection() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.palette_apply_to_selection))
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ColorSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.width(66.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = geolaceSliderColors(),
            modifier = Modifier.weight(1f)
        )
        Text(
            valueText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(42.dp)
        )
    }
}

@Composable
private fun ColorSwatch(
    color: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    description: String = hexColor(color),
    onClick: () -> Unit
) {
    val swatch = Color(color)
    val shape = GeolaceControlShape
    val selectedState = stringResource(R.string.palette_swatch_selected)
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(swatch)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                },
                shape = shape
            )
            .semantics {
                contentDescription = description
                this.selected = selected
                if (selected) stateDescription = selectedState
            }
            .clickable(role = Role.Button) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = if (swatch.luminance() > 0.55f) Color.Black else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun hexColor(argb: Int): String = String.format(Locale.US, "#%06X", argb and 0xFFFFFF)

private suspend fun writeBytes(context: Context, uri: Uri, bytes: ByteArray, @StringRes successRes: Int) {
    val ok = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("Cannot open output")
        }.isSuccess
    }
    Toast.makeText(
        context,
        if (ok) context.getString(successRes) else context.getString(R.string.error_write_file),
        Toast.LENGTH_SHORT
    ).show()
}

private fun safeTitle(context: Context, title: String, extension: String): String {
    val cleaned = title.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { context.getString(R.string.drawing_file_fallback) }
    return "$cleaned.$extension"
}

@Composable
private fun inkTypeLabel(type: InkSegmentType): String = when (type) {
    InkSegmentType.LINE -> stringResource(R.string.ink_line)
    InkSegmentType.ARC_C -> stringResource(R.string.ink_arc)
    InkSegmentType.ARC_R -> stringResource(R.string.ink_arc_reverse)
    InkSegmentType.ARC_C_FULL -> stringResource(R.string.ink_arc_full)
    InkSegmentType.ARC_R_FULL -> stringResource(R.string.ink_full_reverse)
    InkSegmentType.BEZIER -> stringResource(R.string.ink_curve)
    InkSegmentType.CLOSE -> stringResource(R.string.ink_close)
}

@Composable
private fun inkMirrorLabel(mirrorStyle: Int): String = when (mirrorStyle) {
    1 -> stringResource(R.string.mirror_x)
    2 -> stringResource(R.string.mirror_y)
    3 -> stringResource(R.string.mirror_both)
    else -> stringResource(R.string.mirror_none)
}

@Composable
private fun inkCapLabel(cap: InkLineCap): String = when (cap) {
    InkLineCap.BUTT -> stringResource(R.string.ink_cap_butt)
    InkLineCap.ROUND -> stringResource(R.string.ink_cap_round)
    InkLineCap.SQUARE -> stringResource(R.string.ink_cap_square)
}

@Composable
private fun inkJoinLabel(join: InkLineJoin): String = when (join) {
    InkLineJoin.MITER -> stringResource(R.string.ink_join_miter)
    InkLineJoin.ROUND -> stringResource(R.string.ink_join_round)
    InkLineJoin.BEVEL -> stringResource(R.string.ink_join_bevel)
}
