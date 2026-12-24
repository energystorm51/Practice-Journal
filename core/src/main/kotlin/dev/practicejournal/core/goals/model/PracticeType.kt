package dev.practicejournal.core.goals.model

/**
 * The fixed practice types (spec §3.1). Each fixes its unit; the names and units are
 * display text, so they live in app's strings_practice.xml, keyed by this type.
 *
 * [code] is what the database and exports store. Never change an existing code.
 */
enum class PracticeType(val code: String, val forDailyGoals: Boolean = true) {
    NIANJING("nianjing"),
    XIAOFANGZI("xiaofangzi"),
    BAIHUA("baihua"),

    /** 忏悔, counted in 次, is for vows only, so it isn't offered for daily goals. */
    CHANHUI("chanhui", forDailyGoals = false),

    /** Anything else, counted in 次. A vow of this type needs a name to say what it is. */
    OTHER("other"),
    ;

    companion object {
        fun fromCode(code: String): PracticeType = entries.first { it.code == code }
    }
}
