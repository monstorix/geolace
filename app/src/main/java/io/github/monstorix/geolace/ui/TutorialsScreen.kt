package io.github.monstorix.geolace.ui

import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.annotation.StringRes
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.monstorix.geolace.R

private data class Tutorial(
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    @RawRes val videoResource: Int?,
    @DrawableRes val posterResource: Int?
)

private val tutorials = listOf(
    Tutorial(
        R.string.tutorial_close_polygon_title,
        R.string.tutorial_close_polygon_body,
        R.raw.polygon,
        R.drawable.tutorial_polygon
    ),
    Tutorial(
        R.string.tutorial_circle_title,
        R.string.tutorial_circle_body,
        R.raw.circle,
        R.drawable.tutorial_circle
    ),
    Tutorial(
        R.string.tutorial_zoom_title,
        R.string.tutorial_zoom_body,
        R.raw.zoom,
        R.drawable.tutorial_zoom
    ),
    Tutorial(
        R.string.tutorial_ink_title,
        R.string.tutorial_ink_body,
        R.raw.ink_stroke,
        R.drawable.tutorial_ink_stroke
    ),
    Tutorial(
        R.string.tutorial_mirror_title,
        R.string.tutorial_mirror_body,
        R.raw.mirror,
        R.drawable.tutorial_mirror
    ),
    Tutorial(
        R.string.tutorial_thickness_title,
        R.string.tutorial_thickness_body,
        R.raw.thickness,
        R.drawable.tutorial_thickness
    ),
    Tutorial(
        R.string.tutorial_segment_title,
        R.string.tutorial_segment_body,
        R.raw.segment,
        R.drawable.tutorial_segment
    ),
    Tutorial(
        R.string.tutorial_last_point_title,
        R.string.tutorial_last_point_body,
        R.raw.go_back,
        R.drawable.tutorial_go_back
    ),
    Tutorial(
        R.string.tutorial_extend_line_title,
        R.string.tutorial_extend_line_body,
        R.raw.edit_line,
        R.drawable.tutorial_edit_line
    ),
    Tutorial(
        R.string.tutorial_tap_last_title,
        R.string.tutorial_tap_last_body,
        R.raw.last_point,
        R.drawable.tutorial_last_point
    ),
    Tutorial(
        R.string.tutorial_capture_title,
        R.string.tutorial_capture_body,
        R.raw.capture_screen,
        R.drawable.tutorial_capture_screen
    ),
    Tutorial(
        R.string.tutorial_depth_title,
        R.string.tutorial_depth_body,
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
                        stringResource(R.string.tutorials_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, colors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)) {
                        Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.cd_back))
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
                        stringResource(R.string.tutorials_heading),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        stringResource(R.string.tutorials_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(tutorials, key = { it.titleRes }) { tutorial ->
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
                        painterResource(R.drawable.ic_play),
                        contentDescription = null,
                        modifier = Modifier.padding(6.dp)
                    )
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    stringResource(tutorial.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                stringResource(tutorial.descriptionRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val resource = tutorial.videoResource
            if (resource != null) {
                TutorialVideo(
                    videoResource = resource,
                    posterResource = tutorial.posterResource,
                    title = stringResource(tutorial.titleRes),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
