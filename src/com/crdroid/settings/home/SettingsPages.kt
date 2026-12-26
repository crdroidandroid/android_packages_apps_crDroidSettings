/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.home

import android.content.Context
import android.content.res.XmlResourceParser
import androidx.annotation.StringRes
import androidx.annotation.XmlRes
import androidx.fragment.app.Fragment
import com.android.settings.R
import com.android.settingslib.search.Indexable
import com.crdroid.settings.fragments.About
import com.crdroid.settings.fragments.Buttons
import com.crdroid.settings.fragments.LockScreen
import com.crdroid.settings.fragments.Miscellaneous
import com.crdroid.settings.fragments.Notifications
import com.crdroid.settings.fragments.QuickSettings
import com.crdroid.settings.fragments.Sound
import com.crdroid.settings.fragments.StatusBar
import com.crdroid.settings.fragments.UserInterface
import com.crdroid.settings.fragments.buttons.BackButton
import com.crdroid.settings.fragments.buttons.CameraButton
import com.crdroid.settings.fragments.buttons.HomeButton
import com.crdroid.settings.fragments.buttons.MenuButton
import com.crdroid.settings.fragments.buttons.PowerButton
import com.crdroid.settings.fragments.buttons.PowerMenuActions
import com.crdroid.settings.fragments.buttons.RecentsButton
import com.crdroid.settings.fragments.buttons.SearchButton
import com.crdroid.settings.fragments.buttons.VolumeButtons
import com.crdroid.settings.fragments.lockscreen.MediaArtSettings
import com.crdroid.settings.fragments.lockscreen.PulseSettings
import com.crdroid.settings.fragments.misc.SensorBlock
import com.crdroid.settings.fragments.notifications.notificationlight.BatteryLightSettings
import com.crdroid.settings.fragments.notifications.notificationlight.NotificationLightSettings
import com.crdroid.settings.fragments.quicksettings.LayoutSettings
import com.crdroid.settings.fragments.quicksettings.QsHeaderImageSettings
import com.crdroid.settings.fragments.quicksettings.ShadeLayoutSettings
import com.crdroid.settings.fragments.statusbar.BatteryBar
import com.crdroid.settings.fragments.statusbar.Clock
import com.crdroid.settings.fragments.statusbar.ClockChipSettings
import com.crdroid.settings.fragments.statusbar.DynamicBar
import com.crdroid.settings.fragments.statusbar.DynamicBarLyrics
import com.crdroid.settings.fragments.statusbar.NetworkTrafficSettings
import com.crdroid.settings.fragments.ui.DozeSettings
import com.crdroid.settings.fragments.ui.EdgeLightSettings
import com.crdroid.settings.fragments.ui.GradientSettings
import com.crdroid.settings.fragments.ui.MonetSettings
import com.crdroid.settings.fragments.ui.SettingsIcon
import com.crdroid.settings.fragments.ui.SmartPixels
import com.crdroid.settings.fragments.ui.doze.AODSchedule
import com.crdroid.settings.utils.DeviceUtils
import org.xmlpull.v1.XmlPullParser

/** A page of settings, and what search needs to know about it. */
class SettingsPage(
    val fragment: Class<out Fragment>,
    @StringRes val title: Int,
    @XmlRes val xml: Int,
    /** Knows which of the settings this device does not have. */
    val provider: Indexable.SearchIndexProvider? = null,
    /** Whether the page can be reached on this device. */
    val isAvailable: (Context) -> Boolean = { true },
)

object SettingsPages {

    val home: Map<HomeTarget, SettingsPage> by lazy {
        mapOf(
            HomeTarget.STATUS_BAR to SettingsPage(
                StatusBar::class.java, R.string.statusbar_title,
                R.xml.crdroid_settings_statusbar, StatusBar.SEARCH_INDEX_DATA_PROVIDER),
            HomeTarget.QUICK_SETTINGS to SettingsPage(
                QuickSettings::class.java, R.string.quicksettings_title,
                R.xml.crdroid_settings_quicksettings, QuickSettings.SEARCH_INDEX_DATA_PROVIDER),
            HomeTarget.LOCK_SCREEN to SettingsPage(
                LockScreen::class.java, R.string.lockscreen_title,
                R.xml.crdroid_settings_lockscreen, LockScreen.SEARCH_INDEX_DATA_PROVIDER),
            HomeTarget.NOTIFICATIONS to SettingsPage(
                Notifications::class.java, R.string.notifications_title,
                R.xml.crdroid_settings_notifications, Notifications.SEARCH_INDEX_DATA_PROVIDER),
            HomeTarget.BUTTONS to SettingsPage(
                Buttons::class.java, R.string.button_title,
                R.xml.crdroid_settings_button, Buttons.SEARCH_INDEX_DATA_PROVIDER),
            HomeTarget.INTERFACE to SettingsPage(
                UserInterface::class.java, R.string.ui_title,
                R.xml.crdroid_settings_ui, UserInterface.SEARCH_INDEX_DATA_PROVIDER),
            HomeTarget.SOUND to SettingsPage(
                Sound::class.java, R.string.sound_title,
                R.xml.crdroid_settings_sound, Sound.SEARCH_INDEX_DATA_PROVIDER),
            HomeTarget.MISC to SettingsPage(
                Miscellaneous::class.java, R.string.misc_title,
                R.xml.crdroid_settings_misc, Miscellaneous.SEARCH_INDEX_DATA_PROVIDER),
            HomeTarget.GET_INVOLVED to SettingsPage(
                About::class.java, R.string.home_dock_get_involved,
                R.xml.crdroid_settings_about, About.SEARCH_INDEX_DATA_PROVIDER),
        )
    }

    /** Pages that are opened from the ones in [home], by the one they belong to. */
    val nested: Map<HomeTarget, List<SettingsPage>> by lazy {
        mapOf(
            HomeTarget.BUTTONS to listOf(
                SettingsPage(PowerButton::class.java, R.string.hardware_keys_power_key_title,
                    R.xml.crdroid_settings_button_power, PowerButton.SEARCH_INDEX_DATA_PROVIDER),
                SettingsPage(VolumeButtons::class.java, R.string.hardware_keys_volume_keys_title,
                    R.xml.crdroid_settings_button_volume, VolumeButtons.SEARCH_INDEX_DATA_PROVIDER),
                SettingsPage(HomeButton::class.java, R.string.hardware_keys_home_key_title,
                    R.xml.crdroid_settings_button_home, HomeButton.SEARCH_INDEX_DATA_PROVIDER),
                SettingsPage(BackButton::class.java, R.string.hardware_keys_back_key_title,
                    R.xml.crdroid_settings_button_back, BackButton.SEARCH_INDEX_DATA_PROVIDER),
                SettingsPage(RecentsButton::class.java, R.string.hardware_keys_appswitch_key_title,
                    R.xml.crdroid_settings_button_app_switch,
                    RecentsButton.SEARCH_INDEX_DATA_PROVIDER),
                SettingsPage(MenuButton::class.java, R.string.hardware_keys_menu_key_title,
                    R.xml.crdroid_settings_button_menu, MenuButton.SEARCH_INDEX_DATA_PROVIDER),
                SettingsPage(SearchButton::class.java, R.string.hardware_keys_assist_key_title,
                    R.xml.crdroid_settings_button_assist, SearchButton.SEARCH_INDEX_DATA_PROVIDER),
                SettingsPage(CameraButton::class.java, R.string.hardware_keys_camera_key_title,
                    R.xml.crdroid_settings_button_camera, CameraButton.SEARCH_INDEX_DATA_PROVIDER),
                SettingsPage(PowerMenuActions::class.java, R.string.power_menu_title,
                    R.xml.power_menu, isAvailable = { DeviceUtils.hasPowerKey() }),
            ),
            HomeTarget.STATUS_BAR to listOf(
                SettingsPage(Clock::class.java, R.string.status_bar_clock_title,
                    R.xml.status_bar_clock),
                SettingsPage(ClockChipSettings::class.java, R.string.statusbar_clock_chip_title,
                    R.xml.clock_chip_settings),
                SettingsPage(BatteryBar::class.java, R.string.battery_bar_title, R.xml.battery_bar),
                SettingsPage(DynamicBar::class.java, R.string.dynamic_bar, R.xml.dynamic_bar),
                SettingsPage(DynamicBarLyrics::class.java, R.string.dynamic_bar_lyrics_title,
                    R.xml.dynamic_bar_lyrics),
                SettingsPage(NetworkTrafficSettings::class.java,
                    R.string.network_traffic_settings_title, R.xml.network_traffic_settings),
            ),
            HomeTarget.QUICK_SETTINGS to listOf(
                SettingsPage(ShadeLayoutSettings::class.java, R.string.shade_layout_title,
                    R.xml.shade_layout_settings, ShadeLayoutSettings.SEARCH_INDEX_DATA_PROVIDER),
                SettingsPage(QsHeaderImageSettings::class.java, R.string.qs_header_image_title,
                    R.xml.qs_header_image_settings,
                    QsHeaderImageSettings.SEARCH_INDEX_DATA_PROVIDER),
                SettingsPage(LayoutSettings::class.java, R.string.qs_layout_columns_rows_title,
                    R.xml.qs_layout_settings, LayoutSettings.SEARCH_INDEX_DATA_PROVIDER),
            ),
            HomeTarget.LOCK_SCREEN to listOf(
                SettingsPage(PulseSettings::class.java, R.string.pulse_settings_title,
                    R.xml.pulse_settings),
                SettingsPage(MediaArtSettings::class.java, R.string.ls_media_art_title,
                    R.xml.media_art_settings),
            ),
            HomeTarget.INTERFACE to listOf(
                SettingsPage(DozeSettings::class.java, R.string.doze_display_title,
                    R.xml.doze_settings, DozeSettings.SEARCH_INDEX_DATA_PROVIDER),
                SettingsPage(AODSchedule::class.java, R.string.always_on_display_schedule_title,
                    R.xml.always_on_display_schedule,
                    isAvailable = { "always_on_display_schedule" !in
                        DozeSettings.SEARCH_INDEX_DATA_PROVIDER.getNonIndexableKeys(it) }),
                SettingsPage(EdgeLightSettings::class.java, R.string.edge_light_title,
                    R.xml.edge_light_settings),
                SettingsPage(GradientSettings::class.java, R.string.gradient_settings_title,
                    R.xml.gradient_settings),
                SettingsPage(MonetSettings::class.java, R.string.monet_title,
                    R.xml.monet_engine, MonetSettings.SEARCH_INDEX_DATA_PROVIDER),
                SettingsPage(SettingsIcon::class.java, R.string.settings_icon_title,
                    R.xml.settings_icons),
                SettingsPage(SmartPixels::class.java, R.string.smart_pixels_title,
                    R.xml.smart_pixels),
            ),
            HomeTarget.NOTIFICATIONS to listOf(
                SettingsPage(NotificationLightSettings::class.java,
                    R.string.notification_light_title,
                    R.xml.notification_light_settings,
                    NotificationLightSettings.SEARCH_INDEX_DATA_PROVIDER),
                SettingsPage(BatteryLightSettings::class.java, R.string.battery_light_title,
                    R.xml.battery_light_settings, BatteryLightSettings.SEARCH_INDEX_DATA_PROVIDER),
            ),
            HomeTarget.MISC to listOf(
                SettingsPage(SensorBlock::class.java, R.string.sensor_block_title,
                    R.xml.sensor_block_settings),
            ),
        )
    }

    /** Reads every setting this device has. Slow, not for the main thread. */
    fun loadEntries(context: Context): List<SearchEntry> =
        (home.values + nested.values.flatten()).filter { it.isAvailable(context) }
            .flatMap { readPage(context, it) }

    private fun readPage(context: Context, page: SettingsPage): List<SearchEntry> {
        val missing = page.provider?.getNonIndexableKeys(context)?.toSet().orEmpty()
        val pageTitle = context.getString(page.title)
        val entries = mutableListOf<SearchEntry>()
        context.resources.getXml(page.xml).use { parser ->
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType != XmlPullParser.START_TAG || !isSetting(parser.name)) continue
                val key = parser.text(context, "key") ?: continue
                val title = parser.text(context, "title") ?: continue
                if (key in missing) continue
                entries += SearchEntry(
                    key = key,
                    title = title,
                    summary = parser.text(context, "summary"),
                    icon = parser.getAttributeResourceValue(ANDROID_NS, "icon", 0),
                    page = pageTitle,
                    fragment = page.fragment.name,
                )
            }
        }
        return entries
    }

    /** Leaves out the groups, and the intents and extras inside preferences. */
    private fun isSetting(tag: String): Boolean =
        !tag.endsWith("PreferenceScreen") && !tag.endsWith("PreferenceCategory") &&
            !tag.endsWith("FooterPreference") && tag != "intent" && tag != "extra"

    private fun XmlResourceParser.text(context: Context, attribute: String): String? {
        val resource = getAttributeResourceValue(ANDROID_NS, attribute, 0)
        return if (resource != 0) context.getString(resource)
        else getAttributeValue(ANDROID_NS, attribute)
    }

    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
}
