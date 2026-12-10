package fr.mo.lecteurvideo

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile

/** Liste les vidéos d'une source (fichier choisi ou dossier parcouru en entier). */
object Scanner {
    private val EXT = setOf("mp4", "mkv", "mov", "avi", "webm", "m4v", "ts")

    fun lister(ctx: Context, s: Source): List<Fichier> {
        val uri = Uri.parse(s.uri)
        return try {
            if (s.type == "file") {
                listOfNotNull(infos(ctx, uri))
            } else {
                val racine = DocumentFile.fromTreeUri(ctx, uri) ?: return emptyList()
                parcourir(racine)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun estVideo(nom: String, type: String?): Boolean =
        (type?.startsWith("video/") == true) || nom.substringAfterLast('.', "").lowercase() in EXT

    private fun parcourir(d: DocumentFile): List<Fichier> {
        val res = mutableListOf<Fichier>()
        for (f in d.listFiles()) {
            if (f.isDirectory) {
                res += parcourir(f)
            } else {
                val nom = f.name ?: continue
                if (estVideo(nom, f.type)) {
                    res += Fichier(f.uri.toString(), nom, f.length(), d.uri.toString())
                }
            }
        }
        return res
    }

    private fun infos(ctx: Context, uri: Uri): Fichier? {
        ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val iNom = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val iTaille = c.getColumnIndex(OpenableColumns.SIZE)
                val nom = if (iNom >= 0) c.getString(iNom) else null
                val taille = if (iTaille >= 0) c.getLong(iTaille) else 0L
                if (nom != null) return Fichier(uri.toString(), nom, taille)
            }
        }
        return null
    }
}
