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
        lastUsedMessageId: String?,
        recentMessageIds: List<String> = emptyList(),
        random: Random = Random.Default
    ): NagMessage {
        val bucket = templatesByBucket[persona to stage].orEmpty()
        val safeTitle = formatTaskTitle(taskTitle)

        val candidates = mutableListOf<Pair<String, String>>()
        bucket.forEach { tpl ->
            val twist = randomAttentionTwists[random.nextInt(randomAttentionTwists.size)]
            val rawLine = tpl.template.replace("{task}", safeTitle)
            val calibratedTitle = when (priority) {
                TaskPriority.HIGH -> "${highPriorityPrefixes[random.nextInt(highPriorityPrefixes.size)].trim().removeSuffix(":")}: ${tpl.title}"
                TaskPriority.MEDIUM -> tpl.title
                TaskPriority.LOW -> if (stage.level < 2) "${tpl.title} (Light)" else tpl.title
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
                hasHighPriority = false
            ).body
        }
        if (stage != null && !taskTitle.isNullOrBlank()) {
            val bucket = templatesByBucket[persona to stage].orEmpty()
            val chosen = bucket[Math.floorMod(seed, bucket.size)]
            return ensureCapitalFirst(chosen.template.replace("{task}", formatTaskTitle(taskTitle)))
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
     * Collective 4x/day reminder for generic tasks — never reveals task titles,
     * varies copy unpredictably, and turns angry as day approaches midnight.
     */
    fun pickGenericCheckInNotification(
        persona: Persona,
        pendingGenericCount: Int,
        slotIndex: Int,
        hasHighPriority: Boolean = false,
        random: Random = Random.Default
    ): NagMessage {
        val countWord = if (pendingGenericCount == 1) "1 daily task" else "$pendingGenericCount daily tasks"
        val isAngryPhase = slotIndex >= 2
        val isFinalCall = slotIndex >= 3

        val priorityTag = if (hasHighPriority) "Priority daily tasks! " else ""

        val titleVariants = when (persona) {
            Persona.ANGRY_COACH -> when {
                isFinalCall -> listOf("Angry final call: day ends soon!", "Midnight countdown warning!")
                isAngryPhase -> listOf("Angry check-in: finish daily tasks!", "Day fading — move on daily tasks!")
                slotIndex == 1 -> listOf("Midday check: half the day gone!", "Afternoon discipline check!")
                else -> listOf("Morning warmup check-in", "Daily habits waiting!")
            }
            Persona.GUILT_BESTIE -> when {
                isFinalCall -> listOf("Day's almost over without you...", "Midnight is here — don't break it!")
                isAngryPhase -> listOf("Upset about unfinished daily tasks", "Day ending soon — I'm worried!")
                slotIndex == 1 -> listOf("Afternoon already and still waiting...", "Half the day slipped by...")
                else -> listOf("Remember your daily habits today", "Little morning check-in")
            }
            Persona.CHAOTIC_RIVAL -> when {
                isFinalCall -> listOf("Final lap before midnight!", "Last call before your streak vanishes!")
                isAngryPhase -> listOf("Daylight burned — finish daily list!", "Getting restless about daily tasks!")
                slotIndex == 1 -> listOf("Midday procrastination detected", "Afternoon scoreboard check")
                else -> listOf("Daily quests loaded", "Morning routine check")
            }
            Persona.SOFT_AESTHETIC -> when {
                isFinalCall -> listOf("Day ends soon — protect your calm!", "Before midnight closes tonight...")
                isAngryPhase -> listOf("Evening patience wearing thin...", "Finish daily rhythm before night!")
                slotIndex == 1 -> listOf("Afternoon light fading cleanly...", "Soft afternoon habit nudge")
                else -> listOf("Gentle morning habit check", "Quiet start to your daily rhythm")
            }
            Persona.FOCUS_BOT -> when {
                isFinalCall -> listOf("Critical window: 90m before midnight!", "End-of-day quota incomplete!")
                isAngryPhase -> listOf("Overheating warning: daily tasks open!", "Evening cycle urgency elevated!")
                slotIndex == 1 -> listOf("Day progress 55% — habits idle", "Midday efficiency check")
                else -> listOf("Morning routine telemetry active", "Daily task batch initialized")
            }
            Persona.SAGE_OWL -> when {
                isFinalCall -> listOf("Night falls — finish before midnight!", "Final watch before the day closes!")
                isAngryPhase -> listOf("Dusk arrives with daily duties open!", "Do not carry today into midnight!")
                slotIndex == 1 -> listOf("Midday reflection on daily habits", "The sun crosses noon — stay steady")
                else -> listOf("Dawn discipline awaits", "Morning counsel on today's habits")
            }
        }

        val bodyVariants = when (persona) {
            Persona.ANGRY_COACH -> when (slotIndex) {
                0 -> listOf(
                    "Warmup time! Knock out $countWord early to lock your streak!",
                    "Fresh day! Smash $countWord now before excuses pile up."
                )
                1 -> listOf(
                    "Half the day is gone and $countWord remain! Pick up the pace!",
                    "Don't coast past noon with $countWord untouched — start moving!"
                )
                2 -> listOf(
                    "Evening already and $countWord sit unfinished! I'm angry — finish them!",
                    "Day's closing fast and $countWord are still open! Drop the excuses!"
                )
                else -> listOf(
                    "Last call before midnight! $countWord left — clear every one right now!",
                    "Day ends shortly and $countWord are still undone — protect your streak NOW!"
                )
            }
            Persona.GUILT_BESTIE -> when (slotIndex) {
                0 -> listOf(
                    "Hey, $countWord are waiting today — finish early so we stay relaxed.",
                    "Good morning! Let's tackle $countWord together before things get busy."
                )
                1 -> listOf(
                    "Afternoon already and $countWord haven't moved... please don't wait till night.",
                    "Half the day passed while $countWord waited quietly on your list."
                )
                2 -> listOf(
                    "I'm genuinely mad and stressed — $countWord still aren't finished tonight!",
                    "Evening settled in and you're still leaving $countWord unfinished..."
                )
                else -> listOf(
                    "Day is nearly done and $countWord are still waiting! Please save our streak!",
                    "Midnight's knocking — finish all $countWord right now so I don't lose faith!"
                )
            }
            Persona.CHAOTIC_RIVAL -> when (slotIndex) {
                0 -> listOf(
                    "$countWord queued up. Knock them down while your willpower bar is full.",
                    "Morning drop: $countWord ready for easy diamonds."
                )
                1 -> listOf(
                    "Still sitting on $countWord? The day's halftime whistle already blew.",
                    "Midday check: $countWord still leading 1-0 against your focus."
                )
                2 -> listOf(
                    "Getting angry watching $countWord sit past sunset — move!",
                    "Clock's draining fast tonight and $countWord remain untouched."
                )
                else -> listOf(
                    "Final boss timer: midnight eats your streak unless all $countWord clear now!",
                    "Zero margin left tonight — wipe out $countWord before the clock resets!"
                )
            }
            Persona.SOFT_AESTHETIC -> when (slotIndex) {
                0 -> listOf(
                    "A gentle nudge: $countWord rest calmly in your daily list.",
                    "Morning calm shines brighter when $countWord are finished early."
                )
                1 -> listOf(
                    "Afternoon light drifts by while $countWord still await care.",
                    "Half a day remains softly open for your $countWord."
                )
                2 -> listOf(
                    "Clouds turn thunderous tonight — $countWord cannot stay unfinished!",
                    "Evening arrived and $countWord still wait — finish before peace breaks!"
                )
                else -> listOf(
                    "Midnight nears quickly! Finish $countWord now so your streak survives the night.",
                    "Last gentle warning turning stern: clear all $countWord before midnight!"
                )
            }
            Persona.FOCUS_BOT -> when (slotIndex) {
                0 -> listOf(
                    "Batch queued: $countWord scheduled before 23:59. Recommend immediate start.",
                    "Daily habit loop ready with $countWord. Early completion boosts streak safety."
                )
                1 -> listOf(
                    "50% day elapsed with $countWord pending. Adjust schedule immediately.",
                    "Midday ping: $countWord remaining before end-of-day deadline."
                )
                2 -> listOf(
                    "Warning threshold reached: evening phase with $countWord still open!",
                    "CPU temperature rising — clear $countWord before the day window closes!"
                )
                else -> listOf(
                    "Red alert: < 90 minutes to midnight with $countWord incomplete!",
                    "Final daily cycle warning — finish all $countWord before system rollover!"
                )
            }
            Persona.SAGE_OWL -> when (slotIndex) {
                0 -> listOf(
                    "$countWord await in today's ledger. Begin early while willpower runs deep.",
                    "Greet the morning by tending to your $countWord first."
                )
                1 -> listOf(
                    "Noon has passed cleanly; $countWord remain before twilight arrives.",
                    "Do not defer $countWord until the dark hours overtake you."
                )
                2 -> listOf(
                    "Dusk grows stern — $countWord stay open and threaten your streak!",
                    "Day nearly spent while $countWord wait. Finish them with resolve!"
                )
                else -> listOf(
                    "Night's final hour nears with $countWord unfinished — seal your streak now!",
                    "Before midnight closes today's chapter, clear all $countWord!"
                )
            }
        }

        val chosenTitle = titleVariants[random.nextInt(titleVariants.size)]
        val chosenBody = priorityTag + bodyVariants[random.nextInt(bodyVariants.size)]

        return NagMessage(
            id = "GENERIC_${persona.name}_S${slotIndex}_${random.nextInt(1000)}",
            title = ensureCapitalFirst(chosenTitle),
            body = ensureCapitalFirst(chosenBody)
        )
    }

    fun pickStreakReminderNotification(
        persona: Persona,
        streakDays: Int,
        pendingCount: Int,
        longestStreak: Int = 0,
        random: Random = Random.Default
    ): NagMessage {
        val title = when {
            streakDays > 0 -> listOf(
                "Protect your ${streakDays}-day streak!",
                "${streakDays} days on the line today!",
                "Keep your ${streakDays}-day streak alive!"
            ).let { it[random.nextInt(it.size)] }
            else -> listOf(
                "Start your streak today!",
                "Zero tasks finished today yet!",
                "Light Day 1 of your streak!"
            ).let { it[random.nextInt(it.size)] }
        }

        val body = when {
            streakDays > 0 && pendingCount > 0 -> when (persona) {
                Persona.ANGRY_COACH -> "You finished $streakDays days straight — $pendingCount tasks left today! Finish one to protect it!"
                Persona.GUILT_BESTIE -> "You've kept $streakDays days going! Please clear one of today's $pendingCount tasks so we don't lose it."
                Persona.CHAOTIC_RIVAL -> "$streakDays-day streak vs $pendingCount unfinished tasks. Knock one out before midnight!"
                Persona.SOFT_AESTHETIC -> "You nurtured a $streakDays-day streak — finish one of $pendingCount tasks before sleep."
                Persona.FOCUS_BOT -> "Streak = $streakDays days. Pending = $pendingCount. Complete 1 task before 00:00 to retain chain."
                Persona.SAGE_OWL -> "$streakDays disciplined days stand behind you. Finish a task today to guard tomorrow."
            }
            streakDays > 0 && pendingCount == 0 -> when (persona) {
                Persona.ANGRY_COACH -> "You finished $streakDays days in a row! Add and finish one task today to keep that streak alive!"
                Persona.GUILT_BESTIE -> "You worked hard for $streakDays days... don't stop at zero tasks added today! Add one quick win!"
                Persona.CHAOTIC_RIVAL -> "$streakDays-day streak idling with 0 tasks added today? Add a 2-minute task and extend it!"
                Persona.SOFT_AESTHETIC -> "You carried a $streakDays-day rhythm — add one small task today so the lantern stays lit."
                Persona.FOCUS_BOT -> "No tasks logged today, yet a $streakDays-day streak is active. Add and finish one task!"
                Persona.SAGE_OWL -> "Do not let an empty list break $streakDays days of effort. Add and complete one task today."
            }
            pendingCount > 0 -> "0 finished today while $pendingCount tasks wait! Complete one right now to begin Day 1!"
            longestStreak > 0 -> "You once hit $longestStreak days! Nothing added or finished today yet — add a quick task and start again!"
            else -> "No tasks added or finished today yet — add one quick task right now and start your streak!"
        }

        return NagMessage(
            id = "STREAK_${persona.name}_D${streakDays}_P$pendingCount",
            title = ensureCapitalFirst(title),
            body = ensureCapitalFirst(body)
        )
    }

    fun pickDoneReply(persona: Persona, random: Random = Random.Default): String {
        val pool = doneReplies.getValue(persona)
        return ensureCapitalFirst(pool[random.nextInt(pool.size)])
    }

    fun ensureCapitalFirst(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return trimmed
        val firstLetterIndex = trimmed.indexOfFirst { it.isLetter() }
        if (firstLetterIndex == -1) return trimmed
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
            "Warmup check!",
            listOf(
                "Lace up! '{task}' is due in three hours — start early!",
                "Eyes on the clock! '{task}' is coming up soon!",
                "Don't get lazy — '{task}' needs your focus ahead!",
                "Champions don't scramble! Prep '{task}' right now!",
                "'{task}' is on your playbook — attack early for max diamonds!",
                "Get off the bench! '{task}' is waiting ahead!",
                "Three hours until '{task}' hits the whistle!",
                "Warm up and crush '{task}' before the timer tightens!",
                "Smart players finish '{task}' ahead of the clock!",
                "Heads up! '{task}' won't complete itself later!",
                "Take the early lead on '{task}' right now!",
                "Discipline starts before crunch time: prep '{task}'!"
            )
        )
        addBucket(
            Persona.ANGRY_COACH,
            EscalationStage.STAGE_1_CLOSING_IN,
            "One hour left — move!",
            listOf(
                "One hour left for '{task}'! Why aren't you moving?!",
                "My patience is shrinking! Start '{task}' right now!",
                "You're burning clock on '{task}'! Stop scrolling!",
                "Sixty minutes to due time on '{task}'! Hustle up!",
                "Is '{task}' invisible to you?! Get to work!",
                "Closing in fast on '{task}'! Guard those bonus diamonds!",
                "Stop staring at alerts and tackle '{task}'!",
                "Every minute you stall makes '{task}' harder! Go!",
                "Don't make me blow the whistle twice for '{task}'!",
                "Crunch hour starts NOW for '{task}'! Execute!",
                "Less talking, more doing — handle '{task}'!",
                "Your rival already finished tasks like '{task}'. Move!"
            )
        )
        addBucket(
            Persona.ANGRY_COACH,
            EscalationStage.STAGE_2_URGENT,
            "Final warning — angry now!",
            listOf(
                "Fifteen minutes left for '{task}'! Move right now or blow it!",
                "I'm furious watching you stall on '{task}'! Finish it now!",
                "Red alert! '{task}' is due in fifteen minutes — drop everything!",
                "Last chance for full diamonds on '{task}'! Do it this instant!",
                "Why is '{task}' STILL sitting there?! Fifteen minutes!",
                "Fifteen minutes! Do not test my blood pressure over '{task}'!",
                "You promised '{task}' on time — honor your word right now!",
                "Final buzzer in fifteen minutes for '{task}'! Sprint!",
                "Finish '{task}' before zero or face total shame!",
                "Stop whatever useless thing you're doing and crush '{task}'!",
                "Fifteen minutes! Dig deep and clear '{task}' NOW!",
                "Clock's screaming! Do not fumble '{task}' at the finish line!"
            )
        )
        addBucket(
            Persona.ANGRY_COACH,
            EscalationStage.STAGE_3_OVERDUE,
            "Overdue! Unacceptable!",
            listOf(
                "'{task}' is overdue! You blew the buzzer — fix this immediately!",
                "Still dodging '{task}'?! That's zero discipline — do it now!",
                "Overdue on '{task}' and losing bonus diamonds! Wake up!",
                "I warned you three times about '{task}'! Finish it now!",
                "'{task}' is rotting past due! Drop excuses and complete it!",
                "Unbelievable! '{task}' is overdue and you're still stalling!",
                "Extra laps! '{task}' is past due — end the embarrassment!",
                "You let '{task}' go overdue! Do not ignore this!",
                "Past due on '{task}'! Finish it and hit Done!",
                "Stop ignoring '{task}' — your streak and pride are slipping!",
                "Missed the bell on '{task}' — recover RIGHT NOW!",
                "Every extra minute past due on '{task}' stings more. Finish!"
            )
        )

        // ==================== 2. GUILT-TRIP BESTIE ====================
        addBucket(
            Persona.GUILT_BESTIE,
            EscalationStage.STAGE_0_HEADS_UP,
            "Just checking on us...",
            listOf(
                "Hey bestie, '{task}' is coming up in three hours — don't leave me stressed!",
                "'{task}' is ahead and I bragged that you always deliver on time.",
                "Little nudge: '{task}' is due later! Let's finish early for peace of mind?",
                "Remembering '{task}' together before rush panic kicks in...",
                "Please don't make me worry later about '{task}'...",
                "Friendly reminder: '{task}' is waiting on our clock today!",
                "I believe in you — knock out '{task}' early and chill!",
                "Counting on you not to ghost '{task}' today...",
                "Heads-up on '{task}'! Starting now saves me so much stress.",
                "Psst! '{task}' is approaching — promise you'll handle it?",
                "Let's crush '{task}' early so tonight stays calm!",
                "Tiny check-in on '{task}' while time is still friendly."
            )
        )
        addBucket(
            Persona.GUILT_BESTIE,
            EscalationStage.STAGE_1_CLOSING_IN,
            "Okay I'm getting worried...",
            listOf(
                "One hour left on '{task}' and no progress yet... do you hate peace?",
                "Wait, why are you ignoring '{task}'? It's due in an hour...",
                "Still hoping you opened '{task}' before things get chaotic...",
                "Starting to sweat over '{task}' — can you begin right now?",
                "You said you'd handle '{task}' and now just an hour remains...",
                "Watching '{task}' creep closer while you stall really hurts.",
                "Please don't save '{task}' for the last frantic minutes again...",
                "Bestie, one hour left for '{task}'! Why are we delaying?",
                "My stomach is in knots over '{task}' — help me out?",
                "I promised myself not to cry today, yet '{task}' is closing in...",
                "Don't break our smooth day — tackle '{task}' now?",
                "Sixty minutes on '{task}'... please don't make me beg!"
            )
        )
        addBucket(
            Persona.GUILT_BESTIE,
            EscalationStage.STAGE_2_URGENT,
            "I'm genuinely mad now...",
            listOf(
                "Fifteen minutes left for '{task}'! Why do you keep stalling?!",
                "Seriously?! '{task}' is due in fifteen minutes and STILL undone!",
                "I'm genuinely upset now — finish '{task}' before it's late!",
                "If '{task}' goes overdue right now I'm taking it personally!",
                "Fifteen minutes!! Stop pretending '{task}' doesn't exist!",
                "You're really risking our on-time diamonds over '{task}'?!",
                "My anxiety just hit max because '{task}' is due in 15 minutes!",
                "Do '{task}' right now before time completely vanishes!",
                "I gave you multiple warnings about '{task}' and you ignored me!",
                "Please!! Fifteen minutes until '{task}' ruins everything!",
                "Don't leave me hanging fifteen minutes before '{task}' hits zero!",
                "Move fast!! Just fifteen minutes on '{task}'!"
            )
        )
        addBucket(
            Persona.GUILT_BESTIE,
            EscalationStage.STAGE_3_OVERDUE,
            "You broke my trust...",
            listOf(
                "'{task}' is overdue... I trusted you and you still left it undone.",
                "Watching '{task}' sit overdue really stings right now.",
                "You let '{task}' go overdue and cost us full diamonds.",
                "Still staring at overdue '{task}' feeling completely ignored.",
                "Every minute '{task}' stays overdue breaks my peace a bit more.",
                "How are you calmly ignoring overdue '{task}' right now?",
                "Still haven't finished '{task}'? Love being left waiting...",
                "You abandoned '{task}' past due... please fix it now!",
                "Please end the guilt and finish overdue '{task}' right now!",
                "Even the widget looks heartbroken while '{task}' sits overdue!",
                "One checkmark on '{task}' fixes everything — why wait?!",
                "Don't let overdue '{task}' linger another hour!"
            )
        )

        // ==================== 3. CHAOTIC RIVAL ====================
        addBucket(
            Persona.CHAOTIC_RIVAL,
            EscalationStage.STAGE_0_HEADS_UP,
            "Incoming quest",
            listOf(
                "Heads up: '{task}' is due in three hours. Try not to fumble.",
                "Bet you stall '{task}' until the last minute. Prove me wrong.",
                "'{task}' is queued up! Easy diamonds if you clear it early.",
                "Taking roast notes in case you dodge '{task}' again.",
                "Three hours until '{task}'. Don't fall asleep at the wheel.",
                "Pre-game lobby for '{task}' is open. Don't go AFK.",
                "Plot twist: what if you finished '{task}' ahead of schedule?",
                "'{task}' enters the arena soon — show me real pace.",
                "Stopwatch ready to time how fast you dodge '{task}'.",
                "Friendly wager: clear '{task}' before I lose patience.",
                "Early points await on '{task}' — grab them before noon slips.",
                "'{task}' looks tiny right now. Clear it before it grows teeth!"
            )
        )
        addBucket(
            Persona.CHAOTIC_RIVAL,
            EscalationStage.STAGE_1_CLOSING_IN,
            "Getting impatient...",
            listOf(
                "One hour left on '{task}' and you're still doing nothing?",
                "Clock is ticking on '{task}'! You already burned two hours.",
                "Still ignoring '{task}'? Bold strategy, let's watch it backfire.",
                "One hour out on '{task}' — your diamond bonus is sweating!",
                "Look who's scrolling instead of clearing '{task}'.",
                "'{task}' is 60 minutes away and your score is lagging.",
                "Every minute you stall on '{task}' gives me bragging rights.",
                "Stop dodging '{task}' before full panic mode kicks in.",
                "Tick-tock on '{task}'! Are we playing or spectating?",
                "One hour left on '{task}'. Don't pretend you forgot.",
                "An hour shrinks fast — attack '{task}' right now!",
                "Still zero progress on '{task}'? Surprising nobody yet."
            )
        )
        addBucket(
            Persona.CHAOTIC_RIVAL,
            EscalationStage.STAGE_2_URGENT,
            "Last chance — fifteen minutes!",
            listOf(
                "Fifteen minutes left for '{task}'! Stop stalling and move!",
                "Your on-time diamonds for '{task}' are about to evaporate!",
                "Fifteen minutes!! What are you even waiting for on '{task}'?!",
                "Do '{task}' RIGHT NOW before it hits overdue shame!",
                "Clock's screaming on '{task}' — fifteen minutes left!",
                "Seriously?! '{task}' is 15m away and you're still chilling?!",
                "Clutch '{task}' right now or hand over all bragging rights!",
                "Final countdown on '{task}'! Don't choke at the finish line!",
                "Fifteen minutes left! Lock in and clear '{task}'!",
                "Zero excuses remaining — fifteen minutes on '{task}'!",
                "Speedrun '{task}' right now — clock hits zero in fifteen!",
                "Last 15 minutes for '{task}'! Prove me wrong right now!"
            )
        )
        addBucket(
            Persona.CHAOTIC_RIVAL,
            EscalationStage.STAGE_3_OVERDUE,
            "Certified overdue flop!",
            listOf(
                "'{task}' is overdue! Massive fumble, honestly.",
                "You let '{task}' go overdue and lost bonus diamonds!",
                "At this rate overdue '{task}' has squatters' rights on your phone.",
                "We entered the shame timeline because you ignored '{task}'!",
                "Overdue on '{task}'?! Even the home widget is cringing!",
                "Incredible how hard you're dodging overdue '{task}'.",
                "Your screen time won while '{task}' sat overdue.",
                "Still overdue: '{task}'. Valid excuses left: zero.",
                "Finish overdue '{task}' now and salvage your streak!",
                "Every minute '{task}' stays overdue tanks your stats!",
                "Overdue '{task}' is undefeated so far — break its streak!",
                "Clear overdue '{task}' right now before I double the roast!"
            )
        )

        // ==================== 4. SOFT AESTHETIC ====================
        addBucket(
            Persona.SOFT_AESTHETIC,
            EscalationStage.STAGE_0_HEADS_UP,
            "A soft heads-up",
            listOf(
                "Gentle notice — '{task}' awaits you in three quiet hours.",
                "Like tea steeping softly, '{task}' will ask for a moment soon.",
                "Begin '{task}' gently now while your day feels unhurried.",
                "A calm reminder: '{task}' approaches ahead in your rhythm.",
                "Keep '{task}' close in mind before time drifts past.",
                "Early care feels lightest — '{task}' waits peacefully ahead.",
                "Lantern glow for your list: '{task}' arrives soon.",
                "Relax your shoulders and give '{task}' a calm start.",
                "Smooth momentum suits you — knock out '{task}' early.",
                "Welcome '{task}' now instead of rushing later.",
                "A quiet window is open right now for '{task}'.",
                "Protect your calm evening by clearing '{task}' ahead."
            )
        )
        addBucket(
            Persona.SOFT_AESTHETIC,
            EscalationStage.STAGE_1_CLOSING_IN,
            "One hour remaining...",
            listOf(
                "One hour remains for '{task}' — please don't let peace fade.",
                "My teacup is cooling while '{task}' waits untouched...",
                "The calm window for '{task}' is narrowing — begin softly now.",
                "Time drifts quicker than clouds; '{task}' is an hour away.",
                "Don't trade quiet pride for last-minute stress on '{task}'.",
                "Still waiting gently for you to start '{task}'...",
                "A quiet sigh — '{task}' needs your care within this hour.",
                "Sixty minutes left on '{task}'. Open it now.",
                "Let's not leave '{task}' lingering into dusk...",
                "Guard your calm and diamonds by starting '{task}' now.",
                "One hour glides by faster than expected — begin '{task}'.",
                "Save yourself a frantic scramble by touching '{task}' now."
            )
        )
        addBucket(
            Persona.SOFT_AESTHETIC,
            EscalationStage.STAGE_2_URGENT,
            "Fifteen minutes left — hurry!",
            listOf(
                "Fifteen minutes left for '{task}' — even gentle spirits grow stern!",
                "Please don't break our calm! '{task}' is almost overdue!",
                "Clock's nearly out — finish '{task}' in fifteen minutes!",
                "Fifteen minutes remain! Rescue '{task}' before it turns late!",
                "I tried staying serene, truly, but '{task}' is due in 15m!",
                "The cozy candle is flickering — complete '{task}' right now!",
                "Don't let '{task}' spoil your streak in fifteen minutes!",
                "A firm tap on your shoulder: '{task}' cannot wait longer!",
                "Save your full diamonds and complete '{task}' immediately!",
                "Minutes are slipping — start '{task}' right this second!",
                "No more drifting — fifteen minutes left for '{task}'!",
                "Finish '{task}' cleanly before zero shatters the quiet!"
            )
        )
        addBucket(
            Persona.SOFT_AESTHETIC,
            EscalationStage.STAGE_3_OVERDUE,
            "Sanctuary interrupted!",
            listOf(
                "'{task}' is overdue... peace paused waiting for you.",
                "Even the gentlest mood loses patience over overdue '{task}'!",
                "All pastel calm dissolved because '{task}' went overdue!",
                "Overdue on '{task}' — why did you leave it undone?",
                "Everything waits until overdue '{task}' is finally cleared!",
                "Not a single lo-fi beat soothes overdue '{task}' right now.",
                "Rescue your sanctuary and finish overdue '{task}' now!",
                "Look how heavy '{task}' feels sitting overdue — complete it!",
                "Every minute '{task}' stays overdue dims your momentum!",
                "One checkmark on '{task}' brings sunshine back — please!",
                "Clear overdue '{task}' so your mind can finally rest.",
                "End the storm around '{task}' and tap Done after doing it!"
            )
        )

        // ==================== 5. FOCUS BOT (BYTE - 80💎) ====================
        addBucket(
            Persona.FOCUS_BOT,
            EscalationStage.STAGE_0_HEADS_UP,
            "Scheduled ping: 3h window",
            listOf(
                "Telemetry notice: '{task}' due in 3 hours. Pre-allocating focus slot.",
                "Diagnostic check: starting '{task}' early raises completion yield.",
                "Target '{task}' queued within 180 minutes. Initialize early run?",
                "System note: '{task}' is prime for low-stress execution now.",
                "Processing reminder for '{task}' — 3 hours remaining.",
                "Efficiency tip: clear '{task}' ahead of deadline for full diamonds.",
                "Queue monitor flagged '{task}'. Recommend warmup start.",
                "Optimal focus window open for '{task}' right now.",
                "Prevent deadline bottleneck: initiate '{task}' early.",
                "Clock scan shows 3h until '{task}'. Smooth sailing if begun now.",
                "Hardware idle — spin up work on '{task}' ahead of schedule.",
                "Status green: '{task}' ready for swift execution."
            )
        )
        addBucket(
            Persona.FOCUS_BOT,
            EscalationStage.STAGE_1_CLOSING_IN,
            "Buffer shrinking: 1h left",
            listOf(
                "Time buffer at 60 minutes for '{task}'. Latency unacceptable.",
                "Warning: one hour left before '{task}' breaches schedule.",
                "Core load rising — why is '{task}' still showing 0% progress?",
                "Attention ping: '{task}' is inside the 1-hour zone!",
                "Divert power from scrolling and compile '{task}' now!",
                "Schedule variance detected on '{task}'. Execute within 60m.",
                "Countdown at 1:00:00 for '{task}'. Start task sequence!",
                "Full diamond reward expires in sixty minutes on '{task}'.",
                "Sensor alert: '{task}' untouched with 1h to deadline.",
                "Rerouting attention back to '{task}' immediately.",
                "One-hour alert triggered on '{task}'. Time to lock in!",
                "Don't force emergency mode later — finish '{task}' now."
            )
        )
        addBucket(
            Persona.FOCUS_BOT,
            EscalationStage.STAGE_2_URGENT,
            "Overheating: 15m remaining!",
            listOf(
                "Critical threshold: 15 minutes left on '{task}'! Execute NOW!",
                "CPU warning! '{task}' hits deadline failure in fifteen minutes!",
                "Emergency override! Complete '{task}' before T-minus zero!",
                "Red LED flashing over '{task}' — 15m left on clock!",
                "System frustration maxing out! Clear '{task}' immediately!",
                "Fifteen minutes! Abort distractions and finalize '{task}'!",
                "Failure probability spiking on '{task}' — engage sprint!",
                "Full diamond checksum will fail in 15m unless '{task}' finishes!",
                "Urgent priority spike: '{task}' needs instant execution!",
                "Fans spinning at 100% waiting for '{task}'! Move!",
                "Final 15-minute partition for '{task}' — zero stalling!",
                "Save the run! Finish '{task}' right this minute!"
            )
        )
        addBucket(
            Persona.FOCUS_BOT,
            EscalationStage.STAGE_3_OVERDUE,
            "Deadline breach: Overdue!",
            listOf(
                "Error 408: '{task}' timed out! Execute recovery immediately!",
                "System crash over overdue '{task}' — resolve now!",
                "Overdue alert! '{task}' missed target timestamp!",
                "Telemetry shows '{task}' sitting past due! Patch this flaw!",
                "Warning loop continues until '{task}' is completed!",
                "'{task}' is overdue — full diamonds dropped to late tier!",
                "Still idle while '{task}' burns past deadline?!",
                "Deadline breached on '{task}'. Immediate intervention required!",
                "Clear overdue '{task}' from queue to restore green status!",
                "Stop ignoring red flags on overdue '{task}'!",
                "Task debt increasing every second '{task}' remains overdue!",
                "Execute '{task}' now and reboot your momentum!"
            )
        )

        // ==================== 6. WISE MENTOR (OLLIE - 120💎) ====================
        addBucket(
            Persona.SAGE_OWL,
            EscalationStage.STAGE_0_HEADS_UP,
            "Foresight reminder",
            listOf(
                "Wise preparation saves frantic haste — '{task}' arrives in 3 hours.",
                "Observe the clock early: '{task}' awaits your steady attention.",
                "A master finishes '{task}' calmly long before urgency strikes.",
                "Three hours stand between now and '{task}'. Use them well.",
                "Plant calm seeds early by beginning '{task}' now.",
                "Heed this early counsel: '{task}' is due ahead today.",
                "Those who prepare early collect both peace and diamonds on '{task}'.",
                "Do not scatter focus when '{task}' waits cleanly ahead.",
                "Begin '{task}' with quiet clarity ahead of the storm.",
                "Time favors the prepared mind — tend to '{task}' soon.",
                "A stitch before the hour saves scramble on '{task}'.",
                "Step deliberately toward '{task}' while three hours remain."
            )
        )
        addBucket(
            Persona.SAGE_OWL,
            EscalationStage.STAGE_1_CLOSING_IN,
            "The hour draws short",
            listOf(
                "One hour remains for '{task}' — do not mistake motion for progress.",
                "Sixty minutes slip swiftly; open '{task}' with full resolve.",
                "Why delay what must be done? '{task}' stands an hour away.",
                "The shadow lengthens across '{task}'. Begin right now.",
                "Procrastination borrows ease from tomorrow — tackle '{task}'!",
                "One hour left on '{task}'. Honor your own commitment.",
                "Wisdom knows when ease ends and effort starts: '{task}' needs you.",
                "Clear your table and tend to '{task}' inside this hour.",
                "Delay dulls sharpness — answer '{task}' right now.",
                "One hour separates mastery from scramble on '{task}'.",
                "Focus deeply on '{task}' before the final quarter-hour arrives.",
                "Guard your hard-earned diamonds by completing '{task}' now."
            )
        )
        addBucket(
            Persona.SAGE_OWL,
            EscalationStage.STAGE_2_URGENT,
            "Final watch: 15 minutes!",
            listOf(
                "Fifteen minutes remain for '{task}'! Even patience turns fierce now!",
                "No time left for pondering — complete '{task}' immediately!",
                "Fifteen minutes! Rise and finish '{task}' before dishonoring deadline!",
                "Swift action now rescues '{task}' from overdue regret!",
                "Stop hesitating — fifteen minutes on '{task}' is the final line!",
                "Your discipline is tested in these fifteen minutes on '{task}'!",
                "Act decisively right now and complete '{task}' on time!",
                "Do not let fifteen idle minutes defeat '{task}'!",
                "The final bell tolls soon for '{task}' — strike now!",
                "Focus everything on '{task}' for the next fifteen minutes!",
                "Save your full reward on '{task}' — zero excuses left!",
                "Cross the finish line on '{task}' before time runs dry!"
            )
        )
        addBucket(
            Persona.SAGE_OWL,
            EscalationStage.STAGE_3_OVERDUE,
            "Broken deadline!",
            listOf(
                "'{task}' is overdue! Neglect carries weight — clear it immediately!",
                "Look squarely at overdue '{task}' and mend what was delayed!",
                "Past due on '{task}'! Discipline demands action right now!",
                "You ignored foresight and let '{task}' fall overdue — finish it!",
                "Every wasted minute deepens overdue regret on '{task}'.",
                "Even wise patience ends when '{task}' sits past due!",
                "Set right your neglected '{task}' right now!",
                "Complete overdue '{task}' at once to regain standing!",
                "No excuse restores lost time — finish '{task}' immediately!",
                "Reclaim control of your day by clearing overdue '{task}'!",
                "End the delay on '{task}' and learn from the sting.",
                "Duty calls louder past midnight: finish overdue '{task}'!"
            )
        )
    }
}
