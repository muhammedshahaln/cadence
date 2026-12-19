package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ActivityCategory(val label: String) {
    FOCUS("Focus"),
    STRATEGY("Strategy"),
    WELLNESS("Wellness"),
    RITUAL("Ritual"),
    PERSONAL("Personal");

    companion object {
        fun fromRaw(raw: String): ActivityCategory =
            entries.firstOrNull { it.name == raw } ?: FOCUS
    }
}

enum class TargetHorizon(val label: String) {
    WEEKLY("Weekly"),
    MONTHLY("Monthly");

    companion object {
        fun fromRaw(raw: String): TargetHorizon =
            entries.firstOrNull { it.name == raw } ?: WEEKLY
    }
}

enum class WeekdayCode(val shortLabel: String, val calendarDay: Int) {
    MON("M", Calendar.MONDAY),
    TUE("T", Calendar.TUESDAY),
    WED("W", Calendar.WEDNESDAY),
    THU("T", Calendar.THURSDAY),
    FRI("F", Calendar.FRIDAY),
    SAT("S", Calendar.SATURDAY),
    SUN("S", Calendar.SUNDAY);

    companion object {
        val ALL_NAMES: List<String> = entries.map { it.name }
        val WEEKDAYS_NAMES: List<String> = listOf("MON", "TUE", "WED", "THU", "FRI")
    }
}

@Keep
@IgnoreExtraProperties
data class UserPrefs(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dailyGoalHours: Long = 8L,
    val dayStartHour: Long = 6L,
    val dayEndHour: Long = 22L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityBlock(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val dateKey: String = "",
    val hour: Long = 9L,
    val minute: Long = 0L,
    val durationMinutes: Long = 60L,
    val category: String = ActivityCategory.FOCUS.name,
    val completed: Boolean = false,
    val reminderEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ActivityCategory get() = ActivityCategory.fromRaw(category)
    val endTotalMinutes: Int get() = (hour.toInt() * 60 + minute.toInt() + durationMinutes.toInt()).coerceAtMost(24 * 60)
}

@Keep
@IgnoreExtraProperties
data class GoalTarget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val horizon: String = TargetHorizon.WEEKLY.name,
    val periodKey: String = "",
    val category: String = ActivityCategory.STRATEGY.name,
    val progressCurrent: Long = 0L,
    val progressGoal: Long = 10L,
    val unit: String = "hrs",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val horizonEnum: TargetHorizon get() = TargetHorizon.fromRaw(horizon)
    val categoryEnum: ActivityCategory get() = ActivityCategory.fromRaw(category)
    val fraction: Float
        get() = if (progressGoal <= 0L) 0f
        else (progressCurrent.toFloat() / progressGoal.toFloat()).coerceIn(0f, 1f)
}

@Keep
@IgnoreExtraProperties
data class ReminderItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val note: String = "",
    val hour: Long = 8L,
    val minute: Long = 0L,
    val enabled: Boolean = true,
    val repeatDays: List<String> = WeekdayCode.ALL_NAMES,
    val linkedDateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object DateKeys {
    private val keyFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }
    private val dayNameShortFormat = ThreadLocal.withInitial {
        SimpleDateFormat("EEE", Locale.US)
    }
    private val monthLongFormat = ThreadLocal.withInitial {
        SimpleDateFormat("MMMM yyyy", Locale.US)
    }
    private val monthDayFormat = ThreadLocal.withInitial {
        SimpleDateFormat("EEEE, MMMM d", Locale.US)
    }
    private val shortRangeFormat = ThreadLocal.withInitial {
        SimpleDateFormat("MMM d", Locale.US)
    }
    private val monthKeyFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM", Locale.US)
    }

    fun todayKey(): String = keyFormat.get()!!.format(Date())

    fun parseCalendar(dateKey: String): Calendar {
        val cal = Calendar.getInstance()
        val parsed = runCatching { keyFormat.get()!!.parse(dateKey) }.getOrNull()
        if (parsed != null) {
            cal.time = parsed
        }
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }

    fun formatKey(cal: Calendar): String = keyFormat.get()!!.format(cal.time)

    fun shiftDays(dateKey: String, deltaDays: Int): String {
        val cal = parseCalendar(dateKey)
        cal.add(Calendar.DAY_OF_YEAR, deltaDays)
        return formatKey(cal)
    }

    fun shiftWeeks(weekKey: String, deltaWeeks: Int): String {
        val start = weekStartCalendar(weekKey)
        start.add(Calendar.WEEK_OF_YEAR, deltaWeeks)
        return weekKeyFor(formatKey(start))
    }

    fun shiftMonths(monthKey: String, deltaMonths: Int): String {
        val cal = Calendar.getInstance()
        val parsed = runCatching { monthKeyFormat.get()!!.parse(monthKey) }.getOrNull()
        if (parsed != null) cal.time = parsed
        cal.set(Calendar.DAY_OF_MONTH, 15)
        cal.add(Calendar.MONTH, deltaMonths)
        return monthKeyFormat.get()!!.format(cal.time)
    }

    fun weekDaysFor(anchorDateKey: String): List<String> {
        val cal = parseCalendar(anchorDateKey)
        cal.firstDayOfWeek = Calendar.MONDAY
        val diffFromMonday = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> -6
            else -> Calendar.MONDAY - cal.get(Calendar.DAY_OF_WEEK)
        }
        cal.add(Calendar.DAY_OF_YEAR, diffFromMonday)
        return (0..6).map { offset ->
            val day = cal.clone() as Calendar
            day.add(Calendar.DAY_OF_YEAR, offset)
            formatKey(day)
        }
    }

    fun weekKeyFor(dateKey: String): String {
        val cal = parseCalendar(dateKey)
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.minimalDaysInFirstWeek = 4
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        val month = cal.get(Calendar.MONTH)
        var year = cal.get(Calendar.YEAR)
        if (month == Calendar.JANUARY && week >= 52) year -= 1
        if (month == Calendar.DECEMBER && week == 1) year += 1
        return String.format(Locale.US, "%04d-W%02d", year, week)
    }

    fun weekStartCalendar(weekKey: String): Calendar {
        val parts = weekKey.split("-W")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val week = parts.getOrNull(1)?.toIntOrNull() ?: 1
        val cal = Calendar.getInstance()
        cal.clear()
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.minimalDaysInFirstWeek = 4
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.WEEK_OF_YEAR, week)
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        cal.set(Calendar.HOUR_OF_DAY, 12)
        return cal
    }

    fun weekLabel(weekKey: String): String {
        val start = weekStartCalendar(weekKey)
        val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 6) }
        val weekNum = weekKey.substringAfter("-W")
        return "Week $weekNum · ${shortRangeFormat.get()!!.format(start.time)} – ${shortRangeFormat.get()!!.format(end.time)}"
    }

    fun monthKeyFor(dateKey: String): String {
        val cal = parseCalendar(dateKey)
        return monthKeyFormat.get()!!.format(cal.time)
    }

    fun monthLabel(monthKey: String): String {
        val parsed = runCatching { monthKeyFormat.get()!!.parse(monthKey) }.getOrNull() ?: Date()
        return monthLongFormat.get()!!.format(parsed)
    }

    fun daysInMonthKeys(monthKey: String): List<String> {
        val cal = Calendar.getInstance()
        val parsed = runCatching { monthKeyFormat.get()!!.parse(monthKey) }.getOrNull()
        if (parsed != null) cal.time = parsed
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 12)
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return (1..maxDay).map { day ->
            val d = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
            formatKey(d)
        }
    }

    fun dayLeadingBlanks(monthKey: String): Int {
        val cal = Calendar.getInstance()
        val parsed = runCatching { monthKeyFormat.get()!!.parse(monthKey) }.getOrNull()
        if (parsed != null) cal.time = parsed
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
    }

    fun headerDateLabel(dateKey: String): String =
        monthDayFormat.get()!!.format(parseCalendar(dateKey).time)

    fun dayOfWeekShort(dateKey: String): String =
        dayNameShortFormat.get()!!.format(parseCalendar(dateKey).time).uppercase(Locale.US).take(3)

    fun dayOfMonthNumber(dateKey: String): Int =
        parseCalendar(dateKey).get(Calendar.DAY_OF_MONTH)

    fun formatTime(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun formatTime12h(hour: Int, minute: Int): String {
        val h = hour.coerceIn(0, 23)
        val suffix = if (h < 12) "AM" else "PM"
        val displayH = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return if (minute == 0) "$displayH $suffix" else String.format(Locale.US, "%d:%02d %s", displayH, minute, suffix)
    }

    fun formatHourLabel(hour: Int): String = String.format(Locale.US, "%02d:00", hour.coerceIn(0, 23))

    fun formatDuration(minutes: Long): String {
        val hrs = minutes / 60
        val mins = minutes % 60
        return when {
            hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
            hrs > 0 -> "${hrs}h"
            else -> "${mins}m"
        }
    }

    fun currentHour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    fun currentMinute(): Int = Calendar.getInstance().get(Calendar.MINUTE)
}
