/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.backup

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModelProvider
import com.android.internal.logging.nano.MetricsProto
import com.android.settings.R
import com.android.settingslib.spa.framework.theme.SettingsTheme
import com.crdroid.settings.fragments.CrDroidPreferenceFragment
import com.crdroid.settings.fragments.misc.spoofComposeView
import com.crdroid.settings.utils.SystemUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Saves the settings to a file, and restores them from one. */
class BackupFragment : CrDroidPreferenceFragment(), BackupActions {

    private lateinit var model: BackupViewModel

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> result.document?.let { model.export(it) } }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> result.document?.let { model.open(it) } }

    private val ActivityResult.document: Uri?
        get() = if (resultCode == Activity.RESULT_OK) data?.data else null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requireActivity().setTitle(R.string.backup_title)
        model = ViewModelProvider(this)[BackupViewModel::class.java]
        model.load(requireActivity())
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = spoofComposeView(requireContext()).apply {
        setContent { SettingsTheme { BackupContent(model, this@BackupFragment) } }
    }

    override fun onExport() {
        val date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
        exportLauncher.pick(Intent(Intent.ACTION_CREATE_DOCUMENT)
            .setType("application/json")
            .putExtra(Intent.EXTRA_TITLE, "crdroid-settings-$date.json"))
    }

    override fun onImport() {
        // Not every file manager knows the type of the file, so its content is checked instead
        importLauncher.pick(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"))
    }

    override fun onRestartSystemUi() {
        SystemUtils.restartSystemUI(requireContext().applicationContext)
    }

    private fun ActivityResultLauncher<Intent>.pick(intent: Intent) {
        try {
            launch(intent.addCategory(Intent.CATEGORY_OPENABLE))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No file picker", e)
            Toast.makeText(requireContext(), R.string.backup_error_no_picker, Toast.LENGTH_LONG)
                .show()
        }
    }

    override fun getMetricsCategory(): Int = MetricsProto.MetricsEvent.CRDROID_SETTINGS

    private companion object {
        const val TAG = "BackupFragment"
    }
}
