package com.jondude.homeghost

import android.content.Context
import android.content.SharedPreferences

// Jon's machines on his tailnet, built in so nothing has to be typed.
/** Athena, the Windows desktop that runs the fast Claude nodes and Hermes. */
const val ATHENA = "100.67.98.121"
/** Hermes, through the passthrough on Athena that adds the key server-side (the same route ClearDash uses). */
const val HERMES = "http://100.67.98.121:8643/hermes/v1"
/** Kokoro voice on Obelisk (OpenAI-speech-shaped), the same one ATLAS uses. */
const val KOKORO = "http://100.65.202.81:8880/v1"
const val KOKORO_VOICE = "am_eric"
/** The hub on Obelisk that every app reports to (ATLAS reads it), so HomeGhost is part of one agent. */
const val OBELISK_HUB = "http://100.65.202.81:8765"

/** Home (Saegertown, PA), for the weather and the sky. */
const val HOME_LAT = 41.718
const val HOME_LON = -80.148

const val REPO = "Jondude1/HomeGhost"

object Prefs {
    lateinit var sp: SharedPreferences
    fun init(c: Context) { sp = c.getSharedPreferences("homeghost", Context.MODE_PRIVATE) }

    var lastUpdateCheck: Long
        get() = sp.getLong("last_update_check", 0L)
        set(v) { sp.edit().putLong("last_update_check", v).apply() }

    /** How the screen is mirrored for the Pepper's ghost box: 0 top-bottom (default), 1 left-right, 2 both, 3 none. */
    var mirror: Int
        get() = sp.getInt("mirror", 0)
        set(v) { sp.edit().putInt("mirror", v).apply() }

    /** Reminders as JSON (see Reminders). */
    var reminders: String
        get() = sp.getString("reminders", "[]") ?: "[]"
        set(v) { sp.edit().putString("reminders", v).apply() }

    /** Recent things it said on its own (titles, jokes), so it doesn't repeat itself. JSON array. */
    var momentLog: String
        get() = sp.getString("moment_log", "[]") ?: "[]"
        set(v) { sp.edit().putString("moment_log", v).apply() }

    private fun str(k: String, d: String = "") = sp.getString(k, d) ?: d
    private fun put(k: String, v: String) = sp.edit().putString(k, v).apply()
    var dayLog: String get() = str("day_log", "{}"); set(v) = put("day_log", v)
    var curiosity: String get() = str("curiosity", "{}"); set(v) = put("curiosity", v)
    var sketches: String get() = str("sketches", "[]"); set(v) = put("sketches", v)
    /** What it dreamed about last night, told the next morning. */
    var lastDream: String get() = str("last_dream"); set(v) = put("last_dream", v)
    var lastArrivalDate: String get() = str("last_arrival"); set(v) = put("last_arrival", v)

    /** Home Assistant long-lived token (copied once, then long-press the eyes). */
    var haToken: String get() = str("ha_token"); set(v) = put("ha_token", v)
    /** The last box it was in. */
    var place: String get() = str("place", "HOME_OFFICE"); set(v) = put("place", v)

    /** Backup: an Anthropic API key, pasted once on the device (never in the repo), for when Athena can't be reached. */
    var claudeKey: String get() = str("claude_key"); set(v) = put("claude_key", v)

    var lastMorningCard: String
        get() = sp.getString("last_morning", "") ?: ""
        set(v) { sp.edit().putString("last_morning", v).apply() }
}
