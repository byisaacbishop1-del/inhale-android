package com.inhale.app.data

/** How strong a technique feels. Shown as 1-4 dots. */
enum class Feel(val label: String, val dots: Int) {
    BREEZE("BREEZE", 1),
    STEADY("STEADY", 2),
    STRONG("STRONG", 3),
    GALE("GALE", 4),
}

enum class Level(val label: String) {
    BEGINNER("BEGINNER"),
    INTERMEDIATE("INTERMEDIATE"),
    ADVANCED("ADVANCED"),
}

/**
 * One step of a breathing round.
 *
 * @param label   what the person does, e.g. "INHALE", "HOLD", "IN · LEFT".
 * @param seconds how long the step lasts.
 * @param target  how full the lungs are at the END of the step (0 = empty, 1 = full).
 *                null means a hold: the level stays where it was.
 * @param pulses  when > 0 this is a run of fast breaths (e.g. Breath of Fire):
 *                the level pulses between 0.15 and 1.0 [pulses] times, then rests at [target] (0.15).
 */
data class Phase(
    val label: String,
    val seconds: Float,
    val target: Float?,
    val pulses: Int = 0,
) {
    val isHold: Boolean get() = target == null
    val isPulse: Boolean get() = pulses > 0
}

data class Category(
    val id: String,
    val label: String,
    /** ARGB colour, e.g. 0xFF0381ED. Kept as a Long so the data layer has no Android dependency. */
    val argb: Long,
    /** One line shown on the About page. */
    val blurb: String,
)

data class Technique(
    /** Short name shown on the wheel. Unique. */
    val id: String,
    val fullName: String,
    val categoryId: String,
    val feel: Feel,
    val level: Level,
    /** What it is good for, e.g. "Focus / Stress". */
    val goal: String,
    /** Suggested session, e.g. "3–5 MIN". */
    val session: String,
    val howTo: String,
    /** Technique-specific safety note. May be empty. */
    val safety: String,
    /** Pattern line shown under the wheel, e.g. "IN 4 · HOLD 4 · OUT 4 · HOLD 4". */
    val pattern: String,
    val phases: List<Phase>,
) {
    val name: String get() = id

    /** Length of one round in seconds. */
    val cycleSeconds: Float = phases.fold(0f) { acc, p -> acc + p.seconds }

    /** Strong practices get a short "before you begin" check. */
    val needsSafetyCheck: Boolean get() = level == Level.ADVANCED || feel == Feel.GALE
}

object Categories {
    val ALL = Category("all", "ALL", 0xFFFFFFFF, "Every breath, in every colour")

    val list: List<Category> = listOf(
        Category("calm", "CALM", 0xFF0381ED, "Settle and slow down"),
        Category("sleep", "SLEEP", 0xFFAE78D2, "Wind down for rest"),
        Category("energy", "ENERGY", 0xFFFC7B00, "Wake up body and mind"),
        Category("focus", "FOCUS", 0xFFCEF932, "Clear, steady attention"),
        Category("recover", "RECOVER", 0xFF00A346, "Reset after effort"),
        Category("perform", "PERFORM", 0xFFFBD12C, "Train for sport and pressure"),
        Category("deep", "DEEP", 0xFFFF2B47, "Strong, advanced practice"),
        Category("kids", "KIDS", 0xFFFF9FF3, "Playful breaths for little ones"),
    )

    /** ALL first, then each category. This is the swipe order on the wheel. */
    val withAll: List<Category> = listOf(ALL) + list

    fun byId(id: String): Category = withAll.firstOrNull { it.id == id } ?: ALL
}
