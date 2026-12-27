package com.geomme.geomre.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geomme.geomre.R
import java.util.Locale

private data class LicenseEntry(
    val title: String,
    val year: Int,
    val holder: String,
    val apache: Boolean
)

private val licenseEntries = listOf(
    LicenseEntry("CursorRecyclerAdapter", 2015, "ARNAUD FRUGIER", apache = false),
    LicenseEntry("Picasso", 2013, "Square, Inc", apache = true),
    LicenseEntry("google-gson", 2008, "Google Inc", apache = true),
    LicenseEntry("PNGJ", 2013, "Hernan J. González", apache = true),
    LicenseEntry("AndroidX and Jetpack Compose", 2024, "The Android Open Source Project", apache = true),
    LicenseEntry("Kotlin", 2016, "JetBrains s.r.o.", apache = true)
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
                        "Open source licenses",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "License details for the open source software used by GeommeRE.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            licenseEntries.forEach { entry ->
                ElevatedCard(
                    onClick = { selected = entry },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text(
                            entry.title,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            (if (entry.apache) "Apache License 2.0" else "MIT License") +
                                " · ${entry.year} ${entry.holder}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                TextButton(onClick = { selected = null }) { Text("Close") }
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
                        "Privacy Policy",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(PaddingValues(horizontal = 20.dp, vertical = 16.dp)),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
        ) {
            PrivacySection(
                "Local-first drawings",
                "GeommeRE keeps your drawings in the app's private storage. Importing, " +
                    "editing, exporting and sharing only touch the files you choose."
            )
            PrivacySection(
                "Camera-mode screenshots",
                "When you long-press the background and use the camera button, the " +
                    "rendered canvas is saved as a PNG in Pictures/Geomme on this device."
            )
            PrivacySection(
                "No analytics or network features",
                "This rewrite does not include Google Analytics, crash reporting, " +
                    "advertising or network access. The original Geomme app sent crash " +
                    "and usage reports through Google Analytics; that behaviour is removed."
            )
            PrivacySection(
                "Original privacy policy",
                "The original app's privacy policy was published at " +
                    "http://www.geomme.com/privacy.html. GeommeRE does not load that page."
            )
        }
    }
}

@Composable
private fun PrivacySection(title: String, body: String) {
    Column {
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
