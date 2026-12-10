package fr.mo.lecteurvideo

import java.text.Normalizer

/** Port de la logique du lecteur PC : regroupement des parties et reconnaissance des séries. */
object Regroupement {

    private class Partie(val base: String, val i: Int, val n: Int, val ext: String)

    private val PART = Regex("^(.+)\\.partie(\\d+)sur(\\d+)(\\.[A-Za-z0-9]+)$")
    private val SOUPLES = listOf(
        Regex("^(.+?)[ ._\\-]*(?:partie|part|pt|cd|disc|disk)[ ._\\-]*(\\d{1,3})(?:[ ._\\-]*(?:sur|of|de|/)[ ._\\-]*(\\d{1,3}))?(\\.[A-Za-z0-9]+)$", RegexOption.IGNORE_CASE),
        Regex("^(.+?)[ ._\\-]+p(\\d{1,3})()(\\.[A-Za-z0-9]+)$", RegexOption.IGNORE_CASE),
        Regex("^(.+?) \\((\\d{1,3})\\)()(\\.[A-Za-z0-9]+)$"),
        Regex("^(.+?)\\.(\\d{3})()(\\.[A-Za-z0-9]+)$"),
    )

    // Groupes : 1 = nom, 2 = saison, 3 = épisode
    private const val AN = "(?:(?:19|20)\\d{2})"
    private const val DEB = "^(.{2,}?)[ ._\\-]*(?:\\(?$AN\\)?[ ._\\-]*)?"
    private val SERIES = listOf(
        Regex(DEB + "s(\\d{1,2})[ ._\\-]*e(\\d{1,3})", RegexOption.IGNORE_CASE),
        Regex(DEB + "(?<![0-9A-Za-z])(\\d{1,2})x(\\d{2,3})(?![0-9A-Za-z])", RegexOption.IGNORE_CASE),
        Regex(DEB + "(?:saison|season)[ ._,;:\\-]*(\\d{1,2})[ ._,;:\\-]*(?:[eé]pisodes?|[eé]ps?\\.?|e)[ ._,;:\\-]*(\\d{1,3})", RegexOption.IGNORE_CASE),
    )
    // Épisode seul, sans saison (rangé en saison 1)
    private val EPISODE_SEUL = Regex(
        "^(.+?)[ ._\\-]+(?:\\(?$AN\\)?[ ._\\-]+)?(?:[eé]pisode|[eé]p|e)[ ._\\-]*(\\d{1,3})(?!\\d)",
        RegexOption.IGNORE_CASE,
    )

    private fun analyserPartie(nom: String): Partie? {
        PART.matchEntire(nom)?.let {
            val g = it.groupValues
            return Partie(g[1], g[2].toInt(), g[3].toInt(), g[4])
        }
        for (rx in SOUPLES) {
            rx.matchEntire(nom)?.let {
                val g = it.groupValues
                return Partie(g[1], g[2].toInt(), g[3].toIntOrNull() ?: 0, g[4])
            }
        }
        return null
    }

    fun nomPropre(s: String): String =
        s.replace('.', ' ').replace('_', ' ').replace(Regex("\\s+"), " ").trim()

    /** Renvoie (série, saison, épisode) ou null. */
    private fun analyserSerie(nom: String): Triple<String, Int, Int>? {
        val texte = nom.replace('_', ' ').replace('.', ' ')
        for (rx in SERIES) {
            val m = rx.find(texte) ?: continue
            if (m.range.first != 0) continue
            val serie = m.groupValues[1].trim().trimEnd(',', ';', ':', '-', '–', '—', ' ')
            if (serie.length >= 2) return Triple(serie, m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }
        EPISODE_SEUL.find(texte)?.let {
            if (it.range.first == 0) {
                val serie = it.groupValues[1].trim().trimEnd(',', ';', ':', '-', '–', '—', ' ')
                if (serie.length >= 2) return Triple(serie, 1, it.groupValues[2].toInt())
            }
        }
        return null
    }

    fun cleSerie(nom: String): String {
        val t = Normalizer.normalize(nom.lowercase(), Normalizer.Form.NFD)
            .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
        return t.replace(Regex("[^a-z0-9]+"), " ").trim()
    }

    private fun creer(base: String, parties: List<Fichier>): Entree {
        val s = analyserSerie(base)
        return Entree(
            cle = parties[0].uri,
            titre = nomPropre(base),
            parties = parties,
            serie = s?.first?.let { nomPropre(it) },
            saison = s?.second ?: 0,
            episode = s?.third ?: 0,
        )
    }

    fun comparerNaturel(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            if (a[i].isDigit() && b[j].isDigit()) {
                var i2 = i
                while (i2 < a.length && a[i2].isDigit()) i2++
                var j2 = j
                while (j2 < b.length && b[j2].isDigit()) j2++
                val c = a.substring(i, i2).toBigInteger().compareTo(b.substring(j, j2).toBigInteger())
                if (c != 0) return c
                i = i2
                j = j2
            } else {
                val c = a[i].compareTo(b[j])
                if (c != 0) return c
                i++
                j++
            }
        }
        return (a.length - i).compareTo(b.length - j)
    }

    private class Groupe(val base: String, val souple: Boolean) {
        var total = 0
        val parts = mutableListOf<Pair<Int, Fichier>>()
    }

    fun construire(fichiers: List<Fichier>): List<Entree> {
        val groupes = LinkedHashMap<String, Groupe>()
        val seuls = mutableListOf<Fichier>()
        for (f in fichiers) {
            val a = analyserPartie(f.nom)
            if (a == null) {
                seuls += f
                continue
            }
            val cle = "${f.dossier}|${a.base.lowercase()}|${a.ext.lowercase()}"
            val g = groupes.getOrPut(cle) { Groupe(a.base, a.n == 0) }
            g.total = maxOf(g.total, a.n)
            if (g.parts.none { it.first == a.i }) g.parts += a.i to f
        }
        val res = mutableListOf<Entree>()
        for (g in groupes.values) {
            // numérotation « souple » avec un seul fichier : ce n'est pas une vraie partie
            if (g.souple && g.parts.size == 1) {
                seuls += g.parts[0].second
                continue
            }
            res += creer(g.base, g.parts.sortedBy { it.first }.map { it.second })
        }
        for (f in seuls) res += creer(f.nom.substringBeforeLast('.'), listOf(f))
        return trier(res)
    }

    private fun trier(liste: List<Entree>): List<Entree> {
        val sans = liste.filter { it.serie == null }
            .sortedWith { a, b -> comparerNaturel(a.titre.lowercase(), b.titre.lowercase()) }
        val avec = liste.filter { it.serie != null }
            .sortedWith { a, b ->
                val c = cleSerie(a.serie!!).compareTo(cleSerie(b.serie!!))
                when {
                    c != 0 -> c
                    a.saison != b.saison -> a.saison.compareTo(b.saison)
                    a.episode != b.episode -> a.episode.compareTo(b.episode)
                    else -> comparerNaturel(a.titre.lowercase(), b.titre.lowercase())
                }
            }
        return sans + avec
    }
}
