package fr.mo.lecteurvideo

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val vm: LecteurVM by viewModels()
    private var enPip by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LecteurTheme {
                if (vm.courante != null) EcranLecteur(vm, enPip) { entrerPip() }
                else EcranBibliotheque(vm)
            }
        }
    }

    private fun entrerPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                enterPictureInPictureMode(
                    PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                )
            } catch (e: Exception) {
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (vm.courante != null && vm.enLecture) entrerPip()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        enPip = isInPictureInPictureMode
    }

    override fun onStop() {
        super.onStop()
        vm.sauverPositionCourante()
        if (!isInPictureInPictureMode) vm.player.pause()
    }
}

tailrec fun Context.activite(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activite()
    else -> null
}

// =====================================================================  BIBLIOTHÈQUE
@Composable
fun EcranBibliotheque(vm: LecteurVM) {
    val lanceurFichiers = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        vm.ajouterFichiers(it)
    }
    val lanceurDossier = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
        vm.ajouterDossier(it)
    }
    var repliees by remember { mutableStateOf(setOf<String>()) }
    val liste = vm.entrees.toList()
    @Suppress("UNUSED_VARIABLE") val rafraichir = vm.versionVus

    Column(Modifier.fillMaxSize().background(Fond).statusBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(5.dp).background(Accent))
        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Lecteur Vidéo", color = TexteClair, fontSize = 22.sp)
                Box(
                    Modifier.padding(start = 12.dp).clip(RoundedCornerShape(10.dp))
                        .background(Carte).padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("${liste.size} vidéo(s)", color = Accent, fontSize = 12.sp)
                }
            }
            Row(
                Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { lanceurFichiers.launch(arrayOf("video/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                ) { Text("＋ Ajouter") }
                OutlinedButton(onClick = { lanceurDossier.launch(null) }) { Text("Dossier") }
                OutlinedButton(onClick = { vm.vider() }) { Text("Vider") }
            }
        }

        if (vm.chargement) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent)
            }
        } else if (liste.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Ajoute des vidéos, ou mieux un dossier : les parties d'une même vidéo " +
                        "et les épisodes d'une série seront regroupés automatiquement.",
                    color = Discret,
                )
            }
        } else {
            val sans = liste.filter { it.serie == null }
            val series = liste.filter { it.serie != null }.groupBy { Regroupement.cleSerie(it.serie!!) }
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
                items(sans, key = { "e:" + it.cle }) { LigneVideo(vm, it) }
                series.forEach { (cle, eps) ->
                    val replie = cle in repliees
                    item(key = "s:$cle") {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp, start = 4.dp)
                                .clickable { repliees = if (replie) repliees - cle else repliees + cle },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(if (replie) "▸ " else "▾ ", color = Accent, fontSize = 16.sp)
                            Text(eps.first().serie!!, color = Accent, fontSize = 16.sp)
                            Text("  (${eps.size})", color = Discret, fontSize = 13.sp)
                        }
                    }
                    if (!replie) items(eps, key = { "e:" + it.cle }) { LigneVideo(vm, it) }
                }
            }
        }
    }
}

@Composable
fun LigneVideo(vm: LecteurVM, e: Entree) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp)).background(Carte)
            .clickable { vm.jouer(e) }.padding(14.dp)
    ) {
        Text(e.titre, color = TexteClair, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val infos = buildString {
            if (e.parties.size > 1) append("${e.parties.size} parties · ")
            append(formaterTaille(e.taille))
        }
        Text(infos, color = Discret, fontSize = 12.sp)
        val pos = vm.stock.position(e.cle)
        if (vm.stock.vu(e.cle)) Text("✓ vu", color = CouleurOk, fontSize = 12.sp)
        else if (pos > 0) Text("Reprise à ${fmt(pos)}", color = Accent, fontSize = 12.sp)
    }
}

// =====================================================================  LECTEUR
@OptIn(UnstableApi::class)
@Composable
fun EcranLecteur(vm: LecteurVM, enPip: Boolean, onPip: () -> Unit) {
    BackHandler { vm.fermer() }
    val ctx = LocalContext.current

    // plein écran immersif tant que le lecteur est affiché
    DisposableEffect(Unit) {
        val fenetre = ctx.activite()?.window
        val ctrl = fenetre?.let { WindowCompat.getInsetsController(it, it.decorView) }
        ctrl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctrl?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { ctrl?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    var controles by remember { mutableStateOf(true) }
    var dernier by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(controles, dernier, vm.enLecture) {
        if (controles && vm.enLecture) {
            delay(2500)
            controles = false
        }
    }
    val modes = listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT,
        AspectRatioFrameLayout.RESIZE_MODE_FILL,
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
    )
    val nomsModes = listOf("Ajusté", "Étiré", "Recadré")

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                PlayerView(c).apply {
                    useController = false
                    keepScreenOn = true
                    player = vm.player
                }
            },
            update = { it.resizeMode = modes[vm.modeImage] },
        )

        if (!enPip) {
            // couche de gestes : un tap affiche/masque, double tap = ±10 s
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { controles = !controles; dernier = System.currentTimeMillis() },
                        onDoubleTap = { o ->
                            vm.sauter(if (o.x < size.width / 2f) -10_000L else 10_000L)
                            dernier = System.currentTimeMillis()
                        },
                    )
                }
            )
        }

        if (!enPip && controles) {
            // barre du haut
            Row(
                Modifier.fillMaxWidth().background(Color(0xAA000000)).statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { vm.fermer() }) { Text("←", color = Color.White, fontSize = 22.sp) }
                Text(
                    vm.courante?.titre ?: "", color = Color.White, fontSize = 14.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { vm.changerFormat(); dernier = System.currentTimeMillis() }) {
                    Text(nomsModes[vm.modeImage], color = Accent)
                }
                TextButton(onClick = { vm.changerVitesse(); dernier = System.currentTimeMillis() }) {
                    Text("${vm.vitesses[vm.indexVitesse]}x", color = Accent)
                }
                TextButton(onClick = onPip) { Text("PiP", color = Accent) }
            }

            // barre du bas
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Color(0xAA000000)).padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                var glisse by remember { mutableStateOf<Float?>(null) }
                val fraction = if (vm.totalMs > 0) vm.positionMs.toFloat() / vm.totalMs else 0f
                Slider(
                    value = (glisse ?: fraction).coerceIn(0f, 1f),
                    onValueChange = { glisse = it; dernier = System.currentTimeMillis() },
                    onValueChangeFinished = {
                        glisse?.let { vm.chercher((it * vm.totalMs).toLong()) }
                        glisse = null
                    },
                    colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(fmt(vm.positionMs), color = Color.White, fontSize = 12.sp)
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                        TextButton(onClick = { vm.sauter(-10_000); dernier = System.currentTimeMillis() }) {
                            Text("⏪ 10", color = Color.White, fontSize = 16.sp)
                        }
                        TextButton(onClick = { vm.basculerLecture(); dernier = System.currentTimeMillis() }) {
                            Text(if (vm.enLecture) "⏸" else "▶", color = Color.White, fontSize = 26.sp)
                        }
                        TextButton(onClick = { vm.sauter(10_000); dernier = System.currentTimeMillis() }) {
                            Text("10 ⏩", color = Color.White, fontSize = 16.sp)
                        }
                    }
                    Text(fmt(vm.totalMs), color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}
