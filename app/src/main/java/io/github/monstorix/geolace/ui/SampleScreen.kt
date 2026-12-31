package io.github.monstorix.geolace.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.monstorix.geolace.data.SampleDrawing
import io.github.monstorix.geolace.R
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.model.InkLineCap
import io.github.monstorix.geolace.model.InkLineJoin
import io.github.monstorix.geolace.model.DrawingFile
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.render.InkRenderer
import io.github.monstorix.geolace.render.ShapeRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SampleScreen(
    onBack: () -> Unit,
    onCopyToEditor: (DrawingFile) -> Unit
) {
    val context = LocalContext.current
    var loadKey by remember { mutableStateOf(0) }
    var drawing by remember { mutableStateOf<DrawingFile?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(loadKey) {
        loading = true
        failed = false
        val result = withContext(Dispatchers.IO) {
            runCatching { SampleDrawing.load(context) }
        }
        drawing = result.getOrNull()
        failed = drawing == null
        loading = false
    }
    val file = drawing
    val canvasLight = file?.let { Color(it.bgColor).luminance() > 0.5f }
    SystemBarIconAppearance(lightNavigationBars = canvasLight)
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            stringResource(R.string.sample_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            stringResource(R.string.sample_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.cd_back),
                            modifier = Modifier.mirrorInRtl()
                        )
                    }
                },
                actions = {
                    if (file != null) {
                        TextButton(onClick = { onCopyToEditor(file) }) {
                            Icon(
                                painterResource(R.drawable.ic_duplicate),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.sample_copy_editable))
                        }
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        when {
            loading -> Box(
                modifier = Modifier.padding(padding).fillMaxSize().background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            failed || file == null -> Column(
                modifier = Modifier.padding(padding).fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
            ) {
                Text(
                    stringResource(R.string.sample_load_failed),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(Modifier.size(16.dp))
                Button(onClick = { loadKey++ }) {
                    Text(stringResource(R.string.action_retry))
                }
            }
            else -> SampleCanvas(file, Modifier.padding(padding).fillMaxSize())
        }
    }
}

@Composable
private fun SampleCanvas(drawing: DrawingFile, modifier: Modifier = Modifier) {
    val canvasDescription = stringResource(R.string.cd_sample_canvas)
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var centerX by remember(drawing) { mutableStateOf(0f) }
    var centerY by remember(drawing) { mutableStateOf(0f) }
    var halfHeight by remember(drawing) { mutableStateOf(100f) }
    var initialized by remember(drawing) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .background(Color(drawing.bgColor))
            .semantics { contentDescription = canvasDescription }
            .onSizeChanged { newSize ->
                viewSize = newSize
                if (!initialized && newSize.width > 0 && newSize.height > 0) {
                    val bounds = GeoMath.bounds(drawing.shapes)
                    if (bounds != null) {
                        val fit = GeoMath.fitCamera(bounds, newSize.width.toFloat() / newSize.height)
                        centerX = fit.first
                        centerY = fit.second
                        halfHeight = fit.third
                    }
                    initialized = true
                }
            }
            .pointerInput(drawing) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    if (viewSize.width <= 0 || viewSize.height <= 0) return@detectTransformGestures
                    val aspect = viewSize.width.toFloat() / viewSize.height
                    val oldHalf = halfHeight
                    val oldUpp = 2f * oldHalf / viewSize.height
                    val worldX = centerX + (centroid.x - viewSize.width / 2f) * oldUpp
                    val worldY = centerY - (centroid.y - viewSize.height / 2f) * oldUpp
                    val maxHalf = min(MAX_SAMPLE_WORLD / aspect.coerceAtLeast(0.001f), MAX_SAMPLE_WORLD)
                    val newHalf = (oldHalf / zoom.coerceAtLeast(0.001f)).coerceIn(1f, maxHalf)
                    val newUpp = 2f * newHalf / viewSize.height
                    var cx = worldX - (centroid.x - viewSize.width / 2f) * newUpp - pan.x * newUpp
                    var cy = worldY + (centroid.y - viewSize.height / 2f) * newUpp + pan.y * newUpp
                    val halfW = newHalf * aspect
                    cx = if (halfW < MAX_SAMPLE_WORLD) {
                        cx.coerceIn(-MAX_SAMPLE_WORLD + halfW, MAX_SAMPLE_WORLD - halfW)
                    } else 0f
                    cy = if (newHalf < MAX_SAMPLE_WORLD) {
                        cy.coerceIn(-MAX_SAMPLE_WORLD + newHalf, MAX_SAMPLE_WORLD - newHalf)
                    } else 0f
                    centerX = cx
                    centerY = cy
                    halfHeight = newHalf
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (size.height <= 0f) return@Canvas
            val s = size.height / (2f * halfHeight)
            translate(left = size.width / 2f, top = size.height / 2f) {
                scale(scaleX = s, scaleY = -s, pivot = Offset.Zero) {
                    translate(left = -centerX, top = -centerY) {
                        drawing.shapes.forEach { shape ->
                            if (!shape.deleted) {
                                val path = ShapeRenderer.composePath(shape)
                                val stroke = shape.stroke
                                if (shape.shapeType == ShapeType.STROKE && stroke != null) {
                                    val style = stroke.style
                                    val color = Color(style.color)
                                    if (InkRules.isFilled(stroke)) drawPath(path, color)
                                    drawPath(
                                        path,
                                        color,
                                        style = Stroke(
                                            width = InkRules.previewThickness(style.thickness, s),
                                            cap = InkRenderer.composeCap(style.lineCap),
                                            join = InkRenderer.composeJoin(style.lineJoin)
                                        )
                                    )
                                } else {
                                    val color = Color(shape.color)
                                    if (shape.fill) {
                                        drawPath(path, color)
                                    } else {
                                        drawPath(
                                            path,
                                            color,
                                            style = Stroke(
                                                width = InkRules.previewThickness(
                                                    shape.outlineThickness,
                                                    s
                                                ),
                                                cap = InkRenderer.composeCap(InkLineCap.ROUND),
                                                join = InkRenderer.composeJoin(InkLineJoin.ROUND)
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            shape = GeolaceCardShape,
            color = Color(0xD91B1F22),
            contentColor = Color.White
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painterResource(R.drawable.ic_info),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        stringResource(R.string.sample_hint_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        stringResource(R.string.sample_hint_body),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
            }
        }
    }
}

private const val MAX_SAMPLE_WORLD = 100_000f
