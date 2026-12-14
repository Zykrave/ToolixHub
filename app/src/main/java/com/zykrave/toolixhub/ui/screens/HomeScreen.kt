package com.zykrave.toolixhub.ui.screens

import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zykrave.toolixhub.model.ToolCategory
import com.zykrave.toolixhub.model.ToolItem
import com.zykrave.toolixhub.model.ToolsRegistry
import com.zykrave.toolixhub.model.accentColor
import com.zykrave.toolixhub.ui.components.EmptyStateView
import com.zykrave.toolixhub.ui.components.ToolixCard
import com.zykrave.toolixhub.ui.components.ToolixFilterChip
import com.zykrave.toolixhub.ui.components.ToolixIconChip
import com.zykrave.toolixhub.ui.theme.BrutalBorderColor
import com.zykrave.toolixhub.ui.theme.BrutalBorderWidth
import com.zykrave.toolixhub.ui.theme.ToolixAmber
import com.zykrave.toolixhub.ui.theme.ToolixEmerald
import com.zykrave.toolixhub.ui.theme.ToolixPurple
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    favorites: Set<String>,
    recents: List<String>,
    onToggleFavorite: (String) -> Unit,
    onNavigateToTool: (ToolItem) -> Unit,
    onNavigateToSettings: () -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var filterFavoritesOnly by rememberSaveable { mutableStateOf(false) }

    val selectedCategory = remember(selectedCategoryName) {
        selectedCategoryName?.let { name -> ToolCategory.entries.find { it.name == name } }
    }
    val activeFilterKey = when {
        filterFavoritesOnly -> "favorites"
        selectedCategory != null -> "cat_${selectedCategory.name}"
        else -> "all"
    }

    val savedScrollPositions = rememberSaveable(
        saver = Saver<MutableMap<String, Pair<Int, Int>>, Bundle>(
            save = { map ->
                Bundle().apply {
                    map.forEach { (k, v) -> putIntArray(k, intArrayOf(v.first, v.second)) }
                }
            },
            restore = { bundle ->
                mutableMapOf<String, Pair<Int, Int>>().apply {
                    bundle.keySet().forEach { k ->
                        bundle.getIntArray(k)?.let { arr ->
                            if (arr.size == 2) put(k, arr[0] to arr[1])
                        }
                    }
                }
            }
        )
    ) { mutableMapOf() }

    val gridState = rememberLazyGridState()
    val chipRowState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(activeFilterKey) {
        val (targetIdx, targetOffset) = savedScrollPositions[activeFilterKey] ?: (0 to 0)
        gridState.scrollToItem(targetIdx, targetOffset)
    }

    DisposableEffect(activeFilterKey) {
        onDispose {
            savedScrollPositions[activeFilterKey] =
                gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
        }
    }

    val selectedChipIndex = when {
        filterFavoritesOnly -> 1
        selectedCategory != null -> 2 + ToolCategory.entries.indexOf(selectedCategory)
        else -> 0
    }

    LaunchedEffect(selectedChipIndex) {
        val layoutInfo = chipRowState.layoutInfo
        val itemInfo = layoutInfo.visibleItemsInfo.find { it.index == selectedChipIndex }
        val isFullyVisible = itemInfo != null &&
            itemInfo.offset >= layoutInfo.viewportStartOffset &&
            (itemInfo.offset + itemInfo.size) <= layoutInfo.viewportEndOffset
        if (!isFullyVisible) {
            chipRowState.animateScrollToItem(selectedChipIndex)
        }
    }

    val allTools: List<ToolItem> = remember { ToolsRegistry.allTools }

    // Filtered tools
    val filteredTools = remember(searchQuery, selectedCategory, filterFavoritesOnly, favorites) {
        allTools.filter { tool ->
            val matchesCategory = selectedCategory == null || tool.category == selectedCategory
            val matchesQuery = searchQuery.isBlank() ||
                    tool.title.contains(searchQuery, ignoreCase = true) ||
                    tool.description.contains(searchQuery, ignoreCase = true)
            val matchesFav = !filterFavoritesOnly || favorites.contains(tool.id)

            matchesCategory && matchesQuery && matchesFav
        }
    }

    val recentTools: List<ToolItem> = remember(recents) {
        recents.mapNotNull { id -> allTools.find { it.id == id } }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ToolixHub",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = ToolixPurple
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                    .border(BrutalBorderWidth, BrutalBorderColor)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(ToolixEmerald)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "OFFLINE",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Everyday Utility Swiss Knife",
                            style = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.4.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onNavigateToSettings,
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(imageVector = Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 160.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Search Input Header
            item(span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { newQuery ->
                        if (newQuery != searchQuery) {
                            searchQuery = newQuery
                            savedScrollPositions[activeFilterKey] = 0 to 0
                            scope.launch { gridState.scrollToItem(0, 0) }
                        }
                    },
                    placeholder = { Text("Search ${allTools.size} offline utilities...") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.primary)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    searchQuery = ""
                                    savedScrollPositions[activeFilterKey] = 0 to 0
                                    scope.launch { gridState.scrollToItem(0, 0) }
                                }
                            ) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RectangleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = BrutalBorderColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_tools_input")
                )
            }

            // Category Filter Chips Row
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(
                    state = chipRowState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    item {
                        ToolixFilterChip(
                            selected = selectedCategory == null && !filterFavoritesOnly,
                            onClick = {
                                savedScrollPositions[activeFilterKey] =
                                    gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
                                selectedCategoryName = null
                                filterFavoritesOnly = false
                            },
                            label = "All Tools (${allTools.size})"
                        )
                    }

                    item {
                        ToolixFilterChip(
                            selected = filterFavoritesOnly,
                            onClick = {
                                savedScrollPositions[activeFilterKey] =
                                    gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
                                filterFavoritesOnly = !filterFavoritesOnly
                                if (filterFavoritesOnly) selectedCategoryName = null
                            },
                            label = "★ Favorites (${favorites.size})",
                            selectedAccentColor = ToolixAmber
                        )
                    }

                    val categories = ToolCategory.entries
                    items(categories.size) { index ->
                        val cat = categories[index]
                        ToolixFilterChip(
                            selected = selectedCategory == cat && !filterFavoritesOnly,
                            onClick = {
                                savedScrollPositions[activeFilterKey] =
                                    gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
                                selectedCategoryName = if (selectedCategory == cat) null else cat.name
                                filterFavoritesOnly = false
                            },
                            label = cat.title,
                            selectedAccentColor = cat.accentColor()
                        )
                    }
                }
            }

            // Recents Section (Only visible when no search query and recents exist)
            if (searchQuery.isBlank() && selectedCategory == null && !filterFavoritesOnly && recentTools.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Recently Used",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(recentTools.size) { index ->
                                val tool = recentTools[index]
                                Box(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .border(BrutalBorderWidth, BrutalBorderColor)
                                        .clickable { onNavigateToTool(tool) }
                                        .testTag("recent_tool_${tool.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = tool.icon,
                                            contentDescription = null,
                                            tint = tool.category.accentColor(),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = tool.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Empty State
            if (filteredTools.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyStateView(
                        icon = Icons.Default.Search,
                        title = "No tools found",
                        subtitle = "Try adjusting your search query or removing category filters"
                    )
                }
            } else {
                // Section Title
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = if (filterFavoritesOnly) "Favorite Tools" else selectedCategory?.title ?: "All Utilities",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                // Tool Grid Cards
                items(filteredTools, key = { it.id }) { tool ->
                    val isFav = favorites.contains(tool.id)
                    ToolixCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToTool(tool) }
                            .testTag("tool_card_${tool.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                ToolixIconChip(
                                    icon = tool.icon,
                                    contentDescription = tool.title,
                                    tint = tool.category.accentColor()
                                )

                                IconButton(
                                    onClick = { onToggleFavorite(tool.id) },
                                    modifier = Modifier.size(32.dp).testTag("fav_button_${tool.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Favorite",
                                        tint = if (isFav) ToolixAmber else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = tool.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = tool.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
