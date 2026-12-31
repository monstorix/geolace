package io.github.monstorix.geolace.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Comfortable reading width for settings and long-form pages. */
val ReadingMaxWidth = 640.dp

/** Gallery grids need a little more room than single-column prose. */
val GalleryMaxWidth = 720.dp

/** Below this scale the standard compact controls already fit without clipping. */
const val LARGE_TEXT_THRESHOLD = 1.3f

@Composable
fun isLargeText(): Boolean = LocalDensity.current.fontScale >= LARGE_TEXT_THRESHOLD

/**
 * Centers a screen's content and caps its width on tablets/landscape while keeping
 * phones edge-to-edge. The child receives a fillMax-size BoxScope.
 */
@Composable
fun CenteredContentFrame(
    modifier: Modifier = Modifier,
    maxWidth: Dp = ReadingMaxWidth,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            content = content
        )
    }
}

/** Mirrors directional glyphs (back/forward chevrons, undo/redo) in RTL layouts. */
@Composable
fun Modifier.mirrorInRtl(): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return if (rtl) this.scale(scaleX = -1f, scaleY = 1f) else this
}
