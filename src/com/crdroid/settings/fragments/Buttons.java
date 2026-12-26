/*
 * Copyright (C) 2016-2026 crDroid Android Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.crdroid.settings.fragments;

import android.content.ContentResolver;
import android.content.Context;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;

import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;

import com.android.internal.logging.nano.MetricsProto;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

import com.crdroid.settings.fragments.buttons.ButtonBacklightBrightness;
import com.crdroid.settings.fragments.buttons.PowerMenuActions;
import com.crdroid.settings.utils.DeviceUtils;

import java.util.ArrayList;
import java.util.List;

import lineageos.hardware.LineageHardwareManager;
import lineageos.providers.LineageSettings;

/** Lists the hardware buttons of the device, and the options shared by all of them. */
@SearchIndexable
public class Buttons extends SettingsPreferenceFragment implements
        Preference.OnPreferenceChangeListener {
    private static final String TAG = "Buttons";

    private static final String HWKEYS_DISABLED = "hardware_keys_disable";
    private static final String KEY_SWAP_CAPACITIVE_KEYS = "swap_capacitive_keys";
    private static final String KEY_ANBI = "anbi_enabled";
    private static final String KEY_BUTTON_BACKLIGHT = "button_backlight";
    private static final String KEY_CLICK_PARTIAL_SCREENSHOT = "click_partial_screenshot";
    private static final String KEY_ADDITIONAL_BUTTONS = "additional_buttons";

    private static final String KEY_PAGE_POWER = "button_page_power";
    private static final String KEY_PAGE_VOLUME = "button_page_volume";
    private static final String KEY_PAGE_HOME = "button_page_home";
    private static final String KEY_PAGE_BACK = "button_page_back";
    private static final String KEY_PAGE_APP_SWITCH = "button_page_app_switch";
    private static final String KEY_PAGE_MENU = "button_page_menu";
    private static final String KEY_PAGE_ASSIST = "button_page_assist";
    private static final String KEY_PAGE_CAMERA = "button_page_camera";

    private SwitchPreferenceCompat mHardwareKeysDisable;
    private SwitchPreferenceCompat mAnbi;
    private ButtonBacklightBrightness mBacklight;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.crdroid_settings_button);
        for (String key : getUnavailableKeys(getContext())) {
            removePreference(key);
        }

        mHardwareKeysDisable = findPreference(HWKEYS_DISABLED);
        mAnbi = findPreference(KEY_ANBI);
        mBacklight = findPreference(KEY_BUTTON_BACKLIGHT);

        if (mHardwareKeysDisable != null) {
            mHardwareKeysDisable.setOnPreferenceChangeListener(this);
            updateDependents(Settings.System.getIntForUser(getContentResolver(),
                    Settings.System.HARDWARE_KEYS_DISABLE, 0, UserHandle.USER_CURRENT) == 1);
        }
    }

    private void updateDependents(boolean keysDisabled) {
        if (mAnbi != null) {
            mAnbi.setEnabled(!keysDisabled);
        }
        if (mBacklight != null) {
            mBacklight.setEnabled(!keysDisabled);
        }
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference == mHardwareKeysDisable) {
            updateDependents((Boolean) newValue);
            return true;
        }
        return false;
    }

    /** Keys of the buttons and options this device does not have. */
    private static List<String> getUnavailableKeys(Context context) {
        final List<String> keys = new ArrayList<>();

        final boolean hasHomeKey = DeviceUtils.hasHomeKey(context);
        final boolean hasBackKey = DeviceUtils.hasBackKey(context);
        final boolean hasMenuKey = DeviceUtils.hasMenuKey(context);
        final boolean hasAssistKey = DeviceUtils.hasAssistKey(context);
        final boolean hasAppSwitchKey = DeviceUtils.hasAppSwitchKey(context);

        if (!DeviceUtils.hasPowerKey()) keys.add(KEY_PAGE_POWER);
        if (!hasHomeKey) keys.add(KEY_PAGE_HOME);
        if (!hasBackKey) keys.add(KEY_PAGE_BACK);
        if (!hasAppSwitchKey) keys.add(KEY_PAGE_APP_SWITCH);
        if (!hasMenuKey) keys.add(KEY_PAGE_MENU);
        if (!hasAssistKey) keys.add(KEY_PAGE_ASSIST);
        if (!DeviceUtils.hasCameraKey(context)) keys.add(KEY_PAGE_CAMERA);
        if (!DeviceUtils.hasVolumeKeys(context)) {
            keys.add(KEY_PAGE_VOLUME);
            keys.add(KEY_CLICK_PARTIAL_SCREENSHOT);
        }

        if (!isKeyDisablerSupported(context)) keys.add(HWKEYS_DISABLED);
        if (!isKeySwapperSupported(context)) keys.add(KEY_SWAP_CAPACITIVE_KEYS);
        if (!hasHomeKey && !hasBackKey && !hasMenuKey && !hasAssistKey && !hasAppSwitchKey) {
            keys.add(KEY_ANBI);
        }
        if (!DeviceUtils.hasButtonBacklightSupport(context)
                && !DeviceUtils.hasKeyboardBacklightSupport(context)) {
            keys.add(KEY_BUTTON_BACKLIGHT);
        }
        return keys;
    }

    private static boolean isKeyDisablerSupported(Context context) {
        final LineageHardwareManager hardware = LineageHardwareManager.getInstance(context);
        return hardware.isSupported(LineageHardwareManager.FEATURE_KEY_DISABLE);
    }

    private static boolean isKeySwapperSupported(Context context) {
        final LineageHardwareManager hardware = LineageHardwareManager.getInstance(context);
        return hardware.isSupported(LineageHardwareManager.FEATURE_KEY_SWAP);
    }

    public static void reset(Context mContext) {
        ContentResolver resolver = mContext.getContentResolver();
        LineageSettings.System.putIntForUser(resolver,
                LineageSettings.System.CLICK_PARTIAL_SCREENSHOT, 0, UserHandle.USER_CURRENT);
        LineageSettings.System.putIntForUser(resolver,
                LineageSettings.System.TORCH_LONG_PRESS_POWER_GESTURE, 0, UserHandle.USER_CURRENT);
        LineageSettings.System.putIntForUser(resolver,
                LineageSettings.System.TORCH_LONG_PRESS_POWER_TIMEOUT, 0, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.POWER_LONG_PRESS_SQUEEZE, 1, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.HARDWARE_KEYS_DISABLE, 0, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.SWAP_CAPACITIVE_KEYS, 0, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.ANBI_ENABLED, 0, UserHandle.USER_CURRENT);
        ButtonBacklightBrightness.reset(mContext);
        PowerMenuActions.reset(mContext);
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }

    /**
     * For search
     */
    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.crdroid_settings_button) {

                @Override
                public List<String> getNonIndexableKeys(Context context) {
                    final List<String> keys = super.getNonIndexableKeys(context);
                    keys.addAll(getUnavailableKeys(context));
                    keys.add(KEY_ADDITIONAL_BUTTONS);
                    return keys;
                }
            };
}
