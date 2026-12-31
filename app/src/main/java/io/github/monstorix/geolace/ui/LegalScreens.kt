package io.github.monstorix.geolace.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.monstorix.geolace.R
import java.util.Locale

private data class LicenseEntry(
    val title: String,
    val year: Int,
    val holder: String,
    val apache: Boolean
)

private val licenseEntries = listOf(
    LicenseEntry("AndroidX and Jetpack Compose", 2024, "The Android Open Source Project", apache = true),
    LicenseEntry("Kotlin", 2016, "JetBrains s.r.o.", apache = true),
    LicenseEntry("Gson", 2008, "Google Inc.", apache = true),
    LicenseEntry("Dotgrid", 2017, "Hundredrabbits", apache = false)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf<LicenseEntry?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.licenses_title),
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
                }
            )
        }
    ) { padding ->
        CenteredContentFrame(Modifier.padding(padding), maxWidth = ReadingMaxWidth) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
            ) {
            Text(
                stringResource(R.string.licenses_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            licenseEntries.forEach { entry ->
                Card(
                    onClick = { selected = entry },
                    modifier = Modifier.fillMaxWidth(),
                    shape = GeolaceCardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                entry.title,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                stringResource(
                                    R.string.license_line,
                                    stringResource(if (entry.apache) R.string.license_apache else R.string.license_mit),
                                    entry.year,
                                    entry.holder
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            painterResource(R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.mirrorInRtl()
                        )
                    }
                }
            }
            }
        }
    }

    selected?.let { entry ->
        val template = remember(entry) {
            context.resources.openRawResource(
                if (entry.apache) R.raw.license_apache else R.raw.license_mit
            ).bufferedReader().use { it.readText() }
        }
        val body = remember(entry) {
            String.format(Locale.US, template, entry.year, entry.holder)
        }
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(entry.title) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(body, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { selected = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.privacy_title),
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
                }
            )
        }
    ) { padding ->
        CenteredContentFrame(Modifier.padding(padding), maxWidth = ReadingMaxWidth) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(PaddingValues(horizontal = 20.dp, vertical = 16.dp)),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp)
            ) {
            Text(
                stringResource(R.string.privacy_updated),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PrivacySection(
                stringResource(R.string.privacy_storage_title),
                stringResource(R.string.privacy_storage_body)
            )
            PrivacySection(
                stringResource(R.string.privacy_capture_title),
                stringResource(R.string.privacy_capture_body)
            )
            PrivacySection(
                stringResource(R.string.privacy_network_title),
                stringResource(R.string.privacy_network_body)
            )
            PrivacySection(
                stringResource(R.string.privacy_permissions_title),
                stringResource(R.string.privacy_permissions_body)
            )
            }
        }
    }
}

@Composable
private fun PrivacySection(title: String, body: String) {
    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
