package io.github.monstorix.geolace.ui

import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
        R.drawable.tutorial_depth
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
    var expandedGroups by rememberSaveable { mutableStateOf(listOf<String>()) }
    val featured = tutorials.first()
    val sectionTutorials = tutorials.drop(1)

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
        CenteredContentFrame(Modifier.padding(padding), maxWidth = GalleryMaxWidth) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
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
            item(key = "featured_tutorial") {
                TutorialCard(featured, featured = true)
            }
            TutorialGroup.entries.forEach { group ->
                val groupItems = sectionTutorials.filter { it.group == group }
                if (groupItems.isNotEmpty()) {
                    val expanded = group.name in expandedGroups
                    item(key = "header_${group.name}") {
                        TutorialGroupHeader(
                            title = stringResource(group.titleRes),
                            count = groupItems.size,
                            expanded = expanded,
                            onToggle = {
                                expandedGroups = if (expanded) {
                                    expandedGroups - group.name
                                } else {
                                    expandedGroups + group.name
                                }
                            }
                        )
                    }
                    item(key = "items_${group.name}") {
                        AnimatedVisibility(
                            visible = expanded,
                            enter = expandVertically(animationSpec = tween(180)) + fadeIn(tween(180)),
                            exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(tween(120))
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                groupItems.forEach { tutorial -> TutorialCard(tutorial) }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun TutorialGroupHeader(
    title: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val actionLabel = stringResource(
        if (expanded) R.string.tutorial_group_collapse else R.string.tutorial_group_expand,
        title
    )
    val stateLabel = stringResource(
        if (expanded) R.string.tutorial_group_expanded else R.string.tutorial_group_collapsed
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GeolaceControlShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(role = Role.Button, onClickLabel = actionLabel, onClick = onToggle)
            .semantics(mergeDescendants = true) { stateDescription = stateLabel }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        Text(
            stringResource(R.string.tutorial_group_count, count),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Icon(
            painterResource(if (expanded) R.drawable.ic_chevron_down else R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(start = 6.dp)
                .size(20.dp)
                .then(if (expanded) Modifier else Modifier.mirrorInRtl())
        )
    }
}

@Composable
private fun TutorialCard(tutorial: Tutorial, featured: Boolean = false) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GeolaceCardShape,
        colors = CardDefaults.cardColors(
            containerColor = if (featured) {
                MaterialTheme.colorScheme.surfaceContainerHighest
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(if (featured) 18.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (featured) {
                Text(
                    stringResource(R.string.tutorial_featured),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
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
            val poster = tutorial.posterResource
            when {
                resource != null -> TutorialVideo(
                    videoResource = resource,
                    posterResource = poster,
                    title = stringResource(tutorial.titleRes),
                    modifier = Modifier.fillMaxWidth()
                )
                poster != null -> Image(
                    painter = painterResource(poster),
                    contentDescription = stringResource(R.string.tutorial_depth_diagram_desc),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(GeolaceMediaShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                )
            }
        }
    }
}
