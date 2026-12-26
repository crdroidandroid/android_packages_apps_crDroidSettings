/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.backup

import android.content.ContentResolver
import android.util.Log

/** What happened, or is about to happen, to a setting. */
enum class ItemStatus {
    /** In the file and valid. */
    READY,
    /** In the file, but this device already has that value. */
    SAME,
    IMPORTED,
    EXPORTED,
    /** Not in the file, left alone. */
    NOT_IN_FILE,
    /** Never changed on this device, so there is nothing to export. */
    NOT_SET,
    /** This device does not have the setting. */
    UNSUPPORTED,
    /** The value is not one this build knows. */
    INVALID,
    /** The value was not stored. */
    FAILED;

    val isProblem get() = this == UNSUPPORTED || this == INVALID || this == FAILED
}

object SettingsBackup {

    class Export(val content: BackupFile.Content, val statuses: Map<String, ItemStatus>)

    /** A checked file. Nothing has been changed yet. */
    class Plan(
        val content: BackupFile.Content,
        val statuses: Map<String, ItemStatus>,
        /** Names of the settings in the file that this build does not have or does not import. */
        val unknown: List<String>,
        internal val writes: List<Pair<BackupItem, String>>,
    )

    fun export(
        resolver: ContentResolver,
        items: List<BackupItem>,
        rom: String,
        now: Long,
    ): Export {
        val settings = linkedMapOf<String, MutableMap<String, String>>()
        val statuses = items.associate { item ->
            val value = item.table.get(resolver, item.key)
            item.id to when {
                !item.supported -> ItemStatus.UNSUPPORTED
                value == null -> ItemStatus.NOT_SET
                !item.rule.accepts(value) -> ItemStatus.INVALID
                else -> {
                    settings.getOrPut(item.table.id) { linkedMapOf() }[item.key] = value
                    ItemStatus.EXPORTED
                }
            }
        }
        return Export(BackupFile.Content(rom, now, settings), statuses)
    }

    /** Checks every setting in the file. Only what passes here can be written by [apply]. */
    fun plan(
        resolver: ContentResolver,
        items: List<BackupItem>,
        content: BackupFile.Content,
    ): Plan {
        val writes = mutableListOf<Pair<BackupItem, String>>()
        val statuses = items.associate { item ->
            val value = content.settings[item.table.id]?.get(item.key)
            item.id to when {
                value == null -> ItemStatus.NOT_IN_FILE
                !item.supported -> ItemStatus.UNSUPPORTED
                !item.rule.accepts(value) -> ItemStatus.INVALID
                item.table.get(resolver, item.key) == value -> ItemStatus.SAME
                else -> {
                    writes += item to value
                    ItemStatus.READY
                }
            }
        }
        val known = items.mapTo(HashSet()) { it.id }
        val unknown = content.settings.flatMap { (table, values) ->
            values.keys.filter { "$table/$it" !in known }
        }
        return Plan(content, statuses, unknown, writes)
    }

    /** Writes the planned values and reads each one back. */
    fun apply(resolver: ContentResolver, plan: Plan): Map<String, ItemStatus> =
        plan.statuses + plan.writes.associate { (item, value) ->
            val stored = try {
                item.table.put(resolver, item.key, value) &&
                    item.table.get(resolver, item.key) == value
            } catch (e: RuntimeException) {
                // The settings providers check some values themselves
                Log.w(TAG, "Unable to import ${item.id}", e)
                false
            }
            item.id to if (stored) ItemStatus.IMPORTED else ItemStatus.FAILED
        }

    private const val TAG = "SettingsBackup"
}
