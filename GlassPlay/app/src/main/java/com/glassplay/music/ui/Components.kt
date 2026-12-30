package com.glassplay.music.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.glassplay.music.MusicViewModel
import com.glassplay.music.data.DeviceEvent
import com.glassplay.music.data.Track
import kotlinx.coroutines.delay

val Accent = Color(0xFF9FE7FF)

@Composable
fun GlassTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color.White,
            background = Color.Black,
            surface = Color.Black,
            onSurface = Color.White,
        ),
        content = content,
    )
}

/** Frosted-glass look: translucent white gradient + bright rim on the top edge. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp), strength: Float = 0.12f): Modifier =
    this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = strength + 0.08f), Color.White.copy(alpha = (strength - 0.05f).coerceAtLeast(0.02f)))
            )
        )
        .border(
            1.dp,
            Brush.verticalGradient(listOf(Color.White.copy(0.45f), Color.White.copy(0.04f))),
            shape,
        )

fun fmtTime(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

fun fmtListening(ms: Long): String {
    val m = ms / 60000
    return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
}

// ---------------- search bar ----------------

@Composable
fun GlassSearchBar(
    query: String,
    onQuery: (String) -> Unit,
    searching: Boolean,
    onSearching: (Boolean) -> Unit,
) {
    val focus = LocalFocusManager.current
    val width by animateFloatAsState(
        if (searching) 1f else 0.9f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow),
        label = "searchWidth",
    )
    val strength by animateFloatAsState(if (searching) 0.26f else 0.12f, tween(450), label = "searchGlass")

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.fillMaxWidth(width).glass(RoundedCornerShape(30.dp), strength).padding(start = 18.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = Color.White.copy(0.8f))
            TextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                placeholder = { Text("Search music", color = Color.White.copy(0.5f)) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = Color.White,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                ),
                modifier = Modifier.weight(1f).onFocusChanged { if (it.isFocused) onSearching(true) },
            )
            AnimatedVisibility(searching, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                IconButton(onClick = {
                    onQuery("")
                    focus.clearFocus()
                    onSearching(false)
                }) { Icon(Icons.Rounded.Close, null, tint = Color.White) }
            }
        }
    }
}

// ---------------- track rows ----------------

@Composable
fun DownloadButton(t: Track, vm: MusicViewModel) {
    val p = vm.progress[t.id]
    val done = vm.isDownloaded(t.id)
    val state = when {
        done -> 2
        p != null -> 1
        else -> 0
    }
    val animated by animateFloatAsState(p ?: 0f, tween(300), label = "dl")
    AnimatedContent(
        targetState = state,
        transitionSpec = { (scaleIn(spring(0.5f)) + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
        label = "downloadState",
    ) { s ->
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            when (s) {
                0 -> IconButton(onClick = { vm.download(t) }) {
                    Icon(Icons.Rounded.Download, "Download", tint = Color.White.copy(0.85f))
                }
                1 -> CircularProgressIndicator(
                    progress = { animated },
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.5.dp,
                    color = Accent,
                    trackColor = Color.White.copy(0.15f),
                )
                else -> Icon(Icons.Rounded.Check, "Downloaded", tint = Accent)
            }
        }
    }
}

@Composable
fun TrackRow(t: Track, vm: MusicViewModel, onClick: () -> Unit) {
    val playing = vm.current?.id == t.id
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = t.image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(0.08f)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.title, color = if (playing) Accent else Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t.artist, color = Color.White.copy(0.6f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DownloadButton(t, vm)
    }
}

// ---------------- earphone / bluetooth animation ----------------

@Composable
fun DeviceToast(event: DeviceEvent?, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf<DeviceEvent?>(null) }
    LaunchedEffect(event?.id) {
        if (event != null) {
            shown = event
            visible = true
            delay(2800)
            visible = false
        }
    }
    AnimatedVisibility(
        visible,
        modifier = modifier,
        enter = slideInVertically(spring(0.6f)) { -it } + scaleIn(spring(0.6f)) + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
    ) {
        val e = shown
        if (e != null) {
            Row(
                Modifier.glass(RoundedCornerShape(40.dp), 0.2f).padding(start = 10.dp, end = 22.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PulsingIcon(e.bluetooth)
                Spacer(Modifier.width(8.dp))
                Text(e.label, color = Color.White, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun PulsingIcon(bluetooth: Boolean) {
    val t = rememberInfiniteTransition(label = "pulse")
    val scale by t.animateFloat(0.5f, 1.5f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "scale")
    val alpha by t.animateFloat(0.7f, 0f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "alpha")
    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(52.dp)) {
            drawCircle(Accent.copy(alpha = alpha), radius = size.minDimension / 2 * scale.coerceAtMost(1f), center = Offset(size.width / 2, size.height / 2), style = Stroke(3f))
            drawCircle(Accent.copy(alpha = alpha * 0.6f), radius = size.minDimension / 2 * (scale * 0.7f).coerceAtMost(1f), center = Offset(size.width / 2, size.height / 2), style = Stroke(2f))
        }
        Box(Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(0.15f)), contentAlignment = Alignment.Center) {
            Icon(if (bluetooth) Icons.Rounded.Bluetooth else Icons.Rounded.Headphones, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}
