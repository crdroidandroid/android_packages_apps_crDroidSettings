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
public class MenuButton extends ButtonPageFragment {

    private static final String KEY_WAKE_SCREEN = "menu_wake_screen";
    private static final String KEY_PRESS = "hardware_keys_menu_press";
    private static final String KEY_LONG_PRESS = "hardware_keys_menu_long_press";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        initActionList(KEY_PRESS,
                LineageSettings.System.KEY_MENU_ACTION,
                Action.MENU);
        initActionList(KEY_LONG_PRESS,
                LineageSettings.System.KEY_MENU_LONG_PRESS_ACTION,
                DeviceUtils.hasAssistKey(getContext()) ? Action.NOTHING : Action.APP_SWITCH);
    }

    @Override
    protected PageSearchIndexProvider getSearchProvider() {
        return SEARCH_INDEX_DATA_PROVIDER;
    }

    /**
     * For search
     */
    public static final PageSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new PageSearchIndexProvider(R.xml.crdroid_settings_button_menu) {

                @Override
                protected boolean isPageSearchEnabled(Context context) {
                    return DeviceUtils.hasMenuKey(context);
                }

                @Override
                protected List<String> getUnavailableKeys(Context context) {
                    final List<String> keys = new ArrayList<>();
                    if (!DeviceUtils.canWakeUsingMenuKey(context)) {
                        keys.add(KEY_WAKE_SCREEN);
                    }
                    return keys;
                }
            };
}
