package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class LocalCadenceDataSource(context: Context) : CadenceDataSource {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val _prefsFlow = MutableStateFlow(readPrefs())
    private val _activitiesFlow = MutableStateFlow(readActivities())
    private val _targetsFlow = MutableStateFlow(readTargets())
    private val _remindersFlow = MutableStateFlow(readReminders())

    override fun observePrefs(): Flow<UserPrefs> = _prefsFlow.asStateFlow()

    override suspend fun savePrefs(
        dailyGoalHours: Long,
        dayStartHour: Long,
        dayEndHour: Long
    ): Result<Unit> = runCatching {
        synchronized(lock) {
            val safeGoal = dailyGoalHours.coerceIn(1L, 24L)
            val safeStart = dayStartHour.coerceIn(0L, 12L)
            val safeEnd = dayEndHour.coerceIn(maxOf(13L, safeStart + 1L), 23L)
            val updated = UserPrefs(
                userId = LOCAL_USER_ID,
                dailyGoalHours = safeGoal,
                dayStartHour = safeStart,
                dayEndHour = safeEnd
            )
            val json = JSONObject().apply {
                put("dailyGoalHours", updated.dailyGoalHours)
                put("dayStartHour", updated.dayStartHour)
                put("dayEndHour", updated.dayEndHour)
            }
            prefs.edit().putString(KEY_PREFS, json.toString()).apply()
            _prefsFlow.value = updated
        }
    }

    override fun observeActivities(): Flow<List<ActivityBlock>> = _activitiesFlow.asStateFlow()

    override suspend fun saveActivity(activity: ActivityBlock): Result<String> = runCatching {
        synchronized(lock) {
            val cleanTitle = activity.title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Activity title is required." }
            val id = activity.id.ifBlank { UUID.randomUUID().toString() }
            val sanitized = activity.copy(
                id = id,
                userId = LOCAL_USER_ID,
                title = cleanTitle,
                notes = activity.notes.trim().take(400),
                dateKey = activity.dateKey.ifBlank { DateKeys.todayKey() },
                hour = activity.hour.coerceIn(0L, 23L),
                minute = activity.minute.coerceIn(0L, 59L),
                durationMinutes = activity.durationMinutes.coerceIn(15L, 480L),
                category = ActivityCategory.fromRaw(activity.category).name
            )
            val next = (_activitiesFlow.value.filterNot { it.id == id } + sanitized)
                .sortedWith(compareBy({ it.dateKey }, { it.hour }, { it.minute }, { it.title }))
            writeActivities(next)
            _activitiesFlow.value = next
            id
        }
    }

    override suspend fun toggleActivityCompleted(activityId: String, completed: Boolean): Result<Unit> =
        runCatching {
            synchronized(lock) {
                val next = _activitiesFlow.value.map {
                    if (it.id == activityId) it.copy(completed = completed) else it
                }
                writeActivities(next)
                _activitiesFlow.value = next
            }
        }

    override suspend fun toggleActivityReminder(activityId: String, enabled: Boolean): Result<Unit> =
        runCatching {
            synchronized(lock) {
                val next = _activitiesFlow.value.map {
                    if (it.id == activityId) it.copy(reminderEnabled = enabled) else it
                }
                writeActivities(next)
                _activitiesFlow.value = next
            }
        }

    override suspend fun deleteActivity(activityId: String): Result<Unit> = runCatching {
        synchronized(lock) {
            val next = _activitiesFlow.value.filterNot { it.id == activityId }
            writeActivities(next)
            _activitiesFlow.value = next
        }
    }

    override fun observeTargets(): Flow<List<GoalTarget>> = _targetsFlow.asStateFlow()

    override suspend fun saveTarget(target: GoalTarget): Result<String> = runCatching {
        synchronized(lock) {
            val cleanTitle = target.title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Target title is required." }
            val id = target.id.ifBlank { UUID.randomUUID().toString() }
            val safeHorizon = TargetHorizon.fromRaw(target.horizon).name
            val safeGoal = target.progressGoal.coerceIn(1L, 100000L)
            val safeCurrent = target.progressCurrent.coerceIn(0L, 100000L)
            val safePeriod = target.periodKey.trim().take(16).ifBlank {
                if (safeHorizon == TargetHorizon.WEEKLY.name) DateKeys.weekKeyFor(DateKeys.todayKey())
                else DateKeys.monthKeyFor(DateKeys.todayKey())
            }
            val sanitized = target.copy(
                id = id,
                userId = LOCAL_USER_ID,
                title = cleanTitle,
                description = target.description.trim().take(400),
                horizon = safeHorizon,
                periodKey = safePeriod,
                category = ActivityCategory.fromRaw(target.category).name,
                progressCurrent = safeCurrent,
                progressGoal = safeGoal,
                unit = target.unit.trim().ifBlank { "hrs" }.take(24),
                completed = target.completed || safeCurrent >= safeGoal
            )
            val next = (_targetsFlow.value.filterNot { it.id == id } + sanitized)
                .sortedWith(compareBy({ it.completed }, { it.horizon }, { it.title }))
            writeTargets(next)
            _targetsFlow.value = next
            id
        }
    }

    override suspend fun updateTargetProgress(
        targetId: String,
        newCurrent: Long,
        goal: Long
    ): Result<Unit> = runCatching {
        synchronized(lock) {
            val clamped = newCurrent.coerceIn(0L, 100000L)
            val next = _targetsFlow.value.map {
                if (it.id == targetId) it.copy(progressCurrent = clamped, completed = clamped >= goal) else it
            }
            writeTargets(next)
            _targetsFlow.value = next
        }
    }

    override suspend fun deleteTarget(targetId: String): Result<Unit> = runCatching {
        synchronized(lock) {
            val next = _targetsFlow.value.filterNot { it.id == targetId }
            writeTargets(next)
            _targetsFlow.value = next
        }
    }

    override fun observeReminders(): Flow<List<ReminderItem>> = _remindersFlow.asStateFlow()

    override suspend fun saveReminder(reminder: ReminderItem): Result<String> = runCatching {
        synchronized(lock) {
            val cleanTitle = reminder.title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Reminder title is required." }
            val id = reminder.id.ifBlank { UUID.randomUUID().toString() }
            val sanitized = reminder.copy(
                id = id,
                userId = LOCAL_USER_ID,
                title = cleanTitle,
                note = reminder.note.trim().take(250),
                hour = reminder.hour.coerceIn(0L, 23L),
                minute = reminder.minute.coerceIn(0L, 59L),
                repeatDays = reminder.repeatDays
                    .filter { code -> WeekdayCode.entries.any { it.name == code } }
                    .distinct()
                    .take(7),
                linkedDateKey = reminder.linkedDateKey.trim().take(10)
            )
            val next = (_remindersFlow.value.filterNot { it.id == id } + sanitized)
                .sortedWith(compareBy({ !it.enabled }, { it.hour }, { it.minute }, { it.title }))
            writeReminders(next)
            _remindersFlow.value = next
            id
        }
    }

    override suspend fun toggleReminderEnabled(reminderId: String, enabled: Boolean): Result<Unit> =
        runCatching {
            synchronized(lock) {
                val next = _remindersFlow.value.map {
                    if (it.id == reminderId) it.copy(enabled = enabled) else it
                }
                writeReminders(next)
                _remindersFlow.value = next
            }
        }

    override suspend fun deleteReminder(reminderId: String): Result<Unit> = runCatching {
        synchronized(lock) {
            val next = _remindersFlow.value.filterNot { it.id == reminderId }
            writeReminders(next)
            _remindersFlow.value = next
        }
    }

    private fun readPrefs(): UserPrefs {
        val raw = prefs.getString(KEY_PREFS, null) ?: return UserPrefs(userId = LOCAL_USER_ID)
        return runCatching {
            val obj = JSONObject(raw)
            UserPrefs(
                userId = LOCAL_USER_ID,
                dailyGoalHours = obj.optLong("dailyGoalHours", 8L).coerceIn(1L, 24L),
                dayStartHour = obj.optLong("dayStartHour", 6L).coerceIn(0L, 12L),
                dayEndHour = obj.optLong("dayEndHour", 22L).coerceIn(13L, 23L)
            )
        }.getOrDefault(UserPrefs(userId = LOCAL_USER_ID))
    }

    private fun readActivities(): List<ActivityBlock> {
        val raw = prefs.getString(KEY_ACTIVITIES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                ActivityBlock(
                    id = obj.optString("id"),
                    userId = LOCAL_USER_ID,
                    title = obj.optString("title"),
                    notes = obj.optString("notes"),
                    dateKey = obj.optString("dateKey"),
                    hour = obj.optLong("hour", 9L),
                    minute = obj.optLong("minute", 0L),
                    durationMinutes = obj.optLong("durationMinutes", 60L),
                    category = obj.optString("category", ActivityCategory.FOCUS.name),
                    completed = obj.optBoolean("completed", false),
                    reminderEnabled = obj.optBoolean("reminderEnabled", false)
                )
            }.sortedWith(compareBy({ it.dateKey }, { it.hour }, { it.minute }, { it.title }))
        }.getOrDefault(emptyList())
    }

    private fun writeActivities(list: List<ActivityBlock>) {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(JSONObject().apply {
                put("id", a.id)
                put("title", a.title)
                put("notes", a.notes)
                put("dateKey", a.dateKey)
                put("hour", a.hour)
                put("minute", a.minute)
                put("durationMinutes", a.durationMinutes)
                put("category", a.category)
                put("completed", a.completed)
                put("reminderEnabled", a.reminderEnabled)
            })
        }
        prefs.edit().putString(KEY_ACTIVITIES, arr.toString()).apply()
    }

    private fun readTargets(): List<GoalTarget> {
        val raw = prefs.getString(KEY_TARGETS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                GoalTarget(
                    id = obj.optString("id"),
                    userId = LOCAL_USER_ID,
                    title = obj.optString("title"),
                    description = obj.optString("description"),
                    horizon = obj.optString("horizon", TargetHorizon.WEEKLY.name),
                    periodKey = obj.optString("periodKey"),
                    category = obj.optString("category", ActivityCategory.STRATEGY.name),
                    progressCurrent = obj.optLong("progressCurrent", 0L),
                    progressGoal = obj.optLong("progressGoal", 10L),
                    unit = obj.optString("unit", "hrs"),
                    completed = obj.optBoolean("completed", false)
                )
            }.sortedWith(compareBy({ it.completed }, { it.horizon }, { it.title }))
        }.getOrDefault(emptyList())
    }

    private fun writeTargets(list: List<GoalTarget>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("description", t.description)
                put("horizon", t.horizon)
                put("periodKey", t.periodKey)
                put("category", t.category)
                put("progressCurrent", t.progressCurrent)
                put("progressGoal", t.progressGoal)
                put("unit", t.unit)
                put("completed", t.completed)
            })
        }
        prefs.edit().putString(KEY_TARGETS, arr.toString()).apply()
    }

    private fun readReminders(): List<ReminderItem> {
        val raw = prefs.getString(KEY_REMINDERS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val daysArr = obj.optJSONArray("repeatDays") ?: JSONArray()
                val days = (0 until daysArr.length()).map { j -> daysArr.getString(j) }
                ReminderItem(
                    id = obj.optString("id"),
                    userId = LOCAL_USER_ID,
                    title = obj.optString("title"),
                    note = obj.optString("note"),
                    hour = obj.optLong("hour", 8L),
                    minute = obj.optLong("minute", 0L),
                    enabled = obj.optBoolean("enabled", true),
                    repeatDays = days,
                    linkedDateKey = obj.optString("linkedDateKey")
                )
            }.sortedWith(compareBy({ !it.enabled }, { it.hour }, { it.minute }, { it.title }))
        }.getOrDefault(emptyList())
    }

    private fun writeReminders(list: List<ReminderItem>) {
        val arr = JSONArray()
        list.forEach { r ->
            val daysArr = JSONArray().apply { r.repeatDays.forEach { put(it) } }
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("title", r.title)
                put("note", r.note)
                put("hour", r.hour)
                put("minute", r.minute)
                put("enabled", r.enabled)
                put("repeatDays", daysArr)
                put("linkedDateKey", r.linkedDateKey)
            })
        }
        prefs.edit().putString(KEY_REMINDERS, arr.toString()).apply()
    }

    companion object {
        const val LOCAL_USER_ID = "local_guest"
        private const val PREFS_NAME = "cadence_local_store"
        private const val KEY_PREFS = "prefs_json"
        private const val KEY_ACTIVITIES = "activities_json"
        private const val KEY_TARGETS = "targets_json"
        private const val KEY_REMINDERS = "reminders_json"
    }
}
