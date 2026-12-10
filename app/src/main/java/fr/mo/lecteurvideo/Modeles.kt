package fr.mo.lecteurvideo

import java.util.Locale

/** Une source ajoutée par l'utilisateur : un fichier ("file") ou un dossier ("tree"). */
data class Source(val type: String, val uri: String)

data class Fichier(val uri: String, val nom: String, val taille: Long, val dossier: String = "")

/** Une vidéo à lire : un ou plusieurs fichiers (parties) lus d'une seule traite. */
data class Entree(
    val cle: String,
    val titre: String,
    val parties: List<Fichier>,
    val serie: String?,
    val saison: Int,
    val episode: Int,
) {
    val taille: Long get() = parties.sumOf { it.taille }
}

fun formaterTaille(octets: Long): String {
    val go = octets / (1024.0 * 1024 * 1024)
    return if (go >= 1) String.format(Locale.FRANCE, "%.2f Go", go)
    else String.format(Locale.FRANCE, "%.1f Mo", octets / (1024.0 * 1024))
}

fun fmt(ms: Long): String {
    val s = (ms.coerceAtLeast(0)) / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
    else String.format(Locale.US, "%d:%02d", m, sec)
}
