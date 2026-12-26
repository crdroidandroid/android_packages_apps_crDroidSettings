/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.fragments.buttons;

import android.content.Context;
import android.os.Bundle;

import com.android.settings.R;
import com.android.settingslib.search.SearchIndexable;

import com.crdroid.settings.utils.DeviceUtils;

import org.lineageos.internal.util.DeviceKeysConstants.Action;

import java.util.ArrayList;
import java.util.List;

import lineageos.providers.LineageSettings;

@SearchIndexable
public class RecentsButton extends ButtonPageFragment {

    private static final String KEY_WAKE_SCREEN = "app_switch_wake_screen";
    private static final String KEY_PRESS = "hardware_keys_app_switch_press";
    private static final String KEY_LONG_PRESS = "hardware_keys_app_switch_long_press";
    private static final String KEY_DOUBLE_TAP = "hardware_keys_app_switch_double_tap";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        initActionList(KEY_PRESS,
                LineageSettings.System.KEY_APP_SWITCH_ACTION,
                Action.APP_SWITCH);
        initActionList(KEY_LONG_PRESS,
                LineageSettings.System.KEY_APP_SWITCH_LONG_PRESS_ACTION,
                getDefaultAction(
                        org.lineageos.platform.internal.R.integer.config_longPressOnAppSwitchBehavior));
        initActionList(KEY_DOUBLE_TAP,
                LineageSettings.System.KEY_APP_SWITCH_DOUBLE_TAP_ACTION,
                Action.LAST_APP);
    }

    @Override
    protected PageSearchIndexProvider getSearchProvider() {
        return SEARCH_INDEX_DATA_PROVIDER;
    }

    /**
     * For search
     */
    public static final PageSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new PageSearchIndexProvider(R.xml.crdroid_settings_button_app_switch) {

                @Override
                protected boolean isPageSearchEnabled(Context context) {
                    return DeviceUtils.hasAppSwitchKey(context);
                }

                @Override
                protected List<String> getUnavailableKeys(Context context) {
                    final List<String> keys = new ArrayList<>();
                    if (!DeviceUtils.canWakeUsingAppSwitchKey(context)) {
                        keys.add(KEY_WAKE_SCREEN);
                    }
                    return keys;
                }
            };
}
