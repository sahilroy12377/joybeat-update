package com.joybeat.companion.data

import com.joybeat.companion.data.model.SolarSnapshot
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * Computes real sunrise, solar noon, sunset, elapsed daylight, and remaining daylight
 * using NOAA's solar zenith equation. Falls back safely to New Delhi (28.6139° N, 77.2090° E)
 * when coarse location permission is unavailable.
 */
object SolarCalculator {

    const val FALLBACK_LAT = 28.6139
    const val FALLBACK_LNG = 77.2090
    const val FALLBACK_LABEL = "New Delhi (default)"

    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())

    fun compute(
        latitude: Double? = null,
        longitude: Double? = null,
        locationLabel: String? = null,
        date: LocalDate = LocalDate.now(),
        now: LocalTime = LocalTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): SolarSnapshot {
        val isFallback = latitude == null || longitude == null
        val lat = latitude ?: FALLBACK_LAT
        val lng = longitude ?: FALLBACK_LNG
        val tzOffsetHours = zoneId.rules.getOffset(date.atTime(now)).totalSeconds / 3600.0

        val sunriseUtcHours = calculateSolarEventUtcHours(date, lat, lng, isSunrise = true)
        val sunsetUtcHours = calculateSolarEventUtcHours(date, lat, lng, isSunrise = false)

        val sunriseMinutes = normalizeMinutes(((sunriseUtcHours + tzOffsetHours) * 60.0).toInt())
        val sunsetMinutes = normalizeMinutes(((sunsetUtcHours + tzOffsetHours) * 60.0).toInt())
        val currentMinutes = now.hour * 60 + now.minute

        val daylightMinutes = if (sunsetMinutes >= sunriseMinutes) {
            sunsetMinutes - sunriseMinutes
        } else {
            (1440 - sunriseMinutes) + sunsetMinutes
        }
        val noonMinutes = normalizeMinutes(sunriseMinutes + daylightMinutes / 2)

        val isDaytime = currentMinutes in sunriseMinutes..sunsetMinutes
        val elapsedMinutes = when {
            currentMinutes < sunriseMinutes -> 0
            currentMinutes > sunsetMinutes -> daylightMinutes
            else -> currentMinutes - sunriseMinutes
        }
        val remainingMinutes = (daylightMinutes - elapsedMinutes).coerceAtLeast(0)
        val rawProgress = if (daylightMinutes > 0) {
            elapsedMinutes.toFloat() / daylightMinutes.toFloat()
        } else {
            0.5f
        }

        return SolarSnapshot(
            sunriseMinutes = sunriseMinutes,
            sunsetMinutes = sunsetMinutes,
            noonMinutes = noonMinutes,
            currentMinutes = currentMinutes,
            sunriseLabel = formatMinutes(sunriseMinutes),
            sunsetLabel = formatMinutes(sunsetMinutes),
            solarNoonLabel = formatMinutes(noonMinutes),
            currentLabel = now.format(timeFormatter),
            dayProgress = rawProgress.coerceIn(0f, 1f),
            isDaytime = isDaytime,
            daylightDurationLabel = formatHm(daylightMinutes),
            elapsedDaylightLabel = formatHm(elapsedMinutes),
            remainingDaylightLabel = formatHm(remainingMinutes),
            locationLabel = if (isFallback) FALLBACK_LABEL else (locationLabel ?: String.format(Locale.US, "%.2f°, %.2f°", lat, lng)),
            isFallbackLocation = isFallback
        )
    }

    private fun formatHm(totalMinutes: Int): String = "${totalMinutes / 60}h ${totalMinutes % 60}m"

    private fun calculateSolarEventUtcHours(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        isSunrise: Boolean
    ): Double {
        val dayOfYear = date.dayOfYear.toDouble()
        val lngHour = longitude / 15.0
        val t = if (isSunrise) {
            dayOfYear + ((6.0 - lngHour) / 24.0)
        } else {
            dayOfYear + ((18.0 - lngHour) / 24.0)
        }

        val meanAnomaly = (0.9856 * t) - 3.289
        var trueLongitude = meanAnomaly +
            (1.916 * sin(degToRad(meanAnomaly))) +
            (0.020 * sin(degToRad(2.0 * meanAnomaly))) +
            282.634
        trueLongitude = wrapDegrees(trueLongitude)

        var rightAscension = radToDeg(atan(0.91764 * tan(degToRad(trueLongitude))))
        rightAscension = wrapDegrees(rightAscension)

        val lQuadrant = floor(trueLongitude / 90.0) * 90.0
        val raQuadrant = floor(rightAscension / 90.0) * 90.0
        rightAscension = (rightAscension + (lQuadrant - raQuadrant)) / 15.0

        val sinDec = 0.39782 * sin(degToRad(trueLongitude))
        val cosDec = cos(kotlin.math.asin(sinDec))

        val zenithDeg = 90.8333
        val cosH = (cos(degToRad(zenithDeg)) - (sinDec * sin(degToRad(latitude)))) /
            (cosDec * cos(degToRad(latitude)))

        val clampedCosH = cosH.coerceIn(-1.0, 1.0)
        val localHourAngle = if (isSunrise) {
            (360.0 - radToDeg(acos(clampedCosH))) / 15.0
        } else {
            radToDeg(acos(clampedCosH)) / 15.0
        }

        val localMeanTime = localHourAngle + rightAscension - (0.06571 * t) - 6.622
        var utcTime = localMeanTime - lngHour
        while (utcTime < 0.0) utcTime += 24.0
        while (utcTime >= 24.0) utcTime -= 24.0
        return utcTime
    }

    private fun normalizeMinutes(minutes: Int): Int {
        var value = minutes % 1440
        if (value < 0) value += 1440
        return value
    }

    private fun formatMinutes(totalMinutes: Int): String {
        val h = (totalMinutes / 60) % 24
        val m = totalMinutes % 60
        return LocalTime.of(h, m).format(timeFormatter)
    }

    private fun wrapDegrees(deg: Double): Double {
        var d = deg % 360.0
        if (d < 0.0) d += 360.0
        return d
    }

    private fun degToRad(deg: Double): Double = deg * (PI / 180.0)
    private fun radToDeg(rad: Double): Double = rad * (180.0 / PI)
}
