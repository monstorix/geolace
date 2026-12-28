package io.github.monstorix.geolace.ui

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
import io.github.monstorix.geolace.R
import io.github.monstorix.geolace.data.DrawingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    data class Editor(val id: String) : Screen
    data object Tutorials : Screen
    data object Sample : Screen
    data object About : Screen
    data object Trash : Screen
    data object Licenses : Screen
    data object Privacy : Screen
}

@Composable
fun GeolaceApp(
    repository: DrawingRepository,
    incomingUri: Uri?,
    onIncomingConsumed: () -> Unit
) {
    val context = LocalContext.current
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var homeRefresh by remember { mutableStateOf(0) }

    BackHandler(enabled = screen != Screen.Home) {
        when (screen) {
            Screen.Licenses, Screen.Privacy -> screen = Screen.About
            is Screen.Editor -> {
                homeRefresh++
                screen = Screen.Home
            }
            else -> screen = Screen.Home
        }
    }

    LaunchedEffect(incomingUri) {
        val uri = incomingUri ?: return@LaunchedEffect
        val imported = withContext(Dispatchers.IO) {
            runCatching {
                val name = uri.lastPathSegment
                    ?.substringAfterLast('/')
                    ?.substringBeforeLast('.')
                    ?.ifBlank { context.getString(R.string.title_imported) } ?: context.getString(R.string.title_imported)
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error(context.getString(R.string.error_cannot_open_file))
                repository.importText(text, name)
            }.getOrNull()
        }
        if (imported != null) {
            homeRefresh++
            screen = Screen.Editor(imported.id)
        } else {
            Toast.makeText(context, context.getString(R.string.toast_could_not_import), Toast.LENGTH_LONG).show()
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
            openTrash = { screen = Screen.Trash },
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
        Screen.About -> AboutScreen(
            onBack = { screen = Screen.Home },
            onLicenses = { screen = Screen.Licenses },
            onPrivacy = { screen = Screen.Privacy }
        )
        Screen.Trash -> TrashScreen(
            repository = repository,
            onBack = {
                homeRefresh++
                screen = Screen.Home
            },
            onChanged = { homeRefresh++ }
        )
        Screen.Licenses -> LicensesScreen(onBack = { screen = Screen.About })
        Screen.Privacy -> PrivacyScreen(onBack = { screen = Screen.About })
    }
}
