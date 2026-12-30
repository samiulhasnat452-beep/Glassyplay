package com.glassplay.music.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.glassplay.music.MusicViewModel
import com.glassplay.music.data.Track
import kotlinx.coroutines.delay

@Composable
fun App(vm: MusicViewModel) {
    val ctx = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    var showPlayer by remember { mutableStateOf(false) }
    var showDownloads by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }

    // debounce typing, then search
    LaunchedEffect(query) {
        if (query.isNotBlank()) {
            delay(400)
            vm.search(query)
        } else if (vm.resultsTitle == null) {
            vm.clearResults()
        }
    }

    // small messages (e.g. "No wifi: play a downloaded song")
    vm.message?.let { msg ->
        LaunchedEffect(msg) { delay(2500); vm.message = null }
    }

    BackHandler(searching && !showPlayer && !showDownloads && !menuOpen) {
        query = ""; searching = false; vm.clearResults()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .bottomGlow(),
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // header
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Glass Play", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { menuOpen = !menuOpen }) {
                    Icon(Icons.Rounded.MoreVert, "Menu", tint = Color.White)
                }
            }
            Spacer(Modifier.height(8.dp))
            GlassSearchBar(
                query = query,
                onQuery = { query = it },
                searching = searching,
                onSearching = {
                    searching = it
                    if (!it) vm.clearResults()
                },
            )
            Spacer(Modifier.height(8.dp))

            AnimatedVisibility(!vm.online, enter = fadeIn() + slideInVertically(), exit = fadeOut()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp).glass(RoundedCornerShape(16.dp), 0.1f).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.WifiOff, null, tint = Color.White.copy(0.8f), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("No wifi: only downloaded songs play", color = Color.White.copy(0.8f), fontSize = 13.sp)
                }
            }

            Crossfade(targetState = searching, label = "searchOrHome", modifier = Modifier.weight(1f)) { isSearching ->
                if (isSearching) {
                    SearchResults(vm) { vm.play(it) }
                } else {
                    Home(vm) { vm.play(it) }
                }
            }
        }

        // mini player
        val cur = vm.current
        AnimatedVisibility(
            cur != null && !showPlayer,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
            enter = slideInVertically(spring(0.7f)) { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            if (cur != null) MiniPlayer(vm, cur) { showPlayer = true }
        }

        // three-dot menu
        if (menuOpen) {
            Box(
                Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { menuOpen = false },
            )
        }
        AnimatedVisibility(
            menuOpen,
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 52.dp, end = 14.dp),
            enter = scaleIn(spring(0.65f), transformOrigin = TransformOrigin(1f, 0f)) + fadeIn(),
            exit = scaleOut(transformOrigin = TransformOrigin(1f, 0f)) + fadeOut(),
        ) {
            GlassMenu(
                downloadsCount = vm.downloads.size,
                bluetooth = vm.bluetoothName,
                listening = fmtListening(vm.listeningMs),
                onDownloads = { menuOpen = false; showDownloads = true },
                onBluetooth = { menuOpen = false; ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
            )
        }

        // downloaded songs screen
        AnimatedVisibility(
            showDownloads,
            enter = slideInVertically(spring(0.85f)) { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            BackHandler { showDownloads = false }
            Column(Modifier.fillMaxSize().background(Color.Black).bottomGlow().statusBarsPadding()) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showDownloads = false }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White) }
                    Text("Downloaded songs", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                if (vm.downloads.isEmpty()) {
                    Text("Nothing downloaded yet", color = Color.White.copy(0.6f), modifier = Modifier.padding(24.dp))
                }
                LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                    items(vm.downloads, key = { it.id }) { t -> TrackRow(t, vm) { vm.play(t) } }
                }
            }
        }

        // full player (glass details)
        AnimatedVisibility(
            showPlayer && vm.current != null,
            enter = slideInVertically(spring(0.85f)) { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            BackHandler { showPlayer = false }
            vm.current?.let { FullPlayer(vm, it) { showPlayer = false } }
        }

        // earphone / bluetooth animation
        DeviceToast(vm.deviceEvent, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp))

        // message pill
        AnimatedVisibility(
            vm.message != null,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp),
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
        ) {
            Text(vm.message ?: "", color = Color.White, modifier = Modifier.glass(RoundedCornerShape(20.dp), 0.2f).padding(horizontal = 18.dp, vertical = 10.dp))
        }
    }
}

/** Black background with a soft white light rising from the bottom edge. */
fun Modifier.bottomGlow(): Modifier = drawBehind {
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.08f), Color.Transparent),
            center = Offset(size.width / 2f, size.height * 1.02f),
            radius = size.width * 0.95f,
        )
    )
}

@Composable
private fun Home(vm: MusicViewModel, onPlay: (Track) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 130.dp)) {
        if (vm.online) {
            if (vm.artists.isNotEmpty()) {
                item {
                    Text("Artists", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
                        items(vm.artists, key = { it.id }) { a ->
                            Column(
                                Modifier.width(78.dp).clip(RoundedCornerShape(16.dp)).clickable { vm.openArtist(a) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                AsyncImage(
                                    model = a.image, contentDescription = a.name, contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(72.dp).clip(CircleShape).background(Color.White.copy(0.1f)),
                                )
                                Text(a.name, color = Color.White.copy(0.85f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            }
            item {
                Text("Made for you", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 6.dp))
            }
            items(vm.feed, key = { it.id }) { t -> TrackRow(t, vm) { onPlay(t) } }
            if (vm.feed.isEmpty()) {
                item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) } }
            }
        } else {
            item {
                Text("Your downloads", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 6.dp))
            }
            items(vm.downloads, key = { it.id }) { t -> TrackRow(t, vm) { onPlay(t) } }
            if (vm.downloads.isEmpty()) {
                item { Text("Connect to wifi and download some songs first.", color = Color.White.copy(0.6f), modifier = Modifier.padding(12.dp)) }
            }
        }
    }
}

@Composable
private fun SearchResults(vm: MusicViewModel, onPlay: (Track) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 130.dp, top = 8.dp)) {
        vm.resultsTitle?.let { title ->
            item { Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(8.dp)) }
        }
        if (vm.loading) {
            item { Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) } }
        }
        items(vm.results, key = { it.id }) { t -> TrackRow(t, vm) { onPlay(t) } }
    }
}

@Composable
private fun MiniPlayer(vm: MusicViewModel, t: Track, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(28.dp), 0.18f).clickable(onClick = onOpen).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(t.image, null, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t.artist, color = Color.White.copy(0.65f), fontSize = 12.sp, maxLines = 1)
        }
        IconButton(onClick = { vm.togglePlay() }) {
            Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
private fun FullPlayer(vm: MusicViewModel, t: Track, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Color.Black).bottomGlow().statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
        }
        Spacer(Modifier.height(12.dp))
        AsyncImage(
            t.image, null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth(0.82f).aspectRatio(1f).clip(RoundedCornerShape(32.dp)).background(Color.White.copy(0.08f)),
        )
        Spacer(Modifier.height(28.dp))
        Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(32.dp), 0.14f).padding(22.dp)) {
            Text(t.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(t.artist, color = Color.White.copy(0.7f), fontSize = 15.sp)
            Spacer(Modifier.height(10.dp))
            val frac = if (vm.duration > 0) (vm.position.toFloat() / vm.duration).coerceIn(0f, 1f) else 0f
            Slider(
                value = frac,
                onValueChange = { vm.seekTo(it) },
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(0.2f)),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fmtTime(vm.position), color = Color.White.copy(0.6f), fontSize = 12.sp)
                Text(fmtTime(vm.duration), color = Color.White.copy(0.6f), fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(68.dp).clip(CircleShape).background(Color.White).clickable { vm.togglePlay() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(38.dp))
                }
                Spacer(Modifier.width(20.dp))
                DownloadButton(t, vm)
            }
        }
    }
}

@Composable
private fun GlassMenu(
    downloadsCount: Int,
    bluetooth: String?,
    listening: String,
    onDownloads: () -> Unit,
    onBluetooth: () -> Unit,
) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier
            .width(270.dp)
            .clip(shape)
            .background(Color(0xEE0C0C0E))
            .glass(shape, 0.05f)
            .padding(8.dp),
    ) {
        MenuItem(Icons.Rounded.Download, "Download songs", "$downloadsCount saved", onDownloads)
        MenuItem(Icons.Rounded.Bluetooth, "Bluetooth", bluetooth?.let { "Connected: $it" } ?: "Tap to connect", onBluetooth)
        MenuItem(Icons.Rounded.Timer, "Listening time", listening, null)
    }
}

@Composable
private fun MenuItem(icon: ImageVector, title: String, subtitle: String, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(0.1f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(subtitle, color = Color.White.copy(0.6f), fontSize = 12.sp)
        }
    }
}
