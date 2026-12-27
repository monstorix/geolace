package com.geomme.geomre.ui

import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
                title = { Text("Tutorials") },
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TutorialHeader()
            tutorials.forEach { tutorial ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tutorial.title, style = MaterialTheme.typography.titleMedium)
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
                                .height(220.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun TutorialHeader() {
    Text(
        "Original Geomme tutorial videos",
        style = MaterialTheme.typography.titleSmall
    )
}
