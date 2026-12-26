/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.backup

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.SystemProperties
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.settings.R
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface BackupStage {
    data object Idle : BackupStage
    class Exported(val statuses: Map<String, ItemStatus>) : BackupStage
    /** The file was checked, and waits for the user to agree. */
    class Preview(val plan: SettingsBackup.Plan) : BackupStage
    class Imported(
        val statuses: Map<String, ItemStatus>,
        val unknown: List<String>,
    ) : BackupStage
}

/** Keeps the outcome across configuration changes, which importing can cause. */
class BackupViewModel(application: Application) : AndroidViewModel(application) {

    private val resolver get() = getApplication<Application>().contentResolver

    /** Null until the pages were read. */
    var items by mutableStateOf<List<BackupItem>?>(null)
        private set
    var stage by mutableStateOf<BackupStage>(BackupStage.Idle)
        private set
    var busy by mutableStateOf(false)
        private set
    @get:StringRes
    var error by mutableStateOf<Int?>(null)
        private set

    /** Reads the settings this device has. Needs a [context] with a display. */
    fun load(context: Context) {
        if (items != null || busy) return
        launchTask { items = withContext(Dispatchers.IO) { BackupCatalog.load(context) } }
    }

    fun export(uri: Uri) {
        val items = items ?: return
        launchTask(R.string.backup_error_write) {
            val export = withContext(Dispatchers.IO) {
                SettingsBackup.export(resolver, items, SystemProperties.get(PROP_VERSION),
                    System.currentTimeMillis()).also { export ->
                    val stream = resolver.openOutputStream(uri, "wt")
                        ?: throw IOException("No stream")
                    stream.use { it.write(BackupFile.write(export.content)) }
                }
            }
            stage = BackupStage.Exported(export.statuses)
        }
    }

    /** Checks the file. Changes nothing on the device. */
    fun open(uri: Uri) {
        val items = items ?: return
        stage = BackupStage.Idle
        launchTask(R.string.backup_error_read) {
            val plan = withContext(Dispatchers.IO) {
                val stream = resolver.openInputStream(uri) ?: throw IOException("No stream")
                val bytes = stream.use { it.readNBytes(BackupFile.MAX_BYTES + 1) }
                SettingsBackup.plan(resolver, items, BackupFile.read(bytes))
            }
            stage = BackupStage.Preview(plan)
        }
    }

    fun importPlan() {
        val plan = (stage as? BackupStage.Preview)?.plan ?: return
        launchTask(R.string.backup_error_import) {
            // Does not suspend in between, so leaving the page does not stop it halfway
            val statuses = withContext(Dispatchers.IO) { SettingsBackup.apply(resolver, plan) }
            stage = BackupStage.Imported(statuses, plan.unknown)
        }
    }

    fun cancelImport() {
        if (!busy) stage = BackupStage.Idle
    }

    fun dismissError() {
        error = null
    }

    private fun launchTask(@StringRes onError: Int? = null, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: BackupFile.DamagedException) {
                Log.w(TAG, "Damaged file", e)
                error = R.string.backup_error_damaged
            } catch (e: BackupFile.TooNewException) {
                error = R.string.backup_error_too_new
            } catch (e: Exception) {
                if (onError == null || e is CancellationException) throw e
                // A document can be on a provider that fails in any way it likes
                Log.w(TAG, "Failed", e)
                error = onError
            } finally {
                busy = false
            }
        }
    }

    private companion object {
        const val TAG = "BackupViewModel"
        const val PROP_VERSION = "ro.crdroid.build.version"
    }
}
