package dev.practicejournal.core.vows.model

/**
 * Which date a vow's periods are counted from, following how its deadline was set:
 * [START] for a duration (count forward from the start), [END] for an end date
 * (count back from it).
 *
 * [code] is what the database and exports store. Never change an existing code.
 */
enum class Anchor(val code: String) {
    START("start"),
    END("end"),
    ;

    companion object {
        fun fromCode(code: String): Anchor = entries.first { it.code == code }
    }
}
