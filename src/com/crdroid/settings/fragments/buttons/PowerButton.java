/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.fragments.buttons;

import android.content.Context;
import android.os.Bundle;
import android.provider.Settings;

import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settings.R;
import com.android.settingslib.search.SearchIndexable;

import com.crdroid.settings.utils.DeviceUtils;
import com.crdroid.settings.utils.TelephonyUtils;

import java.util.ArrayList;
import java.util.List;

@SearchIndexable
public class PowerButton extends ButtonPageFragment {

    private static final String KEY_END_CALL = "power_end_call";
    private static final String KEY_TORCH_GESTURE = "torch_long_press_power_gesture";
    private static final String KEY_TORCH_TIMEOUT = "torch_long_press_power_timeout";

    private SwitchPreferenceCompat mEndCall;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mEndCall = findPreference(KEY_END_CALL);
    }

    @Override
    public void onResume() {
        super.onResume();

        if (mEndCall != null) {
            final int behavior = Settings.Secure.getInt(getContentResolver(),
                    Settings.Secure.INCALL_POWER_BUTTON_BEHAVIOR,
                    Settings.Secure.INCALL_POWER_BUTTON_BEHAVIOR_DEFAULT);
            mEndCall.setChecked(
                    behavior == Settings.Secure.INCALL_POWER_BUTTON_BEHAVIOR_HANGUP);
        }
    }

    @Override
    public boolean onPreferenceTreeClick(Preference preference) {
        if (preference == mEndCall) {
            Settings.Secure.putInt(getContentResolver(),
                    Settings.Secure.INCALL_POWER_BUTTON_BEHAVIOR, mEndCall.isChecked()
                            ? Settings.Secure.INCALL_POWER_BUTTON_BEHAVIOR_HANGUP
                            : Settings.Secure.INCALL_POWER_BUTTON_BEHAVIOR_SCREEN_OFF);
            return true;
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
            new PageSearchIndexProvider(R.xml.crdroid_settings_button_power) {

                @Override
                protected boolean isPageSearchEnabled(Context context) {
                    return DeviceUtils.hasPowerKey();
                }

                @Override
                protected List<String> getUnavailableKeys(Context context) {
                    final List<String> keys = new ArrayList<>();
                    if (!TelephonyUtils.isVoiceCapable(context)) {
                        keys.add(KEY_END_CALL);
                    }
                    if (!DeviceUtils.deviceSupportsFlashLight(context)) {
                        keys.add(KEY_TORCH_GESTURE);
                        keys.add(KEY_TORCH_TIMEOUT);
                    }
                    return keys;
                }
            };
}
