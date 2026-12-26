/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.crdroid.settings.utils;

import android.app.Activity;
import android.content.res.TypedArray;
import android.view.ViewGroup;
import android.widget.Toolbar;

import com.android.settingslib.collapsingtoolbar.R;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.CollapsingToolbarLayout;

/**
 * Replaces the tall collapsing header of Settings with a fixed one that has the title next to the
 * back button, so that pages start with their content.
 */
public final class CompactToolbar {

    private static final int BOTTOM_SPACE_DP = 8;

    private CompactToolbar() {}

    /** Safe to call more than once, and on activities that have no such header. */
    public static void apply(Activity activity) {
        final CollapsingToolbarLayout header = activity.findViewById(R.id.collapsing_toolbar);
        final Toolbar toolbar = activity.findViewById(R.id.action_bar);
        if (header == null || toolbar == null || !header.isTitleEnabled()) return;

        // Without a title of its own the header leaves it to the toolbar, which always has it
        header.setTitleEnabled(false);
        toolbar.setTitle(activity.getTitle());
        toolbar.setTitleTextAppearance(activity,
                R.style.SettingsLibCollapsingToolbarTitle_Collapsed);

        final TypedArray a = activity.obtainStyledAttributes(
                new int[] { android.R.attr.actionBarSize });
        final int toolbarHeight = a.getDimensionPixelSize(0, 0);
        a.recycle();

        final float density = activity.getResources().getDisplayMetrics().density;
        final ViewGroup.LayoutParams params = header.getLayoutParams();
        params.height = toolbarHeight + Math.round(BOTTOM_SPACE_DP * density);
        if (params instanceof AppBarLayout.LayoutParams) {
            ((AppBarLayout.LayoutParams) params).setScrollFlags(
                    AppBarLayout.LayoutParams.SCROLL_FLAG_NO_SCROLL);
        }
        header.setLayoutParams(params);
    }
}
