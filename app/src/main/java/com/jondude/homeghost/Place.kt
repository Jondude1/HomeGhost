package com.jondude.homeghost

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** Which box the Pixel is sitting in. Each one changes how Atlas behaves. */
enum class Place(val label: String, val device: String, val where: String) {
    HOME_OFFICE("Home office", "home-office", "in his upstairs office (his after-work tinker room) at home"),
    NIGHTSTAND("Nightstand", "nightstand", "on his bedroom nightstand at home");

    companion object {
        /**
         * NFC sticker in each box: a URI record `homeghost://box/office` or `homeghost://box/nightstand`.
         * Dropping the phone in reads it and opens HomeGhost already knowing where it is.
         */
        fun fromUri(u: Uri?): Place? = if (u?.scheme == "homeghost") fromWord(u.lastPathSegment ?: u.host) else null

        fun fromWord(w: String?): Place? {
            val s = w?.lowercase() ?: return null
            return when {
                "bed" in s || "night" in s -> NIGHTSTAND
                "office" in s || "desk" in s || "tinker" in s -> HOME_OFFICE
                else -> null
            }
        }
    }
}

/**
 * Home Assistant, at home only. Reads two things: which room ESPresense hears the Pixel in (so it knows
 * which box it's in) and whether anything says Jon is in that room (Frigate person, motion, occupancy).
 * HomeGhost never touches anything at work.
 */
object HomeAssistant {
    private val BASES = listOf("http://100.68.172.113:8123", "http://homeassistant-1", "http://homeassistant-1:8123")
    @Volatile private var base: String? = null
    @Volatile var status = "not checked"; private set

    /** Blocking. All entity states, or null. */
    private fun states(): JSONArray? {
        val token = Prefs.haToken.ifBlank { status = "needs token"; return null }
        for (b in listOfNotNull(base) + BASES.filter { it != base }) {
            val r = Net.get("$b/api/states", 8000, 3000, mapOf("Authorization" to "Bearer $token"))
            when (r.code) {
                200 -> return try { JSONArray(r.body).also { base = b; status = "connected" } } catch (_: Exception) { null }
                401, 403 -> { status = "token refused"; return null }
            }
        }
        status = "can't reach"; return null
    }

    data class Reading(val phoneRoom: String?, val jonInOffice: Boolean, val jonInBedroom: Boolean)

    fun read(): Reading? = states()?.let { parse(it) }

    /** Pure, for tests. */
    fun parse(arr: JSONArray): Reading {
        var room: String? = null; var roomScore = -1
        var office = false; var bedroom = false
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("entity_id"); val state = o.optString("state")
            val attrs = o.optJSONObject("attributes") ?: JSONObject()
            val name = (attrs.optString("friendly_name") + " " + id).lowercase()
            // ESPresense room sensors (mqtt_room): state is the room, attributes carry a distance.
            if (id.startsWith("sensor.") && attrs.has("distance") && state !in listOf("not_home", "unknown", "unavailable", "")) {
                val score = (if ("pixel" in name) 2 else 0) + (if ("jon" in name || "phone" in name) 1 else 0)
                if (score > roomScore) { roomScore = score; room = state }
            }
            if (id.startsWith("binary_sensor.") && state == "on" && Regex("person|occupancy|motion|presence").containsMatchIn(id)) {
                if ("office" in id) office = true
                if ("bedroom" in id) bedroom = true
            }
        }
        return Reading(room, office, bedroom)
    }

    fun looksLikeToken(s: String?) = s != null && s.trim().startsWith("eyJ") && s.trim().count { it == '.' } == 2 && s.trim().length > 100
}
