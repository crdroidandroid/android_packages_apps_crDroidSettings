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
package com.crdroid.settings.fragments.lockscreen;

import android.content.Context;
import android.content.ContentResolver;
import android.graphics.Color;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.Preference.OnPreferenceChangeListener;
import androidx.preference.SwitchPreferenceCompat;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.crdroid.settings.fragments.CrDroidPreferenceFragment;
import com.crdroid.settings.utils.DeviceUtils;

public class PulseSettings extends CrDroidPreferenceFragment
        implements OnPreferenceChangeListener {

    private static final String KEY_LOCKSCREEN_PULSE = "lockscreen_pulse_enabled";
    private static final String KEY_NAVIGATION_PULSE = "navigation_pulse_enabled";
    private static final String KEY_PULSE_BASS_HAPTICS = "pulse_bass_haptics";

    private static final String[] STYLE_KEYS = {
        KEY_PULSE_BASS_HAPTICS,
        "pulse_renderer",
        "pulse_rounded_bars",
        "pulse_color",
        "pulse_custom_color",
        "pulse_bar_count",
        "pulse_height_multiplier",
    };

    private SwitchPreferenceCompat mLockscreenPulse;
    private SwitchPreferenceCompat mNavigationPulse;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.pulse_settings);

        boolean hapticAvailable = DeviceUtils.hasVibrator(getContext());
        if (!hapticAvailable) {
            getPreferenceScreen().removePreference(findPreference(KEY_PULSE_BASS_HAPTICS));
        }

        mLockscreenPulse = findPreference(KEY_LOCKSCREEN_PULSE);
        mLockscreenPulse.setOnPreferenceChangeListener(this);
        mNavigationPulse = findPreference(KEY_NAVIGATION_PULSE);
        mNavigationPulse.setOnPreferenceChangeListener(this);

        updateStylePrefs(mLockscreenPulse.isChecked() || mNavigationPulse.isChecked());
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        boolean enabled = (Boolean) newValue;
        if (preference == mLockscreenPulse) {
            updateStylePrefs(enabled || mNavigationPulse.isChecked());
        } else if (preference == mNavigationPulse) {
            updateStylePrefs(enabled || mLockscreenPulse.isChecked());
        }
        return true;
    }

    private void updateStylePrefs(boolean enabled) {
        for (String key : STYLE_KEYS) {
            Preference pref = findPreference(key);
            if (pref != null) {
                pref.setEnabled(enabled);
            }
        }
    }

    public static void reset(Context context) {
        ContentResolver resolver = context.getContentResolver();
        Settings.Secure.putIntForUser(resolver,
                Settings.Secure.LOCKSCREEN_PULSE_ENABLED, 0, UserHandle.USER_CURRENT);
        Settings.Secure.putIntForUser(resolver,
                Settings.Secure.AMBIENT_PULSE_ENABLED, 1, UserHandle.USER_CURRENT);
        Settings.Secure.putIntForUser(resolver,
                Settings.Secure.NAVIGATION_PULSE_ENABLED, 0, UserHandle.USER_CURRENT);
        Settings.Secure.putIntForUser(resolver,
                Settings.Secure.PULSE_BAR_COUNT, 32, UserHandle.USER_CURRENT);
        Settings.Secure.putIntForUser(resolver,
                Settings.Secure.PULSE_ROUNDED_BARS, 0, UserHandle.USER_CURRENT);
        Settings.Secure.putStringForUser(resolver,
                Settings.Secure.PULSE_COLOR, "lavalamp", UserHandle.USER_CURRENT);
        Settings.Secure.putIntForUser(resolver,
                Settings.Secure.PULSE_CUSTOM_COLOR, Color.WHITE, UserHandle.USER_CURRENT);
        Settings.Secure.putStringForUser(resolver,
                Settings.Secure.PULSE_RENDERER, "solid", UserHandle.USER_CURRENT);
       Settings.Secure.putIntForUser(resolver,
                Settings.Secure.PULSE_BASS_HAPTICS, 0, UserHandle.USER_CURRENT);
       Settings.Secure.putIntForUser(resolver,
                Settings.Secure.PULSE_HEIGHT_MULTIPLIER, 100, UserHandle.USER_CURRENT);
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }
}
