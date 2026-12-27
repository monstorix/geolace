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

private data class Tutorial(val title: String, val resource: Int)

private val tutorials = listOf(
    Tutorial("The chick that shows the basics", R.raw.chick_tutorial),
    Tutorial("Drawing a polygon", R.raw.polygon),
    Tutorial("The last point", R.raw.last_point),
    Tutorial("Drawing a circle", R.raw.circle),
    Tutorial("Arc segments", R.raw.segment),
    Tutorial("Editing a line", R.raw.edit_line),
    Tutorial("Zooming", R.raw.zoom),
    Tutorial("Going back", R.raw.go_back),
    Tutorial("Capturing the screen", R.raw.capture_screen)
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
                Text(tutorial.title, style = MaterialTheme.typography.titleMedium)
                AndroidView(
                    factory = { context ->
                        VideoView(context).apply {
                            val controller = MediaController(context)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                        }
                    },
                    update = { video ->
                        val uri = android.net.Uri.parse("android.resource://${video.context.packageName}/${tutorial.resource}")
                        if (video.tag != uri) {
                            video.tag = uri
                            video.setVideoURI(uri)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                )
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
