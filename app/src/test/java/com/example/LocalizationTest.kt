package com.example

import android.content.Context
import android.content.res.Configuration
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.example.util.AppLocaleManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalizationTest {

    private lateinit var originalLocale: Locale

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun supportedLanguages_containsSystemDefaultAnd20Locales() {
        val languages = AppLocaleManager.supportedLanguages
        assertEquals(21, languages.size)
        assertEquals("", languages.first().tag)

        val expectedTags = setOf(
            "en", "es", "fr", "de", "it", "pt", "nl", "pl", "ru", "uk",
            "tr", "ar", "hi", "id", "vi", "th", "ja", "ko", "zh-CN", "zh-TW"
        )
        assertEquals(expectedTags, languages.drop(1).map { it.tag }.toSet())
    }

    @Test
    fun normalizeToSupportedTag_mapsAliasesAndScripts() {
        assertEquals("id", AppLocaleManager.normalizeToSupportedTag(Locale.forLanguageTag("in-ID")))
        assertEquals("id", AppLocaleManager.normalizeToSupportedTag(Locale.forLanguageTag("id")))
        assertEquals("zh-CN", AppLocaleManager.normalizeToSupportedTag(Locale.forLanguageTag("zh-Hans-CN")))
        assertEquals("zh-CN", AppLocaleManager.normalizeToSupportedTag(Locale.forLanguageTag("zh-SG")))
        assertEquals("zh-TW", AppLocaleManager.normalizeToSupportedTag(Locale.forLanguageTag("zh-Hant")))
        assertEquals("zh-TW", AppLocaleManager.normalizeToSupportedTag(Locale.forLanguageTag("zh-HK")))
        assertEquals("es", AppLocaleManager.normalizeToSupportedTag(Locale.forLanguageTag("es-MX")))
        assertEquals("", AppLocaleManager.normalizeToSupportedTag(Locale.forLanguageTag("xx")))
        assertEquals("", AppLocaleManager.normalizeToSupportedTag(null))
    }

    @Test
    fun activeAiLanguageName_reflectsActiveLocale() {
        Locale.setDefault(Locale.forLanguageTag("zh-TW"))
        assertEquals("Traditional Chinese", AppLocaleManager.activeAiLanguageName())

        Locale.setDefault(Locale.forLanguageTag("zh-CN"))
        assertEquals("Simplified Chinese", AppLocaleManager.activeAiLanguageName())

        Locale.setDefault(Locale.forLanguageTag("es"))
        assertEquals("Spanish", AppLocaleManager.activeAiLanguageName())
    }

    @Test
    fun allSupportedLocales_resolveFormattedStringsAndTranslations() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val englishChoose = baseContext.getString(R.string.choose_language)

        val nonEnglishTags = AppLocaleManager.supportedLanguages
            .map { it.tag }
            .filter { it.isNotBlank() && it != "en" }

        for (tag in nonEnglishTags) {
            val locale = Locale.forLanguageTag(tag)
            val config = Configuration(baseContext.resources.configuration).apply {
                setLocale(locale)
                setLayoutDirection(locale)
            }
            val localizedContext = baseContext.createConfigurationContext(config)

            val chooseLabel = localizedContext.getString(R.string.choose_language)
            assertTrue("Expected non-blank translation for $tag", chooseLabel.isNotBlank())
            assertNotEquals("Expected localized translation for $tag", englishChoose, chooseLabel)

            // Verify multi-argument format strings resolve cleanly using the locale's numeral format
            assertEquals(
                String.format(locale, "%1\$d/%2\$d", 12, 280),
                localizedContext.getString(R.string.status_char_counter, 12, 280)
            )
            val stats = localizedContext.getString(R.string.people_stats_summary, 5, 10)
            assertTrue("Expected formatted 5 in $tag stats: $stats", stats.contains(String.format(locale, "%d", 5)))
            assertTrue("Expected formatted 10 in $tag stats: $stats", stats.contains(String.format(locale, "%d", 10)))
            assertTrue(localizedContext.getString(R.string.msg_group_created, "Hiking").contains("Hiking"))
            assertEquals("Dalony", localizedContext.getString(R.string.app_name))
        }
    }

    @Test
    fun arabicLocale_setsRtlLayoutDirection() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val arabic = Locale.forLanguageTag("ar")
        val config = Configuration(baseContext.resources.configuration).apply {
            setLocale(arabic)
            setLayoutDirection(arabic)
        }
        val localizedContext = baseContext.createConfigurationContext(config)
        assertEquals(View.LAYOUT_DIRECTION_RTL, localizedContext.resources.configuration.layoutDirection)
    }

    @Test
    fun setAppLanguage_activatesAndPersistsAcrossAppRestartAndReboot() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        AppLocaleManager.setAppLanguage(baseContext, "")

        // Choose Arabic and verify immediate activation
        AppLocaleManager.setAppLanguage(baseContext, "ar")
        assertEquals("ar", AppLocaleManager.activeLanguageTag.value)
        assertEquals("ar", AppLocaleManager.getSelectedLanguageTag(baseContext))
        assertEquals("Arabic", AppLocaleManager.activeAiLanguageName())

        // Simulate platform LocaleManager losing state after phone shutdown/reboot while SharedPreferences remains
        val localeManager = baseContext.getSystemService(android.app.LocaleManager::class.java)
        localeManager?.applicationLocales = android.os.LocaleList.getEmptyLocaleList()
        Locale.setDefault(Locale.ENGLISH)

        // App process startup & attachBaseContext must still restore Arabic from persistent prefs
        AppLocaleManager.applyProcessLocale(baseContext)
        assertEquals("ar", AppLocaleManager.getSelectedLanguageTag(baseContext))
        assertEquals("Arabic", AppLocaleManager.activeAiLanguageName())

        val wrappedContext = AppLocaleManager.wrapContext(baseContext)
        assertEquals(View.LAYOUT_DIRECTION_RTL, wrappedContext.resources.configuration.layoutDirection)
        assertEquals("اختر اللغة", wrappedContext.getString(R.string.choose_language))

        // Reset back to System Default
        AppLocaleManager.setAppLanguage(baseContext, "")
        assertEquals("", AppLocaleManager.activeLanguageTag.value)
        assertEquals("", AppLocaleManager.getSelectedLanguageTag(baseContext))
    }
}
