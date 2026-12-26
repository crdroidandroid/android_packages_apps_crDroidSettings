/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.fragments.buttons;

import android.content.Context;
import android.os.Bundle;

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
public class HomeButton extends ButtonPageFragment {

    private static final String KEY_WAKE_SCREEN = "home_wake_screen";
    private static final String KEY_ANSWER_CALL = "home_answer_call";
    private static final String KEY_LONG_PRESS = "hardware_keys_home_long_press";
    private static final String KEY_DOUBLE_TAP = "hardware_keys_home_double_tap";

    private SwitchPreferenceCompat mAnswerCall;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mAnswerCall = findPreference(KEY_ANSWER_CALL);

        initActionList(KEY_LONG_PRESS,
                LineageSettings.System.KEY_HOME_LONG_PRESS_ACTION,
                getDefaultAction(
                        org.lineageos.platform.internal.R.integer.config_longPressOnHomeBehavior));
        initActionList(KEY_DOUBLE_TAP,
                LineageSettings.System.KEY_HOME_DOUBLE_TAP_ACTION,
                getDefaultAction(
                        org.lineageos.platform.internal.R.integer.config_doubleTapOnHomeBehavior));
    }

    @Override
    public void onResume() {
        super.onResume();

        if (mAnswerCall != null) {
            final int behavior = LineageSettings.Secure.getInt(getContentResolver(),
                    LineageSettings.Secure.RING_HOME_BUTTON_BEHAVIOR,
                    LineageSettings.Secure.RING_HOME_BUTTON_BEHAVIOR_DEFAULT);
            mAnswerCall.setChecked(
                    behavior == LineageSettings.Secure.RING_HOME_BUTTON_BEHAVIOR_ANSWER);
        }
    }

    @Override
    public boolean onPreferenceTreeClick(Preference preference) {
        if (preference == mAnswerCall) {
            LineageSettings.Secure.putInt(getContentResolver(),
                    LineageSettings.Secure.RING_HOME_BUTTON_BEHAVIOR, mAnswerCall.isChecked()
                            ? LineageSettings.Secure.RING_HOME_BUTTON_BEHAVIOR_ANSWER
                            : LineageSettings.Secure.RING_HOME_BUTTON_BEHAVIOR_DO_NOTHING);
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
            new PageSearchIndexProvider(R.xml.crdroid_settings_button_home) {

                @Override
                protected boolean isPageSearchEnabled(Context context) {
                    return DeviceUtils.hasHomeKey(context);
                }

                @Override
                protected List<String> getUnavailableKeys(Context context) {
                    final List<String> keys = new ArrayList<>();
                    if (!DeviceUtils.canWakeUsingHomeKey(context)) {
                        keys.add(KEY_WAKE_SCREEN);
                    }
                    if (!TelephonyUtils.isVoiceCapable(context)) {
                        keys.add(KEY_ANSWER_CALL);
                    }
                    return keys;
                }
            };
}
