package com.pixxelight.satmeasure.domain.geo

import java.util.Locale

sealed interface CoordinateParseResult {
    data class Valid(val latitude: Double, val longitude: Double) : CoordinateParseResult

    enum class Error : CoordinateParseResult {
        EMPTY,
        INCOMPLETE,
        INVALID_NUMBERS,
        LATITUDE_OUT_OF_RANGE,
        LONGITUDE_OUT_OF_RANGE
    }
}

object CoordinateInputParser {

    const val MAX_LENGTH = 32
    const val MIN_LAT = -90.0
    const val MAX_LAT = 90.0
    const val MIN_LNG = -180.0
    const val MAX_LNG = 180.0

    private val dmsRegex = Regex(
        """(\d{1,3})\s*°\s*(\d{1,2})\s*['′]\s*(\d{1,2}(?:\.\d+)?)\s*["″]?\s*([NSEWnsew])"""
    )

    private val cardinalDecimalRegex = Regex(
        """^\s*([+-]?\d{1,3}(?:\.\d+)?)\s*°?\s*([NSns])\s*[,\s]+\s*([+-]?\d{1,3}(?:\.\d+)?)\s*°?\s*([EWew])\s*$"""
    )

    private val mapsUrlRegex = Regex(
        """(?:@|[?&](?:q|ll|query)=)(-?\d{1,2}(?:\.\d+)?),\s*(-?\d{1,3}(?:\.\d+)?)"""
    )

    private val wrappedPairRegex = Regex(
        """^\s*[\(\[]\s*([+-]?\d{1,3}(?:\.\d+)?)\s*[,\s]+\s*([+-]?\d{1,3}(?:\.\d+)?)\s*[\)\]]\s*$"""
    )

    private val pasteMarkerRegex = Regex("""[°'"′″()\[\]@a-zA-Z]""")

    /**
     * Filters coordinate text while typing and auto-normalizes pasted Google Maps formats
     * (DMS, N/S/E/W, parentheses, and Maps URLs) into clean "lat, lng" decimal text.
     */
    fun sanitizeInput(raw: String): String {
        if (raw.isEmpty()) return ""

        if (pasteMarkerRegex.containsMatchIn(raw)) {
            val extracted = tryExtractPastedCoordinates(raw)
            if (extracted != null) {
                return formatNormalized(extracted.first, extracted.second)
            }
        }

        return filterManualInput(raw)
    }

    /**
     * Returns true when both a latitude token and a longitude token are present.
     */
    fun hasTwoTokens(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return false
        val parts = splitParts(trimmed)
        return parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()
    }

    /**
     * Parses and validates latitude (-90..90) and longitude (-180..180).
     */
    fun parse(input: String): CoordinateParseResult {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return CoordinateParseResult.Error.EMPTY

        val extracted = if (pasteMarkerRegex.containsMatchIn(trimmed)) {
            tryExtractPastedCoordinates(trimmed)
        } else {
            null
        }

        val lat: Double
        val lng: Double
        if (extracted != null) {
            lat = extracted.first
            lng = extracted.second
        } else {
            val parts = splitParts(trimmed)
            if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
                return CoordinateParseResult.Error.INCOMPLETE
            }
            val parsedLat = parts[0].toDoubleOrNull()
            val parsedLng = parts[1].toDoubleOrNull()
            if (parsedLat == null || parsedLng == null || !parsedLat.isFinite() || !parsedLng.isFinite()) {
                return CoordinateParseResult.Error.INVALID_NUMBERS
            }
            lat = parsedLat
            lng = parsedLng
        }

        if (lat < MIN_LAT || lat > MAX_LAT) {
            return CoordinateParseResult.Error.LATITUDE_OUT_OF_RANGE
        }
        if (lng < MIN_LNG || lng > MAX_LNG) {
            return CoordinateParseResult.Error.LONGITUDE_OUT_OF_RANGE
        }

        return CoordinateParseResult.Valid(lat, lng)
    }

    private fun splitParts(trimmed: String): List<String> {
        return if (trimmed.contains(',')) {
            trimmed.split(',').map { it.trim() }
        } else {
            trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        }
    }

    private fun filterManualInput(raw: String): String {
        val out = StringBuilder(raw.length.coerceAtMost(MAX_LENGTH))
        var inSecondPart = false
        var hasComma = false
        var currentHasDot = false
        var currentHasSign = false
        var currentHasDigit = false

        for (ch in raw) {
            if (out.length >= MAX_LENGTH) break

            when {
                ch in '0'..'9' -> {
                    out.append(ch)
                    currentHasDigit = true
                }

                ch == '.' -> {
                    if (!currentHasDot) {
                        out.append(ch)
                        currentHasDot = true
                    }
                }

                ch == '-' -> {
                    if (!currentHasSign && !currentHasDigit && !currentHasDot) {
                        out.append(ch)
                        currentHasSign = true
                    }
                }

                ch == ',' -> {
                    if (!hasComma) {
                        if (!inSecondPart && currentHasDigit) {
                            out.append(',')
                            hasComma = true
                            inSecondPart = true
                            currentHasDot = false
                            currentHasSign = false
                            currentHasDigit = false
                        } else if (inSecondPart && !currentHasDigit && !currentHasSign && !currentHasDot) {
                            // User typed a space after latitude and then pressed comma -> normalize to ","
                            if (out.isNotEmpty() && out.last() == ' ') {
                                out.deleteCharAt(out.lastIndex)
                            }
                            out.append(',')
                            hasComma = true
                        }
                    }
                }

                ch == ' ' -> {
                    if (!inSecondPart && currentHasDigit) {
                        // Allow a single space separator when OEM numeric keypads hide comma
                        out.append(' ')
                        inSecondPart = true
                        currentHasDot = false
                        currentHasSign = false
                        currentHasDigit = false
                    } else if (hasComma && !currentHasDigit && !currentHasSign && !currentHasDot) {
                        // Allow a single space right after comma: "26.9124, 75.7873"
                        if (out.isNotEmpty() && out.last() == ',') {
                            out.append(' ')
                        }
                    }
                }
            }
        }
        return out.toString()
    }

    private fun tryExtractPastedCoordinates(raw: String): Pair<Double, Double>? {
        // 1. Google Maps URL (@lat,lng or q=lat,lng)
        mapsUrlRegex.find(raw)?.let { match ->
            val lat = match.groupValues[1].toDoubleOrNull()
            val lng = match.groupValues[2].toDoubleOrNull()
            if (lat != null && lng != null) return lat to lng
        }

        // 2. DMS format: 26°54'44.6"N 75°47'14.3"E
        val dmsMatches = dmsRegex.findAll(raw).toList()
        if (dmsMatches.size == 2) {
            val first = dmsMatchToValue(dmsMatches[0])
            val second = dmsMatchToValue(dmsMatches[1])
            if (first != null && second != null) {
                val firstDir = first.second
                val secondDir = second.second
                return when {
                    (firstDir == 'N' || firstDir == 'S') && (secondDir == 'E' || secondDir == 'W') ->
                        first.first to second.first
                    (firstDir == 'E' || firstDir == 'W') && (secondDir == 'N' || secondDir == 'S') ->
                        second.first to first.first
                    else -> null
                }
            }
        }

        // 3. Decimal with cardinal letters: 26.9124° N, 75.7873° E
        cardinalDecimalRegex.matchEntire(raw)?.let { match ->
            val latAbs = match.groupValues[1].toDoubleOrNull() ?: return@let
            val latDir = match.groupValues[2].uppercase(Locale.US)[0]
            val lngAbs = match.groupValues[3].toDoubleOrNull() ?: return@let
            val lngDir = match.groupValues[4].uppercase(Locale.US)[0]
            val lat = if (latDir == 'S') -kotlin.math.abs(latAbs) else kotlin.math.abs(latAbs)
            val lng = if (lngDir == 'W') -kotlin.math.abs(lngAbs) else kotlin.math.abs(lngAbs)
            return lat to lng
        }

        // 4. Parenthesized / bracketed decimal pair: (26.9124, 75.7873)
        wrappedPairRegex.matchEntire(raw)?.let { match ->
            val lat = match.groupValues[1].toDoubleOrNull()
            val lng = match.groupValues[2].toDoubleOrNull()
            if (lat != null && lng != null) return lat to lng
        }

        return null
    }

    private fun dmsMatchToValue(match: MatchResult): Pair<Double, Char>? {
        val deg = match.groupValues[1].toDoubleOrNull() ?: return null
        val min = match.groupValues[2].toDoubleOrNull() ?: return null
        val sec = match.groupValues[3].toDoubleOrNull() ?: return null
        if (min >= 60.0 || sec >= 60.0) return null
        val dir = match.groupValues[4].uppercase(Locale.US)[0]
        val decimal = deg + (min / 60.0) + (sec / 3600.0)
        val signed = if (dir == 'S' || dir == 'W') -decimal else decimal
        return signed to dir
    }

    private fun formatNormalized(lat: Double, lng: Double): String {
        return "${formatNumber(lat)}, ${formatNumber(lng)}"
    }

    private fun formatNumber(value: Double): String {
        val formatted = String.format(Locale.US, "%.6f", value)
            .trimEnd('0')
            .trimEnd('.')
        return if (formatted == "-0") "0" else formatted
    }
}
