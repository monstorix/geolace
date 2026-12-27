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
        "Draw a polygon",
        "Connect 3 points or more. Lines can't intersect",
        R.raw.polygon,
        R.drawable.tutorial_polygon
    ),
    Tutorial(
        "Draw a circle",
        "Draw a line and click the second point again to create a circle. " +
            "The first point will be the center of the circle",
        R.raw.circle,
        R.drawable.tutorial_circle
    ),
    Tutorial(
        "Zoom in & out",
        "Use pinch to zoom to see more dots on the grid",
        R.raw.zoom,
        R.drawable.tutorial_zoom
    ),
    Tutorial(
        "Draw a segment",
        "Draw a line and pull on one of the ends to create a segment",
        R.raw.segment,
        R.drawable.tutorial_segment
    ),
    Tutorial(
        "Undo last point",
        "To remove the last point, click the previous point",
        R.raw.go_back,
        R.drawable.tutorial_go_back
    ),
    Tutorial(
        "Edit line",
        "Add a point in the same direction of the last line to change it's length",
        R.raw.edit_line,
        R.drawable.tutorial_edit_line
    ),
    Tutorial(
        "Close a polygon",
        "You can also close a polygon by clicking the last point a second time. " +
            "Lines can't intersect",
        R.raw.last_point,
        R.drawable.tutorial_last_point
    ),
    Tutorial(
        "Save to gallery",
        "Long press on the background to enter camera mode. Click the camera button " +
            "to take a screenshot. Click anywhere to exit camera mode",
        R.raw.capture_screen,
        R.drawable.tutorial_capture_screen
    ),
    Tutorial(
        "Reorder Shape",
        "Long press on a shape to enter reorder mode. Use the new toolbar to reorder " +
            "the shape. Click the background to exit reorder mode",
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
                        "Learn the gestures",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Short clips reproduced from the original Geomme app.",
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
