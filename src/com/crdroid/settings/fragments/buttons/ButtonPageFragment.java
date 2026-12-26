/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.fragments.buttons;

import android.content.Context;
import android.os.Bundle;
import android.os.UserHandle;
import android.util.ArrayMap;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.search.BaseSearchIndexProvider;

import com.crdroid.settings.fragments.CrDroidPreferenceFragment;

import org.lineageos.internal.util.DeviceKeysConstants.Action;

import java.util.List;
import java.util.Map;

import lineageos.providers.LineageSettings;

/**
 * Base for the pages of a single hardware button. The options that do not apply to this device
 * are listed once, in {@link PageSearchIndexProvider}, and are both left out of search and
 * removed from the page.
 */
public abstract class ButtonPageFragment extends CrDroidPreferenceFragment implements
        Preference.OnPreferenceChangeListener {

    /** Key action lists of this page and the LineageSettings.System keys they control. */
    private final Map<String, String> mActionSettings = new ArrayMap<>();

    protected abstract PageSearchIndexProvider getSearchProvider();

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final PageSearchIndexProvider provider = getSearchProvider();
        addPreferencesFromResource(provider.getXmlRes());
        for (String key : provider.getUnavailableKeys(getContext())) {
            removePreference(key);
        }
    }

    @Override
    public void onResume() {
        super.onResume();

        // An app picked for "Open app" changes the action setting, so reload the lists.
        for (Map.Entry<String, String> entry : mActionSettings.entrySet()) {
            final ListPreference pref = findPreference(entry.getKey());
            if (pref == null) continue;
            final int value = LineageSettings.System.getIntForUser(getContentResolver(),
                    entry.getValue(), -1, UserHandle.USER_CURRENT);
            if (value >= 0) {
                pref.setValue(Integer.toString(value));
            }
            if (LaunchAppAction.isLaunchApp(pref.getValue())) {
                pref.setSummary(LaunchAppAction.getSummary(getContext(), entry.getValue()));
            } else {
                pref.setSummary(pref.getEntry());
            }
        }
    }

    /** Binds a key action list to the LineageSettings.System key it controls. */
    protected void initActionList(String key, String setting, Action defaultAction) {
        final ListPreference list = findPreference(key);
        if (list == null) return;
        mActionSettings.put(key, setting);
        initList(list, Action.fromSettings(getContentResolver(), setting,
                defaultAction).ordinal());
    }

    protected void initList(ListPreference list, int value) {
        list.setValue(Integer.toString(value));
        list.setSummary(list.getEntry());
        list.setOnPreferenceChangeListener(this);
    }

    protected Action getDefaultAction(int configResId) {
        return Action.fromIntSafe(getResources().getInteger(configResId));
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final String setting = mActionSettings.get(preference.getKey());
        if (setting == null) return false;

        if (LaunchAppAction.isLaunchApp(newValue)) {
            // The picker sets the action once an app is picked.
            LaunchAppAction.openPicker(getContext(), setting, preference.getTitle(),
                    getMetricsCategory());
            return false;
        }
        final ListPreference pref = (ListPreference) preference;
        final String value = (String) newValue;
        pref.setSummary(pref.getEntries()[pref.findIndexOfValue(value)]);
        LineageSettings.System.putInt(getContentResolver(), setting, Integer.parseInt(value));
        return true;
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }

    /** Search provider that also tells the page which options this device does not have. */
    public abstract static class PageSearchIndexProvider extends BaseSearchIndexProvider {

        private final int mXmlRes;

        protected PageSearchIndexProvider(int xmlRes) {
            super(xmlRes);
            mXmlRes = xmlRes;
        }

        int getXmlRes() {
            return mXmlRes;
        }

        /** Whether the device has this button at all. */
        @Override
        protected abstract boolean isPageSearchEnabled(Context context);

        /** Keys of the options that do not apply to this device. */
        protected abstract List<String> getUnavailableKeys(Context context);

        @Override
        public List<String> getNonIndexableKeys(Context context) {
            final List<String> keys = super.getNonIndexableKeys(context);
            keys.addAll(getUnavailableKeys(context));
            return keys;
        }
    }
}
