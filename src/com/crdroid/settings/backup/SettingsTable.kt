/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.backup

import android.content.ContentResolver
import android.os.SystemProperties
import android.os.UserHandle
import android.provider.Settings
import lineageos.providers.LineageSettings

/** Where a setting is stored. The [id] is written to exported files and must not change. */
enum class SettingsTable(val id: String) {
    SYSTEM("system") {
        override fun get(resolver: ContentResolver, key: String): String? =
            Settings.System.getStringForUser(resolver, key, UserHandle.USER_CURRENT)

        override fun put(resolver: ContentResolver, key: String, value: String) =
            Settings.System.putStringForUser(resolver, key, value, UserHandle.USER_CURRENT)
    },
    SECURE("secure") {
        override fun get(resolver: ContentResolver, key: String): String? =
            Settings.Secure.getStringForUser(resolver, key, UserHandle.USER_CURRENT)

        override fun put(resolver: ContentResolver, key: String, value: String) =
            Settings.Secure.putStringForUser(resolver, key, value, UserHandle.USER_CURRENT)
    },
    GLOBAL("global") {
        override fun get(resolver: ContentResolver, key: String): String? =
            Settings.Global.getString(resolver, key)

        override fun put(resolver: ContentResolver, key: String, value: String) =
            Settings.Global.putString(resolver, key, value)
    },
    LINEAGE_SYSTEM("lineage_system") {
        override fun get(resolver: ContentResolver, key: String): String? =
            LineageSettings.System.getStringForUser(resolver, key, UserHandle.USER_CURRENT)

        override fun put(resolver: ContentResolver, key: String, value: String) =
            LineageSettings.System.putStringForUser(resolver, key, value, UserHandle.USER_CURRENT)
    },
    LINEAGE_SECURE("lineage_secure") {
        override fun get(resolver: ContentResolver, key: String): String? =
            LineageSettings.Secure.getStringForUser(resolver, key, UserHandle.USER_CURRENT)

        override fun put(resolver: ContentResolver, key: String, value: String) =
            LineageSettings.Secure.putStringForUser(resolver, key, value, UserHandle.USER_CURRENT)
    },
    /** Switches only: the switch stores true and false here, but the file has 1 and 0. */
    PROPERTY("property") {
        override fun get(resolver: ContentResolver, key: String): String? =
            SystemProperties.get(key).takeIf { it.isNotEmpty() }
                ?.let { if (SystemProperties.getBoolean(key, false)) "1" else "0" }

        override fun put(resolver: ContentResolver, key: String, value: String): Boolean {
            SystemProperties.set(key, (value == "1").toString())
            return true
        }
    };

    /** The stored value, or null if the setting was never changed. */
    abstract fun get(resolver: ContentResolver, key: String): String?

    abstract fun put(resolver: ContentResolver, key: String, value: String): Boolean
}
