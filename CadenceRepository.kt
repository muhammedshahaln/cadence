package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CadenceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireOwner(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before saving.")
        check(uid == expectedUserId) { "Account changed; refusing cross-user operation." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun activitiesCol(uid: String) = userDoc(uid).collection("activities")
    private fun targetsCol(uid: String) = userDoc(uid).collection("targets")
    private fun remindersCol(uid: String) = userDoc(uid).collection("reminders")

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- User Preferences ---

    fun observePrefs(userId: String): Flow<UserPrefs> =
        userDoc(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(UserPrefs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserPrefs(userId = userId, dailyGoalHours = 8L, dayStartHour = 6L, dayEndHour = 22L)
            }
            .logFirestoreErrors(userId, OperationType.GET, "users/$userId")

    suspend fun savePrefs(
        userId: String,
        dailyGoalHours: Long,
        dayStartHour: Long,
        dayEndHour: Long
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireOwner(userId)
            val safeGoal = dailyGoalHours.coerceIn(1L, 24L)
            val safeStart = dayStartHour.coerceIn(0L, 12L)
            val safeEnd = dayEndHour.coerceIn(maxOf(13L, safeStart + 1L), 23L)
            val docRef = userDoc(uid)
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "dailyGoalHours" to safeGoal,
                        "dayStartHour" to safeStart,
                        "dayEndHour" to safeEnd,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dailyGoalHours" to safeGoal,
                        "dayStartHour" to safeStart,
                        "dayEndHour" to safeEnd,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Hourly Activity Blocks ---

    fun observeActivities(userId: String): Flow<List<ActivityBlock>> =
        activitiesCol(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ActivityBlock::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy({ it.dateKey }, { it.hour }, { it.minute }, { it.title }))
            }
            .logFirestoreErrors(userId, OperationType.LIST, "users/$userId/activities")

    suspend fun saveActivity(userId: String, activity: ActivityBlock): Result<String> {
        val basePath = "users/$userId/activities"
        return try {
            val uid = requireOwner(userId)
            val cleanTitle = activity.title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Activity title is required." }
            val cleanNotes = activity.notes.trim().take(400)
            val cleanDateKey = activity.dateKey.ifBlank { DateKeys.todayKey() }
            val safeHour = activity.hour.coerceIn(0L, 23L)
            val safeMinute = activity.minute.coerceIn(0L, 59L)
            val safeDuration = activity.durationMinutes.coerceIn(15L, 480L)
            val safeCategory = ActivityCategory.fromRaw(activity.category).name

            if (activity.id.isBlank()) {
                val docRef = activitiesCol(uid).document()
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "notes" to cleanNotes,
                    "dateKey" to cleanDateKey,
                    "hour" to safeHour,
                    "minute" to safeMinute,
                    "durationMinutes" to safeDuration,
                    "category" to safeCategory,
                    "completed" to activity.completed,
                    "reminderEnabled" to activity.reminderEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = activitiesCol(uid).document(activity.id)
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "notes" to cleanNotes,
                        "dateKey" to cleanDateKey,
                        "hour" to safeHour,
                        "minute" to safeMinute,
                        "durationMinutes" to safeDuration,
                        "category" to safeCategory,
                        "completed" to activity.completed,
                        "reminderEnabled" to activity.reminderEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(activity.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$basePath/${activity.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleActivityCompleted(userId: String, activityId: String, completed: Boolean): Result<Unit> {
        val path = "users/$userId/activities/$activityId"
        return try {
            val uid = requireOwner(userId)
            require(activityId.isNotBlank()) { "Activity ID missing." }
            activitiesCol(uid).document(activityId).update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleActivityReminder(userId: String, activityId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$userId/activities/$activityId"
        return try {
            val uid = requireOwner(userId)
            require(activityId.isNotBlank()) { "Activity ID missing." }
            activitiesCol(uid).document(activityId).update(
                mapOf(
                    "reminderEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteActivity(userId: String, activityId: String): Result<Unit> {
        val path = "users/$userId/activities/$activityId"
        return try {
            val uid = requireOwner(userId)
            require(activityId.isNotBlank()) { "Activity ID missing." }
            activitiesCol(uid).document(activityId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Weekly & Monthly Targets ---

    fun observeTargets(userId: String): Flow<List<GoalTarget>> =
        targetsCol(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(GoalTarget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy({ it.completed }, { it.horizon }, { it.title }))
            }
            .logFirestoreErrors(userId, OperationType.LIST, "users/$userId/targets")

    suspend fun saveTarget(userId: String, target: GoalTarget): Result<String> {
        val basePath = "users/$userId/targets"
        return try {
            val uid = requireOwner(userId)
            val cleanTitle = target.title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Target title is required." }
            val cleanDesc = target.description.trim().take(400)
            val safeHorizon = TargetHorizon.fromRaw(target.horizon).name
            val safeCategory = ActivityCategory.fromRaw(target.category).name
            val safeGoal = target.progressGoal.coerceIn(1L, 100000L)
            val safeCurrent = target.progressCurrent.coerceIn(0L, 100000L)
            val safeUnit = target.unit.trim().ifBlank { "hrs" }.take(24)
            val safePeriod = target.periodKey.trim().take(16).ifBlank {
                if (safeHorizon == TargetHorizon.WEEKLY.name) DateKeys.weekKeyFor(DateKeys.todayKey())
                else DateKeys.monthKeyFor(DateKeys.todayKey())
            }
            val safeCompleted = target.completed || safeCurrent >= safeGoal

            if (target.id.isBlank()) {
                val docRef = targetsCol(uid).document()
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "horizon" to safeHorizon,
                    "periodKey" to safePeriod,
                    "category" to safeCategory,
                    "progressCurrent" to safeCurrent,
                    "progressGoal" to safeGoal,
                    "unit" to safeUnit,
                    "completed" to safeCompleted,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = targetsCol(uid).document(target.id)
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "description" to cleanDesc,
                        "horizon" to safeHorizon,
                        "periodKey" to safePeriod,
                        "category" to safeCategory,
                        "progressCurrent" to safeCurrent,
                        "progressGoal" to safeGoal,
                        "unit" to safeUnit,
                        "completed" to safeCompleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(target.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$basePath/${target.id}")
            Result.failure(e)
        }
    }

    suspend fun updateTargetProgress(
        userId: String,
        targetId: String,
        newCurrent: Long,
        goal: Long
    ): Result<Unit> {
        val path = "users/$userId/targets/$targetId"
        return try {
            val uid = requireOwner(userId)
            require(targetId.isNotBlank()) { "Target ID missing." }
            val clamped = newCurrent.coerceIn(0L, 100000L)
            targetsCol(uid).document(targetId).update(
                mapOf(
                    "progressCurrent" to clamped,
                    "completed" to (clamped >= goal),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTarget(userId: String, targetId: String): Result<Unit> {
        val path = "users/$userId/targets/$targetId"
        return try {
            val uid = requireOwner(userId)
            require(targetId.isNotBlank()) { "Target ID missing." }
            targetsCol(uid).document(targetId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Reminders ---

    fun observeReminders(userId: String): Flow<List<ReminderItem>> =
        remindersCol(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ReminderItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy({ !it.enabled }, { it.hour }, { it.minute }, { it.title }))
            }
            .logFirestoreErrors(userId, OperationType.LIST, "users/$userId/reminders")

    suspend fun saveReminder(userId: String, reminder: ReminderItem): Result<String> {
        val basePath = "users/$userId/reminders"
        return try {
            val uid = requireOwner(userId)
            val cleanTitle = reminder.title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Reminder title is required." }
            val cleanNote = reminder.note.trim().take(250)
            val safeHour = reminder.hour.coerceIn(0L, 23L)
            val safeMinute = reminder.minute.coerceIn(0L, 59L)
            val safeDays = reminder.repeatDays
                .filter { code -> WeekdayCode.entries.any { it.name == code } }
                .distinct()
                .take(7)
            val safeLinkedDate = reminder.linkedDateKey.trim().take(10)

            if (reminder.id.isBlank()) {
                val docRef = remindersCol(uid).document()
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "note" to cleanNote,
                    "hour" to safeHour,
                    "minute" to safeMinute,
                    "enabled" to reminder.enabled,
                    "repeatDays" to safeDays,
                    "linkedDateKey" to safeLinkedDate,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = remindersCol(uid).document(reminder.id)
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "note" to cleanNote,
                        "hour" to safeHour,
                        "minute" to safeMinute,
                        "enabled" to reminder.enabled,
                        "repeatDays" to safeDays,
                        "linkedDateKey" to safeLinkedDate,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(reminder.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$basePath/${reminder.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleReminderEnabled(userId: String, reminderId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$userId/reminders/$reminderId"
        return try {
            val uid = requireOwner(userId)
            require(reminderId.isNotBlank()) { "Reminder ID missing." }
            remindersCol(uid).document(reminderId).update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReminder(userId: String, reminderId: String): Result<Unit> {
        val path = "users/$userId/reminders/$reminderId"
        return try {
            val uid = requireOwner(userId)
            require(reminderId.isNotBlank()) { "Reminder ID missing." }
            remindersCol(uid).document(reminderId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
