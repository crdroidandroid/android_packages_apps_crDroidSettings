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

import java.util.ArrayList;
import java.util.List;

import lineageos.providers.LineageSettings;

@SearchIndexable
public class BackButton extends ButtonPageFragment {

    private static final String KEY_WAKE_SCREEN = "back_wake_screen";
    private static final String KEY_LONG_PRESS = "hardware_keys_back_long_press";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        initActionList(KEY_LONG_PRESS,
                LineageSettings.System.KEY_BACK_LONG_PRESS_ACTION,
                getDefaultAction(
                        org.lineageos.platform.internal.R.integer.config_longPressOnBackBehavior));
    }

    @Override
    protected PageSearchIndexProvider getSearchProvider() {
        return SEARCH_INDEX_DATA_PROVIDER;
    }

    /**
     * For search
     */
    public static final PageSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new PageSearchIndexProvider(R.xml.crdroid_settings_button_back) {

                @Override
                protected boolean isPageSearchEnabled(Context context) {
                    return DeviceUtils.hasBackKey(context);
                }

                @Override
                protected List<String> getUnavailableKeys(Context context) {
                    final List<String> keys = new ArrayList<>();
                    if (!DeviceUtils.canWakeUsingBackKey(context)) {
                        keys.add(KEY_WAKE_SCREEN);
                    }
                    return keys;
                }
            };
}
