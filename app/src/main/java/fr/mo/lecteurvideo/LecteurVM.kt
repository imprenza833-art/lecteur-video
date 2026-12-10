package fr.mo.lecteurvideo

import android.app.Application
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LecteurVM(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    val stock = Stockage(ctx)

    val player: ExoPlayer = ExoPlayer.Builder(ctx).build().apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true,
        )
    }

    val entrees = mutableStateListOf<Entree>()
    var chargement by mutableStateOf(false)
    var courante by mutableStateOf<Entree?>(null)
    var totalMs by mutableLongStateOf(0L)
    var positionMs by mutableLongStateOf(0L)
    var enLecture by mutableStateOf(false)
    var modeImage by mutableIntStateOf(0)
    var indexVitesse by mutableIntStateOf(2)
    var versionVus by mutableIntStateOf(0)

    private var durees: List<Long> = emptyList()
    private var tics = 0

    val vitesses = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                enLecture = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) finDeVideo()
            }
        })
        viewModelScope.launch {
            while (true) {
                delay(500)
                majPosition()
            }
        }
        rescanner()
    }

    // ---------- bibliothèque ----------
    fun rescanner() {
        viewModelScope.launch {
            chargement = true
            val fichiers = withContext(Dispatchers.IO) {
                stock.sources().flatMap { Scanner.lister(ctx, it) }.distinctBy { it.uri }
            }
            val liste = withContext(Dispatchers.Default) { Regroupement.construire(fichiers) }
            entrees.clear()
            entrees.addAll(liste)
            chargement = false
        }
    }

    private fun garderAcces(uri: Uri) {
        try {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) {
        }
    }

    fun ajouterFichiers(uris: List<Uri>) {
        if (uris.isEmpty()) return
        uris.forEach {
            garderAcces(it)
            stock.ajouterSource(Source("file", it.toString()))
        }
        rescanner()
    }

    fun ajouterDossier(uri: Uri?) {
        if (uri == null) return
        garderAcces(uri)
        stock.ajouterSource(Source("tree", uri.toString()))
        rescanner()
    }

    fun vider() {
        stock.viderSources()
        entrees.clear()
    }

    // ---------- lecture ----------
    private fun dureeDe(uri: Uri): Long = try {
        val r = MediaMetadataRetriever()
        r.setDataSource(ctx, uri)
        val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        r.release()
        d
    } catch (e: Exception) {
        0L
    }

    fun jouer(e: Entree) {
        viewModelScope.launch {
            sauverPositionCourante()
            courante = e
            positionMs = 0
            val d = withContext(Dispatchers.IO) { e.parties.map { dureeDe(Uri.parse(it.uri)) } }
            durees = d
            totalMs = d.sum()
            player.setMediaItems(e.parties.map { MediaItem.fromUri(it.uri) })
            player.prepare()
            val reprise = stock.position(e.cle)
            if (reprise > 0 && (totalMs == 0L || reprise < totalMs - 5000)) chercher(reprise)
            player.setPlaybackSpeed(vitesses[indexVitesse])
            player.playWhenReady = true
        }
    }

    /** Position dans la vidéo entière (toutes parties comprises). */
    fun chercher(ms: Long) {
        var reste = ms.coerceAtLeast(0)
        for ((i, d) in durees.withIndex()) {
            if (reste < d || i == durees.lastIndex) {
                player.seekTo(i, reste)
                positionMs = ms
                return
            }
            reste -= d
        }
    }

    fun sauter(deltaMs: Long) {
        val cible = (positionMs + deltaMs).coerceIn(0, if (totalMs > 0) totalMs else Long.MAX_VALUE)
        chercher(cible)
    }

    fun basculerLecture() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun changerVitesse() {
        indexVitesse = (indexVitesse + 1) % vitesses.size
        player.setPlaybackSpeed(vitesses[indexVitesse])
    }

    fun changerFormat() {
        modeImage = (modeImage + 1) % 3
    }

    private fun majPosition() {
        if (courante == null) return
        val avant = durees.take(player.currentMediaItemIndex).sum()
        positionMs = avant + player.currentPosition.coerceAtLeast(0)
        tics++
        if (tics % 10 == 0) sauverPositionCourante()
    }

    fun sauverPositionCourante() {
        val e = courante ?: return
        if (positionMs > 0) stock.sauverPosition(e.cle, positionMs)
    }

    private fun suivante(e: Entree): Entree? {
        val serie = e.serie ?: return null
        val cle = Regroupement.cleSerie(serie)
        val i = entrees.indexOfFirst { it.cle == e.cle }
        if (i < 0) return null
        return entrees.drop(i + 1).firstOrNull { it.serie != null && Regroupement.cleSerie(it.serie) == cle }
    }

    private fun finDeVideo() {
        val e = courante ?: return
        stock.marquerVu(e.cle)
        stock.sauverPosition(e.cle, 0)
        versionVus++
        if (stock.autoSuivant) {
            val s = suivante(e)
            if (s != null) jouer(s) else fermer()
        } else {
            fermer()
        }
    }

    fun fermer() {
        sauverPositionCourante()
        player.stop()
        player.clearMediaItems()
        courante = null
        versionVus++
    }

    override fun onCleared() {
        sauverPositionCourante()
        player.release()
        super.onCleared()
    }
}
