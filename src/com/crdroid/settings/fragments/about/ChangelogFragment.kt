/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.fragments.about

import android.os.Bundle
import android.os.SystemProperties
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.android.settingslib.spa.framework.theme.SettingsTheme
import com.crdroid.settings.fragments.About
import com.crdroid.settings.fragments.misc.spoofComposeView
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The changes in the installed build, and the release notes that Updater shows as well. */
class ChangelogFragment : Fragment() {

    private var build by mutableStateOf<ChangelogState>(ChangelogState.Loading)
    private var releaseNotes by mutableStateOf<ChangelogState>(ChangelogState.Loading)
    private var download: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch { build = load { File(CHANGELOG_PATH).readText() } }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = spoofComposeView(requireContext()).apply {
        setContent {
            SettingsTheme {
                ChangelogScreen(
                    build = build,
                    releaseNotes = releaseNotes,
                    onLoadReleaseNotes = ::loadReleaseNotes,
                    onOpenWebsite = { About.launchUrl(requireContext(), websiteUrl()) },
                )
            }
        }
    }

    private fun loadReleaseNotes() {
        if (download?.isActive == true) return
        releaseNotes = ChangelogState.Loading
        download = lifecycleScope.launch { releaseNotes = load { fetch(releaseNotesUrl()) } }
    }

    private suspend fun load(read: () -> String): ChangelogState = withContext(Dispatchers.IO) {
        try {
            val releases = parseChangelog(read())
            if (releases.isEmpty()) ChangelogState.Missing else ChangelogState.Loaded(releases)
        } catch (e: IOException) {
            Log.w(TAG, "Unable to load changelog", e)
            if (e is FileNotFoundException) ChangelogState.Missing else ChangelogState.Failed
        }
    }

    /** @throws FileNotFoundException if the server does not have the file */
    private fun fetch(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MILLIS
        connection.readTimeout = TIMEOUT_MILLIS
        connection.instanceFollowRedirects = false
        try {
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> Unit
                HttpURLConnection.HTTP_NOT_FOUND -> throw FileNotFoundException(url)
                else -> throw IOException("Unexpected HTTP status $code")
            }
            val bytes = connection.inputStream.use { it.readNBytes(MAX_BYTES + 1) }
            if (bytes.size > MAX_BYTES) throw IOException("Release notes are too large")
            return bytes.decodeToString()
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TAG = "ChangelogFragment"
        const val CHANGELOG_PATH = "/system/etc/Changelog.txt"
        const val TIMEOUT_MILLIS = 10_000
        const val MAX_BYTES = 256 * 1024

        /** The name crDroid publishes the device under, found the same way as in Updater. */
        fun device(): String = SystemProperties.get(
            "ro.updater.next_device", SystemProperties.get("ro.crdroid.device"))

        /** Next to the file Updater looks for updates in. */
        fun releaseNotesUrl(): String =
            "https://raw.githubusercontent.com/crdroidandroid/android_vendor_crDroidOTA/" +
                "${SystemProperties.get("ro.crdroid.version")}/${device()}_changelog.txt"

        fun websiteUrl(): String {
            val version = SystemProperties.get("ro.crdroid.build.version").substringBefore('.')
            return "https://crdroid.net/${device()}/$version#changelog"
        }
    }
}
