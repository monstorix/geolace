package io.github.monstorix.geolace.ui

import android.text.format.DateFormat
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.monstorix.geolace.R
import io.github.monstorix.geolace.data.DrawingMeta
import io.github.monstorix.geolace.data.DrawingRepository
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.io.GmmFormatException
import io.github.monstorix.geolace.model.InkLineCap
import io.github.monstorix.geolace.model.InkLineJoin
import io.github.monstorix.geolace.model.DrawingFile
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.render.InkRenderer
import io.github.monstorix.geolace.render.ShapeRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: DrawingRepository,
    refreshKey: Int,
    openEditor: (String) -> Unit,
    openTutorials: () -> Unit,
    openSample: () -> Unit,
    openSettings: () -> Unit,
    openTrash: () -> Unit,
    onChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<DrawingMeta>?>(null) }
    var renameTarget by remember { mutableStateOf<DrawingMeta?>(null) }
    var renameText by remember { mutableStateOf("") }
    var homeMenuOpen by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    fun reload() {
        scope.launch {
            items = withContext(Dispatchers.IO) {
                repository.list()
            }
        }
    }

    LaunchedEffect(refreshKey) { reload() }

    fun moveToTrash(meta: DrawingMeta) {
        scope.launch {
            withContext(Dispatchers.IO) { repository.archive(meta.id) }
            reload()
            onChanged()
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.file_moved_to_trash),
                actionLabel = context.getString(R.string.action_undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                withContext(Dispatchers.IO) { repository.restore(meta.id) }
                reload()
                onChanged()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val name = uri.lastPathSegment
                        ?.substringAfterLast('/')
                        ?.substringBeforeLast('.')
                        ?.ifBlank { context.getString(R.string.title_imported) } ?: context.getString(R.string.title_imported)
                    val text = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error(context.getString(R.string.error_cannot_open_file))
                    repository.importText(text, name)
                }
            }
            val meta = result.getOrNull()
            if (meta != null) {
                reload()
                openEditor(meta.id)
            } else {
                val message = if (result.exceptionOrNull() is GmmFormatException) {
                    R.string.toast_import_invalid
                } else {
                    R.string.toast_could_not_import
                }
                Toast.makeText(context, context.getString(message), Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    Box {
                        IconButton(onClick = { homeMenuOpen = true }) {
                            Icon(
                                painterResource(R.drawable.ic_more),
                                contentDescription = stringResource(R.string.cd_home_options)
                            )
                        }
                        DropdownMenu(
                            expanded = homeMenuOpen,
                            onDismissRequest = { homeMenuOpen = false }
                        ) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(painterResource(R.drawable.ic_folder), contentDescription = null) },
                                text = { Text(stringResource(R.string.import_drawing)) },
                                onClick = {
                                    homeMenuOpen = false
                                    importLauncher.launch(arrayOf("*/*"))
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
                                text = { Text(stringResource(R.string.cd_trash)) },
                                onClick = {
                                    homeMenuOpen = false
                                    openTrash()
                                }
                            )
                        }
                    }
                    IconButton(onClick = openSettings) {
                        Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.cd_settings))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    scope.launch {
                        val meta = withContext(Dispatchers.IO) { repository.create(context.getString(R.string.untitled)) }
                        openEditor(meta.id)
                    }
                },
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.new_drawing)) },
                shape = GeolaceCardShape,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    ) { padding ->
        CenteredContentFrame(Modifier.padding(padding), maxWidth = GalleryMaxWidth) {
            val list = items
            when {
                list == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                list.isEmpty() -> EmptyHome(
                    modifier = Modifier.align(Alignment.Center).fillMaxSize().padding(bottom = 88.dp),
                    onImport = { importLauncher.launch(arrayOf("*/*")) },
                    onTutorials = openTutorials,
                    onSample = openSample
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.your_drawings),
                                style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ) {
                                Text(
                                    list.size.toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    item {
                        LearnStrip(
                            onTutorials = openTutorials,
                            onSample = openSample,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    items(list, key = { it.id }) { meta ->
                        DrawingCard(
                            meta = meta,
                            repository = repository,
                            onClick = { openEditor(meta.id) },
                            onRename = {
                                renameTarget = meta
                                renameText = meta.title
                            },
                            onDuplicate = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { repository.duplicate(meta.id) }
                                    reload()
                                }
                            },
                            onDelete = { moveToTrash(meta) }
                        )
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.rename_drawing)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val t = target
                    renameTarget = null
                    scope.launch {
                        withContext(Dispatchers.IO) { repository.rename(t.id, renameText) }
                        reload()
                        onChanged()
                    }
                }) { Text(stringResource(R.string.action_rename)) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

}

@Composable
private fun EmptyHome(
    modifier: Modifier = Modifier,
    onImport: () -> Unit,
    onTutorials: () -> Unit,
    onSample: () -> Unit
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(84.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_ink), contentDescription = null, modifier = Modifier.size(36.dp))
            }
        }
        Text(
            stringResource(R.string.empty_home_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Text(
            stringResource(R.string.empty_home_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        FilledTonalButton(
            onClick = onImport,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Icon(painterResource(R.drawable.ic_folder), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.import_drawing))
        }
        Spacer(Modifier.height(4.dp))
        LearnStrip(onTutorials = onTutorials, onSample = onSample)
    }
}

@Composable
private fun LearnStrip(
    onTutorials: () -> Unit,
    onSample: () -> Unit,
    modifier: Modifier = Modifier
) {
    val largeText = isLargeText()
    val tutorials: @Composable (Modifier) -> Unit = { itemModifier ->
        LearnButton(
            iconRes = R.drawable.ic_play,
            label = stringResource(R.string.tutorials_title),
            description = stringResource(R.string.cd_tutorials),
            onClick = onTutorials,
            modifier = itemModifier
        )
    }
    val sample: @Composable (Modifier) -> Unit = { itemModifier ->
        LearnButton(
            iconRes = R.drawable.ic_image,
            label = stringResource(R.string.sample_entry),
            description = stringResource(R.string.cd_sample_drawing),
            onClick = onSample,
            modifier = itemModifier
        )
    }
    if (largeText) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tutorials(Modifier.fillMaxWidth())
            sample(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tutorials(Modifier.weight(1f))
            sample(Modifier.weight(1f))
        }
    }
}

@Composable
private fun LearnButton(
    iconRes: Int,
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = GeolaceControlShape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(painterResource(iconRes), contentDescription = description, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = if (isLargeText()) 2 else 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DrawingCard(
    meta: DrawingMeta,
    repository: DrawingRepository,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = GeolaceCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DrawingThumbnail(
                repository = repository,
                id = meta.id,
                modifier = Modifier.size(88.dp).clip(GeolaceMediaShape)
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    meta.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.edited_at, formatRelativeDate(context, meta.editedAt)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        painterResource(R.drawable.ic_more),
                        contentDescription = stringResource(R.string.cd_drawing_options, meta.title)
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(painterResource(R.drawable.ic_edit), contentDescription = null) },
                        text = { Text(stringResource(R.string.action_rename)) },
                        onClick = { menuOpen = false; onRename() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(painterResource(R.drawable.ic_duplicate), contentDescription = null) },
                        text = { Text(stringResource(R.string.duplicate)) },
                        onClick = { menuOpen = false; onDuplicate() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
                        text = { Text(stringResource(R.string.move_to_trash)) },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
fun DrawingThumbnail(
    repository: DrawingRepository,
    id: String,
    modifier: Modifier = Modifier
) {
    val file by produceState<DrawingFile?>(initialValue = null, repository, id) {
        value = withContext(Dispatchers.IO) { repository.load(id) }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        val drawing = file
        if (drawing != null) {
            val hasContent = drawing.shapes.any { !it.deleted }
            if (!hasContent) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val dotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    Canvas(Modifier.size(32.dp)) {
                        val radius = 1.3.dp.toPx()
                        val step = size.width / 3f
                        for (column in 0..2) {
                            for (row in 0..2) {
                                drawCircle(
                                    color = dotColor,
                                    radius = radius,
                                    center = Offset(
                                        x = step * (column + 0.5f),
                                        y = step * (row + 0.5f)
                                    )
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.home_blank_thumbnail),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else Canvas(Modifier.fillMaxSize()) {
                drawRect(Color(drawing.bgColor))
                val bounds = GeoMath.bounds(drawing.shapes) ?: return@Canvas
                val fit = GeoMath.fitCamera(bounds, size.width / size.height)
                val s = size.height / (2f * fit.third)
                translate(left = size.width / 2f, top = size.height / 2f) {
                    scale(scaleX = s, scaleY = -s, pivot = Offset.Zero) {
                        translate(left = -fit.first, top = -fit.second) {
                            drawing.shapes.forEach { shape ->
                                if (!shape.deleted) {
                                    val path = ShapeRenderer.composePath(shape)
                                    val stroke = shape.stroke
                                    if (shape.shapeType == ShapeType.STROKE && stroke != null) {
                                        val style = stroke.style
                                        if (InkRules.isFilled(stroke)) drawPath(path, Color(style.color))
                                        drawPath(
                                            path,
                                            Color(style.color),
                                            style = Stroke(
                                                width = InkRules.previewThickness(style.thickness, s),
                                                cap = InkRenderer.composeCap(style.lineCap),
                                                join = InkRenderer.composeJoin(style.lineJoin)
                                            )
                                        )
                                    } else {
                                        val color = Color(shape.color)
                                        if (shape.fill) {
                                            drawPath(path, color)
                                        } else {
                                            drawPath(
                                                path,
                                                color,
                                                style = Stroke(
                                                    width = InkRules.previewThickness(
                                                        shape.outlineThickness,
                                                        s
                                                    ),
                                                    cap = InkRenderer.composeCap(InkLineCap.ROUND),
                                                    join = InkRenderer.composeJoin(InkLineJoin.ROUND)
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
    }
}

internal fun formatRelativeDate(context: android.content.Context, timestamp: Long): String {
    val now = System.currentTimeMillis()
    val time = DateFormat.getTimeFormat(context).format(Date(timestamp))
    return when {
        now - timestamp in 0 until DateUtils.MINUTE_IN_MILLIS ->
            context.getString(R.string.just_now)
        DateUtils.isToday(timestamp) ->
            context.getString(R.string.today_at, time)
        DateUtils.isToday(timestamp + DateUtils.DAY_IN_MILLIS) ->
            context.getString(R.string.yesterday_at, time)
        else ->
            "${DateFormat.getMediumDateFormat(context).format(Date(timestamp))} $time"
    }
}
