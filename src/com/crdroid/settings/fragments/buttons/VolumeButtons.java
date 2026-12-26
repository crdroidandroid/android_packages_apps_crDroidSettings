/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.fragments.buttons;

import android.content.Context;
import android.os.Bundle;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settings.R;
import com.android.settingslib.search.SearchIndexable;

import com.crdroid.settings.utils.DeviceUtils;
import com.crdroid.settings.utils.TelephonyUtils;

import java.util.ArrayList;
import java.util.List;

import lineageos.providers.LineageSettings;

@SearchIndexable
public class VolumeButtons extends ButtonPageFragment {

    private static final String KEY_WAKE_SCREEN = "volume_wake_screen";
    private static final String KEY_ANSWER_CALL = "volume_answer_call";
    private static final String KEY_MUSIC_CONTROLS = "volbtn_music_controls";
    private static final String KEY_CURSOR_CONTROL = "volume_key_cursor_control";
    private static final String KEY_SWAP_BUTTONS = "swap_volume_buttons";

    private ListPreference mCursorControl;
    private SwitchPreferenceCompat mSwapButtons;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mCursorControl = findPreference(KEY_CURSOR_CONTROL);
        initList(mCursorControl, Settings.System.getInt(getContentResolver(),
                Settings.System.VOLUME_KEY_CURSOR_CONTROL, 0));

        mSwapButtons = findPreference(KEY_SWAP_BUTTONS);
        mSwapButtons.setChecked(LineageSettings.System.getInt(getContentResolver(),
                LineageSettings.System.SWAP_VOLUME_KEYS_ON_ROTATION, 0) > 0);

        final SwitchPreferenceCompat wakeScreen = findPreference(KEY_WAKE_SCREEN);
        if (wakeScreen != null) {
            findPreference(KEY_MUSIC_CONTROLS).setDependency(KEY_WAKE_SCREEN);
            wakeScreen.setDisableDependentsState(true);
        }
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference == mCursorControl) {
            final String value = (String) newValue;
            mCursorControl.setSummary(
                    mCursorControl.getEntries()[mCursorControl.findIndexOfValue(value)]);
            Settings.System.putInt(getContentResolver(),
                    Settings.System.VOLUME_KEY_CURSOR_CONTROL, Integer.parseInt(value));
            return true;
        }
        return super.onPreferenceChange(preference, newValue);
    }

    @Override
    public boolean onPreferenceTreeClick(Preference preference) {
        if (preference == mSwapButtons) {
            /* The native inputflinger service uses the same logic of:
             *   1 - the volume rocker is on one the sides, relative to the natural
             *       orientation of the display (true for all phones and most tablets)
             *   2 - the volume rocker is on the top or bottom, relative to the
             *       natural orientation of the display (true for some tablets)
             *   0 - the re-orient functionality is disabled
             */
            LineageSettings.System.putInt(getContentResolver(),
                    LineageSettings.System.SWAP_VOLUME_KEYS_ON_ROTATION,
                    mSwapButtons.isChecked() ? getResources().getInteger(
                            R.integer.config_volumeRockerVsDisplayOrientation) : 0);
        }
        return super.onPreferenceTreeClick(preference);
    }

    @Override
    protected PageSearchIndexProvider getSearchProvider() {
        return SEARCH_INDEX_DATA_PROVIDER;
    }

    /**
     * For search
     */
    public static final PageSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new PageSearchIndexProvider(R.xml.crdroid_settings_button_volume) {

                @Override
                protected boolean isPageSearchEnabled(Context context) {
                    return DeviceUtils.hasVolumeKeys(context);
                }

                @Override
                protected List<String> getUnavailableKeys(Context context) {
                    final List<String> keys = new ArrayList<>();
                    if (!DeviceUtils.canWakeUsingVolumeKeys(context)) {
                        keys.add(KEY_WAKE_SCREEN);
                    }
                    if (!TelephonyUtils.isVoiceCapable(context)) {
                        keys.add(KEY_ANSWER_CALL);
                    }
                    return keys;
                }
            };
}
