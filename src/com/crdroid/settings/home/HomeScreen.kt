/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.home

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import com.android.settings.R
import com.crdroid.settings.fragments.misc.AppPickerSearchField
import com.crdroid.settings.fragments.misc.spoofBottomInset

/** The pages that can be opened from the home screen. */
enum class HomeTarget {
    STATUS_BAR, QUICK_SETTINGS, LOCK_SCREEN, NOTIFICATIONS, BUTTONS,
    INTERFACE, SOUND, MISC, GET_INVOLVED,
}

/** The entries of the bottom bar, or of the navigation rail on tablets. */
enum class DockItem(@StringRes val label: Int, @DrawableRes val icon: Int) {
    UPDATES(R.string.home_dock_updates, R.drawable.ic_update),
    WHATS_NEW(R.string.home_dock_whats_new, R.drawable.ic_changelog),
    COMMUNITY(R.string.home_dock_community, R.drawable.ic_telegram),
    SUPPORT(R.string.home_dock_support, R.drawable.ic_donate),
    GET_INVOLVED(R.string.home_dock_get_involved, R.drawable.ic_web),
}

/** One setting that search can find. [page] is the title of the page it is on. */
data class SearchEntry(
    val key: String,
    val title: String,
    val summary: String?,
    @DrawableRes val icon: Int,
    val page: String,
    /** Class name of the fragment that shows the setting. */
    val fragment: String,
)

class HomeState(
    val isTablet: Boolean,
    val keys: DeviceKeys,
    val dock: List<DockItem>,
    showHints: Boolean,
    showWelcome: Boolean = false,
) {
    /** The message about the new design, on the first visit. */
    var showWelcome by mutableStateOf(showWelcome)
    /** The tapping hand and the pulse, until the first tap on a setting. */
    var showHints by mutableStateOf(showHints)

    /** The page that is open in the second pane, if there is one. */
    var selected by mutableStateOf<HomeTarget?>(null)
    var entries by mutableStateOf(emptyList<SearchEntry>())
    var counts by mutableStateOf(emptyMap<HomeTarget, Int>())

    /** What to search for, or null while search is closed. */
    var query by mutableStateOf<String?>(null)
}

interface HomeActions {
    fun onWelcomeDismissed()
    fun onOpen(target: HomeTarget)
    fun onOpenResult(entry: SearchEntry)
    fun onDock(item: DockItem)
}

private const val MAX_RESULTS = 25
private val DOCK_LABEL_PADDING = 2.dp

/** Phone home screen: the content with a floating bottom bar. */
@Composable
fun PhoneHome(state: HomeState, actions: HomeActions) {
    val bottomInset = spoofBottomInset()
    Box(Modifier.fillMaxSize()) {
        HomeContent(state, actions, bottomPadding = 96.dp + bottomInset)
        // Makes way for the results and the keyboard
        if (state.query == null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp + bottomInset)
                    .widthIn(max = 560.dp),
                shape = RoundedCornerShape(34.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shadowElevation = 6.dp,
            ) {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(6.dp)) {
                    val labelSize = dockLabelSize(state.dock, maxWidth / state.dock.size)
                    Row {
                        state.dock.forEach {
                            DockButton(it, 56.dp, labelSize, actions, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** Navigation rail that takes the place of the bottom bar on tablets. */
@Composable
fun HomeRail(state: HomeState, actions: HomeActions) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val labelSize = dockLabelSize(state.dock, maxWidth)
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            state.dock.forEach { DockButton(it, 66.dp, labelSize, actions, Modifier.fillMaxWidth(),
                    isSelected = it == DockItem.GET_INVOLVED &&
                        state.selected == HomeTarget.GET_INVOLVED) }
        }
    }
}

@Composable
fun HomeContent(state: HomeState, actions: HomeActions, bottomPadding: Dp) {
    if (state.showWelcome) WelcomeDialog(actions::onWelcomeDismissed)

    val query = state.query
    BackHandler(enabled = query != null) { state.query = null }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        AnimatedVisibility(visible = query != null) {
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
            AppPickerSearchField(
                query = query.orEmpty(),
                onQueryChange = { state.query = it },
                modifier = Modifier.padding(bottom = 8.dp).focusRequester(focusRequester),
                placeholder = stringResource(R.string.home_search_hint),
            )
        }
        if (query.isNullOrBlank()) {
            HomeOverview(state, actions, bottomPadding)
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp + spoofBottomInset()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SearchResults(state.entries, query, actions)
            }
        }
    }
}

/** The preview takes the height the rest leaves, so that all of it is visible at once. */
@Composable
private fun HomeOverview(state: HomeState, actions: HomeActions, bottomPadding: Dp) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight - bottomPadding
        Layout(
            contents = listOf(
                { Banner(state.isTablet) },
                {
                    DevicePreview(
                        isTablet = state.isTablet,
                        keys = state.keys,
                        // The hand waits until the message no longer covers the preview
                        showHints = state.showHints && !state.showWelcome,
                        selected = state.selected,
                        onOpen = actions::onOpen,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                },
                {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        MoreSettings(state.counts, state.selected, actions)
                    }
                },
            ),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = bottomPadding),
        ) { (banner, preview, more), constraints ->
            val loose = constraints.copy(minHeight = 0)
            val bannerPlaceable = banner.single().measure(loose)
            val morePlaceable = more.single().measure(loose)
            val room = viewportHeight.roundToPx() - bannerPlaceable.height - morePlaceable.height
            // On small screens, scrolling is better than parts too small to tap
            val smallest = (if (state.isTablet) 240.dp else 400.dp).roundToPx()
            val previewPlaceable =
                preview.single().measure(loose.copy(maxHeight = maxOf(room, smallest)))
            val previewSpace = maxOf(room, previewPlaceable.height)
            layout(
                constraints.maxWidth,
                bannerPlaceable.height + previewSpace + morePlaceable.height,
            ) {
                bannerPlaceable.place(0, 0)
                previewPlaceable.place(
                    (constraints.maxWidth - previewPlaceable.width) / 2,
                    bannerPlaceable.height + (previewSpace - previewPlaceable.height) / 2,
                )
                morePlaceable.place(0, bannerPlaceable.height + previewSpace)
            }
        }
    }
}

@Composable
private fun WelcomeDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        // It is shown only once, so a stray tap must not close it
        properties = DialogProperties(dismissOnClickOutside = false),
        icon = { Icon(painterResource(R.drawable.ic_crdroid_logo), null, Modifier.size(40.dp)) },
        title = {
            Text(stringResource(R.string.home_welcome_title), textAlign = TextAlign.Center)
        },
        text = {
            Text(
                stringResource(R.string.home_welcome_message),
                Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(stringResource(R.string.home_welcome_button)) }
        },
    )
}

@Composable
private fun Banner(isTablet: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.primary,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(painterResource(R.drawable.ic_touch_app), null, Modifier.size(28.dp))
            Column {
                Text(
                    stringResource(
                        if (isTablet) R.string.home_banner_title_tablet
                        else R.string.home_banner_title
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    stringResource(R.string.home_banner_summary),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun MoreSettings(
    counts: Map<HomeTarget, Int>,
    selected: HomeTarget?,
    actions: HomeActions,
) {
    val scheme = MaterialTheme.colorScheme
    GroupTitle(stringResource(R.string.home_more_settings))
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(
            HomeTarget.INTERFACE to R.string.lockscreen_interface_category,
            HomeTarget.SOUND to R.string.sound_title,
            HomeTarget.MISC to R.string.home_misc,
        ).forEach { (target, title) ->
            val isSelected = target == selected
            MorphingSurface(
                onClick = { actions.onOpen(target) },
                restCorner = 22.dp,
                color = if (isSelected) scheme.secondaryContainer else scheme.surfaceBright,
                contentColor =
                    if (isSelected) scheme.onSecondaryContainer else scheme.onSurface,
                modifier = Modifier.weight(1f).fillMaxHeight().markSelected(isSelected),
            ) {
                Column(
                    Modifier.heightIn(min = 64.dp).padding(8.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // Keeps its place while the settings are still being counted
                    val count = counts[target]
                    Text(
                        if (count == null) ""
                        else pluralStringResource(R.plurals.home_item_count, count, count),
                        style = MaterialTheme.typography.labelMedium,
                        color =
                            if (isSelected) scheme.onSecondaryContainer else scheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResults(entries: List<SearchEntry>, query: String, actions: HomeActions) {
    val results = remember(entries, query) { findEntries(entries, query) }
    GroupTitle(
        stringResource(
            if (results.isEmpty()) R.string.home_search_no_results
            else R.string.home_search_results
        )
    )
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        results.forEachIndexed { index, entry ->
            val top = if (index == 0) 24.dp else 6.dp
            val bottom = if (index == results.lastIndex) 24.dp else 6.dp
            Surface(
                onClick = { actions.onOpenResult(entry) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(top, top, bottom, bottom),
                color = MaterialTheme.colorScheme.surfaceBright,
            ) {
                Row(
                    Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    EntryIcon(entry.icon)
                    Column {
                        Text(entry.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            entry.page,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** Settings whose title matches come first, then those that match in the summary or page. */
internal fun findEntries(entries: List<SearchEntry>, query: String): List<SearchEntry> {
    val words = query.trim().split(Regex("\\s+"))
    return entries
        .filter { entry ->
            val text = "${entry.title} ${entry.summary.orEmpty()} ${entry.page}"
            words.all { text.contains(it, ignoreCase = true) }
        }
        .sortedByDescending { entry -> words.count { entry.title.contains(it, ignoreCase = true) } }
        .take(MAX_RESULTS)
}

@Composable
private fun EntryIcon(@DrawableRes icon: Int) {
    val context = LocalContext.current
    // Not painterResource: preference icons may be any type of drawable
    val bitmap = remember(context, icon) { loadIcon(context, icon) }
    Box(Modifier.size(24.dp)) {
        if (bitmap != null) {
            Image(
                bitmap, null, Modifier.fillMaxSize(),
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

private fun loadIcon(context: Context, @DrawableRes icon: Int) =
    if (icon == 0) null else {
        val size = (24 * context.resources.displayMetrics.density).toInt()
        context.getDrawable(icon)?.toBitmap(size, size)?.asImageBitmap()
    }

@Composable
private fun GroupTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 8.dp, top = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** The letter spacing is relative, so that it shrinks along with the text. */
@Composable
private fun dockLabelStyle() = MaterialTheme.typography.labelSmall.copy(
    fontWeight = FontWeight.Bold,
    letterSpacing = 0.02.em,
)

/**
 * The text size at which every label fits a button of [width]. Large fonts and long translations
 * shrink together, down to a size that can still be read, rather than being cut off.
 */
@Composable
private fun dockLabelSize(dock: List<DockItem>, width: Dp): TextUnit {
    val style = dockLabelStyle()
    val measurer = rememberTextMeasurer()
    val widest = dock.maxOf { measurer.measure(stringResource(it.label), style).size.width }
    return with(LocalDensity.current) {
        // Glyphs do not scale exactly with the text size, so leave a little room
        val available = (width - DOCK_LABEL_PADDING * 2 - 2.dp).toPx()
        val scale = (available / widest).coerceAtMost(1f)
        val smallest = minOf(8.dp.toPx(), style.fontSize.toPx())
        (style.fontSize.toPx() * scale).coerceAtLeast(smallest).toSp()
    }
}

@Composable
private fun DockButton(
    item: DockItem,
    height: Dp,
    labelSize: TextUnit,
    actions: HomeActions,
    modifier: Modifier,
    isSelected: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    MorphingSurface(
        onClick = { actions.onDock(item) },
        restCorner = 28.dp,
        color = if (isSelected) scheme.secondaryContainer else Color.Transparent,
        contentColor = if (isSelected) scheme.onSecondaryContainer else scheme.onSurface,
        modifier = modifier.markSelected(isSelected),
    ) {
        Column(
            Modifier.heightIn(min = height).padding(horizontal = DOCK_LABEL_PADDING, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(painterResource(item.icon), null, Modifier.size(22.dp))
            Text(
                stringResource(item.label),
                fontSize = labelSize,
                style = dockLabelStyle(),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Tells screen readers that the page of this button is the one that is open. */
private fun Modifier.markSelected(isSelected: Boolean): Modifier =
    if (isSelected) semantics { selected = true } else this

/** A button whose corners tighten while it is pressed, as in Material 3 Expressive. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MorphingSurface(
    onClick: () -> Unit,
    restCorner: Dp,
    color: Color,
    modifier: Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        if (pressed) 12.dp else restCorner,
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "corner",
    )
    // The spring may overshoot below zero, which a corner size cannot be
    val shape: Shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        color = color,
        contentColor = contentColor,
        interactionSource = interactionSource,
        content = content,
    )
}
