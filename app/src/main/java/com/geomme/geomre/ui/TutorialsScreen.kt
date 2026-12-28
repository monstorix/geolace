package com.geomme.geomre.ui

import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geomme.geomre.R

private data class Tutorial(
    val title: String,
    val description: String,
    @RawRes val videoResource: Int?,
    @DrawableRes val posterResource: Int?
)

private val tutorials = listOf(
    Tutorial(
        "Close a polygon",
        "Tap at least three corners, then tap the first point again to close the shape. " +
            "Crossing edges are refused.",
        R.raw.polygon,
        R.drawable.tutorial_polygon
    ),
    Tutorial(
        "Draw a circle from its center",
        "Place the center point, then a radius point. Tap the radius point again to " +
            "turn the line into a circle.",
        R.raw.circle,
        R.drawable.tutorial_circle
    ),
    Tutorial(
        "Zoom with a pinch",
        "Pinch the canvas to zoom. The dot grid refines as the view gets closer.",
        R.raw.zoom,
        R.drawable.tutorial_zoom
    ),
    Tutorial(
        "Sweep a circular segment",
        "Tap two endpoints, then pull away from an endpoint to bow the chord into a " +
            "circular segment.",
        R.raw.segment,
        R.drawable.tutorial_segment
    ),
    Tutorial(
        "Remove the last point",
        "Tap the previous point to take back the most recent point in the shape.",
        R.raw.go_back,
        R.drawable.tutorial_go_back
    ),
    Tutorial(
        "Extend a line",
        "Add a point that continues the last edge to lengthen or shorten that edge.",
        R.raw.edit_line,
        R.drawable.tutorial_edit_line
    ),
    Tutorial(
        "Tap the last point to close",
        "Tapping the most recent point a second time closes the polygon. " +
            "Crossing edges are refused.",
        R.raw.last_point,
        R.drawable.tutorial_last_point
    ),
    Tutorial(
        "Capture from camera mode",
        "Long-press empty canvas to hide the tools, then press the camera button. " +
            "Tap the canvas to return to editing.",
        R.raw.capture_screen,
        R.drawable.tutorial_capture_screen
    ),
    Tutorial(
        "Change shape depth",
        "Long-press a shape to select it. Move it forward, backward, to the front or " +
            "to the back, then tap empty space to stop.",
        null,
        null
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorialsScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Tutorials",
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
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Canvas gestures",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Original clips of the GeommeRE canvas and its tools.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(tutorials, key = { it.title }) { tutorial ->
                TutorialCard(tutorial)
            }
        }
    }
}

@Composable
private fun TutorialCard(tutorial: Tutorial) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.padding(6.dp)
                    )
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    tutorial.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                tutorial.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val resource = tutorial.videoResource
            if (resource != null) {
                TutorialVideo(
                    videoResource = resource,
                    posterResource = tutorial.posterResource,
                    title = tutorial.title,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
