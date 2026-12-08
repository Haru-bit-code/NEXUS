package dev.nexus.hub

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

/** The approved sage palette, deepened for the dark liquid-glass design. */
object Nx {
    val mist = Color(0xffebf1ed)
    val sage = Color(0xffb9cabe)
    val moss = Color(0xff81938a)
    val pine = Color(0xff50605a)
    val dark = Color(0xff2d2e2b)
    val ink = Color(0xff121212)
    val mint = Color(0xff7ee2ae)
    val deep = Color(0xff12231c)
    val forest = Color(0xff1f4333)
    val rose = Color(0xfff2a8a0)
    val sky = Color(0xff9fcfe0)
    val lilac = Color(0xffb4afe8)
    val slices = listOf(mint, rose, lilac, sky, moss)
}

@Composable fun NexusTheme(content: @Composable ()->Unit) {
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Nx.mint, onPrimary = Nx.ink, secondary = Nx.sage, background = Nx.ink, onBackground = Nx.mist,
        surface = Nx.deep, onSurface = Nx.mist, onSurfaceVariant = Nx.sage, surfaceVariant = Nx.forest, outline = Nx.moss,
        secondaryContainer = Nx.forest, onSecondaryContainer = Nx.mist)) {
        CompositionLocalProvider(LocalContentColor provides Nx.mist, content = content)
    }
}

/** Slow flowing ribbons behind every screen. The animation value is read only while drawing. */
@Composable fun LiquidBackground(content: @Composable BoxScope.()->Unit) {
    val flow = rememberInfiniteTransition(label = "liquid").animateFloat(0f, 1f,
        infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "flow")
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Nx.forest, Nx.deep, Nx.ink)))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height; val t = flow.value
            fun ribbon(base: Float, lift: Float, alpha: Float) {
                val path = Path().apply {
                    moveTo(0f, h * base)
                    cubicTo(w * (.22f + .10f * t), h * (base - lift), w * (.52f - .08f * t), h * (base + lift), w, h * (base - lift * (.4f + t)))
                    lineTo(w, h * (base + .16f))
                    cubicTo(w * .62f, h * (base + lift + .12f), w * .30f, h * (base - lift + .14f), 0f, h * (base + .13f))
                    close()
                }
                drawPath(path, Brush.linearGradient(listOf(Nx.mint.copy(alpha), Nx.pine.copy(alpha * .3f), Color.Transparent)))
            }
            ribbon(.16f, .07f, .13f)
            ribbon(.78f, .09f, .11f)
            drawCircle(Brush.radialGradient(listOf(Nx.mint.copy(.14f), Color.Transparent), Offset(w * (.85f - .2f * t), h * .08f), w * .6f),
                w * .6f, Offset(w * (.85f - .2f * t), h * .08f))
        }
        content()
    }
}

private val cardShape = RoundedCornerShape(22.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable fun Glass(modifier: Modifier = Modifier, onClick: (()->Unit)? = null, padding: Dp = 16.dp, onDoubleClick: (()->Unit)? = null, content: @Composable ColumnScope.()->Unit) {
    Column(modifier.clip(cardShape)
        .background(Brush.linearGradient(listOf(Color.White.copy(.13f), Nx.forest.copy(.42f), Color.White.copy(.04f))))
        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(.38f), Color.White.copy(.05f), Nx.mint.copy(.22f))), cardShape)
        .then(if (onDoubleClick != null) Modifier.combinedClickable(onClick = onClick ?: {}, onDoubleClick = onDoubleClick)
            else if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(padding), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable fun Card(content: @Composable ColumnScope.()->Unit) = Glass(Modifier.fillMaxWidth(), content = content)
@Composable fun Title(text: String) = Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
@Composable fun Note(text: String, modifier: Modifier = Modifier) = Text(text, modifier, color = Nx.sage, fontSize = 12.sp, lineHeight = 17.sp)

@Composable fun Tile(icon: ImageVector, size: Dp = 42.dp, tint: Color = Nx.mist) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size / 3))
        .background(Brush.linearGradient(listOf(Color.White.copy(.20f), Nx.mint.copy(.10f))))
        .border(1.dp, Color.White.copy(.20f), RoundedCornerShape(size / 3)), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * .52f), tint)
    }
}

/** A sender's initial on a colour derived from its name. Brand logos are not bundled. */
@Composable fun Avatar(name: String, size: Dp = 40.dp) {
    val color = Nx.slices[Math.floorMod(name.hashCode(), Nx.slices.size)]
    Box(Modifier.size(size).clip(RoundedCornerShape(13.dp)).background(color.copy(.28f)).border(1.dp, color.copy(.6f), RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center) {
        Text(name.removePrefix("Mock ").trim().take(1).uppercase().ifEmpty { "?" }, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable fun Score(value: Int) {
    val color = if (value >= 80) Nx.mint else if (value >= 50) Nx.sky else Nx.moss
    Text("$value", Modifier.clip(RoundedCornerShape(10.dp)).background(color.copy(.22f)).border(1.dp, color.copy(.5f), RoundedCornerShape(10.dp))
        .padding(horizontal = 10.dp, vertical = 4.dp), color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp)
}

@Composable fun Segments(options: List<String>, selected: String, labels: (String)->String = { it }, choose: (String)->Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val on = option == selected
            Box(Modifier.heightIn(min = 40.dp).clip(CircleShape).background(if (on) Nx.sage else Color.White.copy(.08f))
                .border(1.dp, Color.White.copy(.2f), CircleShape).clickable { choose(option) }.padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center) {
                Text(labels(option), color = if (on) Nx.ink else Nx.mist, fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable fun LinkRow(icon: ImageVector, title: String, detail: String, onClick: ()->Unit) {
    Glass(Modifier.fillMaxWidth(), onClick, 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(icon, 40.dp)
            Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.Medium); Note(detail) }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Nx.sage)
        }
    }
}

@Composable fun Toggle(title: String, checked: Boolean, detail: String = "", change: (Boolean)->Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) { Text(title); if (detail.isNotEmpty()) Note(detail) }
        Switch(checked = checked, onCheckedChange = change)
    }
}

@Composable fun Check(done: Boolean, text: String) {
    Text((if (done) "✓  " else "✗  ") + text, color = if (done) Nx.mint else Nx.rose, fontSize = 14.sp)
}

@Composable fun OneLine(text: String, weight: FontWeight = FontWeight.Normal) = Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = weight)

@Composable fun NexusMark(size: Dp = 44.dp) {
    val flow = rememberInfiniteTransition(label = "mark").animateFloat(0f, 1f, infiniteRepeatable(tween(3500), RepeatMode.Reverse), label = "wave")
    Canvas(Modifier.size(size).clip(RoundedCornerShape(size * .32f)).background(Brush.linearGradient(listOf(Nx.pine, Nx.deep)))) {
        val w = this.size.width; val t = flow.value
        val path = Path().apply {
            moveTo(.23f * w, .70f * w)
            cubicTo(.34f * w, .14f * w, (.40f + .04f * t) * w, .27f * w, .50f * w, .50f * w)
            cubicTo(.62f * w, .78f * w, (.67f - .04f * t) * w, .82f * w, .77f * w, .30f * w)
        }
        drawPath(path, Brush.linearGradient(listOf(Nx.mist, Nx.mint)), style = Stroke(w * .13f, cap = StrokeCap.Round))
    }
}

private fun glyph(name: String, draw: PathBuilder.()->Unit) =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).path(fill = SolidColor(Color.White), pathBuilder = draw).build()
private fun PathBuilder.box(l: Float, t: Float, r: Float, b: Float) { moveTo(l, t); lineTo(r, t); lineTo(r, b); lineTo(l, b); close() }

object Glyphs {
    val chart = glyph("chart") { box(4f, 11f, 7.5f, 20f); box(10.25f, 4f, 13.75f, 20f); box(16.5f, 8f, 20f, 20f) }
    val shield = glyph("shield") { moveTo(12f, 2f); lineTo(20f, 5f); lineTo(20f, 11f); curveTo(20f, 16.5f, 16.5f, 20.5f, 12f, 22f)
        curveTo(7.5f, 20.5f, 4f, 16.5f, 4f, 11f); lineTo(4f, 5f); close() }
    val layers = glyph("layers") { moveTo(12f, 3f); lineTo(22f, 8f); lineTo(12f, 13f); lineTo(2f, 8f); close()
        moveTo(4.2f, 11.4f); lineTo(12f, 15.3f); lineTo(19.8f, 11.4f); lineTo(22f, 12.5f); lineTo(12f, 17.5f); lineTo(2f, 12.5f); close()
        moveTo(4.2f, 15.9f); lineTo(12f, 19.8f); lineTo(19.8f, 15.9f); lineTo(22f, 17f); lineTo(12f, 22f); lineTo(2f, 17f); close() }
    val route = glyph("route") { box(3f, 5f, 15f, 7.4f); moveTo(14f, 2.5f); lineTo(21f, 6.2f); lineTo(14f, 10f); close()
        box(9f, 16.6f, 21f, 19f); moveTo(10f, 14f); lineTo(3f, 17.8f); lineTo(10f, 21.5f); close() }
}
