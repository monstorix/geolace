package io.github.monstorix.geolace.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.monstorix.geolace.R
import io.github.monstorix.geolace.data.AppSettings
import io.github.monstorix.geolace.data.AppearanceMode
import io.github.monstorix.geolace.data.OneHandedMode
import io.github.monstorix.geolace.data.ThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onChange: (AppSettings) -> Unit,
    onAbout: () -> Unit,
    onReplayWelcome: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.cd_back),
                            modifier = Modifier.mirrorInRtl()
                        )
                    }
                }
            )
        }
    ) { padding ->
        CenteredContentFrame(Modifier.padding(padding), maxWidth = ReadingMaxWidth) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            SettingsCard {
                Text(stringResource(R.string.settings_appearance), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.labelLarge)
                AdaptiveChoiceRow(
                    options = ThemeMode.entries.map { it to stringResource(themeLabel(it)) },
                    selected = settings.themeMode,
                    onSelect = { onChange(settings.copy(themeMode = it)) }
                )
                Text(stringResource(R.string.settings_appearance_colors), style = MaterialTheme.typography.labelLarge)
                AdaptiveChoiceRow(
                    options = AppearanceMode.entries.map { it to stringResource(appearanceLabel(it)) },
                    selected = settings.appearanceMode,
                    onSelect = { onChange(settings.copy(appearanceMode = it)) }
                )
                Text(
                    stringResource(R.string.settings_appearance_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SettingsCard {
                Text(stringResource(R.string.settings_drawing), style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_default_width), Modifier.weight(1f))
                    Text(
                        stringResource(
                            R.string.settings_default_width_value,
                            settings.defaultInkThickness.roundToInt()
                        )
                    )
                }
                Slider(
                    value = settings.defaultInkThickness.coerceIn(1f, 100f),
                    onValueChange = {
                        onChange(settings.copy(defaultInkThickness = it.roundToInt().toFloat()))
                    },
                    valueRange = 1f..100f,
                    colors = geolaceSliderColors()
                )
                Text(stringResource(R.string.settings_default_closed), style = MaterialTheme.typography.labelLarge)
                AdaptiveChoiceRow(
                    options = listOf(
                        true to stringResource(R.string.fill_mode_filled),
                        false to stringResource(R.string.fill_mode_outline)
                    ),
                    selected = settings.defaultClosedFilled,
                    onSelect = { onChange(settings.copy(defaultClosedFilled = it)) }
                )
                Text(
                    stringResource(R.string.settings_default_closed_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SettingsCard {
                Text(stringResource(R.string.settings_editor), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.settings_one_handed), style = MaterialTheme.typography.labelLarge)
                AdaptiveChoiceRow(
                    options = OneHandedMode.entries.map { it to stringResource(oneHandedLabel(it)) },
                    selected = settings.oneHandedMode,
                    onSelect = { onChange(settings.copy(oneHandedMode = it)) }
                )
                Text(
                    stringResource(R.string.settings_one_handed_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.settings_toolbar_show),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            stringResource(R.string.settings_toolbar_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = settings.showToolbar,
                        onCheckedChange = { onChange(settings.copy(showToolbar = it)) }
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = GeolaceCardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column {
                    SettingsLink(
                        icon = R.drawable.ic_info,
                        label = stringResource(R.string.settings_about),
                        onClick = onAbout
                    )
                    SettingsLink(
                        icon = R.drawable.ic_play,
                        label = stringResource(R.string.settings_show_welcome),
                        onClick = onReplayWelcome
                    )
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> AdaptiveChoiceRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    if (isLargeText()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (value, label) ->
                FilterChip(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    label = { Text(label, maxLines = 2) },
                    shape = GeolaceControlShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }
    } else {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, (value, label) ->
                SegmentedButton(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    colors = geolaceSegmentColors()
                ) {
                    Text(label, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GeolaceCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsLink(icon: Int, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.mirrorInRtl()
        )
    }
}

private fun themeLabel(mode: ThemeMode): Int = when (mode) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
}

private fun appearanceLabel(mode: AppearanceMode): Int = when (mode) {
    AppearanceMode.BRAND -> R.string.settings_appearance_brand
    AppearanceMode.SYSTEM -> R.string.settings_appearance_system
}

private fun oneHandedLabel(mode: OneHandedMode): Int = when (mode) {
    OneHandedMode.OFF -> R.string.settings_one_handed_off
    OneHandedMode.LEFT -> R.string.settings_one_handed_left
    OneHandedMode.RIGHT -> R.string.settings_one_handed_right
}
