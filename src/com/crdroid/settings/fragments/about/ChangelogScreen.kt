/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.fragments.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.android.settings.R
import com.crdroid.settings.fragments.misc.spoofBottomInset
import kotlinx.coroutines.launch

sealed interface ChangelogState {
    data object Loading : ChangelogState
    data class Loaded(val releases: List<ChangelogRelease>) : ChangelogState
    /** The server has nothing for this device. */
    data object Missing : ChangelogState
    data object Failed : ChangelogState
}

/** What the installed build contains, and the notes the maintainer publishes on the web. */
@Composable
fun ChangelogScreen(
    build: ChangelogState,
    releaseNotes: ChangelogState,
    onLoadReleaseNotes: () -> Unit,
    onOpenWebsite: () -> Unit,
) {
    val tabs = listOf(R.string.changelog_tab_build, R.string.changelog_tab_release_notes)
    val pagerState = rememberPagerState { tabs.size }
    val scope = rememberCoroutineScope()

    // Nothing is downloaded until the user asks for it by opening the tab
    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage == 1 && releaseNotes !is ChangelogState.Loaded) {
            onLoadReleaseNotes()
        }
    }

    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(
            selectedTabIndex = pagerState.currentPage,
            containerColor = Color.Transparent,
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                    text = { Text(stringResource(title)) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalPager(pagerState, Modifier.fillMaxSize()) { page ->
            if (page == 0) ChangelogPage(build)
            else ChangelogPage(releaseNotes, onLoadReleaseNotes, onOpenWebsite)
        }
    }
}

@Composable
private fun ChangelogPage(
    state: ChangelogState,
    onRetry: (() -> Unit)? = null,
    onOpenWebsite: (() -> Unit)? = null,
) {
    when (state) {
        ChangelogState.Loading ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        is ChangelogState.Loaded -> Releases(state.releases, onOpenWebsite)
        ChangelogState.Missing ->
            Message(stringResource(R.string.changelog_release_notes_missing), null, onOpenWebsite)
        ChangelogState.Failed ->
            Message(stringResource(R.string.changelog_crdroid_error), onRetry, onOpenWebsite)
    }
}

@Composable
private fun Releases(releases: List<ChangelogRelease>, onOpenWebsite: (() -> Unit)?) {
    SelectionContainer {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp + spoofBottomInset()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            releases.forEach { release ->
                if (release.title != null) {
                    item {
                        Text(
                            release.title,
                            modifier = Modifier
                                .padding(start = 8.dp, top = 12.dp)
                                .semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                items(release.groups) { Group(it) }
            }
            if (onOpenWebsite != null) {
                item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        WebsiteButton(onOpenWebsite)
                    }
                }
            }
        }
    }
}

@Composable
private fun Group(group: ChangelogGroup) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceBright,
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (group.title != null) {
                Text(
                    group.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                )
            }
            group.changes.forEach { change ->
                Text(
                    buildAnnotatedString {
                        append(change.text)
                        if (change.commit != null) {
                            append("  ")
                            withStyle(
                                SpanStyle(
                                    color = scheme.onSurfaceVariant,
                                    fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                    fontFamily = FontFamily.Monospace,
                                )
                            ) { append(change.commit) }
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun Message(text: String, onRetry: (() -> Unit)?, onOpenWebsite: (() -> Unit)?) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            Button(onClick = onRetry) { Text(stringResource(R.string.changelog_retry)) }
        }
        if (onOpenWebsite != null) WebsiteButton(onOpenWebsite)
    }
}

@Composable
private fun WebsiteButton(onClick: () -> Unit) {
    OutlinedButton(onClick = onClick) { Text(stringResource(R.string.changelog_view_website)) }
}
