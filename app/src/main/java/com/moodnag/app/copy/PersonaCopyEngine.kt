package com.moodnag.app.copy

import com.moodnag.app.model.EscalationStage
import com.moodnag.app.model.MascotMood
import com.moodnag.app.model.Persona
import com.moodnag.app.model.TaskPriority
import java.util.Locale
import kotlin.random.Random

data class CopyTemplate(
    val id: String,
    val persona: Persona,
    val stage: EscalationStage,
    val title: String,
    val template: String
)

data class NagMessage(
    val id: String,
    val title: String,
    val body: String
)

object PersonaCopyEngine {

    private val templates: List<CopyTemplate> = buildTemplates()

    private val templatesByBucket: Map<Pair<Persona, EscalationStage>, List<CopyTemplate>> =
        templates.groupBy { it.persona to it.stage }

    private val happyLines: Map<Persona, List<String>> = mapOf(
        Persona.ANGRY_COACH to listOf(
            "Clean slate! Keep your streak alive and stack those diamonds.",
            "Zero overdue tasks! Now that's championship discipline."
        ),
        Persona.GUILT_BESTIE to listOf(
            "Everything's caught up! You actually kept me stress-free today.",
            "Look at you staying ahead. Our streak is sparkling!"
        ),
        Persona.CHAOTIC_RIVAL to listOf(
            "Zero tasks left. Okay, respect — clean sweep today.",
            "Clean board! Let's see you hold this pace tomorrow too."
        ),
        Persona.SOFT_AESTHETIC to listOf(
            "Warm tea, clear list, and calm ahead. Enjoy the pause.",
            "Everything is tucked away neatly. Breathe in this quiet win."
        ),
        Persona.FOCUS_BOT to listOf(
            "All active processes clear. Efficiency optimal at 100%.",
            "Queue empty. Diagnostic verdict: solid focus run!"
        ),
        Persona.SAGE_OWL to listOf(
            "A clear mind follows a clear list. Well tended today.",
            "Wisdom in action: nothing lingers undone before dusk."
        )
    )

    private val streakAtRiskLines: Map<Persona, List<String>> = mapOf(
        Persona.ANGRY_COACH to listOf(
            "You kept a {streak}-day streak! Finish a task today or lose it at midnight!",
            "Don't toss away {streak} hard-earned days — knock out one task!"
        ),
        Persona.GUILT_BESTIE to listOf(
            "We reached {streak} days together... finish one task today so it doesn't break!",
            "Your {streak}-day streak is quietly waiting on today's win."
        ),
        Persona.CHAOTIC_RIVAL to listOf(
            "Imagine letting a {streak}-day streak snap tonight. Clear a task today!",
            "Clock's running on your {streak}-day streak. Grab one quick win!"
        ),
        Persona.SOFT_AESTHETIC to listOf(
            "One small task today keeps your {streak}-day lantern glowing.",
            "Carry your {streak}-day rhythm softly through tonight."
        ),
        Persona.FOCUS_BOT to listOf(
            "Alert: {streak}-day streak continuity at risk. Execute one task before 00:00!",
            "Protocol warning: save your {streak}-day sequence today."
        ),
        Persona.SAGE_OWL to listOf(
            "A {streak}-day chain breaks with a single skipped sunset. Complete one task today.",
            "Protect the {streak} days you have cultivated — act before night closes."
        )
    )

    private val startStreakLines: Map<Persona, String> = mapOf(
        Persona.ANGRY_COACH to "Zero completed today! Add or finish a task to light your streak!",
        Persona.GUILT_BESTIE to "Still at 0 today... finish one small task so we start our streak?",
        Persona.CHAOTIC_RIVAL to "Board is still empty — drop a task and get on the scoreboard!",
        Persona.SOFT_AESTHETIC to "Today awaits one gentle step to begin your streak.",
        Persona.FOCUS_BOT to "Daily counter at zero. Initialize Day 1 with one completed task!",
        Persona.SAGE_OWL to "Every streak begins with a single deliberate step today."
    )

    private val doneReplies: Map<Persona, List<String>> = mapOf(
        Persona.ANGRY_COACH to listOf("Boom! Task crushed!", "Locked in and finished!", "Victory! Keep rolling!"),
        Persona.GUILT_BESTIE to listOf("You actually did it! So relieved!", "Yay! Proud of you, bestie!", "Heart healed!"),
        Persona.CHAOTIC_RIVAL to listOf("Clean clutch. Didn't think you'd move that fast.", "Smooth finish.", "Okay speedrunner!"),
        Persona.SOFT_AESTHETIC to listOf("Another step placed gently in order.", "Calm restored.", "Quietly finished!"),
        Persona.FOCUS_BOT to listOf("Task resolved! Streak telemetry updated.", "Target complete. Good work.", "Checkmark logged!"),
        Persona.SAGE_OWL to listOf("Wisely finished.", "Another duty lifted before dusk.", "Steady focus earns lasting streaks.")
    )

    private val highPriorityPrefixes = listOf(
        "High-priority alert: ",
        "Top priority! ",
        "Critical task: ",
        "Drop distractions — ",
        "Priority red: "
    )

    private val lowPrioritySuffixes = listOf(
        " (Low priority, whenever ready.)",
        " (Quick easy win whenever free.)",
        " (Light priority — knock it out fast.)",
        " (Easy check-off waiting for you.)"
    )

    private val randomAttentionTwists = listOf(
        " Future-you is watching.",
        " Tick-tock!",
        " Make it count.",
        " Eyes on the finish line.",
        " Do not let this slide.",
        ""
    )

    fun allTemplates(): List<CopyTemplate> = templates

    fun formatTaskTitle(taskTitle: String): String {
        val cleaned = taskTitle.trim().ifEmpty { "That task" }
        val capitalized = ensureCapitalFirst(cleaned)
        return if (capitalized.length > 48) capitalized.take(45) + "..." else capitalized
    }

    /**
     * Generates unpredictable, priority-calibrated notifications from the persona pool + varied twists
     * while tracking recently sent IDs so the user sees fresh wording every alert.
     */
    fun pickNotificationMessage(
        persona: Persona,
        stage: EscalationStage,
        taskTitle: String,
        priority: TaskPriority = TaskPriority.MEDIUM,
        exactRemainingLabel: String = "soon",
        lastUsedMessageId: String?,
        recentMessageIds: List<String> = emptyList(),
        random: Random = Random.Default
    ): NagMessage {
        val bucket = templatesByBucket[persona to stage].orEmpty()
        val safeTitle = formatTaskTitle(taskTitle)
        val safeRemaining = exactRemainingLabel.ifBlank { "soon" }

        val candidates = mutableListOf<Pair<String, String>>()
        bucket.forEach { tpl ->
            val twist = randomAttentionTwists[random.nextInt(randomAttentionTwists.size)]
            val rawTitle = tpl.title
                .replace("{task}", safeTitle)
                .replace("{remaining}", safeRemaining)
            val rawLine = tpl.template
                .replace("{task}", safeTitle)
                .replace("{remaining}", safeRemaining)
            val calibratedTitle = when (priority) {
                TaskPriority.HIGH -> "${highPriorityPrefixes[random.nextInt(highPriorityPrefixes.size)].trim().removeSuffix(":")}: $rawTitle"
                TaskPriority.MEDIUM -> rawTitle
                TaskPriority.LOW -> if (stage.level < 2) "$rawTitle (Light)" else rawTitle
            }
            val calibratedBody = when (priority) {
                TaskPriority.HIGH -> "${highPriorityPrefixes[random.nextInt(highPriorityPrefixes.size)]}$rawLine$twist"
                TaskPriority.MEDIUM -> "$rawLine$twist"
                TaskPriority.LOW -> "$rawLine${lowPrioritySuffixes[random.nextInt(lowPrioritySuffixes.size)]}"
            }
            val variantId = "${tpl.id}_${priority.name}"
            candidates.add(variantId to "$calibratedTitle|||$calibratedBody")
        }

        val withoutLast = candidates.filter { it.first != lastUsedMessageId }
        val freshPool = withoutLast.filter { it.first !in recentMessageIds }
        val pool = when {
            freshPool.isNotEmpty() -> freshPool
            withoutLast.isNotEmpty() -> withoutLast
            else -> candidates
        }

        val (chosenId, combined) = pool[random.nextInt(pool.size)]
        val parts = combined.split("|||", limit = 2)
        return NagMessage(
            id = chosenId,
            title = ensureCapitalFirst(parts[0]),
            body = ensureCapitalFirst(parts.getOrElse(1) { parts[0] })
        )
    }

    /**
     * Deterministic status quote strictly synced to current live task/day/streak status.
     */
    fun pickStatusQuote(
        persona: Persona,
        mood: MascotMood,
        taskTitle: String?,
        exactRemainingLabel: String? = null,
        isGenericOnly: Boolean = false,
        pendingGenericCount: Int = 0,
        genericSlotIndex: Int = 0,
        streakDays: Int = 0,
        streakAtRiskDays: Int = 0,
        todayCompleted: Int = 0,
        seed: Int = 0
    ): String {
        val stage = mood.stage
        if (isGenericOnly && pendingGenericCount > 0) {
            return pickGenericCheckInNotification(
                persona = persona,
                pendingGenericCount = pendingGenericCount,
                slotIndex = genericSlotIndex,
                timeLeftTodayLabel = exactRemainingLabel ?: "midnight",
                hasHighPriority = false
            ).body
        }
        if (stage != null && !taskTitle.isNullOrBlank()) {
            val bucket = templatesByBucket[persona to stage].orEmpty()
            val chosen = bucket[Math.floorMod(seed, bucket.size)]
            val remainingFallback = exactRemainingLabel?.takeIf { it.isNotBlank() } ?: when (stage) {
                EscalationStage.STAGE_0_HEADS_UP -> "under 3h"
                EscalationStage.STAGE_1_CLOSING_IN -> "under 1h"
                EscalationStage.STAGE_2_URGENT -> "minutes"
                EscalationStage.STAGE_3_OVERDUE -> "now"
            }
            return ensureCapitalFirst(
                chosen.template
                    .replace("{task}", formatTaskTitle(taskTitle))
                    .replace("{remaining}", remainingFallback)
            )
        }
        if (streakAtRiskDays > 0) {
            val riskPool = streakAtRiskLines.getValue(persona)
            return ensureCapitalFirst(riskPool.first().replace("{streak}", streakDays.toString()))
        }
        if (todayCompleted == 0 && streakDays == 0) {
            return ensureCapitalFirst(startStreakLines.getValue(persona))
        }
        val pool = happyLines.getValue(persona)
        return ensureCapitalFirst(pool[Math.floorMod(seed, pool.size)])
    }

    fun pickDisplayQuote(
        persona: Persona,
        mood: MascotMood,
        taskTitle: String?,
        seed: Int = 0,
        streakAtRiskDays: Int = 0
    ): String {
        return pickStatusQuote(
            persona = persona,
            mood = mood,
            taskTitle = taskTitle,
            streakDays = streakAtRiskDays,
            streakAtRiskDays = streakAtRiskDays,
            todayCompleted = if (streakAtRiskDays > 0) 0 else 1,
            seed = seed
        )
    }

    /**
     * Collective check-in reminder for generic tasks (day ends at 12:00 AM) —
     * omits task titles, varies copy unpredictably, cites exact remaining time until midnight,
     * and turns angry as midnight approaches.
     */
    fun pickGenericCheckInNotification(
        persona: Persona,
        pendingGenericCount: Int,
        slotIndex: Int,
        timeLeftTodayLabel: String = "midnight",
        hasHighPriority: Boolean = false,
        lastUsedMessageId: String? = null,
        recentMessageIds: List<String> = emptyList(),
        random: Random = Random.Default
    ): NagMessage {
        val countWord = if (pendingGenericCount == 1) "1 daily task" else "$pendingGenericCount daily tasks"
        val beVerb = if (pendingGenericCount == 1) "is" else "are"
        val haveVerb = if (pendingGenericCount == 1) "hasn't" else "haven't"
        val waitVerb = if (pendingGenericCount == 1) "waits" else "wait"
        val sitVerb = if (pendingGenericCount == 1) "sits" else "sit"
        val remainVerb = if (pendingGenericCount == 1) "remains" else "remain"
        val pronoun = if (pendingGenericCount == 1) "it" else "them"
        val exactLeft = timeLeftTodayLabel.ifBlank { "midnight" }
        val isAngryPhase = slotIndex >= 4
        val isFinalCall = slotIndex >= 8

        val priorityTag = if (hasHighPriority) "Priority daily tasks! " else ""

        val titleVariants = when (persona) {
            Persona.ANGRY_COACH -> when {
                isFinalCall -> listOf("Angry final call: $exactLeft until 12:00 AM!", "Only $exactLeft left today — move!")
                isAngryPhase -> listOf("Angry check-in: $exactLeft left today!", "Only $exactLeft left for daily tasks!")
                slotIndex >= 2 -> listOf("$exactLeft left before midnight", "Afternoon check: $exactLeft remaining!")
                else -> listOf("Morning warmup ($exactLeft left today)", "Daily habits waiting — $exactLeft left!")
            }
            Persona.GUILT_BESTIE -> when {
                isFinalCall -> listOf("Only $exactLeft until midnight without you...", "$exactLeft left today — save our streak!")
                isAngryPhase -> listOf("$exactLeft left today — I'm stressed!", "Only $exactLeft before 12:00 AM...")
                slotIndex >= 2 -> listOf("$exactLeft left today and still waiting...", "Half day gone — $exactLeft left!")
                else -> listOf("Morning check-in ($exactLeft left today)", "Daily habits waiting today ($exactLeft)")
            }
            Persona.CHAOTIC_RIVAL -> when {
                isFinalCall -> listOf("Final lap: $exactLeft before 12:00 AM!", "$exactLeft left before your streak vanishes!")
                isAngryPhase -> listOf("Getting restless — $exactLeft left today!", "Tick-tock: $exactLeft before midnight!")
                slotIndex >= 2 -> listOf("Midday check — $exactLeft left today", "Still delaying? $exactLeft remains")
                else -> listOf("Daily quests loaded ($exactLeft left)", "Morning drop: $exactLeft today")
            }
            Persona.SOFT_AESTHETIC -> when {
                isFinalCall -> listOf("Only $exactLeft until midnight — hurry!", "$exactLeft before tonight closes...")
                isAngryPhase -> listOf("Patience thinning: $exactLeft left today!", "Evening alert: $exactLeft left before night!")
                slotIndex >= 2 -> listOf("Afternoon drifting — $exactLeft left", "Soft afternoon check ($exactLeft left)")
                else -> listOf("Gentle morning habit check", "Quiet daily rhythm ($exactLeft today)")
            }
            Persona.FOCUS_BOT -> when {
                isFinalCall -> listOf("Critical window: $exactLeft to 00:00!", "End-of-day quota! $exactLeft remaining!")
                isAngryPhase -> listOf("Overheating: $exactLeft left until 00:00!", "Evening countdown: $exactLeft remaining!")
                slotIndex >= 2 -> listOf("Habits idle — $exactLeft left today", "Midday efficiency ping ($exactLeft left)")
                else -> listOf("Routine telemetry active ($exactLeft)", "Daily task batch open ($exactLeft left)")
            }
            Persona.SAGE_OWL -> when {
                isFinalCall -> listOf("Final watch: $exactLeft until 12:00 AM!", "Night closes in $exactLeft — act now!")
                isAngryPhase -> listOf("Dusk arrives — $exactLeft left today!", "Midnight in $exactLeft — do not delay!")
                slotIndex >= 2 -> listOf("Midday counsel: $exactLeft remains", "Afternoon check — $exactLeft left")
                else -> listOf("Dawn discipline ($exactLeft left today)", "Morning watch on today's habits")
            }
        }

        val phase = when {
            isFinalCall -> 3
            isAngryPhase -> 2
            slotIndex >= 2 -> 1
            else -> 0
        }

        val bodyVariants = when (persona) {
            Persona.ANGRY_COACH -> when (phase) {
                0 -> listOf(
                    "Warmup time! Knock out $countWord early — $exactLeft left today!",
                    "Fresh day with $exactLeft left! Smash $countWord before excuses start."
                )
                1 -> listOf(
                    "$exactLeft left before midnight and $countWord $remainVerb! Pick up the pace!",
                    "Don't coast with $exactLeft left and $countWord untouched — move!"
                )
                2 -> listOf(
                    "I'm angry — only $exactLeft until midnight and $countWord $sitVerb unfinished!",
                    "Only $exactLeft left today and $countWord $beVerb still open! Drop excuses!"
                )
                else -> listOf(
                    "Final call! Just $exactLeft until 12:00 AM and $countWord left — clear $pronoun NOW!",
                    "Midnight hits in $exactLeft while $countWord $sitVerb undone — save your streak NOW!"
                )
            }
            Persona.GUILT_BESTIE -> when (phase) {
                0 -> listOf(
                    "Hey, $countWord $beVerb waiting today ($exactLeft left) — finish early so we relax.",
                    "Good morning! $exactLeft on today's clock — let's clear $countWord together."
                )
                1 -> listOf(
                    "Only $exactLeft left today and $countWord $haveVerb moved... don't wait till night.",
                    "Time is slipping ($exactLeft left) while $countWord $waitVerb quietly on your list."
                )
                2 -> listOf(
                    "I'm genuinely mad and stressed — $exactLeft left and $countWord still undone!",
                    "$exactLeft before midnight and you're still leaving $countWord unfinished..."
                )
                else -> listOf(
                    "Only $exactLeft until 12:00 AM and $countWord $beVerb still waiting! Save our streak!",
                    "Midnight hits in $exactLeft — finish $countWord right now, don't break my trust!"
                )
            }
            Persona.CHAOTIC_RIVAL -> when (phase) {
                0 -> listOf(
                    "$countWord queued up with $exactLeft on the clock. Easy diamonds if you start.",
                    "Morning drop: $countWord ready today ($exactLeft left on the timer)."
                )
                1 -> listOf(
                    "Still sitting on $countWord with $exactLeft left? Halftime whistle already blew.",
                    "Check the clock: $exactLeft remaining today and $countWord still undefeated."
                )
                2 -> listOf(
                    "Getting angry watching $countWord sit with $exactLeft until midnight — move!",
                    "$exactLeft draining fast tonight and $countWord $remainVerb completely untouched."
                )
                else -> listOf(
                    "Final boss timer: $exactLeft until 12:00 AM eats your streak unless $countWord clear!",
                    "Zero margin — $exactLeft until midnight! Wipe out $countWord before reset!"
                )
            }
            Persona.SOFT_AESTHETIC -> when (phase) {
                0 -> listOf(
                    "A gentle nudge: $countWord in today's list with $exactLeft left.",
                    "Morning calm shines brighter when $countWord finish early ($exactLeft left)."
                )
                1 -> listOf(
                    "Sunlight drifts away ($exactLeft left) while $countWord still $waitVerb gently.",
                    "$exactLeft remains today for your $countWord — start gently now."
                )
                2 -> listOf(
                    "Clouds turn thunderous tonight — $exactLeft left and $countWord cannot wait!",
                    "Only $exactLeft until 12:00 AM and $countWord stay open — finish before peace breaks!"
                )
                else -> listOf(
                    "Midnight arrives in $exactLeft! Finish $countWord now so your streak survives.",
                    "No more calm excuses — $exactLeft left before midnight to clear $countWord!"
                )
            }
            Persona.FOCUS_BOT -> when (phase) {
                0 -> listOf(
                    "Batch queued: $countWord due before 12:00 AM ($exactLeft left). Recommend start.",
                    "Daily habit loop active ($exactLeft remaining) with $countWord open."
                )
                1 -> listOf(
                    "$exactLeft remaining before midnight rollover with $countWord pending. Act now.",
                    "Midday ping: $countWord remaining with $exactLeft left until end of day."
                )
                2 -> listOf(
                    "Warning threshold! $exactLeft left until 00:00 with $countWord still incomplete!",
                    "CPU temperature rising — clear $countWord before the remaining $exactLeft expires!"
                )
                else -> listOf(
                    "Red alert: $exactLeft left to midnight with $countWord still incomplete!",
                    "Final daily warning — only $exactLeft left to clear $countWord before rollover!"
                )
            }
            Persona.SAGE_OWL -> when (phase) {
                0 -> listOf(
                    "$countWord $waitVerb in today's ledger ($exactLeft left). Begin while focus runs deep.",
                    "Greet the morning by tending to your $countWord ($exactLeft until midnight)."
                )
                1 -> listOf(
                    "$exactLeft remains before tonight closes; $countWord $waitVerb in your ledger.",
                    "Do not defer $countWord until the remaining $exactLeft disappears."
                )
                2 -> listOf(
                    "Dusk grows stern — $exactLeft left today while $countWord threaten your streak!",
                    "Only $exactLeft until midnight and $countWord $waitVerb. Finish with resolve!"
                )
                else -> listOf(
                    "Night closes in $exactLeft with $countWord unfinished — seal your streak now!",
                    "Just $exactLeft left before 12:00 AM closes today — clear $countWord!"
                )
            }
        }

        val candidates = mutableListOf<Pair<String, String>>()
        titleVariants.forEachIndexed { tIdx, ttl ->
            bodyVariants.forEachIndexed { bIdx, bdy ->
                candidates += "GENERIC_${persona.name}_P${phase}_T${tIdx}_B${bIdx}" to "$ttl|||${priorityTag}$bdy"
            }
        }
        val withoutLast = candidates.filter { it.first != lastUsedMessageId }
        val freshPool = withoutLast.filter { it.first !in recentMessageIds }
        val pool = freshPool.ifEmpty { withoutLast }.ifEmpty { candidates }
        val (chosenId, combined) = pool[random.nextInt(pool.size)]
        val parts = combined.split("|||", limit = 2)

        return NagMessage(
            id = chosenId,
            title = ensureCapitalFirst(parts[0]),
            body = ensureCapitalFirst(parts[1])
        )
    }

    fun pickStreakReminderNotification(
        persona: Persona,
        streakDays: Int,
        pendingCount: Int,
        longestStreak: Int = 0,
        timeLeftTodayLabel: String = "midnight",
        random: Random = Random.Default
    ): NagMessage {
        val exactLeft = timeLeftTodayLabel.ifBlank { "midnight" }
        val title = when {
            streakDays > 0 -> listOf(
                "Protect your ${streakDays}-day streak ($exactLeft left)!",
                "${streakDays} days on the line — $exactLeft left!",
                "Keep your ${streakDays}-day streak alive ($exactLeft)!"
            ).let { it[random.nextInt(it.size)] }
            else -> listOf(
                "Start your streak ($exactLeft left today)!",
                "Zero finished today — $exactLeft remaining!",
                "Light Day 1 before $exactLeft runs out!"
            ).let { it[random.nextInt(it.size)] }
        }

        val body = when {
            streakDays > 0 && pendingCount > 0 -> when (persona) {
                Persona.ANGRY_COACH -> "You finished $streakDays days straight — $pendingCount tasks left with $exactLeft until midnight! Save your streak!"
                Persona.GUILT_BESTIE -> "We kept a $streakDays-day streak going... only $exactLeft left today and $pendingCount tasks wait. Don't lose it!"
                Persona.CHAOTIC_RIVAL -> "$streakDays-day streak vs $pendingCount unfinished tasks with $exactLeft until 12:00 AM. Move!"
                Persona.SOFT_AESTHETIC -> "You nurtured a $streakDays-day streak — $exactLeft left today to finish 1 of $pendingCount tasks."
                Persona.FOCUS_BOT -> "Streak = $streakDays days. Pending = $pendingCount. $exactLeft left until 00:00 — complete 1 task!"
                Persona.SAGE_OWL -> "$streakDays disciplined days stand behind your streak. Only $exactLeft left today — clear 1 of $pendingCount tasks."
            }
            streakDays > 0 && pendingCount == 0 -> when (persona) {
                Persona.ANGRY_COACH -> "You built a $streakDays-day streak in a row! Only $exactLeft left today — open MoodNag, add and crush one task to keep your streak!"
                Persona.GUILT_BESTIE -> "You kept a $streakDays-day streak going... $exactLeft left today and nothing's finished yet! Open the app for one win!"
                Persona.CHAOTIC_RIVAL -> "$streakDays-day streak idling with $exactLeft until midnight? Open MoodNag and drop a 2-minute task!"
                Persona.SOFT_AESTHETIC -> "You carried a $streakDays-day streak softly — $exactLeft remains today to add one small task so the lantern stays lit."
                Persona.FOCUS_BOT -> "Zero tasks completed today with $exactLeft left, yet $streakDays-day streak is active. Add and finish one task!"
                Persona.SAGE_OWL -> "Do not let an empty day break your $streakDays-day streak. $exactLeft left — open the app and complete one task."
            }
            pendingCount > 0 -> when (persona) {
                Persona.ANGRY_COACH -> "0 finished today while $pendingCount tasks stare at you and only $exactLeft remains! Open MoodNag and finish one!"
                Persona.GUILT_BESTIE -> "Still 0 done today while $pendingCount tasks wait ($exactLeft left)... please knock one out for me!"
                Persona.CHAOTIC_RIVAL -> "Zero points on the board today with $pendingCount tasks sitting there and $exactLeft left!"
                else -> "0 finished today while $pendingCount tasks wait — $exactLeft left to start Day 1 of your streak!"
            }
            longestStreak > 0 -> "You once hit $longestStreak days! Nothing done today with $exactLeft left — open MoodNag, add one task, and restart!"
            else -> "No tasks added or finished today with $exactLeft left — open MoodNag now and start your streak!"
        }

        return NagMessage(
            id = "STREAK_${persona.name}_D${streakDays}_P$pendingCount",
            title = ensureCapitalFirst(title),
            body = ensureCapitalFirst(body)
        )
    }

    /**
     * Frequent guilt, app-check-in, diamond-chase, and streak-maintenance nudges
     * with anti-repetition IDs and exact time remaining.
     */
    fun pickFrequentGuiltNudge(
        persona: Persona,
        pendingCount: Int,
        soonestTaskTitle: String?,
        soonestRemainingLabel: String?,
        soonestIsOverdue: Boolean,
        timeLeftTodayLabel: String,
        streakDays: Int,
        todayCompleted: Int,
        lastUsedMessageId: String?,
        recentMessageIds: List<String> = emptyList(),
        random: Random = Random.Default
    ): NagMessage {
        val exactToday = timeLeftTodayLabel.ifBlank { "midnight" }
        val safeTask = soonestTaskTitle?.let { formatTaskTitle(it) }
        val exactTaskTime = soonestRemainingLabel?.takeIf { it.isNotBlank() } ?: exactToday

        val entries = buildList<Triple<String, String, String>> {
            if (safeTask != null) {
                if (soonestIsOverdue) {
                    add(Triple("G_OD_1", "Still avoiding '$safeTask'? ($exactTaskTime overdue)", "You're letting '$safeTask' rot $exactTaskTime overdue! Open MoodNag and finish it — stop dodging!"))
                    add(Triple("G_OD_2", "'$safeTask' is $exactTaskTime past due!", "How long are you going to ignore '$safeTask'? $exactTaskTime overdue and your mascot is furious!"))
                    add(Triple("G_OD_3", "Guilt check: $exactTaskTime overdue!", "Stop scrolling social apps and clear '$safeTask' ($exactTaskTime overdue) right now!"))
                    add(Triple("G_OD_4", "Rescue your focus ($exactTaskTime overdue)", "'$safeTask' has been waiting $exactTaskTime past due. One checkmark ends the guilt!"))
                } else {
                    add(Triple("G_SOON_1", "$exactTaskTime left for '$safeTask'!", "Clock's ticking: exactly $exactTaskTime left on '$safeTask'! Open MoodNag and lock in your diamonds!"))
                    add(Triple("G_SOON_2", "Do not wait — $exactTaskTime left!", "'$safeTask' closes in $exactTaskTime! Finish early instead of panicking last second."))
                    add(Triple("G_SOON_3", "Tick-tock: $exactTaskTime until due!", "You still haven't checked off '$safeTask' ($exactTaskTime remaining). Why let easy diamonds slip?"))
                    add(Triple("G_SOON_4", "Focus check: $exactTaskTime on '$safeTask'", "Future-you will thank you right now — knock out '$safeTask' with $exactTaskTime left!"))
                }
            }

            if (pendingCount > 0) {
                add(Triple("G_PEND_1", "$pendingCount tasks still waiting ($exactToday left)", "Only $exactToday left before 12:00 AM and $pendingCount tasks are still sitting in MoodNag!"))
                add(Triple("G_PEND_2", "Stop ghosting your task list!", "$pendingCount tasks won't finish themselves! $exactToday left today — open the app and crush one!"))
                add(Triple("G_PEND_3", "Missing out on 💎 diamonds ($exactToday left)", "Every task sitting undone is wasted 💎 diamonds. $exactToday left today — open MoodNag and finish 1!"))
                add(Triple("G_PEND_4", "Check in right now — $exactToday left today", "$pendingCount unfinished items are weighing down your mood with $exactToday left. Clear one now!"))
                add(Triple("G_PEND_5", "Guilt ping: $pendingCount tasks ignored", "Are you really ignoring all $pendingCount tasks with $exactToday left today? Open MoodNag!"))
            }

            if (streakDays > 0 && todayCompleted == 0) {
                add(Triple("G_STRK_1", "Don't break your ${streakDays}d streak! ($exactToday left)", "You built a ${streakDays}-day streak and haven't finished a task today! $exactToday left until midnight!"))
                add(Triple("G_STRK_2", "${streakDays} days at risk — $exactToday left!", "Letting ${streakDays} days reset over one skipped day hurts. Only $exactToday left — finish a task!"))
                add(Triple("G_STRK_3", "Save your ${streakDays}d streak before 12:00 AM!", "Exactly $exactToday left on today's clock to save your ${streakDays}-day streak!"))
                add(Triple("G_STRK_4", "Mascot watching your ${streakDays}d streak", "Your ${streakDays}-day streak needs 1 checkmark today! Only $exactToday left — don't fumble!"))
            } else {
                add(Triple("G_APP_1", "Start winning today ($exactToday left)!", "Open MoodNag, add one quick task, and stack 💎 diamonds with $exactToday left today!"))
                add(Triple("G_APP_2", "Quick check-in: $exactToday left today", "Have you checked your streak today? $exactToday left before 12:00 AM — grab a quick win!"))
                add(Triple("G_APP_3", "Keep momentum alive ($exactToday left)!", "Small daily wins build unbreakable streaks. Open MoodNag with $exactToday left today!"))
                add(Triple("G_APP_4", "No excuses today — $exactToday left!", "Drop a 2-minute task in MoodNag with $exactToday left today and earn your streak + 💎 diamonds!"))
            }
        }

        val candidates = entries.map { (id, t, b) ->
            "NUDGE_${persona.name}_$id" to "${persona.characterName}: $t|||${personaVoicePrefix(persona)}$b"
        }
        val withoutLast = candidates.filter { it.first != lastUsedMessageId }
        val freshPool = withoutLast.filter { it.first !in recentMessageIds }
        val pool = freshPool.ifEmpty { withoutLast }.ifEmpty { candidates }
        val (chosenId, combined) = pool[random.nextInt(pool.size)]
        val parts = combined.split("|||", limit = 2)
        return NagMessage(
            id = chosenId,
            title = ensureCapitalFirst(parts[0]),
            body = ensureCapitalFirst(parts[1])
        )
    }

    private fun personaVoicePrefix(persona: Persona): String = when (persona) {
        Persona.ANGRY_COACH -> "Whistle check! "
        Persona.GUILT_BESTIE -> "Hey bestie... "
        Persona.CHAOTIC_RIVAL -> "Scoreboard ping: "
        Persona.SOFT_AESTHETIC -> "Gentle wake-up: "
        Persona.FOCUS_BOT -> "Telemetry alert: "
        Persona.SAGE_OWL -> "Wise reminder: "
    }

    fun pickDoneReply(persona: Persona, random: Random = Random.Default): String {
        val pool = doneReplies.getValue(persona)
        return ensureCapitalFirst(pool[random.nextInt(pool.size)])
    }

    fun ensureCapitalFirst(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return trimmed
        if (trimmed[0].isDigit()) return trimmed
        val firstLetterIndex = trimmed.indexOfFirst { it.isLetter() }
        if (firstLetterIndex == -1) return trimmed
        if (firstLetterIndex > 0 && trimmed[firstLetterIndex - 1].isDigit()) return trimmed
        val ch = trimmed[firstLetterIndex]
        return if (ch.isLowerCase()) {
            trimmed.substring(0, firstLetterIndex) +
                ch.titlecase(Locale.getDefault()) +
                trimmed.substring(firstLetterIndex + 1)
        } else {
            trimmed
        }
    }

    private fun buildTemplates(): List<CopyTemplate> = buildList {
        fun addBucket(
            persona: Persona,
            stage: EscalationStage,
            title: String,
            lines: List<String>
        ) {
            val prefix = persona.name
            lines.forEachIndexed { idx, line ->
                val id = "${prefix}_S${stage.level}_${idx.toString().padStart(2, '0')}"
                add(CopyTemplate(id = id, persona = persona, stage = stage, title = ensureCapitalFirst(title), template = line))
            }
        }

        // ==================== 1. ANGRY COACH ====================
        addBucket(
            Persona.ANGRY_COACH,
            EscalationStage.STAGE_0_HEADS_UP,
            "Due in {remaining}",
            listOf(
                "Lace up! '{task}' is due in {remaining} — start early!",
                "Eyes on the clock! '{task}' is due in {remaining}!",
                "Don't get lazy — '{task}' hits in {remaining}!",
                "Champions don't scramble! Prep '{task}' with {remaining} left!",
                "'{task}' is on your playbook ({remaining} left) — attack early for max diamonds!",
                "Get off the bench! '{task}' is waiting with {remaining} remaining!",
                "Exactly {remaining} until '{task}' hits the whistle!",
                "Warm up and crush '{task}' in the next {remaining}!",
                "Smart players finish '{task}' early — {remaining} on the clock!",
                "Heads up! '{task}' is due in {remaining} and won't do itself!",
                "Take the early lead on '{task}' — {remaining} remaining!",
                "Discipline starts now: '{task}' is due in {remaining}!"
            )
        )
        addBucket(
            Persona.ANGRY_COACH,
            EscalationStage.STAGE_1_CLOSING_IN,
            "{remaining} left — move!",
            listOf(
                "Only {remaining} left for '{task}'! Why aren't you moving?!",
                "My patience is shrinking! '{task}' is due in {remaining}!",
                "You're burning clock on '{task}' — {remaining} left! Stop scrolling!",
                "Exactly {remaining} to due time on '{task}'! Hustle up!",
                "Is '{task}' invisible to you?! Just {remaining} remaining!",
                "Closing in fast on '{task}' ({remaining} left)! Guard those bonus diamonds!",
                "Stop staring at alerts and tackle '{task}' in {remaining}!",
                "Every wasted second cuts your {remaining} on '{task}'! Go!",
                "Don't make me blow the whistle twice — {remaining} left on '{task}'!",
                "Crunch time NOW for '{task}' ({remaining} remaining)! Execute!",
                "Less talking, more doing — handle '{task}' with {remaining} left!",
                "Your rival already finished tasks like '{task}'. Only {remaining} left!"
            )
        )
        addBucket(
            Persona.ANGRY_COACH,
            EscalationStage.STAGE_2_URGENT,
            "Urgent: {remaining} left!",
            listOf(
                "Just {remaining} left for '{task}'! Move right now or blow it!",
                "I'm furious watching you stall on '{task}' — only {remaining} left!",
                "Red alert! '{task}' is due in {remaining} — drop everything!",
                "Last chance for full diamonds on '{task}' ({remaining} left)! Do it now!",
                "Why is '{task}' STILL sitting there?! {remaining} remaining!",
                "Only {remaining}! Do not test my blood pressure over '{task}'!",
                "You promised '{task}' on time — {remaining} left on the buzzer!",
                "Final buzzer in {remaining} for '{task}'! Sprint!",
                "Finish '{task}' in {remaining} or face overdue shame!",
                "Stop whatever useless thing you're doing — {remaining} on '{task}'!",
                "Just {remaining} left! Dig deep and clear '{task}' NOW!",
                "Clock's screaming! {remaining} before '{task}' hits overdue!"
            )
        )
        addBucket(
            Persona.ANGRY_COACH,
            EscalationStage.STAGE_3_OVERDUE,
            "Overdue by {remaining}!",
            listOf(
                "'{task}' is overdue by {remaining}! You blew the buzzer — fix this immediately!",
                "Still dodging '{task}' {remaining} past due?! Zero discipline — do it now!",
                "Overdue by {remaining} on '{task}' and losing bonus diamonds! Wake up!",
                "I warned you about '{task}' — now {remaining} overdue! Finish it!",
                "'{task}' is rotting {remaining} past due! Drop excuses and complete it!",
                "Unbelievable! '{task}' is {remaining} overdue and you're still stalling!",
                "Extra laps! '{task}' is {remaining} past due — end the embarrassment!",
                "You let '{task}' slip {remaining} overdue! Do not ignore this!",
                "{remaining} past due on '{task}'! Finish it and hit Done!",
                "Stop ignoring '{task}' ({remaining} late) — your streak and pride are slipping!",
                "Missed the bell by {remaining} on '{task}' — recover RIGHT NOW!",
                "Every second past {remaining} overdue on '{task}' stings more. Finish!"
            )
        )

        // ==================== 2. GUILT-TRIP BESTIE ====================
        addBucket(
            Persona.GUILT_BESTIE,
            EscalationStage.STAGE_0_HEADS_UP,
            "Due in {remaining}...",
            listOf(
                "Hey bestie, '{task}' is due in {remaining} — don't leave me stressed!",
                "'{task}' is {remaining} away and I bragged that you always deliver on time.",
                "Gentle reminder: '{task}' is due in {remaining}! Let's finish early for peace?",
                "Remembering '{task}' ({remaining} left) before rush panic kicks in...",
                "Please don't make me worry later — '{task}' is due in {remaining}...",
                "Friendly reminder: '{task}' waits on our clock in {remaining}!",
                "I believe in you — knock out '{task}' early ({remaining} left) and chill!",
                "Counting on you not to ghost '{task}' with {remaining} remaining...",
                "Heads-up on '{task}' ({remaining} left)! Starting now saves me stress.",
                "Psst! '{task}' arrives in {remaining} — promise you'll handle it?",
                "Let's crush '{task}' before the next {remaining} slips away!",
                "Tiny check-in on '{task}' while {remaining} still feels friendly."
            )
        )
        addBucket(
            Persona.GUILT_BESTIE,
            EscalationStage.STAGE_1_CLOSING_IN,
            "{remaining} left — worried...",
            listOf(
                "Only {remaining} left on '{task}' and no progress yet... do you hate peace?",
                "Wait, why are you ignoring '{task}'? It's due in {remaining}...",
                "Still hoping you opened '{task}' — only {remaining} left...",
                "Starting to sweat over '{task}' ({remaining} left) — begin right now?",
                "You said you'd handle '{task}' and now just {remaining} remains...",
                "Watching '{task}' creep to {remaining} while you stall really hurts.",
                "Please don't leave '{task}' with only {remaining} left to panic...",
                "Bestie, {remaining} left for '{task}'! Why are we delaying?",
                "My stomach is in knots over '{task}' ({remaining} left) — help me out?",
                "Trying not to cry today, yet '{task}' is just {remaining} away...",
                "Don't break our smooth day — tackle '{task}' inside {remaining}?",
                "Just {remaining} on '{task}'... please don't make me beg!"
            )
        )
        addBucket(
            Persona.GUILT_BESTIE,
            EscalationStage.STAGE_2_URGENT,
            "Mad now: {remaining} left!",
            listOf(
                "Only {remaining} left for '{task}'! Why do you keep stalling?!",
                "Seriously?! '{task}' is due in {remaining} and STILL undone!",
                "I'm genuinely upset — finish '{task}' in these {remaining} before it's late!",
                "If '{task}' goes overdue after these {remaining} I'm taking it personally!",
                "Just {remaining}!! Stop pretending '{task}' doesn't exist!",
                "You're really risking our diamonds with {remaining} left on '{task}'?!",
                "My anxiety just maxed out — '{task}' is due in {remaining}!",
                "Do '{task}' right now before all {remaining} vanishes!",
                "I warned you repeatedly about '{task}' — now only {remaining} left!",
                "Please!! Just {remaining} until '{task}' ruins everything!",
                "Don't leave me hanging with {remaining} left before '{task}' hits zero!",
                "Move fast!! Only {remaining} on '{task}'!"
            )
        )
        addBucket(
            Persona.GUILT_BESTIE,
            EscalationStage.STAGE_3_OVERDUE,
            "Overdue {remaining} — hurt!",
            listOf(
                "'{task}' is {remaining} overdue... I trusted you and you left it undone.",
                "Watching '{task}' sit {remaining} overdue really stings right now.",
                "You let '{task}' go {remaining} overdue and cost us full diamonds.",
                "Still staring at '{task}' ({remaining} overdue) feeling completely ignored.",
                "Every minute '{task}' stays {remaining} overdue breaks my peace more.",
                "How are you calmly ignoring '{task}' {remaining} past due right now?",
                "Still haven't finished '{task}' after {remaining} overdue? Love being ignored...",
                "You abandoned '{task}' {remaining} past due... please fix it now!",
                "Please end the guilt — finish '{task}' ({remaining} overdue) right now!",
                "Even the widget looks heartbroken while '{task}' sits {remaining} overdue!",
                "One checkmark on '{task}' fixes {remaining} of delay — why wait?!",
                "Don't let overdue '{task}' ({remaining} late) linger longer!"
            )
        )

        // ==================== 3. CHAOTIC RIVAL ====================
        addBucket(
            Persona.CHAOTIC_RIVAL,
            EscalationStage.STAGE_0_HEADS_UP,
            "Quest due in {remaining}",
            listOf(
                "Heads up: '{task}' is due in {remaining}. Try not to fumble.",
                "Bet you stall '{task}' with {remaining} left. Prove me wrong.",
                "'{task}' queued ({remaining} left)! Easy diamonds if you clear it early.",
                "Taking roast notes in case you dodge '{task}' for the next {remaining}.",
                "{remaining} until '{task}'. Don't fall asleep at the wheel.",
                "Pre-game lobby for '{task}' closes in {remaining}. Don't go AFK.",
                "Plot twist: finish '{task}' before the {remaining} timer shrinks.",
                "'{task}' hits deadline in {remaining} — show me real pace.",
                "Stopwatch ready to time your {remaining} countdown on '{task}'.",
                "Friendly wager: clear '{task}' within {remaining} before I roast you.",
                "Early points await on '{task}' — {remaining} remaining!",
                "'{task}' looks easy right now ({remaining} left). Clear it fast!"
            )
        )
        addBucket(
            Persona.CHAOTIC_RIVAL,
            EscalationStage.STAGE_1_CLOSING_IN,
            "{remaining} left — impatient",
            listOf(
                "Only {remaining} left on '{task}' and you're still doing nothing?",
                "Clock is ticking on '{task}'! Just {remaining} left on the scoreboard.",
                "Still ignoring '{task}' with {remaining} left? Bold strategy.",
                "{remaining} out on '{task}' — your diamond bonus is sweating!",
                "Look who's scrolling with {remaining} left on '{task}'.",
                "'{task}' is {remaining} away and your score is lagging.",
                "Every second of this {remaining} you stall on '{task}' gives me bragging rights.",
                "Stop dodging '{task}' before {remaining} turns into meltdown.",
                "Tick-tock on '{task}' ({remaining} left)! Playing or spectating?",
                "{remaining} left on '{task}'. Don't pretend you forgot.",
                "{remaining} shrinks fast — attack '{task}' right now!",
                "Zero progress on '{task}' with {remaining} left? Classic."
            )
        )
        addBucket(
            Persona.CHAOTIC_RIVAL,
            EscalationStage.STAGE_2_URGENT,
            "Final lap: {remaining}!",
            listOf(
                "Just {remaining} left for '{task}'! Stop stalling and move!",
                "Your on-time diamonds for '{task}' vanish in {remaining}!",
                "{remaining}!! What are you waiting for on '{task}'?!",
                "Do '{task}' RIGHT NOW — only {remaining} before overdue shame!",
                "Clock's screaming on '{task}' — {remaining} left!",
                "Seriously?! '{task}' is {remaining} away and you're still chilling?!",
                "Clutch '{task}' in {remaining} or hand over all bragging rights!",
                "Final countdown ({remaining}) on '{task}'! Don't choke now!",
                "{remaining} left! Lock in and clear '{task}'!",
                "Zero excuses remaining — {remaining} on '{task}'!",
                "Speedrun '{task}' right now — clock hits zero in {remaining}!",
                "Last {remaining} for '{task}'! Prove me wrong right now!"
            )
        )
        addBucket(
            Persona.CHAOTIC_RIVAL,
            EscalationStage.STAGE_3_OVERDUE,
            "Overdue {remaining} flop!",
            listOf(
                "'{task}' is {remaining} overdue! Massive fumble, honestly.",
                "You let '{task}' go {remaining} overdue and lost bonus diamonds!",
                "At {remaining} overdue, '{task}' has squatters' rights on your phone.",
                "We entered the shame timeline — '{task}' is {remaining} overdue!",
                "{remaining} overdue on '{task}'?! Even the home widget is cringing!",
                "Incredible how hard you're dodging '{task}' ({remaining} overdue).",
                "Your screen time won while '{task}' sat {remaining} overdue.",
                "Still overdue by {remaining}: '{task}'. Valid excuses left: zero.",
                "Finish overdue '{task}' ({remaining} late) and salvage your streak!",
                "Every minute past {remaining} overdue on '{task}' tanks your stats!",
                "Overdue '{task}' ({remaining} late) is undefeated — break it!",
                "Clear '{task}' ({remaining} overdue) right now before I double the roast!"
            )
        )

        // ==================== 4. SOFT AESTHETIC ====================
        addBucket(
            Persona.SOFT_AESTHETIC,
            EscalationStage.STAGE_0_HEADS_UP,
            "Due in {remaining}",
            listOf(
                "Gentle notice — '{task}' awaits you in {remaining}.",
                "Like tea steeping softly, '{task}' arrives in {remaining}.",
                "Begin '{task}' calmly now with {remaining} ahead.",
                "A soft reminder: '{task}' is due in {remaining}.",
                "Keep '{task}' close in mind — {remaining} remains.",
                "Early care feels lightest — {remaining} until '{task}'.",
                "Lantern glow for your list: '{task}' arrives in {remaining}.",
                "Relax your shoulders and start '{task}' within {remaining}.",
                "Smooth momentum suits you — finish '{task}' with {remaining} left.",
                "Welcome '{task}' now instead of rushing at the end of {remaining}.",
                "A calm window of {remaining} is open right now for '{task}'.",
                "Protect your calm evening by clearing '{task}' in {remaining}."
            )
        )
        addBucket(
            Persona.SOFT_AESTHETIC,
            EscalationStage.STAGE_1_CLOSING_IN,
            "{remaining} remaining...",
            listOf(
                "{remaining} remains for '{task}' — please don't let peace fade.",
                "My teacup is cooling while '{task}' has {remaining} left...",
                "The calm window for '{task}' narrowed to {remaining} — start now.",
                "Time drifts quicker than clouds; '{task}' is {remaining} away.",
                "Don't trade quiet pride for rush stress on '{task}' ({remaining} left).",
                "Still waiting gently for you — {remaining} left on '{task}'...",
                "A quiet sigh — '{task}' needs care within {remaining}.",
                "Only {remaining} left on '{task}'. Open it now.",
                "Let's not leave '{task}' waiting past these {remaining}...",
                "Guard your calm and diamonds — start '{task}' ({remaining} left).",
                "{remaining} glides by faster than expected — begin '{task}'.",
                "Save yourself a scramble inside these {remaining} on '{task}'."
            )
        )
        addBucket(
            Persona.SOFT_AESTHETIC,
            EscalationStage.STAGE_2_URGENT,
            "{remaining} left — hurry!",
            listOf(
                "Only {remaining} left for '{task}' — even gentle spirits grow stern!",
                "Please don't break our calm! '{task}' is {remaining} from overdue!",
                "Clock's nearly out — finish '{task}' in {remaining}!",
                "{remaining} left! Rescue '{task}' before it turns late!",
                "I tried staying serene, truly, but '{task}' is due in {remaining}!",
                "The cozy candle is flickering — {remaining} left on '{task}'!",
                "Don't let '{task}' spoil your streak in these {remaining}!",
                "A firm tap on your shoulder: {remaining} left on '{task}'!",
                "Save your full diamonds — complete '{task}' in {remaining}!",
                "Seconds are slipping — start '{task}' with {remaining} left!",
                "No more drifting — just {remaining} left for '{task}'!",
                "Finish '{task}' cleanly in {remaining} before zero hits!"
            )
        )
        addBucket(
            Persona.SOFT_AESTHETIC,
            EscalationStage.STAGE_3_OVERDUE,
            "Overdue {remaining}!",
            listOf(
                "'{task}' is {remaining} overdue... peace paused waiting for you.",
                "Even the gentlest mood loses patience at {remaining} overdue on '{task}'!",
                "All pastel calm dissolved — '{task}' is {remaining} overdue!",
                "{remaining} overdue on '{task}' — why did you leave it undone?",
                "Everything waits until '{task}' ({remaining} overdue) is cleared!",
                "No lo-fi beat soothes '{task}' sitting {remaining} overdue.",
                "Rescue your sanctuary — finish '{task}' ({remaining} overdue) now!",
                "'{task}' feels heavy at {remaining} overdue — complete it!",
                "Past {remaining} overdue on '{task}' dims your momentum!",
                "One checkmark on '{task}' ends {remaining} of delay — please!",
                "Clear '{task}' ({remaining} overdue) so your mind can rest.",
                "End the storm around '{task}' ({remaining} late) right now!"
            )
        )

        // ==================== 5. FOCUS BOT (BYTE - 80💎) ====================
        addBucket(
            Persona.FOCUS_BOT,
            EscalationStage.STAGE_0_HEADS_UP,
            "Ping: {remaining} left",
            listOf(
                "Telemetry notice: '{task}' due in {remaining}. Pre-allocating focus slot.",
                "Diagnostic check: starting '{task}' with {remaining} left raises yield.",
                "Target '{task}' queued in {remaining}. Initialize early run?",
                "System note: '{task}' due in {remaining} — low-stress window open.",
                "Processing reminder for '{task}' — exactly {remaining} remaining.",
                "Efficiency tip: clear '{task}' in the next {remaining} for full diamonds.",
                "Queue monitor flagged '{task}' ({remaining} remaining). Begin warmup.",
                "Optimal focus window ({remaining}) open for '{task}'.",
                "Prevent bottleneck: initiate '{task}' with {remaining} left.",
                "Clock scan shows {remaining} until '{task}'. Smooth run if started now.",
                "Hardware idle — spin up work on '{task}' ({remaining} left).",
                "Status green: '{task}' due in {remaining}."
            )
        )
        addBucket(
            Persona.FOCUS_BOT,
            EscalationStage.STAGE_1_CLOSING_IN,
            "Buffer {remaining} left",
            listOf(
                "Time buffer at {remaining} for '{task}'. Latency unacceptable.",
                "Warning: {remaining} left before '{task}' breaches schedule.",
                "Core load rising — '{task}' shows 0% progress with {remaining} left!",
                "Attention ping: '{task}' is {remaining} from deadline!",
                "Divert power from scrolling — {remaining} left on '{task}'!",
                "Schedule variance on '{task}'. Execute within {remaining}.",
                "Countdown at {remaining} for '{task}'. Start task sequence!",
                "Full diamond reward expires in {remaining} on '{task}'.",
                "Sensor alert: '{task}' untouched with {remaining} to deadline.",
                "Rerouting attention back to '{task}' ({remaining} remaining).",
                "Alert triggered: {remaining} left on '{task}'. Lock in!",
                "Avoid emergency mode later — finish '{task}' inside {remaining}."
            )
        )
        addBucket(
            Persona.FOCUS_BOT,
            EscalationStage.STAGE_2_URGENT,
            "Critical: {remaining} left!",
            listOf(
                "Critical threshold: {remaining} left on '{task}'! Execute NOW!",
                "CPU warning! '{task}' hits deadline failure in {remaining}!",
                "Emergency override! Complete '{task}' within {remaining}!",
                "Red LED flashing over '{task}' — {remaining} left on clock!",
                "System frustration maxing out! {remaining} left on '{task}'!",
                "Only {remaining}! Abort distractions and finalize '{task}'!",
                "Failure probability spiking on '{task}' ({remaining} left)!",
                "Full diamond checksum expires in {remaining} on '{task}'!",
                "Urgent spike: '{task}' needs execution in {remaining}!",
                "Fans spinning at 100% — {remaining} left on '{task}'!",
                "Final {remaining} partition for '{task}' — zero stalling!",
                "Save the run! Finish '{task}' in {remaining}!"
            )
        )
        addBucket(
            Persona.FOCUS_BOT,
            EscalationStage.STAGE_3_OVERDUE,
            "Breach: {remaining} overdue!",
            listOf(
                "Error 408: '{task}' {remaining} overdue! Execute recovery immediately!",
                "System crash over '{task}' ({remaining} past due) — resolve now!",
                "Overdue alert! '{task}' missed target by {remaining}!",
                "Telemetry shows '{task}' {remaining} past due! Patch this flaw!",
                "Warning loop continues at {remaining} overdue on '{task}'!",
                "'{task}' is {remaining} overdue — full diamonds dropped to late tier!",
                "Still idle while '{task}' sits {remaining} past deadline?!",
                "Deadline breached by {remaining} on '{task}'. Intervene now!",
                "Clear '{task}' ({remaining} overdue) to restore green status!",
                "Stop ignoring red flags on '{task}' ({remaining} overdue)!",
                "Task debt piling up at {remaining} overdue on '{task}'!",
                "Execute '{task}' ({remaining} overdue) and reboot momentum!"
            )
        )

        // ==================== 6. WISE MENTOR (OLLIE - 120💎) ====================
        addBucket(
            Persona.SAGE_OWL,
            EscalationStage.STAGE_0_HEADS_UP,
            "Due in {remaining}",
            listOf(
                "Wise preparation saves frantic haste — '{task}' arrives in {remaining}.",
                "Observe the clock early: '{task}' awaits in {remaining}.",
                "A master finishes '{task}' calmly long before {remaining} vanishes.",
                "{remaining} stands between now and '{task}'. Use it well.",
                "Plant calm seeds early — begin '{task}' ({remaining} left).",
                "Heed early counsel: '{task}' is due in {remaining}.",
                "Collect both peace and diamonds on '{task}' within {remaining}.",
                "Do not scatter focus while '{task}' waits {remaining} ahead.",
                "Begin '{task}' with quiet clarity ({remaining} remaining).",
                "Time favors the prepared mind — tend to '{task}' in {remaining}.",
                "Early action now prevents scramble when {remaining} ends on '{task}'.",
                "Step deliberately toward '{task}' while {remaining} remains."
            )
        )
        addBucket(
            Persona.SAGE_OWL,
            EscalationStage.STAGE_1_CLOSING_IN,
            "Watch: {remaining} left",
            listOf(
                "{remaining} remains for '{task}' — do not mistake stalling for rest.",
                "{remaining} slips swiftly; open '{task}' with full resolve.",
                "Why delay what must be done? '{task}' stands {remaining} away.",
                "Shadows lengthen across '{task}' ({remaining} left). Begin now.",
                "Procrastination borrows ease from tomorrow — tackle '{task}' in {remaining}!",
                "{remaining} left on '{task}'. Honor your commitment.",
                "Effort starts now: '{task}' needs you within {remaining}.",
                "Clear your table and tend to '{task}' inside {remaining}.",
                "Delay dulls sharpness — answer '{task}' ({remaining} left).",
                "{remaining} separates mastery from panic on '{task}'.",
                "Focus deeply on '{task}' before these {remaining} disappear.",
                "Guard your diamonds by completing '{task}' in {remaining}."
            )
        )
        addBucket(
            Persona.SAGE_OWL,
            EscalationStage.STAGE_2_URGENT,
            "Final watch: {remaining}!",
            listOf(
                "Just {remaining} remain for '{task}'! Patience turns fierce now!",
                "No time for pondering — finish '{task}' in {remaining}!",
                "Only {remaining}! Complete '{task}' before dishonoring deadline!",
                "Swift action in these {remaining} rescues '{task}' from regret!",
                "Stop hesitating — {remaining} on '{task}' is the final line!",
                "Your discipline is tested in these {remaining} on '{task}'!",
                "Act decisively right now — {remaining} left on '{task}'!",
                "Do not let {remaining} defeat '{task}'!",
                "The final bell tolls in {remaining} for '{task}' — strike now!",
                "Focus everything on '{task}' for the next {remaining}!",
                "Save your full reward on '{task}' ({remaining} left) — zero excuses!",
                "Cross the finish line on '{task}' before {remaining} runs dry!"
            )
        )
        addBucket(
            Persona.SAGE_OWL,
            EscalationStage.STAGE_3_OVERDUE,
            "Overdue by {remaining}!",
            listOf(
                "'{task}' is {remaining} overdue! Neglect carries weight — clear it now!",
                "Look squarely at '{task}' ({remaining} overdue) and mend the delay!",
                "{remaining} past due on '{task}'! Discipline demands action now!",
                "You ignored foresight — '{task}' is {remaining} overdue. Finish it!",
                "Every wasted minute past {remaining} overdue deepens regret on '{task}'.",
                "Even wise patience ends at {remaining} overdue on '{task}'!",
                "Set right your neglected '{task}' ({remaining} overdue) now!",
                "Complete '{task}' ({remaining} past due) to regain standing!",
                "No excuse restores lost time — clear '{task}' ({remaining} late)!",
                "Reclaim control of your day — finish '{task}' ({remaining} overdue)!",
                "End the {remaining} delay on '{task}' and learn from the sting.",
                "Duty calls louder at {remaining} overdue: finish '{task}'!"
            )
        )
    }
}
