package com.geomme.geomre.ui

import android.widget.MediaController
import android.widget.VideoView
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.geomme.geomre.R

private data class Tutorial(
    val title: String,
    val description: String,
    val videoResource: Int?
)

private val tutorials = listOf(
    Tutorial(
        "Draw a polygon",
        "Connect 3 points or more. Lines can't intersect.",
        R.raw.polygon
    ),
    Tutorial(
        "Draw a circle",
        "Draw a line and click the second point again to create a circle. " +
            "The first point will be the centre of the circle.",
        R.raw.circle
    ),
    Tutorial(
        "Zoom in & out",
        "Use pinch to zoom in and out.",
        R.raw.zoom
    ),
    Tutorial(
        "Draw a segment",
        "Place two points to create a quarter or half circular arc.",
        R.raw.segment
    ),
    Tutorial(
        "Undo last point",
        "To remove the last point, click the previous point.",
        R.raw.go_back
    ),
    Tutorial(
        "Edit line",
        "Add a point in the same direction of the last line to change its length.",
        R.raw.edit_line
    ),
    Tutorial(
        "Close a polygon",
        "You can also close a polygon by clicking the last point a second time. " +
            "Lines can't intersect.",
        R.raw.last_point
    ),
    Tutorial(
        "Save to gallery",
        "Use Export or share in the editor to save or share the drawing.",
        R.raw.capture_screen
    ),
    Tutorial(
        "Reorder Shape",
        "Long press a shape to select it, then use the order buttons to move the " +
            "shape backward, forward, to the back or to the front.",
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
                AndroidView(
                    factory = { context ->
                        VideoView(context).apply {
                            setBackgroundColor(android.graphics.Color.BLACK)
                            val controller = MediaController(context)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                        }
                    },
                    update = { video ->
                        val uri = android.net.Uri.parse(
                            "android.resource://${video.context.packageName}/$resource"
                        )
                        if (video.tag != uri) {
                            video.tag = uri
                            video.setVideoURI(uri)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
            }
        }
    }
}
