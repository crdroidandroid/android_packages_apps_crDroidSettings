/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.backup

import android.content.Context
import android.content.res.XmlResourceParser
import android.provider.Settings
import androidx.fragment.app.Fragment
import com.android.settings.R
import com.crdroid.settings.fragments.buttons.LaunchAppAction
import com.crdroid.settings.fragments.misc.SensorBlock
import com.crdroid.settings.fragments.quicksettings.QsHeaderImageSettings
import com.crdroid.settings.fragments.statusbar.DynamicBar
import com.crdroid.settings.fragments.ui.DozeSettings
import com.crdroid.settings.fragments.ui.MonetSettings
import com.crdroid.settings.fragments.ui.doze.AODSchedule
import com.crdroid.settings.home.HomeTarget
import com.crdroid.settings.home.SettingsPage
import com.crdroid.settings.home.SettingsPages
import com.crdroid.settings.preferences.QSTileIconShapes
import com.crdroid.settings.utils.DeviceUtils
import java.text.SimpleDateFormat
import java.util.Locale
import lineageos.providers.LineageSettings
import org.xmlpull.v1.XmlPullParser

/** A setting that can be exported and imported. */
class BackupItem(
    val table: SettingsTable,
    val key: String,
    val title: String,
    /** The page the setting is on, and the part of the home screen that page belongs to. */
    val page: String,
    val category: HomeTarget,
    /** Whether this device has the setting. */
    val supported: Boolean,
    val rule: ValueRule,
) {
    val id = "${table.id}/$key"
}

/**
 * Finds the settings that can be carried over.
 *
 * Only a setting that is a single stored value, takes effect without further work and has a known
 * set of valid values is included. Preferences that name their table in their class are found in
 * the pages by themselves, so new settings need no change here. Other preferences are left out
 * unless they are listed in [specials].
 */
object BackupCatalog {

    /** Pages whose settings need more than a stored value, or make no sense without the rest. */
    private val excludedPages = setOf<Class<out Fragment>>(
        AODSchedule::class.java,
        DozeSettings::class.java,
        MonetSettings::class.java,
        QsHeaderImageSettings::class.java,
        SensorBlock::class.java,
    )

    /** Ambient display settings that are not on the pages above. */
    private val excludedKeys = setOf(
        "doze_always_on_wallpaper_enabled",
        "pulse_on_new_tracks",
    )

    /** Where a preference is really stored, if its class does not tell. */
    private class Special(val table: SettingsTable, val key: String, val rule: ValueRule)

    /** Reads the pages. Slow, not for the main thread. Needs a context with a display. */
    fun load(context: Context): List<BackupItem> {
        val specials = specials(context)
        val missing = missingWithoutProvider(context)
        return SettingsPages.home.flatMap { (target, page) ->
            (listOf(page) + SettingsPages.nested[target].orEmpty())
                .filter { it.fragment !in excludedPages }
                .flatMap { readPage(context, target, it, specials, missing) }
        }.distinctBy { it.id }
    }

    private fun readPage(
        context: Context,
        target: HomeTarget,
        page: SettingsPage,
        specials: Map<String, Special>,
        missingEverywhere: Set<String>,
    ): List<BackupItem> {
        val available = page.isAvailable(context)
        val missing = page.provider?.getNonIndexableKeys(context)?.toSet().orEmpty() +
            missingEverywhere
        val pageTitle = context.getString(page.title)
        val items = mutableListOf<BackupItem>()
        context.resources.getXml(page.xml).use { parser ->
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType != XmlPullParser.START_TAG) continue
                val key = parser.text(context, "key") ?: continue
                if (key in excludedKeys) continue
                val source = specials[key] ?: standard(context, parser, key) ?: continue
                items += BackupItem(
                    table = source.table,
                    key = source.key,
                    title = parser.text(context, "title") ?: pageTitle,
                    page = pageTitle,
                    category = target,
                    supported = available && key !in missing && parser.meetsConfig(context),
                    rule = source.rule,
                )
            }
        }
        if (page.fragment == DynamicBar::class.java) {
            // One value holds all the event switches of the page
            items += BackupItem(
                table = SettingsTable.SECURE,
                key = Settings.Secure.AX_DYNAMIC_BAR_EVENTS,
                title = context.getString(R.string.backup_dynamic_bar_events),
                page = pageTitle,
                category = target,
                supported = available,
                rule = ValueRules.idArray(DynamicBar.EVENT_TYPE_IDS),
            )
        }
        return items
    }

    /** A preference whose class names its table, and whose valid values are in the XML. */
    private fun standard(context: Context, parser: XmlResourceParser, key: String): Special? {
        val type = parser.name.substringAfterLast('.')
        val table = when {
            type.startsWith("LineageSystemSetting") -> SettingsTable.LINEAGE_SYSTEM
            type.startsWith("LineageSecureSetting") -> SettingsTable.LINEAGE_SECURE
            type.startsWith("SystemSetting") -> SettingsTable.SYSTEM
            type.startsWith("SecureSetting") -> SettingsTable.SECURE
            type.startsWith("GlobalSetting") -> SettingsTable.GLOBAL
            type == "SystemPropertySwitchPreference" -> SettingsTable.PROPERTY
            else -> return null
        }
        val rule = when {
            type.endsWith("SwitchPreference") -> ValueRules.toggle
            type.endsWith("ColorPickerPreference") -> ValueRules.color
            type.endsWith("SeekBarPreference") -> {
                val max = parser.text(context, "max")?.toIntOrNull() ?: return null
                val min = parser.text(context, "min")?.toIntOrNull() ?: 0
                ValueRules.range(min, max)
            }
            type.endsWith("ListPreference") -> {
                val values = parser.resource("entryValues")
                if (values == 0) return null
                ValueRules.oneOf(context.resources.getStringArray(values).asList())
            }
            else -> return null
        }
        return Special(table, key, rule)
    }

    private fun specials(context: Context): Map<String, Special> {
        val resources = context.resources
        // "Open app" needs an app to go with it, which may not be installed
        val action = ValueRules.oneOf(resources.getStringArray(R.array.hardware_keys_action_values)
            .filterNot { LaunchAppAction.isLaunchApp(it) })
        fun action(key: String) = Special(SettingsTable.LINEAGE_SYSTEM, key, action)
        fun system(key: String, rule: ValueRule) = Special(SettingsTable.SYSTEM, key, rule)

        return mapOf(
            "hardware_keys_home_long_press" to
                action(LineageSettings.System.KEY_HOME_LONG_PRESS_ACTION),
            "hardware_keys_home_double_tap" to
                action(LineageSettings.System.KEY_HOME_DOUBLE_TAP_ACTION),
            "hardware_keys_back_long_press" to
                action(LineageSettings.System.KEY_BACK_LONG_PRESS_ACTION),
            "hardware_keys_menu_press" to action(LineageSettings.System.KEY_MENU_ACTION),
            "hardware_keys_menu_long_press" to
                action(LineageSettings.System.KEY_MENU_LONG_PRESS_ACTION),
            "hardware_keys_assist_press" to action(LineageSettings.System.KEY_ASSIST_ACTION),
            "hardware_keys_assist_long_press" to
                action(LineageSettings.System.KEY_ASSIST_LONG_PRESS_ACTION),
            "hardware_keys_app_switch_press" to
                action(LineageSettings.System.KEY_APP_SWITCH_ACTION),
            "hardware_keys_app_switch_long_press" to
                action(LineageSettings.System.KEY_APP_SWITCH_LONG_PRESS_ACTION),
            "hardware_keys_app_switch_double_tap" to
                action(LineageSettings.System.KEY_APP_SWITCH_DOUBLE_TAP_ACTION),
            "three_fingers_swipe" to
                action(LineageSettings.System.KEY_THREE_FINGERS_SWIPE_ACTION),
            "home_answer_call" to Special(
                SettingsTable.LINEAGE_SECURE,
                LineageSettings.Secure.RING_HOME_BUTTON_BEHAVIOR,
                ValueRules.oneOf(listOf(
                    LineageSettings.Secure.RING_HOME_BUTTON_BEHAVIOR_DO_NOTHING.toString(),
                    LineageSettings.Secure.RING_HOME_BUTTON_BEHAVIOR_ANSWER.toString(),
                )),
            ),
            "power_end_call" to Special(
                SettingsTable.SECURE,
                Settings.Secure.INCALL_POWER_BUTTON_BEHAVIOR,
                ValueRules.oneOf(listOf(
                    Settings.Secure.INCALL_POWER_BUTTON_BEHAVIOR_SCREEN_OFF.toString(),
                    Settings.Secure.INCALL_POWER_BUTTON_BEHAVIOR_HANGUP.toString(),
                )),
            ),
            "volume_key_cursor_control" to system(
                Settings.System.VOLUME_KEY_CURSOR_CONTROL,
                ValueRules.oneOf(
                    resources.getStringArray(R.array.volbtn_cursor_control_values).asList()),
            ),
            // A clock in the center would be behind a centered cutout
            "status_bar_clock" to Special(
                SettingsTable.LINEAGE_SYSTEM,
                LineageSettings.System.STATUS_BAR_CLOCK,
                ValueRules.oneOf(resources.getStringArray(
                    if (DeviceUtils.hasCenteredCutout(context))
                        R.array.status_bar_clock_position_values_notch
                    else R.array.status_bar_clock_position_values).asList()),
            ),
            "status_bar_clock_date_format" to
                system(Settings.System.STATUS_BAR_CLOCK_DATE_FORMAT, dateFormat),
            "status_bar_logo_style" to system("status_bar_logo_style", ValueRules.range(
                0, resources.getStringArray(R.array.statusbar_logo_drawables).lastIndex)),
            "statusbar_clock_chip" to system("statusbar_clock_chip", ValueRules.range(
                0, resources.getStringArray(R.array.statusbar_clock_chip_drawables).lastIndex)),
            "qs_tile_icon_shape" to
                system("qs_tile_icon_shape", ValueRule(QSTileIconShapes::isKnownKey)),
            "qs_dual_shade" to system(Settings.System.QS_DUAL_SHADE, ValueRules.toggle),
            "ax_dynamic_bar_lyrics_translate_to" to Special(
                SettingsTable.SECURE,
                Settings.Secure.AX_DYNAMIC_BAR_LYRICS_TRANSLATE_TO,
                // Blank follows the system language
                ValueRules.oneOf(resources.getStringArray(
                    R.array.dynamic_bar_lyrics_translate_to_values).asList() + ""),
            ),
        )
    }

    /** The user can type a format, and one that does not parse would break the status bar. */
    private val dateFormat = ValueRule { value ->
        value.length <= MAX_DATE_FORMAT_LENGTH && try {
            SimpleDateFormat(value, Locale.ROOT)
            true
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    /** Settings that pages hide on some devices without telling search about it. */
    private fun missingWithoutProvider(context: Context): Set<String> = buildSet {
        if (!DeviceUtils.hasVibrator(context)) {
            add(Settings.Secure.AX_DYNAMIC_BAR_HAPTICS)
            add("pulse_bass_haptics")
        }
        if (!DynamicBar.hasCenterCutout(context)) add(Settings.Secure.AX_DYNAMIC_BAR_CENTER_ISLAND)
    }

    /** Whether the condition some preferences have in the XML is true on this device. */
    private fun XmlResourceParser.meetsConfig(context: Context): Boolean {
        val config = resource("requiresConfig")
        return config == 0 || context.resources.getBoolean(config)
    }

    /** Attributes are looked up by name alone, as the pages use several namespaces for them. */
    private fun XmlResourceParser.find(attribute: String): Int =
        (0 until attributeCount).firstOrNull { getAttributeName(it) == attribute } ?: -1

    private fun XmlResourceParser.resource(attribute: String): Int {
        val index = find(attribute)
        return if (index < 0) 0 else getAttributeResourceValue(index, 0)
    }

    private fun XmlResourceParser.text(context: Context, attribute: String): String? {
        val index = find(attribute)
        if (index < 0) return null
        val resource = getAttributeResourceValue(index, 0)
        return if (resource != 0) context.getString(resource) else getAttributeValue(index)
    }

    private const val MAX_DATE_FORMAT_LENGTH = 64
}
