package com.pixxelight.satmeasure.domain.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoordinateInputParserTest {

    @Test
    fun sanitizeInput_blocksLettersAndExtraDotsAndCommas() {
        assertEquals("26.9124, 75.7873", CoordinateInputParser.sanitizeInput("26.91.24abc, 75.78.73,"))
    }

    @Test
    fun sanitizeInput_allowsNegativeCoordinatesOnlyAtNumberStart() {
        assertEquals("-33.8688, -151.2093", CoordinateInputParser.sanitizeInput("-33.8688, -151.2093"))
        assertEquals("26.91, 75.78", CoordinateInputParser.sanitizeInput("26-.91, 75-.-78"))
    }

    @Test
    fun sanitizeInput_allowsSpaceSeparatorAndNormalizesSpaceThenComma() {
        assertEquals("26.9124 75.7873", CoordinateInputParser.sanitizeInput("26.9124   75.7873"))
        assertEquals("26.9124,", CoordinateInputParser.sanitizeInput("26.9124 ,"))
    }

    @Test
    fun sanitizeInput_enforcesMaxLength() {
        val longInput = "26.12345678901234567890, 75.12345678901234567890"
        assertTrue(CoordinateInputParser.sanitizeInput(longInput).length <= CoordinateInputParser.MAX_LENGTH)
    }

    @Test
    fun sanitizeInput_normalizesPastedDmsAndCardinalAndUrls() {
        val dms = CoordinateInputParser.sanitizeInput("""26°54'44.6"N 75°47'14.3"E""")
        assertEquals("26.912389, 75.787306", dms)

        val cardinal = CoordinateInputParser.sanitizeInput("33.8688° S, 151.2093° E")
        assertEquals("-33.8688, 151.2093", cardinal)

        val wrapped = CoordinateInputParser.sanitizeInput("(28.5355, 77.3910)")
        assertEquals("28.5355, 77.391", wrapped)

        val url = CoordinateInputParser.sanitizeInput("https://www.google.com/maps/@26.9124,75.7873,17z")
        assertEquals("26.9124, 75.7873", url)
    }

    @Test
    fun parse_validatesCommaAndSpaceSeparatedAndRanges() {
        val okComma = CoordinateInputParser.parse("26.9124, 75.7873")
        assertTrue(okComma is CoordinateParseResult.Valid)
        okComma as CoordinateParseResult.Valid
        assertEquals(26.9124, okComma.latitude, 1e-6)
        assertEquals(75.7873, okComma.longitude, 1e-6)

        val okSpace = CoordinateInputParser.parse("-33.8688 151.2093")
        assertTrue(okSpace is CoordinateParseResult.Valid)

        assertEquals(
            CoordinateParseResult.Error.LATITUDE_OUT_OF_RANGE,
            CoordinateInputParser.parse("95.0, 75.0")
        )
        assertEquals(
            CoordinateParseResult.Error.LONGITUDE_OUT_OF_RANGE,
            CoordinateInputParser.parse("26.0, -185.0")
        )
        assertEquals(
            CoordinateParseResult.Error.INCOMPLETE,
            CoordinateInputParser.parse("26.9124,")
        )
        assertEquals(
            CoordinateParseResult.Error.INVALID_NUMBERS,
            CoordinateInputParser.parse("26.9124, -")
        )
    }

    @Test
    fun hasTwoTokens_detectsCommaAndSpacePairs() {
        assertFalse(CoordinateInputParser.hasTwoTokens("26.9124"))
        assertFalse(CoordinateInputParser.hasTwoTokens("26.9124, "))
        assertTrue(CoordinateInputParser.hasTwoTokens("26.9124, 75.7873"))
        assertTrue(CoordinateInputParser.hasTwoTokens("26.9124 75.7873"))
    }
}
