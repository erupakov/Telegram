package org.telegram.divo.screen.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.telegram.divo.common.arch.OffsetPaginator
import org.telegram.divo.components.media.LottieProgressIndicator
import org.telegram.divo.components.navigation.DivoTabSelector
import org.telegram.divo.components.navigation.TabConfig
import org.telegram.divo.entity.Event
import org.telegram.divo.entity.SavedProfile
import org.telegram.divo.screen.event_list.components.EventItemView
import org.telegram.divo.screen.settings.SavedTab
import org.telegram.divo.style.AppTheme
import org.telegram.messenger.R

/**
 * Экран «Сохраненные» с двумя вкладками: профили (подписки) и кастинги (избранные события).
 * Отдельная обёртка нужна, чтобы не тащить вкладки в шит заблокированных пользователей.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedItemsBottomSheet(
    profilesPaginator: OffsetPaginator<SavedProfile>,
    castingsPaginator: OffsetPaginator<Event>,
    selectedTab: SavedTab,
    isModel: Boolean,
    onTabSelected: (SavedTab) -> Unit,
    onDismiss: () -> Unit,
    onProfileClick: (Int) -> Unit,
    onEventClick: (Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AppTheme.colors.backgroundLight,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 20.dp)
                    .width(56.dp)
                    .height(5.dp)
                    .background(Color(0xA0A0A099), RoundedCornerShape(100.dp))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.95f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.SavedProfilesLabel),
                style = AppTheme.typography.helveticaNeueLtCom,
                fontSize = 20.sp,
                color = Color.Black
            )

            Spacer(modifier = Modifier.height(16.dp))

            DivoTabSelector(
                tabs = listOf(
                    TabConfig("PROFILES", textResId = R.string.SavedTabProfiles),
                    TabConfig("CASTINGS", textResId = R.string.SavedTabCastings),
                ),
                selectedIndex = selectedTab.ordinal,
                onTabSelected = { index ->
                    onTabSelected(if (index == 0) SavedTab.PROFILES else SavedTab.CASTINGS)
                },
            )

            Spacer(modifier = Modifier.height(12.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    SavedTab.PROFILES -> SavedProfilesTab(
                        modifier = Modifier.fillMaxSize(),
                        paginator = profilesPaginator,
                        onProfileClick = onProfileClick,
                        onDismiss = onDismiss,
                    )

                    SavedTab.CASTINGS -> SavedCastingsTab(
                        modifier = Modifier.fillMaxSize(),
                        paginator = castingsPaginator,
                        isModel = isModel,
                        onEventClick = onEventClick,
                        onDismiss = onDismiss,
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedProfilesTab(
    modifier: Modifier,
    paginator: OffsetPaginator<SavedProfile>,
    onProfileClick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val paginatorState by paginator.state.collectAsState()
    val scope = rememberCoroutineScope()

    if (paginatorState.isLoading && paginatorState.items.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            LottieProgressIndicator(Modifier.size(32.dp))
        }
        return
    }

    if (paginatorState.items.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                modifier = Modifier.padding(horizontal = 16.dp),
                text = stringResource(R.string.SavedProfilesEmpty),
                style = AppTheme.typography.helveticaNeueLtCom,
                fontSize = 24.sp,
                color = AppTheme.colors.textPrimary
            )
        }
        return
    }

    val listState = rememberLazyListState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisibleIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            lastVisibleIndex >= total - 3 && total > 0
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && paginatorState.hasMore && !paginatorState.isLoading && !paginatorState.isLoadingMore) {
            scope.launch { paginator.loadMore() }
        }
    }

    LazyColumn(state = listState, modifier = modifier) {
        items(paginatorState.items, key = { it.id }) { profile ->
            SavedProfileItem(
                profile = profile,
                onClick = {
                    onProfileClick(profile.id)
                    onDismiss()
                }
            )
        }

        if (paginatorState.isLoadingMore) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    LottieProgressIndicator(Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SavedCastingsTab(
    modifier: Modifier,
    paginator: OffsetPaginator<Event>,
    isModel: Boolean,
    onEventClick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val paginatorState by paginator.state.collectAsState()
    val scope = rememberCoroutineScope()

    if (paginatorState.isLoading && paginatorState.items.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            LottieProgressIndicator(Modifier.size(32.dp))
        }
        return
    }

    if (paginatorState.items.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                modifier = Modifier.padding(horizontal = 16.dp),
                text = stringResource(R.string.SavedCastingsEmpty),
                style = AppTheme.typography.helveticaNeueLtCom,
                fontSize = 24.sp,
                color = AppTheme.colors.textPrimary
            )
        }
        return
    }

    val gridState = rememberLazyGridState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisibleIndex = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = gridState.layoutInfo.totalItemsCount
            lastVisibleIndex >= total - 4 && total > 0
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && paginatorState.hasMore && !paginatorState.isLoading && !paginatorState.isLoadingMore) {
            scope.launch { paginator.loadMore() }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(paginatorState.items, key = { it.id }) { event ->
            EventItemView(
                modifier = Modifier
                    .aspectRatio(0.72f)
                    .fillMaxWidth(),
                event = event,
                isModel = isModel,
                onCardClick = {
                    onEventClick(event.id)
                    onDismiss()
                },
                onCtaClicked = {
                    onEventClick(event.id)
                    onDismiss()
                },
            )
        }

        if (paginatorState.isLoadingMore) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    LottieProgressIndicator(Modifier.size(24.dp))
                }
            }
        }
    }
}