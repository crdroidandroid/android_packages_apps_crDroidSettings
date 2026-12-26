/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.crdroid.settings.fragments;

import com.android.settings.SettingsPreferenceFragment;

import com.crdroid.settings.utils.CompactToolbar;

/** Base of the crDroid pages. */
public abstract class CrDroidPreferenceFragment extends SettingsPreferenceFragment {

    @Override
    public void onStart() {
        super.onStart();
        CompactToolbar.apply(requireActivity());
    }
}
