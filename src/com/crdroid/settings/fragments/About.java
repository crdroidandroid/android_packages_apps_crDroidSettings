/*
 * Copyright (C) 2016-2025 crDroid Android Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.crdroid.settings.fragments;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;

import androidx.preference.Preference;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;
import com.android.settingslib.widget.LayoutPreference;

import java.util.Map;

/** The "Get involved" page. */
@SearchIndexable
public class About extends SettingsPreferenceFragment {

    public static final String TAG = "About";

    public static final String URL_COMMUNITY = "https://t.me/crDroidAndroid";

    private static final String KEY_CRDROID_SHARE = "crdroid_share";

    private static final Map<String, String> LINKS = Map.of(
            "crdroid_telegram_channel", "https://t.me/crDroidUpdates",
            "crdroid_website", "https://crdroid.net",
            "crdroid_translate", "https://crdroid.net/translations.php",
            "crdroid_source", "https://github.com/crdroidandroid",
            "crdroid_buildserversponsor", "https://www.interserver.net/r/836686",
            "crdroid_sponsor", "https://www.scopehosts.com");

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.crdroid_settings_about);

        final LayoutPreference share = findPreference(KEY_CRDROID_SHARE);
        share.findViewById(R.id.share_button).setOnClickListener(v -> share());
    }

    @Override
    public boolean onPreferenceTreeClick(Preference preference) {
        final String url = LINKS.get(String.valueOf(preference.getKey()));
        if (url != null) {
            launchUrl(getActivity(), url);
            return true;
        }
        return super.onPreferenceTreeClick(preference);
    }

    private void share() {
        final Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, getString(R.string.share_message));
        startActivity(Intent.createChooser(intent, getString(R.string.share_chooser_title)));
    }

    public static void launchUrl(Context context, String url) {
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Log.w(TAG, "No app can open " + url);
        }
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }

    /**
     * For search
     */
    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.crdroid_settings_about);
}
