package com.moodnag.app.voice

import com.moodnag.app.model.RepeatRule
import com.moodnag.app.model.TaskPriority
import com.moodnag.app.model.TaskType
import java.util.Calendar
import java.util.Locale

data class ParsedVoiceTask(
    val title: String,
    val dueAtMillis: Long?,
    val hasExplicitTime: Boolean,
    val repeatRule: RepeatRule = RepeatRule.NONE,
    val taskType: TaskType = TaskType.TIMED,
    val priority: TaskPriority = TaskPriority.MEDIUM
)

object VoiceTaskParser {

    private val leadingCommandRegex = Regex(
        pattern = """^(?:please\s+)?(?:remind me to|add a? task(?: to)?|create a? task(?: to)?|new task(?: to)?|i need to|don't forget to|schedule)\s+""",
        option = RegexOption.IGNORE_CASE
    )
    private val relativeNumberRegex = Regex(
        pattern = """\bin\s+(\d+)\s*(minutes?|mins?|m|hours?|hrs?|h)\b""",
        option = RegexOption.IGNORE_CASE
    )
    private val halfHourRegex = Regex(
        pattern = """\bin\s+(?:a\s+)?half(?:\s+an)?\s+hour\b""",
        option = RegexOption.IGNORE_CASE
    )
    private val oneUnitWordRegex = Regex(
        pattern = """\bin\s+an?\s+(hour|hr|minute|min)\b""",
        option = RegexOption.IGNORE_CASE
    )
    private val noonMidnightRegex = Regex(
        pattern = """\b(?:at\s+)?(noon|midnight)\b""",
        option = RegexOption.IGNORE_CASE
    )
    private val atTimeRegex = Regex(
        pattern = """\b(?:(?:at|by)\s+)?(\d{1,2})(?::(\d{2}))?\s*(a\.?m\.?|p\.?m\.?)\b|\b(?:at|by)\s+(\d{1,2})(?::(\d{2}))?\b""",
        option = RegexOption.IGNORE_CASE
    )
    private val tomorrowRegex = Regex("""\btomorrow\b""", RegexOption.IGNORE_CASE)
    private val todayRegex = Regex("""\btoday\b""", RegexOption.IGNORE_CASE)
    private val tonightRegex = Regex("""\btonight\b""", RegexOption.IGNORE_CASE)
    private val eveningRegex = Regex("""\bthis evening\b|\bevening\b""", RegexOption.IGNORE_CASE)
    private val afternoonRegex = Regex("""\bthis afternoon\b|\bafternoon\b""", RegexOption.IGNORE_CASE)
    private val morningRegex = Regex("""\bthis morning\b|\bmorning\b""", RegexOption.IGNORE_CASE)

    private val dailyRepeatRegex = Regex("""\b(every\s+day|everyday|daily)\b""", RegexOption.IGNORE_CASE)
    private val highPriorityRegex = Regex("""\b(high\s+priority|urgent|important)\b""", RegexOption.IGNORE_CASE)
    private val lowPriorityRegex = Regex("""\b(low\s+priority)\b""", RegexOption.IGNORE_CASE)
    private val danglingPrepRegex = Regex("""\s+\b(at|by|on|for|until)\s*$""", RegexOption.IGNORE_CASE)

    fun parse(spokenText: String, nowMillis: Long = System.currentTimeMillis()): ParsedVoiceTask {
        var working = spokenText.trim()
        var resolvedDue: Long? = null
        var explicit = false
        var repeatRule = RepeatRule.NONE
        var priority = TaskPriority.MEDIUM

        when {
            highPriorityRegex.containsMatchIn(working) -> {
                priority = TaskPriority.HIGH
                working = highPriorityRegex.replace(working, "")
            }
            lowPriorityRegex.containsMatchIn(working) -> {
                priority = TaskPriority.LOW
                working = lowPriorityRegex.replace(working, "")
            }
        }

        if (dailyRepeatRegex.containsMatchIn(working)) {
            repeatRule = RepeatRule.DAILY
            working = dailyRepeatRegex.replace(working, "")
        }

        val relMatch = relativeNumberRegex.find(working)
        val halfMatch = halfHourRegex.find(working)
        val oneUnitMatch = oneUnitWordRegex.find(working)

        if (relMatch != null) {
            val amount = relMatch.groupValues[1].toLongOrNull() ?: 30L
            val unit = relMatch.groupValues[2].lowercase(Locale.US)
            val addMs = if (unit.startsWith("h")) amount * 3_600_000L else amount * 60_000L
            resolvedDue = nowMillis + addMs
            explicit = true
            working = working.removeRange(relMatch.range)
        } else if (halfMatch != null) {
            resolvedDue = nowMillis + 30 * 60_000L
            explicit = true
            working = working.removeRange(halfMatch.range)
        } else if (oneUnitMatch != null) {
            val unit = oneUnitMatch.groupValues[1].lowercase(Locale.US)
            resolvedDue = nowMillis + if (unit.startsWith("h")) 3_600_000L else 60_000L
            explicit = true
            working = working.removeRange(oneUnitMatch.range)
        } else {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val isTomorrow = repeatRule != RepeatRule.DAILY && tomorrowRegex.containsMatchIn(working)
            if (tomorrowRegex.containsMatchIn(working)) {
                if (isTomorrow) cal.add(Calendar.DAY_OF_YEAR, 1)
                working = tomorrowRegex.replace(working, "")
                if (isTomorrow) explicit = true
            }
            if (todayRegex.containsMatchIn(working)) {
                working = todayRegex.replace(working, "")
            }

            val hasTonightOrEvening = tonightRegex.containsMatchIn(working) || eveningRegex.containsMatchIn(working)
            val hasAfternoon = afternoonRegex.containsMatchIn(working)
            val hasMorning = morningRegex.containsMatchIn(working)

            if (hasTonightOrEvening) {
                working = tonightRegex.replace(working, "")
                working = eveningRegex.replace(working, "")
            }
            if (hasAfternoon) {
                working = afternoonRegex.replace(working, "")
            }
            if (hasMorning) {
                working = morningRegex.replace(working, "")
            }

            val noonMidnightMatch = noonMidnightRegex.find(working)
            val timeMatch = atTimeRegex.find(working)

            if (noonMidnightMatch != null) {
                val word = noonMidnightMatch.groupValues[1].lowercase(Locale.US)
                if (word == "noon") {
                    cal.set(Calendar.HOUR_OF_DAY, 12)
                } else {
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    if (!isTomorrow) cal.add(Calendar.DAY_OF_YEAR, 1)
                }
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                if (!isTomorrow && word == "noon" && cal.timeInMillis <= nowMillis) {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
                resolvedDue = cal.timeInMillis
                explicit = true
                working = working.removeRange(noonMidnightMatch.range)
            } else if (timeMatch != null) {
                val rawHour = (timeMatch.groupValues[1].ifEmpty { timeMatch.groupValues[4] }).toIntOrNull()
                val rawMin = (timeMatch.groupValues[2].ifEmpty { timeMatch.groupValues[5] }).toIntOrNull() ?: 0
                val amPm = timeMatch.groupValues[3].replace(".", "").lowercase(Locale.US)
                if (rawHour != null && rawHour in 0..23 && rawMin in 0..59) {
                    val hour24 = when {
                        amPm == "pm" && rawHour in 1..11 -> rawHour + 12
                        amPm == "am" && rawHour == 12 -> 0
                        amPm.isEmpty() && (hasTonightOrEvening || hasAfternoon) && rawHour in 1..11 -> rawHour + 12
                        amPm.isEmpty() && hasMorning && rawHour == 12 -> 0
                        amPm.isEmpty() && !hasMorning && rawHour in 1..7 -> rawHour + 12
                        else -> rawHour
                    }
                    cal.set(Calendar.HOUR_OF_DAY, hour24)
                    cal.set(Calendar.MINUTE, rawMin)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    if (!isTomorrow && cal.timeInMillis <= nowMillis) {
                        cal.add(Calendar.DAY_OF_YEAR, 1)
                    }
                    resolvedDue = cal.timeInMillis
                    explicit = true
                }
                working = working.removeRange(timeMatch.range)
            } else if (hasTonightOrEvening) {
                cal.set(Calendar.HOUR_OF_DAY, 20)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                if (!isTomorrow && cal.timeInMillis <= nowMillis) cal.add(Calendar.DAY_OF_YEAR, 1)
                resolvedDue = cal.timeInMillis
                explicit = true
            } else if (hasAfternoon) {
                cal.set(Calendar.HOUR_OF_DAY, 14)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                if (!isTomorrow && cal.timeInMillis <= nowMillis) cal.add(Calendar.DAY_OF_YEAR, 1)
                resolvedDue = cal.timeInMillis
                explicit = true
            } else if (hasMorning || isTomorrow) {
                cal.set(Calendar.HOUR_OF_DAY, 9)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                if (!isTomorrow && cal.timeInMillis <= nowMillis) cal.add(Calendar.DAY_OF_YEAR, 1)
                resolvedDue = cal.timeInMillis
                explicit = true
            }
        }

        val cleanedTitle = cleanAndCapitalize(working).ifEmpty {
            cleanAndCapitalize(spokenText)
        }
        val taskType = if (explicit) TaskType.TIMED else TaskType.GENERIC

        return ParsedVoiceTask(
            title = cleanedTitle,
            dueAtMillis = resolvedDue,
            hasExplicitTime = explicit,
            repeatRule = repeatRule,
            taskType = taskType,
            priority = priority
        )
    }

    fun cleanAndCapitalize(raw: String): String {
        var text = raw.trim()
        text = leadingCommandRegex.replace(text, "")
        text = text.replace(Regex("""\s+"""), " ").trim()
        text = danglingPrepRegex.replace(text, "")
        val collapsed = text
            .trim()
            .trimEnd(',', '.', '-', ':')
            .trim()
        if (collapsed.isEmpty()) return ""
        return collapsed.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
        }
    }
}
