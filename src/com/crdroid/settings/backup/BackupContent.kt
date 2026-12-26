/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.backup

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.android.settings.R
import com.crdroid.settings.fragments.misc.SpoofAction
import com.crdroid.settings.fragments.misc.SpoofActionRow
import com.crdroid.settings.fragments.misc.SpoofDialog
import com.crdroid.settings.fragments.misc.SpoofDimens
import com.crdroid.settings.fragments.misc.SpoofGroup
import com.crdroid.settings.fragments.misc.SpoofPrimaryAction
import com.crdroid.settings.fragments.misc.SpoofRow
import com.crdroid.settings.fragments.misc.SpoofShapes
import com.crdroid.settings.fragments.misc.SpoofingLoadingBox
import com.crdroid.settings.fragments.misc.spoofBottomInset
import com.crdroid.settings.fragments.misc.toolbarNestedScroll
import com.crdroid.settings.home.SettingsPages
import java.text.DateFormat
import java.util.Date

interface BackupActions {
    fun onExport()
    fun onImport()
    fun onRestartSystemUi()
}

private class NotCarriedOver(@StringRes val title: Int, @StringRes val reason: Int)

private val NOT_CARRIED_OVER = listOf(
    NotCarriedOver(R.string.backup_excluded_downloads, R.string.backup_excluded_downloads_reason),
    NotCarriedOver(R.string.backup_excluded_spoofing, R.string.backup_excluded_spoofing_reason),
    NotCarriedOver(R.string.backup_excluded_apps, R.string.backup_excluded_apps_reason),
    NotCarriedOver(R.string.backup_excluded_setup, R.string.backup_excluded_setup_reason),
    NotCarriedOver(R.string.backup_excluded_device, R.string.backup_excluded_device_reason),
    NotCarriedOver(R.string.backup_excluded_personal, R.string.backup_excluded_personal_reason),
)

@Composable
internal fun BackupContent(model: BackupViewModel, actions: BackupActions) {
    val catalog = model.items
    val stage = model.stage
    val statuses = when (stage) {
        BackupStage.Idle -> null
        is BackupStage.Exported -> stage.statuses
        is BackupStage.Preview -> stage.plan.statuses
        is BackupStage.Imported -> stage.statuses
    }
    val unknown = when (stage) {
        is BackupStage.Preview -> stage.plan.unknown
        is BackupStage.Imported -> stage.unknown
        else -> emptyList()
    }
    val categories = remember(catalog) { catalog.orEmpty().groupBy { it.category }.toList() }
    // What the user has to know about comes first, the full list is long
    val problems = remember(catalog, stage) {
        if (stage is BackupStage.Exported) {
            // That this device lacks a setting is not a failure to export it
            catalog.orEmpty().filter { statuses?.get(it.id) == ItemStatus.INVALID }
        } else {
            catalog.orEmpty().filter { statuses?.get(it.id)?.isProblem == true }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(stage) {
        if (stage != BackupStage.Idle) listState.scrollToItem(0)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().toolbarNestedScroll(),
        contentPadding = PaddingValues(
            start = SpoofDimens.ScreenInset, end = SpoofDimens.ScreenInset,
            top = 8.dp, bottom = 32.dp + spoofBottomInset()),
    ) {
        item(key = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StageCard(stage, unknown.size)
                StageActions(model, stage, actions)
            }
        }
        if (catalog == null) {
            item(key = "loading") { SpoofingLoadingBox(Modifier.padding(32.dp)) }
        }
        if (problems.isNotEmpty() || unknown.isNotEmpty()) {
            item(key = "problems") {
                SpoofGroup(
                    title = stringResource(
                        if (stage is BackupStage.Exported) R.string.backup_group_not_exported
                        else R.string.backup_group_not_imported),
                    collapsible = true,
                ) {
                    problems.forEach { item { ItemRow(it, statuses?.get(it.id)) } }
                    unknown.forEach { key ->
                        item {
                            SpoofRow(
                                title = key.take(MAX_KEY_LENGTH),
                                summary = stringResource(R.string.backup_status_unknown),
                                trailing = { StatusIcon(ItemStatus.INVALID) },
                            )
                        }
                    }
                }
            }
        }
        item(key = "excluded") {
            SpoofGroup(
                title = stringResource(R.string.backup_group_excluded),
                collapsible = true,
            ) {
                NOT_CARRIED_OVER.forEach {
                    item { SpoofRow(stringResource(it.title), summary = stringResource(it.reason)) }
                }
            }
        }
        items(categories, key = { (target, _) -> target.name }) { (target, settings) ->
            SpoofGroup(
                title = stringResource(SettingsPages.home.getValue(target).title),
                collapsible = true,
            ) {
                settings.forEach { item { ItemRow(it, statuses?.get(it.id)) } }
            }
        }
    }

    model.error?.let { error ->
        SpoofDialog(
            onDismissRequest = model::dismissError,
            title = stringResource(R.string.backup_error_title),
            text = { Text(stringResource(error)) },
            confirmButton = {
                TextButton(onClick = model::dismissError) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }
}

/** Says what the page is for, and then how it went. */
@Composable
private fun StageCard(stage: BackupStage, unknown: Int) {
    val title: String
    val lines: List<String>
    when (stage) {
        BackupStage.Idle -> {
            title = stringResource(R.string.backup_title)
            lines = listOf(stringResource(R.string.backup_intro))
        }
        is BackupStage.Exported -> {
            title = stringResource(R.string.backup_export_done)
            lines = listOfNotNull(
                count(R.plurals.backup_count_exported, stage.statuses, ItemStatus.EXPORTED),
                count(R.plurals.backup_count_not_set, stage.statuses, ItemStatus.NOT_SET),
                stringResource(R.string.backup_export_note),
            )
        }
        is BackupStage.Preview -> {
            title = stringResource(R.string.backup_preview_title)
            val content = stage.plan.content
            val source = content.rom.take(MAX_VERSION_LENGTH).takeIf { it.isNotBlank() }
                ?.let { stringResource(R.string.backup_preview_source, it, date(content.created)) }
            lines = listOfNotNull(source) + importCounts(stage.plan.statuses, unknown) +
                stringResource(R.string.backup_preview_note)
        }
        is BackupStage.Imported -> {
            title = stringResource(R.string.backup_import_done)
            lines = importCounts(stage.statuses, unknown) +
                stringResource(R.string.backup_import_note)
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = SpoofShapes.single,
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            lines.forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun importCounts(statuses: Map<String, ItemStatus>, unknown: Int): List<String> {
    val skipped = unknown + statuses.values.count { it.isProblem }
    return listOfNotNull(
        count(R.plurals.backup_count_ready, statuses, ItemStatus.READY),
        count(R.plurals.backup_count_imported, statuses, ItemStatus.IMPORTED),
        count(R.plurals.backup_count_same, statuses, ItemStatus.SAME),
        if (skipped == 0) null
        else pluralStringResource(R.plurals.backup_count_skipped, skipped, skipped),
    )
}

@Composable
private fun count(plural: Int, statuses: Map<String, ItemStatus>, status: ItemStatus): String? {
    val count = statuses.values.count { it == status }
    return if (count == 0) null else pluralStringResource(plural, count, count)
}

private fun date(time: Long): String =
    if (time <= 0) "?" else DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(time))

@Composable
private fun StageActions(model: BackupViewModel, stage: BackupStage, actions: BackupActions) {
    val ready = model.items != null && !model.busy
    if (stage is BackupStage.Preview) {
        val hasChanges = stage.plan.statuses.values.any { it == ItemStatus.READY }
        SpoofPrimaryAction(
            text = stringResource(R.string.backup_import_confirm),
            icon = Icons.Rounded.Check,
            onClick = model::importPlan,
            enabled = hasChanges,
            loading = model.busy,
        )
        SpoofActionRow(listOf(
            SpoofAction(
                text = stringResource(android.R.string.cancel),
                icon = Icons.Rounded.Close,
                enabled = ready,
                onClick = model::cancelImport,
            ),
        ))
        return
    }
    if (stage is BackupStage.Imported && stage.statuses.values.any { it == ItemStatus.IMPORTED }) {
        SpoofPrimaryAction(
            text = stringResource(R.string.backup_restart_systemui),
            icon = Icons.Rounded.Refresh,
            onClick = actions::onRestartSystemUi,
        )
    }
    SpoofActionRow(listOf(
        SpoofAction(
            text = stringResource(R.string.backup_export),
            icon = Icons.Rounded.UploadFile,
            enabled = ready,
            onClick = actions::onExport,
        ),
        SpoofAction(
            text = stringResource(R.string.backup_import),
            icon = Icons.Rounded.FileOpen,
            enabled = ready,
            onClick = actions::onImport,
        ),
    ))
}

@Composable
private fun ItemRow(item: BackupItem, status: ItemStatus?) {
    // Before anything was exported or imported, only what this device lacks is worth a note
    val shown = status ?: ItemStatus.UNSUPPORTED.takeIf { !item.supported }
    val note = shown?.let { stringResource(it.label) }
    SpoofRow(
        title = item.title,
        summary = if (note == null) item.page
        else stringResource(R.string.backup_item_summary, item.page, note),
        trailing = shown?.let { { StatusIcon(it) } },
    )
}

/** The row says the same in words, so this is not read out. */
@Composable
private fun StatusIcon(status: ItemStatus) {
    val scheme = MaterialTheme.colorScheme
    val (icon, tint) = when (status) {
        ItemStatus.READY, ItemStatus.SAME, ItemStatus.IMPORTED, ItemStatus.EXPORTED ->
            Icons.Rounded.Check to scheme.primary
        ItemStatus.NOT_IN_FILE, ItemStatus.NOT_SET ->
            Icons.Rounded.Remove to scheme.onSurfaceVariant
        ItemStatus.UNSUPPORTED, ItemStatus.INVALID, ItemStatus.FAILED ->
            Icons.Rounded.Close to scheme.error
    }
    Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = tint)
}

@get:StringRes
private val ItemStatus.label: Int
    get() = when (this) {
        ItemStatus.READY -> R.string.backup_status_ready
        ItemStatus.SAME -> R.string.backup_status_same
        ItemStatus.IMPORTED -> R.string.backup_status_imported
        ItemStatus.EXPORTED -> R.string.backup_status_exported
        ItemStatus.NOT_IN_FILE -> R.string.backup_status_not_in_file
        ItemStatus.NOT_SET -> R.string.backup_status_not_set
        ItemStatus.UNSUPPORTED -> R.string.backup_status_unsupported
        ItemStatus.INVALID -> R.string.backup_status_invalid
        ItemStatus.FAILED -> R.string.backup_status_failed
    }

private const val MAX_KEY_LENGTH = 64
private const val MAX_VERSION_LENGTH = 24
