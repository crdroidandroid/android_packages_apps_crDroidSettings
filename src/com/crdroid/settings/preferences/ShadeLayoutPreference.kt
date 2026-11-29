/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.preferences

import android.content.Context
import android.os.UserHandle
import android.provider.Settings
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.RadioButton
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R

class ShadeLayoutPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : Preference(context, attrs) {

    private var split = false

    init {
        layoutResource = R.layout.preference_shade_layout
        isSelectable = false
    }

    override fun onAttached() {
        super.onAttached()
        split = Settings.System.getIntForUser(
            context.contentResolver, Settings.System.QS_DUAL_SHADE, 0,
            UserHandle.USER_CURRENT) != 0
        notifyDependencyChange(shouldDisableDependents())
    }

    override fun shouldDisableDependents(): Boolean = !split || super.shouldDisableDependents()

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        holder.isDividerAllowedAbove = false
        holder.isDividerAllowedBelow = false

        bindOption(holder, R.id.shade_layout_combined, R.id.shade_layout_combined_label,
            R.id.shade_layout_combined_radio, !split) { setSplit(false) }
        bindOption(holder, R.id.shade_layout_split, R.id.shade_layout_split_label,
            R.id.shade_layout_split_radio, split) { setSplit(true) }

        (holder.findViewById(R.id.shade_layout_description) as? TextView)?.setText(
            if (split) R.string.shade_layout_split_summary
            else R.string.shade_layout_combined_summary
        )
    }

    private fun bindOption(
        holder: PreferenceViewHolder,
        containerId: Int,
        labelId: Int,
        radioId: Int,
        checked: Boolean,
        onSelect: () -> Unit,
    ) {
        holder.findViewById(containerId)?.apply {
            setOnClickListener { onSelect() }
            isEnabled = this@ShadeLayoutPreference.isEnabled
        }
        (holder.findViewById(radioId) as? RadioButton)?.isChecked = checked
        (holder.findViewById(labelId) as? TextView)?.setTextColor(
            resolveColor(
                if (checked) android.R.attr.colorAccent else android.R.attr.textColorSecondary
            )
        )
    }

    private fun setSplit(value: Boolean) {
        if (split == value) return
        split = value
        Settings.System.putIntForUser(
            context.contentResolver, Settings.System.QS_DUAL_SHADE, if (value) 1 else 0,
            UserHandle.USER_CURRENT)
        notifyDependencyChange(shouldDisableDependents())
        notifyChanged()
    }

    private fun resolveColor(attr: Int): Int {
        val value = TypedValue()
        context.theme.resolveAttribute(attr, value, true)
        return if (value.resourceId != 0) context.getColor(value.resourceId) else value.data
    }
}
