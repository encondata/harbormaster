package com.encondata.harbormaster.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// The HackSpaceLabs H from the HSL Suite kit (web/src/hsl-ui/mark.svg): warm bands over cool ones,
// clipped to the H, with a gap that steps up across the crossbar. Same paths, drawn natively.
private const val H = "M95 45H215L255 85V240H445V85L485 45H605L665 105V570L605 630H485L445 590V465H255V590L215 630H95L35 570V105Z"
private const val GAP = "M0 434H168C206 434 206 374 244 374H446C496 374 496 277 546 277H700"
private val BANDS = listOf(
    0xFF0A8DBA to "M0 562C160 546 320 560 460 546S620 502 700 496V0H0Z",
    0xFF0FB0D6 to "M0 522C160 506 300 520 450 496S620 432 700 422V0H0Z",
    0xFF74D4EC to "M0 470C150 456 280 470 420 440S600 352 700 346V0H0Z",
    0xFFD81F27 to "M0 434H168C206 434 206 374 244 374H446C496 374 496 277 546 277H700V0H0Z",
    0xFFEC2D1D to "M0 338C150 318 300 352 450 332S620 282 700 277V0H0Z",
    0xFFFB7D24 to "M0 272C140 256 260 292 400 276S600 226 700 222V0H0Z",
    0xFFFFC760 to "M0 176C150 160 260 196 420 170S620 142 700 142V0H0Z",
    0xFFFBAE2C to "M0 112C150 92 260 138 410 118S610 96 700 100V0H0Z",
)

@Composable
fun HarborMark(size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val paths = remember {
        Triple(
            PathParser().parsePathString(H).toPath(),
            PathParser().parsePathString(GAP).toPath(),
            BANDS.map { (c, d) -> Color(c) to PathParser().parsePathString(d).toPath() },
        )
    }
    Canvas(
        modifier
            .size(size, size * (585f / 630f))
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        val s = this.size.width / 630f
        scale(s, s, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            translate(-35f, -45f) {
                clipPath(paths.first) {
                    drawRect(Color(0xFF003E65), size = androidx.compose.ui.geometry.Size(700f, 670f))
                    for ((color, p) in paths.third) drawPath(p, color)
                    drawPath(paths.second, Color.Black, style = Stroke(width = 16f), blendMode = BlendMode.Clear)
                }
            }
        }
    }
}
