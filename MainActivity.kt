package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutUser
import com.example.data.CadenceRepository
import com.example.data.DateKeys
import com.example.data.FirestoreCadenceDataSource
import com.example.data.LocalCadenceDataSource
import com.example.data.TargetHorizon
import com.example.data.UserPrefs
import com.example.reminders.ReminderScheduler
import com.example.ui.screens.ActivityEditorSheet
import com.example.ui.screens.DailyPlannerScreen
import com.example.ui.screens.PreferencesEditorSheet
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.ReminderEditorSheet
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.TargetEditorSheet
import com.example.ui.screens.TargetsScreen
import com.example.ui.theme.CadenceTheme
import com.example.viewmodel.CadenceTab
import com.example.viewmodel.CadenceViewModel
import com.example.viewmodel.EditorModal
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderScheduler.ensureChannel(this)
        enableEdgeToEdge()
        setContent {
            CadenceTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val sessionKey = user?.uid ?: LocalCadenceDataSource.LOCAL_USER_ID
    key(sessionKey) {
        val viewModel: CadenceViewModel = viewModel(
            key = sessionKey,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    val dataSource = if (user != null) {
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        FirestoreCadenceDataSource(CadenceRepository(db), user.uid)
                    } else {
                        LocalCadenceDataSource(app.applicationContext)
                    }
                    CadenceViewModel(
                        dataSource = dataSource,
                        currentUserId = sessionKey,
                        appContext = app.applicationContext
                    )
                }
            }
        )
        CadenceMainShell(
            viewModel = viewModel,
            isSignedIn = user != null,
            userDisplayName = user?.displayName,
            userEmail = user?.email
        )
    }
}

@Composable
private fun CadenceMainShell(
    viewModel: CadenceViewModel,
    isSignedIn: Boolean,
    userDisplayName: String?,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedDateKey by viewModel.selectedDateKey.collectAsStateWithLifecycle()
    val targetHorizon by viewModel.targetHorizon.collectAsStateWithLifecycle()
    val selectedWeekKey by viewModel.selectedWeekKey.collectAsStateWithLifecycle()
    val selectedMonthKey by viewModel.selectedMonthKey.collectAsStateWithLifecycle()
    val activeModal by viewModel.activeModal.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val prefsState by viewModel.prefsState.collectAsStateWithLifecycle()
    val activitiesState by viewModel.activitiesState.collectAsStateWithLifecycle()
    val targetsState by viewModel.targetsState.collectAsStateWithLifecycle()
    val remindersState by viewModel.remindersState.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()

    val prefs = (prefsState as? UiState.Success)?.data
        ?: UserPrefs(userId = viewModel.currentUserId, dailyGoalHours = 8L, dayStartHour = 6L, dayEndHour = 22L)
    val activities = (activitiesState as? UiState.Success)?.data.orEmpty()
    val targets = (targetsState as? UiState.Success)?.data.orEmpty()
    val reminders = (remindersState as? UiState.Success)?.data.orEmpty()

    val mainWeeklyTarget = targets.firstOrNull {
        it.horizonEnum == TargetHorizon.WEEKLY && it.periodKey == selectedWeekKey && !it.completed
    } ?: targets.firstOrNull {
        it.horizonEnum == TargetHorizon.WEEKLY && it.periodKey == selectedWeekKey
    }

    val upcomingActivityReminders = activities.filter {
        it.reminderEnabled && !it.completed && it.dateKey >= DateKeys.todayKey()
    }.take(6)

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val syncError = (activitiesState as? UiState.Error)?.message
        ?: (targetsState as? UiState.Error)?.message
        ?: (remindersState as? UiState.Error)?.message
        ?: (prefsState as? UiState.Error)?.message
    LaunchedEffect(syncError) {
        if (!syncError.isNullOrBlank()) {
            snackbarHostState.showSnackbar(syncError)
        }
    }

    BackHandler(enabled = selectedTab != CadenceTab.TODAY) {
        viewModel.selectTab(CadenceTab.TODAY)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (selectedTab != CadenceTab.PROGRESS) {
                    FloatingActionButton(
                        onClick = {
                            when (selectedTab) {
                                CadenceTab.TODAY -> viewModel.openNewActivity()
                                CadenceTab.TARGETS -> viewModel.openNewTarget()
                                CadenceTab.RITUALS -> viewModel.openNewReminder()
                                CadenceTab.PROGRESS -> Unit
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp),
                        elevation = FloatingActionButtonDefaults.elevation(2.dp),
                        modifier = Modifier.testTag("primary_add_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Add item",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = 0.dp
                    ) {
                        CadenceTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        CadenceTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                    ) {
                        Crossfade(targetState = selectedTab, label = "tab_crossfade") { tab ->
                            when (tab) {
                                CadenceTab.TODAY -> DailyPlannerScreen(
                                    selectedDateKey = selectedDateKey,
                                    activities = activities,
                                    prefs = prefs,
                                    analytics = analytics,
                                    mainWeeklyTarget = mainWeeklyTarget,
                                    onSelectDate = viewModel::selectDate,
                                    onShiftDay = viewModel::shiftSelectedDay,
                                    onJumpToday = viewModel::jumpToToday,
                                    onAddActivityAtHour = { h -> viewModel.openNewActivity(h) },
                                    onEditActivity = viewModel::openEditActivity,
                                    onToggleComplete = viewModel::toggleActivityCompleted,
                                    onToggleReminder = viewModel::toggleActivityReminder,
                                    onOpenPreferences = viewModel::openPreferences,
                                    onOpenTargets = { viewModel.selectTab(CadenceTab.TARGETS) }
                                )

                                CadenceTab.TARGETS -> TargetsScreen(
                                    horizon = targetHorizon,
                                    selectedWeekKey = selectedWeekKey,
                                    selectedMonthKey = selectedMonthKey,
                                    targets = targets,
                                    onSelectHorizon = viewModel::selectTargetHorizon,
                                    onShiftWeek = viewModel::shiftSelectedWeek,
                                    onShiftMonth = viewModel::shiftSelectedMonth,
                                    onAddTarget = viewModel::openNewTarget,
                                    onEditTarget = viewModel::openEditTarget,
                                    onAdjustProgress = viewModel::adjustTargetProgress,
                                    onToggleComplete = viewModel::toggleTargetCompleted
                                )

                                CadenceTab.PROGRESS -> ProgressScreen(
                                    selectedDateKey = selectedDateKey,
                                    selectedMonthKey = selectedMonthKey,
                                    analytics = analytics,
                                    onSelectDate = viewModel::selectDate
                                )

                                CadenceTab.RITUALS -> RemindersScreen(
                                    isSignedIn = isSignedIn,
                                    userDisplayName = userDisplayName,
                                    userEmail = userEmail,
                                    prefs = prefs,
                                    reminders = reminders,
                                    upcomingActivityReminders = upcomingActivityReminders,
                                    onAddReminder = viewModel::openNewReminder,
                                    onEditReminder = viewModel::openEditReminder,
                                    onToggleReminder = viewModel::toggleReminder,
                                    onToggleActivityReminder = viewModel::toggleActivityReminder,
                                    onOpenPreferences = viewModel::openPreferences,
                                    onSignIn = {
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onAuthSuccess = {},
                                            onAuthError = { msg ->
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(msg)
                                                }
                                            }
                                        )
                                    },
                                    onSignOut = {
                                        signOutUser(credentialManager, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    when (val modal = activeModal) {
        is EditorModal.EditActivity -> ActivityEditorSheet(
            initial = modal.activity,
            isSaving = isSaving,
            onDismiss = viewModel::dismissModal,
            onSave = viewModel::saveActivity,
            onDelete = viewModel::deleteActivity
        )
        is EditorModal.EditTarget -> TargetEditorSheet(
            initial = modal.target,
            isSaving = isSaving,
            onDismiss = viewModel::dismissModal,
            onSave = viewModel::saveTarget,
            onDelete = viewModel::deleteTarget
        )
        is EditorModal.EditReminder -> ReminderEditorSheet(
            initial = modal.reminder,
            isSaving = isSaving,
            onDismiss = viewModel::dismissModal,
            onSave = viewModel::saveReminder,
            onDelete = viewModel::deleteReminder
        )
        is EditorModal.EditPreferences -> PreferencesEditorSheet(
            prefs = prefs,
            isSaving = isSaving,
            onDismiss = viewModel::dismissModal,
            onSave = viewModel::savePreferences
        )
        null -> Unit
    }
}

private fun tabIcon(tab: CadenceTab, selected: Boolean) = when (tab) {
    CadenceTab.TODAY -> if (selected) Icons.Filled.CalendarToday else Icons.Outlined.CalendarToday
    CadenceTab.TARGETS -> if (selected) Icons.Filled.Flag else Icons.Outlined.Flag
    CadenceTab.PROGRESS -> if (selected) Icons.Filled.BarChart else Icons.Outlined.BarChart
    CadenceTab.RITUALS -> if (selected) Icons.Filled.Notifications else Icons.Outlined.Notifications
}
