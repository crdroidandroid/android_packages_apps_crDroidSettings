/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.fragments.buttons;

import android.content.Context;
import android.os.Bundle;

import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settingslib.search.SearchIndexable;

import com.crdroid.settings.utils.DeviceUtils;

import java.util.ArrayList;
import java.util.List;

@SearchIndexable
public class CameraButton extends ButtonPageFragment {

    private static final String KEY_WAKE_SCREEN = "camera_wake_screen";
    private static final String KEY_SLEEP_ON_RELEASE = "camera_sleep_on_release";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final Preference sleepOnRelease = findPreference(KEY_SLEEP_ON_RELEASE);
        if (sleepOnRelease != null && findPreference(KEY_WAKE_SCREEN) != null) {
            sleepOnRelease.setDependency(KEY_WAKE_SCREEN);
        }
    }

    @Override
    protected PageSearchIndexProvider getSearchProvider() {
        return SEARCH_INDEX_DATA_PROVIDER;
    }

    /**
     * For search
     */
    public static final PageSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new PageSearchIndexProvider(R.xml.crdroid_settings_button_camera) {

                @Override
                protected boolean isPageSearchEnabled(Context context) {
                    return DeviceUtils.hasCameraKey(context);
                }

                @Override
                protected List<String> getUnavailableKeys(Context context) {
                    final List<String> keys = new ArrayList<>();
                    if (!DeviceUtils.canWakeUsingCameraKey(context)) {
                        keys.add(KEY_WAKE_SCREEN);
                    }
                    // Only show 'Camera sleep on release' if the device has a focus key
                    if (context.getResources().getBoolean(org.lineageos.platform.internal
                            .R.bool.config_singleStageCameraKey)) {
                        keys.add(KEY_SLEEP_ON_RELEASE);
                    }
                    return keys;
                }
            };
}
