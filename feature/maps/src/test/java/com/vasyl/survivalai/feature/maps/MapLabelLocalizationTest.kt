package com.vasyl.survivalai.feature.maps

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapLabelLocalizationTest {
    @Test
    fun `device locale resolves to corresponding map label locale`() {
        assertEquals(MapLabelLocale.French, MapLabelLocale.fromLocale(Locale.CANADA_FRENCH))
        assertEquals(MapLabelLocale.ChineseTraditional, MapLabelLocale.fromLocale(Locale.TRADITIONAL_CHINESE))
        assertEquals(MapLabelLocale.Local, MapLabelLocale.fromLocale(Locale("uk", "UA")))
    }

    @Test
    fun `stored code resolves to selectable locale`() {
        assertEquals(MapLabelLocale.Device, MapLabelLocale.fromCode(null))
        assertEquals(MapLabelLocale.Portuguese, MapLabelLocale.fromCode("pt"))
        assertEquals(MapLabelLocale.Device, MapLabelLocale.fromCode("missing"))
    }

    @Test
    fun `localized expression honors direct and fallback name properties`() {
        val english = localizedMapLabelExpression(MapLabelLocale.English).toString()
        val local = localizedMapLabelExpression(MapLabelLocale.Local).toString()
        val traditionalChinese = localizedMapLabelExpression(MapLabelLocale.ChineseTraditional).toString()

        assertTrue(english.contains("name_en"))
        assertTrue(local.contains("name"))
        assertTrue(traditionalChinese.contains("name_zh-Hant"))
        assertTrue(traditionalChinese.contains("name_zh-Hans"))
    }
}
