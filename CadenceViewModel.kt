package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityBlock
import com.example.data.ActivityCategory
import com.example.data.CadenceDataSource
import com.example.data.DateKeys
import com.example.data.GoalTarget
import com.example.data.ReminderItem
import com.example.data.TargetHorizon
import com.example.data.UserPrefs
import com.example.reminders.ReminderScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class CadenceTab(val label: String) {
    TODAY("Today"),
    TARGETS("Targets"),
    PROGRESS("Progress"),
    RITUALS("Rituals")
}

data class DayBarPoint(
    val dateKey: String,
    val dayShort: String,
    val dayNum: Int,
    val plannedHours: Float,
    val completedHours: Float
)

data class CategoryShare(
    val category: ActivityCategory,
    val minutes: Long,
    val fraction: Float
)

data class AnalyticsSnapshot(
    val todayPlannedMinutes: Long = 0L,
    val todayCompletedMinutes: Long = 0L,
    val todayCompletedCount: Int = 0,
    val todayTotalCount: Int = 0,
    val weeklyBars: List<DayBarPoint> = emptyList(),
    val weeklyTotalCompletedHours: Float = 0f,
    val weeklyTotalPlannedHours: Float = 0f,
    val categoryBreakdown: List<CategoryShare> = emptyList(),
    val monthHeatmap: Map<String, Float> = emptyMap(),
    val activeStreakDays: Int = 0,
    val peakHourLabel: String = "09:00",
    val weeklyTargetRate: Float = 0f,
    val weeklyTargetsDone: Int = 0,
    val weeklyTargetsTotal: Int = 0,
    val monthlyTargetRate: Float = 0f,
    val monthlyTargetsDone: Int = 0,
    val monthlyTargetsTotal: Int = 0
)

sealed interface EditorModal {
    data class EditActivity(val activity: ActivityBlock) : EditorModal
    data class EditTarget(val target: GoalTarget) : EditorModal
    data class EditReminder(val reminder: ReminderItem) : EditorModal
    data object EditPreferences : EditorModal
}

class CadenceViewModel(
    private val dataSource: CadenceDataSource,
    val currentUserId: String,
    private val appContext: Context
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(CadenceTab.TODAY)
    val selectedTab: StateFlow<CadenceTab> = _selectedTab.asStateFlow()

    private val _selectedDateKey = MutableStateFlow(DateKeys.todayKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _targetHorizon = MutableStateFlow(TargetHorizon.WEEKLY)
    val targetHorizon: StateFlow<TargetHorizon> = _targetHorizon.asStateFlow()

    private val _selectedWeekKey = MutableStateFlow(DateKeys.weekKeyFor(DateKeys.todayKey()))
    val selectedWeekKey: StateFlow<String> = _selectedWeekKey.asStateFlow()

    private val _selectedMonthKey = MutableStateFlow(DateKeys.monthKeyFor(DateKeys.todayKey()))
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _activeModal = MutableStateFlow<EditorModal?>(null)
    val activeModal: StateFlow<EditorModal?> = _activeModal.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val prefsState: StateFlow<UiState<UserPrefs>> =
        dataSource.observePrefs().toUiState("preferences")

    val activitiesState: StateFlow<UiState<List<ActivityBlock>>> =
        dataSource.observeActivities().toUiState("activities")

    val targetsState: StateFlow<UiState<List<GoalTarget>>> =
        dataSource.observeTargets().toUiState("targets")

    val remindersState: StateFlow<UiState<List<ReminderItem>>> =
        dataSource.observeReminders().toUiState("reminders")

    val analytics: StateFlow<AnalyticsSnapshot> = combine(
        activitiesState,
        targetsState,
        selectedDateKey,
        selectedWeekKey,
        selectedMonthKey
    ) { actState, tgtState, dateKey, weekKey, monthKey ->
        val activities = (actState as? UiState.Success)?.data ?: emptyList()
        val targets = (tgtState as? UiState.Success)?.data ?: emptyList()
        computeAnalytics(activities, targets, dateKey, weekKey, monthKey)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = AnalyticsSnapshot()
    )

    fun selectTab(tab: CadenceTab) {
        _selectedTab.value = tab
    }

    fun selectDate(dateKey: String) {
        _selectedDateKey.value = dateKey
        _selectedWeekKey.value = DateKeys.weekKeyFor(dateKey)
        _selectedMonthKey.value = DateKeys.monthKeyFor(dateKey)
    }

    fun shiftSelectedDay(deltaDays: Int) = selectDate(DateKeys.shiftDays(_selectedDateKey.value, deltaDays))

    fun jumpToToday() = selectDate(DateKeys.todayKey())

    fun selectTargetHorizon(horizon: TargetHorizon) {
        _targetHorizon.value = horizon
    }

    fun shiftSelectedWeek(delta: Int) {
        _selectedWeekKey.value = DateKeys.shiftWeeks(_selectedWeekKey.value, delta)
    }

    fun shiftSelectedMonth(delta: Int) {
        _selectedMonthKey.value = DateKeys.shiftMonths(_selectedMonthKey.value, delta)
    }

    fun openNewActivity(hour: Int? = null) {
        val startHour = (hour ?: DateKeys.currentHour().coerceIn(6, 21)).toLong()
        _activeModal.value = EditorModal.EditActivity(
            ActivityBlock(
                userId = currentUserId,
                dateKey = _selectedDateKey.value,
                hour = startHour,
                minute = 0L,
                durationMinutes = 60L,
                category = ActivityCategory.FOCUS.name,
                completed = false,
                reminderEnabled = true
            )
        )
    }

    fun openEditActivity(activity: ActivityBlock) {
        _activeModal.value = EditorModal.EditActivity(activity)
    }

    fun openNewTarget(horizon: TargetHorizon = _targetHorizon.value) {
        val period = if (horizon == TargetHorizon.WEEKLY) _selectedWeekKey.value else _selectedMonthKey.value
        _activeModal.value = EditorModal.EditTarget(
            GoalTarget(
                userId = currentUserId,
                horizon = horizon.name,
                periodKey = period,
                category = if (horizon == TargetHorizon.WEEKLY) ActivityCategory.FOCUS.name else ActivityCategory.STRATEGY.name,
                progressCurrent = 0L,
                progressGoal = if (horizon == TargetHorizon.WEEKLY) 5L else 20L,
                unit = if (horizon == TargetHorizon.WEEKLY) "sessions" else "hrs"
            )
        )
    }

    fun openEditTarget(target: GoalTarget) {
        _activeModal.value = EditorModal.EditTarget(target)
    }

    fun openNewReminder() {
        _activeModal.value = EditorModal.EditReminder(
            ReminderItem(
                userId = currentUserId,
                hour = 8L,
                minute = 0L,
                enabled = true
            )
        )
    }

    fun openEditReminder(reminder: ReminderItem) {
        _activeModal.value = EditorModal.EditReminder(reminder)
    }

    fun openPreferences() {
        _activeModal.value = EditorModal.EditPreferences
    }

    fun dismissModal() {
        _activeModal.value = null
    }

    fun saveActivity(activity: ActivityBlock) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = dataSource.saveActivity(activity)
            _isSaving.value = false
            result.onSuccess { savedId ->
                val synced = activity.copy(id = savedId)
                ReminderScheduler.scheduleActivity(appContext, synced)
                _activeModal.value = null
                _messages.tryEmit(if (activity.id.isBlank()) "Hour scheduled" else "Schedule updated")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Could not save activity.")
            }
        }
    }

    fun toggleActivityCompleted(activity: ActivityBlock) {
        viewModelScope.launch {
            val next = !activity.completed
            dataSource.toggleActivityCompleted(activity.id, next)
                .onSuccess {
                    if (next) ReminderScheduler.cancelActivity(appContext, activity.id)
                    else ReminderScheduler.scheduleActivity(appContext, activity.copy(completed = false))
                }
                .onFailure { _messages.tryEmit("Could not update status.") }
        }
    }

    fun toggleActivityReminder(activity: ActivityBlock) {
        viewModelScope.launch {
            val next = !activity.reminderEnabled
            dataSource.toggleActivityReminder(activity.id, next)
                .onSuccess {
                    ReminderScheduler.scheduleActivity(appContext, activity.copy(reminderEnabled = next))
                    _messages.tryEmit(if (next) "Reminder enabled" else "Reminder muted")
                }
                .onFailure { _messages.tryEmit("Could not update reminder.") }
        }
    }

    fun deleteActivity(activityId: String) {
        viewModelScope.launch {
            dataSource.deleteActivity(activityId)
                .onSuccess {
                    ReminderScheduler.cancelActivity(appContext, activityId)
                    _activeModal.value = null
                    _messages.tryEmit("Block removed")
                }
                .onFailure { _messages.tryEmit("Could not remove block.") }
        }
    }

    fun saveTarget(target: GoalTarget) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = dataSource.saveTarget(target)
            _isSaving.value = false
            result.onSuccess {
                _activeModal.value = null
                _messages.tryEmit(if (target.id.isBlank()) "Target anchored" else "Target updated")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Could not save target.")
            }
        }
    }

    fun adjustTargetProgress(target: GoalTarget, delta: Long) {
        val next = (target.progressCurrent + delta).coerceIn(0L, maxOf(target.progressGoal, 100000L))
        viewModelScope.launch {
            dataSource.updateTargetProgress(target.id, next, target.progressGoal)
                .onFailure { _messages.tryEmit("Could not update progress.") }
        }
    }

    fun toggleTargetCompleted(target: GoalTarget) {
        val nextCurrent = if (target.completed) (target.progressGoal - 1L).coerceAtLeast(0L) else target.progressGoal
        viewModelScope.launch {
            dataSource.updateTargetProgress(target.id, nextCurrent, target.progressGoal)
                .onFailure { _messages.tryEmit("Could not update target.") }
        }
    }

    fun deleteTarget(targetId: String) {
        viewModelScope.launch {
            dataSource.deleteTarget(targetId)
                .onSuccess {
                    _activeModal.value = null
                    _messages.tryEmit("Target removed")
                }
                .onFailure { _messages.tryEmit("Could not remove target.") }
        }
    }

    fun saveReminder(reminder: ReminderItem) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = dataSource.saveReminder(reminder)
            _isSaving.value = false
            result.onSuccess { savedId ->
                ReminderScheduler.scheduleReminder(appContext, reminder.copy(id = savedId))
                _activeModal.value = null
                _messages.tryEmit(if (reminder.id.isBlank()) "Ritual reminder set" else "Reminder updated")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Could not save reminder.")
            }
        }
    }

    fun toggleReminder(reminder: ReminderItem) {
        viewModelScope.launch {
            val next = !reminder.enabled
            dataSource.toggleReminderEnabled(reminder.id, next)
                .onSuccess {
                    ReminderScheduler.scheduleReminder(appContext, reminder.copy(enabled = next))
                }
                .onFailure { _messages.tryEmit("Could not update reminder.") }
        }
    }

    fun deleteReminder(reminderId: String) {
        viewModelScope.launch {
            dataSource.deleteReminder(reminderId)
                .onSuccess {
                    ReminderScheduler.cancelReminder(appContext, reminderId)
                    _activeModal.value = null
                    _messages.tryEmit("Reminder removed")
                }
                .onFailure { _messages.tryEmit("Could not remove reminder.") }
        }
    }

    fun savePreferences(dailyGoalHours: Long, dayStartHour: Long, dayEndHour: Long) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = dataSource.savePrefs(dailyGoalHours, dayStartHour, dayEndHour)
            _isSaving.value = false
            result.onSuccess {
                _activeModal.value = null
                _messages.tryEmit("Preferences saved")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Could not save preferences.")
            }
        }
    }

    private fun computeAnalytics(
        activities: List<ActivityBlock>,
        targets: List<GoalTarget>,
        selectedDateKey: String,
        weekKey: String,
        monthKey: String
    ): AnalyticsSnapshot {
        val byDate = activities.groupBy { it.dateKey }
        val todayList = byDate[selectedDateKey].orEmpty()
        val todayPlanned = todayList.sumOf { it.durationMinutes }
        val todayCompleted = todayList.filter { it.completed }.sumOf { it.durationMinutes }

        val weekDays = DateKeys.weekDaysFor(selectedDateKey)
        val bars = weekDays.map { dk ->
            val items = byDate[dk].orEmpty()
            DayBarPoint(
                dateKey = dk,
                dayShort = DateKeys.dayOfWeekShort(dk).take(1),
                dayNum = DateKeys.dayOfMonthNumber(dk),
                plannedHours = items.sumOf { it.durationMinutes }.toFloat() / 60f,
                completedHours = items.filter { it.completed }.sumOf { it.durationMinutes }.toFloat() / 60f
            )
        }

        val weekActivities = weekDays.flatMap { byDate[it].orEmpty() }
        val totalWeekMins = weekActivities.sumOf { it.durationMinutes }.coerceAtLeast(1L)
        val categoryBreakdown = ActivityCategory.entries
            .map { cat ->
                val mins = weekActivities.filter { it.categoryEnum == cat }.sumOf { it.durationMinutes }
                CategoryShare(cat, mins, mins.toFloat() / totalWeekMins.toFloat())
            }
            .filter { it.minutes > 0L }
            .sortedByDescending { it.minutes }

        val monthDays = DateKeys.daysInMonthKeys(monthKey)
        val monthHeatmap = monthDays.associateWith { dk ->
            val list = byDate[dk].orEmpty()
            if (list.isEmpty()) 0f
            else list.count { it.completed }.toFloat() / list.size.toFloat()
        }

        var streak = 0
        var cursor = DateKeys.todayKey()
        repeat(90) {
            val dayItems = byDate[cursor].orEmpty()
            val hasCompleted = dayItems.any { it.completed }
            if (hasCompleted) {
                streak += 1
                cursor = DateKeys.shiftDays(cursor, -1)
            } else if (cursor == DateKeys.todayKey()) {
                cursor = DateKeys.shiftDays(cursor, -1)
            } else {
                return@repeat
            }
        }

        val peakHour = activities
            .filter { it.completed }
            .groupingBy { it.hour.toInt() }
            .eachCount()
            .maxByOrNull { it.value }?.key ?: 9

        val weeklyTargets = targets.filter { it.horizonEnum == TargetHorizon.WEEKLY && it.periodKey == weekKey }
        val monthlyTargets = targets.filter { it.horizonEnum == TargetHorizon.MONTHLY && it.periodKey == monthKey }

        return AnalyticsSnapshot(
            todayPlannedMinutes = todayPlanned,
            todayCompletedMinutes = todayCompleted,
            todayCompletedCount = todayList.count { it.completed },
            todayTotalCount = todayList.size,
            weeklyBars = bars,
            weeklyTotalCompletedHours = bars.sumOf { it.completedHours.toDouble() }.toFloat(),
            weeklyTotalPlannedHours = bars.sumOf { it.plannedHours.toDouble() }.toFloat(),
            categoryBreakdown = categoryBreakdown,
            monthHeatmap = monthHeatmap,
            activeStreakDays = streak,
            peakHourLabel = DateKeys.formatHourLabel(peakHour),
            weeklyTargetRate = if (weeklyTargets.isEmpty()) 0f else weeklyTargets.map { it.fraction }.average().toFloat(),
            weeklyTargetsDone = weeklyTargets.count { it.completed },
            weeklyTargetsTotal = weeklyTargets.size,
            monthlyTargetRate = if (monthlyTargets.isEmpty()) 0f else monthlyTargets.map { it.fraction }.average().toFloat(),
            monthlyTargetsDone = monthlyTargets.count { it.completed },
            monthlyTargetsTotal = monthlyTargets.size
        )
    }

    private companion object {
        const val TAG = "CadenceVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
