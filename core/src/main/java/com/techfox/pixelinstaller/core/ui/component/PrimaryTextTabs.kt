package com.techfox.pixelinstaller.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Global, reusable primary text tabs.
 *
 * Two pieces so callers can use either one:
 * - [PrimaryTextTabRow]: just the tab row, for screens that render their own content
 *   below it (e.g. a filter row driven by screen state).
 * - [PrimaryTextTabs]: the tab row wired to a [HorizontalPager], so taps and swipes
 *   stay in sync through the hoisted [selectedTabIndex].
 *
 * The selected index is hoisted: the caller owns it and gets every change through
 * [onTabSelected], whether the user tapped a tab or swiped the pager.
 */

/**
 * The tab row alone. No pager, no content — the caller renders whatever belongs
 * under the selected tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrimaryTextTabRow(
    titles: List<String>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    require(titles.isNotEmpty()) { "PrimaryTextTabRow requires at least one title" }
    val selected = selectedTabIndex.coerceIn(titles.indices)
    // Content-sized tabs (not equal-width): each tab wraps its title and they
    // sit close together on the left, like the reference design. The row scrolls
    // horizontally when the titles overflow the screen.
    ScrollableTabRow(
        selectedTabIndex = selected,
        modifier = modifier.fillMaxWidth(),
        edgePadding = 16.dp,
        divider = {},
        indicator = { tabPositions ->
            // Pill indicator: a short, fully rounded bar centred under the
            // selected tab's text (a bit wider than the text, narrower than
            // the tab). No grey divider line underneath.
            Box(
                // tabIndicatorOffset is a member extension of TabRowDefaults,
                // so it only resolves inside its scope.
                modifier = with(TabRowDefaults) {
                    Modifier
                        .tabIndicatorOffset(tabPositions[selected])
                        .fillMaxWidth()
                        .wrapContentWidth(Alignment.CenterHorizontally)
                        .padding(horizontal = 12.dp)
                        .height(4.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                        )
                },
            )
        },
    ) {
        titles.forEachIndexed { index, title ->
            Tab(
                selected = selected == index,
                onClick = { onTabSelected(index) },
                text = {
                    Text(
                        text = title,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

/**
 * Tab row + swipeable pager. Taps animate the pager to the tab, swipes report
 * the settled page back through [onTabSelected].
 *
 * The [pageContent] lambda receives the settled page index; use
 * `Modifier.weight(1f)` on the pager so it takes the remaining vertical space
 * cleanly without layout measurement conflicts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrimaryTextTabs(
    titles: List<String>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    userScrollEnabled: Boolean = true,
    pageContent: @Composable (page: Int) -> Unit,
) {
    require(titles.isNotEmpty()) { "PrimaryTextTabs requires at least one title" }
    val selected = selectedTabIndex.coerceIn(titles.indices)
    val pagerState = rememberPagerState(
        initialPage = selected,
        pageCount = { titles.size },
    )

    // External selection (e.g. a tab tap handled by the caller) drives the pager.
    LaunchedEffect(selected) {
        if (pagerState.currentPage != selected) {
            pagerState.animateScrollToPage(selected)
        }
    }

    // Swipes drive the external selection back. derivedStateOf keeps the tab row
    // from recomposing on every pixel of a swipe — only the settled page matters.
    val visiblePage by remember {
        derivedStateOf { pagerState.currentPage }
    }
    val currentSelected by rememberUpdatedState(selected)
    // Report only the settled page back. Reporting currentPage mid-swipe fires
    // onTabSelected while the fling is still running, and the LaunchedEffect
    // above then starts animateScrollToPage against the fling — the pager can
    // get stuck between pages.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page -> if (page != currentSelected) onTabSelected(page) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTextTabRow(
            titles = titles,
            selectedTabIndex = visiblePage,
            onTabSelected = onTabSelected,
        )
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            userScrollEnabled = userScrollEnabled,
        ) { page ->
            pageContent(page)
        }
    }
}

/**
 * Creates a [PagerState] bound to [titles] for callers that need to drive the
 * pager themselves (e.g. to scroll to a page from a button outside the tabs).
 * Prefer [PrimaryTextTabs] when the tabs themselves are the only navigation.
 */
@Composable
fun rememberPrimaryTabsPagerState(
    titles: List<String>,
    initialPage: Int = 0,
): PagerState = rememberPagerState(
    initialPage = initialPage.coerceIn(titles.indices),
    pageCount = { titles.size },
)
