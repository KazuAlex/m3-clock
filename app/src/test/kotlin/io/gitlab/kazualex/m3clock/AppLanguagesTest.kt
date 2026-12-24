// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.model.LANGUAGES
import io.gitlab.kazualex.m3clock.model.appLanguage
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(AndroidJUnit4::class)
class AppLanguagesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun systemSettings_offerTheSameLanguagesAsTheApp() {
        val languages = mutableSetOf<String>()
        context.resources.getXml(R.xml._generated_res_locale_config).use { xml ->
            while (xml.next() != XmlPullParser.END_DOCUMENT) {
                if (xml.eventType == XmlPullParser.START_TAG && xml.name == "locale") {
                    languages += xml.getAttributeValue(ANDROID_NAMESPACE, "name")
                }
            }
        }

        assertEquals(LANGUAGES.keys, languages)
    }

    @Test
    @Config(qualifiers = "fr-rCA")
    fun frenchPhone_getsFrench() = assertEquals("Alarme", context.getString(R.string.tab_alarm))

    @Test
    @Config(qualifiers = "pt-rBR")
    fun brazilianPhone_getsBrazilianPortuguese() = assertEquals("Configurações", context.getString(R.string.settings))

    @Test
    @Config(qualifiers = "pt-rAO")
    fun otherPortuguesePhone_getsEuropeanPortuguese() {
        assertEquals("Definições", context.getString(R.string.settings))
        assertEquals("pt-PT", Locale.forLanguageTag("pt-AO").appLanguage)
    }

    @Test
    @Config(qualifiers = "ja")
    fun unsupportedLanguage_fallsBackToEnglish() = assertEquals("Alarm", context.getString(R.string.tab_alarm))

    private companion object {
        const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
    }
}
