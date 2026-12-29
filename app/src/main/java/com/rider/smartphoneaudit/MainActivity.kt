package com.rider.smartphoneaudit

import android.os.Bundle
import android.view.KeyEvent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.rider.smartphoneaudit.app.navigation.AppNavGraph
import com.rider.smartphoneaudit.app.navigation.createModuleScreenRegistry
import com.rider.smartphoneaudit.core.data.AppSettings
import com.rider.smartphoneaudit.core.data.SettingsRepository
import com.rider.smartphoneaudit.feature.screens.AssistantKeyEvents
import com.rider.smartphoneaudit.ui.theme.SmartphoneAuditTheme
import kotlinx.coroutines.flow.map

class MainActivity : AppCompatActivity() {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (AssistantKeyEvents.volumeCaptureEnabled && event.action == KeyEvent.ACTION_DOWN) {
            val key = when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> "VOLUME_UP"
                KeyEvent.KEYCODE_VOLUME_DOWN -> "VOLUME_DOWN"
                else -> null
            }
            if (key != null) {
                AssistantKeyEvents.events.tryEmit(key)
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as SmartphoneAuditApp
        setContent {
            val settingsRepository = remember { SettingsRepository(applicationContext) }
            // Do not apply the default locale before DataStore has emitted the saved preference.
            val settingsFlow = remember(settingsRepository) {
                settingsRepository.settings.map { it as AppSettings? }
            }
            val settings by settingsFlow.collectAsState(initial = null)
            val screens = remember { createModuleScreenRegistry(app.database, settingsRepository, applicationContext) }

            LaunchedEffect(settings?.language) {
                val savedLanguage = settings?.language ?: return@LaunchedEffect
                val languageTag = when (savedLanguage) {
                    "ENGLISH" -> "en"
                    "HINDI" -> "hi"
                    "MARATHI" -> "mr"
                    else -> ""
                }
                val requested = if (languageTag.isBlank()) LocaleListCompat.getEmptyLocaleList()
                    else LocaleListCompat.forLanguageTags(languageTag)
                if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != requested.toLanguageTags()) {
                    AppCompatDelegate.setApplicationLocales(requested)
                }
            }

            // Keep the navigation/content tree composed while DataStore restores preferences.
            // Applying the saved locale is still deferred until the first persisted settings emission.
            SmartphoneAuditTheme(themeMode = settings?.theme ?: AppSettings().theme) {
                AppNavGraph(screens = screens, settingsRepository = settingsRepository, database = app.database)
            }
        }
    }
}
