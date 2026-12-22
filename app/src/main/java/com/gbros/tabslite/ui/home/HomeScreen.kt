package com.gbros.tabslite.ui.home

import com.gbros.tabslite.ui.common.SongSelectionAddDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.gbros.tabslite.LocalRequestedHomePage
import com.gbros.tabslite.R
import com.gbros.tabslite.appContainer
import com.gbros.tabslite.isStorageFull
import com.gbros.tabslite.platform.EditionServices
import com.gbros.tabslite.restartApp
import com.gbros.tabslite.ui.common.LIST_PANE_WIDTH
import com.gbros.tabslite.ui.common.PhoneAndTabletPreviews
import com.gbros.tabslite.ui.common.PlaylistsSortBy
import com.gbros.tabslite.ui.common.SongSelectionActions
import com.gbros.tabslite.ui.common.SongSelectionTopBar
import com.gbros.tabslite.ui.common.SortBy
import com.gbros.tabslite.ui.common.TabListDetail
import com.gbros.tabslite.ui.common.TabPane
import com.gbros.tabslite.ui.common.TabTarget
import com.gbros.tabslite.ui.common.UserMessageSnackbarHost
import com.gbros.tabslite.ui.common.WindowSize
import com.gbros.tabslite.ui.common.LocalFullScreenLayout
import com.gbros.tabslite.ui.common.currentWindowSize
import com.gbros.tabslite.ui.search.TabsSearchBar
import com.gbros.tabslite.ui.search.TabsSearchBarState
import com.gbros.tabslite.ui.search.rememberTabsSearchBarState
import com.gbros.tabslite.ui.theme.AppTheme
import com.gbros.tabslite.utilities.Screenshot
import com.gbros.tabslite.utilities.UsageMetrics.TabSource
import com.gbros.tabslite.utilities.OnMainMenuShortcut
import com.gbros.tabslite.utilities.keyboardNavigation
import com.gbros.tabslite.utilities.hasMicrophone
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/**
 * The home screen, where the app starts
 */
@Serializable
data object HomeRoute

/** The width of a Material navigation rail, which Home shows on tablet-sized windows */
private val NAVIGATION_RAIL_WIDTH = 80.dp

fun NavController.popUpToHome() {
    // already there: popping nothing would open a second home screen over it
    if (currentDestination?.hasRoute<HomeRoute>() == true) return
    if (!popBackStack(route = HomeRoute, inclusive = false)) {
        // fallback if home wasn't on the back stack
        navigate(HomeRoute)
    }
}

fun NavGraphBuilder.homeScreen(
    onNavigateToSearch: (String) -> Unit,
    onNavigateToTab: (String, TabSource) -> Unit,
    onNavigateToPlaylist: (Int) -> Unit,
    onNavigateToPlaylistEntry: (Int, TabSource?) -> Unit,
    onNavigateToCreateTab: (importUri: String?) -> Unit,
    onNavigateToAccount: () -> Unit,
    onNavigateToTuner: () -> Unit,
    onNavigateToAdvancedSettings: () -> Unit,
    /** Shows a tab beside the lists on a wide window */
    tabPane: TabPane? = null,
    onPageHandled: () -> Unit = {},
) {
    composable<HomeRoute> {
        val context = LocalContext.current
        val app = context.appContainer
        val viewModel = viewModel {
            // the application, not this activity, which the ViewModel outlives when it's recreated
            val appContext = context.applicationContext
            val storage = object : StorageStatus {
                override val startedFull = app.storageFull
                override fun isFull() = isStorageFull(appContext)
                override fun restartApp() = restartApp(appContext)
            }
            HomeViewModel(app.tabs, app.playlists, app.account, app.settings, storage = storage, feedback = app.feedback, documents = app.documents, localData = app.database.localDataAccess())
        }
        val state by viewModel.state.collectAsStateWithLifecycle()
        val requestedPage = LocalRequestedHomePage.current
        LaunchedEffect(viewModel) {
            // once the saved songs have been read, the app's start is done
            viewModel.state.first { !it.favorites.isLoading }
            EditionServices.reportFullyDisplayed()
        }
        val actions = remember(viewModel) {
            HomeActions(
                onSortFavorites = viewModel::sortFavorites,
                onSortPopular = viewModel::sortPopular,
                onSortLocalFiles = viewModel::sortLocalFiles,
                onToggleTag = viewModel::toggleTagFilter,
                onSaveTonight = viewModel::saveTonightAsPlaylist,
                onSortPlaylists = viewModel::sortPlaylists,
                onSearchPlaylists = viewModel::searchPlaylists,
                onCreatePlaylist = viewModel::createPlaylist,
                onExportPlaylists = viewModel::exportPlaylists,
                onImportPlaylists = viewModel::importPlaylists,
                onSendFeedback = viewModel::sendFeedback,
                onDismissImportTabFormats = viewModel::dismissImportTabFormats,
                onStorageFullTryAgain = viewModel::onStorageFullTryAgain,
                onUserMessageShown = viewModel::onUserMessageShown,
                onPageViewed = viewModel::onPageViewed,
            )
        }
        val selectionActions = remember(viewModel) {
            SongSelectionActions(
                onToggleSong = viewModel::toggleSongSelected,
                onClear = viewModel::clearSongSelection,
                onChooseTarget = viewModel::chooseSelectionTargetPlaylist,
                onCreateTarget = viewModel::createSelectionTargetPlaylist,
                onAddToPlaylist = viewModel::addSelectedSongsToPlaylist,
            )
        }
        val searchBar = rememberTabsSearchBarState(viewModel.tabSearchBarViewModel)
        // the list pane beside a tab has room for the navigation rail too
        TabListDetail(tabPane, listWidth = LIST_PANE_WIDTH + NAVIGATION_RAIL_WIDTH) { openTab ->
            HomeScreen(
                state = state,
                requestedPage = requestedPage,
                onPageHandled = onPageHandled,
                searchBar = searchBar,
                actions = actions,
                selectionActions = selectionActions,
                navigation = HomeNavigation(
                    toSearch = onNavigateToSearch,
                    toTab = { id, source -> openTab(TabTarget.Tab(id, source)) { onNavigateToTab(id, source) } },
                    toPlaylistEntry = { id, source -> openTab(TabTarget.PlaylistEntry(id, source)) { onNavigateToPlaylistEntry(id, source) } },
                    toPlaylist = onNavigateToPlaylist,
                    toCreateTab = onNavigateToCreateTab,
                    toAccount = onNavigateToAccount,
                    toTuner = onNavigateToTuner,
                    toAdvancedSettings = onNavigateToAdvancedSettings,
                ),
            )
        }
    }
}

/**
 * What the home screen tells its [HomeViewModel], apart from picking songs ([SongSelectionActions])
 */
class HomeActions(
    val onSortFavorites: (SortBy) -> Unit = {},
    val onSortPopular: (SortBy) -> Unit = {},
    val onSortLocalFiles: (SortBy) -> Unit = {},
    val onToggleTag: (String) -> Unit = {},
    val onSaveTonight: (String) -> Unit = {},
    val onSortPlaylists: (PlaylistsSortBy) -> Unit = {},
    val onSearchPlaylists: (query: String) -> Unit = {},
    val onCreatePlaylist: (title: String, description: String) -> Unit = { _, _ -> },
    val onExportPlaylists: (destinationFile: String) -> Unit = {},
    val onImportPlaylists: (sourceFile: String) -> Unit = {},
    val onSendFeedback: (message: String, email: String?, screenshot: Screenshot?) -> Unit = { _, _, _ -> },
    /** The user asked not to be told again which files Import tab reads */
    val onDismissImportTabFormats: () -> Unit = {},
    val onStorageFullTryAgain: () -> Unit = {},
    val onUserMessageShown: () -> Unit = {},
    /** The user settled on a page, or the screen opened on it */
    val onPageViewed: (HomePage) -> Unit = {},
)

/**
 * Where the home screen can go
 */
class HomeNavigation(
    val toSearch: (query: String) -> Unit = {},
    val toTab: (tabId: String, source: TabSource) -> Unit = { _, _ -> },
    val toPlaylistEntry: (entryId: Int, source: TabSource?) -> Unit = { _, _ -> },
    val toPlaylist: (playlistId: Int) -> Unit = {},
    /** The editor for a new tab, filled from the file at [importUri] if there is one */
    val toCreateTab: (importUri: String?) -> Unit = {},
    val toAccount: () -> Unit = {},
    val toTuner: () -> Unit = {},
    val toAdvancedSettings: () -> Unit = {},
)

@Composable
fun HomeScreen(
    state: HomeUiState,
    requestedPage: HomePage? = null,
    onPageHandled: () -> Unit = {},
    searchBar: TabsSearchBarState,
    actions: HomeActions,
    selectionActions: SongSelectionActions,
    navigation: HomeNavigation,
) {
    // kept when the layout changes with the window
    var currentPage by rememberSaveable { mutableStateOf(HomePage.Favorites) }
    LaunchedEffect(requestedPage) {
        if (requestedPage != null) {
            currentPage = requestedPage
            onPageHandled()
        }
    }
    var showMenu by remember { mutableStateOf(false) }
    OnMainMenuShortcut { showMenu = true }
    var showAddSongsDialog by rememberSaveable { mutableStateOf(false) }
    val windowSize = currentWindowSize()
    // the tuner listens to the instrument, so it's hidden without a microphone
    val context = LocalContext.current
    val hasMicrophone = remember(context) { context.hasMicrophone() }
    val onNavigateToTuner = navigation.toTuner.takeIf { hasMicrophone }

    HomeMenu(
        visible = showMenu,
        onDismiss = { showMenu = false },
        state = state,
        actions = actions,
        navigation = navigation,
        onNavigateToTuner = onNavigateToTuner,
    )

    if (showAddSongsDialog) {
        SongSelectionAddDialog(state.selection, selectionActions, onDismiss = { showAddSongsDialog = false })
    }

    val searchBarContent: @Composable ColumnScope.() -> Unit = {
        HomeSearchBar(state, searchBar, selectionActions, navigation, actions.onStorageFullTryAgain, onOpenMenu = { showMenu = true }, onAddSongsClick = { showAddSongsDialog = true })
    }
    val sortByDropdown: @Composable (HomePage) -> Unit = { page -> HomeSortByDropdown(page, state, actions) }
    val pageContent: @Composable (HomePage) -> Unit = { page -> HomePageContent(page, state, actions, selectionActions, navigation) }

    if (windowSize.isLarge && !LocalFullScreenLayout.current) {
        HomeTabletLayout(
            currentPage = currentPage,
            onPageSelected = { currentPage = it },
            onPageViewed = actions.onPageViewed,
            onNavigateToTuner = onNavigateToTuner,
            onOpenMenu = { showMenu = true },
            searchBar = searchBarContent,
            sortByDropdown = sortByDropdown,
            pageContent = pageContent,
        )
    } else {
        HomePhoneLayout(
            windowSize = windowSize,
            initialPage = currentPage,
            onPageSettled = { page ->
                currentPage = page
                actions.onPageViewed(page)
            },
            searchBar = searchBarContent,
            sortByDropdown = sortByDropdown,
            pageContent = pageContent,
        )
    }

    // result of a playlist import or export; drawn last so it's on top of the content
    UserMessageSnackbarHost(
        message = state.userMessage,
        onMessageShown = actions.onUserMessageShown
    )
}

/**
 * The search bar, covered by the bar to add songs to a playlist while songs are picked from
 * Favorites or Popular, with the storage warning under it. Emits them into the column it's called
 * from.
 */
@Composable
private fun ColumnScope.HomeSearchBar(
    state: HomeUiState,
    searchBar: TabsSearchBarState,
    selectionActions: SongSelectionActions,
    navigation: HomeNavigation,
    onStorageFullTryAgain: () -> Unit,
    onOpenMenu: () -> Unit,
    onAddSongsClick: () -> Unit,
) {
    Box {
        TabsSearchBar(
            modifier = Modifier
                .fillMaxWidth(),
            leadingIcon = {
                IconButton(onClick = onOpenMenu) {
                    Box(modifier = Modifier) {
                        CircularProgressIndicator(progress = { state.importProgress })
                    }
                    Icon(
                        imageVector = ImageVector.vectorResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            state = searchBar,
            onSearch = navigation.toSearch,
            onNavigateToTab = { navigation.toTab(it, TabSource.SEARCH) },
            onNavigateToPlaylistEntry = { navigation.toPlaylistEntry(it, TabSource.SEARCH) }
        )

        if (state.selection.isSelecting) {
            SongSelectionTopBar(
                selection = state.selection,
                actions = selectionActions,
                onAddToPlaylistClick = onAddSongsClick,
                windowInsets = WindowInsets(0),
                modifier = Modifier
                    .matchParentSize()
                    .zIndex(2f),  // the search bar draws itself above its siblings
            )
        }
    }
    if (state.storageFull) {
        StorageFullBanner(
            onTryAgain = onStorageFullTryAgain,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun HomeSortByDropdown(page: HomePage, state: HomeUiState, actions: HomeActions) {
    when (page) {
        HomePage.Favorites -> SortByDropdown(state.favorites.sortBy, SortBy.entries, { it.label() }, actions.onSortFavorites)
        HomePage.Popular -> SortByDropdown(state.popular.sortBy, SortBy.entries, { it.label() }, actions.onSortPopular)
        HomePage.Playlists -> SortByDropdown(state.playlistsSortBy, PlaylistsSortBy.entries, { it.label() }, actions.onSortPlaylists)
        HomePage.LocalFiles -> SortByDropdown(state.localFiles.sortBy, SortBy.entries, { it.label() }, actions.onSortLocalFiles)
        HomePage.Tonight -> SortByDropdown(state.tonight.sortBy, listOf(SortBy.LastPlayed), { it.label() }, {})
    }
}

/**
 * A page's list
 */
@Composable
private fun HomePageContent(
    page: HomePage,
    state: HomeUiState,
    actions: HomeActions,
    selectionActions: SongSelectionActions,
    navigation: HomeNavigation,
) {
    when (page) {
        // where the tabs the user writes are saved
        HomePage.Favorites -> SongListView(
            songs = state.favorites.songs,
            isLoading = state.favorites.isLoading,
            emptyListText = stringResource(R.string.empty_favorites),
            onNavigateToTab = { navigation.toTab(it, TabSource.FAVORITES) },
            selectedEntryIds = state.selection.selectedEntryIds,
            onToggleSelected = selectionActions.onToggleSong,
            tags = state.availableTags,
            selectedTags = state.selectedTags,
            onToggleTag = actions.onToggleTag,
        )

        HomePage.Popular -> SongListView(
            songs = state.popular.songs,
            isLoading = state.popular.isLoading,
            emptyListText = stringResource(R.string.empty_popular),
            onNavigateToTab = { navigation.toTab(it, TabSource.POPULAR) },
            selectedEntryIds = state.selection.selectedEntryIds,
            onToggleSelected = selectionActions.onToggleSong,
            tags = state.availableTags,
            selectedTags = state.selectedTags,
            onToggleTag = actions.onToggleTag,
        )

        HomePage.Playlists -> PlaylistListView(
            playlists = state.playlists,
            sharedSyncIds = state.sharedPlaylistSyncIds,
            sharedWithPeopleSyncIds = state.playlistsSharedWithPeople,
            playlistCount = state.playlistCount,
            query = state.playlistQuery,
            onQueryChange = actions.onSearchPlaylists,
            onCreatePlaylist = actions.onCreatePlaylist,
            onNavigateToPlaylist = navigation.toPlaylist
        )
        HomePage.LocalFiles -> LocalFilesHomePage(state, tonight = false, onNavigateToTab = { navigation.toTab(it, TabSource.PLAYLIST) }, onToggleTag = actions.onToggleTag, onSaveTonight = actions.onSaveTonight)
        HomePage.Tonight -> LocalFilesHomePage(state, tonight = true, onNavigateToTab = { navigation.toTab(it, TabSource.PLAYLIST) }, onToggleTag = actions.onToggleTag, onSaveTonight = actions.onSaveTonight)
    }
}

@Composable
private fun horizontalSafeDrawingInsets() = WindowInsets(
    left = WindowInsets.safeDrawing.getLeft(LocalDensity.current, LocalLayoutDirection.current),
    right = WindowInsets.safeDrawing.getRight(LocalDensity.current, LocalLayoutDirection.current)
)

/**
 * Home on a tablet: a navigation rail beside the page, with search at the top of it
 *
 * @param onNavigateToTuner Opens the tuner, or null to hide it on a device without a microphone
 */
@Composable
private fun HomeTabletLayout(
    currentPage: HomePage,
    onPageSelected: (HomePage) -> Unit,
    onPageViewed: (HomePage) -> Unit,
    onNavigateToTuner: (() -> Unit)?,
    onOpenMenu: () -> Unit,
    searchBar: @Composable ColumnScope.() -> Unit,
    sortByDropdown: @Composable (HomePage) -> Unit,
    pageContent: @Composable (HomePage) -> Unit,
) {
    Row(modifier = Modifier.windowInsetsPadding(horizontalSafeDrawingInsets())) {
        HomeNavigationRail(
            currentPage = currentPage,
            onPageSelected = onPageSelected,
            onNavigateToTuner = onNavigateToTuner,
            onOpenSettings = onOpenMenu,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
        ) {
            searchBar()
            Box(modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp)) {
                sortByDropdown(currentPage)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp)
            ) {
                pageContent(currentPage)
            }
        }
    }

    LaunchedEffect(currentPage) {
        onPageViewed(currentPage)
    }
}

/**
 * Home on a phone: tabs above pages the user can swipe between. In landscape the search bar, tabs
 * and sort are beside the list instead of above it.
 */
@Composable
private fun HomePhoneLayout(
    windowSize: WindowSize,
    initialPage: HomePage,
    onPageSettled: (HomePage) -> Unit,
    searchBar: @Composable ColumnScope.() -> Unit,
    sortByDropdown: @Composable (HomePage) -> Unit,
    pageContent: @Composable (HomePage) -> Unit,
) {
    val pages = HomePage.entries
    val pagerState = rememberPagerState(initialPage = initialPage.ordinal, pageCount = { pages.size })
    // the Sort By dropdowns are in a pager of their own, which scrolls with the lists'
    val sortPagerState = rememberPagerState(initialPage = initialPage.ordinal, pageCount = { pages.size })
    val scrollingFollowingPair by remember {
        derivedStateOf {
            if (pagerState.isScrollInProgress) {
                pagerState to sortPagerState
            } else if (sortPagerState.isScrollInProgress) {
                sortPagerState to pagerState
            } else null
        }
    }
    val scope = rememberCoroutineScope()
    // every page stays composed, ready to swipe to, except while keys move the focus: Tab would move it
    // onto a page that isn't shown and scroll the pager there. The pages keep their state meanwhile.
    val keyboardNavigation = keyboardNavigation()
    val pagesComposed = if (keyboardNavigation) 0 else pages.size
    val pageStateHolder = rememberSaveableStateHolder()
    LaunchedEffect(initialPage) {
        // a jump isn't a scroll the pagers would follow each other through, so move both
        pagerState.scrollToPage(initialPage.ordinal)
        if (!keyboardNavigation) sortPagerState.scrollToPage(initialPage.ordinal)
    }
    // the Sort By pager isn't shown while keys move the focus, so it may have missed pages
    LaunchedEffect(keyboardNavigation) {
        if (!keyboardNavigation) sortPagerState.scrollToPage(pagerState.currentPage)
    }

    val content = @Composable {
        Column(modifier = if (windowSize.isShortAndWide && !LocalFullScreenLayout.current) Modifier.fillMaxWidth(0.4f) else Modifier) {
            searchBar()
            PrimaryTabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = Color.Unspecified
            ) {
                pages.forEach { page ->
                    val selected = pagerState.currentPage == page.ordinal
                    val item = page.navigationItem()
                    Tab(
                        icon = { Icon(imageVector = if (selected) item.activeIcon else item.inactiveIcon, contentDescription = null) },
                        text = { Text(item.title) },
                        selected = selected,
                        onClick = { scope.launch { pagerState.animateScrollToPage(page.ordinal) } }
                    )
                }
            }

            if (keyboardNavigation) {
                // only the page's own: Tab would pass through the Sort By of the pages beside it
                Box(modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp)) {
                    sortByDropdown(pages[pagerState.currentPage])
                }
            } else {
                HorizontalPager(
                    state = sortPagerState,
                    verticalAlignment = Alignment.Top,
                    beyondViewportPageCount = pages.size,
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp),
                    pageSpacing = 8.dp,
                ) { page ->
                    sortByDropdown(pages[page])
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            verticalAlignment = Alignment.Top,
            beyondViewportPageCount = pagesComposed,
            contentPadding = PaddingValues(horizontal = 8.dp),
            pageSpacing = 8.dp,
            modifier = Modifier
                .fillMaxHeight()
        ) { page ->
            pageStateHolder.SaveableStateProvider("list$page") {
                pageContent(pages[page])
            }
        }
    }

    if (windowSize.isShortAndWide && !LocalFullScreenLayout.current) {
        Row(
            modifier = Modifier.windowInsetsPadding(horizontalSafeDrawingInsets()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            content()
        }
    } else {
        Column(
            modifier = Modifier
                .windowInsetsPadding(horizontalSafeDrawingInsets())
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
        ) {
            content()
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { onPageSettled(pages[it]) }
    }

    LaunchedEffect(scrollingFollowingPair) {
        val (scrollingState, followingState) = scrollingFollowingPair ?: return@LaunchedEffect
        snapshotFlow { Pair(scrollingState.currentPage, scrollingState.currentPageOffsetFraction) }
            .collect { (currentPage, currentPageOffsetFraction) ->
                followingState.scrollToPage(
                    page = currentPage,
                    pageOffsetFraction = currentPageOffsetFraction
                )
            }
    }
}

/**
 * How a page's tab or navigation rail item shows it
 */
private class HomeNavigationItem(val title: String, val inactiveIcon: ImageVector, val activeIcon: ImageVector)

@Composable
private fun HomePage.navigationItem() = when (this) {
    HomePage.Favorites -> HomeNavigationItem(stringResource(id = R.string.title_favorites_playlist), Icons.Default.FavoriteBorder, Icons.Filled.Favorite)
    HomePage.Popular -> HomeNavigationItem(stringResource(id = R.string.title_popular_playlist), Icons.Outlined.Person, Icons.Filled.Person)
    HomePage.Playlists -> HomeNavigationItem(
        stringResource(id = R.string.title_playlists_page),
        ImageVector.vectorResource(R.drawable.ic_playlist_play_light),
        ImageVector.vectorResource(R.drawable.ic_playlist_play)
    )
    HomePage.LocalFiles -> HomeNavigationItem(stringResource(R.string.title_local_files_page), Icons.Outlined.Folder, Icons.Filled.Folder)
    HomePage.Tonight -> HomeNavigationItem(stringResource(R.string.title_tonight_page), Icons.Outlined.History, Icons.Filled.History)
}

/**
 * The home screen's navigation on a tablet: its pages, then the tuner and the menu with the settings
 */
@Composable
private fun HomeNavigationRail(
    currentPage: HomePage,
    onPageSelected: (HomePage) -> Unit,
    onNavigateToTuner: (() -> Unit)?,
    onOpenSettings: () -> Unit,
) {
    NavigationRail(
        containerColor = Color.Unspecified,
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical),
    ) {
        Spacer(Modifier.height(8.dp))
        HomePage.entries.forEach { page ->
            val selected = currentPage == page
            val item = page.navigationItem()
            NavigationRailItem(
                selected = selected,
                onClick = { onPageSelected(page) },
                icon = { Icon(if (selected) item.activeIcon else item.inactiveIcon, contentDescription = null) },
                label = { Text(item.title) },
            )
        }
        Spacer(Modifier.weight(1f))
        if (onNavigateToTuner != null) {
            NavigationRailItem(
                selected = false,
                onClick = onNavigateToTuner,
                icon = { Icon(Icons.Default.GraphicEq, contentDescription = null) },
                label = { Text(stringResource(id = R.string.tuner_title)) },
            )
        }
        NavigationRailItem(
            selected = false,
            onClick = onOpenSettings,
            icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
            label = { Text(stringResource(id = R.string.menu_section_settings)) },
        )
    }
}

@Preview(
    name = "Phone, landscape",
    device = "spec:width=411dp,height=891dp,dpi=420,isRound=false,chinSize=0dp,orientation=landscape"
)
@PhoneAndTabletPreviews
@Composable
private fun HomeScreenPreview() {
    AppTheme {
        HomeScreen(
            state = HomeUiState(importProgress = 0.6f),
            searchBar = TabsSearchBarState(query = ""),
            actions = HomeActions(),
            selectionActions = SongSelectionActions(),
            navigation = HomeNavigation(),
        )
    }
}
