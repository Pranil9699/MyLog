package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.LogEntity
import com.example.ui.components.ConfettiEffect
import com.example.ui.dialogs.AddEditLogSheet
import com.example.ui.dialogs.LogDetailDialog
import com.example.ui.screens.AIInsightsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.LogsFeedScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.MyLogTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiEvent
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val isLoggedIn by viewModel.isLoggedIn.collectAsState()

            var selectedTab by remember { mutableIntStateOf(0) }

            val showAddEditSheet by viewModel.showAddEditSheet.collectAsState()
            val editingLog by viewModel.editingLog.collectAsState()

            var selectedDetailLog by remember { mutableStateOf<LogEntity?>(null) }
            var showConfetti by remember { mutableStateOf(false) }

            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()

            LaunchedEffect(Unit) {
                viewModel.uiEvent.collectLatest { event ->
                    when (event) {
                        is UiEvent.ShowConfetti -> {
                            showConfetti = true
                        }
                        is UiEvent.ShowSnackbar -> {
                            scope.launch {
                                snackbarHostState.showSnackbar(event.message)
                            }
                        }
                    }
                }
            }

            MyLogTheme(themeMode = themeMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (!isLoggedIn) {
                        AuthScreen(viewModel = viewModel)
                    } else {
                        Scaffold(
                            topBar = {
                                TopAppBar(
                                    title = {
                                        Text(
                                            text = when (selectedTab) {
                                                0 -> "MyLog 📔"
                                                1 -> "Activity Calendar 📅"
                                                2 -> "AI Chat & Insights 🤖"
                                                else -> "User Profile 👤"
                                            },
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                    },
                                    actions = {
                                        // Small subtle refresh button in top right corner
                                        IconButton(
                                            onClick = { viewModel.triggerFirebaseSync() },
                                            modifier = Modifier.testTag("btn_top_refresh")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Sync,
                                                contentDescription = "Sync Data",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    },
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        titleContentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            },
                            bottomBar = {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 8.dp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                                        .testTag("main_navigation_bar")
                                ) {
                                    NavigationBarItem(
                                        selected = selectedTab == 0,
                                        onClick = { selectedTab = 0 },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Default.MenuBook,
                                                contentDescription = "Diary",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = { Text("Diary") },
                                        modifier = Modifier.testTag("nav_item_feed")
                                    )
                                    NavigationBarItem(
                                        selected = selectedTab == 1,
                                        onClick = { selectedTab = 1 },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Default.CalendarMonth,
                                                contentDescription = "Calendar",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = { Text("Calendar") },
                                        modifier = Modifier.testTag("nav_item_calendar")
                                    )
                                    NavigationBarItem(
                                        selected = selectedTab == 2,
                                        onClick = { selectedTab = 2 },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = "AI Assistant",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = { Text("AI Assistant") },
                                        modifier = Modifier.testTag("nav_item_ai")
                                    )
                                    NavigationBarItem(
                                        selected = selectedTab == 3,
                                        onClick = { selectedTab = 3 },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = "Profile",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = { Text("Profile") },
                                        modifier = Modifier.testTag("nav_item_profile")
                                    )
                                }
                            },
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            modifier = Modifier.fillMaxSize()
                        ) { innerPadding ->
                            Crossfade(
                                targetState = selectedTab,
                                label = "tab_transition",
                                modifier = Modifier.padding(innerPadding)
                            ) { tabIndex ->
                                when (tabIndex) {
                                    0 -> LogsFeedScreen(
                                        viewModel = viewModel,
                                        onLogClick = { selectedDetailLog = it }
                                    )
                                    1 -> CalendarScreen(
                                        viewModel = viewModel,
                                        onLogClick = { selectedDetailLog = it }
                                    )
                                    2 -> AIInsightsScreen(
                                        viewModel = viewModel
                                    )
                                    else -> ProfileScreen(
                                        viewModel = viewModel
                                    )
                                }
                            }
                        }

                        // Confetti Celebration Particle Layer
                        ConfettiEffect(
                            isVisible = showConfetti,
                            onFinished = { showConfetti = false }
                        )

                        // Modal Add / Edit Sheet
                        if (showAddEditSheet) {
                            AddEditLogSheet(
                                editingLog = editingLog,
                                onDismiss = { viewModel.closeAddEditSheet() },
                                onSaveLog = { id, title, content, moodEmoji, moodLabel, category ->
                                    viewModel.saveLog(id, title, content, moodEmoji, moodLabel, category)
                                }
                            )
                        }

                        // Detail Dialog
                        selectedDetailLog?.let { log ->
                            LogDetailDialog(
                                log = log,
                                onDismiss = { selectedDetailLog = null },
                                onEdit = {
                                    selectedDetailLog = null
                                    viewModel.openEditLogSheet(it)
                                },
                                onDelete = {
                                    viewModel.deleteLog(it)
                                    selectedDetailLog = null
                                },
                                onToggleFavorite = {
                                    viewModel.toggleFavorite(it)
                                    selectedDetailLog = selectedDetailLog?.copy(isFavorite = !it.isFavorite)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
