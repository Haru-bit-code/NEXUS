package dev.nexus.hub

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable fun Legend(color: Color, text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color)); Text(text, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable private fun Axis(buckets: List<Bucket>) {
    Row(Modifier.fillMaxWidth()) { buckets.forEach { Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(it.label, fontSize = 10.sp, color = Nx.sage, maxLines = 1) } } }
}

/** Everything received against what reached priority. */
@Composable fun AreaChart(buckets: List<Bucket>) {
    val peak = maxOf(1, buckets.maxOfOrNull { it.received } ?: 0)
    Note("Peak $peak per interval")
    Canvas(Modifier.fillMaxWidth().height(110.dp).semantics { contentDescription = buckets.joinToString { "${it.label}: ${it.received} received, ${it.important} important" } }) {
        repeat(3) { val y = size.height * it / 2f; drawLine(Color.White.copy(.10f), Offset(0f, y), Offset(size.width, y)) }
        fun series(values: List<Int>, color: Color) {
            if (values.isEmpty()) return
            val step = size.width / values.size
            val points = values.mapIndexed { i, v -> Offset(step * (i + .5f), size.height - 4.dp.toPx() - (size.height - 12.dp.toPx()) * v / peak) }
            val line = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.zipWithNext { a, b -> cubicTo((a.x + b.x) / 2, a.y, (a.x + b.x) / 2, b.y, b.x, b.y) }
            }
            val fill = Path().apply { addPath(line); lineTo(points.last().x, size.height); lineTo(points.first().x, size.height); close() }
            drawPath(fill, Brush.verticalGradient(listOf(color.copy(.38f), Color.Transparent)))
            drawPath(line, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        }
        series(buckets.map { it.received }, Nx.sage)
        series(buckets.map { it.important }, Nx.mint)
    }
    Axis(buckets)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { Legend(Nx.sage, "Received"); Legend(Nx.mint, "Important") }
}

@Composable fun Bars(buckets: List<Bucket>) {
    val peak = maxOf(1, buckets.maxOfOrNull { it.received } ?: 0)
    Row(Modifier.fillMaxWidth().height(120.dp), verticalAlignment = Alignment.Bottom) {
        buckets.forEach { bucket ->
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${bucket.received}", fontSize = 10.sp, color = Nx.sage)
                Box(Modifier.width(18.dp).height((92f * bucket.received / peak).coerceAtLeast(3f).dp).clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Nx.mint, Nx.pine))))
            }
        }
    }
    Axis(buckets)
}

@Composable fun Donut(slices: List<Pair<String, Int>>, caption: String) {
    val total = slices.sumOf { it.second }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(Modifier.size(118.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val width = 15.dp.toPx(); val inset = Offset(width / 2, width / 2); val box = Size(size.width - width, size.height - width)
                drawArc(Color.White.copy(.10f), 0f, 360f, false, inset, box, style = Stroke(width))
                var start = -90f
                slices.forEachIndexed { i, slice ->
                    val sweep = 360f * slice.second / maxOf(total, 1)
                    drawArc(Nx.slices[i % Nx.slices.size], start, (sweep - 2f).coerceAtLeast(1f), false, inset, box, style = Stroke(width))
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("$total", fontSize = 22.sp, fontWeight = FontWeight.Bold); Text(caption, fontSize = 11.sp, color = Nx.sage) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            slices.forEachIndexed { i, slice ->
                Row { Legend(Nx.slices[i % Nx.slices.size], slice.first, Modifier.weight(1f)); Text("${Math.round(100f * slice.second / maxOf(total, 1))}%", fontSize = 12.sp) }
            }
            if (slices.isEmpty()) Note("Nothing in this period.")
        }
    }
}
