package io.github.monstorix.geolace.ui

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    repository: DrawingRepository,
    onBack: () -> Unit,
    onChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var items by remember { mutableStateOf<List<DrawingMeta>?>(null) }
    var deleteTarget by remember { mutableStateOf<DrawingMeta?>(null) }
    var emptyConfirm by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch {
            items = withContext(Dispatchers.IO) { repository.trash() }
        }
    }

    LaunchedEffect(Unit) { reload() }

    fun restore(meta: DrawingMeta) {
        scope.launch {
            items = withContext(Dispatchers.IO) {
                repository.restore(meta.id)
                repository.trash()
            }
            onChanged()
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.file_restored),
                actionLabel = context.getString(R.string.action_undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                items = withContext(Dispatchers.IO) {
                    repository.archive(meta.id)
                    repository.trash()
                }
                onChanged()
            }
        }
    }

    fun deleteForever(meta: DrawingMeta) {
        scope.launch {
            items = withContext(Dispatchers.IO) {
                repository.delete(meta.id)
                repository.trash()
            }
            onChanged()
            snackbarHostState.showSnackbar(context.getString(R.string.file_deleted_permanently))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.trash_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.cd_back),
                            modifier = Modifier.mirrorInRtl()
                        )
                    }
                },
                actions = {
                    if (!items.isNullOrEmpty()) {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(
                                    painterResource(R.drawable.ic_more),
                                    contentDescription = stringResource(R.string.cd_trash_options)
                                )
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            painterResource(R.drawable.ic_delete),
                                            contentDescription = null
                                        )
                                    },
                                    text = { Text(stringResource(R.string.empty_trash)) },
                                    onClick = {
                                        menuOpen = false
                                        emptyConfirm = true
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        CenteredContentFrame(Modifier.padding(padding), maxWidth = GalleryMaxWidth) {
            val list = items
            when {
                list == null -> Box(
                    modifier = Modifier.align(Alignment.Center).fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ThumbnailDots(Modifier.size(28.dp))
                }
                list.isEmpty() -> EmptyTrash(
                    modifier = Modifier.align(Alignment.Center),
                    onBack = onBack
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            if (list.size == 1) stringResource(R.string.trash_count_one) else stringResource(R.string.trash_count_many, list.size),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }
                    items(list, key = { it.id }) { meta ->
                        TrashCard(
                            meta = meta,
                            repository = repository,
                            onRestore = { restore(meta) },
                            onDelete = { deleteTarget = meta }
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.delete_drawing_title)) },
            text = {
                Text(stringResource(R.string.delete_drawing_body, target.title))
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    deleteForever(target)
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    if (emptyConfirm) {
        AlertDialog(
            onDismissRequest = { emptyConfirm = false },
            title = { Text(stringResource(R.string.empty_trash_title)) },
            text = {
                Text(stringResource(R.string.empty_trash_body))
            },
            confirmButton = {
                TextButton(onClick = {
                    emptyConfirm = false
                    scope.launch {
                        items = withContext(Dispatchers.IO) {
                            repository.emptyTrash()
                            repository.trash()
                        }
                        onChanged()
                        snackbarHostState.showSnackbar(context.getString(R.string.trash_emptied))
                    }
                }) { Text(stringResource(R.string.empty_trash)) }
            },
            dismissButton = { TextButton(onClick = { emptyConfirm = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

@Composable
private fun EmptyTrash(modifier: Modifier = Modifier, onBack: () -> Unit) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(96.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = null, modifier = Modifier.size(40.dp))
            }
        }
        Text(
            stringResource(R.string.trash_empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Text(
            stringResource(R.string.trash_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        FilledTonalButton(
            onClick = onBack,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        ) {
            Text(stringResource(R.string.trash_back_home))
        }
    }
}

@Composable
private fun TrashCard(
    meta: DrawingMeta,
    repository: DrawingRepository,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    Card(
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
                version = meta.editedAt,
                modifier = Modifier.size(80.dp).clip(GeolaceMediaShape)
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
                    stringResource(
                        R.string.deleted_at,
                        formatRelativeDate(
                            context,
                            if (meta.archivedAt > 0L) meta.archivedAt else meta.editedAt
                        )
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRestore) {
                Icon(
                    painterResource(R.drawable.ic_undo),
                    contentDescription = stringResource(R.string.action_restore),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.mirrorInRtl()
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
                        leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
                        text = { Text(stringResource(R.string.action_delete)) },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}
