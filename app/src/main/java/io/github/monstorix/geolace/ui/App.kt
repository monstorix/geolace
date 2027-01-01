package io.github.monstorix.geolace.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.monstorix.geolace.R
import io.github.monstorix.geolace.data.AppSettings
import io.github.monstorix.geolace.data.DrawingRepository
import io.github.monstorix.geolace.io.GmmFormatException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
    data object Settings : Screen
    data object Welcome : Screen
}

@Composable
fun GeolaceApp(
    repository: DrawingRepository,
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    incomingUri: Uri?,
    onIncomingConsumed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var screen by remember {
        mutableStateOf<Screen>(if (settings.welcomeCompleted) Screen.Home else Screen.Welcome)
    }
    var homeRefresh by remember { mutableStateOf(0) }
    var sampleCopying by remember { mutableStateOf(false) }

    // Editor owns its own back handling (camera mode, palette, pristine discard).
    BackHandler(enabled = screen != Screen.Home && screen != Screen.Welcome && screen !is Screen.Editor) {
        when (screen) {
            Screen.Licenses, Screen.Privacy -> screen = Screen.About
            Screen.About -> screen = Screen.Settings
            else -> screen = Screen.Home
        }
    }

    LaunchedEffect(incomingUri) {
        val uri = incomingUri ?: return@LaunchedEffect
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
        val imported = result.getOrNull()
        if (imported != null) {
            homeRefresh++
            screen = Screen.Editor(imported.id)
        } else {
            val message = if (result.exceptionOrNull() is GmmFormatException) {
                R.string.toast_import_invalid
            } else {
                R.string.toast_could_not_import
            }
            Toast.makeText(context, context.getString(message), Toast.LENGTH_LONG).show()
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
            openSettings = { screen = Screen.Settings },
            openTrash = { screen = Screen.Trash },
            onChanged = { homeRefresh++ }
        )
        is Screen.Editor -> EditorScreen(
            repository = repository,
            id = current.id,
            settings = settings,
            onSettingsChange = onSettingsChange,
            onBack = {
                homeRefresh++
                screen = Screen.Home
            }
        )
        Screen.Tutorials -> TutorialsScreen(onBack = { screen = Screen.Home })
        Screen.Sample -> SampleScreen(
            onBack = { screen = Screen.Home },
            copying = sampleCopying,
            onCopyToEditor = { drawing ->
                if (!sampleCopying) {
                    sampleCopying = true
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    repository.create(
                                        context.getString(
                                            R.string.sample_copy_title,
                                            context.getString(R.string.sample_title)
                                        ),
                                        drawing
                                    )
                                }
                            }
                            val created = result.getOrNull()
                            if (created != null) {
                                homeRefresh++
                                screen = Screen.Editor(created.id)
                            } else {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.sample_copy_failed),
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        } finally {
                            sampleCopying = false
                        }
                    }
                }
            }
        )
        Screen.About -> AboutScreen(
            onBack = { screen = Screen.Settings },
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
        Screen.Settings -> SettingsScreen(
            settings = settings,
            onBack = { screen = Screen.Home },
            onChange = onSettingsChange,
            onAbout = { screen = Screen.About },
            onReplayWelcome = { screen = Screen.Welcome }
        )
        Screen.Welcome -> WelcomeScreen(
            onStart = {
                if (!settings.welcomeCompleted) {
                    onSettingsChange(settings.copy(welcomeCompleted = true))
                }
                scope.launch {
                    val meta = withContext(Dispatchers.IO) {
                        repository.create(context.getString(R.string.untitled))
                    }
                    screen = Screen.Editor(meta.id)
                }
            }
        )
        Screen.Licenses -> LicensesScreen(onBack = { screen = Screen.About })
        Screen.Privacy -> PrivacyScreen(onBack = { screen = Screen.About })
    }
}
