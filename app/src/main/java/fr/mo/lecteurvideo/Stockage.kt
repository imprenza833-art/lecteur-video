package fr.mo.lecteurvideo

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Mémorise les sources ajoutées, la position de reprise et les vidéos déjà vues. */
class Stockage(ctx: Context) {
    private val p = ctx.getSharedPreferences("lecteur", Context.MODE_PRIVATE)

    fun sources(): List<Source> = try {
        val a = JSONArray(p.getString("sources", "[]"))
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Source(o.getString("type"), o.getString("uri"))
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun sauverSources(l: List<Source>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("type", it.type).put("uri", it.uri)) }
        p.edit().putString("sources", a.toString()).apply()
    }

    fun ajouterSource(s: Source) {
        val l = sources().toMutableList()
        if (l.none { it.uri == s.uri }) l.add(s)
        sauverSources(l)
    }

    fun viderSources() = sauverSources(emptyList())

    fun position(cle: String): Long = p.getLong("pos:$cle", 0L)
    fun sauverPosition(cle: String, ms: Long) = p.edit().putLong("pos:$cle", ms).apply()

    fun vu(cle: String): Boolean = p.getBoolean("vu:$cle", false)
    fun marquerVu(cle: String) = p.edit().putBoolean("vu:$cle", true).apply()

    var autoSuivant: Boolean
        get() = p.getBoolean("auto_suivant", true)
        set(v) = p.edit().putBoolean("auto_suivant", v).apply()
}
