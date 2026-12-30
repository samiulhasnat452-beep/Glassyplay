package com.glassplay.music

import android.app.Application
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.glassplay.music.data.Artist
import com.glassplay.music.data.Config
import com.glassplay.music.data.DeviceEvent
import com.glassplay.music.data.Downloader
import com.glassplay.music.data.JamendoApi
import com.glassplay.music.data.Store
import com.glassplay.music.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MusicViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    private val store = Store(ctx)

    // ---------- player ----------
    val player: ExoPlayer = ExoPlayer.Builder(ctx)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true) // pauses when earphones are unplugged
        .build()

    var current by mutableStateOf<Track?>(null); private set
    var isPlaying by mutableStateOf(false); private set
    var position by mutableStateOf(0L); private set
    var duration by mutableStateOf(0L); private set
    var listeningMs by mutableStateOf(store.listeningMs); private set

    // ---------- data ----------
    var online by mutableStateOf(false); private set
    var artists by mutableStateOf<List<Artist>>(emptyList()); private set
    var feed by mutableStateOf<List<Track>>(emptyList()); private set
    var results by mutableStateOf<List<Track>>(emptyList()); private set
    var resultsTitle by mutableStateOf<String?>(null); private set
    var loading by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null)
    var downloads by mutableStateOf(store.downloads()); private set
    val progress = mutableStateMapOf<String, Float>()

    // ---------- devices ----------
    var bluetoothName by mutableStateOf<String?>(null); private set
    var deviceEvent by mutableStateOf<DeviceEvent?>(null); private set
    private var eventId = 0

    private val connectivity = ctx.getSystemService(ConnectivityManager::class.java)
    private val audioManager = ctx.getSystemService(AudioManager::class.java)
    private var searchJob: Job? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(state: Int) { duration = player.duration.coerceAtLeast(0L) }
        })
        startTicker()
        watchNetwork()
        watchAudioDevices()
    }

    // ---------- connectivity: wifi = online features, no wifi = downloads only ----------
    private fun isUsable(caps: NetworkCapabilities?): Boolean {
        if (caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
        return !Config.ONLY_WIFI || caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun setOnline(v: Boolean) {
        if (v == online) return
        online = v
        if (v) loadHome()
    }

    private fun watchNetwork() {
        setOnline(isUsable(connectivity.getNetworkCapabilities(connectivity.activeNetwork)))
        connectivity.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                viewModelScope.launch { setOnline(isUsable(caps)) }
            }
            override fun onLost(network: Network) {
                viewModelScope.launch { setOnline(false) }
            }
        })
    }

    // ---------- earphones + bluetooth ----------
    private fun AudioDeviceInfo.isBluetooth() =
        type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO

    private fun AudioDeviceInfo.isWired() =
        type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            type == AudioDeviceInfo.TYPE_USB_HEADSET

    private fun watchAudioDevices() {
        audioManager.registerAudioDeviceCallback(object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
                added.forEach {
                    when {
                        it.isBluetooth() -> {
                            val name = it.productName?.toString().orEmpty().ifBlank { "Bluetooth" }
                            bluetoothName = name
                            deviceEvent = DeviceEvent(++eventId, "Connected: $name", true)
                        }
                        it.isWired() -> deviceEvent = DeviceEvent(++eventId, "Earphones plugged in", false)
                    }
                }
            }
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
                if (removed.any { it.isBluetooth() }) bluetoothName = null
            }
        }, null)
    }

    // ---------- listening-time ticker ----------
    private fun startTicker() {
        viewModelScope.launch {
            var ticks = 0
            while (true) {
                delay(500)
                if (player.isPlaying) {
                    position = player.currentPosition
                    duration = player.duration.coerceAtLeast(0L)
                    listeningMs += 500
                    if (++ticks % 20 == 0) store.listeningMs = listeningMs
                }
            }
        }
    }

    // ---------- feed that follows your favourite music ----------
    fun loadHome() {
        if (!online) return
        viewModelScope.launch {
            runCatching { artists = JamendoApi.popularArtists() }
            val top = store.genreCounts().entries.sortedByDescending { it.value }.map { it.key }.take(2)
            val genres = top.ifEmpty { listOf("pop", "electronic") }
            val lists = genres.map { g -> runCatching { JamendoApi.byGenre(g) }.getOrDefault(emptyList()) }
            // interleave so both favourite genres appear
            val mixed = mutableListOf<Track>()
            val max = lists.maxOfOrNull { it.size } ?: 0
            for (i in 0 until max) lists.forEach { l -> l.getOrNull(i)?.let(mixed::add) }
            feed = mixed.distinctBy { it.id }
        }
    }

    // ---------- search ----------
    fun search(q: String) {
        searchJob?.cancel()
        resultsTitle = null
        if (q.isBlank()) { results = emptyList(); return }
        if (!online) {
            results = downloads.filter { it.title.contains(q, true) || it.artist.contains(q, true) }
            return
        }
        searchJob = viewModelScope.launch {
            loading = true
            results = runCatching { JamendoApi.search(q) }.getOrElse { message = "Search failed"; emptyList() }
            loading = false
        }
    }

    fun openArtist(a: Artist) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            loading = true
            resultsTitle = a.name
            results = runCatching { JamendoApi.byArtist(a.id) }.getOrElse { message = "Could not load artist"; emptyList() }
            loading = false
        }
    }

    fun clearResults() { searchJob?.cancel(); results = emptyList(); resultsTitle = null; loading = false }

    // ---------- playback ----------
    fun play(t: Track) {
        val local = downloads.firstOrNull { it.id == t.id }?.localPath
        val uri = when {
            local != null -> Uri.fromFile(File(local))
            online && t.streamUrl.isNotBlank() -> Uri.parse(t.streamUrl)
            else -> { message = "No wifi: play a downloaded song"; return }
        }
        current = t
        position = 0L
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.play()
        store.bumpGenres(t.genres) // teaches the feed your taste
    }

    fun togglePlay() { if (player.isPlaying) player.pause() else player.play() }
    fun seekTo(fraction: Float) { if (duration > 0) { player.seekTo((duration * fraction).toLong()); position = player.currentPosition } }

    // ---------- downloads ----------
    fun isDownloaded(id: String) = downloads.any { it.id == id }

    fun download(t: Track) {
        if (isDownloaded(t.id) || progress.containsKey(t.id)) return
        if (!online) { message = "Connect to wifi to download"; return }
        viewModelScope.launch {
            progress[t.id] = 0f
            try {
                val file = withContext(Dispatchers.IO) {
                    Downloader.fetch(File(ctx.filesDir, "music"), t) { p -> progress[t.id] = p }
                }
                downloads = downloads + t.copy(localPath = file.path)
                store.saveDownloads(downloads)
            } catch (e: Exception) {
                message = "Download failed"
            } finally {
                progress.remove(t.id)
            }
        }
    }

    override fun onCleared() {
        store.listeningMs = listeningMs
        player.release()
    }
}
