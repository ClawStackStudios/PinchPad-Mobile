package com.example.ui.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import com.example.data.remote.Note
import com.example.data.remote.NoteCreateRequest
import com.example.data.remote.NoteUpdateRequest
import com.example.data.remote.Pot
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.RedAccent
import com.example.ui.theme.WarningText
import com.example.ui.theme.MutedText
import kotlinx.coroutines.launch

import com.example.ui.feature.addnote.AddNoteDialog
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext

import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.border
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    sharedUrlFlow: StateFlow<String?>,
    onSharedUrlConsumed: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }
    var showAddPotDialog by remember { mutableStateOf(false) }
    var noteToEdit by remember { mutableStateOf<Note?>(null) }
    val context = LocalContext.current
    val sharedUrl by sharedUrlFlow.collectAsStateWithLifecycle()

    val activeFilter = (uiState as? DashboardState.Success)?.selectedFilter ?: "all"
    val activePotId = (uiState as? DashboardState.Success)?.selectedPotId
    val activeSearch = (uiState as? DashboardState.Success)?.searchQuery ?: ""
    val pots = (uiState as? DashboardState.Success)?.pots ?: emptyList()
    val counts = (uiState as? DashboardState.Success)?.counts

    LaunchedEffect(sharedUrl) {
        if (sharedUrl != null) {
            noteToEdit = null
            showAddDialog = true
        }
    }

    val listState = rememberLazyListState()
    val shouldLoadMore = remember {
        derivedStateOf {
            val lastVisibleItem = listState.layoutInfo.visibleItemsInfo.lastOrNull()
                ?: return@derivedStateOf false
            lastVisibleItem.index >= listState.layoutInfo.totalItemsCount - 5
        }
    }

    LaunchedEffect(shouldLoadMore.value) {
        if (shouldLoadMore.value && uiState is DashboardState.Success) {
            viewModel.loadNotes(reset = false)
        }
    }

    if (showAddPotDialog) {
        AddPotDialog(
            onDismiss = { showAddPotDialog = false },
            onSubmit = { name, color ->
                viewModel.addPot(
                    name = name,
                    color = color,
                    onSuccess = {
                        showAddPotDialog = false
                        Toast.makeText(context, "Pot '$name' created!", Toast.LENGTH_SHORT).show()
                    },
                    onError = { error ->
                        Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                    }
                )
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(300.dp)
            ) {
                // 1. Logo Brand Area
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(style = SpanStyle(color = AmberAccent)) { append("Pinch") }
                                withStyle(style = SpanStyle(color = RedAccent)) { append("Pad") }
                            },
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "🦞",
                            fontSize = 22.sp
                        )
                    }
                    Text(
                        text = "ClawStack Studios©™",
                        color = MutedText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))

                // 2. Search Box
                OutlinedTextField(
                    value = activeSearch,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = { Text("Search pearls...", fontSize = 13.sp, color = MutedText) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = MutedText) },
                    trailingIcon = if (activeSearch.isNotEmpty()) {
                        {
                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AmberAccent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                )

                // 3. Navigation items and folder list (scrolling area)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    // All Notes
                    DrawerNavItem(
                        icon = { Icon(Icons.Outlined.ShoppingCart, contentDescription = null, tint = if (activeFilter == "all" && activePotId == null) AmberAccent else MutedText) },
                        label = "All Notes",
                        badgeValue = counts?.all,
                        selected = activeFilter == "all" && activePotId == null,
                        activeBgColor = Color(0x1F0EA5E9),
                        activeTextColor = AmberAccent,
                        onClick = {
                            viewModel.setFilter("all")
                            scope.launch { drawerState.close() }
                        }
                    )

                    // Starred
                    DrawerNavItem(
                        icon = { Icon(Icons.Default.Star, contentDescription = null, tint = if (activeFilter == "starred" && activePotId == null) WarningText else MutedText) },
                        label = "Starred",
                        badgeValue = counts?.starred,
                        selected = activeFilter == "starred" && activePotId == null,
                        activeBgColor = Color(0x1FF59E0B),
                        activeTextColor = WarningText,
                        onClick = {
                            viewModel.setFilter("starred")
                            scope.launch { drawerState.close() }
                        }
                    )
                    
                    // Pinned
                    DrawerNavItem(
                        icon = { Text("📌", fontSize = 16.sp) },
                        label = "Pinned",
                        badgeValue = counts?.pinned,
                        selected = activeFilter == "pinned" && activePotId == null,
                        activeBgColor = Color(0x1F0EA5E9),
                        activeTextColor = AmberAccent,
                        onClick = {
                            viewModel.setFilter("pinned")
                            scope.launch { drawerState.close() }
                        }
                    )

                    // Tags
                    DrawerNavItem(
                        icon = { Icon(Icons.Default.Favorite, contentDescription = null, tint = if (activeFilter == "tags" && activePotId == null) Color(0xFF0284C7) else MutedText) },
                        label = "Tags",
                        badgeValue = counts?.tags,
                        selected = activeFilter == "tags" && activePotId == null,
                        activeBgColor = Color(0x1F0284C7),
                        activeTextColor = Color(0xFF0284C7),
                        onClick = {
                            viewModel.setFilter("tags")
                            scope.launch { drawerState.close() }
                        }
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )

                    // Pots Header with Add Pot Button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 24.dp, start = 24.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "POTS 🐚",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MutedText,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                .clickable {
                                    showAddPotDialog = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Pot",
                                tint = MutedText,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    // Pots List
                    if (pots.isEmpty()) {
                        Text(
                            text = "No pots active",
                            fontSize = 13.sp,
                            color = MutedText,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                        )
                    } else {
                        pots.forEach { pot ->
                            val isPotSelected = activePotId == pot.id
                            val folderColor = remember(pot.color) {
                                try {
                                    Color(android.graphics.Color.parseColor(pot.color))
                                } catch (e: Exception) {
                                    AmberAccent
                                }
                            }
                            DrawerNavItem(
                                icon = {
                                    Canvas(modifier = Modifier.size(10.dp)) {
                                        drawCircle(color = folderColor)
                                    }
                                },
                                label = pot.name,
                                badgeValue = null,
                                selected = isPotSelected,
                                activeBgColor = Color(0x1F0EA5E9),
                                activeTextColor = AmberAccent,
                                onClick = {
                                    viewModel.selectPot(pot.id)
                                    scope.launch { drawerState.close() }
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))

                // 4. Action Footer Settings/System
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    // Settings
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings", tint = AmberAccent) },
                        label = { Text("Settings", fontWeight = FontWeight.Bold) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )

                    // Database Stats
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Info, contentDescription = "Database Stats", tint = WarningText) },
                        label = { Text("Database Stats", fontWeight = FontWeight.Bold) },
                        selected = false,
                        onClick = {
                            viewModel.loadNotes(reset = true)
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )

                    // Claw Out / Logout
                    NavigationDrawerItem(
                        icon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Logout", tint = RedAccent) },
                        label = { Text("Logout (Clear Key)", fontWeight = FontWeight.Bold, color = RedAccent) },
                        selected = false,
                        onClick = {
                            viewModel.logout(onLogout)
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                val titleText = when {
                    activePotId != null -> {
                        pots.find { it.id == activePotId }?.name ?: "Pot View"
                    }
                    activeFilter == "starred" -> "Starred Pearls"
                    activeFilter == "pinned" -> "Pinned Pearls"
                    activeFilter == "tags" -> "Tagged Pearls"
                    else -> "All Pearls"
                }
                TopAppBar(
                    title = { Text(titleText, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    actions = {
                        IconButton(onClick = { 
                            noteToEdit = null
                            showAddDialog = true 
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "Add Pearl", tint = AmberAccent)
                        }
                    }
                )
            },
            modifier = modifier.fillMaxSize()
        ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when (val state = uiState) {
                is DashboardState.Loading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = AmberAccent
                    )
                }
                is DashboardState.Error -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = "Error loading pool", color = RedAccent)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = state.message, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { viewModel.loadNotes() },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberAccent)
                        ) {
                            Text("Retry")
                        }
                    }
                }
                is DashboardState.Success -> {
                    if (state.notes.isEmpty()) {
                        Text(
                            text = "Your reef is empty.",
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(state.notes, key = { it.id }) { note ->
                                PearlCard(
                                    note = note,
                                    onLongPress = {
                                        noteToEdit = note
                                        showAddDialog = true
                                    },
                                    onClick = {
                                        noteToEdit = note
                                        showAddDialog = true
                                    }
                                )
                            }

                            if (state.isLoadingMore) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            color = AmberAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
    
    androidx.compose.animation.AnimatedVisibility(
        visible = showAddDialog,
        enter = androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(250)),
        exit = androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(200))
    ) {
        AddNoteDialog(
            noteToEdit = noteToEdit,
            availablePots = pots,
            onDismiss = {
                showAddDialog = false
                noteToEdit = null
                if (sharedUrl != null) onSharedUrlConsumed()
            },
            onSubmitAdd = { request ->
                viewModel.addNote(
                    request = request,
                    onSuccess = {
                        showAddDialog = false
                        noteToEdit = null
                        if (sharedUrl != null) onSharedUrlConsumed()
                        Toast.makeText(context, "Pearl added!", Toast.LENGTH_SHORT).show()
                    },
                    onError = { error ->
                        Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                    }
                )
            },
            onSubmitEdit = { id, request ->
                viewModel.editNote(
                    id = id,
                    request = request,
                    onSuccess = {
                        showAddDialog = false
                        noteToEdit = null
                        Toast.makeText(context, "Pearl updated!", Toast.LENGTH_SHORT).show()
                    },
                    onError = { error ->
                        Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                    }
                )
            }
        )
    }
    } // close Box
}

@Composable
fun PearlCard(
    note: Note,
    onLongPress: () -> Unit,
    onClick: () -> Unit
) {
    val json = remember { kotlinx.serialization.json.Json { ignoreUnknownKeys = true } }
    val tagsList = remember(note.tags) { note.getTagsList(json) }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = { onLongPress() },
                    onTap = { onClick() }
                )
            }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Title & Status Indicators Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.title,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                
                // Indicators Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (note.isPinned) {
                        Text("📌", fontSize = 14.sp)
                    }
                    if (note.isStarred) {
                        Text("⭐", fontSize = 14.sp)
                    }
                    if (note.isArchived) {
                        Icon(
                            imageVector = Icons.Default.Archive,
                            contentDescription = "Archived",
                            tint = AmberAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (note.content.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = note.content,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Tags section at the bottom
            if (tagsList.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    tagsList.forEach { tag ->
                        val hash = abs(tag.hashCode())
                        val tagColors = listOf(
                            Color(0xFF06B6D4), // Cyan
                            Color(0xFFF59E0B), // Amber
                            Color(0xFFEF4444)  // Lobster Red
                        )
                        val color = tagColors[hash % tagColors.size]
                        
                        Box(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                .border(0.5.dp, color.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = tag.uppercase(),
                                color = color,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DrawerNavItem(
    icon: @Composable () -> Unit,
    label: String,
    badgeValue: Int?,
    selected: Boolean,
    activeBgColor: Color,
    activeTextColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) activeBgColor else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            color = if (selected) activeTextColor else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        if (badgeValue != null) {
            Box(
                modifier = Modifier
                    .background(
                        color = if (selected) activeTextColor.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(100.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badgeValue.toString(),
                    color = if (selected) activeTextColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

