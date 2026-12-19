package com.example.data

import kotlinx.coroutines.flow.Flow

interface CadenceDataSource {
    fun observePrefs(): Flow<UserPrefs>
    suspend fun savePrefs(dailyGoalHours: Long, dayStartHour: Long, dayEndHour: Long): Result<Unit>

    fun observeActivities(): Flow<List<ActivityBlock>>
    suspend fun saveActivity(activity: ActivityBlock): Result<String>
    suspend fun toggleActivityCompleted(activityId: String, completed: Boolean): Result<Unit>
    suspend fun toggleActivityReminder(activityId: String, enabled: Boolean): Result<Unit>
    suspend fun deleteActivity(activityId: String): Result<Unit>

    fun observeTargets(): Flow<List<GoalTarget>>
    suspend fun saveTarget(target: GoalTarget): Result<String>
    suspend fun updateTargetProgress(targetId: String, newCurrent: Long, goal: Long): Result<Unit>
    suspend fun deleteTarget(targetId: String): Result<Unit>

    fun observeReminders(): Flow<List<ReminderItem>>
    suspend fun saveReminder(reminder: ReminderItem): Result<String>
    suspend fun toggleReminderEnabled(reminderId: String, enabled: Boolean): Result<Unit>
    suspend fun deleteReminder(reminderId: String): Result<Unit>
}

class FirestoreCadenceDataSource(
    private val repository: CadenceRepository,
    private val userId: String
) : CadenceDataSource {
    override fun observePrefs(): Flow<UserPrefs> = repository.observePrefs(userId)

    override suspend fun savePrefs(
        dailyGoalHours: Long,
        dayStartHour: Long,
        dayEndHour: Long
    ): Result<Unit> = repository.savePrefs(userId, dailyGoalHours, dayStartHour, dayEndHour)

    override fun observeActivities(): Flow<List<ActivityBlock>> = repository.observeActivities(userId)

    override suspend fun saveActivity(activity: ActivityBlock): Result<String> =
        repository.saveActivity(userId, activity)

    override suspend fun toggleActivityCompleted(activityId: String, completed: Boolean): Result<Unit> =
        repository.toggleActivityCompleted(userId, activityId, completed)

    override suspend fun toggleActivityReminder(activityId: String, enabled: Boolean): Result<Unit> =
        repository.toggleActivityReminder(userId, activityId, enabled)

    override suspend fun deleteActivity(activityId: String): Result<Unit> =
        repository.deleteActivity(userId, activityId)

    override fun observeTargets(): Flow<List<GoalTarget>> = repository.observeTargets(userId)

    override suspend fun saveTarget(target: GoalTarget): Result<String> =
        repository.saveTarget(userId, target)

    override suspend fun updateTargetProgress(
        targetId: String,
        newCurrent: Long,
        goal: Long
    ): Result<Unit> = repository.updateTargetProgress(userId, targetId, newCurrent, goal)

    override suspend fun deleteTarget(targetId: String): Result<Unit> =
        repository.deleteTarget(userId, targetId)

    override fun observeReminders(): Flow<List<ReminderItem>> = repository.observeReminders(userId)

    override suspend fun saveReminder(reminder: ReminderItem): Result<String> =
        repository.saveReminder(userId, reminder)

    override suspend fun toggleReminderEnabled(reminderId: String, enabled: Boolean): Result<Unit> =
        repository.toggleReminderEnabled(userId, reminderId, enabled)

    override suspend fun deleteReminder(reminderId: String): Result<Unit> =
        repository.deleteReminder(userId, reminderId)
}
