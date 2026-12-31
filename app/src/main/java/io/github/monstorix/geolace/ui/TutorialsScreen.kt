package io.github.monstorix.geolace.ui

import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.monstorix.geolace.R

private enum class TutorialGroup(@StringRes val titleRes: Int) {
    BASICS(R.string.tutorial_group_basics),
    INK(R.string.tutorial_group_ink),
    EDITING(R.string.tutorial_group_editing)
}

private data class Tutorial(
    val group: TutorialGroup,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    @RawRes val videoResource: Int?,
    @DrawableRes val posterResource: Int?
)

private val tutorials = listOf(
    Tutorial(
        TutorialGroup.BASICS,
        R.string.tutorial_close_polygon_title,
        R.string.tutorial_close_polygon_body,
        R.raw.polygon,
        R.drawable.tutorial_polygon
    ),
    Tutorial(
        TutorialGroup.BASICS,
        R.string.tutorial_circle_title,
        R.string.tutorial_circle_body,
        R.raw.circle,
        R.drawable.tutorial_circle
    ),
    Tutorial(
        TutorialGroup.BASICS,
        R.string.tutorial_segment_title,
        R.string.tutorial_segment_body,
        R.raw.segment,
        R.drawable.tutorial_segment
    ),
    Tutorial(
        TutorialGroup.BASICS,
        R.string.tutorial_zoom_title,
        R.string.tutorial_zoom_body,
        R.raw.zoom,
        R.drawable.tutorial_zoom
    ),
    Tutorial(
        TutorialGroup.BASICS,
        R.string.tutorial_last_point_title,
        R.string.tutorial_last_point_body,
        R.raw.go_back,
        R.drawable.tutorial_go_back
    ),
    Tutorial(
        TutorialGroup.BASICS,
        R.string.tutorial_extend_line_title,
        R.string.tutorial_extend_line_body,
        R.raw.edit_line,
        R.drawable.tutorial_edit_line
    ),
    Tutorial(
        TutorialGroup.BASICS,
        R.string.tutorial_tap_last_title,
        R.string.tutorial_tap_last_body,
        R.raw.last_point,
        R.drawable.tutorial_last_point
    ),
    Tutorial(
        TutorialGroup.INK,
        R.string.tutorial_ink_title,
        R.string.tutorial_ink_body,
        R.raw.ink_stroke,
        R.drawable.tutorial_ink_stroke
    ),
    Tutorial(
        TutorialGroup.INK,
        R.string.tutorial_mirror_title,
        R.string.tutorial_mirror_body,
        R.raw.mirror,
        R.drawable.tutorial_mirror
    ),
    Tutorial(
        TutorialGroup.INK,
        R.string.tutorial_thickness_title,
        R.string.tutorial_thickness_body,
        R.raw.thickness,
        R.drawable.tutorial_thickness
    ),
    Tutorial(
        TutorialGroup.EDITING,
        R.string.tutorial_depth_title,
        R.string.tutorial_depth_body,
        null,
        null
    ),
    Tutorial(
        TutorialGroup.EDITING,
        R.string.tutorial_capture_title,
        R.string.tutorial_capture_body,
        R.raw.capture_screen,
        R.drawable.tutorial_capture_screen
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
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
            TutorialGroup.entries.forEach { group ->
                val groupItems = tutorials.filter { it.group == group }
                if (groupItems.isNotEmpty()) {
                    item(key = "header_${group.name}") {
                        Text(
                            stringResource(group.titleRes),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(groupItems, key = { it.titleRes }) { tutorial ->
                        TutorialCard(tutorial)
                    }
                }
            }
        }
    }
}

@Composable
private fun TutorialCard(tutorial: Tutorial) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GeolaceCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(tutorial.titleRes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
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
