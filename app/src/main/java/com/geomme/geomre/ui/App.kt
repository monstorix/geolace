package com.geomme.geomre.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.geomme.geomre.data.DrawingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    data class Editor(val id: String) : Screen
    data object Tutorials : Screen
    data object Sample : Screen
    data object About : Screen
}

@Composable
fun GeommeApp(
    repository: DrawingRepository,
    incomingUri: Uri?,
    onIncomingConsumed: () -> Unit
) {
    val context = LocalContext.current
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var homeRefresh by remember { mutableStateOf(0) }

    BackHandler(enabled = screen != Screen.Home) {
        if (screen is Screen.Editor) homeRefresh++
        screen = Screen.Home
    }

    LaunchedEffect(incomingUri) {
        val uri = incomingUri ?: return@LaunchedEffect
        val imported = withContext(Dispatchers.IO) {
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
        if (imported != null) {
            homeRefresh++
            screen = Screen.Editor(imported.id)
        } else {
            Toast.makeText(context, "Could not import drawing", Toast.LENGTH_LONG).show()
        }
        onIncomingConsumed()
    }

    when (val current = screen) {
        Screen.Home -> HomeScreen(
            repository = repository,
            refreshKey = homeRefresh,
            openEditor = { screen = Screen.Editor(it) },
            openTutorials = { screen = Screen.Tutorials },
            openSample = { screen = Screen.Sample },
            openAbout = { screen = Screen.About },
            onChanged = { homeRefresh++ }
        )
        is Screen.Editor -> EditorScreen(
            repository = repository,
            id = current.id,
            onBack = {
                homeRefresh++
                screen = Screen.Home
            }
        )
        Screen.Tutorials -> TutorialsScreen(onBack = { screen = Screen.Home })
        Screen.Sample -> SampleScreen(onBack = { screen = Screen.Home })
        Screen.About -> AboutScreen(onBack = { screen = Screen.Home })
    }
}
