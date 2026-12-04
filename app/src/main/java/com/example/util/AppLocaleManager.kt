package com.example.util

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class SupportedLanguage(
    val tag: String,
    val nativeName: String,
    @StringRes val labelRes: Int
)

object AppLocaleManager {
    private const val PREFS_NAME = "circlehub_locale_prefs"
    private const val KEY_LANGUAGE_TAG = "selected_language_tag"
    private const val KEY_HAS_EXPLICIT_SELECTION = "has_explicit_selection"

    private val initialSystemLocale: Locale = Locale.getDefault()

    private val _activeLanguageTag = MutableStateFlow("")
    val activeLanguageTag: StateFlow<String> = _activeLanguageTag.asStateFlow()

    val supportedLanguages: List<SupportedLanguage> = listOf(
        SupportedLanguage("", "", R.string.language_system_default),
        SupportedLanguage("en", "English", R.string.language_en),
        SupportedLanguage("es", "Español", R.string.language_es),
        SupportedLanguage("fr", "Français", R.string.language_fr),
        SupportedLanguage("de", "Deutsch", R.string.language_de),
        SupportedLanguage("it", "Italiano", R.string.language_it),
        SupportedLanguage("pt", "Português", R.string.language_pt),
        SupportedLanguage("nl", "Nederlands", R.string.language_nl),
        SupportedLanguage("pl", "Polski", R.string.language_pl),
        SupportedLanguage("ru", "Русский", R.string.language_ru),
        SupportedLanguage("uk", "Українська", R.string.language_uk),
        SupportedLanguage("tr", "Türkçe", R.string.language_tr),
        SupportedLanguage("ar", "العربية", R.string.language_ar),
        SupportedLanguage("hi", "हिन्दी", R.string.language_hi),
        SupportedLanguage("id", "Bahasa Indonesia", R.string.language_id),
        SupportedLanguage("vi", "Tiếng Việt", R.string.language_vi),
        SupportedLanguage("th", "ไทย", R.string.language_th),
        SupportedLanguage("ja", "日本語", R.string.language_ja),
        SupportedLanguage("ko", "한국어", R.string.language_ko),
        SupportedLanguage("zh-CN", "简体中文", R.string.language_zh_cn),
        SupportedLanguage("zh-TW", "繁體中文", R.string.language_zh_tw)
    )

    private fun prefs(context: Context): SharedPreferences {
        val targetContext = context.applicationContext ?: context
        return targetContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun readSavedTag(context: Context): String {
        val raw = prefs(context).getString(KEY_LANGUAGE_TAG, "").orEmpty()
        return if (raw.isBlank()) "" else normalizeToSupportedTag(Locale.forLanguageTag(raw))
    }

    private fun resolveSystemDefaultLocale(): Locale {
        val systemLocales = Resources.getSystem().configuration.locales
        return if (!systemLocales.isEmpty) systemLocales[0] else initialSystemLocale
    }

    private fun readPlatformAppLocaleTag(context: Context): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return ""
        val localeManager = context.getSystemService(LocaleManager::class.java) ?: return ""
        val appLocales = localeManager.applicationLocales
        return if (!appLocales.isEmpty) normalizeToSupportedTag(appLocales[0]) else ""
    }

    private fun resolveEffectiveLanguageTag(context: Context): String {
        val sharedPrefs = prefs(context)
        val savedTag = readSavedTag(context)
        val hasExplicit = sharedPrefs.getBoolean(KEY_HAS_EXPLICIT_SELECTION, savedTag.isNotBlank())
        val platformTag = readPlatformAppLocaleTag(context)

        val effectiveTag = when {
            platformTag.isNotBlank() -> platformTag
            savedTag.isNotBlank() -> savedTag
            hasExplicit -> ""
            else -> ""
        }

        if (platformTag.isNotBlank() && platformTag != savedTag) {
            sharedPrefs.edit()
                .putString(KEY_LANGUAGE_TAG, platformTag)
                .putBoolean(KEY_HAS_EXPLICIT_SELECTION, true)
                .commit()
        }

        return effectiveTag
    }

    fun getSelectedLanguageTag(context: Context): String {
        val tag = resolveEffectiveLanguageTag(context)
        _activeLanguageTag.value = tag
        return tag
    }

    fun getSelectedLanguage(context: Context): SupportedLanguage {
        val tag = getSelectedLanguageTag(context)
        return supportedLanguages.firstOrNull { it.tag.equals(tag, ignoreCase = true) }
            ?: supportedLanguages.first()
    }

    fun applyProcessLocale(context: Context) {
        val tag = getSelectedLanguageTag(context)
        val targetLocale = if (tag.isNotBlank()) {
            Locale.forLanguageTag(tag)
        } else {
            resolveSystemDefaultLocale()
        }
        Locale.setDefault(targetLocale)
        _activeLanguageTag.value = tag
    }

    fun syncOnStartup(activity: Activity) {
        val savedTag = readSavedTag(activity)
        applyProcessLocale(activity)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && savedTag.isNotBlank()) {
            val localeManager = activity.getSystemService(LocaleManager::class.java)
            if (localeManager != null && localeManager.applicationLocales.isEmpty) {
                localeManager.applicationLocales = LocaleList.forLanguageTags(savedTag)
            }
        }
    }

    fun setAppLanguage(context: Context, tag: String) {
        val cleanTag = if (tag.isBlank()) "" else normalizeToSupportedTag(Locale.forLanguageTag(tag))
        prefs(context)
            .edit()
            .putString(KEY_LANGUAGE_TAG, cleanTag)
            .putBoolean(KEY_HAS_EXPLICIT_SELECTION, true)
            .commit()

        val targetLocale = if (cleanTag.isNotBlank()) {
            Locale.forLanguageTag(cleanTag)
        } else {
            resolveSystemDefaultLocale()
        }
        Locale.setDefault(targetLocale)
        _activeLanguageTag.value = cleanTag

        val activity = context.findActivity()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            if (localeManager != null) {
                val targetList = if (cleanTag.isBlank()) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(cleanTag)
                }
                val previousPlatformTag = readPlatformAppLocaleTag(context)
                if (localeManager.applicationLocales != targetList) {
                    localeManager.applicationLocales = targetList
                }
                val activeConfigTag = activity?.resources?.configuration?.locales
                    ?.takeIf { !it.isEmpty }
                    ?.get(0)
                    ?.let { normalizeToSupportedTag(it) }
                    .orEmpty()
                if (previousPlatformTag == cleanTag && activeConfigTag != cleanTag) {
                    activity?.recreate()
                }
                return
            }
        }

        activity?.recreate()
    }

    fun wrapContext(base: Context): Context {
        val savedTag = resolveEffectiveLanguageTag(base)
        _activeLanguageTag.value = savedTag
        if (savedTag.isBlank()) {
            Locale.setDefault(resolveSystemDefaultLocale())
            return base
        }
        val locale = Locale.forLanguageTag(savedTag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    fun activeAiLanguageName(): String {
        val current = Locale.getDefault()
        val tag = current.toLanguageTag()
        return when {
            tag.startsWith("zh-TW", ignoreCase = true) ||
                tag.startsWith("zh-Hant", ignoreCase = true) -> "Traditional Chinese"
            tag.startsWith("zh", ignoreCase = true) -> "Simplified Chinese"
            else -> current.getDisplayLanguage(Locale.ENGLISH).ifBlank { "English" }
        }
    }

    internal fun normalizeToSupportedTag(locale: Locale?): String {
        if (locale == null) return ""
        val rawLang = when (locale.language.lowercase(Locale.ROOT)) {
            "in" -> "id"
            else -> locale.language.lowercase(Locale.ROOT)
        }
        val country = locale.country.uppercase(Locale.ROOT)
        val script = locale.script

        if (rawLang == "zh") {
            return when {
                country in setOf("TW", "HK", "MO") || script.equals("Hant", ignoreCase = true) -> "zh-TW"
                else -> "zh-CN"
            }
        }

        val fullTag = locale.toLanguageTag()
        supportedLanguages.firstOrNull { it.tag.isNotBlank() && it.tag.equals(fullTag, ignoreCase = true) }
            ?.let { return it.tag }

        return supportedLanguages.firstOrNull { it.tag.equals(rawLang, ignoreCase = true) }?.tag ?: ""
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
