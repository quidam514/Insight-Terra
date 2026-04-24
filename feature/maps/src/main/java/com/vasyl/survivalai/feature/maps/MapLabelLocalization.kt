package com.vasyl.survivalai.feature.maps

import java.util.Locale
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.PropertyValue
import org.maplibre.android.style.layers.SymbolLayer

enum class MapLabelLocale(
    val code: String,
    val label: String,
    private val propertyKey: String?,
) {
    Device(code = "device", label = "Device", propertyKey = null),
    Local(code = "local", label = "Local", propertyKey = "name"),
    English(code = "en", label = "English", propertyKey = "name_en"),
    French(code = "fr", label = "French", propertyKey = "name_fr"),
    German(code = "de", label = "German", propertyKey = "name_de"),
    Spanish(code = "es", label = "Spanish", propertyKey = "name_es"),
    Portuguese(code = "pt", label = "Portuguese", propertyKey = "name_pt"),
    Italian(code = "it", label = "Italian", propertyKey = "name_it"),
    Russian(code = "ru", label = "Russian", propertyKey = "name_ru"),
    Arabic(code = "ar", label = "Arabic", propertyKey = "name_ar"),
    ChineseSimplified(code = "zh-Hans", label = "Chinese", propertyKey = "name_zh-Hans"),
    ChineseTraditional(code = "zh-Hant", label = "Chinese Trad", propertyKey = "name_zh-Hant"),
    Japanese(code = "ja", label = "Japanese", propertyKey = "name_ja"),
    Korean(code = "ko", label = "Korean", propertyKey = "name_ko"),
    Vietnamese(code = "vi", label = "Vietnamese", propertyKey = "name_vi");

    fun resolvedPropertyKey(deviceLocale: Locale = Locale.getDefault()): String = when (this) {
        Device -> fromLocale(deviceLocale).resolvedPropertyKey(deviceLocale)
        ChineseSimplified -> "name_zh-Hans"
        ChineseTraditional -> "name_zh-Hant"
        else -> propertyKey ?: "name"
    }

    companion object {
        val selectable = listOf(
            Device,
            Local,
            English,
            French,
            German,
            Spanish,
            Portuguese,
            Italian,
            Russian,
            Arabic,
            ChineseSimplified,
            ChineseTraditional,
            Japanese,
            Korean,
            Vietnamese,
        )

        fun fromCode(code: String?): MapLabelLocale = selectable.firstOrNull { locale ->
            locale.code.equals(code, ignoreCase = true)
        } ?: Device

        fun fromLocale(locale: Locale): MapLabelLocale {
            val language = locale.language.lowercase(Locale.US)
            val country = locale.country.uppercase(Locale.US)
            return when (language) {
                "fr" -> French
                "de" -> German
                "es" -> Spanish
                "pt" -> Portuguese
                "it" -> Italian
                "ru" -> Russian
                "ar" -> Arabic
                "ja" -> Japanese
                "ko" -> Korean
                "vi" -> Vietnamese
                "zh" -> if (country == "TW" || country == "HK" || country == "MO") {
                    ChineseTraditional
                } else {
                    ChineseSimplified
                }

                "en" -> English
                else -> Local
            }
        }
    }
}

internal fun shouldLocalizeMapLabelField(textField: PropertyValue<*>): Boolean {
    if (!textField.isExpression) return false
    val serialized = textField.value?.toString().orEmpty().lowercase(Locale.US)
    return "name" in serialized
}

internal fun localizedMapLabelExpression(
    mapLabelLocale: MapLabelLocale,
    deviceLocale: Locale = Locale.getDefault(),
): Expression {
    val requestedKey = mapLabelLocale.resolvedPropertyKey(deviceLocale)
    return when (requestedKey) {
        "name" -> Expression.coalesce(
            Expression.get("name"),
            Expression.get("name_en"),
        )

        "name_zh-Hant" -> Expression.coalesce(
            Expression.get("name_zh-Hant"),
            Expression.get("name_zh-Hans"),
            Expression.get("name_en"),
            Expression.get("name"),
        )

        "name_zh-Hans" -> Expression.coalesce(
            Expression.get("name_zh-Hans"),
            Expression.get("name_zh"),
            Expression.get("name_zh-Hant"),
            Expression.get("name_en"),
            Expression.get("name"),
        )

        else -> Expression.coalesce(
            Expression.get(requestedKey),
            Expression.get("name_en"),
            Expression.get("name"),
        )
    }
}

internal fun applyLocalizedMapLabels(
    symbolLayer: SymbolLayer,
    mapLabelLocale: MapLabelLocale,
    deviceLocale: Locale = Locale.getDefault(),
): Boolean {
    val textField = symbolLayer.textField
    if (!shouldLocalizeMapLabelField(textField)) return false
    symbolLayer.setProperties(
        org.maplibre.android.style.layers.PropertyFactory.textField(
            localizedMapLabelExpression(
                mapLabelLocale = mapLabelLocale,
                deviceLocale = deviceLocale,
            ),
        ),
    )
    return true
}
