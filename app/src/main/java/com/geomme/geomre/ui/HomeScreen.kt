package com.geomme.geomre.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geomme.geomre.data.DrawingMeta
import com.geomme.geomre.data.DrawingRepository
import com.geomme.geomre.geometry.GeoMath
import com.geomme.geomre.model.DrawingFile
import com.geomme.geomre.render.ShapeRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: DrawingRepository,
    refreshKey: Int,
    openEditor: (String) -> Unit,
    openTutorials: () -> Unit,
    openAbout: () -> Unit,
    onChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<DrawingMeta>?>(null) }
    var renameTarget by remember { mutableStateOf<DrawingMeta?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<DrawingMeta?>(null) }

    fun reload() {
        scope.launch {
            items = withContext(Dispatchers.IO) {
                repository.ensureSeed()
                repository.list()
            }
        }
    }

    LaunchedEffect(refreshKey) { reload() }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val meta = withContext(Dispatchers.IO) {
                runCatching {
                    val name = uri.lastPathSegment
                        ?.substringAfterLast('/')
                        ?.substringBeforeLast('.')
                        ?.ifBlank { "Imported" } ?: "Imported"
                    val text = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Cannot open file")
                    repository.importText(text, name)
                }.getOrNull()
            }
            if (meta != null) {
                reload()
                openEditor(meta.id)
            } else {
                Toast.makeText(context, "Could not import drawing", Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("GeommeRE") },
                actions = {
                    TextButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                        Text("Import")
                    }
                    IconButton(onClick = openTutorials) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Tutorials")
                    }
                    IconButton(onClick = openAbout) {
                        Icon(Icons.Default.Info, contentDescription = "About")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    scope.launch {
                        val meta = withContext(Dispatchers.IO) { repository.create("Untitled") }
                        openEditor(meta.id)
                    }
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("New drawing") }
            )
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            val list = items
            when {
                list == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                list.isEmpty() -> Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No drawings yet")
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                        Text("Import a .gmm file")
                    }
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                            onDelete = { deleteTarget = meta }
                        )
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename drawing") },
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
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete drawing?") },
            text = { Text("\"${target.title}\" will be removed from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    scope.launch {
                        withContext(Dispatchers.IO) { repository.delete(target.id) }
                        reload()
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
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
    var menuOpen by remember { mutableStateOf(false) }
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DrawingThumbnail(
                repository = repository,
                id = meta.id,
                modifier = Modifier.size(84.dp).clip(RoundedCornerShape(8.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(meta.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Edited " + formatDate(meta.editedAt),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        onClick = { menuOpen = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        onClick = { menuOpen = false; onDuplicate() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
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
    Box(modifier.background(Color(0xFFE6E8EB))) {
        val drawing = file
        if (drawing != null) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Color(drawing.bgColor))
                val bounds = GeoMath.bounds(drawing.shapes) ?: return@Canvas
                val fit = GeoMath.fitCamera(bounds, size.width / size.height)
                val s = size.height / (2f * fit.third)
                translate(left = size.width / 2f, top = size.height / 2f) {
                    scale(scaleX = s, scaleY = -s, pivot = Offset.Zero) {
                        translate(left = -fit.first, top = -fit.second) {
                            drawing.shapes.forEach { shape ->
                                if (!shape.deleted) {
                                    drawPath(ShapeRenderer.composePath(shape), Color(shape.color))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDate(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))
