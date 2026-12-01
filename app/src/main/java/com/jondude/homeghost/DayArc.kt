package com.jondude.homeghost

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

enum class DayPhase { ASLEEP, WAKING, AWAKE, WINDING_DOWN }

/**
 * Its day depends on the box.
 *  - Home office: up from 6:30 to 11:15 pm, every day (he tinks in there after work, usually around 6).
 *  - Nightstand: it wakes with Jon's alarm (a 15-minute sunrise before it), is up through the evening,
 *    winds down at 9:30 and sleeps at 10:30, or as soon as the lights go out.
 */
object DayArc {
    @Volatile var place = Place.HOME_OFFICE
    /** The Pixel's next alarm, if any (it's his own phone). */
    @Volatile var nextAlarm: LocalDateTime? = null

    const val SUNRISE_MIN = 15L

    fun isWorkday(d: DayOfWeek) = d != DayOfWeek.SATURDAY && d != DayOfWeek.SUNDAY

    /** When the nightstand box wakes on [now]'s date: the alarm if it's set for this morning, else a sensible time. */
    fun wakeTime(now: LocalDateTime): LocalTime {
        val a = nextAlarm
        if (a != null && a.toLocalDate() == now.toLocalDate() && a.hour < 12) return a.toLocalTime()
        return if (isWorkday(now.dayOfWeek)) LocalTime.of(7, 0) else LocalTime.of(8, 30)
    }

    private fun times(now: LocalDateTime): List<LocalTime> = when (place) {
        Place.HOME_OFFICE -> listOf(LocalTime.of(6, 30), LocalTime.of(23, 15), LocalTime.of(23, 30))
        Place.NIGHTSTAND -> listOf(wakeTime(now), LocalTime.of(21, 30), LocalTime.of(22, 30))
    }

    fun phase(now: LocalDateTime): DayPhase {
        val (wake, wind, sleep) = times(now)
        val t = now.toLocalTime()
        val waking = if (place == Place.NIGHTSTAND) t >= wake.minusMinutes(SUNRISE_MIN) && t < wake
                     else t >= wake && t < wake.plusSeconds(60)
        return when {
            waking -> DayPhase.WAKING
            t < wake -> DayPhase.ASLEEP
            t < wind -> DayPhase.AWAKE
            t < sleep -> DayPhase.WINDING_DOWN
            else -> DayPhase.ASLEEP
        }
    }

    /** 0 … 1 through the nightstand sunrise (brightness and lids ramp with it). */
    fun sunrise(now: LocalDateTime): Float {
        if (place != Place.NIGHTSTAND || phase(now) != DayPhase.WAKING) return 0f
        val wake = wakeTime(now).atDate(now.toLocalDate())
        val left = java.time.Duration.between(now, wake).seconds / 60f
        return (1f - left / SUNRISE_MIN).coerceIn(0f, 1f)
    }

    /** The minute before waking: it stirs in its sleep. */
    fun stirring(now: LocalDateTime): Boolean {
        val w = times(now)[0]; val t = now.toLocalTime()
        return place == Place.HOME_OFFICE && t >= w.minusMinutes(1) && t < w
    }

    /** Office-style early waking doesn't apply at home. */
    fun earlyWakeWindow(@Suppress("UNUSED_PARAMETER") now: LocalDateTime) = false

    /** Five minutes before winding down, the yawns start. */
    fun yawny(now: LocalDateTime): Boolean {
        val (_, wind, sleep) = times(now); val t = now.toLocalTime()
        return t >= wind.minusMinutes(5) && t < sleep
    }

    /** Warm, dim evening look on the nightstand. */
    fun nightLight(now: LocalDateTime) = place == Place.NIGHTSTAND && (now.hour >= 20 || now.hour < 6)

    /** Energy, 0 … 1: at home it's brightest in the evening when Jon's around, sleepier late. */
    fun energy(now: LocalDateTime): Float {
        val m = now.hour * 60 + now.minute
        val pts = if (place == Place.NIGHTSTAND)
            listOf(390 to 0.5f, 480 to 0.85f, 720 to 0.95f, 1080 to 0.9f, 1230 to 0.6f, 1320 to 0.4f)
        else listOf(390 to 0.7f, 600 to 0.9f, 1020 to 0.85f, 1110 to 1f, 1260 to 0.85f, 1380 to 0.5f)
        if (m <= pts.first().first) return pts.first().second
        if (m >= pts.last().first) return pts.last().second
        for (i in 0 until pts.size - 1) {
            val (a, va) = pts[i]; val (b, vb) = pts[i + 1]
            if (m in a..b) return va + (vb - va) * (m - a).toFloat() / (b - a)
        }
        return 0.8f
    }

    /** The morning card is a nightstand thing: once a day, after waking, before 11. */
    fun morningCardDue(now: LocalDateTime, lastShownDate: String): Boolean =
        place == Place.NIGHTSTAND && phase(now) == DayPhase.AWAKE && lastShownDate != now.toLocalDate().toString() &&
            now.toLocalTime().isBefore(LocalTime.of(11, 0))

    /** May it speak out loud (no earbuds)? Not late at night in the bedroom. */
    fun mayTalkAloud(now: LocalDateTime): Boolean = when (place) {
        Place.HOME_OFFICE -> now.hour in 7..22
        Place.NIGHTSTAND -> now.hour in 8..20
    }
}
