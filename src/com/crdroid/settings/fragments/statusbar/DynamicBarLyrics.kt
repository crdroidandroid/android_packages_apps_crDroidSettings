/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.fragments.statusbar

import android.app.ActivityOptions
import android.app.PendingIntent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import android.view.translation.TranslationManager
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import com.android.internal.logging.nano.MetricsProto
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment

class DynamicBarLyrics : SettingsPreferenceFragment() {

    private var language = LANGUAGE_ORIGINAL
    private var languagesIntent: PendingIntent? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.dynamic_bar_lyrics)
        setupLanguage()
        setupDeviceLanguages()
        setupSources()
    }

    // The translation service's own screen, where its languages are downloaded.
    private fun setupDeviceLanguages() {
        val pref = findPreference<Preference>(KEY_DEVICE_LANGUAGES) ?: return
        val manager = requireContext().getSystemService(TranslationManager::class.java) ?: return
        val main = Handler(Looper.getMainLooper())
        Thread {
            val intent = try {
                manager.onDeviceTranslationSettingsActivityIntent
            } catch (e: RuntimeException) {
                Log.w(TAG, "No translation settings", e)
                null
            }
            main.post {
                if (!isAdded) return@post
                languagesIntent = intent
                updateTranslationPrefs()
            }
        }.start()
        pref.setOnPreferenceClickListener {
            val options = ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            )
            try {
                languagesIntent?.send(requireContext(), 0, null, null, null, null, options.toBundle())
            } catch (e: PendingIntent.CanceledException) {
                Log.w(TAG, "Translation settings unavailable", e)
            }
            true
        }
    }

    private fun setupLanguage() {
        findPreference<Preference>(KEY_LANGUAGE)?.setOnPreferenceChangeListener { _, newValue ->
            language = (newValue as String).toIntOrNull() ?: LANGUAGE_ORIGINAL
            updateTranslationPrefs()
            true
        }
        language = Settings.Secure.getIntForUser(
            requireContext().contentResolver, KEY_LANGUAGE, LANGUAGE_ORIGINAL,
            UserHandle.USER_CURRENT
        )
        updateTranslationPrefs()
    }

    private fun updateTranslationPrefs() {
        val english = language == LANGUAGE_ENGLISH
        findPreference<Preference>(KEY_ONLINE)?.isVisible = english
        findPreference<Preference>(KEY_DEVICE_LANGUAGES)?.isVisible =
            english && languagesIntent != null
    }

    private fun setupSources() {
        val pref = findPreference<EditTextPreference>(KEY_SOURCES) ?: return
        val resolver = requireContext().contentResolver
        val current = Settings.Secure.getStringForUser(
            resolver, KEY_SOURCES, UserHandle.USER_CURRENT
        ).orEmpty()
        pref.text = current
        updateSourcesSummary(pref, current)
        pref.setOnPreferenceChangeListener { _, newValue ->
            val sources = (newValue as String).split(';', '\n')
                .map { it.trim() }
                .filter { it.startsWith("https://", ignoreCase = true) }
                .distinct()
                .joinToString(";")
            Settings.Secure.putStringForUser(resolver, KEY_SOURCES, sources, UserHandle.USER_CURRENT)
            pref.text = sources
            updateSourcesSummary(pref, sources)
            false
        }
    }

    private fun updateSourcesSummary(pref: Preference, sources: String) {
        pref.summary = sources.replace(";", "\n").ifEmpty {
            getString(R.string.dynamic_bar_lyrics_sources_none)
        }
    }

    override fun getMetricsCategory(): Int = MetricsProto.MetricsEvent.CRDROID_SETTINGS

    companion object {
        private const val TAG = "DynamicBarLyrics"
        private const val KEY_DEVICE_LANGUAGES = "dynamic_bar_lyrics_device_languages"
        private const val KEY_LANGUAGE = Settings.Secure.AX_DYNAMIC_BAR_LYRICS_LANGUAGE
        private const val KEY_ONLINE = Settings.Secure.AX_DYNAMIC_BAR_LYRICS_ONLINE_TRANSLATION
        private const val KEY_SOURCES = Settings.Secure.AX_DYNAMIC_BAR_LYRICS_SOURCES
        private const val LANGUAGE_ORIGINAL = 0
        private const val LANGUAGE_ENGLISH = 2
    }
}
