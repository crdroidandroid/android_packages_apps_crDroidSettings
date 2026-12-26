/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: GPL-3.0
 */

package com.crdroid.settings

import android.animation.ValueAnimator
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.TextView

import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat

import com.android.internal.logging.nano.MetricsProto
import com.android.settings.R
import com.android.settings.SettingsActivity
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.core.SubSettingLauncher
import com.android.settingslib.spa.framework.theme.SettingsTheme

import com.crdroid.settings.fragments.*
import com.crdroid.settings.fragments.about.ChangelogActivity
import com.crdroid.settings.fragments.about.DonateActivity
import com.crdroid.settings.home.DeviceKeys
import com.crdroid.settings.home.DockItem
import com.crdroid.settings.home.HomeActions
import com.crdroid.settings.home.HomeContent
import com.crdroid.settings.home.HomeRail
import com.crdroid.settings.home.HomeState
import com.crdroid.settings.home.HomeTarget
import com.crdroid.settings.home.PhoneHome
import com.crdroid.settings.home.SearchEntry
import com.crdroid.settings.home.SettingsPages
import com.crdroid.settings.utils.DeviceUtils

import com.google.android.material.appbar.AppBarLayout

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The home screen: a preview of the device whose parts open the matching settings.
 *
 * On phones every page opens on its own. On tablets the layout has a second pane, and pages open
 * next to the preview.
 */
class crDroidSettingsLayout : SettingsPreferenceFragment(), HomeActions,
    PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {

    private lateinit var state: HomeState

    /** Title of the page at the bottom of the detail pane's back stack. */
    private var detailTitle: CharSequence? = null

    /** The part of the home screen whose page is in the detail pane, highlighted there. */
    private var detailTarget: HomeTarget? = null
    private var hasDetailPane = false

    private val detailBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (!childFragmentManager.isStateSaved) childFragmentManager.popBackStack()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
        requireActivity().setTitle(R.string.crdroid_settings_title)
        detailTitle = savedInstanceState?.getCharSequence(STATE_DETAIL_TITLE)
        detailTarget = savedInstanceState?.getString(STATE_DETAIL_TARGET)
            ?.let { name -> HomeTarget.entries.find { it.name == name } }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val root = inflater.inflate(R.layout.crdroid_settings, container, false)
        hasDetailPane = root.findViewById<View>(R.id.home_detail) != null
        state = createState(requireContext())

        val content = root.findViewById<ComposeView>(R.id.home_content)
        if (hasDetailPane) {
            content.show { HomeContent(state, this, bottomPadding = 24.dp) }
            root.findViewById<ComposeView>(R.id.home_rail).show { HomeRail(state, this) }
        } else {
            content.show { PhoneHome(state, this) }
            closeDetailPane()
        }
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (hasDetailPane) setUpDetailPane(view) else trackHiddenHeight(view)
        loadEntries()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putCharSequence(STATE_DETAIL_TITLE, detailTitle)
        outState.putString(STATE_DETAIL_TARGET, detailTarget?.name)
    }

    private fun createState(context: Context): HomeState {
        val hasVolumeKeys = DeviceUtils.hasVolumeKeys(context)
        val canUpdate = context.packageManager.resolveActivity(UPDATER_INTENT, 0) != null
        return HomeState(
            isTablet = hasDetailPane,
            // The keys are the only way to the button settings, so there is always one
            keys = DeviceKeys(
                power = DeviceUtils.hasPowerKey() || !hasVolumeKeys,
                volume = hasVolumeKeys,
            ),
            dock = DockItem.entries.filter { it != DockItem.UPDATES || canUpdate },
            // Animators are off when the user asked for reduced motion
            showHints = ValueAnimator.areAnimatorsEnabled()
                && !homePreferences(context).getBoolean(PREF_HINTS_SEEN, false),
            showWelcome = !homePreferences(context).getBoolean(PREF_WELCOME_SEEN, false),
        )
    }

    private fun ComposeView.show(content: @Composable () -> Unit) {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        // Lets the content collapse the toolbar
        ViewCompat.setNestedScrollingEnabled(this, true)
        setContent { SettingsTheme { content() } }
    }

    private fun loadEntries() {
        val context = requireContext()
        viewLifecycleOwner.lifecycleScope.launch {
            val entries = withContext(Dispatchers.IO) { SettingsPages.loadEntries(context) }
            val perPage = entries.groupingBy { it.fragment }.eachCount()
            state.entries = entries
            state.counts = SettingsPages.home.mapValues { perPage[it.value.fragment.name] ?: 0 }
        }
    }

    /**
     * The activity sizes its content for the collapsed toolbar, so while the toolbar is expanded
     * the end of this view, where the bottom bar goes, is below the edge of the screen.
     */
    private fun trackHiddenHeight(view: View) {
        val window = requireActivity().findViewById<View>(android.R.id.content)
        val location = IntArray(2)
        val listener = ViewTreeObserver.OnPreDrawListener {
            view.getLocationInWindow(location)
            val bottom = location[1] + view.height
            window.getLocationInWindow(location)
            state.hiddenHeight = (bottom - location[1] - window.height).coerceAtLeast(0)
            true
        }
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                v.viewTreeObserver.addOnPreDrawListener(listener)
            }

            override fun onViewDetachedFromWindow(v: View) {
                v.viewTreeObserver.removeOnPreDrawListener(listener)
            }
        })
    }

    // Detail pane

    private fun setUpDetailPane(view: View) {
        // Both panes need the full height
        requireActivity().findViewById<AppBarLayout>(R.id.app_bar)?.setExpanded(false, false)

        view.findViewById<View>(R.id.home_detail_back).setOnClickListener {
            detailBackCallback.handleOnBackPressed()
        }
        requireActivity().onBackPressedDispatcher
            .addCallback(viewLifecycleOwner, detailBackCallback)

        val fragmentManager = childFragmentManager
        fragmentManager.addOnBackStackChangedListener(backStackListener)
        fragmentManager.registerFragmentLifecycleCallbacks(titleKeeper, false)

        if (fragmentManager.findFragmentById(R.id.home_detail) == null) {
            openPage(HomeTarget.STATUS_BAR)
        } else {
            state.selected = detailTarget
            updateDetailHeader()
        }
    }

    private val backStackListener =
        FragmentManager.OnBackStackChangedListener { updateDetailHeader() }

    /** Pages put their title on the activity, but here it belongs to the home screen. */
    private val titleKeeper = object : FragmentManager.FragmentLifecycleCallbacks() {
        override fun onFragmentResumed(fm: FragmentManager, f: Fragment) {
            activity?.setTitle(R.string.crdroid_settings_title)
        }
    }

    override fun onDestroyView() {
        childFragmentManager.removeOnBackStackChangedListener(backStackListener)
        childFragmentManager.unregisterFragmentLifecycleCallbacks(titleKeeper)
        super.onDestroyView()
    }

    /** Drops the pages restored from a two-pane layout, e.g. after folding the device. */
    private fun closeDetailPane() {
        val restored = childFragmentManager.fragments
        if (restored.isEmpty() || childFragmentManager.isStateSaved) return
        childFragmentManager.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        childFragmentManager.beginTransaction().apply {
            childFragmentManager.fragments.forEach { remove(it) }
        }.commitNow()
    }

    private fun updateDetailHeader() {
        val view = view ?: return
        val depth = childFragmentManager.backStackEntryCount
        detailBackCallback.isEnabled = depth > 0
        view.findViewById<View>(R.id.home_detail_back)?.visibility =
            if (depth > 0) View.VISIBLE else View.GONE
        view.findViewById<TextView>(R.id.home_detail_title)?.text =
            if (depth == 0) detailTitle
            else childFragmentManager.getBackStackEntryAt(depth - 1).breadCrumbTitle
    }

    private fun showInDetailPane(
        fragment: String,
        title: CharSequence?,
        arguments: Bundle?,
        nested: Boolean,
    ) {
        val fragmentManager = childFragmentManager
        if (fragmentManager.isStateSaved) return
        val page = fragmentManager.fragmentFactory
            .instantiate(requireContext().classLoader, fragment)
        page.arguments = arguments
        if (!nested) {
            fragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
            detailTitle = title
            // Search can also open pages that are not on the home screen
            detailTarget = SettingsPages.home.entries
                .find { it.value.fragment.name == fragment }?.key
            state.selected = detailTarget
        }
        fragmentManager.beginTransaction().apply {
            setReorderingAllowed(true)
            replace(R.id.home_detail, page)
            if (nested) {
                addToBackStack(null)
                setBreadCrumbTitle(title)
            }
        }.commit()
        updateDetailHeader()
    }

    /** Pages opened from a page in the detail pane stay in that pane. */
    override fun onPreferenceStartFragment(
        caller: PreferenceFragmentCompat,
        pref: Preference
    ): Boolean {
        val fragment = pref.fragment
        if (!hasDetailPane || fragment == null) return false
        showInDetailPane(fragment, pref.title, pref.extras, nested = true)
        return true
    }

    // Actions

    private fun openPage(target: HomeTarget) {
        val page = SettingsPages.home.getValue(target)
        open(page.fragment.name, getString(page.title), null)
    }

    private fun open(fragment: String, title: String, arguments: Bundle?) {
        if (hasDetailPane) {
            showInDetailPane(fragment, title, arguments, nested = false)
        } else {
            SubSettingLauncher(requireContext())
                .setDestination(fragment)
                .setTitleText(title)
                .setArguments(arguments)
                .setSourceMetricsCategory(metricsCategory)
                .launch()
        }
    }

    override fun onWelcomeDismissed() {
        state.showWelcome = false
        homePreferences(requireContext()).edit().putBoolean(PREF_WELCOME_SEEN, true).apply()
    }

    override fun onOpen(target: HomeTarget) = openPage(target)

    override fun onPreviewTap(target: HomeTarget) {
        if (state.showHints) {
            state.showHints = false
            homePreferences(requireContext()).edit().putBoolean(PREF_HINTS_SEEN, true).apply()
        }
        openPage(target)
    }

    override fun onOpenResult(entry: SearchEntry) {
        // Scrolls to the setting and highlights it
        val arguments = Bundle().apply {
            putString(SettingsActivity.EXTRA_FRAGMENT_ARG_KEY, entry.key)
        }
        open(entry.fragment, entry.page, arguments)
    }

    override fun onDock(item: DockItem) {
        val context = requireContext()
        when (item) {
            DockItem.UPDATES -> start(UPDATER_INTENT)
            DockItem.WHATS_NEW -> start(Intent(context, ChangelogActivity::class.java))
            DockItem.COMMUNITY -> About.launchUrl(context, About.URL_COMMUNITY)
            DockItem.SUPPORT -> start(Intent(context, DonateActivity::class.java))
            DockItem.GET_INVOLVED -> openPage(HomeTarget.GET_INVOLVED)
        }
    }

    private fun start(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Unable to start $intent", e)
        }
    }

    // Reset

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        menu.add(0, R.id.crdroid_menu_reset_all, 0, R.string.reset_settings_title)
            .setIcon(R.drawable.ic_reset)
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.crdroid_menu_reset_all) {
            showResetAllDialog(requireContext())
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun showResetAllDialog(context: Context) {
        AlertDialog.Builder(context)
            .setTitle(R.string.reset_settings_title)
            .setMessage(R.string.reset_settings_message)
            .setPositiveButton(R.string.ok) { _, _ -> resetAll(context) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun resetAll(context: Context) {
        lifecycleScope.launch(Dispatchers.Default) {
            Buttons.reset(context)
            LockScreen.reset(context)
            Miscellaneous.reset(context)
            Navigation.reset(context)
            Notifications.reset(context)
            QuickSettings.reset(context)
            Sound.reset(context)
            StatusBar.reset(context)
            UserInterface.reset(context)

            withContext(Dispatchers.Main) {
                requireActivity().finish()
                startActivity(requireActivity().intent)
            }
        }
    }

    override fun getMetricsCategory(): Int =
        MetricsProto.MetricsEvent.CRDROID_SETTINGS

    companion object {
        private const val TAG = "crDroidSettingsLayout"

        private const val STATE_DETAIL_TITLE = "detail_title"
        private const val STATE_DETAIL_TARGET = "detail_target"

        private const val PREF_HINTS_SEEN = "hints_seen"
        private const val PREF_WELCOME_SEEN = "welcome_seen"

        private val UPDATER_INTENT = Intent(Settings.ACTION_SYSTEM_UPDATE_SETTINGS)

        private fun homePreferences(context: Context) =
            context.getSharedPreferences("crdroid_home", Context.MODE_PRIVATE)
    }
}
