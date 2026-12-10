package fr.mo.lecteurvideo

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Palette reprise du lecteur et du compresseur sur PC
val Fond = Color(0xFF141517)
val Carte = Color(0xFF1C1D21)
val Bordure = Color(0xFF2E3036)
val Accent = Color(0xFF4C8DFF)
val Discret = Color(0xFF8B8F98)
val CouleurOk = Color(0xFF5FBF7F)
val TexteClair = Color(0xFFE6E6E6)

@Composable
fun LecteurTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            background = Fond,
            surface = Carte,
            onSurface = TexteClair,
            onBackground = TexteClair,
        ),
        content = content,
    )
}
