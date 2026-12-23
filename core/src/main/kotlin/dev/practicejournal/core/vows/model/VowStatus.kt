package dev.practicejournal.core.vows.model

/** Where a vow stands today. An [EXPIRED] one is past its end date but still being worked on. */
enum class VowStatus { NOT_STARTED, ACTIVE, EXPIRED, COMPLETED, CLOSED }
